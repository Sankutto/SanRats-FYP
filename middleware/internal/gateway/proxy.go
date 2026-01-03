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
	"sanrats-middleware/internal/policy"
	"sanrats-middleware/pkg/cache"
	"sanrats-middleware/pkg/logger"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

// ProxyConfig holds the proxy configuration and dependencies
type ProxyConfig struct {
	Config                  *config.Config
	DB                      *gorm.DB
	Redis                   *cache.RedisClient
	Client                  *http.Client
	CircuitBreakerManager   *CircuitBreakerManager
	VersionDetector         *policy.VersionMismatchDetector
	PolicyValidator         *PolicyValidator
	ConfigValidator         *ConfigValidator
	CustomizationValidator  *CustomizationValidator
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
	
	// Initialize version mismatch detector
	var versionDetector *policy.VersionMismatchDetector
	if redis != nil && redis.GetClient() != nil {
		versionDetector = policy.NewVersionMismatchDetector(db, redis.GetClient())
	}
	
	// Initialize validators
	l, _ := zap.NewProduction()
	configValidator := NewConfigValidator(l)
	customizationValidator := NewCustomizationValidator(db, l)
	// Note: PolicyValidator requires OPA engine - initialize when available
	var policyValidator *PolicyValidator
	
	proxyConfig := &ProxyConfig{
		Config:                 cfg,
		DB:                     db,
		Redis:                  redis,
		Client:                 defaultClient,
		CircuitBreakerManager:  circuitBreakerManager,
		VersionDetector:        versionDetector,
		PolicyValidator:        policyValidator,
		ConfigValidator:        configValidator,
		CustomizationValidator: customizationValidator,
	}

	return func(c *gin.Context) {
		startTime := time.Now()
		
		// Extract context information
		tenantID := c.GetString("tenant_id")
		requestID := c.GetString("request_id")
		path := c.Request.URL.Path
		method := c.Request.Method

		// Extract customization ID and API version from headers if present
		customizationID := c.GetHeader("X-Customization-ID")
		apiVersion := c.GetHeader("X-API-Version")
		if apiVersion == "" {
			apiVersion = c.GetHeader("Accept-Version")
		}

		logger.Info("Proxy request received",
			"tenant_id", tenantID,
			"request_id", requestID,
			"method", method,
			"path", path,
		)

		// Validate tenant configuration
		if err := proxyConfig.ConfigValidator.ValidateTenantConfig(c, tenantID); err != nil {
			// Error response already sent by validator
			return
		}

		// Validate request against policies (if policy validator is configured)
		if proxyConfig.PolicyValidator != nil {
			if err := proxyConfig.PolicyValidator.ValidateRequest(c, tenantID); err != nil {
				// Error response already sent by validator
				return
			}
		}

		// Find matching route
		route, err := findRoute(proxyConfig.DB, path, method, tenantID)
		if err != nil {
			logger.Error("Failed to find route", "error", err, "path", path, "method", method)
			errorResp := models.NewErrorResponse(
				http.StatusNotFound,
				"ROUTE_NOT_FOUND",
				"No route configured for the requested path and method",
			).WithRequestID(requestID).WithDetails(map[string]interface{}{
				"path":   path,
				"method": method,
			})
			c.JSON(http.StatusNotFound, errorResp)
			return
		}

		// Validate route configuration
		if err := proxyConfig.ConfigValidator.ValidateRouteConfig(c, route); err != nil {
			// Error response already sent by validator
			return
		}

		// Validate customization access (CRITICAL: Must happen before version check)
		if len(route.RequiredCustomizationIDs) > 0 && !route.AllowWithoutCustomization {
			// Check if X-Customization-ID header is present
			if customizationID == "" {
				logger.Warn("Request missing required X-Customization-ID header",
					"tenant_id", tenantID,
					"route_id", route.ID,
					"required_customizations", route.RequiredCustomizationIDs,
				)
				errorResp := models.NewErrorResponse(
					http.StatusForbidden,
					"CUSTOMIZATION_HEADER_MISSING",
					"This endpoint requires X-Customization-ID header",
				).WithRequestID(requestID).WithDetails(map[string]interface{}{
					"required_customizations": route.RequiredCustomizationIDs,
					"required_action":         "Include X-Customization-ID header with one of the required customization IDs",
				})
				c.JSON(http.StatusForbidden, errorResp)
				return
			}

			// Check if the provided customization ID is in the route's required list
			customizationAllowed := false
			for _, required := range route.RequiredCustomizationIDs {
				if customizationID == required {
					customizationAllowed = true
					break
				}
			}

			if !customizationAllowed {
				logger.Warn("Request has invalid X-Customization-ID for this route",
					"tenant_id", tenantID,
					"route_id", route.ID,
					"provided_customization", customizationID,
					"required_customizations", route.RequiredCustomizationIDs,
				)
				errorResp := models.NewErrorResponse(
					http.StatusForbidden,
					"CUSTOMIZATION_NOT_ALLOWED_FOR_ROUTE",
					"The provided customization ID is not allowed for this endpoint",
				).WithRequestID(requestID).WithDetails(map[string]interface{}{
					"provided_customization":  customizationID,
					"required_customizations": route.RequiredCustomizationIDs,
					"required_action":         "Use one of the allowed customization IDs",
				})
				c.JSON(http.StatusForbidden, errorResp)
				return
			}

			// Validate that tenant has this specific customization
			if err := proxyConfig.CustomizationValidator.ValidateCustomizationAccess(c, tenantID, customizationID); err != nil {
				// Error response already sent by validator
				return
			}
		}

		// Check for version mismatches (only after customization is authorized)
		if proxyConfig.VersionDetector != nil && customizationID != "" {
			if err := proxyConfig.VersionDetector.CheckVersionMismatch(c.Request.Context(), tenantID, customizationID, apiVersion, path, method); err != nil {
				// Version mismatch detection logs but doesn't block (fail-open)
				// This is intentional - we want to track mismatches without disrupting service
			}
		}

		// Select backend using load balancing strategy
		backend, err := selectBackend(proxyConfig, route, tenantID)
		if err != nil {
			logger.Error("Failed to select backend", "error", err, "route_id", route.ID)
			errorResp := models.NewErrorResponse(
				http.StatusServiceUnavailable,
				"BACKEND_UNAVAILABLE",
				"No healthy backend servers available to handle this request",
			).WithRequestID(requestID).WithDetails(map[string]interface{}{
				"route_id": route.ID,
				"strategy": route.Strategy,
			})
			c.JSON(http.StatusServiceUnavailable, errorResp)
			return
		}

		// Validate backend configuration
		if err := proxyConfig.ConfigValidator.ValidateBackendConfig(c, backend); err != nil {
			// Error response already sent by validator
			return
		}

		// Validate API version compatibility if version is specified
		if apiVersion != "" {
			if err := proxyConfig.ConfigValidator.ValidateAPIVersion(c, backend, apiVersion); err != nil {
				// Error response already sent by validator
				return
			}
		}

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
		errorResp := models.NewErrorResponse(
			http.StatusServiceUnavailable,
			"CIRCUIT_BREAKER_OPEN",
			"Service temporarily unavailable due to repeated failures",
		).WithRequestID(requestID).WithDetails(map[string]interface{}{
			"backend":       backend.URL,
			"circuit_state": circuitBreaker.GetState().String(),
			"retry_after":   "60 seconds",
		})
		c.JSON(http.StatusServiceUnavailable, errorResp)
		return
	}		// Forward request to backend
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
				errorResp := models.NewErrorResponse(
					http.StatusBadGateway,
					"BACKEND_ERROR",
					"Backend server encountered an error while processing the request",
				).WithRequestID(requestID).WithDetails(map[string]interface{}{
					"backend": backend.URL,
					"error":   err.Error(),
				})
				c.JSON(http.StatusBadGateway, errorResp)
			}
			return
		}

		// Update backend success count
		backend.TotalRequests++
		
		logger.Info("Proxy request completed",
			"backend", backend.URL,
			"status", status,
			"duration_ms", duration.Milliseconds(),
		)
	}
}

// findRoute finds a matching route from database
func findRoute(db *gorm.DB, path, method, tenantID string) (*models.Route, error) {
	// Query using raw SQL and manual parsing of array
	type routeResult struct {
		ID          uuid.UUID
		TenantID    string
		PathPattern string
		Methods     string // PostgreSQL array as string
		Enabled     bool
		BackendID   uuid.UUID
		BackendPath string
		CreatedAt   time.Time
		UpdatedAt   time.Time
	}
	
	var result routeResult
	
	// Try exact match first - PostgreSQL array syntax
	err := db.Raw(`
		SELECT id, tenant_id, path_pattern, 
		       ARRAY_TO_STRING(methods, ',') as methods,
		       enabled, backend_id, backend_path,
		       created_at, updated_at
		FROM routes
		WHERE path_pattern = $1 
		AND $2 = ANY(methods)
		AND tenant_id = $3
		AND enabled = true
		LIMIT 1
	`, path, method, tenantID).Scan(&result).Error
	
	if err != nil {
		logger.Warn("Route not found", 
			"path", path,
			"method", method, 
			"tenant_id", tenantID,
			"error", err,
		)
		return nil, err
	}
	
	// Load backend if needed
	var backend *models.SimpleBackend
	if result.BackendID != uuid.Nil {
		backend = &models.SimpleBackend{}
		db.Where("id = ? AND enabled = true", result.BackendID).First(backend)
	}
	
	// Convert to old Route model for compatibility
	route := &models.Route{
		ID:                      result.ID.String(),
		Path:                    result.PathPattern,
		BackendPath:             result.BackendPath, // Path on backend service
		Method:                  method, // Use the requested method
		TenantID:                result.TenantID,
		IsActive:                result.Enabled,
		CreatedAt:               result.CreatedAt,
		UpdatedAt:               result.UpdatedAt,
		// Set reasonable defaults for timeout and retry config
		RequestTimeout:          30,  // 30 seconds
		ResponseTimeout:         30,  // 30 seconds
		MaxRetries:              3,
		RetryTimeout:            1,
		CircuitBreakerEnabled:   true,
		CircuitBreakerThreshold: 5,
		CircuitBreakerTimeout:   60,
		Strategy:                "round-robin",
	}
	
	// Convert backend if present
	if backend != nil {
		route.Backends = []models.Backend{{
			ID:        backend.ID.String(),
			Name:      backend.Name,
			URL:       backend.BaseURL,
			IsActive:  backend.Enabled,
			IsHealthy: backend.HealthStatus == "healthy", // Map health_status to IsHealthy
		}}
	}
	
	return route, nil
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
	// Build target URL - use backend_path from route if available, otherwise use request path
	targetPath := route.BackendPath
	if targetPath == "" {
		targetPath = c.Request.URL.Path
	}
	
	targetURL, err := buildTargetURL(backend.URL, targetPath, c.Request.URL, false)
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
func buildTargetURL(backendURL string, targetPath string, reqURL *url.URL, stripPrefix bool) (string, error) {
	backend, err := url.Parse(backendURL)
	if err != nil {
		return "", err
	}

	path := targetPath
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
