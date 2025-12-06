package policy

import (
	"context"
	"fmt"
	"time"

	"sanrats-middleware/pkg/opa"

	"go.uber.org/zap"
	"gorm.io/gorm"
)

// PolicyResolver resolves which policies apply to a request based on tenant and customization context
type PolicyResolver struct {
	db        *gorm.DB
	logger    *zap.Logger
	opaEngine *opa.PolicyEngine
}

// NewPolicyResolver creates a new policy resolver
func NewPolicyResolver(db *gorm.DB, logger *zap.Logger, opaEngine *opa.PolicyEngine) *PolicyResolver {
	return &PolicyResolver{
		db:        db,
		logger:    logger,
		opaEngine: opaEngine,
	}
}

// ResolutionContext contains request context for policy resolution
type ResolutionContext struct {
	TenantID        string
	CustomizationID *string
	RequestPath     string
	RequestMethod   string
	RequestHeaders  map[string]string
}

// ResolvedPolicy represents a resolved policy with its context
type ResolvedPolicy struct {
	PolicyID         string
	PolicyName       string
	PolicyVersion    string
	ResolutionType   string // "DEFAULT", "CUSTOMIZATION", "MIXED"
	Priority         int
	BindingID        string
	RegoContent      string
}

// PolicyResolutionResult contains all resolved policies and metadata
type PolicyResolutionResult struct {
	Policies        []ResolvedPolicy
	ResolutionType  string
	ResolutionTime  time.Duration
	TenantID        string
	CustomizationID *string
}

// ResolvePolicies resolves all applicable policies for a request
func (pr *PolicyResolver) ResolvePolicies(ctx context.Context, resCtx *ResolutionContext) (*PolicyResolutionResult, error) {
	startTime := time.Now()

	pr.logger.Debug("Resolving policies",
		zap.String("tenant_id", resCtx.TenantID),
		zap.Any("customization_id", resCtx.CustomizationID),
		zap.String("path", resCtx.RequestPath))

	// Build query for applicable policy bindings
	query := pr.db.WithContext(ctx).
		Table("tenant_policy_bindings tpb").
		Select("tpb.id as binding_id, tpb.priority, tpb.customization_id, "+
			"pv.id as policy_id, pv.name as policy_name, pv.version as policy_version, pv.rego_content").
		Joins("JOIN policy_versions pv ON tpb.generated_policy_id = pv.id").
		Where("tpb.tenant_id = ?", resCtx.TenantID).
		Where("tpb.is_active = ?", true).
		Where("pv.is_active = ?", true)

	// Resolution logic:
	// 1. If customization_id is provided: get customization-specific + default policies
	// 2. If no customization_id: get only default policies
	if resCtx.CustomizationID != nil && *resCtx.CustomizationID != "" {
		query = query.Where(
			pr.db.Where("tpb.customization_id = ?", *resCtx.CustomizationID).
				Or("tpb.is_default = ?", true),
		)
	} else {
		query = query.Where("tpb.is_default = ?", true)
	}

	// Order by: customization-specific first, then by priority
	query = query.Order("CASE WHEN tpb.customization_id IS NOT NULL THEN 1 ELSE 2 END, tpb.priority DESC")

	// Execute query
	var results []struct {
		BindingID        string  `json:"binding_id"`
		Priority         int     `json:"priority"`
		CustomizationID  *string `json:"customization_id"`
		PolicyID         string  `json:"policy_id"`
		PolicyName       string  `json:"policy_name"`
		PolicyVersion    string  `json:"policy_version"`
		RegoContent      string  `json:"rego_content"`
	}

	if err := query.Find(&results).Error; err != nil {
		pr.logger.Error("Failed to resolve policies", zap.Error(err))
		return nil, fmt.Errorf("failed to resolve policies: %w", err)
	}

	// Build resolved policies
	policies := make([]ResolvedPolicy, 0, len(results))
	hasCustomization := false
	hasDefault := false

	for _, r := range results {
		resType := "DEFAULT"
		if r.CustomizationID != nil {
			resType = "CUSTOMIZATION"
			hasCustomization = true
		} else {
			hasDefault = true
		}

		policies = append(policies, ResolvedPolicy{
			PolicyID:       r.PolicyID,
			PolicyName:     r.PolicyName,
			PolicyVersion:  r.PolicyVersion,
			ResolutionType: resType,
			Priority:       r.Priority,
			BindingID:      r.BindingID,
			RegoContent:    r.RegoContent,
		})
	}

	// Determine overall resolution type
	var overallResType string
	if hasCustomization && hasDefault {
		overallResType = "MIXED"
	} else if hasCustomization {
		overallResType = "CUSTOMIZATION"
	} else {
		overallResType = "DEFAULT"
	}

	result := &PolicyResolutionResult{
		Policies:        policies,
		ResolutionType:  overallResType,
		ResolutionTime:  time.Since(startTime),
		TenantID:        resCtx.TenantID,
		CustomizationID: resCtx.CustomizationID,
	}

	pr.logger.Info("Policies resolved",
		zap.String("tenant_id", resCtx.TenantID),
		zap.Any("customization_id", resCtx.CustomizationID),
		zap.Int("policy_count", len(policies)),
		zap.String("resolution_type", overallResType),
		zap.Duration("resolution_time", result.ResolutionTime))

	// Log resolution for audit
	go pr.logResolution(resCtx, result)

	return result, nil
}

// EvaluatePolicies evaluates all resolved policies against the request
func (pr *PolicyResolver) EvaluatePolicies(ctx context.Context, resCtx *ResolutionContext, policies []ResolvedPolicy) (bool, string, error) {
	// If no policies, default to allow (or deny based on your security model)
	if len(policies) == 0 {
		pr.logger.Warn("No policies found for tenant",
			zap.String("tenant_id", resCtx.TenantID))
		return true, "no_policies_configured", nil
	}

	// Build OPA input
	input := &opa.PolicyInput{
		TenantID: resCtx.TenantID,
		Path:     resCtx.RequestPath,
		Method:   resCtx.RequestMethod,
		Metadata: make(map[string]interface{}),
	}

	if resCtx.CustomizationID != nil {
		input.Metadata["customization_id"] = *resCtx.CustomizationID
	}

	// Evaluate each policy in priority order
	// Default behavior: all policies must allow (AND logic)
	for _, policy := range policies {
		// Determine decision path based on policy name
		decisionPath := pr.getDecisionPath(policy.PolicyName)

		result, err := pr.opaEngine.Evaluate(ctx, decisionPath, input)
		if err != nil {
			pr.logger.Error("Policy evaluation failed",
				zap.String("policy_name", policy.PolicyName),
				zap.Error(err))
			return false, fmt.Sprintf("policy_evaluation_error: %s", policy.PolicyName), err
		}

		// If any policy denies, return denial
		if !result.Allowed {
			reason := result.Reason
			if reason == "" {
				reason = fmt.Sprintf("denied_by_policy: %s", policy.PolicyName)
			}

			pr.logger.Info("Request denied by policy",
				zap.String("tenant_id", resCtx.TenantID),
				zap.String("policy_name", policy.PolicyName),
				zap.String("reason", reason))

			return false, reason, nil
		}
	}

	// All policies allowed
	return true, "all_policies_allowed", nil
}

// getDecisionPath determines the OPA decision path based on policy name
func (pr *PolicyResolver) getDecisionPath(policyName string) string {
	// Map policy names to OPA decision paths
	// This should be configurable or part of the policy metadata
	switch {
	case contains(policyName, "route"):
		return "tenant/route/allow"
	case contains(policyName, "extension"):
		return "tenant/extension/allow"
	case contains(policyName, "access"):
		return "tenant/access/allow"
	default:
		return "tenant/allow"
	}
}

// GetApplicablePolicies is a convenience method to get policies without evaluation
func (pr *PolicyResolver) GetApplicablePolicies(ctx context.Context, tenantID string, customizationID *string) ([]ResolvedPolicy, error) {
	resCtx := &ResolutionContext{
		TenantID:        tenantID,
		CustomizationID: customizationID,
	}

	result, err := pr.ResolvePolicies(ctx, resCtx)
	if err != nil {
		return nil, err
	}

	return result.Policies, nil
}

// logResolution logs policy resolution for audit and analytics
func (pr *PolicyResolver) logResolution(resCtx *ResolutionContext, result *PolicyResolutionResult) {
	// Build policy IDs array
	policyIDs := make([]string, len(result.Policies))
	for i, p := range result.Policies {
		policyIDs[i] = p.PolicyID
	}

	// Create log entry
	log := map[string]interface{}{
		"tenant_id":          resCtx.TenantID,
		"customization_id":   resCtx.CustomizationID,
		"request_path":       resCtx.RequestPath,
		"request_method":     resCtx.RequestMethod,
		"resolved_policy_ids": policyIDs,
		"resolution_type":    result.ResolutionType,
		"resolution_time_ms": result.ResolutionTime.Milliseconds(),
		"request_headers":    resCtx.RequestHeaders,
	}

	// Insert into policy_resolution_logs table
	if err := pr.db.Table("policy_resolution_logs").Create(log).Error; err != nil {
		pr.logger.Error("Failed to log policy resolution",
			zap.Error(err),
			zap.String("tenant_id", resCtx.TenantID))
	}
}

// Helper function
func contains(s, substr string) bool {
	return len(s) >= len(substr) && (s == substr || len(s) > len(substr))
}
