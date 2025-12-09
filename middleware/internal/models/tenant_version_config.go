package models

import (
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
)

// MigrationStatus represents the status of a tenant migration
type MigrationStatus string

const (
	MigrationStatusNotStarted MigrationStatus = "NOT_STARTED"
	MigrationStatusInProgress MigrationStatus = "IN_PROGRESS"
	MigrationStatusCompleted  MigrationStatus = "COMPLETED"
	MigrationStatusFailed     MigrationStatus = "FAILED"
	MigrationStatusRolledBack MigrationStatus = "ROLLED_BACK"
)

// TenantVersionConfig stores version preferences and migration state for a tenant
type TenantVersionConfig struct {
	ID                   string          `json:"id" gorm:"primaryKey"`
	TenantID             string          `json:"tenant_id" gorm:"not null;uniqueIndex;index:idx_tenant_version_config_tenant_id"`
	PreferredAPIVersion  string          `json:"preferred_api_version" gorm:"not null"`    // e.g., "v2"
	FallbackAPIVersion   string          `json:"fallback_api_version"`                     // e.g., "v1"
	PinnedBackendVersion string          `json:"pinned_backend_version"`                   // Optional: pin to specific backend version
	EnabledFeatures      StringArray     `json:"enabled_features" gorm:"type:text[]"`      // e.g., ["pagination", "filtering"]
	RolloutPercentage    int             `json:"rollout_percentage" gorm:"default:100"`    // 0-100, for gradual rollouts
	MigrationStatus      MigrationStatus `json:"migration_status" gorm:"default:'NOT_STARTED'"`
	MigratedAt           *time.Time      `json:"migrated_at"`
	MigrationNotes       string          `json:"migration_notes" gorm:"type:text"`         // Admin notes about migration
	CreatedAt            time.Time       `json:"created_at"`
	UpdatedAt            time.Time       `json:"updated_at"`
}

// TableName overrides the table name
func (TenantVersionConfig) TableName() string {
	return "tenant_version_configs"
}

// BeforeCreate generates ID
func (t *TenantVersionConfig) BeforeCreate(tx *gorm.DB) error {
	if t.ID == "" {
		t.ID = uuid.New().String()
	}
	return nil
}

// IsFullyMigrated checks if migration is complete
func (t *TenantVersionConfig) IsFullyMigrated() bool {
	return t.MigrationStatus == MigrationStatusCompleted && t.RolloutPercentage == 100
}

// CanRollback checks if tenant can rollback to previous version
func (t *TenantVersionConfig) CanRollback() bool {
	return t.MigrationStatus == MigrationStatusCompleted && t.FallbackAPIVersion != ""
}
