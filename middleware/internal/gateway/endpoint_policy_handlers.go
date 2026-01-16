package gateway

import (
	"net/http"

	"sanrats-middleware/internal/models"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

// EndpointPolicyHandler handles endpoint-policy mapping operations
type EndpointPolicyHandler struct {
	db     *gorm.DB
	logger *zap.Logger
}

// NewEndpointPolicyHandler creates a new endpoint policy handler
func NewEndpointPolicyHandler(db *gorm.DB, logger *zap.Logger) *EndpointPolicyHandler {
	return &EndpointPolicyHandler{
		db:     db,
		logger: logger,
	}
}

// ListEndpointPolicyMappings lists all endpoint-policy mappings
// GET /admin/endpoint-policies
func (h *EndpointPolicyHandler) ListEndpointPolicyMappings(c *gin.Context) {
	var mappings []models.EndpointPolicyMapping

	query := h.db.Preload("PolicyTemplate")

	// Filter by endpoint pattern
	if pattern := c.Query("endpoint_pattern"); pattern != "" {
		query = query.Where("endpoint_pattern = ?", pattern)
	}

	// Filter by HTTP method
	if method := c.Query("http_method"); method != "" {
		query = query.Where("http_method = ?", method)
	}

	// Filter by customization ID
	if customizationID := c.Query("customization_id"); customizationID != "" {
		query = query.Where("customization_id = ?", customizationID)
	}

	// Filter by scope
	if scope := c.Query("scope"); scope != "" {
		query = query.Where("applies_to_scope = ?", scope)
	}

	// Filter by active status
	if active := c.Query("is_active"); active != "" {
		query = query.Where("is_active = ?", active == "true")
	}

	if err := query.Order("priority DESC, endpoint_pattern").Find(&mappings).Error; err != nil {
		h.logger.Error("Failed to list endpoint policy mappings", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to retrieve endpoint policy mappings",
		})
		return
	}

	c.JSON(http.StatusOK, gin.H{
		"mappings": mappings,
		"count":    len(mappings),
	})
}

// GetEndpointPolicyMapping retrieves a specific endpoint-policy mapping
// GET /admin/endpoint-policies/:id
func (h *EndpointPolicyHandler) GetEndpointPolicyMapping(c *gin.Context) {
	id := c.Param("id")

	var mapping models.EndpointPolicyMapping
	if err := h.db.Preload("PolicyTemplate").Where("id = ?", id).First(&mapping).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{
				"error":   "not_found",
				"message": "Endpoint policy mapping not found",
			})
			return
		}

		h.logger.Error("Failed to get endpoint policy mapping",
			zap.Error(err),
			zap.String("id", id))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to retrieve endpoint policy mapping",
		})
		return
	}

	c.JSON(http.StatusOK, mapping)
}

// CreateEndpointPolicyMapping creates a new endpoint-policy mapping
// POST /admin/endpoint-policies
func (h *EndpointPolicyHandler) CreateEndpointPolicyMapping(c *gin.Context) {
	var input struct {
		EndpointPattern    string  `json:"endpoint_pattern" binding:"required"`
		HTTPMethod         string  `json:"http_method" binding:"required"`
		PolicyTemplateID   string  `json:"policy_template_id" binding:"required"`
		AppliesToScope     string  `json:"applies_to_scope" binding:"required,oneof=ALL TENANT CUSTOMIZATION"`
		CustomizationID    *string `json:"customization_id"`
		AllowWithoutPolicy bool    `json:"allow_without_policy"`
		IsRequired         bool    `json:"is_required"`
		Priority           int     `json:"priority"`
	}

	if err := c.ShouldBindJSON(&input); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_input",
			"message": err.Error(),
		})
		return
	}

	// Validate policy template exists
	var templateExists bool
	if err := h.db.Model(&models.PolicyTemplate{}).
		Select("COUNT(*) > 0").
		Where("id = ? AND is_active = true", input.PolicyTemplateID).
		Scan(&templateExists).Error; err != nil || !templateExists {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_policy_template",
			"message": "Policy template not found or inactive",
		})
		return
	}

	// Validate customization ID if scope is CUSTOMIZATION
	if input.AppliesToScope == "CUSTOMIZATION" {
		if input.CustomizationID == nil || *input.CustomizationID == "" {
			c.JSON(http.StatusBadRequest, gin.H{
				"error":   "missing_customization_id",
				"message": "Customization ID is required when scope is CUSTOMIZATION",
			})
			return
		}
	}

	// Parse policy template ID
	policyTemplateUUID, err := uuid.Parse(input.PolicyTemplateID)
	if err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_policy_template_id",
			"message": "Policy template ID must be a valid UUID",
		})
		return
	}

	mapping := models.EndpointPolicyMapping{
		ID:                 uuid.New(),
		EndpointPattern:    input.EndpointPattern,
		HTTPMethod:         input.HTTPMethod,
		PolicyTemplateID:   policyTemplateUUID,
		AppliesToScope:     input.AppliesToScope,
		CustomizationID:    input.CustomizationID,
		AllowWithoutPolicy: input.AllowWithoutPolicy,
		IsRequired:         input.IsRequired,
		Priority:           input.Priority,
		IsActive:           true,
	}

	if err := h.db.Create(&mapping).Error; err != nil {
		h.logger.Error("Failed to create endpoint policy mapping",
			zap.Error(err),
			zap.String("endpoint", input.EndpointPattern))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to create endpoint policy mapping",
		})
		return
	}

	// Load the policy template for response
	h.db.Preload("PolicyTemplate").First(&mapping, mapping.ID)

	h.logger.Info("Endpoint policy mapping created",
		zap.String("id", mapping.ID.String()),
		zap.String("endpoint", mapping.EndpointPattern),
		zap.String("method", mapping.HTTPMethod))

	c.JSON(http.StatusCreated, mapping)
}

// UpdateEndpointPolicyMapping updates an existing endpoint-policy mapping
// PUT /admin/endpoint-policies/:id
func (h *EndpointPolicyHandler) UpdateEndpointPolicyMapping(c *gin.Context) {
	id := c.Param("id")

	var mapping models.EndpointPolicyMapping
	if err := h.db.Where("id = ?", id).First(&mapping).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{
				"error":   "not_found",
				"message": "Endpoint policy mapping not found",
			})
			return
		}

		h.logger.Error("Failed to get endpoint policy mapping",
			zap.Error(err),
			zap.String("id", id))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to retrieve endpoint policy mapping",
		})
		return
	}

	var input struct {
		EndpointPattern    *string `json:"endpoint_pattern"`
		HTTPMethod         *string `json:"http_method"`
		PolicyTemplateID   *string `json:"policy_template_id"`
		AppliesToScope     *string `json:"applies_to_scope"`
		CustomizationID    *string `json:"customization_id"`
		AllowWithoutPolicy *bool   `json:"allow_without_policy"`
		IsRequired         *bool   `json:"is_required"`
		Priority           *int    `json:"priority"`
		IsActive           *bool   `json:"is_active"`
	}

	if err := c.ShouldBindJSON(&input); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_input",
			"message": err.Error(),
		})
		return
	}

	// Update fields
	if input.EndpointPattern != nil {
		mapping.EndpointPattern = *input.EndpointPattern
	}
	if input.HTTPMethod != nil {
		mapping.HTTPMethod = *input.HTTPMethod
	}
	if input.PolicyTemplateID != nil {
		policyTemplateUUID, err := uuid.Parse(*input.PolicyTemplateID)
		if err != nil {
			c.JSON(http.StatusBadRequest, gin.H{
				"error":   "invalid_policy_template_id",
				"message": "Policy template ID must be a valid UUID",
			})
			return
		}
		mapping.PolicyTemplateID = policyTemplateUUID
	}
	if input.AppliesToScope != nil {
		mapping.AppliesToScope = *input.AppliesToScope
	}
	if input.CustomizationID != nil {
		mapping.CustomizationID = input.CustomizationID
	}
	if input.AllowWithoutPolicy != nil {
		mapping.AllowWithoutPolicy = *input.AllowWithoutPolicy
	}
	if input.IsRequired != nil {
		mapping.IsRequired = *input.IsRequired
	}
	if input.Priority != nil {
		mapping.Priority = *input.Priority
	}
	if input.IsActive != nil {
		mapping.IsActive = *input.IsActive
	}

	if err := h.db.Save(&mapping).Error; err != nil {
		h.logger.Error("Failed to update endpoint policy mapping",
			zap.Error(err),
			zap.String("id", id))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to update endpoint policy mapping",
		})
		return
	}

	// Load the policy template for response
	h.db.Preload("PolicyTemplate").First(&mapping, mapping.ID)

	h.logger.Info("Endpoint policy mapping updated",
		zap.String("id", id))

	c.JSON(http.StatusOK, mapping)
}

// DeleteEndpointPolicyMapping deletes an endpoint-policy mapping
// DELETE /admin/endpoint-policies/:id
func (h *EndpointPolicyHandler) DeleteEndpointPolicyMapping(c *gin.Context) {
	id := c.Param("id")

	result := h.db.Delete(&models.EndpointPolicyMapping{}, "id = ?", id)
	if result.Error != nil {
		h.logger.Error("Failed to delete endpoint policy mapping",
			zap.Error(result.Error),
			zap.String("id", id))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to delete endpoint policy mapping",
		})
		return
	}

	if result.RowsAffected == 0 {
		c.JSON(http.StatusNotFound, gin.H{
			"error":   "not_found",
			"message": "Endpoint policy mapping not found",
		})
		return
	}

	h.logger.Info("Endpoint policy mapping deleted", zap.String("id", id))

	c.JSON(http.StatusOK, gin.H{
		"message": "Endpoint policy mapping deleted successfully",
		"id":      id,
	})
}

// GetEndpointCoverage retrieves endpoint policy coverage statistics
// GET /admin/endpoint-policies/coverage
func (h *EndpointPolicyHandler) GetEndpointCoverage(c *gin.Context) {
	var coverage []models.EndpointPolicyCoverage

	if err := h.db.Table("endpoint_policy_coverage").Find(&coverage).Error; err != nil {
		h.logger.Error("Failed to get endpoint coverage", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to retrieve endpoint coverage",
		})
		return
	}

	c.JSON(http.StatusOK, gin.H{
		"coverage": coverage,
		"count":    len(coverage),
	})
}

// GetEndpointPoliciesForRequest resolves which policies apply to a specific request
// GET /admin/endpoint-policies/resolve?endpoint=/api/v1/users&method=GET&customization_id=analytics-v2
func (h *EndpointPolicyHandler) GetEndpointPoliciesForRequest(c *gin.Context) {
	endpoint := c.Query("endpoint")
	method := c.Query("method")
	customizationID := c.Query("customization_id")

	if endpoint == "" || method == "" {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "missing_parameters",
			"message": "endpoint and method query parameters are required",
		})
		return
	}

	query := `
		SELECT 
			epm.id,
			epm.endpoint_pattern,
			epm.http_method,
			epm.policy_template_id,
			pt.name AS policy_name,
			epm.applies_to_scope,
			epm.customization_id,
			epm.is_required,
			epm.allow_without_policy,
			epm.priority
		FROM endpoint_policy_mappings epm
		INNER JOIN policy_templates pt ON epm.policy_template_id = pt.id
		WHERE epm.is_active = true
		  AND pt.is_active = true
		  AND (epm.endpoint_pattern = $1 OR epm.endpoint_pattern = '*')
		  AND (epm.http_method = $2 OR epm.http_method = '*')
		  AND (
			  epm.applies_to_scope = 'ALL' 
			  OR (epm.applies_to_scope = 'CUSTOMIZATION' AND epm.customization_id = $3)
		  )
		ORDER BY 
			CASE WHEN epm.customization_id IS NOT NULL THEN 1 ELSE 2 END,
			epm.priority DESC,
			epm.is_required DESC
	`

	var policies []struct {
		ID                 string  `json:"id"`
		EndpointPattern    string  `json:"endpoint_pattern"`
		HTTPMethod         string  `json:"http_method"`
		PolicyTemplateID   string  `json:"policy_template_id"`
		PolicyName         string  `json:"policy_name"`
		AppliesToScope     string  `json:"applies_to_scope"`
		CustomizationID    *string `json:"customization_id"`
		IsRequired         bool    `json:"is_required"`
		AllowWithoutPolicy bool    `json:"allow_without_policy"`
		Priority           int     `json:"priority"`
	}

	if err := h.db.Raw(query, endpoint, method, customizationID).Scan(&policies).Error; err != nil {
		h.logger.Error("Failed to resolve endpoint policies",
			zap.Error(err),
			zap.String("endpoint", endpoint),
			zap.String("method", method))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to resolve endpoint policies",
		})
		return
	}

	// Check if endpoint allows access without policy
	var allowWithoutPolicy bool
	for _, p := range policies {
		if p.AllowWithoutPolicy {
			allowWithoutPolicy = true
			break
		}
	}

	c.JSON(http.StatusOK, gin.H{
		"endpoint":             endpoint,
		"method":               method,
		"customization_id":     customizationID,
		"policies":             policies,
		"policy_count":         len(policies),
		"allow_without_policy": allowWithoutPolicy,
	})
}
