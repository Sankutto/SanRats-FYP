package models

import (
	"fmt"
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
)

// PolicyVersion represents a versioned OPA policy
type PolicyVersion struct {
	ID                  string     `json:"id" gorm:"primaryKey"`
	Name                string     `json:"name" gorm:"not null;index:idx_policy_version_name"`          // e.g., "tenant_route"
	Version             string     `json:"version" gorm:"not null;index:idx_policy_version_name"`       // e.g., "v3.0.0"
	RegoContent         string     `json:"rego_content" gorm:"type:text;not null"`                      // Full Rego policy code
	Author              string     `json:"author" gorm:"not null"`                                      // User/system that created
	Changelog           string     `json:"changelog" gorm:"type:text"`                                  // Description of changes
	
	// Approval workflow
	ApprovalStatus      string     `json:"approval_status" gorm:"type:varchar(20);default:'draft';index"` // draft, pending, approved, rejected
	ApprovedBy          *string    `json:"approved_by" gorm:"type:varchar(255)"`                       // Email of approver
	ApprovedAt          *time.Time `json:"approved_at"`                                                // When approved
	RejectedBy          *string    `json:"rejected_by" gorm:"type:varchar(255)"`                       // Email of rejecter
	RejectedAt          *time.Time `json:"rejected_at"`                                                // When rejected
	RejectionReason     string     `json:"rejection_reason" gorm:"type:text"`                          // Why rejected
	
	// Deployment
	IsActive            bool       `json:"is_active" gorm:"default:false;index"`                        // Only one active per name
	IsShadow            bool       `json:"is_shadow" gorm:"default:false"`                              // Shadow mode testing
	RolloutPercentage   int        `json:"rollout_percentage" gorm:"default:0"`                         // Staged rollout: 0, 10, 50, 100
	
	// Metrics
	EvaluationCount     int64      `json:"evaluation_count" gorm:"default:0"`                           // Number of evaluations
	DecisionDivergence  float64    `json:"decision_divergence" gorm:"default:0"`                        // % divergence from active policy
	
	// Timestamps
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
func (p *PolicyVersion) BeforeCreate(tx *gorm.DB) error {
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

// SubmitForApproval marks policy as pending approval
func (p *PolicyVersion) SubmitForApproval() {
	p.ApprovalStatus = "pending"
}

// Approve approves the policy for deployment
func (p *PolicyVersion) Approve(approverEmail string) {
	now := time.Now()
	p.ApprovalStatus = "approved"
	p.ApprovedBy = &approverEmail
	p.ApprovedAt = &now
}

// Reject rejects the policy with a reason
func (p *PolicyVersion) Reject(rejecterEmail, reason string) {
	now := time.Now()
	p.ApprovalStatus = "rejected"
	p.RejectedBy = &rejecterEmail
	p.RejectedAt = &now
	p.RejectionReason = reason
}

// CanActivate checks if policy can be activated
func (p *PolicyVersion) CanActivate() bool {
	return p.ApprovalStatus == "approved" && !p.IsActive
}

// UpdateRolloutPercentage updates staged rollout percentage
func (p *PolicyVersion) UpdateRolloutPercentage(percentage int) error {
	if percentage < 0 || percentage > 100 {
		return fmt.Errorf("rollout percentage must be between 0 and 100")
	}
	p.RolloutPercentage = percentage
	return nil
}
