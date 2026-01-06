package gateway

import (
	"net/http"
	"regexp"
	"strings"
	"time"

	"sanrats-middleware/pkg/logger"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
)

// Tenant ID validation regex - allows alphanumeric, hyphens, underscores
var tenantIDRegex = regexp.MustCompile(`^[a-zA-Z0-9_-]+$`)

// RequestIDMiddleware adds unique request ID to each request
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

		c.Next()

		duration := time.Since(start)
		status := c.Writer.Status()

		logger.Info("HTTP Request",
			"method", method,
			"path", path,
			"status", status,
			"duration_ms", duration.Milliseconds(),
		)
	}
}

// CORSMiddleware handles Cross-Origin Resource Sharing
func CORSMiddleware() gin.HandlerFunc {
	return func(c *gin.Context) {
		c.Writer.Header().Set("Access-Control-Allow-Origin", "*")
		c.Writer.Header().Set("Access-Control-Allow-Credentials", "true")
		c.Writer.Header().Set("Access-Control-Allow-Headers", "Content-Type, Content-Length, Accept-Encoding, X-CSRF-Token, Authorization, accept, origin, Cache-Control, X-Requested-With, X-Tenant-ID, X-Customization-ID")
		c.Writer.Header().Set("Access-Control-Allow-Methods", "POST, OPTIONS, GET, PUT, DELETE, PATCH")

		if c.Request.Method == "OPTIONS" {
			c.AbortWithStatus(204)
			return
		}

		c.Next()
	}
}

// TenantContextMiddleware extracts and sets tenant context
func TenantContextMiddleware() gin.HandlerFunc {
	rejLogger := NewRejectionLogger(logger.GetLogger())
	
	return func(c *gin.Context) {
		// Extract tenant ID from header, subdomain, or JWT
		tenantID := extractTenantID(c)
		
		// Validate tenant ID format to prevent SQL injection and invalid input
		if tenantID != "" && !isValidTenantID(tenantID) {
			rejLogger.LogValidationRejection(
				c,
				"INVALID_TENANT_ID_FORMAT",
				http.StatusNotFound,
				"Invalid tenant ID format detected",
				"tenant_id_format",
				map[string]interface{}{
					"tenant_id":          tenantID,
					"validation_pattern": "alphanumeric, hyphens, underscores only",
				},
			)
			c.JSON(http.StatusNotFound, gin.H{
				"error": "Tenant not found",
				"code":  "ROUTE_NOT_FOUND",
				"message": "No route found for the specified tenant",
			})
			c.Abort()
			return
		}
		
		if tenantID == "" {
			// Generate a default tenant ID if not found
			tenantID = uuid.New().String()
		}

		// Extract customization ID from header (NEW)
		customizationID := c.GetHeader("X-Customization-ID")
		
		// Validate customization ID format
		if customizationID != "" && !isValidTenantID(customizationID) {
			rejLogger.LogValidationRejection(
				c,
				"INVALID_CUSTOMIZATION_ID_FORMAT",
				http.StatusUnauthorized,
				"Invalid customization ID format detected",
				"customization_id_format",
				map[string]interface{}{
					"customization_id":   customizationID,
					"validation_pattern": "alphanumeric, hyphens, underscores only",
				},
			)
			c.JSON(http.StatusUnauthorized, gin.H{
				"error": "Invalid customization ID format",
				"code":  "INVALID_CUSTOMIZATION_ID",
			})
			c.Abort()
			return
		}

		c.Set("tenant_id", tenantID)
		if customizationID != "" {
			c.Set("customization_id", customizationID)
		}
		
		c.Next()
	}
}

// RequestSizeMiddleware limits the size of request bodies
func RequestSizeMiddleware(maxSize int64) gin.HandlerFunc {
	return func(c *gin.Context) {
		if c.Request.ContentLength > maxSize {
			c.JSON(http.StatusRequestEntityTooLarge, gin.H{
				"error": "Request entity too large",
			})
			c.Abort()
			return
		}

		c.Request.Body = http.MaxBytesReader(c.Writer, c.Request.Body, maxSize)
		c.Next()
	}
}

// SecurityHeadersMiddleware adds security-related headers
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
		// Check if client supports gzip
		if !strings.Contains(c.Request.Header.Get("Accept-Encoding"), "gzip") {
			c.Next()
			return
		}

		// For now, just pass through
		// Actual compression would be handled by gin-gzip middleware
		c.Next()
	}
}

// Helper functions

// extractTenantID extracts tenant ID from various sources
func extractTenantID(c *gin.Context) string {
	// Try header first
	if tenantID := c.GetHeader("X-Tenant-ID"); tenantID != "" {
		return tenantID
	}

	// Try subdomain
	host := c.Request.Host
	if strings.Contains(host, ".") {
		parts := strings.Split(host, ".")
		if len(parts) > 2 {
			return parts[0]
		}
	}

	// Try from query parameter
	if tenantID := c.Query("tenant_id"); tenantID != "" {
		return tenantID
	}

	return ""
}

// isValidTenantID validates tenant ID format to prevent SQL injection and invalid input
func isValidTenantID(tenantID string) bool {
	// Check length (reasonable limits)
	if len(tenantID) == 0 || len(tenantID) > 255 {
		return false
	}
	
	// Check for valid characters only (alphanumeric, hyphens, underscores)
	return tenantIDRegex.MatchString(tenantID)
}

// extractToken extracts JWT token from Authorization header
func extractToken(c *gin.Context) string {
	bearerToken := c.GetHeader("Authorization")
	if len(strings.Split(bearerToken, " ")) == 2 {
		return strings.Split(bearerToken, " ")[1]
	}
	return ""
}

// isPublicRoute checks if a route is public (doesn't require authentication)
func isPublicRoute(path string) bool {
	publicRoutes := []string{
		"/health",
		"/metrics",
		"/api/v1/login",
		"/api/v1/register",
		"/api/v1/auth/",
	}

	for _, route := range publicRoutes {
		if strings.HasPrefix(path, route) {
			return true
		}
	}
	return false
}

// AuthenticationMiddleware validates JWT tokens
func AuthenticationMiddleware(jwtSecret string) gin.HandlerFunc {
	return func(c *gin.Context) {
		// Skip authentication for public routes
		if isPublicRoute(c.Request.URL.Path) {
			c.Next()
			return
		}

		token := extractToken(c)
		if token == "" {
			c.JSON(http.StatusUnauthorized, gin.H{
				"error": "Authorization token required",
			})
			c.Abort()
			return
		}

		// TODO: Validate JWT token
		// For now, just pass through
		c.Next()
	}
}

// RateLimitMiddleware enforces rate limiting
// NOTE: Requires RateLimiter and GatewayConfig types to be implemented
// func RateLimitMiddleware(rateLimiter *RateLimiter, gc *GatewayConfig) gin.HandlerFunc {
// 	return func(c *gin.Context) {
// 		tenantID := c.GetString("tenant_id")
// 		path := c.Request.URL.Path
//
// 		// Get rate limit rule for this path
// 		rule := gc.GetRateLimitRule(path)
// 		if rule == nil || !rule.IsActive {
// 			c.Next()
// 			return
// 		}
//
// 		// Check rate limit
// 		key := fmt.Sprintf("ratelimit:%s:%s", tenantID, path)
// 		allowed, err := rateLimiter.CheckLimit(c.Request.Context(), key, rule)
// 		if err != nil {
// 			logger.Error("Rate limit check failed", "error", err)
// 			c.Next()
// 			return
// 		}
//
// 		if !allowed {
// 			c.JSON(http.StatusTooManyRequests, gin.H{
// 				"error":   "Rate limit exceeded",
// 				"message": "Too many requests. Please try again later.",
// 			})
// 			c.Abort()
// 			return
// 		}
//
// 		c.Next()
// 	}
// }
