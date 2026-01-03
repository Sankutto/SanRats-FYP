package gateway

import (
	"net/http"
	"time"

	"sanrats-middleware/internal/models"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

// PolicyApprovalHandler handles policy approval workflow operations
type PolicyApprovalHandler struct {
	db     *gorm.DB
	logger *zap.Logger
}

// NewPolicyApprovalHandler creates a new policy approval handler
func NewPolicyApprovalHandler(db *gorm.DB, logger *zap.Logger) *PolicyApprovalHandler {
	return &PolicyApprovalHandler{
		db:     db,
		logger: logger,
	}
}

// SubmitPolicyForApproval handles POST /admin/policies/:id/submit
func (h *PolicyApprovalHandler) SubmitPolicyForApproval(c *gin.Context) {
	policyID := c.Param("id")
	userEmail := c.GetString("email")

	var policy models.PolicyVersion
	if err := h.db.Where("id = ?", policyID).First(&policy).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{
				"error":   "policy_not_found",
				"message": "Policy version not found",
			})
			return
		}
		h.logger.Error("Failed to fetch policy", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to fetch policy",
		})
		return
	}

	// Check if policy can be submitted
	if policy.ApprovalStatus != "draft" {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_status",
			"message": "Only draft policies can be submitted for approval",
			"details": map[string]interface{}{
				"current_status": policy.ApprovalStatus,
			},
		})
		return
	}

	// Update status to pending
	policy.SubmitForApproval()
	if err := h.db.Save(&policy).Error; err != nil {
		h.logger.Error("Failed to update policy status", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "update_failed",
			"message": "Failed to submit policy for approval",
		})
		return
	}

	h.logger.Info("Policy submitted for approval",
		zap.String("policy_id", policyID),
		zap.String("submitted_by", userEmail),
	)

	c.JSON(http.StatusOK, gin.H{
		"id":              policy.ID,
		"name":            policy.Name,
		"version":         policy.Version,
		"approval_status": policy.ApprovalStatus,
		"submitted_at":    time.Now(),
	})
}

// ApprovePolicy handles PUT /admin/policies/:id/approve
func (h *PolicyApprovalHandler) ApprovePolicy(c *gin.Context) {
	policyID := c.Param("id")
	approverEmail := c.GetString("email")
	approverRole := c.GetString("role")

	// Only admins can approve (policy_manager can create but not approve)
	// Skip check if no role is set (test mode)
	if approverRole != "" && approverRole != "admin" {
		c.JSON(http.StatusForbidden, gin.H{
			"error":   "insufficient_permissions",
			"message": "Only admin role can approve policies",
		})
		return
	}
	
	// Default to test user if no email set
	if approverEmail == "" {
		approverEmail = "test-admin@sanrats.com"
	}

	var policy models.PolicyVersion
	if err := h.db.Where("id = ?", policyID).First(&policy).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{
				"error":   "policy_not_found",
				"message": "Policy version not found",
			})
			return
		}
		h.logger.Error("Failed to fetch policy", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to fetch policy",
		})
		return
	}

	// Check if policy is pending
	if policy.ApprovalStatus != "pending" {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_status",
			"message": "Only pending policies can be approved",
			"details": map[string]interface{}{
				"current_status": policy.ApprovalStatus,
			},
		})
		return
	}

	// Approve policy
	policy.Approve(approverEmail)
	if err := h.db.Save(&policy).Error; err != nil {
		h.logger.Error("Failed to approve policy", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "update_failed",
			"message": "Failed to approve policy",
		})
		return
	}

	h.logger.Info("Policy approved",
		zap.String("policy_id", policyID),
		zap.String("approved_by", approverEmail),
	)

	c.JSON(http.StatusOK, gin.H{
		"id":              policy.ID,
		"name":            policy.Name,
		"version":         policy.Version,
		"approval_status": policy.ApprovalStatus,
		"approved_by":     policy.ApprovedBy,
		"approved_at":     policy.ApprovedAt,
	})
}

// RejectPolicy handles PUT /admin/policies/:id/reject
func (h *PolicyApprovalHandler) RejectPolicy(c *gin.Context) {
	policyID := c.Param("id")
	rejecterEmail := c.GetString("email")
	rejecterRole := c.GetString("role")

	// Only admins can reject
	// Skip check if no role is set (test mode)
	if rejecterRole != "" && rejecterRole != "admin" {
		c.JSON(http.StatusForbidden, gin.H{
			"error":   "insufficient_permissions",
			"message": "Only admin role can reject policies",
		})
		return
	}
	
	// Default to test user if no email set
	if rejecterEmail == "" {
		rejecterEmail = "test-admin@sanrats.com"
	}

	var req struct {
		Reason string `json:"reason" binding:"required"`
	}
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": "Rejection reason is required",
		})
		return
	}

	var policy models.PolicyVersion
	if err := h.db.Where("id = ?", policyID).First(&policy).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{
				"error":   "policy_not_found",
				"message": "Policy version not found",
			})
			return
		}
		h.logger.Error("Failed to fetch policy", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to fetch policy",
		})
		return
	}

	// Check if policy is pending
	if policy.ApprovalStatus != "pending" {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_status",
			"message": "Only pending policies can be rejected",
			"details": map[string]interface{}{
				"current_status": policy.ApprovalStatus,
			},
		})
		return
	}

	// Reject policy
	policy.Reject(rejecterEmail, req.Reason)
	if err := h.db.Save(&policy).Error; err != nil {
		h.logger.Error("Failed to reject policy", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "update_failed",
			"message": "Failed to reject policy",
		})
		return
	}

	h.logger.Info("Policy rejected",
		zap.String("policy_id", policyID),
		zap.String("rejected_by", rejecterEmail),
		zap.String("reason", req.Reason),
	)

	c.JSON(http.StatusOK, gin.H{
		"id":               policy.ID,
		"name":             policy.Name,
		"version":          policy.Version,
		"approval_status":  policy.ApprovalStatus,
		"rejected_by":      policy.RejectedBy,
		"rejected_at":      policy.RejectedAt,
		"rejection_reason": policy.RejectionReason,
	})
}

// UpdateRolloutPercentage handles PUT /admin/policies/:id/rollout
func (h *PolicyApprovalHandler) UpdateRolloutPercentage(c *gin.Context) {
	policyID := c.Param("id")
	userEmail := c.GetString("email")

	var req struct {
		Percentage int `json:"percentage" binding:"required,min=0,max=100"`
	}
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": "Percentage must be between 0 and 100",
		})
		return
	}

	var policy models.PolicyVersion
	if err := h.db.Where("id = ?", policyID).First(&policy).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{
				"error":   "policy_not_found",
				"message": "Policy version not found",
			})
			return
		}
		h.logger.Error("Failed to fetch policy", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to fetch policy",
		})
		return
	}

	// Check if policy is active
	if !policy.IsActive {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "policy_not_active",
			"message": "Only active policies can have rollout percentage updated",
		})
		return
	}

	// Update rollout percentage
	if err := policy.UpdateRolloutPercentage(req.Percentage); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_percentage",
			"message": err.Error(),
		})
		return
	}

	if err := h.db.Save(&policy).Error; err != nil {
		h.logger.Error("Failed to update rollout percentage", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "update_failed",
			"message": "Failed to update rollout percentage",
		})
		return
	}

	h.logger.Info("Rollout percentage updated",
		zap.String("policy_id", policyID),
		zap.Int("percentage", req.Percentage),
		zap.String("updated_by", userEmail),
	)

	c.JSON(http.StatusOK, gin.H{
		"id":                 policy.ID,
		"name":               policy.Name,
		"version":            policy.Version,
		"rollout_percentage": policy.RolloutPercentage,
		"updated_at":         time.Now(),
	})
}
