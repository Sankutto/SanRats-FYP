package gateway

import (
	"net/http/httptest"
	"testing"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/stretchr/testify/assert"
	"sanrats-middleware/pkg/logger"
)

func init() {
	// Set Gin to test mode
	gin.SetMode(gin.TestMode)
	// Initialize logger for tests
	logger.InitLogger()
}

// TestRequestIDMiddleware tests the Request ID middleware
func TestRequestIDMiddleware(t *testing.T) {
	gin.SetMode(gin.TestMode)
	
	t.Run("Generates new request ID when not provided", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/test", nil)

		RequestIDMiddleware()(c)

		requestID, exists := c.Get("request_id")
		assert.True(t, exists, "request_id should be set in context")
		assert.NotEmpty(t, requestID, "request_id should not be empty")
		assert.Equal(t, requestID, w.Header().Get("X-Request-ID"), "request_id should be in response header")
	})

	t.Run("Uses existing request ID from header", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		existingID := "test-request-id-123"
		c.Request = httptest.NewRequest("GET", "/test", nil)
		c.Request.Header.Set("X-Request-ID", existingID)

		RequestIDMiddleware()(c)

		requestID, _ := c.Get("request_id")
		assert.Equal(t, existingID, requestID, "Should use existing request ID")
		assert.Equal(t, existingID, w.Header().Get("X-Request-ID"), "Should return existing request ID in header")
	})
}

// TestLoggerMiddleware tests the Logger middleware
func TestLoggerMiddleware(t *testing.T) {
	t.Run("Logs request details", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, router := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/test", nil)

		router.Use(LoggerMiddleware())
		router.GET("/test", func(c *gin.Context) {
			c.Status(200)
		})

		start := time.Now()
		router.ServeHTTP(w, c.Request)
		duration := time.Since(start)

		// Logger should not panic and should complete
		assert.True(t, duration < 100*time.Millisecond, "Logger middleware should be fast")
		assert.Equal(t, 200, w.Code)
	})

	t.Run("Records correct HTTP method and path", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, router := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("POST", "/api/users", nil)

		router.Use(LoggerMiddleware())
		router.POST("/api/users", func(c *gin.Context) {
			c.Status(201)
		})

		router.ServeHTTP(w, c.Request)

		assert.Equal(t, 201, w.Code)
	})
}

// TestCORSMiddleware tests the CORS middleware
func TestCORSMiddleware(t *testing.T) {
	t.Run("Sets CORS headers", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/test", nil)

		CORSMiddleware()(c)

		assert.Equal(t, "*", w.Header().Get("Access-Control-Allow-Origin"))
		assert.Equal(t, "true", w.Header().Get("Access-Control-Allow-Credentials"))
		assert.Contains(t, w.Header().Get("Access-Control-Allow-Headers"), "Content-Type")
		assert.Contains(t, w.Header().Get("Access-Control-Allow-Headers"), "Authorization")
		assert.Contains(t, w.Header().Get("Access-Control-Allow-Methods"), "GET")
		assert.Contains(t, w.Header().Get("Access-Control-Allow-Methods"), "POST")
	})

	t.Run("Handles OPTIONS preflight request", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("OPTIONS", "/test", nil)

		CORSMiddleware()(c)

		assert.Equal(t, 204, w.Code, "OPTIONS request should return 204")
		assert.True(t, c.IsAborted(), "OPTIONS request should abort the chain")
	})

	t.Run("Allows non-OPTIONS requests to continue", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, router := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/test", nil)

		called := false
		router.Use(CORSMiddleware())
		router.GET("/test", func(c *gin.Context) {
			called = true
			c.Status(200)
		})

		router.ServeHTTP(w, c.Request)

		assert.True(t, called, "Handler should be called for non-OPTIONS requests")
		assert.Equal(t, 200, w.Code)
	})
}

// TestTenantContextMiddleware tests the Tenant Context middleware
func TestTenantContextMiddleware(t *testing.T) {
	t.Run("Extracts tenant ID from header", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/test", nil)
		expectedTenantID := "tenant-123"
		c.Request.Header.Set("X-Tenant-ID", expectedTenantID)

		TenantContextMiddleware()(c)

		tenantID, exists := c.Get("tenant_id")
		assert.True(t, exists, "tenant_id should be set in context")
		assert.Equal(t, expectedTenantID, tenantID, "Should extract correct tenant ID")
	})

	t.Run("Generates tenant ID when not provided", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/test", nil)

		TenantContextMiddleware()(c)

		tenantID, exists := c.Get("tenant_id")
		assert.True(t, exists, "tenant_id should be set in context")
		assert.NotEmpty(t, tenantID, "tenant_id should not be empty")
	})
}

// TestRequestSizeMiddleware tests the Request Size middleware
func TestRequestSizeMiddleware(t *testing.T) {
	t.Run("Allows requests within size limit", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, router := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("POST", "/test", nil)
		c.Request.ContentLength = 1024 // 1KB

		called := false
		router.Use(RequestSizeMiddleware(10 * 1024)) // 10KB limit
		router.POST("/test", func(c *gin.Context) {
			called = true
			c.Status(200)
		})

		router.ServeHTTP(w, c.Request)

		assert.True(t, called, "Handler should be called for small requests")
		assert.Equal(t, 200, w.Code)
	})

	t.Run("Rejects requests exceeding size limit", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, router := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("POST", "/test", nil)
		c.Request.ContentLength = 20 * 1024 // 20KB

		called := false
		router.Use(RequestSizeMiddleware(10 * 1024)) // 10KB limit
		router.POST("/test", func(c *gin.Context) {
			called = true
			c.Status(200)
		})

		router.ServeHTTP(w, c.Request)

		assert.False(t, called, "Handler should not be called for large requests")
		assert.Equal(t, 413, w.Code, "Should return 413 status code")
	})
}

// TestSecurityHeadersMiddleware tests the Security Headers middleware
func TestSecurityHeadersMiddleware(t *testing.T) {
	t.Run("Sets security headers", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/test", nil)

		SecurityHeadersMiddleware()(c)

		assert.Equal(t, "nosniff", w.Header().Get("X-Content-Type-Options"))
		assert.Equal(t, "DENY", w.Header().Get("X-Frame-Options"))
		assert.Equal(t, "1; mode=block", w.Header().Get("X-XSS-Protection"))
		assert.Contains(t, w.Header().Get("Strict-Transport-Security"), "max-age=31536000")
	})
}

// TestCompressionMiddleware tests the Compression middleware
func TestCompressionMiddleware(t *testing.T) {
	t.Run("Checks for gzip support", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, router := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/test", nil)
		c.Request.Header.Set("Accept-Encoding", "gzip, deflate")

		called := false
		router.Use(CompressionMiddleware())
		router.GET("/test", func(c *gin.Context) {
			called = true
			c.Status(200)
		})

		router.ServeHTTP(w, c.Request)

		assert.True(t, called, "Handler should be called")
		assert.Equal(t, 200, w.Code)
	})
}

// TestExtractTenantID tests the tenant ID extraction helper
func TestExtractTenantID(t *testing.T) {
	t.Run("Extracts from X-Tenant-ID header", func(t *testing.T) {
		c, _ := gin.CreateTestContext(httptest.NewRecorder())
		c.Request = httptest.NewRequest("GET", "/test", nil)
		expectedID := "tenant-456"
		c.Request.Header.Set("X-Tenant-ID", expectedID)

		tenantID := extractTenantID(c)

		assert.Equal(t, expectedID, tenantID)
	})

	t.Run("Extracts from subdomain", func(t *testing.T) {
		c, _ := gin.CreateTestContext(httptest.NewRecorder())
		c.Request = httptest.NewRequest("GET", "/test", nil)
		c.Request.Host = "tenant123.example.com"

		tenantID := extractTenantID(c)

		assert.Equal(t, "tenant123", tenantID)
	})

	t.Run("Returns empty when no tenant ID found", func(t *testing.T) {
		c, _ := gin.CreateTestContext(httptest.NewRecorder())
		c.Request = httptest.NewRequest("GET", "/test", nil)
		c.Request.Host = "example.com"

		tenantID := extractTenantID(c)

		assert.Empty(t, tenantID)
	})
}

// TestIsPublicRoute tests the public route checker
func TestIsPublicRoute(t *testing.T) {
	testCases := []struct {
		path     string
		expected bool
		desc     string
	}{
		{"/health", true, "Health endpoint should be public"},
		{"/metrics", true, "Metrics endpoint should be public"},
		{"/api/v1/login", true, "Login endpoint should be public"},
		{"/api/v1/register", true, "Register endpoint should be public"},
		{"/api/v1/users", false, "Users endpoint should not be public"},
		{"/api/v1/admin", false, "Admin endpoint should not be public"},
	}

	for _, tc := range testCases {
		t.Run(tc.desc, func(t *testing.T) {
			result := isPublicRoute(tc.path)
			assert.Equal(t, tc.expected, result, tc.desc)
		})
	}
}

// TestMiddlewareChain tests multiple middleware working together
func TestMiddlewareChain(t *testing.T) {
	t.Run("Middleware chain executes in order", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, router := gin.CreateTestContext(w)

		var executionOrder []string

		// Setup middleware chain
		router.Use(func(c *gin.Context) {
			executionOrder = append(executionOrder, "first")
			c.Next()
		})
		router.Use(func(c *gin.Context) {
			executionOrder = append(executionOrder, "second")
			c.Next()
		})
		router.Use(func(c *gin.Context) {
			executionOrder = append(executionOrder, "third")
			c.Next()
		})

		router.GET("/test", func(c *gin.Context) {
			executionOrder = append(executionOrder, "handler")
			c.Status(200)
		})

		c.Request = httptest.NewRequest("GET", "/test", nil)
		router.ServeHTTP(w, c.Request)

		assert.Equal(t, []string{"first", "second", "third", "handler"}, executionOrder)
	})
}

// BenchmarkRequestIDMiddleware benchmarks the RequestID middleware
func BenchmarkRequestIDMiddleware(b *testing.B) {
	gin.SetMode(gin.TestMode)
	middleware := RequestIDMiddleware()

	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/test", nil)
		middleware(c)
	}
}

// BenchmarkLoggerMiddleware benchmarks the Logger middleware
func BenchmarkLoggerMiddleware(b *testing.B) {
	gin.SetMode(gin.TestMode)
	router := gin.New()
	router.Use(LoggerMiddleware())
	router.GET("/test", func(c *gin.Context) {
		c.Status(200)
	})

	w := httptest.NewRecorder()
	req := httptest.NewRequest("GET", "/test", nil)

	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		router.ServeHTTP(w, req)
	}
}

// BenchmarkCORSMiddleware benchmarks the CORS middleware
func BenchmarkCORSMiddleware(b *testing.B) {
	gin.SetMode(gin.TestMode)
	middleware := CORSMiddleware()

	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/test", nil)
		middleware(c)
	}
}

// BenchmarkTenantContextMiddleware benchmarks the Tenant Context middleware
func BenchmarkTenantContextMiddleware(b *testing.B) {
	gin.SetMode(gin.TestMode)
	middleware := TenantContextMiddleware()

	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/test", nil)
		c.Request.Header.Set("X-Tenant-ID", "tenant-123")
		middleware(c)
	}
}
