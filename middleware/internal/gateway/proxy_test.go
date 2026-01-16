package gateway

import (
	"encoding/json"
	"fmt"
	"net/http"
	"net/http/httptest"
	"testing"

	"sanrats-middleware/internal/config"
	"sanrats-middleware/internal/models"

	"github.com/gin-gonic/gin"
	"github.com/stretchr/testify/assert"
)

func init() {
	gin.SetMode(gin.TestMode)
}

// Mock backend server that simulates various responses
func createMockBackend(handler func(w http.ResponseWriter, r *http.Request)) *httptest.Server {
	return httptest.NewServer(http.HandlerFunc(handler))
}

// createTestRouteWithBackends creates a test route with mock backends (no DB)
func createTestRouteWithBackends(backends []models.Backend) *models.Route {
	return &models.Route{
		ID:              "test-route-1",
		Path:            "/api/users",
		Method:          "GET",
		Strategy:        "round-robin",
		StripPrefix:     false,
		MaxRetries:      3,
		RequestTimeout:  30,
		ResponseTimeout: 30,
		IsActive:        true,
		Backends:        backends,
	}
}

// TestProxyBasicFlowWithMockBackend tests proxy with a real HTTP backend (no DB)
func TestProxyBasicFlowWithMockBackend(t *testing.T) {
	// Create mock backend
	backend := createMockBackend(func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("X-Backend-Response", "true")
		json.NewEncoder(w).Encode(map[string]string{
			"status":  "success",
			"message": "Backend response",
		})
	})
	defer backend.Close()

	// Create route with the mock backend
	route := &models.Route{
		ID:             "test-route",
		Path:           "/api/users",
		Method:         "GET",
		Strategy:       "round-robin",
		RequestTimeout: 30,
		IsActive:       true,
		Backends: []models.Backend{
			{
				ID:        "backend-1",
				URL:       backend.URL,
				IsActive:  true,
				IsHealthy: true,
				Weight:    1,
			},
		},
	}

	// Test backend selection
	proxyConfig := &ProxyConfig{
		Client:                defaultClient,
		CircuitBreakerManager: NewCircuitBreakerManager(CircuitBreakerConfig{}),
	}
	selectedBackend, err := selectBackend(proxyConfig, route, "")
	assert.NoError(t, err)
	assert.NotNil(t, selectedBackend)
	assert.Equal(t, backend.URL, selectedBackend.URL)

	// Test direct HTTP request to backend
	resp, err := http.Get(backend.URL)
	assert.NoError(t, err)
	assert.Equal(t, 200, resp.StatusCode)

	var result map[string]string
	json.NewDecoder(resp.Body).Decode(&result)
	assert.Equal(t, "success", result["status"])
}

// TestProxyWithTenantContext tests proxy with tenant isolation
func TestLoadBalancerRoundRobin(t *testing.T) {
	// Create route with 3 backends
	route := &models.Route{
		ID:       "test-route",
		Strategy: "round-robin",
		Backends: []models.Backend{
			{ID: "backend-1", URL: "http://backend1:8081", IsActive: true, IsHealthy: true, Weight: 1},
			{ID: "backend-2", URL: "http://backend2:8082", IsActive: true, IsHealthy: true, Weight: 1},
			{ID: "backend-3", URL: "http://backend3:8083", IsActive: true, IsHealthy: true, Weight: 1},
		},
	}

	// Test round-robin selection
	proxyConfig := &ProxyConfig{
		Client:                defaultClient,
		CircuitBreakerManager: NewCircuitBreakerManager(CircuitBreakerConfig{}),
	}
	results := make(map[string]int)
	for i := 0; i < 9; i++ {
		backend, err := selectBackend(proxyConfig, route, "")
		assert.NoError(t, err)
		assert.NotNil(t, backend)
		results[backend.ID]++
	}

	// Each backend should be selected 3 times (9 requests / 3 backends)
	assert.Equal(t, 3, results["backend-1"])
	assert.Equal(t, 3, results["backend-2"])
	assert.Equal(t, 3, results["backend-3"])
}

// TestLoadBalancerLeastConnections tests least-connections strategy
func TestLoadBalancerLeastConnections(t *testing.T) {
	// Create route with 3 backends
	backends := []models.Backend{
		{ID: "backend-1", URL: "http://backend1:8081", IsActive: true, IsHealthy: true, ActiveConnections: 5},
		{ID: "backend-2", URL: "http://backend2:8082", IsActive: true, IsHealthy: true, ActiveConnections: 2},
		{ID: "backend-3", URL: "http://backend3:8083", IsActive: true, IsHealthy: true, ActiveConnections: 8},
	}

	route := &models.Route{
		ID:       "test-route",
		Strategy: "least-connections",
		Backends: backends,
	}

	// Should select backend-2 (2 connections - least)
	proxyConfig := &ProxyConfig{
		Client:                defaultClient,
		CircuitBreakerManager: NewCircuitBreakerManager(CircuitBreakerConfig{}),
	}
	backend, err := selectBackend(proxyConfig, route, "")
	assert.NoError(t, err)
	assert.Equal(t, "backend-2", backend.ID)
	assert.Equal(t, 2, backend.ActiveConnections)
}

// TestLoadBalancerWeighted tests weighted strategy
func TestLoadBalancerWeighted(t *testing.T) {
	route := &models.Route{
		ID:       "test-route",
		Strategy: "weighted",
		Backends: []models.Backend{
			{ID: "backend-1", URL: "http://backend1:8081", IsActive: true, IsHealthy: true, Weight: 5},
			{ID: "backend-2", URL: "http://backend2:8082", IsActive: true, IsHealthy: true, Weight: 3},
			{ID: "backend-3", URL: "http://backend3:8083", IsActive: true, IsHealthy: true, Weight: 2},
		},
	}

	// Test weighted selection (backend-1 should be selected more often)
	proxyConfig := &ProxyConfig{
		Client:                defaultClient,
		CircuitBreakerManager: NewCircuitBreakerManager(CircuitBreakerConfig{}),
	}
	results := make(map[string]int)
	for i := 0; i < 1000; i++ { // Increased iterations for better statistical distribution
		backend, err := selectBackend(proxyConfig, route, "")
		assert.NoError(t, err)
		results[backend.ID]++
	}

	// backend-1 should have more selections due to higher weight (5:3:2 ratio)
	// With 1000 iterations, expect roughly: backend-1=500, backend-2=300, backend-3=200
	assert.True(t, results["backend-1"] > 400, "backend-1 should have ~500 selections, got %d", results["backend-1"])
	assert.True(t, results["backend-2"] > 200, "backend-2 should have ~300 selections, got %d", results["backend-2"])
	assert.True(t, results["backend-3"] > 100, "backend-3 should have ~200 selections, got %d", results["backend-3"])

	// Verify ordering: backend-1 > backend-2 > backend-3
	assert.True(t, results["backend-1"] > results["backend-2"])
	assert.True(t, results["backend-2"] > results["backend-3"])
}

// TestLoadBalancerHealthyBackends tests filtering of unhealthy backends
func TestLoadBalancerHealthyBackends(t *testing.T) {
	backends := []models.Backend{
		{ID: "backend-1", URL: "http://backend1:8081", IsActive: true, IsHealthy: false}, // Unhealthy
		{ID: "backend-2", URL: "http://backend2:8082", IsActive: false, IsHealthy: true}, // Inactive
		{ID: "backend-3", URL: "http://backend3:8083", IsActive: true, IsHealthy: true},  // Healthy
		{ID: "backend-4", URL: "http://backend4:8084", IsActive: true, IsHealthy: true},  // Healthy
	}

	healthy := getHealthyBackends(backends)

	// Should only return 2 healthy backends
	assert.Equal(t, 2, len(healthy))
	assert.Equal(t, "backend-3", healthy[0].ID)
	assert.Equal(t, "backend-4", healthy[1].ID)
}

// TestProxyWithTenantContext tests proxy with tenant isolation
func TestProxyWithTenantContext(t *testing.T) {
	backend := createMockBackend(func(w http.ResponseWriter, r *http.Request) {
		// Verify tenant header was forwarded
		tenantID := r.Header.Get("X-Tenant-ID")
		json.NewEncoder(w).Encode(map[string]string{
			"tenant_id": tenantID,
			"message":   "Tenant-aware response",
		})
	})
	defer backend.Close()

	route := createTestRouteWithBackends([]models.Backend{
		{ID: "backend-1", URL: backend.URL, IsActive: true, IsHealthy: true, Weight: 100},
	})

	router := gin.New()
	// Use direct backend selection for unit test
	handler := func(c *gin.Context) {
		proxyConfig := &ProxyConfig{
			Client:                defaultClient,
			CircuitBreakerManager: NewCircuitBreakerManager(CircuitBreakerConfig{}),
		}
		backend, _ := selectBackend(proxyConfig, route, "")
		if backend == nil {
			c.JSON(http.StatusServiceUnavailable, gin.H{"error": "no backend"})
			return
		}
		req, _ := http.NewRequest(c.Request.Method, backend.URL+c.Request.URL.Path, c.Request.Body)
		copyHeaders(req.Header, c.Request.Header)
		resp, err := defaultClient.Do(req)
		if err != nil {
			c.JSON(http.StatusBadGateway, gin.H{"error": err.Error()})
			return
		}
		defer resp.Body.Close()
		c.DataFromReader(resp.StatusCode, resp.ContentLength, resp.Header.Get("Content-Type"), resp.Body, nil)
	}
	router.GET("/api/users", handler)

	tests := []struct {
		name       string
		tenantID   string
		wantStatus int
	}{
		{
			name:       "Request with tenant ID",
			tenantID:   "tenant-123",
			wantStatus: http.StatusOK,
		},
		{
			name:       "Request with different tenant",
			tenantID:   "tenant-456",
			wantStatus: http.StatusOK,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			req := httptest.NewRequest("GET", "/api/users", nil)
			req.Header.Set("X-Tenant-ID", tt.tenantID)
			w := httptest.NewRecorder()

			router.ServeHTTP(w, req)

			assert.Equal(t, tt.wantStatus, w.Code)

			var resp map[string]string
			json.NewDecoder(w.Body).Decode(&resp)
			assert.Equal(t, tt.tenantID, resp["tenant_id"])
		})
	}
}

// TestProxyMethodsAndHeaders tests various HTTP methods and header forwarding
func TestProxyMethodsAndHeaders(t *testing.T) {
	backend := createMockBackend(func(w http.ResponseWriter, r *http.Request) {
		json.NewEncoder(w).Encode(map[string]interface{}{
			"method":        r.Method,
			"custom_header": r.Header.Get("X-Custom-Header"),
			"content_type":  r.Header.Get("Content-Type"),
			"authorization": r.Header.Get("Authorization"),
		})
	})
	defer backend.Close()

	route := createTestRouteWithBackends([]models.Backend{
		{ID: "backend-1", URL: backend.URL, IsActive: true, IsHealthy: true, Weight: 100},
	})

	router := gin.New()
	handler := func(c *gin.Context) {
		proxyConfig := &ProxyConfig{
			Client:                defaultClient,
			CircuitBreakerManager: NewCircuitBreakerManager(CircuitBreakerConfig{}),
		}
		backend, _ := selectBackend(proxyConfig, route, "")
		if backend == nil {
			c.JSON(http.StatusServiceUnavailable, gin.H{"error": "no backend"})
			return
		}
		req, _ := http.NewRequest(c.Request.Method, backend.URL+c.Request.URL.Path, c.Request.Body)
		copyHeaders(req.Header, c.Request.Header)
		resp, err := defaultClient.Do(req)
		if err != nil {
			c.JSON(http.StatusBadGateway, gin.H{"error": err.Error()})
			return
		}
		defer resp.Body.Close()
		c.DataFromReader(resp.StatusCode, resp.ContentLength, resp.Header.Get("Content-Type"), resp.Body, nil)
	}

	router.GET("/api/users", handler)
	router.POST("/api/users", handler)
	router.PUT("/api/users", handler)
	router.DELETE("/api/users", handler)

	tests := []struct {
		name          string
		method        string
		customHeader  string
		authorization string
		wantStatus    int
	}{
		{
			name:          "GET with custom headers",
			method:        "GET",
			customHeader:  "test-value",
			authorization: "Bearer token123",
			wantStatus:    http.StatusOK,
		},
		{
			name:          "POST with headers",
			method:        "POST",
			customHeader:  "post-value",
			authorization: "Bearer token456",
			wantStatus:    http.StatusOK,
		},
		{
			name:         "PUT request",
			method:       "PUT",
			customHeader: "put-value",
			wantStatus:   http.StatusOK,
		},
		{
			name:         "DELETE request",
			method:       "DELETE",
			customHeader: "delete-value",
			wantStatus:   http.StatusOK,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			req := httptest.NewRequest(tt.method, "/api/users", nil)
			req.Header.Set("X-Custom-Header", tt.customHeader)
			if tt.authorization != "" {
				req.Header.Set("Authorization", tt.authorization)
			}
			w := httptest.NewRecorder()

			router.ServeHTTP(w, req)

			assert.Equal(t, tt.wantStatus, w.Code)

			var resp map[string]interface{}
			json.NewDecoder(w.Body).Decode(&resp)
			assert.Equal(t, tt.method, resp["method"])
			assert.Equal(t, tt.customHeader, resp["custom_header"])
		})
	}
}

// TestProxyErrorHandling tests error scenarios
func TestProxyErrorHandling(t *testing.T) {
	tests := []struct {
		name            string
		backendHandler  func(w http.ResponseWriter, r *http.Request)
		expectedStatus  int
		expectedErrCode string
	}{
		{
			name: "Backend returns 500",
			backendHandler: func(w http.ResponseWriter, r *http.Request) {
				w.WriteHeader(http.StatusInternalServerError)
				json.NewEncoder(w).Encode(map[string]string{
					"error": "Internal server error",
				})
			},
			expectedStatus: http.StatusInternalServerError,
		},
		{
			name: "Backend returns 404",
			backendHandler: func(w http.ResponseWriter, r *http.Request) {
				w.WriteHeader(http.StatusNotFound)
				json.NewEncoder(w).Encode(map[string]string{
					"error": "Not found",
				})
			},
			expectedStatus: http.StatusNotFound,
		},
		{
			name: "Backend returns 403",
			backendHandler: func(w http.ResponseWriter, r *http.Request) {
				w.WriteHeader(http.StatusForbidden)
				json.NewEncoder(w).Encode(map[string]string{
					"error": "Forbidden",
				})
			},
			expectedStatus: http.StatusForbidden,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			backend := createMockBackend(tt.backendHandler)
			defer backend.Close()

			route := createTestRouteWithBackends([]models.Backend{
				{ID: "backend-1", URL: backend.URL, IsActive: true, IsHealthy: true, Weight: 100},
			})

			router := gin.New()
			handler := func(c *gin.Context) {
				proxyConfig := &ProxyConfig{
					Client:                defaultClient,
					CircuitBreakerManager: NewCircuitBreakerManager(CircuitBreakerConfig{}),
				}
				backend, _ := selectBackend(proxyConfig, route, "")
				if backend == nil {
					c.JSON(http.StatusServiceUnavailable, gin.H{"error": "no backend"})
					return
				}
				req, _ := http.NewRequest(c.Request.Method, backend.URL+c.Request.URL.Path, c.Request.Body)
				copyHeaders(req.Header, c.Request.Header)
				resp, err := defaultClient.Do(req)
				if err != nil {
					c.JSON(http.StatusBadGateway, gin.H{"error": err.Error()})
					return
				}
				defer resp.Body.Close()
				c.DataFromReader(resp.StatusCode, resp.ContentLength, resp.Header.Get("Content-Type"), resp.Body, nil)
			}
			router.GET("/api/users", handler)

			req := httptest.NewRequest("GET", "/api/users", nil)
			w := httptest.NewRecorder()

			router.ServeHTTP(w, req)

			assert.Equal(t, tt.expectedStatus, w.Code)
		})
	}
}

// TestProxyRequestIDPropagation tests X-Request-ID header forwarding
func TestProxyRequestIDPropagation(t *testing.T) {
	backend := createMockBackend(func(w http.ResponseWriter, r *http.Request) {
		requestID := r.Header.Get("X-Request-ID")
		w.Header().Set("X-Request-ID", requestID)
		json.NewEncoder(w).Encode(map[string]string{
			"request_id": requestID,
		})
	})
	defer backend.Close()

	route := createTestRouteWithBackends([]models.Backend{
		{ID: "backend-1", URL: backend.URL, IsActive: true, IsHealthy: true, Weight: 100},
	})

	router := gin.New()
	router.Use(RequestIDMiddleware())
	handler := func(c *gin.Context) {
		proxyConfig := &ProxyConfig{
			Client:                defaultClient,
			CircuitBreakerManager: NewCircuitBreakerManager(CircuitBreakerConfig{}),
		}
		backend, _ := selectBackend(proxyConfig, route, "")
		if backend == nil {
			c.JSON(http.StatusServiceUnavailable, gin.H{"error": "no backend"})
			return
		}
		req, _ := http.NewRequest(c.Request.Method, backend.URL+c.Request.URL.Path, c.Request.Body)
		copyHeaders(req.Header, c.Request.Header)
		resp, err := defaultClient.Do(req)
		if err != nil {
			c.JSON(http.StatusBadGateway, gin.H{"error": err.Error()})
			return
		}
		defer resp.Body.Close()
		c.DataFromReader(resp.StatusCode, resp.ContentLength, resp.Header.Get("Content-Type"), resp.Body, nil)
	}
	router.GET("/api/users", handler)

	tests := []struct {
		name              string
		providedRequestID string
		expectGenerated   bool
	}{
		{
			name:              "With provided request ID",
			providedRequestID: "req-123-456",
			expectGenerated:   false,
		},
		{
			name:              "Without request ID (should generate)",
			providedRequestID: "",
			expectGenerated:   true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			req := httptest.NewRequest("GET", "/api/users", nil)
			if tt.providedRequestID != "" {
				req.Header.Set("X-Request-ID", tt.providedRequestID)
			}
			w := httptest.NewRecorder()

			router.ServeHTTP(w, req)

			assert.Equal(t, http.StatusOK, w.Code)

			requestID := w.Header().Get("X-Request-ID")
			assert.NotEmpty(t, requestID)

			if !tt.expectGenerated {
				assert.Equal(t, tt.providedRequestID, requestID)
			}
		})
	}
}

// TestProxyMiddlewareChain tests full middleware chain with proxy
func TestProxyMiddlewareChain(t *testing.T) {
	backend := createMockBackend(func(w http.ResponseWriter, r *http.Request) {
		json.NewEncoder(w).Encode(map[string]interface{}{
			"request_id": r.Header.Get("X-Request-ID"),
			"tenant_id":  r.Header.Get("X-Tenant-ID"),
			"path":       r.URL.Path,
		})
	})
	defer backend.Close()

	route := createTestRouteWithBackends([]models.Backend{
		{ID: "backend-1", URL: backend.URL, IsActive: true, IsHealthy: true, Weight: 100},
	})

	router := gin.New()

	// Apply middleware chain
	router.Use(RequestIDMiddleware())
	router.Use(TenantContextMiddleware())
	router.Use(SecurityHeadersMiddleware())

	handler := func(c *gin.Context) {
		proxyConfig := &ProxyConfig{
			Client:                defaultClient,
			CircuitBreakerManager: NewCircuitBreakerManager(CircuitBreakerConfig{}),
		}
		backend, _ := selectBackend(proxyConfig, route, "")
		if backend == nil {
			c.JSON(http.StatusServiceUnavailable, gin.H{"error": "no backend"})
			return
		}
		req, _ := http.NewRequest(c.Request.Method, backend.URL+c.Request.URL.Path, c.Request.Body)
		copyHeaders(req.Header, c.Request.Header)
		resp, err := defaultClient.Do(req)
		if err != nil {
			c.JSON(http.StatusBadGateway, gin.H{"error": err.Error()})
			return
		}
		defer resp.Body.Close()
		c.DataFromReader(resp.StatusCode, resp.ContentLength, resp.Header.Get("Content-Type"), resp.Body, nil)
	}
	router.GET("/api/users", handler)

	req := httptest.NewRequest("GET", "/api/users", nil)
	req.Header.Set("X-Tenant-ID", "tenant-test")
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	assert.Equal(t, http.StatusOK, w.Code)

	// Verify security headers were set
	assert.NotEmpty(t, w.Header().Get("X-Content-Type-Options"))
	assert.NotEmpty(t, w.Header().Get("X-Frame-Options"))

	// Verify request ID was set in response header
	assert.NotEmpty(t, w.Header().Get("X-Request-ID"))

	var resp map[string]interface{}
	json.NewDecoder(w.Body).Decode(&resp)
	assert.Equal(t, "tenant-test", resp["tenant_id"])
	// Request ID should be present (middleware generates it)
	assert.Contains(t, resp, "request_id")
}

// BenchmarkProxyHandler benchmarks proxy performance
func BenchmarkProxyHandler(b *testing.B) {
	backend := createMockBackend(func(w http.ResponseWriter, r *http.Request) {
		json.NewEncoder(w).Encode(map[string]string{"status": "ok"})
	})
	defer backend.Close()

	router := gin.New()
	cfg := &config.Config{}
	router.GET("/api/*path", ProxyHandler(cfg, nil, nil))

	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		w := httptest.NewRecorder()
		req, _ := http.NewRequest("GET", "/api/test", nil)
		router.ServeHTTP(w, req)
	}
}

// BenchmarkProxyWithMiddleware benchmarks proxy with full middleware chain
func BenchmarkProxyWithMiddleware(b *testing.B) {
	backend := createMockBackend(func(w http.ResponseWriter, r *http.Request) {
		json.NewEncoder(w).Encode(map[string]string{"status": "ok"})
	})
	defer backend.Close()

	router := gin.New()
	router.Use(RequestIDMiddleware())
	router.Use(TenantContextMiddleware())
	router.Use(SecurityHeadersMiddleware())

	cfg := &config.Config{}
	router.GET("/api/*path", ProxyHandler(cfg, nil, nil))

	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		w := httptest.NewRecorder()
		req, _ := http.NewRequest("GET", "/api/test", nil)
		req.Header.Set("X-Tenant-ID", fmt.Sprintf("tenant-%d", i%10))
		router.ServeHTTP(w, req)
	}
}

// TestBuildTargetURL tests URL construction
func TestBuildTargetURL(t *testing.T) {
	tests := []struct {
		name        string
		backendURL  string
		path        string
		query       string
		stripPrefix bool
		expected    string
	}{
		{
			name:        "Simple path",
			backendURL:  "http://backend:8080",
			path:        "/api/users",
			query:       "",
			stripPrefix: false,
			expected:    "http://backend:8080/api/users",
		},
		{
			name:        "Path with strip prefix",
			backendURL:  "http://backend:8080",
			path:        "/api/users",
			query:       "",
			stripPrefix: true,
			expected:    "http://backend:8080/users",
		},
		{
			name:        "Path with query parameters",
			backendURL:  "http://backend:8080",
			path:        "/api/users",
			query:       "page=1&limit=10",
			stripPrefix: false,
			expected:    "http://backend:8080/api/users?page=1&limit=10",
		},
		{
			name:        "Strip prefix with query",
			backendURL:  "http://backend:8080",
			path:        "/api/users",
			query:       "id=123",
			stripPrefix: true,
			expected:    "http://backend:8080/users?id=123",
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			reqURL, _ := http.NewRequest("GET", tt.path+"?"+tt.query, nil)
			result, err := buildTargetURL(tt.backendURL, tt.path, reqURL.URL, tt.stripPrefix)

			assert.NoError(t, err)
			assert.Equal(t, tt.expected, result)
		})
	}
}

// TestCopyHeaders tests header copying logic
func TestCopyHeaders(t *testing.T) {
	src := http.Header{}
	src.Set("Content-Type", "application/json")
	src.Set("Authorization", "Bearer token")
	src.Set("X-Custom-Header", "custom-value")
	src.Set("Connection", "keep-alive")     // Should be filtered
	src.Set("Transfer-Encoding", "chunked") // Should be filtered

	dst := http.Header{}
	copyHeaders(dst, src)

	// Should copy standard headers
	assert.Equal(t, "application/json", dst.Get("Content-Type"))
	assert.Equal(t, "Bearer token", dst.Get("Authorization"))
	assert.Equal(t, "custom-value", dst.Get("X-Custom-Header"))

	// Should NOT copy hop-by-hop headers
	assert.Empty(t, dst.Get("Connection"))
	assert.Empty(t, dst.Get("Transfer-Encoding"))
}
