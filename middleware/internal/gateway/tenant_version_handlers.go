package gateway

import (
	"net/http"
	"time"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/internal/resolution"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

// TenantVersionHandler handles tenant version management requests
type TenantVersionHandler struct {
	db       *gorm.DB
	selector *resolution.BackendSelector
	logger   *zap.Logger
}

// NewTenantVersionHandler creates a new tenant version handler
func NewTenantVersionHandler(db *gorm.DB, selector *resolution.BackendSelector, logger *zap.Logger) *TenantVersionHandler {
	return &TenantVersionHandler{
		db:       db,
		selector: selector,
		logger:   logger,
	}
}

// SetVersionConfigRequest represents the request to set tenant version config
type SetVersionConfigRequest struct {
	PreferredAPIVersion string   `json:"preferred_api_version" binding:"required"`
	FallbackAPIVersion  string   `json:"fallback_api_version"`
	EnabledFeatures     []string `json:"enabled_features"`
	RolloutPercentage   int      `json:"rollout_percentage"`
}

// MigrateTenantRequest represents the request to migrate a tenant
type MigrateTenantRequest struct {
	TargetVersion string `json:"target_version" binding:"required"`
	DryRun        bool   `json:"dry_run"`
	Force         bool   `json:"force"`
}

// MigrateTenantResponse represents the response for tenant migration
type MigrateTenantResponse struct {
	MigrationID        string    `json:"migration_id,omitempty"`
	TenantID           string    `json:"tenant_id"`
	FromVersion        string    `json:"from_version"`
	ToVersion          string    `json:"to_version"`
	Status             string    `json:"status,omitempty"`
	CompatibilityCheck string    `json:"compatibility_check"`
	StartedAt          time.Time `json:"started_at,omitempty"`
	DryRun             bool      `json:"dry_run,omitempty"`
	EstimatedDuration  string    `json:"estimated_duration,omitempty"`
	PotentialIssues    []string  `json:"potential_issues"`
}

// VersionUsageStats represents version usage statistics
type VersionUsageStats struct {
	TotalTenants          int64                    `json:"total_tenants"`
	Versions              []VersionUsage           `json:"versions"`
	DeprecationCandidates []DeprecationCandidate   `json:"deprecation_candidates"`
}

// VersionUsage represents usage statistics for a specific version
type VersionUsage struct {
	APIVersion   string    `json:"api_version"`
	TenantCount  int64     `json:"tenant_count"`
	Percentage   float64   `json:"percentage"`
	Backends     int       `json:"backends"`
	LastActivity time.Time `json:"last_activity"`
}

// DeprecationCandidate represents a version candidate for deprecation
type DeprecationCandidate struct {
	APIVersion     string `json:"api_version"`
	TenantCount    int64  `json:"tenant_count"`
	Recommendation string `json:"recommendation"`
}

// GetTenantVersionConfig handles GET /admin/tenants/:id/version-config
func (h *TenantVersionHandler) GetTenantVersionConfig(c *gin.Context) {
	tenantID := c.Param("id")

	var config models.TenantVersionConfig
	err := h.db.Where("tenant_id = ?", tenantID).First(&config).Error

	if err == gorm.ErrRecordNotFound {
		c.JSON(http.StatusNotFound, gin.H{
			"error":      "config_not_found",
			"message":    "No version configuration found for tenant",
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	if err != nil {
		h.logger.Error("Failed to fetch tenant config", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":      "internal_error",
			"message":    "Failed to fetch configuration",
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	c.JSON(http.StatusOK, config)
}

// SetTenantVersionConfig handles POST /admin/tenants/:id/version-config
func (h *TenantVersionHandler) SetTenantVersionConfig(c *gin.Context) {
	tenantID := c.Param("id")

	var req SetVersionConfigRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":      "invalid_request",
			"message":    "Invalid request body",
			"details":    err.Error(),
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	// Check if config exists
	var config models.TenantVersionConfig
	err := h.db.Where("tenant_id = ?", tenantID).First(&config).Error

	if err == gorm.ErrRecordNotFound {
		// Create new config
		config = models.TenantVersionConfig{
			ID:                  uuid.New().String(),
			TenantID:            tenantID,
			PreferredAPIVersion: req.PreferredAPIVersion,
			FallbackAPIVersion:  req.FallbackAPIVersion,
			EnabledFeatures:     models.StringArray(req.EnabledFeatures),
			RolloutPercentage:   req.RolloutPercentage,
			MigrationStatus:     models.MigrationStatusNotStarted,
			CreatedAt:           time.Now(),
			UpdatedAt:           time.Now(),
		}

		if err := h.db.Create(&config).Error; err != nil {
			h.logger.Error("Failed to create tenant config", zap.Error(err))
			c.JSON(http.StatusInternalServerError, gin.H{
				"error":      "internal_error",
				"message":    "Failed to create configuration",
				"request_id": c.GetString("request_id"),
				"timestamp":  time.Now(),
			})
			return
		}
	} else if err != nil {
		h.logger.Error("Failed to fetch tenant config", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":      "internal_error",
			"message":    "Failed to fetch configuration",
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	} else {
		// Update existing config
		config.PreferredAPIVersion = req.PreferredAPIVersion
		config.FallbackAPIVersion = req.FallbackAPIVersion
		config.EnabledFeatures = models.StringArray(req.EnabledFeatures)
		config.RolloutPercentage = req.RolloutPercentage
		config.UpdatedAt = time.Now()

		if err := h.db.Save(&config).Error; err != nil {
			h.logger.Error("Failed to update tenant config", zap.Error(err))
			c.JSON(http.StatusInternalServerError, gin.H{
				"error":      "internal_error",
				"message":    "Failed to update configuration",
				"request_id": c.GetString("request_id"),
				"timestamp":  time.Now(),
			})
			return
		}
	}

	c.JSON(http.StatusOK, gin.H{
		"tenant_id":             config.TenantID,
		"preferred_api_version": config.PreferredAPIVersion,
		"fallback_api_version":  config.FallbackAPIVersion,
		"rollout_percentage":    config.RolloutPercentage,
		"updated_at":            config.UpdatedAt,
	})
}

// MigrateTenantVersion handles POST /admin/tenants/:id/migrate-version
func (h *TenantVersionHandler) MigrateTenantVersion(c *gin.Context) {
	tenantID := c.Param("id")

	var req MigrateTenantRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":      "invalid_request",
			"message":    "Invalid request body",
			"details":    err.Error(),
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	// Get current config
	var config models.TenantVersionConfig
	err := h.db.Where("tenant_id = ?", tenantID).First(&config).Error
	fromVersion := "v1" // Default

	if err == nil {
		fromVersion = config.PreferredAPIVersion
	} else if err != gorm.ErrRecordNotFound {
		h.logger.Error("Failed to fetch tenant config", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":      "internal_error",
			"message":    "Failed to fetch configuration",
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	// Check compatibility - verify there are backends supporting the target version
	// For simplicity, we'll check if any backends exist with compatible version
	var compatibleBackends []models.Backend
	h.db.Where("is_active = ? AND is_healthy = ?", true, true).Find(&compatibleBackends)

	hasCompatible := false
	for _, backend := range compatibleBackends {
		for _, version := range backend.CompatibleAPIVersions {
			if version == req.TargetVersion {
				hasCompatible = true
				break
			}
		}
		if hasCompatible {
			break
		}
	}

	if !hasCompatible && !req.Force {
		c.JSON(http.StatusConflict, gin.H{
			"error":             "incompatible_version",
			"message":           "No backends support the target version",
			"required_features": config.EnabledFeatures,
			"available_backends": []string{},
			"request_id":        c.GetString("request_id"),
			"timestamp":         time.Now(),
		})
		return
	}

	if req.DryRun {
		// Return dry run response
		c.JSON(http.StatusOK, MigrateTenantResponse{
			DryRun:             true,
			TenantID:           tenantID,
			FromVersion:        fromVersion,
			ToVersion:          req.TargetVersion,
			CompatibilityCheck: "PASSED",
			EstimatedDuration:  "30s",
			PotentialIssues:    []string{},
		})
		return
	}

	// Perform migration
	migrationID := uuid.New().String()
	now := time.Now()

	// Update tenant config
	config.PreferredAPIVersion = req.TargetVersion
	config.MigrationStatus = models.MigrationStatusInProgress
	config.UpdatedAt = now

	if err := h.db.Save(&config).Error; err != nil {
		h.logger.Error("Failed to update tenant config", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":      "internal_error",
			"message":    "Failed to initiate migration",
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	// In a real implementation, this would trigger background migration tasks
	// For now, we'll mark it as completed immediately
	config.MigrationStatus = models.MigrationStatusCompleted
	config.MigratedAt = &now
	h.db.Save(&config)

	c.JSON(http.StatusOK, MigrateTenantResponse{
		MigrationID:        migrationID,
		TenantID:           tenantID,
		FromVersion:        fromVersion,
		ToVersion:          req.TargetVersion,
		Status:             "IN_PROGRESS",
		CompatibilityCheck: "PASSED",
		StartedAt:          now,
	})
}

// GetVersionUsageStats handles GET /admin/versions/usage
func (h *TenantVersionHandler) GetVersionUsageStats(c *gin.Context) {
	// Get total tenants
	var totalTenants int64
	h.db.Model(&models.TenantVersionConfig{}).Count(&totalTenants)

	// Get version usage stats
	var configs []models.TenantVersionConfig
	h.db.Find(&configs)

	// Aggregate by version
	versionMap := make(map[string]int64)
	for _, config := range configs {
		versionMap[config.PreferredAPIVersion]++
	}

	// Convert to response format
	versions := make([]VersionUsage, 0)
	for version, count := range versionMap {
		percentage := float64(count) / float64(totalTenants) * 100
		versions = append(versions, VersionUsage{
			APIVersion:   version,
			TenantCount:  count,
			Percentage:   percentage,
			Backends:     0, // Could be populated from actual backend count
			LastActivity: time.Now(),
		})
	}

	// Find deprecation candidates (versions with 0 tenants)
	deprecationCandidates := make([]DeprecationCandidate, 0)
	// This would query for versions with no active tenants

	c.JSON(http.StatusOK, VersionUsageStats{
		TotalTenants:          totalTenants,
		Versions:              versions,
		DeprecationCandidates: deprecationCandidates,
	})
}
