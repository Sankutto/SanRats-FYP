package gateway

import (
	"net/http"
	"time"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

// CustomizationValidationMiddleware validates if customization ID is required and valid for the tenant
func CustomizationValidationMiddleware(db *gorm.DB, logger *zap.Logger) gin.HandlerFunc {
	rejectionLogger := NewRejectionLogger(logger)
	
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
				rejectionLogger.LogValidationRejection(
					c,
					"CUSTOMIZATION_NOT_SUPPORTED",
					http.StatusBadRequest,
					"Customization ID provided for tenant without customizations",
					"customization_support",
					map[string]interface{}{
						"tenant_has_customizations": false,
						"customization_id_provided":  true,
					},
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
			rejectionLogger.LogValidationRejection(
				c,
				"CUSTOMIZATION_ID_REQUIRED",
				http.StatusBadRequest,
				"Missing customization ID for tenant with customizations",
				"customization_required",
				map[string]interface{}{
					"tenant_has_customizations": true,
					"customization_id_provided":  false,
					"required_header":            "X-Customization-ID",
				},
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
			rejectionLogger.LogValidationRejection(
				c,
				"INVALID_CUSTOMIZATION_ID",
				http.StatusUnauthorized,
				"Invalid customization ID for tenant",
				"customization_ownership",
				map[string]interface{}{
					"customization_exists": false,
					"validation_failed":     true,
				},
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
	// First check in tenants table (primary source)
	var tenant struct {
		HasCustomizations  bool   `gorm:"column:has_customizations"`
		EnabledExtensions  string `gorm:"column:enabled_extensions;type:jsonb"`
	}
	
	err := db.Table("tenants").
		Select("has_customizations, enabled_extensions").
		Where("tenant_id = ?", tenantID).
		First(&tenant).Error
	
	if err == gorm.ErrRecordNotFound {
		// No tenant found - treat as default tenant without customizations
		return false, nil
	}
	
	if err != nil {
		return false, err
	}

	// Check if tenant has customizations enabled
	return tenant.HasCustomizations, nil
}

// validateCustomizationID validates if the customization ID exists and belongs to the tenant
func validateCustomizationID(db *gorm.DB, tenantID, customizationID string) (bool, error) {
	// Check in customizations table
	var count int64
	err := db.Table("customizations").
		Where("tenant_id = ? AND customization_id = ? AND status = ?", tenantID, customizationID, "Approved").
		Count(&count).Error
	
	if err != nil {
		return false, err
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
