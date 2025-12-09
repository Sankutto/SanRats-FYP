package gateway

import (
	"net/http"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
	"gorm.io/gorm"

	"sanrats-middleware/internal/models"
)

// CustomizationValidationMiddlewareSimplified validates customization requirements using simplified schema
func CustomizationValidationMiddlewareSimplified(db *gorm.DB, logger *zap.Logger) gin.HandlerFunc {
	return func(c *gin.Context) {
		tenantID := c.GetString("tenant_id")
		customizationID := c.GetString("customization_id")

		// Skip validation if tenant ID is missing
		if tenantID == "" {
			c.Next()
			return
		}

		// Get tenant configuration
		var tenant models.SimpleTenant
		err := db.Where("tenant_id = ? AND status = ?", tenantID, "active").First(&tenant).Error
		
		if err == gorm.ErrRecordNotFound {
			logger.Warn("Tenant not found",
				zap.String("tenant_id", tenantID),
			)
			c.JSON(http.StatusNotFound, gin.H{
				"error": "Tenant not found",
				"code":  "TENANT_NOT_FOUND",
				"details": gin.H{
					"tenant_id": tenantID,
				},
			})
			c.Abort()
			return
		}
		
		if err != nil {
			logger.Error("Failed to fetch tenant",
				zap.Error(err),
				zap.String("tenant_id", tenantID),
			)
			c.JSON(http.StatusInternalServerError, gin.H{
				"error": "Failed to validate tenant",
				"code":  "TENANT_LOOKUP_ERROR",
			})
			c.Abort()
			return
		}

		// Scenario 1: Tenant does NOT have customizations
		if !tenant.HasCustomizations {
			if customizationID != "" {
				// Customization ID provided but not supported
				logger.Warn("Customization not supported for tenant",
					zap.String("tenant_id", tenantID),
					zap.String("customization_id", customizationID),
				)
				c.JSON(http.StatusBadRequest, gin.H{
					"error": "This tenant does not support customizations",
					"code":  "CUSTOMIZATION_NOT_SUPPORTED",
					"details": gin.H{
						"tenant_id":        tenantID,
						"customization_id": customizationID,
					},
				})
				c.Abort()
				return
			}
			
			// No customization needed - proceed
			logger.Debug("Default tenant request (no customization)",
				zap.String("tenant_id", tenantID),
			)
			c.Set("is_default_tenant", true)
			c.Set("tenant_tier", tenant.Tier)
			c.Next()
			return
		}

		// Scenario 2: Tenant HAS customizations enabled
		if customizationID == "" {
			// Customization ID required but not provided
			logger.Warn("Missing customization ID for tenant with customizations",
				zap.String("tenant_id", tenantID),
			)
			c.JSON(http.StatusBadRequest, gin.H{
				"error": "Customization ID is required for this tenant",
				"code":  "CUSTOMIZATION_ID_REQUIRED",
				"details": gin.H{
					"tenant_id": tenantID,
					"message":   "Please provide X-Customization-ID header",
				},
			})
			c.Abort()
			return
		}

		// Validate customization ID exists for this tenant
		var customization models.SimpleCustomization
		err = db.Where("tenant_id = ? AND customization_id = ? AND enabled = ?", 
			tenantID, customizationID, true).First(&customization).Error
		
		if err == gorm.ErrRecordNotFound {
			logger.Warn("Invalid customization ID",
				zap.String("tenant_id", tenantID),
				zap.String("customization_id", customizationID),
			)
			c.JSON(http.StatusUnauthorized, gin.H{
				"error": "Invalid customization ID for this tenant",
				"code":  "INVALID_CUSTOMIZATION_ID",
				"details": gin.H{
					"tenant_id":        tenantID,
					"customization_id": customizationID,
				},
			})
			c.Abort()
			return
		}
		
		if err != nil {
			logger.Error("Failed to validate customization",
				zap.Error(err),
				zap.String("tenant_id", tenantID),
				zap.String("customization_id", customizationID),
			)
			c.JSON(http.StatusInternalServerError, gin.H{
				"error": "Failed to validate customization",
				"code":  "CUSTOMIZATION_VALIDATION_ERROR",
			})
			c.Abort()
			return
		}

		// Valid customization - proceed
		logger.Debug("Valid customization",
			zap.String("tenant_id", tenantID),
			zap.String("customization_id", customizationID),
			zap.String("customization_name", customization.Name),
		)
		c.Set("is_default_tenant", false)
		c.Set("customization_validated", true)
		c.Set("customization_name", customization.Name)
		c.Set("tenant_tier", tenant.Tier)
		c.Next()
	}
}
