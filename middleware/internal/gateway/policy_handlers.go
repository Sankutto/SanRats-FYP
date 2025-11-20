package gateway

import (
	"net/http"
	"time"

	"sanrats-middleware/internal/policy"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
)

// PolicyHandler handles policy management requests
type PolicyHandler struct {
	service   *policy.PolicyVersionService
	evaluator *policy.ShadowEvaluator
	logger    *zap.Logger
}

// NewPolicyHandler creates a new policy handler
func NewPolicyHandler(service *policy.PolicyVersionService, evaluator *policy.ShadowEvaluator, logger *zap.Logger) *PolicyHandler {
	return &PolicyHandler{
		service:   service,
		evaluator: evaluator,
		logger:    logger,
	}
}

// CreatePolicyRequest represents the request to create a policy version
type CreatePolicyRequest struct {
	Name        string `json:"name" binding:"required"`
	Version     string `json:"version" binding:"required"`
	RegoContent string `json:"rego_content" binding:"required"`
	Author      string `json:"author" binding:"required"`
	Changelog   string `json:"changelog"`
}

// CreatePolicyResponse represents the response for policy creation
type CreatePolicyResponse struct {
	ID        string    `json:"id"`
	Name      string    `json:"name"`
	Version   string    `json:"version"`
	IsActive  bool      `json:"is_active"`
	IsShadow  bool      `json:"is_shadow"`
	CreatedAt time.Time `json:"created_at"`
}

// PolicySummary represents a summary of a policy version
type PolicySummary struct {
	ID                  string     `json:"id"`
	Name                string     `json:"name"`
	Version             string     `json:"version"`
	IsActive            bool       `json:"is_active"`
	IsShadow            bool       `json:"is_shadow"`
	EvaluationCount     int64      `json:"evaluation_count"`
	DecisionDivergence  float64    `json:"decision_divergence"`
	CreatedAt           time.Time  `json:"created_at"`
	ActivatedAt         *time.Time `json:"activated_at,omitempty"`
}

// ListPoliciesResponse represents the response for listing policies
type ListPoliciesResponse struct {
	Policies []PolicySummary `json:"policies"`
}

// ActivatePolicyResponse represents the response for policy activation
type ActivatePolicyResponse struct {
	ID              string    `json:"id"`
	Name            string    `json:"name"`
	Version         string    `json:"version"`
	IsActive        bool      `json:"is_active"`
	ActivatedAt     time.Time `json:"activated_at"`
	PreviousVersion string    `json:"previous_version,omitempty"`
}

// EnableShadowRequest represents the request to enable shadow mode
type EnableShadowRequest struct {
	Enable bool `json:"enable" binding:"required"`
}

// EnableShadowResponse represents the response for shadow mode toggle
type EnableShadowResponse struct {
	ID                 string  `json:"id"`
	Name               string  `json:"name"`
	Version            string  `json:"version"`
	IsShadow           bool    `json:"is_shadow"`
	EvaluationCount    int64   `json:"evaluation_count"`
	DecisionDivergence float64 `json:"decision_divergence"`
}

// CreatePolicy handles POST /admin/policies
func (h *PolicyHandler) CreatePolicy(c *gin.Context) {
	var req CreatePolicyRequest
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

	policy, err := h.service.CreatePolicyVersion(req.Name, req.Version, req.RegoContent, req.Author, req.Changelog)
	if err != nil {
		h.logger.Error("Failed to create policy", zap.Error(err))
		
		status := http.StatusInternalServerError
		errorCode := "internal_error"
		
		// Check for specific error types
		if err.Error() == "invalid rego content: empty rego content" ||
			err.Error() == "invalid rego content: rego content must contain package declaration" {
			status = http.StatusBadRequest
			errorCode = "invalid_policy"
		}
		
		c.JSON(status, gin.H{
			"error":      errorCode,
			"message":    err.Error(),
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	c.JSON(http.StatusCreated, CreatePolicyResponse{
		ID:        policy.ID,
		Name:      policy.Name,
		Version:   policy.Version,
		IsActive:  policy.IsActive,
		IsShadow:  policy.IsShadow,
		CreatedAt: policy.CreatedAt,
	})
}

// ListPolicies handles GET /admin/policies
func (h *PolicyHandler) ListPolicies(c *gin.Context) {
	name := c.Query("name")
	activeOnly := c.Query("active_only") == "true"

	policies, err := h.service.ListPolicyVersions(name, activeOnly)
	if err != nil {
		h.logger.Error("Failed to list policies", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":      "internal_error",
			"message":    "Failed to list policies",
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	summaries := make([]PolicySummary, 0, len(policies))
	for _, p := range policies {
		summaries = append(summaries, PolicySummary{
			ID:                 p.ID,
			Name:               p.Name,
			Version:            p.Version,
			IsActive:           p.IsActive,
			IsShadow:           p.IsShadow,
			EvaluationCount:    p.EvaluationCount,
			DecisionDivergence: p.DecisionDivergence,
			CreatedAt:          p.CreatedAt,
			ActivatedAt:        p.ActivatedAt,
		})
	}

	c.JSON(http.StatusOK, ListPoliciesResponse{
		Policies: summaries,
	})
}

// ActivatePolicy handles PUT /admin/policies/:id/activate
func (h *PolicyHandler) ActivatePolicy(c *gin.Context) {
	policyID := c.Param("id")

	// Get previous active version for response
	var previousVersion string
	if activePolicy, err := h.service.GetActivePolicy(""); err == nil {
		previousVersion = activePolicy.Version
	}

	policy, err := h.service.ActivatePolicy(policyID)
	if err != nil {
		h.logger.Error("Failed to activate policy", zap.Error(err))
		
		status := http.StatusInternalServerError
		errorCode := "internal_error"
		
		if err.Error() == "policy version not found" {
			status = http.StatusNotFound
			errorCode = "policy_not_found"
		}
		
		c.JSON(status, gin.H{
			"error":      errorCode,
			"message":    err.Error(),
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	c.JSON(http.StatusOK, ActivatePolicyResponse{
		ID:              policy.ID,
		Name:            policy.Name,
		Version:         policy.Version,
		IsActive:        policy.IsActive,
		ActivatedAt:     *policy.ActivatedAt,
		PreviousVersion: previousVersion,
	})
}

// DeactivatePolicy handles PUT /admin/policies/:id/deactivate
func (h *PolicyHandler) DeactivatePolicy(c *gin.Context) {
	policyID := c.Param("id")

	policy, err := h.service.DeactivatePolicy(policyID)
	if err != nil {
		h.logger.Error("Failed to deactivate policy", zap.Error(err))
		
		status := http.StatusInternalServerError
		errorCode := "internal_error"
		
		if err.Error() == "policy version not found" {
			status = http.StatusNotFound
			errorCode = "policy_not_found"
		}
		
		c.JSON(status, gin.H{
			"error":      errorCode,
			"message":    err.Error(),
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	c.JSON(http.StatusOK, gin.H{
		"id":         policy.ID,
		"name":       policy.Name,
		"version":    policy.Version,
		"is_active":  policy.IsActive,
		"message":    "Policy deactivated successfully",
	})
}

// EnableShadowMode handles PUT /admin/policies/:id/shadow
func (h *PolicyHandler) EnableShadowMode(c *gin.Context) {
	policyID := c.Param("id")

	var req EnableShadowRequest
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

	policy, err := h.service.EnableShadowMode(policyID, req.Enable)
	if err != nil {
		h.logger.Error("Failed to toggle shadow mode", zap.Error(err))
		
		status := http.StatusInternalServerError
		errorCode := "internal_error"
		
		if err.Error() == "policy version not found" {
			status = http.StatusNotFound
			errorCode = "policy_not_found"
		}
		
		c.JSON(status, gin.H{
			"error":      errorCode,
			"message":    err.Error(),
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	c.JSON(http.StatusOK, EnableShadowResponse{
		ID:                 policy.ID,
		Name:               policy.Name,
		Version:            policy.Version,
		IsShadow:           policy.IsShadow,
		EvaluationCount:    policy.EvaluationCount,
		DecisionDivergence: policy.DecisionDivergence,
	})
}

// GetDivergenceStats handles GET /admin/policies/:id/divergence
func (h *PolicyHandler) GetDivergenceStats(c *gin.Context) {
	policyID := c.Param("id")

	stats, err := h.evaluator.GetDivergenceSummary(policyID)
	if err != nil {
		h.logger.Error("Failed to get divergence stats", zap.Error(err))
		
		status := http.StatusInternalServerError
		errorCode := "internal_error"
		
		if err.Error() == "policy version not found" {
			status = http.StatusNotFound
			errorCode = "policy_not_found"
		} else if err.Error() == "policy is not in shadow mode" {
			status = http.StatusBadRequest
			errorCode = "invalid_request"
		}
		
		c.JSON(status, gin.H{
			"error":      errorCode,
			"message":    err.Error(),
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	c.JSON(http.StatusOK, stats)
}

// ComparePolicyVersions handles GET /admin/policies/:id/diff
func (h *PolicyHandler) ComparePolicyVersions(c *gin.Context) {
	policyID := c.Param("id")
	compareWith := c.Query("compare_with")

	if compareWith == "" {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":      "invalid_request",
			"message":    "compare_with query parameter is required",
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	policyA, err := h.service.GetPolicyVersion(policyID)
	if err != nil {
		c.JSON(http.StatusNotFound, gin.H{
			"error":      "policy_not_found",
			"message":    "Policy A not found",
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	policyB, err := h.service.GetPolicyVersion(compareWith)
	if err != nil {
		c.JSON(http.StatusNotFound, gin.H{
			"error":      "policy_not_found",
			"message":    "Policy B not found",
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	// Simple diff - in production, use a proper diff library
	diff := map[string]interface{}{
		"added_rules":    []string{},
		"removed_rules":  []string{},
		"modified_rules": []string{},
		"impact_estimate": "LOW",
	}

	// Basic comparison
	if policyA.RegoContent != policyB.RegoContent {
		diff["modified_rules"] = []string{"policy_content_changed"}
		diff["impact_estimate"] = "MEDIUM"
	}

	c.JSON(http.StatusOK, gin.H{
		"policy_a": gin.H{
			"id":      policyA.ID,
			"version": policyA.Version,
		},
		"policy_b": gin.H{
			"id":      policyB.ID,
			"version": policyB.Version,
		},
		"diff": diff,
	})
}

// HotReloadPolicies handles POST /admin/policies/reload
func (h *PolicyHandler) HotReloadPolicies(c *gin.Context) {
	h.logger.Info("Hot-reloading policies from files")

	loadedPolicies, err := h.service.LoadPoliciesFromFiles()
	if err != nil {
		h.logger.Error("Failed to reload policies", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":      "internal_error",
			"message":    "Failed to reload policies",
			"details":    err.Error(),
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	c.JSON(http.StatusOK, gin.H{
		"reloaded":         true,
		"policies_updated": loadedPolicies,
		"timestamp":        time.Now(),
	})
}
