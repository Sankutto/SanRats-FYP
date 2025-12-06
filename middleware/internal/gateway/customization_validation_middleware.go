package gateway

import (
	"net/http"
	"time"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
	"gorm.io/gorm"

	"sanrats-middleware/internal/models"
)

// CustomizationValidationMiddleware validates if customization ID is required and valid for the tenant
func CustomizationValidationMiddleware(db *gorm.DB, logger *zap.Logger) gin.HandlerFunc {
	return func(c *gin.Context) {
		tenantID := c.GetString("tenant_id")
		customizationID := c.GetString("customization_id")

		// Skip validation if tenant ID is missing (will be handled by tenant context middleware)
		if tenantID == "" {
			c.Next()
			return
		}

		// Check if tenant has customizations enabled
		hasCustomizations, err := checkTenantHasCustomizations(db, tenantID)
		if err != nil {
			logger.Error("Failed to check tenant customizations",
				zap.Error(err),
				zap.String("tenant_id", tenantID),
			)
			c.JSON(http.StatusInternalServerError, gin.H{
				"error": "Failed to validate tenant configuration",
				"code":  "TENANT_CONFIG_ERROR",
			})
			c.Abort()
			return
		}

		// Scenario 1: Tenant has NO customizations
		if !hasCustomizations {
			if customizationID != "" {
				// Customization ID provided but tenant doesn't support customizations
				logger.Warn("Customization ID provided for tenant without customizations",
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
			// No customization ID provided and tenant doesn't have customizations - proceed to backend
			logger.Debug("Request for default tenant without customizations",
				zap.String("tenant_id", tenantID),
			)
			c.Set("is_default_tenant", true)
			c.Next()
			return
		}

		// Scenario 2: Tenant HAS customizations
		if customizationID == "" {
			// No customization ID provided but tenant requires it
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

		// Scenario 3: Tenant has customizations AND customization ID provided - validate it
		isValid, err := validateCustomizationID(db, tenantID, customizationID)
		if err != nil {
			logger.Error("Failed to validate customization ID",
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

		if !isValid {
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

		// Valid customization - proceed
		logger.Debug("Valid customization ID",
			zap.String("tenant_id", tenantID),
			zap.String("customization_id", customizationID),
		)
		c.Set("is_default_tenant", false)
		c.Set("customization_validated", true)
		c.Next()
	}
}

// checkTenantHasCustomizations checks if tenant has any customizations configured
func checkTenantHasCustomizations(db *gorm.DB, tenantID string) (bool, error) {
	var config models.TenantConfig
	err := db.Where("tenant_id = ?", tenantID).First(&config).Error
	
	if err == gorm.ErrRecordNotFound {
		// No config found - treat as default tenant without customizations
		return false, nil
	}
	
	if err != nil {
		return false, err
	}

	// Check if tenant has enabled_extensions (indicating customization support)
	return len(config.EnabledExtensions) > 0, nil
}

// validateCustomizationID validates if the customization ID exists and belongs to the tenant
func validateCustomizationID(db *gorm.DB, tenantID, customizationID string) (bool, error) {
	// Check in tenant_customizations table (if exists)
	var count int64
	err := db.Table("tenant_customizations").
		Where("tenant_id = ? AND customization_id = ? AND status = ?", tenantID, customizationID, "active").
		Count(&count).Error
	
	if err != nil {
		// Table might not exist - check in config instead
		var config models.TenantConfig
		err = db.Where("tenant_id = ?", tenantID).First(&config).Error
		if err != nil {
			return false, err
		}
		
		// If tenant has extensions enabled, accept any customization ID for now
		// (In production, you'd have a proper customizations table)
		if len(config.EnabledExtensions) > 0 {
			return true, nil
		}
		
		return false, nil
	}

	return count > 0, nil
}

// CustomizationInfo holds customization details for observability
type CustomizationInfo struct {
	TenantID        string    `json:"tenant_id"`
	CustomizationID string    `json:"customization_id"`
	IsDefault       bool      `json:"is_default"`
	ValidatedAt     time.Time `json:"validated_at"`
}
