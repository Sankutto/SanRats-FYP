package gateway

import (
	"net/http"
	"time"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/internal/policy"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"github.com/lib/pq"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

// PolicyTemplateHandler handles policy template management requests
type PolicyTemplateHandler struct {
	db        *gorm.DB
	generator *policy.PolicyGenerator
	logger    *zap.Logger
}

// NewPolicyTemplateHandler creates a new policy template handler
func NewPolicyTemplateHandler(db *gorm.DB, logger *zap.Logger) *PolicyTemplateHandler {
	return &PolicyTemplateHandler{
		db:        db,
		generator: policy.NewPolicyGenerator(db, logger),
		logger:    logger,
	}
}

// ===== POLICY TEMPLATE CRUD =====

// ListTemplates handles GET /admin/policy-templates
func (h *PolicyTemplateHandler) ListTemplates(c *gin.Context) {
	category := c.Query("category")
	activeOnly := c.DefaultQuery("active_only", "false") == "true"

	query := h.db.Model(&models.PolicyTemplate{})

	if category != "" {
		query = query.Where("category = ?", category)
	}

	if activeOnly {
		query = query.Where("is_active = ?", true)
	}

	var templates []models.PolicyTemplate
	if err := query.Order("category, name").Find(&templates).Error; err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to list templates",
		})
		return
	}

	c.JSON(http.StatusOK, templates)
}

// GetTemplate handles GET /admin/policy-templates/:id
func (h *PolicyTemplateHandler) GetTemplate(c *gin.Context) {
	templateID := c.Param("id")

	var template models.PolicyTemplate
	if err := h.db.First(&template, "id = ?", templateID).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{
				"error":   "not_found",
				"message": "Template not found",
			})
			return
		}
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to get template",
		})
		return
	}

	c.JSON(http.StatusOK, template)
}

// CreateTemplate handles POST /admin/policy-templates
func (h *PolicyTemplateHandler) CreateTemplate(c *gin.Context) {
	var req struct {
		Name              string                 `json:"name" binding:"required"`
		Category          string                 `json:"category" binding:"required"`
		Description       string                 `json:"description"`
		TemplateContent   string                 `json:"template_content" binding:"required"`
		ParameterSchema   map[string]interface{} `json:"parameter_schema"`
		ExampleParameters map[string]interface{} `json:"example_parameters"`
		Version           string                 `json:"version"`
		Tags              []string               `json:"tags"`
	}

	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": err.Error(),
		})
		return
	}

	userEmail := c.GetString("user_email")

	// Convert tags to pq.StringArray
	tags := pq.StringArray{}
	if req.Tags != nil {
		tags = pq.StringArray(req.Tags)
	}

	// Convert parameter schema and example parameters to JSONB
	parameterSchema := models.JSONB{}
	if req.ParameterSchema != nil {
		parameterSchema = models.JSONB(req.ParameterSchema)
	}

	exampleParameters := models.JSONB{}
	if req.ExampleParameters != nil {
		exampleParameters = models.JSONB(req.ExampleParameters)
	}

	template := models.PolicyTemplate{
		ID:                uuid.New().String(),
		Name:              req.Name,
		Category:          models.PolicyTemplateCategory(req.Category),
		Description:       req.Description,
		TemplateContent:   req.TemplateContent,
		ParameterSchema:   parameterSchema,
		ExampleParameters: exampleParameters,
		Version:           req.Version,
		Tags:              tags,
		IsSystemDefined:   false,
		IsActive:          true,
		CreatedBy:         userEmail,
		CreatedAt:         time.Now(),
		UpdatedAt:         time.Now(),
	}

	if template.Version == "" {
		template.Version = "v1.0.0"
	}

	if err := h.db.Create(&template).Error; err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "creation_failed",
			"message": "Failed to create template",
		})
		return
	}

	h.logger.Info("Policy template created",
		zap.String("template_id", template.ID),
		zap.String("name", template.Name),
		zap.String("created_by", userEmail))

	c.JSON(http.StatusCreated, template)
}

// UpdateTemplate handles PUT /admin/policy-templates/:id
func (h *PolicyTemplateHandler) UpdateTemplate(c *gin.Context) {
	templateID := c.Param("id")

	var template models.PolicyTemplate
	if err := h.db.First(&template, "id = ?", templateID).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{
				"error":   "not_found",
				"message": "Template not found",
			})
			return
		}
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to get template",
		})
		return
	}

	// Prevent updating system-defined templates
	if template.IsSystemDefined {
		c.JSON(http.StatusForbidden, gin.H{
			"error":   "forbidden",
			"message": "Cannot modify system-defined templates",
		})
		return
	}

	var req struct {
		Description       string                 `json:"description"`
		TemplateContent   string                 `json:"template_content"`
		ParameterSchema   map[string]interface{} `json:"parameter_schema"`
		ExampleParameters map[string]interface{} `json:"example_parameters"`
		Version           string                 `json:"version"`
		Tags              []string               `json:"tags"`
		IsActive          *bool                  `json:"is_active"`
	}

	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": err.Error(),
		})
		return
	}

	userEmail := c.GetString("user_email")

	// Update fields
	if req.Description != "" {
		template.Description = req.Description
	}
	if req.TemplateContent != "" {
		template.TemplateContent = req.TemplateContent
	}
	if req.ParameterSchema != nil {
		template.ParameterSchema = req.ParameterSchema
	}
	if req.ExampleParameters != nil {
		template.ExampleParameters = req.ExampleParameters
	}
	if req.Version != "" {
		template.Version = req.Version
	}
	if req.Tags != nil {
		template.Tags = req.Tags
	}
	if req.IsActive != nil {
		template.IsActive = *req.IsActive
	}

	template.UpdatedBy = userEmail
	template.UpdatedAt = time.Now()

	if err := h.db.Save(&template).Error; err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "update_failed",
			"message": "Failed to update template",
		})
		return
	}

	h.logger.Info("Policy template updated",
		zap.String("template_id", template.ID),
		zap.String("updated_by", userEmail))

	c.JSON(http.StatusOK, template)
}

// DeleteTemplate handles DELETE /admin/policy-templates/:id
func (h *PolicyTemplateHandler) DeleteTemplate(c *gin.Context) {
	templateID := c.Param("id")

	var template models.PolicyTemplate
	if err := h.db.First(&template, "id = ?", templateID).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{
				"error":   "not_found",
				"message": "Template not found",
			})
			return
		}
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to get template",
		})
		return
	}

	// Prevent deleting system-defined templates
	if template.IsSystemDefined {
		c.JSON(http.StatusForbidden, gin.H{
			"error":   "forbidden",
			"message": "Cannot delete system-defined templates",
		})
		return
	}

	// Check if template has active bindings
	var count int64
	h.db.Model(&models.TenantPolicyBinding{}).
		Where("policy_template_id = ? AND is_active = ?", templateID, true).
		Count(&count)

	if count > 0 {
		c.JSON(http.StatusConflict, gin.H{
			"error":          "has_active_bindings",
			"message":        "Cannot delete template with active bindings",
			"active_bindings": count,
		})
		return
	}

	if err := h.db.Delete(&template).Error; err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "deletion_failed",
			"message": "Failed to delete template",
		})
		return
	}

	h.logger.Info("Policy template deleted",
		zap.String("template_id", templateID))

	c.JSON(http.StatusOK, gin.H{
		"message": "Template deleted successfully",
	})
}

// ===== TENANT POLICY BINDINGS =====

// ListAllBindings handles GET /admin/policy-bindings (all tenants)
func (h *PolicyTemplateHandler) ListAllBindings(c *gin.Context) {
	var bindings []models.TenantPolicyBinding
	if err := h.db.Preload("PolicyTemplate").Preload("GeneratedPolicy").
		Order("tenant_id, priority DESC, created_at").
		Find(&bindings).Error; err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to list bindings",
		})
		return
	}

	c.JSON(http.StatusOK, bindings)
}

// ListTenantBindings handles GET /admin/tenants/:tenant_id/policy-bindings
func (h *PolicyTemplateHandler) ListTenantBindings(c *gin.Context) {
	tenantID := c.Param("tenant_id")

	var bindings []models.TenantPolicyBinding
	if err := h.db.Preload("PolicyTemplate").Preload("GeneratedPolicy").
		Where("tenant_id = ?", tenantID).
		Order("priority DESC, created_at").
		Find(&bindings).Error; err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to list bindings",
		})
		return
	}

	c.JSON(http.StatusOK, bindings)
}

// CreateTenantBinding handles POST /admin/tenants/:tenant_id/policy-bindings
func (h *PolicyTemplateHandler) CreateTenantBinding(c *gin.Context) {
	tenantID := c.Param("tenant_id")

	var req struct {
		PolicyTemplateID string                 `json:"policy_template_id" binding:"required"`
		Parameters       map[string]interface{} `json:"parameters" binding:"required"`
		BindingName      string                 `json:"binding_name"`
		Priority         int                    `json:"priority"`
		AutoRegenerate   bool                   `json:"auto_regenerate"`
	}

	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": err.Error(),
		})
		return
	}

	userEmail := c.GetString("user_email")

	binding := models.TenantPolicyBinding{
		TenantID:         tenantID,
		PolicyTemplateID: req.PolicyTemplateID,
		Parameters:       req.Parameters,
		BindingName:      req.BindingName,
		Priority:         req.Priority,
		AutoRegenerate:   req.AutoRegenerate,
		GenerationStatus: models.GenerationStatusPending,
		IsActive:         true,
		CreatedBy:        userEmail,
		CreatedAt:        time.Now(),
		UpdatedAt:        time.Now(),
	}

	if binding.Priority == 0 {
		binding.Priority = 100
	}

	if err := h.db.Create(&binding).Error; err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "creation_failed",
			"message": "Failed to create binding",
		})
		return
	}

	h.logger.Info("Policy binding created",
		zap.String("binding_id", binding.ID),
		zap.String("tenant_id", tenantID),
		zap.String("created_by", userEmail))

	c.JSON(http.StatusCreated, binding)
}

// UpdateTenantBinding handles PUT /admin/policy-bindings/:id
func (h *PolicyTemplateHandler) UpdateTenantBinding(c *gin.Context) {
	bindingID := c.Param("id")

	var binding models.TenantPolicyBinding
	if err := h.db.First(&binding, "id = ?", bindingID).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{
				"error":   "not_found",
				"message": "Binding not found",
			})
			return
		}
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to get binding",
		})
		return
	}

	var req struct {
		Parameters     map[string]interface{} `json:"parameters"`
		BindingName    string                 `json:"binding_name"`
		Priority       *int                   `json:"priority"`
		AutoRegenerate *bool                  `json:"auto_regenerate"`
		IsActive       *bool                  `json:"is_active"`
	}

	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": err.Error(),
		})
		return
	}

	userEmail := c.GetString("user_email")
	parametersChanged := false

	if req.Parameters != nil {
		binding.Parameters = req.Parameters
		parametersChanged = true
	}
	if req.BindingName != "" {
		binding.BindingName = req.BindingName
	}
	if req.Priority != nil {
		binding.Priority = *req.Priority
	}
	if req.AutoRegenerate != nil {
		binding.AutoRegenerate = *req.AutoRegenerate
	}
	if req.IsActive != nil {
		binding.IsActive = *req.IsActive
	}

	// Mark for regeneration if parameters changed
	if parametersChanged {
		binding.GenerationStatus = models.GenerationStatusNeedsRegeneration
	}

	binding.UpdatedBy = userEmail
	binding.UpdatedAt = time.Now()

	if err := h.db.Save(&binding).Error; err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "update_failed",
			"message": "Failed to update binding",
		})
		return
	}

	h.logger.Info("Policy binding updated",
		zap.String("binding_id", bindingID),
		zap.String("updated_by", userEmail))

	c.JSON(http.StatusOK, binding)
}

// DeleteTenantBinding handles DELETE /admin/policy-bindings/:id
func (h *PolicyTemplateHandler) DeleteTenantBinding(c *gin.Context) {
	bindingID := c.Param("id")

	if err := h.db.Delete(&models.TenantPolicyBinding{}, "id = ?", bindingID).Error; err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "deletion_failed",
			"message": "Failed to delete binding",
		})
		return
	}

	h.logger.Info("Policy binding deleted", zap.String("binding_id", bindingID))

	c.JSON(http.StatusOK, gin.H{
		"message": "Binding deleted successfully",
	})
}

// ===== AUTO-GENERATION =====

// GeneratePolicy handles POST /admin/policy-bindings/:id/generate
func (h *PolicyTemplateHandler) GeneratePolicy(c *gin.Context) {
	bindingID := c.Param("id")
	userEmail := c.GetString("user_email")

	policy, err := h.generator.GenerateFromBinding(bindingID, userEmail)
	if err != nil {
		h.logger.Error("Policy generation failed",
			zap.String("binding_id", bindingID),
			zap.Error(err))

		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "generation_failed",
			"message": err.Error(),
		})
		return
	}

	c.JSON(http.StatusOK, gin.H{
		"message":   "Policy generated successfully",
		"policy_id": policy.ID,
		"policy":    policy,
	})
}

// AutoAssignTierPolicies handles POST /admin/tenants/:tenant_id/auto-assign-policies
func (h *PolicyTemplateHandler) AutoAssignTierPolicies(c *gin.Context) {
	tenantID := c.Param("tenant_id")

	var req struct {
		Tier string `json:"tier" binding:"required"`
	}

	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": err.Error(),
		})
		return
	}

	userEmail := c.GetString("user_email")

	if err := h.generator.AutoAssignTierPolicies(tenantID, req.Tier, userEmail); err != nil {
		h.logger.Error("Auto-assignment failed",
			zap.String("tenant_id", tenantID),
			zap.String("tier", req.Tier),
			zap.Error(err))

		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "auto_assign_failed",
			"message": err.Error(),
		})
		return
	}

	c.JSON(http.StatusOK, gin.H{
		"message":   "Policies auto-assigned successfully",
		"tenant_id": tenantID,
		"tier":      req.Tier,
	})
}

// GenerateTenantPolicies handles POST /admin/tenants/:tenant_id/generate-policies
func (h *PolicyTemplateHandler) GenerateTenantPolicies(c *gin.Context) {
	tenantID := c.Param("tenant_id")
	userEmail := c.GetString("user_email")

	policies, err := h.generator.GenerateForTenant(tenantID, userEmail)
	if err != nil {
		h.logger.Error("Tenant policy generation failed",
			zap.String("tenant_id", tenantID),
			zap.Error(err))

		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "generation_failed",
			"message": err.Error(),
		})
		return
	}

	c.JSON(http.StatusOK, gin.H{
		"message":         "Policies generated successfully",
		"tenant_id":       tenantID,
		"policies_count":  len(policies),
		"generated_policies": policies,
	})
}

// RegenerateStale handles POST /admin/policies/regenerate-stale
func (h *PolicyTemplateHandler) RegenerateStale(c *gin.Context) {
	userEmail := c.GetString("user_email")

	count, err := h.generator.RegenerateStaleBindings(userEmail)
	if err != nil {
		h.logger.Error("Stale regeneration failed", zap.Error(err))

		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "regeneration_failed",
			"message": err.Error(),
		})
		return
	}

	c.JSON(http.StatusOK, gin.H{
		"message":     "Stale bindings regenerated",
		"count":       count,
		"triggered_by": userEmail,
	})
}

// GetGenerationStats handles GET /admin/tenants/:tenant_id/generation-stats
func (h *PolicyTemplateHandler) GetGenerationStats(c *gin.Context) {
	tenantID := c.Param("tenant_id")

	stats, err := h.generator.GetGenerationStats(tenantID)
	if err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "stats_failed",
			"message": err.Error(),
		})
		return
	}

	c.JSON(http.StatusOK, stats)
}

// GetTemplateUsage handles GET /admin/policy-templates/usage
func (h *PolicyTemplateHandler) GetTemplateUsage(c *gin.Context) {
	var usage []models.PolicyTemplateUsage

	if err := h.db.Table("policy_template_usage").Find(&usage).Error; err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to get template usage",
		})
		return
	}

	c.JSON(http.StatusOK, usage)
}
