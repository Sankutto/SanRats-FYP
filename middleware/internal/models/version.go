package models

import (
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
)

// TenantVersionConfig stores per-tenant API version preferences
type TenantVersionConfig struct {
	ID                   uuid.UUID              `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	TenantID             uuid.UUID              `gorm:"type:uuid;not null;uniqueIndex" json:"tenant_id"`
	PreferredAPIVersion  string                 `gorm:"type:varchar(20);default:'v1'" json:"preferred_api_version"`
	FallbackAPIVersion   string                 `gorm:"type:varchar(20);default:'v1'" json:"fallback_api_version"`
	EnabledFeatures      []string               `gorm:"type:jsonb" json:"enabled_features"`
	RolloutPercentage    int                    `gorm:"default:100" json:"rollout_percentage"` // 0-100
	MigrationStatus      string                 `gorm:"type:varchar(50);default:'stable'" json:"migration_status"` // stable, migrating, rollback
	MigrationStartedAt   *time.Time             `json:"migration_started_at"`
	MigrationCompletedAt *time.Time             `json:"migration_completed_at"`
	Metadata             map[string]interface{} `gorm:"type:jsonb" json:"metadata"`
	IsActive             bool                   `gorm:"default:true" json:"is_active"`
	CreatedAt            time.Time              `json:"created_at"`
	UpdatedAt            time.Time              `json:"updated_at"`
	DeletedAt            gorm.DeletedAt         `gorm:"index" json:"-"`
}

func (TenantVersionConfig) TableName() string {
	return "tenant_version_configs"
}

// VersionUsageStats tracks version usage metrics
type VersionUsageStats struct {
	ID           uuid.UUID      `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	TenantID     uuid.UUID      `gorm:"type:uuid;index" json:"tenant_id"`
	APIVersion   string         `gorm:"type:varchar(20);index" json:"api_version"`
	ServiceName  string         `gorm:"type:varchar(100);index" json:"service_name"`
	RequestCount int64          `gorm:"default:0" json:"request_count"`
	ErrorCount   int64          `gorm:"default:0" json:"error_count"`
	LastUsedAt   time.Time      `json:"last_used_at"`
	Date         time.Time      `gorm:"index" json:"date"` // For daily aggregation
	CreatedAt    time.Time      `json:"created_at"`
	UpdatedAt    time.Time      `json:"updated_at"`
	DeletedAt    gorm.DeletedAt `gorm:"index" json:"-"`
}

func (VersionUsageStats) TableName() string {
	return "version_usage_stats"
}

// VersionSource represents where the version came from
type VersionSource string

const (
	VersionSourceURL          VersionSource = "url"           // /api/v2/users
	VersionSourceAcceptHeader VersionSource = "accept_header" // Accept-Version: v2
	VersionSourceAPIHeader    VersionSource = "api_header"    // X-API-Version: v2
	VersionSourceTenant       VersionSource = "tenant_config" // Tenant preference
	VersionSourceDefault      VersionSource = "default"       // Fallback to v1
)

// VersionInfo contains resolved version information
type VersionInfo struct {
	Version       string        `json:"version"`        // e.g., "v2", "v2.1", "v2.1.0"
	MajorVersion  string        `json:"major_version"`  // e.g., "v2"
	MinorVersion  string        `json:"minor_version"`  // e.g., "1"
	PatchVersion  string        `json:"patch_version"`  // e.g., "0"
	Source        VersionSource `json:"source"`         // Where version came from
	IsDeprecated  bool          `json:"is_deprecated"`  // Whether version is deprecated
	Features      []string      `json:"features"`       // Enabled features for this version
}
