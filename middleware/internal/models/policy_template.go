package models

import (
	"database/sql/driver"
	"encoding/json"
	"time"

	"github.com/google/uuid"
	"github.com/lib/pq"
	"gorm.io/gorm"
)

// JSONB is a custom type for handling JSONB columns (objects)
type JSONB map[string]interface{}

// Value implements the driver.Valuer interface for JSONB
func (j JSONB) Value() (driver.Value, error) {
	if j == nil {
		return json.Marshal(map[string]interface{}{})
	}
	return json.Marshal(j)
}

// Scan implements the sql.Scanner interface for JSONB
func (j *JSONB) Scan(value interface{}) error {
	if value == nil {
		*j = make(map[string]interface{})
		return nil
	}

	bytes, ok := value.([]byte)
	if !ok {
		return nil
	}

	return json.Unmarshal(bytes, j)
}

// JSONArray is a custom type for handling JSONB array columns (stores []interface{})
type JSONArray []interface{}

// Value implements the driver.Valuer interface for JSONArray
func (j JSONArray) Value() (driver.Value, error) {
	if j == nil {
		return json.Marshal([]interface{}{})
	}
	return json.Marshal(j)
}

// Scan implements the sql.Scanner interface for JSONArray
func (j *JSONArray) Scan(value interface{}) error {
	if value == nil {
		*j = []interface{}{}
		return nil
	}

	bytes, ok := value.([]byte)
	if !ok {
		return nil
	}

	return json.Unmarshal(bytes, j)
}

// PolicyTemplateCategory represents template categories
type PolicyTemplateCategory string

const (
	PolicyCategorySecurity          PolicyTemplateCategory = "SECURITY"
	PolicyCategoryAccessControl     PolicyTemplateCategory = "ACCESS_CONTROL"
	PolicyCategoryFeatureManagement PolicyTemplateCategory = "FEATURE_MANAGEMENT"
	PolicyCategoryBreakingChanges   PolicyTemplateCategory = "BREAKING_CHANGES"
)

// PolicyTemplate represents a reusable policy template
type PolicyTemplate struct {
	ID          string                 `json:"id" gorm:"primaryKey;type:uuid"`
	Name        string                 `json:"name" gorm:"unique;not null"`
	Category    PolicyTemplateCategory `json:"category" gorm:"not null"`
	Description string                 `json:"description" gorm:"type:text"`

	// Template content with parameter placeholders
	TemplateContent string `json:"template_content" gorm:"type:text;not null"`

	// Policy scope (NEW)
	PolicyScope string `json:"policy_scope" gorm:"default:'TENANT'"`

	// Parameter schema (JSON Schema format)
	ParameterSchema   JSONB `json:"parameter_schema" gorm:"type:jsonb"`
	ExampleParameters JSONB `json:"example_parameters" gorm:"type:jsonb"`

	// Metadata
	Version         string         `json:"version" gorm:"default:'v1.0.0'"`
	IsSystemDefined bool           `json:"is_system_defined" gorm:"default:false"`
	IsActive        bool           `json:"is_active" gorm:"default:true"`
	Tags            pq.StringArray `json:"tags" gorm:"type:text[]"`

	// Audit fields
	CreatedBy string    `json:"created_by"`
	UpdatedBy string    `json:"updated_by"`
	CreatedAt time.Time `json:"created_at"`
	UpdatedAt time.Time `json:"updated_at"`
}

// TableName overrides the table name
func (PolicyTemplate) TableName() string {
	return "policy_templates"
}

// BeforeCreate generates ID
func (pt *PolicyTemplate) BeforeCreate(tx *gorm.DB) error {
	if pt.ID == "" {
		pt.ID = uuid.New().String()
	}
	return nil
}

// ValidateParameters checks if provided parameters match the schema
func (pt *PolicyTemplate) ValidateParameters(params map[string]interface{}) error {
	// TODO: Implement JSON Schema validation
	// For now, basic check that required fields exist
	required, ok := pt.ParameterSchema["required"].([]interface{})
	if !ok {
		return nil
	}

	for _, reqField := range required {
		fieldName := reqField.(string)
		if _, exists := params[fieldName]; !exists {
			return &ValidationError{
				Field:   fieldName,
				Message: "Required parameter missing",
			}
		}
	}

	return nil
}

// GenerationStatus represents policy generation status
type GenerationStatus string

const (
	GenerationStatusPending           GenerationStatus = "PENDING"
	GenerationStatusGenerated         GenerationStatus = "GENERATED"
	GenerationStatusFailed            GenerationStatus = "FAILED"
	GenerationStatusNeedsRegeneration GenerationStatus = "NEEDS_REGENERATION"
)

// TenantPolicyBinding links a tenant to a policy template with custom parameters
type TenantPolicyBinding struct {
	ID               string         `json:"id" gorm:"primaryKey;type:uuid"`
	TenantID         string         `json:"tenant_id" gorm:"not null"`
	PolicyTemplateID string         `json:"policy_template_id" gorm:"column:template_id;type:uuid;not null"`
	PolicyTemplate   PolicyTemplate `json:"policy_template,omitempty" gorm:"foreignKey:PolicyTemplateID"`

	// Database columns that exist
	EndpointPattern   string     `json:"endpoint_pattern" gorm:"type:varchar(500);not null"`
	Method            string     `json:"method" gorm:"type:varchar(10);not null"`
	Parameters        JSONB      `json:"parameters" gorm:"type:jsonb"`
	Enabled           bool       `json:"enabled" gorm:"default:true"`
	Priority          int        `json:"priority" gorm:"default:100"`
	EffectiveFrom     *time.Time `json:"effective_from"`
	EffectiveTo       *time.Time `json:"effective_to"`
	RolloutPercentage int        `json:"rollout_percentage" gorm:"default:100"`
	CreatedBy         string     `json:"created_by"`
	CreatedAt         time.Time  `json:"created_at"`
	UpdatedAt         time.Time  `json:"updated_at"`

	// Fields that don't exist in DB - ignored by GORM
	CustomizationID   *string          `json:"customization_id,omitempty" gorm:"-"`
	IsDefault         bool             `json:"is_default" gorm:"-"`
	GeneratedPolicyID *string          `json:"generated_policy_id" gorm:"-"`
	GeneratedPolicy   *PolicyVersion   `json:"generated_policy,omitempty" gorm:"-"`
	BindingName       string           `json:"binding_name" gorm:"-"`
	IsActive          bool             `json:"is_active" gorm:"-"`
	AutoRegenerate    bool             `json:"auto_regenerate" gorm:"-"`
	LastGeneratedAt   *time.Time       `json:"last_generated_at" gorm:"-"`
	GenerationStatus  GenerationStatus `json:"generation_status" gorm:"-"`
	GenerationError   string           `json:"generation_error" gorm:"-"`
	UpdatedBy         string           `json:"updated_by" gorm:"-"`
}

// TableName overrides the table name
func (TenantPolicyBinding) TableName() string {
	return "tenant_policy_bindings"
}

// BeforeCreate generates ID
func (tpb *TenantPolicyBinding) BeforeCreate(tx *gorm.DB) error {
	if tpb.ID == "" {
		tpb.ID = uuid.New().String()
	}
	return nil
}

// NeedsRegeneration checks if the binding needs policy regeneration
func (tpb *TenantPolicyBinding) NeedsRegeneration() bool {
	return tpb.GenerationStatus == GenerationStatusPending ||
		tpb.GenerationStatus == GenerationStatusNeedsRegeneration ||
		tpb.GenerationStatus == GenerationStatusFailed
}

// PolicyGenerationLog tracks policy generation history
type PolicyGenerationLog struct {
	ID        string              `json:"id" gorm:"primaryKey;type:uuid"`
	BindingID string              `json:"binding_id" gorm:"type:uuid;not null"`
	Binding   TenantPolicyBinding `json:"binding,omitempty" gorm:"foreignKey:BindingID"`

	// Generation context
	TriggerType string `json:"trigger_type" gorm:"not null"` // MANUAL, AUTO, TEMPLATE_UPDATE, PARAMETER_CHANGE
	TriggeredBy string `json:"triggered_by"`

	// Generation result
	Status            string  `json:"status" gorm:"not null"` // SUCCESS, FAILED, SKIPPED
	GeneratedPolicyID *string `json:"generated_policy_id"`

	// Debug information
	TemplateVersion string                 `json:"template_version"`
	ParametersUsed  map[string]interface{} `json:"parameters_used" gorm:"type:jsonb"`
	GeneratedRego   string                 `json:"generated_rego" gorm:"type:text"`
	ErrorMessage    string                 `json:"error_message" gorm:"type:text"`
	ExecutionTimeMs int                    `json:"execution_time_ms"`

	CreatedAt time.Time `json:"created_at"`
}

// TableName overrides the table name
func (PolicyGenerationLog) TableName() string {
	return "policy_generation_logs"
}

// BeforeCreate generates ID
func (pgl *PolicyGenerationLog) BeforeCreate(tx *gorm.DB) error {
	if pgl.ID == "" {
		pgl.ID = uuid.New().String()
	}
	return nil
}

// FeatureType represents types of features that have version requirements
type FeatureType string

const (
	FeatureTypeExtension     FeatureType = "EXTENSION"
	FeatureTypeCustomization FeatureType = "CUSTOMIZATION"
	FeatureTypeAPIFeature    FeatureType = "API_FEATURE"
)

// EndpointVersionRequirement defines API version requirements for features
type EndpointVersionRequirement struct {
	ID string `json:"id" gorm:"primaryKey;type:uuid"`

	// Feature identification
	FeatureKey  string      `json:"feature_key" gorm:"not null"`
	FeatureType FeatureType `json:"feature_type" gorm:"not null"`

	// Version requirements
	MinimumAPIVersion string      `json:"minimum_api_version" gorm:"not null"`
	MaximumAPIVersion *string     `json:"maximum_api_version"`
	SupportedVersions StringArray `json:"supported_versions" gorm:"type:text[]"`

	// Route restrictions
	AppliesToRoutes StringArray `json:"applies_to_routes" gorm:"type:text[]"`

	// Policy integration
	EnforcementPolicy string `json:"enforcement_policy" gorm:"type:text"`

	// Metadata
	Description       string  `json:"description" gorm:"type:text"`
	DeprecationNotice string  `json:"deprecation_notice" gorm:"type:text"`
	MigrationGuideURL *string `json:"migration_guide_url"`

	IsActive  bool      `json:"is_active" gorm:"default:true"`
	CreatedBy string    `json:"created_by"`
	CreatedAt time.Time `json:"created_at"`
	UpdatedAt time.Time `json:"updated_at"`
}

// TableName overrides the table name
func (EndpointVersionRequirement) TableName() string {
	return "endpoint_version_requirements"
}

// BeforeCreate generates ID
func (evr *EndpointVersionRequirement) BeforeCreate(tx *gorm.DB) error {
	if evr.ID == "" {
		evr.ID = uuid.New().String()
	}
	return nil
}

// SupportsVersion checks if a given API version meets the requirement
func (evr *EndpointVersionRequirement) SupportsVersion(apiVersion string) bool {
	// If explicit list provided, check against it
	if len(evr.SupportedVersions) > 0 {
		for _, v := range evr.SupportedVersions {
			if v == apiVersion {
				return true
			}
		}
		return false
	}

	// Otherwise use min/max range check
	// Simple string comparison (in production, use proper semver comparison)
	if apiVersion < evr.MinimumAPIVersion {
		return false
	}

	if evr.MaximumAPIVersion != nil && apiVersion > *evr.MaximumAPIVersion {
		return false
	}

	return true
}

// AppliesToRoute checks if this requirement applies to a specific route
func (evr *EndpointVersionRequirement) AppliesToRoute(route string) bool {
	// Empty list = applies to all routes
	if len(evr.AppliesToRoutes) == 0 {
		return true
	}

	// Check if route matches any pattern
	for _, pattern := range evr.AppliesToRoutes {
		if matchesPattern(route, pattern) {
			return true
		}
	}

	return false
}

// matchesPattern performs simple wildcard matching
func matchesPattern(path, pattern string) bool {
	// Exact match
	if path == pattern {
		return true
	}

	// Wildcard pattern
	if len(pattern) > 2 && pattern[len(pattern)-2:] == "/*" {
		prefix := pattern[:len(pattern)-2]
		return len(path) >= len(prefix) && path[:len(prefix)] == prefix
	}

	return false
}

// ActiveTenantPolicy represents the view data for active tenant policies
type ActiveTenantPolicy struct {
	BindingID        string                 `json:"binding_id"`
	TenantID         string                 `json:"tenant_id"`
	BindingName      string                 `json:"binding_name"`
	TemplateName     string                 `json:"template_name"`
	Category         PolicyTemplateCategory `json:"category"`
	TemplateVersion  string                 `json:"template_version"`
	Parameters       map[string]interface{} `json:"parameters"`
	Priority         int                    `json:"priority"`
	GenerationStatus GenerationStatus       `json:"generation_status"`
	LastGeneratedAt  *time.Time             `json:"last_generated_at"`
	PolicyVersionID  *string                `json:"policy_version_id"`
	PolicyVersion    *string                `json:"policy_version"`
	PolicyIsActive   *bool                  `json:"policy_is_active"`
}

// PolicyTemplateUsage represents template usage statistics
type PolicyTemplateUsage struct {
	TemplateID            string                 `json:"template_id"`
	TemplateName          string                 `json:"template_name"`
	Category              PolicyTemplateCategory `json:"category"`
	TotalBindings         int                    `json:"total_bindings"`
	ActiveBindings        int                    `json:"active_bindings"`
	SuccessfulGenerations int                    `json:"successful_generations"`
	FailedGenerations     int                    `json:"failed_generations"`
	LastGenerationTime    *time.Time             `json:"last_generation_time"`
}

// MarshalJSON custom JSON marshaling for JSONB fields
func (pt *PolicyTemplate) MarshalJSON() ([]byte, error) {
	type Alias PolicyTemplate
	return json.Marshal(&struct {
		*Alias
	}{
		Alias: (*Alias)(pt),
	})
}

// UnmarshalJSON custom JSON unmarshaling for JSONB fields
func (pt *PolicyTemplate) UnmarshalJSON(data []byte) error {
	type Alias PolicyTemplate
	aux := &struct {
		*Alias
	}{
		Alias: (*Alias)(pt),
	}
	return json.Unmarshal(data, aux)
}
