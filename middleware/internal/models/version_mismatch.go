package models

import (
	"time"

	"gorm.io/gorm"
)

// CustomizationVersionBinding tracks which API version a customization expects
type CustomizationVersionBinding struct {
	ID               uint           `gorm:"primaryKey" json:"id"`
	TenantID         string         `gorm:"type:varchar(255);not null;index:idx_tenant_customization" json:"tenant_id"`
	CustomizationID  string         `gorm:"type:varchar(255);not null;index:idx_tenant_customization" json:"customization_id"`
	ExpectedVersion  string         `gorm:"type:varchar(50);not null" json:"expected_version"`
	BindingSource    string         `gorm:"type:varchar(50);not null" json:"binding_source"` // 'declaration', 'inference', 'manual'
	Confidence       float64        `gorm:"type:decimal(5,2);default:1.0" json:"confidence"`  // 0.0-1.0 for inferred bindings
	IsActive         bool           `gorm:"default:true;index" json:"is_active"`              // Whether customization is active
	ExpiresAt        *time.Time     `gorm:"type:timestamp;index" json:"expires_at"`           // Optional expiration date
	LastVerified     time.Time      `gorm:"type:timestamp" json:"last_verified"`
	VerificationData string         `gorm:"type:jsonb" json:"verification_data"` // Store evidence of version usage
	CreatedAt        time.Time      `json:"created_at"`
	UpdatedAt        time.Time      `json:"updated_at"`
	DeletedAt        gorm.DeletedAt `gorm:"index" json:"-"`
}

// TableName sets the table name for GORM
func (CustomizationVersionBinding) TableName() string {
	return "customization_version_bindings"
}

// VersionMismatch tracks occurrences of runtime version mismatches
type VersionMismatch struct {
	ID                   uint           `gorm:"primaryKey" json:"id"`
	TenantID             string         `gorm:"type:varchar(255);not null;index:idx_tenant_mismatch" json:"tenant_id"`
	CustomizationID      string         `gorm:"type:varchar(255);not null;index:idx_tenant_mismatch" json:"customization_id"`
	ExpectedVersion      string         `gorm:"type:varchar(50);not null" json:"expected_version"`
	RequestedVersion     string         `gorm:"type:varchar(50);not null" json:"requested_version"`
	Endpoint             string         `gorm:"type:varchar(500);not null" json:"endpoint"`
	HTTPMethod           string         `gorm:"type:varchar(10);not null" json:"http_method"`
	FirstOccurrence      time.Time      `gorm:"type:timestamp;not null" json:"first_occurrence"`
	LastOccurrence       time.Time      `gorm:"type:timestamp;not null" json:"last_occurrence"`
	OccurrenceCount      int64          `gorm:"default:1" json:"occurrence_count"`
	Severity             string         `gorm:"type:varchar(20);default:'MEDIUM'" json:"severity"` // CRITICAL, HIGH, MEDIUM, LOW
	ImpactAssessment     string         `gorm:"type:jsonb" json:"impact_assessment"`
	ResolutionStatus     string         `gorm:"type:varchar(50);default:'UNRESOLVED'" json:"resolution_status"` // UNRESOLVED, ACKNOWLEDGED, RESOLVED, IGNORED
	ResolutionNotes      string         `gorm:"type:text" json:"resolution_notes"`
	ResolvedAt           *time.Time     `gorm:"type:timestamp" json:"resolved_at,omitempty"`
	ResolvedBy           string         `gorm:"type:varchar(255)" json:"resolved_by,omitempty"`
	CreatedAt            time.Time      `json:"created_at"`
	UpdatedAt            time.Time      `json:"updated_at"`
	DeletedAt            gorm.DeletedAt `gorm:"index" json:"-"`
}

// TableName sets the table name for GORM
func (VersionMismatch) TableName() string {
	return "version_mismatches"
}

// MismatchEvent represents an event for the event queue
type MismatchEvent struct {
	TenantID         string    `json:"tenant_id"`
	CustomizationID  string    `json:"customization_id"`
	ExpectedVersion  string    `json:"expected_version"`
	RequestedVersion string    `json:"requested_version"`
	Endpoint         string    `json:"endpoint"`
	HTTPMethod       string    `json:"http_method"`
	Timestamp        time.Time `json:"timestamp"`
	RequestID        string    `json:"request_id,omitempty"`
	UserAgent        string    `json:"user_agent,omitempty"`
}

// MismatchKey generates a unique key for grouping mismatches
func (m *MismatchEvent) MismatchKey() string {
	return m.TenantID + ":" + m.CustomizationID + ":" + m.ExpectedVersion + ":" + m.RequestedVersion + ":" + m.Endpoint + ":" + m.HTTPMethod
}
