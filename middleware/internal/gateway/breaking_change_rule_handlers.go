package gateway

import (
	"net/http"
	"time"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/internal/policy"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

// BreakingChangeRuleHandler handles breaking change rule management
type BreakingChangeRuleHandler struct {
	db         *gorm.DB
	ruleEngine *policy.RuleEngine
	logger     *zap.Logger
}

// NewBreakingChangeRuleHandler creates a new handler
func NewBreakingChangeRuleHandler(db *gorm.DB, ruleEngine *policy.RuleEngine, logger *zap.Logger) *BreakingChangeRuleHandler {
	return &BreakingChangeRuleHandler{
		db:         db,
		ruleEngine: ruleEngine,
		logger:     logger,
	}
}

// CreateRuleRequest represents the request to create a breaking change rule
type CreateRuleRequest struct {
	TenantID       *string                `json:"tenant_id"`       // NULL for global rules
	RuleName       string                 `json:"rule_name" binding:"required"`
	RuleType       models.RuleType        `json:"rule_type" binding:"required"`
	Description    string                 `json:"description"`
	Severity       models.RuleSeverity    `json:"severity" binding:"required"`
	PolicyContent  string                 `json:"policy_content"`  // Optional custom OPA policy
	PolicyQuery    string                 `json:"policy_query"`
	RuleConfig     map[string]interface{} `json:"rule_config"`
	ServicePattern string                 `json:"service_pattern"` // e.g., "user-*"
	PathPattern    string                 `json:"path_pattern"`    // e.g., "/api/v1/*"
	Priority       int                    `json:"priority"`
	EnforcedFrom   *time.Time             `json:"enforced_from"`   // Schedule enforcement
}

// CreateRule handles POST /admin/breaking-change-rules
func (h *BreakingChangeRuleHandler) CreateRule(c *gin.Context) {
	var req CreateRuleRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": err.Error(),
		})
		return
	}

	// Parse tenant ID if provided
	var tenantID *uuid.UUID
	if req.TenantID != nil {
		parsed, err := uuid.Parse(*req.TenantID)
		if err != nil {
			c.JSON(http.StatusBadRequest, gin.H{
				"error":   "invalid_tenant_id",
				"message": "Tenant ID must be a valid UUID",
			})
			return
		}
		tenantID = &parsed
	}

	// Create rule
	rule := models.BreakingChangeRule{
		TenantID:       tenantID,
		RuleName:       req.RuleName,
		RuleType:       req.RuleType,
		Description:    req.Description,
		Severity:       req.Severity,
		PolicyContent:  req.PolicyContent,
		PolicyQuery:    req.PolicyQuery,
		RuleConfig:     req.RuleConfig,
		ServicePattern: req.ServicePattern,
		PathPattern:    req.PathPattern,
		IsActive:       true,
		Priority:       req.Priority,
		EnforcedFrom:   req.EnforcedFrom,
		CreatedBy:      c.GetString("user_id"), // From auth middleware
	}

	if err := h.db.Create(&rule).Error; err != nil {
		h.logger.Error("Failed to create rule", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "internal_error",
			"message": "Failed to create breaking change rule",
		})
		return
	}

	h.logger.Info("Breaking change rule created",
		zap.String("rule_id", rule.ID.String()),
		zap.String("rule_name", rule.RuleName))

	c.JSON(http.StatusCreated, gin.H{
		"id":      rule.ID,
		"message": "Breaking change rule created successfully",
		"rule":    rule,
	})
}

// ListRules handles GET /admin/breaking-change-rules
func (h *BreakingChangeRuleHandler) ListRules(c *gin.Context) {
	tenantID := c.Query("tenant_id")
	activeOnly := c.DefaultQuery("active_only", "true") == "true"

	query := h.db.Model(&models.BreakingChangeRule{})

	if tenantID != "" {
		query = query.Where("tenant_id = ?", tenantID)
	}

	if activeOnly {
		query = query.Where("is_active = ?", true)
	}

	var rules []models.BreakingChangeRule
	if err := query.Order("priority ASC").Find(&rules).Error; err != nil {
		h.logger.Error("Failed to list rules", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "internal_error",
			"message": "Failed to retrieve rules",
		})
		return
	}

	c.JSON(http.StatusOK, gin.H{
		"rules": rules,
		"total": len(rules),
	})
}

// GetViolations handles GET /admin/breaking-change-rules/violations
func (h *BreakingChangeRuleHandler) GetViolations(c *gin.Context) {
	serviceName := c.Query("service")
	unresolvedOnly := c.DefaultQuery("unresolved_only", "true") == "true"

	var violations []models.RuleViolation

	if serviceName != "" {
		var err error
		if unresolvedOnly {
			violations, err = h.ruleEngine.GetUnresolvedViolations(c.Request.Context(), serviceName)
		} else {
			err = h.db.WithContext(c.Request.Context()).
				Preload("Rule").
				Where("service_name = ?", serviceName).
				Order("detected_at DESC").
				Find(&violations).Error
		}

		if err != nil {
			h.logger.Error("Failed to get violations", zap.Error(err))
			c.JSON(http.StatusInternalServerError, gin.H{
				"error":   "internal_error",
				"message": "Failed to retrieve violations",
			})
			return
		}
	} else {
		query := h.db.WithContext(c.Request.Context()).Preload("Rule")
		if unresolvedOnly {
			query = query.Where("is_resolved = ?", false)
		}

		if err := query.Order("detected_at DESC").Find(&violations).Error; err != nil {
			h.logger.Error("Failed to get violations", zap.Error(err))
			c.JSON(http.StatusInternalServerError, gin.H{
				"error":   "internal_error",
				"message": "Failed to retrieve violations",
			})
			return
		}
	}

	c.JSON(http.StatusOK, gin.H{
		"violations": violations,
		"total":      len(violations),
	})
}

// ResolveViolation handles POST /admin/breaking-change-rules/violations/:id/resolve
func (h *BreakingChangeRuleHandler) ResolveViolation(c *gin.Context) {
	violationID := c.Param("id")

	var req struct {
		Resolution string `json:"resolution" binding:"required"`
	}

	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": err.Error(),
		})
		return
	}

	var violation models.RuleViolation
	if err := h.db.Where("id = ?", violationID).First(&violation).Error; err != nil {
		c.JSON(http.StatusNotFound, gin.H{
			"error":   "not_found",
			"message": "Violation not found",
		})
		return
	}

	if violation.IsResolved {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "already_resolved",
			"message": "Violation is already resolved",
		})
		return
	}

	// Resolve the violation
	violation.Resolve(c.GetString("user_id"), req.Resolution)

	if err := h.db.Save(&violation).Error; err != nil {
		h.logger.Error("Failed to resolve violation", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "internal_error",
			"message": "Failed to resolve violation",
		})
		return
	}

	h.logger.Info("Violation resolved",
		zap.String("violation_id", violation.ID.String()),
		zap.String("resolved_by", violation.ResolvedBy))

	c.JSON(http.StatusOK, gin.H{
		"message":   "Violation resolved successfully",
		"violation": violation,
	})
}

// UpdateCustomizationDependencies handles POST /admin/customizations/:id/dependencies
func (h *BreakingChangeRuleHandler) UpdateCustomizationDependencies(c *gin.Context) {
	customizationID := c.Param("id")

	var req struct {
		FieldDependencies    []string                 `json:"field_dependencies"`
		EndpointDependencies []string                 `json:"endpoint_dependencies"`
		TypeDependencies     []map[string]interface{} `json:"type_dependencies"`
	}

	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": err.Error(),
		})
		return
	}

	// Get customization
	var customization models.TenantCustomization
	if err := h.db.Where("id = ?", customizationID).First(&customization).Error; err != nil {
		c.JSON(http.StatusNotFound, gin.H{
			"error":   "not_found",
			"message": "Customization not found",
		})
		return
	}

	// Update config with dependencies
	if customization.Config == nil {
		customization.Config = make(map[string]interface{})
	}

	customization.Config["field_dependencies"] = req.FieldDependencies
	customization.Config["endpoint_dependencies"] = req.EndpointDependencies
	customization.Config["type_dependencies"] = req.TypeDependencies

	if err := h.db.Save(&customization).Error; err != nil {
		h.logger.Error("Failed to update customization dependencies", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "internal_error",
			"message": "Failed to update dependencies",
		})
		return
	}

	h.logger.Info("Customization dependencies updated",
		zap.String("customization_id", customization.ID.String()))

	c.JSON(http.StatusOK, gin.H{
		"message":       "Dependencies updated successfully",
		"customization": customization,
	})
}
