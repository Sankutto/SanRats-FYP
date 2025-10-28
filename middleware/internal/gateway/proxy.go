package gateway

import (
    "bytes"
    "context"
    "fmt"
    "io"
    "net/http"
    "net/url"
    "strings"
    "sync"
    "time"

    "github.com/gin-gonic/gin"
    "sanrats-middleware/internal/config"
    "sanrats-middleware/internal/observability"
    "sanrats-middleware/pkg/cache"
    "sanrats-middleware/pkg/logger"
    "gorm.io/gorm"
)

// ProxyHandler handles proxying requests to backend services (nginx-like)
func ProxyHandler(cfg *config.Config, db *gorm.DB, redis *cache.RedisClient) gin.HandlerFunc {
    gc := NewGatewayConfig(db, redis, cfg.Backend.BaseURL)
    rateLimiter := NewRateLimiter(redis)
    circuitBreakers := &sync.Map{} // Thread-safe map for circuit breakers
    
    // HTTP client with connection pooling (nginx-like)
    client := &http.Client{
        Timeout: time.Duration(cfg.Backend.Timeout) * time.Second,
        Transport: &http.Transport{
            MaxIdleConns:        100,
            MaxIdleConnsPerHost: 10,
            IdleConnTimeout:     90 * time.Second,
            DisableKeepAlives:   false,
        },
    }

    return func(c *gin.Context) {
        startTime := time.Now()
        requestID := c.GetString("request_id")
        tenantID := c.GetString("tenant_id")
        path := c.Request.URL.Path
        method := c.Request.Method

        // Remove /api/v1/proxy prefix if present
        if strings.HasPrefix(path, "/api/v1/proxy") {
            path = strings.TrimPrefix(path, "/api/v1/proxy")
        }

        // Ensure path starts with /
        if !strings.HasPrefix(path, "/") {
            path = "/" + path
        }

        // Find matching route
        route := gc.GetRoute(method, path)
        var targetURL string
        var targetPath string

        if route != nil {
            targetURL = route.Backend
            targetPath = path
            
            // Strip prefix if configured
            if route.StripPrefix && route.Path != "" {
                targetPath = strings.TrimPrefix(path, route.Path)
                if !strings.HasPrefix(targetPath, "/") {
                    targetPath = "/" + targetPath
                }
            }
        } else {
            // Fallback to default backend
            targetURL = cfg.Backend.BaseURL
            targetPath = path
        }

        // Parse and validate target URL
        backendURL, err := url.Parse(targetURL)
        if err != nil {
            logger.Error("Invalid backend URL", "error", err, "url", targetURL)
            c.JSON(http.StatusBadGateway, gin.H{"error": "Invalid backend configuration"})
            return
        }

        // Build full target URL
        targetFullURL := fmt.Sprintf("%s%s", strings.TrimRight(backendURL.String(), "/"), targetPath)
        if c.Request.URL.RawQuery != "" {
            targetFullURL += "?" + c.Request.URL.RawQuery
        }

        // Rate limiting check
        if route != nil && route.RateLimitEnabled {
            rateLimitKey := fmt.Sprintf("ratelimit:%s:%s", tenantID, route.Path)
            rule := gc.GetRateLimitRule(route.Path)
            if rule != nil {
                allowed, err := rateLimiter.CheckLimit(context.Background(), rateLimitKey, rule)
                if err != nil {
                    logger.Error("Rate limit check failed", "error", err)
                } else if !allowed {
                    c.JSON(http.StatusTooManyRequests, gin.H{
                        "error":   "Rate limit exceeded",
                        "message": "Too many requests. Please try again later.",
                    })
                    return
                }
            }
        }

        // Get or create circuit breaker for this backend
        cbKey := backendURL.Host
        cbInterface, _ := circuitBreakers.LoadOrStore(cbKey, NewCircuitBreaker(5, 30*time.Second))
        cb := cbInterface.(*CircuitBreaker)

        // Execute request with circuit breaker protection
        var proxyErr error
        err = cb.Call(func() error {
            proxyErr = executeProxyRequest(c, client, targetFullURL, method, requestID, tenantID)
            return proxyErr
        })

        if err != nil {
            logger.Error("Circuit breaker open", "backend", cbKey, "error", err)
            c.JSON(http.StatusServiceUnavailable, gin.H{
                "error":   "Service temporarily unavailable",
                "message": "The backend service is currently unavailable. Please try again later.",
            })
            return
        }

        // Record metrics
        duration := time.Since(startTime).Seconds()
        observability.RecordHTTPRequest(method, path, c.Writer.Status(), duration)

        // Log request
        logger.Info("Proxy request completed",
            "method", method,
            "path", path,
            "target", targetFullURL,
            "status", c.Writer.Status(),
            "duration", duration,
            "request_id", requestID,
            "tenant_id", tenantID,
        )
    }
}

// executeProxyRequest performs the actual HTTP proxy request
func executeProxyRequest(c *gin.Context, client *http.Client, targetURL, method, requestID, tenantID string) error {
    // Read request body
    var bodyBytes []byte
    if c.Request.Body != nil {
        bodyBytes, _ = io.ReadAll(c.Request.Body)
        c.Request.Body = io.NopCloser(bytes.NewBuffer(bodyBytes)) // Reset body for potential retries
    }

    // Create new request
    proxyReq, err := http.NewRequest(method, targetURL, bytes.NewReader(bodyBytes))
    if err != nil {
        logger.Error("Failed to create proxy request", "error", err)
        c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to create proxy request"})
        return err
    }

    // Copy headers from original request (nginx-like header forwarding)
    copyHeaders(c.Request.Header, proxyReq.Header)

    // Add/Override proxy headers
    proxyReq.Header.Set("X-Forwarded-For", c.ClientIP())
    proxyReq.Header.Set("X-Forwarded-Proto", getScheme(c))
    proxyReq.Header.Set("X-Forwarded-Host", c.Request.Host)
    proxyReq.Header.Set("X-Real-IP", c.ClientIP())
    proxyReq.Header.Set("X-Request-ID", requestID)
    
    if tenantID != "" {
        proxyReq.Header.Set("X-Tenant-ID", tenantID)
    }

    // Execute request
    resp, err := client.Do(proxyReq)
    if err != nil {
        logger.Error("Proxy request failed", "error", err, "url", targetURL)
        c.JSON(http.StatusBadGateway, gin.H{
            "error":   "Backend request failed",
            "message": "Failed to communicate with backend service",
        })
        return err
    }
    defer resp.Body.Close()

    // Read response body
    respBody, err := io.ReadAll(resp.Body)
    if err != nil {
        logger.Error("Failed to read response body", "error", err)
        c.JSON(http.StatusBadGateway, gin.H{"error": "Failed to read backend response"})
        return err
    }

    // Copy response headers (nginx-like)
    copyHeaders(resp.Header, c.Writer.Header())

    // Remove hop-by-hop headers
    removeHopByHopHeaders(c.Writer.Header())

    // Write response
    c.Data(resp.StatusCode, resp.Header.Get("Content-Type"), respBody)
    
    return nil
}

// copyHeaders copies HTTP headers from source to destination
func copyHeaders(src, dst http.Header) {
    for key, values := range src {
        // Skip hop-by-hop headers
        if isHopByHopHeader(key) {
            continue
        }
        for _, value := range values {
            dst.Add(key, value)
        }
    }
}

// isHopByHopHeader checks if header is hop-by-hop (should not be forwarded)
func isHopByHopHeader(header string) bool {
    hopByHopHeaders := []string{
        "Connection",
        "Keep-Alive",
        "Proxy-Authenticate",
        "Proxy-Authorization",
        "Te",
        "Trailer",
        "Transfer-Encoding",
        "Upgrade",
    }
    
    header = strings.ToLower(header)
    for _, h := range hopByHopHeaders {
        if strings.ToLower(h) == header {
            return true
        }
    }
    return false
}

// removeHopByHopHeaders removes hop-by-hop headers from response
func removeHopByHopHeaders(headers http.Header) {
    hopByHopHeaders := []string{
        "Connection",
        "Keep-Alive",
        "Proxy-Authenticate",
        "Proxy-Authorization",
        "Te",
        "Trailer",
        "Transfer-Encoding",
        "Upgrade",
    }
    
    for _, h := range hopByHopHeaders {
        headers.Del(h)
    }
}

// getScheme returns the request scheme (http or https)
func getScheme(c *gin.Context) string {
    if c.Request.TLS != nil {
        return "https"
    }
    if scheme := c.Request.Header.Get("X-Forwarded-Proto"); scheme != "" {
        return scheme
    }
    return "http"
}

// ProxyWithRetry performs proxy request with retry logic (nginx-like upstream retry)
func ProxyWithRetry(c *gin.Context, client *http.Client, targetURL, method string, maxRetries int) error {
    var lastErr error
    
    for attempt := 0; attempt <= maxRetries; attempt++ {
        if attempt > 0 {
            // Exponential backoff
            backoff := time.Duration(attempt) * 100 * time.Millisecond
            time.Sleep(backoff)
            logger.Info("Retrying proxy request", "attempt", attempt, "url", targetURL)
        }
        
        lastErr = executeProxyRequest(c, client, targetURL, method, c.GetString("request_id"), c.GetString("tenant_id"))
        if lastErr == nil {
            return nil
        }
    }
    
    return fmt.Errorf("proxy request failed after %d attempts: %w", maxRetries, lastErr)
}
