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
		{ID: "backend-1", URL: "http://backend1:8081", IsActive: true, IsHealthy: false},  // Unhealthy
		{ID: "backend-2", URL: "http://backend2:8082", IsActive: false, IsHealthy: true},  // Inactive
		{ID: "backend-3", URL: "http://backend3:8083", IsActive: true, IsHealthy: true},   // Healthy
		{ID: "backend-4", URL: "http://backend4:8084", IsActive: true, IsHealthy: true},   // Healthy
	}

	healthy := getHealthyBackends(backends)
	
	// Should only return 2 healthy backends
	assert.Equal(t, 2, len(healthy))
	assert.Equal(t, "backend-3", healthy[0].ID)
	assert.Equal(t, "backend-4", healthy[1].ID)
}

// TestProxyWithTenantContext tests proxy with tenant isolation
// NOTE: Skipped in unit tests - covered by integration tests in test/integration/
func TestProxyWithTenantContext(t *testing.T) {
	t.Skip("Skipping - requires database setup, covered by integration tests")
}

// TestProxyMethodsAndHeaders tests various HTTP methods and header forwarding
// NOTE: Skipped in unit tests - covered by integration tests in test/integration/
func TestProxyMethodsAndHeaders(t *testing.T) {
	t.Skip("Skipping - requires database setup, covered by integration tests")
}

// TestProxyErrorHandling tests error scenarios
// NOTE: Skipped in unit tests - covered by integration tests in test/integration/
func TestProxyErrorHandling(t *testing.T) {
	t.Skip("Skipping - requires database setup, covered by integration tests")
}

// TestProxyRequestIDPropagation tests X-Request-ID header forwarding
// NOTE: Skipped in unit tests - requires database setup, covered by integration tests
func TestProxyRequestIDPropagation(t *testing.T) {
	t.Skip("Skipping - requires database setup, covered by integration tests")
}

// TestProxyMiddlewareChain tests full middleware chain with proxy
// NOTE: Skipped in unit tests - covered by integration tests in test/integration/
func TestProxyMiddlewareChain(t *testing.T) {
	t.Skip("Skipping - requires database setup, covered by integration tests")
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
			result, err := buildTargetURL(tt.backendURL, reqURL.URL, tt.stripPrefix)
			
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
	src.Set("Connection", "keep-alive") // Should be filtered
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

