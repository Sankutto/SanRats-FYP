package models

import (
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
)

// EndpointPolicyMapping links API endpoints to required policy templates
type EndpointPolicyMapping struct {
	ID              uuid.UUID `json:"id" gorm:"type:uuid;primaryKey"`
	EndpointPattern string    `json:"endpoint_pattern" gorm:"type:varchar(500);not null"`
	HTTPMethod      string    `json:"http_method" gorm:"type:varchar(10);not null"`
	
	// Policy association
	PolicyTemplateID uuid.UUID       `json:"policy_template_id" gorm:"type:uuid;not null"`
	PolicyTemplate   *PolicyTemplate `json:"policy_template,omitempty" gorm:"foreignKey:PolicyTemplateID"`
	
	IsRequired          bool   `json:"is_required" gorm:"default:true"`
	Priority            int    `json:"priority" gorm:"default:100"`
	
	// Scope control
	AppliesToScope   string  `json:"applies_to_scope" gorm:"type:varchar(50);default:'ALL'"`
	CustomizationID  *string `json:"customization_id,omitempty" gorm:"type:varchar(255)"`
	
	// Common API handling
	AllowWithoutPolicy bool   `json:"allow_without_policy" gorm:"default:false"`
	
	// Metadata
	Description string `json:"description" gorm:"type:text"`
	IsActive    bool   `json:"is_active" gorm:"default:true;index"`
	
	// Audit
	CreatedAt time.Time `json:"created_at"`
	UpdatedAt time.Time `json:"updated_at"`
	CreatedBy string    `json:"created_by" gorm:"type:varchar(255)"`
}

// TableName specifies the table name
func (EndpointPolicyMapping) TableName() string {
	return "endpoint_policy_mappings"
}

// BeforeCreate hook
func (epm *EndpointPolicyMapping) BeforeCreate(tx *gorm.DB) error {
	if epm.ID == uuid.Nil {
		epm.ID = uuid.New()
	}
	return nil
}

// EndpointPolicyCoverage represents the view of endpoint policy coverage
type EndpointPolicyCoverage struct {
	ID               uuid.UUID `json:"id"`
	EndpointPattern  string    `json:"endpoint_pattern"`
	HTTPMethod       string    `json:"http_method"`
	AppliesToScope   string    `json:"applies_to_scope"`
	CustomizationID  *string   `json:"customization_id,omitempty"`
	PolicyName       string    `json:"policy_name"`
	PolicyCategory   string    `json:"policy_category"`
	PolicyScope      string    `json:"policy_scope"`
	IsRequired       bool      `json:"is_required"`
	AllowWithoutPolicy bool    `json:"allow_without_policy"`
	Priority         int       `json:"priority"`
	TenantCount      int       `json:"tenant_count"`
}

// TableName for the view
func (EndpointPolicyCoverage) TableName() string {
	return "endpoint_policy_coverage"
}

// EndpointPolicyInfo represents resolved policy information for an endpoint
type EndpointPolicyInfo struct {
	PolicyTemplateID uuid.UUID `json:"policy_template_id"`
	PolicyName       string    `json:"policy_name"`
	IsRequired       bool      `json:"is_required"`
	Priority         int       `json:"priority"`
	AppliesToScope   string    `json:"applies_to_scope"`
}
