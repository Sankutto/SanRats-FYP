package gateway

import (
	"net/http"
	"time"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
	"gorm.io/gorm"
	"gorm.io/gorm/clause"

	"sanrats-middleware/internal/models"
)

// BindingSyncDTO matches the payload sent by the backend SyncService and the admin UI
type BindingSyncDTO struct {
	Action            string `json:"action"`            // CREATE | UPDATE | DELETE
	TenantID          string `json:"tenantId"`
	ExtensionPointKey string `json:"extensionPointKey"`
	CustomizationID   string `json:"customizationId"`
	ServiceEndpoint   string `json:"serviceEndpoint"`
	TimeoutMs         int    `json:"timeoutMs"`
	FallbackPolicy    string `json:"fallbackPolicy"`
	IsActive          bool   `json:"isActive"`
	Source            string `json:"source"` // "backend_sync" | "manual" — defaults to "backend_sync"
}

// HandleBindingSync receives binding lifecycle events from the backend SyncService
// and keeps the middleware's customizations + customization_version_bindings tables in sync.
func HandleBindingSync(db *gorm.DB, log *zap.Logger) gin.HandlerFunc {
	return func(c *gin.Context) {
		var dto BindingSyncDTO
		if err := c.ShouldBindJSON(&dto); err != nil {
			c.JSON(http.StatusBadRequest, gin.H{"error": "invalid payload", "details": err.Error()})
			return
		}

		if dto.TenantID == "" || dto.CustomizationID == "" || dto.Action == "" {
			c.JSON(http.StatusBadRequest, gin.H{"error": "tenantId, customizationId and action are required"})
			return
		}

		log.Info("Received binding sync",
			zap.String("action", dto.Action),
			zap.String("tenant_id", dto.TenantID),
			zap.String("customization_id", dto.CustomizationID),
		)

		switch dto.Action {
		case "CREATE":
			if err := handleBindingCreate(db, dto); err != nil {
				log.Error("Failed to sync binding create", zap.Error(err))
				c.JSON(http.StatusInternalServerError, gin.H{"error": "failed to sync binding"})
				return
			}
		case "UPDATE":
			if err := handleBindingUpdate(db, dto); err != nil {
				log.Error("Failed to sync binding update", zap.Error(err))
				c.JSON(http.StatusInternalServerError, gin.H{"error": "failed to sync binding"})
				return
			}
		case "DELETE":
			if err := handleBindingDelete(db, dto); err != nil {
				log.Error("Failed to sync binding delete", zap.Error(err))
				c.JSON(http.StatusInternalServerError, gin.H{"error": "failed to sync binding"})
				return
			}
		default:
			c.JSON(http.StatusBadRequest, gin.H{"error": "unknown action", "action": dto.Action})
			return
		}

		c.JSON(http.StatusOK, gin.H{"status": "synced"})
	}
}

func handleBindingCreate(db *gorm.DB, dto BindingSyncDTO) error {
	// Upsert into customizations — only update status, never steal tenant ownership
	customization := models.Customization{
		CustomizationID: dto.CustomizationID,
		TenantID:        dto.TenantID,
		Name:            dto.CustomizationID,
		Status:          "Approved",
		Version:         "1.0.0",
	}
	if err := db.Clauses(clause.OnConflict{
		Columns:   []clause.Column{{Name: "customization_id"}},
		DoUpdates: clause.AssignmentColumns([]string{"status", "updated_at"}),
	}).Create(&customization).Error; err != nil {
		return err
	}

	source := dto.Source
	if source == "" {
		source = "backend_sync"
	}

	now := time.Now()
	binding := models.CustomizationVersionBinding{
		TenantID:         dto.TenantID,
		CustomizationID:  dto.CustomizationID,
		ExpectedVersion:  "1.0.0",
		BindingSource:    source,
		Confidence:       1.0,
		IsActive:         true,
		LastVerified:     now,
		VerificationData: "{}",
	}
	// Include deleted_at=NULL so a previously soft-deleted row is fully restored
	return db.Clauses(clause.OnConflict{
		Columns:   []clause.Column{{Name: "tenant_id"}, {Name: "customization_id"}},
		DoUpdates: clause.Assignments(map[string]interface{}{
			"is_active":     true,
			"last_verified": now,
			"updated_at":    now,
			"deleted_at":    nil,
		}),
	}).Create(&binding).Error
}

func handleBindingUpdate(db *gorm.DB, dto BindingSyncDTO) error {
	return db.Model(&models.CustomizationVersionBinding{}).
		Where("tenant_id = ? AND customization_id = ?", dto.TenantID, dto.CustomizationID).
		Updates(map[string]interface{}{
			"is_active":     dto.IsActive,
			"last_verified": time.Now(),
		}).Error
}

func handleBindingDelete(db *gorm.DB, dto BindingSyncDTO) error {
	return db.Model(&models.CustomizationVersionBinding{}).
		Where("tenant_id = ? AND customization_id = ?", dto.TenantID, dto.CustomizationID).
		Updates(map[string]interface{}{
			"is_active":     false,
			"last_verified": time.Now(),
		}).Error
}

// HandleListBindings lists all customization_version_bindings, optionally filtered by tenant.
func HandleListBindings(db *gorm.DB, log *zap.Logger) gin.HandlerFunc {
	return func(c *gin.Context) {
		var bindings []models.CustomizationVersionBinding
		query := db.Model(&models.CustomizationVersionBinding{})

		if tenantID := c.Query("tenant_id"); tenantID != "" {
			query = query.Where("tenant_id = ?", tenantID)
		}

		if err := query.Order("created_at DESC").Find(&bindings).Error; err != nil {
			log.Error("Failed to list bindings", zap.Error(err))
			c.JSON(http.StatusInternalServerError, gin.H{"error": "failed to list bindings"})
			return
		}

		c.JSON(http.StatusOK, bindings)
	}
}
