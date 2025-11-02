package gateway

import (
	"context"
	"net/http"
	"time"

	"sanrats-middleware/pkg/logger"
	"sanrats-middleware/pkg/opa"

	"github.com/gin-gonic/gin"
)

// OPAMiddleware creates middleware for OPA policy enforcement
type OPAMiddleware struct {
	engine *opa.PolicyEngine
}

// NewOPAMiddleware creates a new OPA middleware instance
func NewOPAMiddleware(engine *opa.PolicyEngine) *OPAMiddleware {
	return &OPAMiddleware{
		engine: engine,
	}
}

// EnforceRoutePolicy checks if tenant has access to the requested route
func (m *OPAMiddleware) EnforceRoutePolicy() gin.HandlerFunc {
	return func(c *gin.Context) {
		// Get tenant ID from context (set by tenant middleware)
		tenantID, exists := c.Get("tenant_id")
		if !exists {
			logger.Warn("Route policy check skipped: no tenant ID in context",
				"path", c.Request.URL.Path,
				"method", c.Request.Method,
			)
			c.Next()
			return
		}

		// Create policy input
		input := &opa.PolicyInput{
			TenantID: tenantID.(string),
			Path:     c.Request.URL.Path,
			Method:   c.Request.Method,
			Action:   "access_route",
			Resource: c.Request.URL.Path,
		}

		// Evaluate policy with timeout
		ctx, cancel := context.WithTimeout(context.Background(), 100*time.Millisecond)
		defer cancel()

		startTime := time.Now()
		result, err := m.engine.Evaluate(ctx, "tenant/route/allow", input)
		duration := time.Since(startTime)

		if err != nil {
			logger.Error("Policy evaluation failed",
				"error", err,
				"tenant_id", tenantID,
				"path", c.Request.URL.Path,
				"duration_ms", duration.Milliseconds(),
			)
			c.JSON(http.StatusInternalServerError, gin.H{
				"error": "Policy evaluation failed",
			})
			c.Abort()
			return
		}

		// Check if access is allowed
		if !result.Allowed {
			logger.Warn("Route access denied by policy",
				"tenant_id", tenantID,
				"path", c.Request.URL.Path,
				"method", c.Request.Method,
				"reason", result.Reason,
				"duration_ms", duration.Milliseconds(),
			)
			c.JSON(http.StatusForbidden, gin.H{
				"error":  "Access denied",
				"reason": result.Reason,
			})
			c.Abort()
			return
		}

		// Log successful policy check
		logger.Debug("Route access allowed by policy",
			"tenant_id", tenantID,
			"path", c.Request.URL.Path,
			"method", c.Request.Method,
			"duration_ms", duration.Milliseconds(),
		)

		// Store policy result in context for downstream use
		c.Set("policy_result", result)
		c.Next()
	}
}

// EnforceExtensionPolicy checks if tenant can use specific extension
func (m *OPAMiddleware) EnforceExtensionPolicy(extension string) gin.HandlerFunc {
	return func(c *gin.Context) {
		// Get tenant ID from context
		tenantID, exists := c.Get("tenant_id")
		if !exists {
			logger.Warn("Extension policy check skipped: no tenant ID in context",
				"extension", extension,
			)
			c.Next()
			return
		}

		// Check extension access
		ctx, cancel := context.WithTimeout(context.Background(), 50*time.Millisecond)
		defer cancel()

		allowed, err := m.engine.CheckTenantExtension(ctx, tenantID.(string), extension)
		if err != nil {
			logger.Error("Extension policy check failed",
				"error", err,
				"tenant_id", tenantID,
				"extension", extension,
			)
			c.JSON(http.StatusInternalServerError, gin.H{
				"error": "Extension policy check failed",
			})
			c.Abort()
			return
		}

		if !allowed {
			logger.Warn("Extension access denied by policy",
				"tenant_id", tenantID,
				"extension", extension,
			)
			c.JSON(http.StatusForbidden, gin.H{
				"error":     "Extension not available",
				"extension": extension,
			})
			c.Abort()
			return
		}

		// Store extension allowance in context
		c.Set("extension_"+extension, true)
		c.Next()
	}
}

// CheckExtensionInContext checks if extension is allowed (for conditional logic)
func (m *OPAMiddleware) CheckExtensionInContext(c *gin.Context, extension string) bool {
	// Check if already evaluated
	if allowed, exists := c.Get("extension_" + extension); exists {
		return allowed.(bool)
	}

	// Get tenant ID
	tenantID, exists := c.Get("tenant_id")
	if !exists {
		return false
	}

	// Evaluate policy
	ctx, cancel := context.WithTimeout(context.Background(), 50*time.Millisecond)
	defer cancel()

	allowed, err := m.engine.CheckTenantExtension(ctx, tenantID.(string), extension)
	if err != nil {
		logger.Error("Extension check failed",
			"error", err,
			"tenant_id", tenantID,
			"extension", extension,
		)
		return false
	}

	// Cache result in context
	c.Set("extension_"+extension, allowed)
	return allowed
}

// GetTenantExtensions returns list of allowed extensions for tenant
func (m *OPAMiddleware) GetTenantExtensions(c *gin.Context) ([]string, error) {
	tenantID, exists := c.Get("tenant_id")
	if !exists {
		return nil, nil
	}

	ctx, cancel := context.WithTimeout(context.Background(), 100*time.Millisecond)
	defer cancel()

	return m.engine.GetTenantExtensions(ctx, tenantID.(string))
}

// ExtensionInfo returns extension availability info for tenant
func (m *OPAMiddleware) ExtensionInfo() gin.HandlerFunc {
	return func(c *gin.Context) {
		extensions, err := m.GetTenantExtensions(c)
		if err != nil {
			c.JSON(http.StatusInternalServerError, gin.H{
				"error": "Failed to get extension info",
			})
			return
		}

		c.JSON(http.StatusOK, gin.H{
			"extensions": extensions,
		})
	}
}
