package models

import (
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
)

// RuleSeverity represents the severity of a rule violation
type RuleSeverity string

const (
	RuleSeverityCritical RuleSeverity = "CRITICAL" // Deployment blocked
	RuleSeverityHigh     RuleSeverity = "HIGH"     // Requires approval
	RuleSeverityMedium   RuleSeverity = "MEDIUM"   // Warning only
	RuleSeverityLow      RuleSeverity = "LOW"      // Informational
)

// RuleType represents the type of breaking change rule
type RuleType string

const (
	RuleTypeEndpoint         RuleType = "ENDPOINT"          // Endpoint-level rules
	RuleTypeField            RuleType = "FIELD"             // Field-level rules
	RuleTypeTypeChange       RuleType = "TYPE_CHANGE"       // Data type changes
	RuleTypeAuthentication   RuleType = "AUTHENTICATION"    // Auth requirement changes
	RuleTypeRateLimit        RuleType = "RATE_LIMIT"        // Rate limit changes
	RuleTypeContract         RuleType = "CONTRACT"          // API contract rules
	RuleTypeCustom           RuleType = "CUSTOM"            // Custom OPA policy
)

// BreakingChangeRule defines a rule that determines if a schema change is breaking
type BreakingChangeRule struct {
	ID            uuid.UUID              `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	TenantID      *uuid.UUID             `gorm:"type:uuid;index:idx_rule_tenant" json:"tenant_id"` // NULL = global rule
	RuleName      string                 `gorm:"type:varchar(255);not null" json:"rule_name"`
	RuleType      RuleType               `gorm:"type:varchar(50);not null;index" json:"rule_type"`
	Description   string                 `gorm:"type:text" json:"description"`
	Severity      RuleSeverity           `gorm:"type:varchar(20);not null;default:'HIGH'" json:"severity"`
	
	// Policy definition
	PolicyContent string                 `gorm:"type:text" json:"policy_content"` // OPA Rego policy
	PolicyQuery   string                 `gorm:"type:varchar(255)" json:"policy_query"` // OPA query path
	
	// Rule configuration
	RuleConfig    map[string]interface{} `gorm:"type:jsonb" json:"rule_config"` // Additional configuration
	
	// Scope
	ServicePattern string                `gorm:"type:varchar(255)" json:"service_pattern"` // e.g., "user-*", "*"
	PathPattern    string                `gorm:"type:varchar(500)" json:"path_pattern"`    // e.g., "/api/v1/*"
	
	// Metadata
	IsActive      bool                   `gorm:"default:true;index" json:"is_active"`
	Priority      int                    `gorm:"default:100" json:"priority"` // Lower = higher priority
	EnforcedFrom  *time.Time             `json:"enforced_from"`               // When rule becomes active
	CreatedBy     string                 `gorm:"type:varchar(255)" json:"created_by"`
	CreatedAt     time.Time              `json:"created_at"`
	UpdatedAt     time.Time              `json:"updated_at"`
	DeletedAt     gorm.DeletedAt         `gorm:"index" json:"-"`
	
	// Relationships
	Tenant        *Tenant                `gorm:"foreignKey:TenantID" json:"-"`
}

// TableName overrides the table name
func (BreakingChangeRule) TableName() string {
	return "breaking_change_rules"
}

// IsGlobal checks if this is a global rule (applies to all tenants)
func (r *BreakingChangeRule) IsGlobal() bool {
	return r.TenantID == nil
}

// IsEnforced checks if the rule is currently enforced
func (r *BreakingChangeRule) IsEnforced() bool {
	if !r.IsActive {
		return false
	}
	
	if r.EnforcedFrom == nil {
		return true
	}
	
	return time.Now().After(*r.EnforcedFrom)
}

// MatchesService checks if rule applies to the given service
func (r *BreakingChangeRule) MatchesService(serviceName string) bool {
	if r.ServicePattern == "" || r.ServicePattern == "*" {
		return true
	}
	
	// Simple wildcard matching (can be enhanced)
	if r.ServicePattern == serviceName {
		return true
	}
	
	// TODO: Implement glob pattern matching
	return false
}

// MatchesPath checks if rule applies to the given path
func (r *BreakingChangeRule) MatchesPath(path string) bool {
	if r.PathPattern == "" || r.PathPattern == "*" {
		return true
	}
	
	// Simple wildcard matching (can be enhanced)
	if r.PathPattern == path {
		return true
	}
	
	// TODO: Implement glob pattern matching
	return false
}

// RuleViolation represents a detected violation of a breaking change rule
type RuleViolation struct {
	ID              uuid.UUID              `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	RuleID          uuid.UUID              `gorm:"type:uuid;not null;index:idx_violation_rule" json:"rule_id"`
	SchemaVersionID string                 `gorm:"type:varchar(255);index:idx_violation_schema" json:"schema_version_id"`
	ServiceName     string                 `gorm:"type:varchar(255);not null;index" json:"service_name"`
	OldVersion      string                 `gorm:"type:varchar(50)" json:"old_version"`
	NewVersion      string                 `gorm:"type:varchar(50);not null" json:"new_version"`
	
	// Violation details
	ViolationType   string                 `gorm:"type:varchar(100);not null" json:"violation_type"`
	Path            string                 `gorm:"type:varchar(500)" json:"path"`
	Field           string                 `gorm:"type:varchar(255)" json:"field"`
	Severity        RuleSeverity           `gorm:"type:varchar(20);not null" json:"severity"`
	Message         string                 `gorm:"type:text;not null" json:"message"`
	Details         map[string]interface{} `gorm:"type:jsonb" json:"details"`
	
	// Policy evaluation result
	PolicyDecision  bool                   `json:"policy_decision"`          // OPA decision result
	PolicyOutput    map[string]interface{} `gorm:"type:jsonb" json:"policy_output"` // Full OPA output
	
	// Resolution
	IsResolved      bool                   `gorm:"default:false;index" json:"is_resolved"`
	ResolvedBy      string                 `gorm:"type:varchar(255)" json:"resolved_by"`
	ResolvedAt      *time.Time             `json:"resolved_at"`
	Resolution      string                 `gorm:"type:text" json:"resolution"` // How it was resolved
	
	// Metadata
	DetectedAt      time.Time              `gorm:"not null;index" json:"detected_at"`
	CreatedAt       time.Time              `json:"created_at"`
	UpdatedAt       time.Time              `json:"updated_at"`
	
	// Relationships
	Rule            BreakingChangeRule     `gorm:"foreignKey:RuleID" json:"rule,omitempty"`
	SchemaVersion   SchemaVersion          `gorm:"foreignKey:SchemaVersionID" json:"schema_version,omitempty"`
}

// TableName overrides the table name
func (RuleViolation) TableName() string {
	return "rule_violations"
}

// Resolve marks the violation as resolved
func (v *RuleViolation) Resolve(resolvedBy, resolution string) {
	now := time.Now()
	v.IsResolved = true
	v.ResolvedBy = resolvedBy
	v.ResolvedAt = &now
	v.Resolution = resolution
}

// IsCritical checks if violation is critical (blocks deployment)
func (v *RuleViolation) IsCritical() bool {
	return v.Severity == RuleSeverityCritical
}

// RequiresApproval checks if violation requires manual approval
func (v *RuleViolation) RequiresApproval() bool {
	return v.Severity == RuleSeverityCritical || v.Severity == RuleSeverityHigh
}
