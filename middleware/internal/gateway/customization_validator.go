package gateway

import (
	"context"
	"net/http"
	"time"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
	"gorm.io/gorm"

	"sanrats-middleware/internal/models"
)

// CustomizationValidator validates tenant access to customization-specific endpoints
type CustomizationValidator struct {
	db     *gorm.DB
	logger *zap.Logger
}

// NewCustomizationValidator creates a new customization validator
func NewCustomizationValidator(db *gorm.DB, logger *zap.Logger) *CustomizationValidator {
	return &CustomizationValidator{
		db:     db,
		logger: logger,
	}
}

// ValidateCustomizationAccess checks if tenant has required customization for the endpoint
// This should be called before version mismatch detection
func (cv *CustomizationValidator) ValidateCustomizationAccess(c *gin.Context, tenantID, customizationID string) error {
	// If no customization ID required, allow access
	if customizationID == "" {
		return nil
	}

	ctx, cancel := context.WithTimeout(context.Background(), 100*time.Millisecond)
	defer cancel()

	// Check if tenant has this customization installed/enabled
	var binding models.CustomizationVersionBinding
	err := cv.db.WithContext(ctx).
		Where("tenant_id = ? AND customization_id = ? AND is_active = ?", tenantID, customizationID, true).
		First(&binding).Error

	if err == gorm.ErrRecordNotFound {
		// Tenant doesn't have this customization
		cv.logger.Warn("Tenant attempted to access customization-specific endpoint without authorization",
			zap.String("tenant_id", tenantID),
			zap.String("customization_id", customizationID),
			zap.String("endpoint", c.Request.URL.Path),
			zap.String("method", c.Request.Method),
		)

		requestID := c.GetString("request_id")
		errorResp := models.NewErrorResponse(
			http.StatusForbidden,
			"CUSTOMIZATION_NOT_AUTHORIZED",
			"This endpoint requires a customization that is not enabled for your tenant",
		).WithRequestID(requestID).WithDetails(map[string]interface{}{
			"customization_id": customizationID,
			"tenant_id":        tenantID,
			"endpoint":         c.Request.URL.Path,
			"required_action":  "Contact your administrator to enable this customization",
		})

		c.JSON(http.StatusForbidden, errorResp)
		c.Abort()
		return err
	}

	if err != nil {
		// Database error
		cv.logger.Error("Failed to check customization authorization",
			zap.Error(err),
			zap.String("tenant_id", tenantID),
			zap.String("customization_id", customizationID),
		)

		requestID := c.GetString("request_id")
		errorResp := models.NewErrorResponse(
			http.StatusInternalServerError,
			"AUTHORIZATION_CHECK_FAILED",
			"Unable to verify customization authorization",
		).WithRequestID(requestID)

		c.JSON(http.StatusInternalServerError, errorResp)
		c.Abort()
		return err
	}

	// Check if customization is expired
	if binding.ExpiresAt != nil && binding.ExpiresAt.Before(time.Now()) {
		cv.logger.Warn("Tenant attempted to access expired customization",
			zap.String("tenant_id", tenantID),
			zap.String("customization_id", customizationID),
			zap.Time("expired_at", *binding.ExpiresAt),
		)

		requestID := c.GetString("request_id")
		errorResp := models.NewErrorResponse(
			http.StatusForbidden,
			"CUSTOMIZATION_EXPIRED",
			"This customization has expired and is no longer available",
		).WithRequestID(requestID).WithDetails(map[string]interface{}{
			"customization_id": customizationID,
			"expired_at":       binding.ExpiresAt.Format(time.RFC3339),
			"required_action":  "Contact your administrator to renew this customization",
		})

		c.JSON(http.StatusForbidden, errorResp)
		c.Abort()
		return gorm.ErrRecordNotFound
	}

	// Success - tenant is authorized
	cv.logger.Debug("Customization access validated",
		zap.String("tenant_id", tenantID),
		zap.String("customization_id", customizationID),
		zap.String("version", binding.ExpectedVersion),
	)

	return nil
}

// ValidateBulkCustomizationAccess checks multiple customizations at once
// Useful for composite endpoints requiring multiple customizations
func (cv *CustomizationValidator) ValidateBulkCustomizationAccess(c *gin.Context, tenantID string, customizationIDs []string) error {
	if len(customizationIDs) == 0 {
		return nil
	}

	ctx, cancel := context.WithTimeout(context.Background(), 200*time.Millisecond)
	defer cancel()

	// Get all active bindings for this tenant
	var bindings []models.CustomizationVersionBinding
	err := cv.db.WithContext(ctx).
		Where("tenant_id = ? AND customization_id IN ? AND is_active = ?", tenantID, customizationIDs, true).
		Find(&bindings).Error

	if err != nil {
		cv.logger.Error("Failed to check bulk customization authorization",
			zap.Error(err),
			zap.String("tenant_id", tenantID),
		)

		requestID := c.GetString("request_id")
		errorResp := models.NewErrorResponse(
			http.StatusInternalServerError,
			"AUTHORIZATION_CHECK_FAILED",
			"Unable to verify customization authorization",
		).WithRequestID(requestID)

		c.JSON(http.StatusInternalServerError, errorResp)
		c.Abort()
		return err
	}

	// Check if all required customizations are present
	foundCustomizations := make(map[string]bool)
	var expiredCustomizations []string

	for _, binding := range bindings {
		// Check expiration
		if binding.ExpiresAt != nil && binding.ExpiresAt.Before(time.Now()) {
			expiredCustomizations = append(expiredCustomizations, binding.CustomizationID)
			continue
		}
		foundCustomizations[binding.CustomizationID] = true
	}

	// Find missing customizations
	var missingCustomizations []string
	for _, required := range customizationIDs {
		if !foundCustomizations[required] {
			missingCustomizations = append(missingCustomizations, required)
		}
	}

	// Handle expired customizations
	if len(expiredCustomizations) > 0 {
		cv.logger.Warn("Tenant attempted to access endpoint with expired customizations",
			zap.String("tenant_id", tenantID),
			zap.Strings("expired_customizations", expiredCustomizations),
		)

		requestID := c.GetString("request_id")
		errorResp := models.NewErrorResponse(
			http.StatusForbidden,
			"CUSTOMIZATIONS_EXPIRED",
			"One or more required customizations have expired",
		).WithRequestID(requestID).WithDetails(map[string]interface{}{
			"expired_customizations": expiredCustomizations,
			"required_action":        "Contact your administrator to renew these customizations",
		})

		c.JSON(http.StatusForbidden, errorResp)
		c.Abort()
		return gorm.ErrRecordNotFound
	}

	// Handle missing customizations
	if len(missingCustomizations) > 0 {
		cv.logger.Warn("Tenant attempted to access endpoint without required customizations",
			zap.String("tenant_id", tenantID),
			zap.Strings("missing_customizations", missingCustomizations),
		)

		requestID := c.GetString("request_id")
		errorResp := models.NewErrorResponse(
			http.StatusForbidden,
			"CUSTOMIZATIONS_NOT_AUTHORIZED",
			"This endpoint requires customizations that are not enabled for your tenant",
		).WithRequestID(requestID).WithDetails(map[string]interface{}{
			"missing_customizations": missingCustomizations,
			"required_action":        "Contact your administrator to enable these customizations",
		})

		c.JSON(http.StatusForbidden, errorResp)
		c.Abort()
		return gorm.ErrRecordNotFound
	}

	// All customizations are valid and active
	cv.logger.Debug("Bulk customization access validated",
		zap.String("tenant_id", tenantID),
		zap.Int("customization_count", len(customizationIDs)),
	)

	return nil
}
