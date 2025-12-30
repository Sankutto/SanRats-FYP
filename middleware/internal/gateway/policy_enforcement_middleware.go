package gateway

import (
	"net/http"
	"time"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/internal/policy"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

// PolicyEnforcementMiddleware enforces policies based on tenant and customization context
func PolicyEnforcementMiddleware(policyResolver *policy.PolicyResolver, db *gorm.DB, logger *zap.Logger) gin.HandlerFunc {
	return func(c *gin.Context) {
		startTime := time.Now()

		// Extract context
		tenantID, exists := c.Get("tenant_id")
		if !exists || tenantID == "" {
			logger.Warn("Policy enforcement skipped: no tenant_id in context",
				zap.String("path", c.Request.URL.Path))
			c.Next()
			return
		}

		// Extract and VALIDATE customization ID from header
		customizationIDHeader := c.GetHeader("X-Customization-ID")
		var customizationID *string
		if customizationIDHeader != "" {
			// Validate customization ID belongs to tenant and is active
			var customization models.CustomizationVersionBinding
			err := db.Where("tenant_id = ? AND customization_id = ? AND is_active = ?",
				tenantID.(string), customizationIDHeader, true).
				First(&customization).Error

			if err == gorm.ErrRecordNotFound {
				logger.Warn("Invalid customization ID provided",
					zap.String("tenant_id", tenantID.(string)),
					zap.String("customization_id", customizationIDHeader),
					zap.String("path", c.Request.URL.Path))

				c.JSON(http.StatusForbidden, gin.H{
					"error":   "invalid_customization",
					"message": "The provided customization ID is not valid or not active for this tenant",
					"details": map[string]interface{}{
						"customization_id": customizationIDHeader,
						"tenant_id":        tenantID.(string),
					},
				})
				c.Abort()
				return
			}

			if err != nil {
				logger.Error("Failed to validate customization ID",
					zap.Error(err),
					zap.String("tenant_id", tenantID.(string)),
					zap.String("customization_id", customizationIDHeader))

				c.JSON(http.StatusInternalServerError, gin.H{
					"error":   "customization_validation_failed",
					"message": "Unable to validate customization",
				})
				c.Abort()
				return
			}

			// Check if customization is expired
			if customization.ExpiresAt != nil && customization.ExpiresAt.Before(time.Now()) {
				logger.Warn("Expired customization ID provided",
					zap.String("tenant_id", tenantID.(string)),
					zap.String("customization_id", customizationIDHeader),
					zap.Time("expired_at", *customization.ExpiresAt))

				c.JSON(http.StatusForbidden, gin.H{
					"error":   "customization_expired",
					"message": "The provided customization has expired",
					"details": map[string]interface{}{
						"customization_id": customizationIDHeader,
						"expired_at":       customization.ExpiresAt,
					},
				})
				c.Abort()
				return
			}

			customizationID = &customizationIDHeader
			// Store validated customization ID in context
			c.Set("customization_id", customizationIDHeader)
			
			logger.Info("Customization validated",
				zap.String("tenant_id", tenantID.(string)),
				zap.String("customization_id", customizationIDHeader))
		
		// CHECK ROUTE ACCESS: Verify tenant has required customizations for this route
		var route models.TenantCustomizationRoute
		err = db.Table("tenant_customization_routes").
			Where("tenant_id = ? AND route_path = ? AND route_method IN (?, '*') AND access_status = 'ACTIVE'",
				tenantID.(string), c.Request.URL.Path, c.Request.Method).
			First(&route).Error
		
		if err == nil {
			// Route requires specific customization - validate it matches
			if route.CustomizationID != customizationIDHeader {
				logger.Warn("Route requires different customization",
					zap.String("tenant_id", tenantID.(string)),
					zap.String("provided_customization", customizationIDHeader),
					zap.String("required_customization", route.CustomizationID),
					zap.String("path", c.Request.URL.Path))
				
				c.JSON(http.StatusForbidden, gin.H{
					"error":   "wrong_customization",
					"message": "This route requires a different customization",
					"details": map[string]interface{}{
						"provided_customization": customizationIDHeader,
						"required_customization": route.CustomizationID,
						"route_path":             c.Request.URL.Path,
					},
				})
				c.Abort()
				return
			}
		}
	} else {
		// No customization ID provided - check if route requires one
		var routeRequiresCustomization bool
		err := db.Table("customization_routes").
			Select("COUNT(*) > 0").
			Where("route_path = ? AND route_method IN (?, '*') AND is_required = true AND is_active = true",
				c.Request.URL.Path, c.Request.Method).
			Scan(&routeRequiresCustomization).Error
		
		if err == nil && routeRequiresCustomization {
			// Get the required customization IDs
			var routes []models.CustomizationRoute
			db.Where("route_path = ? AND route_method IN (?, '*') AND is_required = true AND is_active = true",
				c.Request.URL.Path, c.Request.Method).
				Find(&routes)
			
			var requiredCustomizations []string
			for _, r := range routes {
				requiredCustomizations = append(requiredCustomizations, r.CustomizationID)
			}
			
			logger.Warn("Route requires customization but none provided",
				zap.String("tenant_id", tenantID.(string)),
				zap.String("path", c.Request.URL.Path),
				zap.Strings("required_customizations", requiredCustomizations))
			
			c.JSON(http.StatusForbidden, gin.H{
				"error":   "customization_required",
				"message": "This route requires a customization to be specified",
				"details": map[string]interface{}{
					"route_path":               c.Request.URL.Path,
					"required_customizations": requiredCustomizations,
					"hint":                    "Include X-Customization-ID header with one of the required customization IDs",
				},
			})
			c.Abort()
			return
		}
	}

	// Build resolution context
	resCtx := &policy.ResolutionContext{
		TenantID:        tenantID.(string),
		CustomizationID: customizationID,
		RequestPath:     c.Request.URL.Path,
		RequestMethod:   c.Request.Method,
		RequestHeaders:  extractHeaders(c),
	}

	// Check if this is a common API endpoint that allows access without policy
	var allowWithoutPolicy bool
	err := db.Model(&models.EndpointPolicyMapping{}).
		Select("COALESCE(MAX(allow_without_policy), false)").
		Where("(endpoint_pattern = ? OR endpoint_pattern = '*') AND (http_method = ? OR http_method = '*') AND is_active = true",
			c.Request.URL.Path, c.Request.Method).
		Scan(&allowWithoutPolicy).Error

	if err == nil && allowWithoutPolicy {
		// This is a common API endpoint - allow without policy evaluation
		logger.Info("Common API endpoint - allowing access without policy evaluation",
			zap.String("tenant_id", tenantID.(string)),
			zap.String("path", c.Request.URL.Path),
			zap.String("method", c.Request.Method))

		c.Set("policy_result", "common_api")
		c.Set("policy_allowed", true)
		c.Set("is_common_api", true)
		c.Next()
		return
	}

		// Resolve applicable policies
		result, err := policyResolver.ResolvePolicies(c.Request.Context(), resCtx)
		if err != nil {
			// If no policies found, log warning but continue
			logger.Warn("No policies resolved for request",
				zap.String("tenant_id", resCtx.TenantID),
				zap.Any("customization_id", customizationID),
				zap.String("path", c.Request.URL.Path))
			
			// Apply default policy: allow but track as uncontrolled access
			c.Set("policy_result", "no_policies")
			c.Set("policy_allowed", true)
			c.Next()
			return
		}

		if result == nil || len(result.Policies) == 0 {
			// No policies configured for this tenant - continue without policy enforcement
			logger.Info("No policies configured for tenant - continuing without policy enforcement",
				zap.String("tenant_id", resCtx.TenantID))
			c.Next()
			return
		}

		// Log resolution metadata
		logger.Debug("Policies resolved",
			zap.String("tenant_id", resCtx.TenantID),
			zap.Any("customization_id", customizationID),
			zap.Int("policy_count", len(result.Policies)),
			zap.String("resolution_type", result.ResolutionType))

		// Set resolution metadata in context for downstream handlers
		c.Set("resolved_policies", result.Policies)
		c.Set("policy_resolution_type", result.ResolutionType)

		// Evaluate policies
		allowed, reason, err := policyResolver.EvaluatePolicies(c.Request.Context(), resCtx, result.Policies)
		if err != nil {
			logger.Error("Policy evaluation failed",
				zap.Error(err),
				zap.String("tenant_id", resCtx.TenantID))

			c.JSON(http.StatusInternalServerError, gin.H{
				"error":   "policy_evaluation_failed",
				"message": "Failed to evaluate policies for request",
			})
			c.Abort()
			return
		}

	// Enforce decision
	if !allowed {
		logger.Warn("Request denied by policy",
			zap.String("tenant_id", resCtx.TenantID),
			zap.Any("customization_id", customizationID),
			zap.String("path", c.Request.URL.Path),
			zap.String("reason", reason))

		// Set policy denial metadata for tracking
		duration := time.Since(startTime)
		c.Set("policy_result", "deny")
		c.Set("policy_allowed", false)
		c.Set("policy_evaluation_time", duration)
		c.Set("policies_evaluated", len(result.Policies))

		c.JSON(http.StatusForbidden, gin.H{
			"error":            "access_denied",
			"message":          "Request denied by policy",
			"reason":           reason,
			"resolution_type":  result.ResolutionType,
			"tenant_id":        resCtx.TenantID,
			"customization_id": customizationID,
		})
		c.Abort()
		return
	}	// Log successful evaluation
	duration := time.Since(startTime)
	logger.Info("Request allowed by policy",
		zap.String("tenant_id", resCtx.TenantID),
		zap.Any("customization_id", customizationID),
		zap.String("path", c.Request.URL.Path),
		zap.String("resolution_type", result.ResolutionType),
		zap.Duration("policy_eval_duration", duration))

	// Set policy evaluation metadata for observability
	c.Set("policy_result", "allow")
	c.Set("policy_allowed", true)
	c.Set("policy_evaluation_time", duration)
	c.Set("policies_evaluated", len(result.Policies))
	c.Set("policy_resolution_type", result.ResolutionType)

	c.Next()
	}
}

// extractHeaders extracts relevant headers for policy evaluation
func extractHeaders(c *gin.Context) map[string]string {
	headers := make(map[string]string)
	
	// Extract relevant headers
	relevantHeaders := []string{
		"Authorization",
		"X-Tenant-ID",
		"X-Customization-ID",
		"X-API-Version",
		"User-Agent",
		"X-Forwarded-For",
	}

	for _, key := range relevantHeaders {
		if value := c.GetHeader(key); value != "" {
			headers[key] = value
		}
	}

	return headers
}
