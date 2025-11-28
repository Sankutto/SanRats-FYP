package policy

import (
	"context"
	"fmt"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/internal/registry"
	"sanrats-middleware/pkg/opa"

	"go.uber.org/zap"
	"gorm.io/gorm"
)

// RuleEngine evaluates breaking change rules using OPA
type RuleEngine struct {
	db       *gorm.DB
	opa      *opa.PolicyEngine
	logger   *zap.Logger
}

// NewRuleEngine creates a new rule engine
func NewRuleEngine(db *gorm.DB, opaEngine *opa.PolicyEngine, logger *zap.Logger) *RuleEngine {
	return &RuleEngine{
		db:     db,
		opa:    opaEngine,
		logger: logger,
	}
}

// EvaluationContext contains context for rule evaluation
type EvaluationContext struct {
	ServiceName      string
	OldVersion       string
	NewVersion       string
	TenantID         *string
	CustomizationID  *string
	SchemaChange     registry.SchemaChange
	OldSchema        map[string]interface{}
	NewSchema        map[string]interface{}
}

// EvaluationResult contains the result of rule evaluation
type EvaluationResult struct {
	IsBreaking       bool                   `json:"is_breaking"`
	RequiresApproval bool                   `json:"requires_approval"`
	Severity         models.RuleSeverity    `json:"severity"`
	Violations       []models.RuleViolation `json:"violations"`
	Recommendations  []string               `json:"recommendations"`
}

// EvaluateChange evaluates a single schema change against all applicable rules
func (e *RuleEngine) EvaluateChange(ctx context.Context, evalCtx *EvaluationContext) (*EvaluationResult, error) {
	// Get applicable rules
	rules, err := e.getApplicableRules(ctx, evalCtx)
	if err != nil {
		return nil, fmt.Errorf("failed to get applicable rules: %w", err)
	}

	e.logger.Info("Evaluating schema change against rules",
		zap.String("service", evalCtx.ServiceName),
		zap.String("change_type", string(evalCtx.SchemaChange.Type)),
		zap.Int("rule_count", len(rules)))

	result := &EvaluationResult{
		IsBreaking:      false,
		RequiresApproval: false,
		Severity:        models.RuleSeverityLow,
		Violations:      make([]models.RuleViolation, 0),
		Recommendations: make([]string, 0),
	}

	// Evaluate each rule
	for _, rule := range rules {
		violation, err := e.evaluateRule(ctx, &rule, evalCtx)
		if err != nil {
			e.logger.Warn("Failed to evaluate rule",
				zap.String("rule_id", rule.ID.String()),
				zap.Error(err))
			continue
		}

		if violation != nil {
			result.Violations = append(result.Violations, *violation)

			// Update overall result based on most severe violation
			if violation.IsCritical() {
				result.IsBreaking = true
			}
			if violation.RequiresApproval() {
				result.RequiresApproval = true
			}
			if e.compareSeverity(violation.Severity, result.Severity) > 0 {
				result.Severity = violation.Severity
			}
		}
	}

	// Generate recommendations
	result.Recommendations = e.generateRecommendations(result)

	return result, nil
}

// evaluateRule evaluates a single rule against the change
func (e *RuleEngine) evaluateRule(ctx context.Context, rule *models.BreakingChangeRule, evalCtx *EvaluationContext) (*models.RuleViolation, error) {
	// Check if rule matches service and path
	if !rule.MatchesService(evalCtx.ServiceName) {
		return nil, nil
	}

	// Prepare OPA input
	opaInput := e.prepareOPAInput(rule, evalCtx)

	// Evaluate using OPA
	var policyResult *opa.PolicyResult
	var err error

	if rule.PolicyContent != "" {
		// Custom policy evaluation not supported with current OPA engine
		// Would need to implement EvaluateWithPolicy or use dynamic policy loading
		e.logger.Warn("Custom policy content not supported, using default policy",
			zap.String("rule_id", fmt.Sprint(rule.ID)),
		)
	}
	
	// Convert map to PolicyInput
	policyInput := &opa.PolicyInput{
		TenantID:   evalCtx.ServiceName,
		Path:       evalCtx.SchemaChange.Path,
		Method:     "SCHEMA_CHANGE",
		Action:     evalCtx.SchemaChange.Category,
		Metadata:   opaInput,
	}
	
	// Use default breaking change policy
	policyResult, err = e.opa.Evaluate(ctx, "schema/breaking_change/result", policyInput)

	if err != nil {
		return nil, fmt.Errorf("OPA evaluation failed: %w", err)
	}

	// Check if policy indicates a violation
	isBreaking := !policyResult.Allowed
	requiresApproval := policyResult.Metadata != nil && getBool(policyResult.Metadata, "requires_approval")

	if !isBreaking && !requiresApproval {
		return nil, nil // No violation
	}

	// Create violation record
	violation := &models.RuleViolation{
		RuleID:          rule.ID,
		ServiceName:     evalCtx.ServiceName,
		OldVersion:      evalCtx.OldVersion,
		NewVersion:      evalCtx.NewVersion,
		ViolationType:   evalCtx.SchemaChange.Category,
		Path:            evalCtx.SchemaChange.Path,
		Severity:        rule.Severity,
		Message:         policyResult.Reason,
		PolicyDecision:  isBreaking,
		PolicyOutput:    map[string]interface{}{"metadata": policyResult.Metadata},
		IsResolved:      false,
	}

	return violation, nil
}

// getApplicableRules retrieves all rules that apply to the evaluation context
func (e *RuleEngine) getApplicableRules(ctx context.Context, evalCtx *EvaluationContext) ([]models.BreakingChangeRule, error) {
	query := e.db.WithContext(ctx).Where("is_active = ?", true)

	// Get global rules and tenant-specific rules
	if evalCtx.TenantID != nil {
		query = query.Where("tenant_id IS NULL OR tenant_id = ?", *evalCtx.TenantID)
	} else {
		query = query.Where("tenant_id IS NULL")
	}

	var rules []models.BreakingChangeRule
	err := query.Order("priority ASC").Find(&rules).Error
	if err != nil {
		return nil, err
	}

	// Filter rules that are currently enforced
	activeRules := make([]models.BreakingChangeRule, 0)
	for _, rule := range rules {
		if rule.IsEnforced() {
			activeRules = append(activeRules, rule)
		}
	}

	return activeRules, nil
}

// prepareOPAInput prepares the input for OPA evaluation
func (e *RuleEngine) prepareOPAInput(rule *models.BreakingChangeRule, evalCtx *EvaluationContext) map[string]interface{} {
	input := map[string]interface{}{
		"change_type":  evalCtx.SchemaChange.Category,
		"service_name": evalCtx.ServiceName,
		"old_version":  evalCtx.OldVersion,
		"new_version":  evalCtx.NewVersion,
		"path":         evalCtx.SchemaChange.Path,
		"severity":     evalCtx.SchemaChange.Severity,
		"message":      evalCtx.SchemaChange.Message,
		"rule_config":  rule.RuleConfig,
	}

	if evalCtx.TenantID != nil {
		input["tenant_id"] = *evalCtx.TenantID
	}

	if evalCtx.CustomizationID != nil {
		input["customization_id"] = *evalCtx.CustomizationID
	}

	// Add change-specific details
	if evalCtx.SchemaChange.OldValue != "" {
		input["old_value"] = evalCtx.SchemaChange.OldValue
	}
	if evalCtx.SchemaChange.NewValue != "" {
		input["new_value"] = evalCtx.SchemaChange.NewValue
	}

	return input
}

// extractBooleanResult extracts a boolean value from OPA result
func (e *RuleEngine) extractBooleanResult(result map[string]interface{}, key string) bool {
	if val, ok := result[key]; ok {
		if boolVal, ok := val.(bool); ok {
			return boolVal
		}
	}
	return false
}

// extractStringResult extracts a string value from OPA result
func (e *RuleEngine) extractStringResult(result map[string]interface{}, key string) string {
	if val, ok := result[key]; ok {
		if strVal, ok := val.(string); ok {
			return strVal
		}
	}
	return ""
}

// compareSeverity compares two severities and returns 1 if s1 > s2, -1 if s1 < s2, 0 if equal
func (e *RuleEngine) compareSeverity(s1, s2 models.RuleSeverity) int {
	severityOrder := map[models.RuleSeverity]int{
		models.RuleSeverityLow:      1,
		models.RuleSeverityMedium:   2,
		models.RuleSeverityHigh:     3,
		models.RuleSeverityCritical: 4,
	}

	order1 := severityOrder[s1]
	order2 := severityOrder[s2]

	if order1 > order2 {
		return 1
	}
	if order1 < order2 {
		return -1
	}
	return 0
}

// generateRecommendations generates recommendations based on evaluation result
func (e *RuleEngine) generateRecommendations(result *EvaluationResult) []string {
	recommendations := make([]string, 0)

	if result.IsBreaking {
		recommendations = append(recommendations, "⛔ Deployment blocked due to critical breaking changes")
		recommendations = append(recommendations, "Consider:")
		recommendations = append(recommendations, "  - Increment major version (e.g., v1.x.x → v2.0.0)")
		recommendations = append(recommendations, "  - Create new versioned endpoint (e.g., /v2/users)")
		recommendations = append(recommendations, "  - Maintain backward compatibility by keeping old fields")
	} else if result.RequiresApproval {
		recommendations = append(recommendations, "⚠️  Manual approval required before deployment")
		recommendations = append(recommendations, "  - Review impact with stakeholders")
		recommendations = append(recommendations, "  - Update API documentation")
		recommendations = append(recommendations, "  - Notify API consumers")
	} else {
		recommendations = append(recommendations, "✅ No breaking changes detected - safe to deploy")
	}

	// Add violation-specific recommendations
	for _, violation := range result.Violations {
		if violation.Message != "" {
			recommendations = append(recommendations, fmt.Sprintf("  - %s", violation.Message))
		}
	}

	return recommendations
}

// GetCustomizationRules retrieves rules specific to a customization
func (e *RuleEngine) GetCustomizationRules(ctx context.Context, customizationID string) ([]models.BreakingChangeRule, error) {
	// Get the customization
	var customization models.TenantCustomization
	err := e.db.WithContext(ctx).Where("id = ?", customizationID).First(&customization).Error
	if err != nil {
		return nil, fmt.Errorf("failed to get customization: %w", err)
	}

	// Get rules for the tenant
	var rules []models.BreakingChangeRule
	err = e.db.WithContext(ctx).
		Where("tenant_id = ? AND is_active = ?", customization.TenantID, true).
		Order("priority ASC").
		Find(&rules).Error

	return rules, err
}

// SaveViolations persists violations to the database
func (e *RuleEngine) SaveViolations(ctx context.Context, schemaVersionID string, violations []models.RuleViolation) error {
	if len(violations) == 0 {
		return nil
	}

	// Set schema version ID for all violations
	for i := range violations {
		violations[i].SchemaVersionID = schemaVersionID
	}

	// Batch insert
	if err := e.db.WithContext(ctx).Create(&violations).Error; err != nil {
		return fmt.Errorf("failed to save violations: %w", err)
	}

	e.logger.Info("Saved rule violations",
		zap.String("schema_version_id", schemaVersionID),
		zap.Int("violation_count", len(violations)))

	return nil
}

// GetUnresolvedViolations retrieves unresolved violations for a service
func (e *RuleEngine) GetUnresolvedViolations(ctx context.Context, serviceName string) ([]models.RuleViolation, error) {
	var violations []models.RuleViolation
	err := e.db.WithContext(ctx).
		Preload("Rule").
		Where("service_name = ? AND is_resolved = ?", serviceName, false).
		Order("detected_at DESC").
		Find(&violations).Error

	return violations, err
}

// ExportRulesToData exports rules to OPA data format
func (e *RuleEngine) ExportRulesToData(ctx context.Context) (map[string]interface{}, error) {
	var tenants []models.Tenant
	if err := e.db.WithContext(ctx).Preload("Customizations").Find(&tenants).Error; err != nil {
		return nil, err
	}

	data := make(map[string]interface{})
	tenantsData := make(map[string]interface{})
	customizationsData := make(map[string]interface{})

	for _, tenant := range tenants {
		// Get tenant-specific rules
		var rules []models.BreakingChangeRule
		e.db.WithContext(ctx).Where("tenant_id = ? AND is_active = ?", tenant.ID, true).Find(&rules)

		tenantData := map[string]interface{}{
			"id":                 tenant.ID.String(),
			"name":               tenant.Name,
			"protected_fields":   extractProtectedFields(rules),
			"critical_endpoints": extractCriticalEndpoints(rules),
			"version_policy":     tenant.Config["version_policy"],
		}
		tenantsData[tenant.ID.String()] = tenantData

		// TODO: Export customization dependencies when Customization model is added
		// for _, customization := range tenant.Customizations {
		// 	if customization.Config == nil {
		// 		continue
		// 	}
		// 	customizationData := map[string]interface{}{
		// 		"id":                     customization.ID.String(),
		// 		"tenant_id":              customization.TenantID.String(),
		// 		"field_dependencies":     customization.Config["field_dependencies"],
		// 		"endpoint_dependencies":  customization.Config["endpoint_dependencies"],
		// 		"type_dependencies":      customization.Config["type_dependencies"],
		// 	}
		// 	customizationsData[customization.ID.String()] = customizationData
		// }
	}

	data["tenants"] = tenantsData
	data["customizations"] = customizationsData

	return data, nil
}

// Helper functions for extracting rule data
func extractProtectedFields(rules []models.BreakingChangeRule) []string {
	fields := make([]string, 0)
	for _, rule := range rules {
		if rule.RuleType == models.RuleTypeField {
			if fieldList, ok := rule.RuleConfig["protected_fields"].([]interface{}); ok {
				for _, f := range fieldList {
					if field, ok := f.(string); ok {
						fields = append(fields, field)
					}
				}
			}
		}
	}
	return fields
}

func extractCriticalEndpoints(rules []models.BreakingChangeRule) []string {
	endpoints := make([]string, 0)
	for _, rule := range rules {
		if rule.RuleType == models.RuleTypeEndpoint {
			if endpointList, ok := rule.RuleConfig["critical_endpoints"].([]interface{}); ok {
				for _, e := range endpointList {
					if endpoint, ok := e.(string); ok {
						endpoints = append(endpoints, endpoint)
					}
				}
			}
		}
	}
	return endpoints
}

// getBool safely extracts a boolean value from a map
func getBool(m map[string]interface{}, key string) bool {
	if m == nil {
		return false
	}
	if val, ok := m[key]; ok {
		if boolVal, ok := val.(bool); ok {
			return boolVal
		}
	}
	return false
}
