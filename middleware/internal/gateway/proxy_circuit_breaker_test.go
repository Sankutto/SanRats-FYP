package gateway

import (
	"fmt"
	"net/http"
	"net/http/httptest"
	"testing"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/stretchr/testify/assert"
	"sanrats-middleware/internal/models"
)

// TestProxyWithCircuitBreaker tests proxy behavior with circuit breaker
func TestProxyWithCircuitBreaker(t *testing.T) {
	gin.SetMode(gin.TestMode)

	// Create test backends
	successBackend := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusOK)
		w.Write([]byte(`{"status":"success"}`))
	}))
	defer successBackend.Close()

	failingBackend := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusInternalServerError)
		w.Write([]byte(`{"error":"internal error"}`))
	}))
	defer failingBackend.Close()

	// Test 1: Circuit opens after max failures
	t.Run("Circuit opens after failures", func(t *testing.T) {
		manager := NewCircuitBreakerManager(CircuitBreakerConfig{
			MaxFailures:  3,
			Timeout:      time.Second * 60,
			ResetTimeout: time.Second * 10,
		})

		proxyConfig := &ProxyConfig{
			Client:                defaultClient,
			CircuitBreakerManager: manager,
		}

		route := &models.Route{
			ID:             "test-route",
			Strategy:       "round-robin",
			RequestTimeout: 5,
		}

		backend := &models.Backend{
			URL:       failingBackend.URL,
			IsActive:  true,
			IsHealthy: true,
		}

		router := gin.New()
		router.GET("/test", func(c *gin.Context) {
			c.Set("request_id", "test-request")
			c.Set("tenant_id", "test-tenant")

			// Simulate proxy forwarding
			var requestErr error
			circuitBreaker := proxyConfig.CircuitBreakerManager.GetBreaker(backend.URL)

			err := circuitBreaker.Call(func() error {
				requestErr = forwardRequest(c, proxyConfig, route, backend, "test-request")
				if requestErr == nil && c.Writer.Status() >= 500 {
					return fmt.Errorf("backend returned 5xx status: %d", c.Writer.Status())
				}
				return requestErr
			})

			if err != nil {
				if circuitBreaker.GetState() == StateOpen {
					c.JSON(http.StatusServiceUnavailable, gin.H{"error": "circuit open"})
				}
			}
		})

		// Make 3 failing requests to open circuit
		for i := 0; i < 3; i++ {
			w := httptest.NewRecorder()
			req, _ := http.NewRequest("GET", "/test", nil)
			router.ServeHTTP(w, req)
		}

		// Verify circuit is now open
		cb := manager.GetBreaker(failingBackend.URL)
		assert.Equal(t, StateOpen, cb.GetState())

		// Next request should be rejected by circuit breaker
		w := httptest.NewRecorder()
		req, _ := http.NewRequest("GET", "/test", nil)
		router.ServeHTTP(w, req)
		assert.Equal(t, http.StatusServiceUnavailable, w.Code)
	})

	// Test 2: Circuit transitions to half-open and recovers
	t.Run("Circuit recovers after timeout", func(t *testing.T) {
		manager := NewCircuitBreakerManager(CircuitBreakerConfig{
			MaxFailures:     2,
			Timeout:         time.Millisecond * 100, // Short timeout for testing
			ResetTimeout:    time.Second * 10,
			HalfOpenMaxReqs: 2,
		})

		proxyConfig := &ProxyConfig{
			Client:                defaultClient,
			CircuitBreakerManager: manager,
		}

		route := &models.Route{
			ID:             "test-route",
			Strategy:       "round-robin",
			RequestTimeout: 5,
		}

		backend := &models.Backend{
			URL:       successBackend.URL,
			IsActive:  true,
			IsHealthy: true,
		}

		router := gin.New()
		router.GET("/test", func(c *gin.Context) {
			c.Set("request_id", "test-request")
			c.Set("tenant_id", "test-tenant")

			var requestErr error
			circuitBreaker := proxyConfig.CircuitBreakerManager.GetBreaker(backend.URL)

			err := circuitBreaker.Call(func() error {
				requestErr = forwardRequest(c, proxyConfig, route, backend, "test-request")
				if requestErr == nil && c.Writer.Status() >= 500 {
					return fmt.Errorf("backend returned 5xx status: %d", c.Writer.Status())
				}
				return requestErr
			})

			if err != nil {
				if circuitBreaker.GetState() == StateOpen {
					c.JSON(http.StatusServiceUnavailable, gin.H{"error": "circuit open"})
				}
			}
		})

		// Open the circuit manually
		cb := manager.GetBreaker(successBackend.URL)
		cb.Call(func() error { return fmt.Errorf("error") })
		cb.Call(func() error { return fmt.Errorf("error") })
		assert.Equal(t, StateOpen, cb.GetState())

		// Wait for timeout
		time.Sleep(time.Millisecond * 150)

		// Make successful requests to close circuit
		for i := 0; i < 2; i++ {
			w := httptest.NewRecorder()
			req, _ := http.NewRequest("GET", "/test", nil)
			router.ServeHTTP(w, req)
		}

		// Circuit should be closed now
		assert.Equal(t, StateClosed, cb.GetState())
	})

	// Test 3: Filter backends by circuit state
	t.Run("Filters backends with open circuits", func(t *testing.T) {
		manager := NewCircuitBreakerManager(CircuitBreakerConfig{
			MaxFailures: 3,
		})

		backends := []models.Backend{
			{URL: "http://backend1.com", IsActive: true, IsHealthy: true},
			{URL: "http://backend2.com", IsActive: true, IsHealthy: true},
			{URL: "http://backend3.com", IsActive: true, IsHealthy: true},
		}

		// Open circuit for backend2
		cb2 := manager.GetBreaker("http://backend2.com")
		for i := 0; i < 3; i++ {
			cb2.Call(func() error { return fmt.Errorf("error") })
		}
		assert.Equal(t, StateOpen, cb2.GetState())

		// Filter backends
		available := filterBackendsByCircuitState(manager, backends)

		// Should have 2 available backends (backend1 and backend3)
		assert.Equal(t, 2, len(available))
		assert.NotEqual(t, "http://backend2.com", available[0].URL)
		assert.NotEqual(t, "http://backend2.com", available[1].URL)
	})
}

// TestCircuitBreakerMetricsIntegration tests metrics collection during proxy operations
func TestCircuitBreakerMetricsIntegration(t *testing.T) {
	gin.SetMode(gin.TestMode)

	requestCount := 0
	backend := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		requestCount++
		if requestCount <= 2 {
			w.WriteHeader(http.StatusInternalServerError)
		} else {
			w.WriteHeader(http.StatusOK)
		}
	}))
	defer backend.Close()

	manager := NewCircuitBreakerManager(CircuitBreakerConfig{
		MaxFailures:  5,
		Timeout:      time.Second * 60,
		ResetTimeout: time.Second * 10,
	})

	proxyConfig := &ProxyConfig{
		Client:                defaultClient,
		CircuitBreakerManager: manager,
	}

	route := &models.Route{
		ID:             "test-route",
		Strategy:       "round-robin",
		RequestTimeout: 5,
	}

	backendModel := &models.Backend{
		URL:       backend.URL,
		IsActive:  true,
		IsHealthy: true,
	}

	router := gin.New()
	router.GET("/test", func(c *gin.Context) {
		c.Set("request_id", "test-request")
		circuitBreaker := proxyConfig.CircuitBreakerManager.GetBreaker(backendModel.URL)
		circuitBreaker.Call(func() error {
			err := forwardRequest(c, proxyConfig, route, backendModel, "test-request")
			// Check status after forwarding
			if err == nil && c.Writer.Status() >= 500 {
				return fmt.Errorf("backend returned 5xx status: %d", c.Writer.Status())
			}
			return err
		})
	})

	// Make 5 requests (2 failures, 3 successes)
	for i := 0; i < 5; i++ {
		w := httptest.NewRecorder()
		req, _ := http.NewRequest("GET", "/test", nil)
		router.ServeHTTP(w, req)
	}

	// Check metrics
	cb := manager.GetBreaker(backend.URL)
	metrics := cb.GetMetrics()

	assert.Equal(t, int64(5), metrics.TotalRequests)
	assert.Equal(t, int64(3), metrics.TotalSuccesses)
	assert.Equal(t, int64(2), metrics.TotalFailures)
	assert.Equal(t, StateClosed, metrics.State)
}

// TestCircuitBreakerWithMultipleBackends tests circuit breaker with multiple backends
func TestCircuitBreakerWithMultipleBackends(t *testing.T) {
	gin.SetMode(gin.TestMode)

	// Create 3 backends: 1 failing, 2 working
	failingBackend := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusInternalServerError)
	}))
	defer failingBackend.Close()

	workingBackend1 := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusOK)
	}))
	defer workingBackend1.Close()

	workingBackend2 := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusOK)
	}))
	defer workingBackend2.Close()

	manager := NewCircuitBreakerManager(CircuitBreakerConfig{
		MaxFailures: 3,
		Timeout:     time.Second * 60,
	})

	backends := []models.Backend{
		{URL: failingBackend.URL, IsActive: true, IsHealthy: true},
		{URL: workingBackend1.URL, IsActive: true, IsHealthy: true},
		{URL: workingBackend2.URL, IsActive: true, IsHealthy: true},
	}

	// Open circuit for failing backend
	cb := manager.GetBreaker(failingBackend.URL)
	for i := 0; i < 3; i++ {
		cb.Call(func() error { return fmt.Errorf("error") })
	}
	assert.Equal(t, StateOpen, cb.GetState())

	// Filter backends - should only get working backends
	available := filterBackendsByCircuitState(manager, backends)
	assert.Equal(t, 2, len(available))

	// Verify working backends are available
	urls := []string{available[0].URL, available[1].URL}
	assert.Contains(t, urls, workingBackend1.URL)
	assert.Contains(t, urls, workingBackend2.URL)
	assert.NotContains(t, urls, failingBackend.URL)
}

// TestCircuitBreakerHalfOpenAllowed tests that half-open circuits are allowed for testing
func TestCircuitBreakerHalfOpenAllowed(t *testing.T) {
	manager := NewCircuitBreakerManager(CircuitBreakerConfig{
		MaxFailures:     2,
		Timeout:         time.Millisecond * 100,
		HalfOpenMaxReqs: 2,
	})

	backends := []models.Backend{
		{URL: "http://backend1.com", IsActive: true, IsHealthy: true},
	}

	// Open the circuit
	cb := manager.GetBreaker("http://backend1.com")
	cb.Call(func() error { return fmt.Errorf("error") })
	cb.Call(func() error { return fmt.Errorf("error") })
	assert.Equal(t, StateOpen, cb.GetState())

	// Wait for timeout to transition to half-open
	time.Sleep(time.Millisecond * 150)

	// Trigger transition to half-open
	cb.Call(func() error { return nil })
	assert.Equal(t, StateHalfOpen, cb.GetState())

	// Half-open backends should be available for testing
	available := filterBackendsByCircuitState(manager, backends)
	assert.Equal(t, 1, len(available))
	assert.Equal(t, "http://backend1.com", available[0].URL)
}

// BenchmarkProxyWithCircuitBreaker benchmarks proxy with circuit breaker
func BenchmarkProxyWithCircuitBreaker(b *testing.B) {
	gin.SetMode(gin.TestMode)

	backend := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusOK)
		w.Write([]byte(`{"status":"ok"}`))
	}))
	defer backend.Close()

	manager := NewCircuitBreakerManager(CircuitBreakerConfig{})
	proxyConfig := &ProxyConfig{
		Client:                defaultClient,
		CircuitBreakerManager: manager,
	}

	route := &models.Route{
		ID:             "bench-route",
		Strategy:       "round-robin",
		RequestTimeout: 5,
	}

	backendModel := &models.Backend{
		URL:       backend.URL,
		IsActive:  true,
		IsHealthy: true,
	}

	router := gin.New()
	router.GET("/test", func(c *gin.Context) {
		c.Set("request_id", "bench-request")
		circuitBreaker := proxyConfig.CircuitBreakerManager.GetBreaker(backendModel.URL)
		circuitBreaker.Call(func() error {
			return forwardRequest(c, proxyConfig, route, backendModel, "bench-request")
		})
	})

	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		w := httptest.NewRecorder()
		req, _ := http.NewRequest("GET", "/test", nil)
		router.ServeHTTP(w, req)
	}
}
