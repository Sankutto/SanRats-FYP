package events

import (
	"context"
	"fmt"
	"time"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/pkg/logger"

	"go.uber.org/zap"
	"gorm.io/gorm"
)

// TenantEventHandler handles tenant-related events
type TenantEventHandler struct {
	db     *gorm.DB
	logger *zap.Logger
}

// NewTenantEventHandler creates a new tenant event handler
func NewTenantEventHandler(db *gorm.DB) *TenantEventHandler {
	return &TenantEventHandler{
		db:     db,
		logger: logger.GetLogger(),
	}
}

// HandleTenantCreated handles tenant created events
func (h *TenantEventHandler) HandleTenantCreated(ctx context.Context, event TenantEvent) error {
	h.logger.Info("Handling tenant created event",
		zap.String("tenant_id", event.TenantID),
		zap.String("customization_key", event.CustomizationKey))

	// Check if tenant config already exists
	var existingConfig models.TenantConfig
	if err := h.db.Where("tenant_id = ?", event.TenantID).First(&existingConfig).Error; err == nil {
		h.logger.Info("Tenant config already exists, updating instead",
			zap.String("tenant_id", event.TenantID))
		return h.HandleTenantUpdated(ctx, event)
	}

	// Map tier from backend to middleware format
	tier := mapTier(event.Tier)

	// Create new tenant config
	tenantConfig := models.TenantConfig{
		TenantID:   event.TenantID,
		TenantName: event.TenantName,
		Tier:       tier,
		Status:     mapStatus(event.Status),
		CustomizationConfig: models.JSONB{
			"customization_key": event.CustomizationKey,
			"industry":          event.Industry,
			"config":            event.Config,
			"synced_at":         time.Now().UTC().Format(time.RFC3339),
		},
		CreatedBy: event.PerformedBy,
		UpdatedBy: event.PerformedBy,
	}

	if err := h.db.Create(&tenantConfig).Error; err != nil {
		return fmt.Errorf("failed to create tenant config: %w", err)
	}

	h.logger.Info("Successfully created tenant config from event",
		zap.String("tenant_id", event.TenantID),
		zap.String("customization_key", event.CustomizationKey))

	return nil
}

// HandleTenantUpdated handles tenant updated events
func (h *TenantEventHandler) HandleTenantUpdated(ctx context.Context, event TenantEvent) error {
	h.logger.Info("Handling tenant updated event",
		zap.String("tenant_id", event.TenantID),
		zap.String("customization_key", event.CustomizationKey))

	// Find existing tenant config
	var tenantConfig models.TenantConfig
	if err := h.db.Where("tenant_id = ?", event.TenantID).First(&tenantConfig).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			// If not found, create new one
			h.logger.Info("Tenant config not found, creating new one",
				zap.String("tenant_id", event.TenantID))
			return h.HandleTenantCreated(ctx, event)
		}
		return fmt.Errorf("failed to find tenant config: %w", err)
	}

	// Update tenant config
	updates := map[string]interface{}{
		"tenant_name": event.TenantName,
		"tier":        mapTier(event.Tier),
		"status":      mapStatus(event.Status),
		"updated_by":  event.PerformedBy,
		"customization_config": models.JSONB{
			"customization_key": event.CustomizationKey,
			"industry":          event.Industry,
			"config":            event.Config,
			"synced_at":         time.Now().UTC().Format(time.RFC3339),
		},
	}

	if err := h.db.Model(&tenantConfig).Updates(updates).Error; err != nil {
		return fmt.Errorf("failed to update tenant config: %w", err)
	}

	h.logger.Info("Successfully updated tenant config from event",
		zap.String("tenant_id", event.TenantID),
		zap.String("customization_key", event.CustomizationKey))

	return nil
}

// HandleTenantDeleted handles tenant deleted events
func (h *TenantEventHandler) HandleTenantDeleted(ctx context.Context, event TenantEvent) error {
	h.logger.Info("Handling tenant deleted event",
		zap.String("tenant_id", event.TenantID))

	// Soft delete by updating status to inactive
	result := h.db.Model(&models.TenantConfig{}).
		Where("tenant_id = ?", event.TenantID).
		Updates(map[string]interface{}{
			"status":     "inactive",
			"updated_by": event.PerformedBy,
		})

	if result.Error != nil {
		return fmt.Errorf("failed to delete tenant config: %w", result.Error)
	}

	if result.RowsAffected == 0 {
		h.logger.Warn("Tenant config not found for deletion",
			zap.String("tenant_id", event.TenantID))
		return nil
	}

	h.logger.Info("Successfully deleted tenant config from event",
		zap.String("tenant_id", event.TenantID))

	return nil
}

// mapTier maps backend tier to middleware tier
func mapTier(backendTier string) string {
	switch backendTier {
	case "BASIC":
		return "free"
	case "STANDARD":
		return "basic"
	case "ENTERPRISE":
		return "enterprise"
	default:
		return "basic"
	}
}

// mapStatus maps backend status to middleware status
func mapStatus(backendStatus string) string {
	switch backendStatus {
	case "ACTIVE":
		return "active"
	case "INACTIVE":
		return "inactive"
	case "SUSPENDED":
		return "suspended"
	default:
		return "active"
	}
}
