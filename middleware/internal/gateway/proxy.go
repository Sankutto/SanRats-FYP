package gateway

import (
	"bytes"
	"context"
	"fmt"
	"io"
	"math/rand"
	"net/http"
	"net/url"
	"strings"
	"sync/atomic"
	"time"

	"sanrats-middleware/internal/config"
	"sanrats-middleware/internal/models"
	"sanrats-middleware/internal/observability"
	"sanrats-middleware/internal/resolution"
	"sanrats-middleware/pkg/cache"
	"sanrats-middleware/pkg/logger"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"gorm.io/gorm"
)

// ProxyConfig holds the proxy configuration and dependencies
type ProxyConfig struct {
	Config                *config.Config
	DB                    *gorm.DB
	Redis                 *cache.RedisClient
	Client                *http.Client
	CircuitBreakerManager *CircuitBreakerManager
	VersionResolver       *resolution.VersionResolver
	BackendSelector       *resolution.BackendSelector
}

// RoundRobinCounter holds round-robin state per route
type RoundRobinCounter struct {
	counter uint64
}

var (
	// Global round-robin counters per route
	roundRobinCounters = make(map[string]*RoundRobinCounter)
	
	// HTTP client with connection pooling
	defaultClient = &http.Client{
		Timeout: 30 * time.Second,
		Transport: &http.Transport{
			MaxIdleConns:        100,
			MaxIdleConnsPerHost: 100,
			IdleConnTimeout:     90 * time.Second,
			DisableKeepAlives:   false,
			DisableCompression:  false,
		},
	}
)

// ProxyHandler creates a reverse proxy handler
func ProxyHandler(cfg *config.Config, db *gorm.DB, redis *cache.RedisClient) gin.HandlerFunc {
	// Initialize circuit breaker manager
	circuitBreakerManager := NewCircuitBreakerManager(CircuitBreakerConfig{
		MaxFailures:     5,                  // Open circuit after 5 consecutive failures
		Timeout:         60 * time.Second,   // Stay open for 60 seconds
		ResetTimeout:    10 * time.Second,   // Reset failure count after 10 seconds of success
		HalfOpenMaxReqs: 3,                  // Need 3 successful requests to close circuit
	})
	
	// Initialize version resolution components
	versionResolver := resolution.NewVersionResolver(db, redis)
	backendSelector := resolution.NewBackendSelector(db)
	
	proxyConfig := &ProxyConfig{
		Config:                cfg,
		DB:                    db,
		Redis:                 redis,
		Client:                defaultClient,
		CircuitBreakerManager: circuitBreakerManager,
		VersionResolver:       versionResolver,
		BackendSelector:       backendSelector,
	}

	return func(c *gin.Context) {
		startTime := time.Now()
		
		// Extract context information
		tenantIDStr := c.GetString("tenant_id")
		requestID := c.GetString("request_id")
		originalPath := c.Request.URL.Path
		method := c.Request.Method

		// Parse tenant ID
		var tenantID uuid.UUID
		var parseErr error
		if tenantIDStr != "" {
			tenantID, parseErr = uuid.Parse(tenantIDStr)
			if parseErr != nil {
				logger.Warn("Invalid tenant ID format", "tenant_id", tenantIDStr, "error", parseErr)
				// Generate a temporary UUID for invalid tenant IDs
				tenantID = uuid.New()
			}
		} else {
			// Generate tenant ID if not provided
			tenantID = uuid.New()
		}

		// **VERSION NEGOTIATION**
		// Resolve API version from multiple sources (URL > Header > Tenant Config > Default)
		versionInfo, err := proxyConfig.VersionResolver.ResolveVersion(c, tenantID)
		if err != nil {
			logger.Error("Version resolution failed", "error", err)
			c.JSON(http.StatusBadRequest, gin.H{
				"error":      "invalid API version",
				"message":    err.Error(),
				"request_id": requestID,
			})
			return
		}

		// Get clean path (remove version prefix if present in URL)
		path := proxyConfig.VersionResolver.GetCleanPath(originalPath)

		logger.Info("Proxy request with version",
			"tenant_id", tenantID.String(),
			"request_id", requestID,
			"method", method,
			"original_path", originalPath,
			"clean_path", path,
			"version", versionInfo.Version,
			"version_source", versionInfo.Source,
		)

		// Add version info to response headers
		c.Header("X-API-Version", versionInfo.Version)
		c.Header("X-Version-Source", string(versionInfo.Source))
		if versionInfo.IsDeprecated {
			c.Header("X-API-Deprecated", "true")
			c.Header("Warning", fmt.Sprintf("299 - \"API version %s is deprecated\"", versionInfo.Version))
		}

		// Find matching route
		route, err := findRoute(proxyConfig.DB, path, method, tenantIDStr)
		if err != nil {
			logger.Error("Failed to find route", "error", err, "path", path, "method", method)
			
			// Track version usage (error case)
			_ = proxyConfig.VersionResolver.TrackVersionUsage(tenantID, versionInfo.Version, "unknown", true)
			
			c.JSON(http.StatusNotFound, gin.H{
				"error":      "route not found",
				"path":       path,
				"method":     method,
				"version":    versionInfo.Version,
				"request_id": requestID,
			})
			return
		}

		// **VERSION-AWARE BACKEND SELECTION**
		// Filter backends by version compatibility
		compatibleBackends, err := proxyConfig.BackendSelector.SelectBackend(route, versionInfo)
		if err != nil {
			logger.Error("No version-compatible backends", "error", err, "version", versionInfo.Version)
			
			// Track version usage (error case)
			_ = proxyConfig.VersionResolver.TrackVersionUsage(tenantID, versionInfo.Version, route.Path, true)
			
			c.JSON(http.StatusServiceUnavailable, gin.H{
				"error":      "no compatible backends available",
				"version":    versionInfo.Version,
				"message":    err.Error(),
				"request_id": requestID,
			})
			return
		}

		// Update route backends with filtered compatible backends
		route.Backends = compatibleBackends

		// Select backend using load balancing strategy
		backend, err := selectBackend(proxyConfig, route, tenantIDStr)
		if err != nil {
			logger.Error("Failed to select backend", "error", err, "route_id", route.ID)
			c.JSON(http.StatusServiceUnavailable, gin.H{
				"error":      "backend selection failed",
				"request_id": requestID,
			})
			return
		}

		// Track active connection
		backend.ActiveConnections++
		defer func() { backend.ActiveConnections-- }()

		// Execute request through circuit breaker
		var requestErr error
		circuitBreaker := proxyConfig.CircuitBreakerManager.GetBreaker(backend.URL)
		
		err = circuitBreaker.Call(func() error {
			requestErr = forwardRequest(c, proxyConfig, route, backend, requestID)
			
			// Consider 5xx errors as failures for circuit breaker
			if requestErr == nil && c.Writer.Status() >= 500 {
				return fmt.Errorf("backend returned 5xx status: %d", c.Writer.Status())
			}
			
			return requestErr
		})
		
		// Check if circuit breaker rejected the request
		if err != nil && strings.Contains(err.Error(), "circuit breaker is OPEN") {
			logger.Warn("Circuit breaker rejected request",
				"backend", backend.URL,
				"circuit_state", circuitBreaker.GetState(),
			)
			c.JSON(http.StatusServiceUnavailable, gin.H{
				"error":      "service temporarily unavailable",
				"message":    "backend circuit breaker is open",
				"request_id": requestID,
			})
			return
		}

		// Forward request to backend
		err = requestErr
		
		// Record metrics
		duration := time.Since(startTime)
		status := c.Writer.Status()
		
		observability.RecordHTTPRequest(method, path, status, duration.Seconds())
		
		if err != nil {
			logger.Error("Proxy request failed",
				"error", err,
				"backend", backend.URL,
				"duration_ms", duration.Milliseconds(),
			)
			
			// Update backend failure count
			backend.FailedRequests++
			
			if c.Writer.Status() == 0 {
				c.JSON(http.StatusBadGateway, gin.H{
					"error":      "backend error",
					"message":    err.Error(),
					"request_id": requestID,
				})
			}
			return
		}

		// Update backend success count
		backend.TotalRequests++
		
		// **TRACK VERSION USAGE**
		isError := status >= 400
		serviceName := route.Path
		_ = proxyConfig.VersionResolver.TrackVersionUsage(tenantID, versionInfo.Version, serviceName, isError)
		
		logger.Info("Proxy request completed",
			"backend", backend.URL,
			"status", status,
			"duration_ms", duration.Milliseconds(),
			"version", versionInfo.Version,
			"tenant_id", tenantID.String(),
		)
	}
}

// findRoute finds a matching route from database
func findRoute(db *gorm.DB, path, method, tenantID string) (*models.Route, error) {
	var route models.Route
	
	// Try exact match first
	err := db.Where("path = ? AND method = ? AND tenant_id = ? AND is_active = ?",
		path, method, tenantID, true).
		Preload("Backends", "is_active = ? AND is_healthy = ?", true, true).
		First(&route).Error
	
	if err == nil {
		return &route, nil
	}
	
	// Try wildcard match (e.g., /api/*)
	err = db.Where("path LIKE ? AND method = ? AND tenant_id = ? AND is_active = ?",
		path+"%", method, tenantID, true).
		Preload("Backends", "is_active = ? AND is_healthy = ?", true, true).
		First(&route).Error
	
	if err == nil {
		return &route, nil
	}
	
	// Try global route (no tenant)
	err = db.Where("path = ? AND method = ? AND (tenant_id = '' OR tenant_id IS NULL) AND is_active = ?",
		path, method, true).
		Preload("Backends", "is_active = ? AND is_healthy = ?", true, true).
		First(&route).Error
	
	return &route, err
}

// selectBackend selects a backend using the configured strategy
func selectBackend(cfg *ProxyConfig, route *models.Route, tenantID string) (*models.Backend, error) {
	healthyBackends := getHealthyBackends(route.Backends)
	
	if len(healthyBackends) == 0 {
		return nil, fmt.Errorf("no healthy backends available")
	}
	
	// Filter out backends with open circuits
	availableBackends := filterBackendsByCircuitState(cfg.CircuitBreakerManager, healthyBackends)
	
	if len(availableBackends) == 0 {
		// All circuits are open, log and try anyway (circuit may transition to half-open)
		logger.Warn("All backend circuits are open, attempting with healthy backends")
		availableBackends = healthyBackends
	}

	switch route.Strategy {
	case "least-connections":
		return selectLeastConnections(availableBackends), nil
	case "weighted":
		return selectWeighted(availableBackends), nil
	case "round-robin":
		fallthrough
	default:
		return selectRoundRobin(route.ID, availableBackends), nil
	}
}

// getHealthyBackends filters backends by health status
func getHealthyBackends(backends []models.Backend) []models.Backend {
	healthy := make([]models.Backend, 0)
	for _, backend := range backends {
		if backend.IsActive && backend.IsHealthy {
			healthy = append(healthy, backend)
		}
	}
	return healthy
}

// filterBackendsByCircuitState filters out backends with open circuit breakers
func filterBackendsByCircuitState(manager *CircuitBreakerManager, backends []models.Backend) []models.Backend {
	available := make([]models.Backend, 0)
	for _, backend := range backends {
		cb := manager.GetBreaker(backend.URL)
		state := cb.GetState()
		
		// Allow backends that are closed or half-open
		// Half-open backends need to be tested to see if they've recovered
		if state == StateClosed || state == StateHalfOpen {
			available = append(available, backend)
		} else {
			logger.Debug("Skipping backend with open circuit",
				"backend", backend.URL,
				"circuit_state", state,
			)
		}
	}
	return available
}

// selectRoundRobin selects backend using round-robin
func selectRoundRobin(routeID string, backends []models.Backend) *models.Backend {
	if _, exists := roundRobinCounters[routeID]; !exists {
		roundRobinCounters[routeID] = &RoundRobinCounter{}
	}
	
	counter := roundRobinCounters[routeID]
	index := atomic.AddUint64(&counter.counter, 1) % uint64(len(backends))
	
	return &backends[index]
}

// selectLeastConnections selects backend with least active connections
func selectLeastConnections(backends []models.Backend) *models.Backend {
	if len(backends) == 0 {
		return nil
	}
	
	selected := &backends[0]
	minConnections := backends[0].ActiveConnections
	
	for i := 1; i < len(backends); i++ {
		if backends[i].ActiveConnections < minConnections {
			selected = &backends[i]
			minConnections = backends[i].ActiveConnections
		}
	}
	
	return selected
}

// selectWeighted selects backend using weighted round-robin
func selectWeighted(backends []models.Backend) *models.Backend {
	totalWeight := 0
	for _, backend := range backends {
		totalWeight += backend.Weight
	}
	
	if totalWeight == 0 {
		return &backends[0]
	}
	
	// Use proper random selection based on weights
	target := rand.Intn(totalWeight)
	cumulative := 0
	
	for i := range backends {
		cumulative += backends[i].Weight
		if target < cumulative {
			return &backends[i]
		}
	}
	
	return &backends[0]
}

// forwardRequest forwards the request to the selected backend
func forwardRequest(c *gin.Context, cfg *ProxyConfig, route *models.Route, backend *models.Backend, requestID string) error {
	// Build target URL
	targetURL, err := buildTargetURL(backend.URL, c.Request.URL, route.StripPrefix)
	if err != nil {
		return fmt.Errorf("failed to build target URL: %w", err)
	}

	// Read request body
	var bodyBytes []byte
	if c.Request.Body != nil {
		bodyBytes, err = io.ReadAll(c.Request.Body)
		if err != nil {
			return fmt.Errorf("failed to read request body: %w", err)
		}
		c.Request.Body = io.NopCloser(bytes.NewBuffer(bodyBytes))
	}

	// Create backend request
	ctx, cancel := context.WithTimeout(context.Background(), time.Duration(route.RequestTimeout)*time.Second)
	defer cancel()

	backendReq, err := http.NewRequestWithContext(ctx, c.Request.Method, targetURL, bytes.NewReader(bodyBytes))
	if err != nil {
		return fmt.Errorf("failed to create backend request: %w", err)
	}

	// Copy headers
	copyHeaders(backendReq.Header, c.Request.Header)
	
	// Add proxy headers
	backendReq.Header.Set("X-Forwarded-For", c.ClientIP())
	backendReq.Header.Set("X-Forwarded-Proto", c.Request.URL.Scheme)
	backendReq.Header.Set("X-Forwarded-Host", c.Request.Host)
	backendReq.Header.Set("X-Real-IP", c.ClientIP())
	backendReq.Header.Set("X-Request-ID", requestID)
	
	// Add tenant header
	if tenantID := c.GetString("tenant_id"); tenantID != "" {
		backendReq.Header.Set("X-Tenant-ID", tenantID)
	}

	// Execute request
	resp, err := cfg.Client.Do(backendReq)
	if err != nil {
		return fmt.Errorf("backend request failed: %w", err)
	}
	defer resp.Body.Close()

	// Copy response headers
	for key, values := range resp.Header {
		for _, value := range values {
			c.Writer.Header().Add(key, value)
		}
	}

	// Set response status
	c.Status(resp.StatusCode)

	// Copy response body
	_, err = io.Copy(c.Writer, resp.Body)
	if err != nil {
		return fmt.Errorf("failed to copy response body: %w", err)
	}

	return nil
}

// buildTargetURL builds the target backend URL
func buildTargetURL(backendURL string, reqURL *url.URL, stripPrefix bool) (string, error) {
	backend, err := url.Parse(backendURL)
	if err != nil {
		return "", err
	}

	path := reqURL.Path
	if stripPrefix {
		// Strip first path segment (e.g., /api)
		parts := strings.SplitN(path, "/", 3)
		if len(parts) >= 3 {
			path = "/" + parts[2]
		}
	}

	target := *backend
	target.Path = path
	target.RawQuery = reqURL.RawQuery

	return target.String(), nil
}

// copyHeaders copies HTTP headers, excluding hop-by-hop headers
func copyHeaders(dst, src http.Header) {
	// Hop-by-hop headers that should not be forwarded
	hopByHopHeaders := map[string]bool{
		"Connection":          true,
		"Keep-Alive":          true,
		"Proxy-Authenticate":  true,
		"Proxy-Authorization": true,
		"Te":                  true,
		"Trailers":            true,
		"Transfer-Encoding":   true,
		"Upgrade":             true,
	}

	for key, values := range src {
		if hopByHopHeaders[key] {
			continue
		}
		for _, value := range values {
			dst.Add(key, value)
		}
	}
}
