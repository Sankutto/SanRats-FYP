package models

import (
	"time"

	"github.com/google/uuid"
)

// PolicyVersion represents a versioned OPA policy
type PolicyVersion struct {
	ID                  string     `json:"id" gorm:"primaryKey"`
	Name                string     `json:"name" gorm:"not null;index:idx_policy_version_name"`          // e.g., "tenant_route"
	Version             string     `json:"version" gorm:"not null;index:idx_policy_version_name"`       // e.g., "v3.0.0"
	RegoContent         string     `json:"rego_content" gorm:"type:text;not null"`                      // Full Rego policy code
	Author              string     `json:"author" gorm:"not null"`                                      // User/system that created
	Changelog           string     `json:"changelog" gorm:"type:text"`                                  // Description of changes
	IsActive            bool       `json:"is_active" gorm:"default:false;index"`                        // Only one active per name
	IsShadow            bool       `json:"is_shadow" gorm:"default:false"`                              // Shadow mode testing
	EvaluationCount     int64      `json:"evaluation_count" gorm:"default:0"`                           // Number of evaluations
	DecisionDivergence  float64    `json:"decision_divergence" gorm:"default:0"`                        // % divergence from active policy
	CreatedAt           time.Time  `json:"created_at"`
	ActivatedAt         *time.Time `json:"activated_at"`                                                // When it became active
	DeactivatedAt       *time.Time `json:"deactivated_at"`                                              // When it was deactivated
	UpdatedAt           time.Time  `json:"updated_at"`
}

// TableName overrides the table name
func (PolicyVersion) TableName() string {
	return "policy_versions"
}

// BeforeCreate generates ID
func (p *PolicyVersion) BeforeCreate() error {
	if p.ID == "" {
		p.ID = uuid.New().String()
	}
	return nil
}

// Activate marks the policy as active
func (p *PolicyVersion) Activate() {
	now := time.Now()
	p.IsActive = true
	p.ActivatedAt = &now
	p.IsShadow = false // Disable shadow mode when activating
}

// Deactivate marks the policy as inactive
func (p *PolicyVersion) Deactivate() {
	now := time.Now()
	p.IsActive = false
	p.DeactivatedAt = &now
}

// EnableShadowMode enables shadow mode testing
func (p *PolicyVersion) EnableShadowMode() {
	p.IsShadow = true
}

// DisableShadowMode disables shadow mode testing
func (p *PolicyVersion) DisableShadowMode() {
	p.IsShadow = false
}

// UpdateDivergence updates the decision divergence metric
func (p *PolicyVersion) UpdateDivergence(divergence float64) {
	p.DecisionDivergence = divergence
}

// IncrementEvaluationCount increments the evaluation counter
func (p *PolicyVersion) IncrementEvaluationCount() {
	p.EvaluationCount++
}

// GetFullVersion returns name@version identifier
func (p *PolicyVersion) GetFullVersion() string {
	return p.Name + "@" + p.Version
}
