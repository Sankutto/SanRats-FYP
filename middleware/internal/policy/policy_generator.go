package policy

import (
	"fmt"
	"regexp"
	"strings"
	"time"

	"sanrats-middleware/internal/models"

	"github.com/google/uuid"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

// PolicyGenerator handles automatic policy generation from templates
type PolicyGenerator struct {
	db     *gorm.DB
	logger *zap.Logger
}

// NewPolicyGenerator creates a new policy generator
func NewPolicyGenerator(db *gorm.DB, logger *zap.Logger) *PolicyGenerator {
	return &PolicyGenerator{
		db:     db,
		logger: logger,
	}
}

// GenerateFromBinding generates a policy from a tenant binding
func (pg *PolicyGenerator) GenerateFromBinding(bindingID string, triggeredBy string) (*models.PolicyVersion, error) {
	startTime := time.Now()

	// Load binding with template
	var binding models.TenantPolicyBinding
	if err := pg.db.Preload("PolicyTemplate").First(&binding, "id = ?", bindingID).Error; err != nil {
		return nil, fmt.Errorf("failed to load binding: %w", err)
	}

	// Validate parameters against schema
	if err := binding.PolicyTemplate.ValidateParameters(binding.Parameters); err != nil {
		pg.logGenerationFailure(&binding, "PARAMETER_VALIDATION_FAILED", err.Error(), time.Since(startTime))
		return nil, fmt.Errorf("parameter validation failed: %w", err)
	}

	// Generate Rego content
	regoContent, err := pg.substituteParameters(binding.PolicyTemplate.TemplateContent, binding.Parameters)
	if err != nil {
		pg.logGenerationFailure(&binding, "TEMPLATE_SUBSTITUTION_FAILED", err.Error(), time.Since(startTime))
		return nil, fmt.Errorf("template substitution failed: %w", err)
	}

	// Create policy version name
	policyName := fmt.Sprintf("%s_%s", binding.PolicyTemplate.Name, binding.TenantID)
	policyVersion := generatePolicyVersion(binding.PolicyTemplate.Version)

	// Create policy version
	policy := &models.PolicyVersion{
		ID:          uuid.New().String(),
		Name:        policyName,
		Version:     policyVersion,
		RegoContent: regoContent,
		Author:      triggeredBy,
		Changelog: fmt.Sprintf("Auto-generated from template '%s' for tenant '%s'",
			binding.PolicyTemplate.Name, binding.TenantID),
		ApprovalStatus:    "draft",
		IsActive:          false, // Require manual activation
		IsShadow:          false,
		RolloutPercentage: 0,
		CreatedAt:         time.Now(),
		UpdatedAt:         time.Now(),
	}

	// Save policy version
	if err := pg.db.Create(policy).Error; err != nil {
		pg.logGenerationFailure(&binding, "POLICY_CREATION_FAILED", err.Error(), time.Since(startTime))
		return nil, fmt.Errorf("failed to create policy version: %w", err)
	}

	// Update binding
	now := time.Now()
	binding.GeneratedPolicyID = &policy.ID
	binding.GenerationStatus = models.GenerationStatusGenerated
	binding.LastGeneratedAt = &now
	binding.GenerationError = ""

	if err := pg.db.Save(&binding).Error; err != nil {
		pg.logger.Error("Failed to update binding after generation",
			zap.String("binding_id", bindingID),
			zap.Error(err))
	}

	// Log successful generation
	pg.logGenerationSuccess(&binding, policy, triggeredBy, regoContent, time.Since(startTime))

	pg.logger.Info("Policy generated successfully",
		zap.String("binding_id", bindingID),
		zap.String("policy_id", policy.ID),
		zap.String("tenant_id", binding.TenantID),
		zap.Duration("duration", time.Since(startTime)))

	return policy, nil
}

// GenerateForTenant generates all pending policies for a tenant
func (pg *PolicyGenerator) GenerateForTenant(tenantID string, triggeredBy string) ([]*models.PolicyVersion, error) {
	// Find all bindings that need generation
	var bindings []models.TenantPolicyBinding
	if err := pg.db.Where("tenant_id = ? AND is_active = ? AND generation_status IN ?",
		tenantID, true, []models.GenerationStatus{
			models.GenerationStatusPending,
			models.GenerationStatusNeedsRegeneration,
		}).Find(&bindings).Error; err != nil {
		return nil, fmt.Errorf("failed to load bindings: %w", err)
	}

	policies := make([]*models.PolicyVersion, 0, len(bindings))
	for _, binding := range bindings {
		policy, err := pg.GenerateFromBinding(binding.ID, triggeredBy)
		if err != nil {
			pg.logger.Error("Failed to generate policy from binding",
				zap.String("binding_id", binding.ID),
				zap.String("tenant_id", tenantID),
				zap.Error(err))
			continue
		}
		policies = append(policies, policy)
	}

	return policies, nil
}

// AutoAssignTierPolicies automatically assigns policies to a tenant based on their tier
func (pg *PolicyGenerator) AutoAssignTierPolicies(tenantID string, tier string, triggeredBy string) error {
	pg.logger.Info("Auto-assigning tier policies",
		zap.String("tenant_id", tenantID),
		zap.String("tier", tier))

	// Find all tier-based system templates
	var templates []models.PolicyTemplate
	if err := pg.db.Where("is_system_defined = ? AND is_active = ? AND ? = ANY(tags)",
		true, true, "tier-based").Find(&templates).Error; err != nil {
		return fmt.Errorf("failed to load tier templates: %w", err)
	}

	for _, template := range templates {
		// Build parameters from example, replacing TIER and TENANT_ID
		parameters := template.ExampleParameters
		if parameters == nil {
			parameters = make(map[string]interface{})
		}

		// Deep copy to avoid modifying template
		params := make(map[string]interface{})
		for k, v := range parameters {
			params[k] = v
		}
		params["TIER"] = tier
		params["TENANT_ID"] = tenantID

		// Create or update binding
		binding := models.TenantPolicyBinding{
			TenantID:         tenantID,
			PolicyTemplateID: template.ID,
			Parameters:       params,
			BindingName:      fmt.Sprintf("%s for %s", template.Name, tenantID),
			GenerationStatus: models.GenerationStatusPending,
			CreatedBy:        triggeredBy,
		}

		// Check if binding exists
		var existing models.TenantPolicyBinding
		err := pg.db.Where("tenant_id = ? AND policy_template_id = ?",
			tenantID, template.ID).First(&existing).Error

		if err == gorm.ErrRecordNotFound {
			// Create new binding
			if err := pg.db.Create(&binding).Error; err != nil {
				pg.logger.Error("Failed to create binding",
					zap.String("tenant_id", tenantID),
					zap.String("template_id", template.ID),
					zap.Error(err))
				continue
			}
		} else if err == nil {
			// Update existing binding
			existing.Parameters = params
			existing.GenerationStatus = models.GenerationStatusNeedsRegeneration
			existing.UpdatedBy = triggeredBy
			if err := pg.db.Save(&existing).Error; err != nil {
				pg.logger.Error("Failed to update binding",
					zap.String("binding_id", existing.ID),
					zap.Error(err))
				continue
			}
		} else {
			pg.logger.Error("Failed to check existing binding", zap.Error(err))
			continue
		}
	}

	return nil
}

// RegenerateStaleBindings regenerates all bindings marked for regeneration
func (pg *PolicyGenerator) RegenerateStaleBindings(triggeredBy string) (int, error) {
	// Find all bindings needing regeneration
	var bindings []models.TenantPolicyBinding
	if err := pg.db.Where("generation_status = ? AND auto_regenerate = ? AND is_active = ?",
		models.GenerationStatusNeedsRegeneration, true, true).Find(&bindings).Error; err != nil {
		return 0, fmt.Errorf("failed to load stale bindings: %w", err)
	}

	count := 0
	for _, binding := range bindings {
		if _, err := pg.GenerateFromBinding(binding.ID, triggeredBy); err != nil {
			pg.logger.Error("Failed to regenerate binding",
				zap.String("binding_id", binding.ID),
				zap.Error(err))
			continue
		}
		count++
	}

	pg.logger.Info("Regenerated stale bindings",
		zap.Int("count", count),
		zap.Int("total", len(bindings)))

	return count, nil
}

// substituteParameters replaces template placeholders with actual values
func (pg *PolicyGenerator) substituteParameters(template string, parameters map[string]interface{}) (string, error) {
	result := template

	// Handle simple {{PARAM}} substitutions
	simplePattern := regexp.MustCompile(`\{\{([A-Z_]+)\}\}`)
	result = simplePattern.ReplaceAllStringFunc(result, func(match string) string {
		// Extract parameter name
		paramName := match[2 : len(match)-2] // Remove {{ and }}

		// Get parameter value
		value, ok := parameters[paramName]
		if !ok {
			pg.logger.Warn("Parameter not found in substitution",
				zap.String("param", paramName))
			return match // Keep placeholder if not found
		}

		// Convert value to string representation
		return pg.formatParameterValue(value)
	})

	// Handle conditional blocks {{#if PARAM}}...{{/if}}
	conditionalPattern := regexp.MustCompile(`\{\{#if ([A-Z_]+)\}\}(.*?)\{\{/if\}\}`)
	result = conditionalPattern.ReplaceAllStringFunc(result, func(match string) string {
		// Extract parameter name and content
		matches := conditionalPattern.FindStringSubmatch(match)
		if len(matches) != 3 {
			return match
		}

		paramName := matches[1]
		content := matches[2]

		// Check if parameter exists and is truthy
		value, ok := parameters[paramName]
		if !ok {
			return "" // Remove block if parameter doesn't exist
		}

		// Check if value is truthy
		if isTruthy(value) {
			return content
		}
		return ""
	})

	return result, nil
}

// formatParameterValue converts a parameter value to Rego-compatible string
func (pg *PolicyGenerator) formatParameterValue(value interface{}) string {
	switch v := value.(type) {
	case string:
		return v
	case []interface{}:
		// Convert to Rego array format
		items := make([]string, len(v))
		for i, item := range v {
			items[i] = fmt.Sprintf(`"%v"`, item)
		}
		return fmt.Sprintf("[%s]", strings.Join(items, ", "))
	case []string:
		// Convert to Rego array format
		items := make([]string, len(v))
		for i, item := range v {
			items[i] = fmt.Sprintf(`"%s"`, item)
		}
		return fmt.Sprintf("[%s]", strings.Join(items, ", "))
	case bool:
		if v {
			return "true"
		}
		return "false"
	case int, int32, int64, float32, float64:
		return fmt.Sprintf("%v", v)
	default:
		return fmt.Sprintf("%v", v)
	}
}

// isTruthy checks if a value is considered truthy
func isTruthy(value interface{}) bool {
	if value == nil {
		return false
	}

	switch v := value.(type) {
	case bool:
		return v
	case string:
		return v != ""
	case []interface{}:
		return len(v) > 0
	case []string:
		return len(v) > 0
	case int, int32, int64:
		return v != 0
	case float32, float64:
		return v != 0
	default:
		return true
	}
}

// generatePolicyVersion creates a unique version string
func generatePolicyVersion(templateVersion string) string {
	// Append timestamp to make unique
	timestamp := time.Now().Format("20060102150405")
	return fmt.Sprintf("%s-gen-%s", templateVersion, timestamp)
}

// logGenerationSuccess logs successful policy generation
func (pg *PolicyGenerator) logGenerationSuccess(binding *models.TenantPolicyBinding, policy *models.PolicyVersion, triggeredBy string, regoContent string, duration time.Duration) {
	log := models.PolicyGenerationLog{
		ID:                uuid.New().String(),
		BindingID:         binding.ID,
		TriggerType:       "AUTO",
		TriggeredBy:       triggeredBy,
		Status:            "SUCCESS",
		GeneratedPolicyID: &policy.ID,
		TemplateVersion:   binding.PolicyTemplate.Version,
		ParametersUsed:    binding.Parameters,
		GeneratedRego:     regoContent,
		ExecutionTimeMs:   int(duration.Milliseconds()),
		CreatedAt:         time.Now(),
	}

	if err := pg.db.Create(&log).Error; err != nil {
		pg.logger.Error("Failed to create generation log",
			zap.String("binding_id", binding.ID),
			zap.Error(err))
	}
}

// logGenerationFailure logs failed policy generation
func (pg *PolicyGenerator) logGenerationFailure(binding *models.TenantPolicyBinding, status string, errorMsg string, duration time.Duration) {
	// Update binding status
	binding.GenerationStatus = models.GenerationStatusFailed
	binding.GenerationError = errorMsg
	if err := pg.db.Save(binding).Error; err != nil {
		pg.logger.Error("Failed to update binding status",
			zap.String("binding_id", binding.ID),
			zap.Error(err))
	}

	// Create log entry
	log := models.PolicyGenerationLog{
		ID:              uuid.New().String(),
		BindingID:       binding.ID,
		TriggerType:     "AUTO",
		Status:          "FAILED",
		TemplateVersion: binding.PolicyTemplate.Version,
		ParametersUsed:  binding.Parameters,
		ErrorMessage:    errorMsg,
		ExecutionTimeMs: int(duration.Milliseconds()),
		CreatedAt:       time.Now(),
	}

	if err := pg.db.Create(&log).Error; err != nil {
		pg.logger.Error("Failed to create generation log",
			zap.String("binding_id", binding.ID),
			zap.Error(err))
	}
}

// GetGenerationStats returns generation statistics for a tenant
func (pg *PolicyGenerator) GetGenerationStats(tenantID string) (map[string]interface{}, error) {
	var totalBindings int64
	var activeBindings int64
	var pendingGeneration int64
	var failedGeneration int64

	pg.db.Model(&models.TenantPolicyBinding{}).Where("tenant_id = ?", tenantID).Count(&totalBindings)
	pg.db.Model(&models.TenantPolicyBinding{}).Where("tenant_id = ? AND is_active = ?", tenantID, true).Count(&activeBindings)
	pg.db.Model(&models.TenantPolicyBinding{}).Where("tenant_id = ? AND generation_status = ?", tenantID, models.GenerationStatusPending).Count(&pendingGeneration)
	pg.db.Model(&models.TenantPolicyBinding{}).Where("tenant_id = ? AND generation_status = ?", tenantID, models.GenerationStatusFailed).Count(&failedGeneration)

	return map[string]interface{}{
		"tenant_id":          tenantID,
		"total_bindings":     totalBindings,
		"active_bindings":    activeBindings,
		"pending_generation": pendingGeneration,
		"failed_generation":  failedGeneration,
	}, nil
}
