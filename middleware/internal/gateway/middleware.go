package gateway

import (
    "fmt"
    "net/http"
    "strings"
    "time"

    "github.com/gin-gonic/gin"
    "github.com/google/uuid"
    "sanrats-middleware/pkg/logger"
)

// RequestIDMiddleware adds unique request ID
func RequestIDMiddleware() gin.HandlerFunc {
    return func(c *gin.Context) {
        requestID := c.GetHeader("X-Request-ID")
        if requestID == "" {
            requestID = uuid.New().String()
        }
        c.Set("request_id", requestID)
        c.Header("X-Request-ID", requestID)
        c.Next()
    }
}

// LoggerMiddleware logs HTTP requests with detailed information
func LoggerMiddleware() gin.HandlerFunc {
    return func(c *gin.Context) {
        start := time.Now()
        path := c.Request.URL.Path
        method := c.Request.Method
        requestID := c.GetString("request_id")
        tenantID := c.GetString("tenant_id")

        // Process request
        c.Next()

        duration := time.Since(start)
        status := c.Writer.Status()
        clientIP := c.ClientIP()
        userAgent := c.Request.UserAgent()
        
        // Log level based on status code
        logLevel := "info"
        if status >= 500 {
            logLevel = "error"
        } else if status >= 400 {
            logLevel = "warn"
        }

        logFields := []interface{}{
            "method", method,
            "path", path,
            "status", status,
            "duration_ms", duration.Milliseconds(),
            "client_ip", clientIP,
            "user_agent", userAgent,
            "request_id", requestID,
        }

        if tenantID != "" {
            logFields = append(logFields, "tenant_id", tenantID)
        }

        switch logLevel {
        case "error":
            logger.Error("HTTP Request", logFields...)
        case "warn":
            logger.Warn("HTTP Request", logFields...)
        default:
            logger.Info("HTTP Request", logFields...)
        }
    }
}

// CORSMiddleware handles CORS
func CORSMiddleware() gin.HandlerFunc {
    return func(c *gin.Context) {
        origin := c.Request.Header.Get("Origin")
        
        // Allow all origins in development
        // TODO: Configure allowed origins
        if origin != "" {
            c.Writer.Header().Set("Access-Control-Allow-Origin", origin)
        } else {
            c.Writer.Header().Set("Access-Control-Allow-Origin", "*")
        }
        
        c.Writer.Header().Set("Access-Control-Allow-Credentials", "true")
        c.Writer.Header().Set("Access-Control-Allow-Headers", 
            "Content-Type, Content-Length, Accept-Encoding, X-CSRF-Token, "+
            "Authorization, accept, origin, Cache-Control, X-Requested-With, "+
            "X-Tenant-ID, X-Request-ID")
        c.Writer.Header().Set("Access-Control-Allow-Methods", 
            "POST, OPTIONS, GET, PUT, DELETE, PATCH")
        c.Writer.Header().Set("Access-Control-Max-Age", "86400")

        if c.Request.Method == "OPTIONS" {
            c.AbortWithStatus(204)
            return
        }

        c.Next()
    }
}

// TenantContextMiddleware extracts tenant information
func TenantContextMiddleware() gin.HandlerFunc {
    return func(c *gin.Context) {
        // Try multiple sources for tenant ID
        tenantID := extractTenantID(c)
        
        if tenantID == "" {
            c.JSON(400, gin.H{"error": "Tenant ID is required"})
            c.Abort()
            return
        }

        c.Set("tenant_id", tenantID)
        c.Next()
    }
}

// AuthenticationMiddleware validates JWT tokens
func AuthenticationMiddleware(jwtSecret string) gin.HandlerFunc {
    return func(c *gin.Context) {
        // Skip authentication for health check and public routes
        if isPublicRoute(c.Request.URL.Path) {
            c.Next()
            return
        }

        token := extractToken(c)
        if token == "" {
            c.JSON(401, gin.H{"error": "Authorization token required"})
            c.Abort()
            return
        }

        // TODO: Implement JWT validation
        // For now, just pass through
        c.Set("user_id", "test-user")
        c.Next()
    }
}

// RateLimitMiddleware applies rate limiting
func RateLimitMiddleware(rateLimiter *RateLimiter, gc *GatewayConfig) gin.HandlerFunc {
    return func(c *gin.Context) {
        path := c.Request.URL.Path
        rule := gc.GetRateLimitRule(path)
        
        if rule != nil {
            tenantID := c.GetString("tenant_id")
            clientIP := c.ClientIP()
            
            // Create rate limit key (tenant + IP)
            key := fmt.Sprintf("%s:%s", tenantID, clientIP)
            
            allowed, err := rateLimiter.CheckLimit(c.Request.Context(), key, rule)
            if err != nil {
                logger.Error("Rate limit check failed", "error", err)
                c.Next()
                return
            }

            if !allowed {
                remaining, _ := rateLimiter.GetRemainingRequests(c.Request.Context(), key, rule)
                c.Header("X-RateLimit-Limit", fmt.Sprintf("%d", rule.RequestLimit))
                c.Header("X-RateLimit-Remaining", fmt.Sprintf("%d", remaining))
                c.Header("X-RateLimit-Reset", fmt.Sprintf("%d", rule.WindowSize))
                
                c.JSON(429, gin.H{
                    "error": "Rate limit exceeded",
                    "retry_after": rule.WindowSize,
                })
                c.Abort()
                return
            }
        }

        c.Next()
    }
}

// RequestSizeMiddleware limits request body size
func RequestSizeMiddleware(maxSize int64) gin.HandlerFunc {
    return func(c *gin.Context) {
        if c.Request.ContentLength > maxSize {
            c.JSON(413, gin.H{"error": "Request entity too large"})
            c.Abort()
            return
        }

        c.Request.Body = http.MaxBytesReader(c.Writer, c.Request.Body, maxSize)
        c.Next()
    }
}

// SecurityHeadersMiddleware adds security headers
func SecurityHeadersMiddleware() gin.HandlerFunc {
    return func(c *gin.Context) {
        c.Header("X-Content-Type-Options", "nosniff")
        c.Header("X-Frame-Options", "DENY")
        c.Header("X-XSS-Protection", "1; mode=block")
        c.Header("Strict-Transport-Security", "max-age=31536000; includeSubDomains")
        c.Next()
    }
}

// CompressionMiddleware handles response compression
func CompressionMiddleware() gin.HandlerFunc {
    return func(c *gin.Context) {
        // Check if client accepts gzip
        if !strings.Contains(c.Request.Header.Get("Accept-Encoding"), "gzip") {
            c.Next()
            return
        }

        // Skip compression for small responses
        // This is handled by gin's built-in middleware
        c.Next()
    }
}

// Helper functions

func extractTenantID(c *gin.Context) string {
    // 1. Try X-Tenant-ID header
    tenantID := c.GetHeader("X-Tenant-ID")
    if tenantID != "" {
        return tenantID
    }

    // 2. Try subdomain extraction
    host := c.Request.Host
    parts := strings.Split(host, ".")
    if len(parts) > 2 {
        return parts[0]
    }

    // 3. Try JWT token
    // TODO: Extract from JWT

    return ""
}

func extractToken(c *gin.Context) string {
    bearerToken := c.GetHeader("Authorization")
    if len(strings.Split(bearerToken, " ")) == 2 {
        return strings.Split(bearerToken, " ")[1]
    }
    return ""
}

func isPublicRoute(path string) bool {
    publicRoutes := []string{
        "/health",
        "/metrics",
        "/api/v1/auth/login",
        "/api/v1/auth/register",
    }

    for _, route := range publicRoutes {
        if strings.HasPrefix(path, route) {
            return true
        }
    }

    return false
}
