package policy

import (
	"context"
	"fmt"
	"strings"

	"sanrats-middleware/internal/models"

	"go.uber.org/zap"
	"gorm.io/gorm"
)

// EndpointPolicyResolver resolves which policies apply to specific endpoints
type EndpointPolicyResolver struct {
	db     *gorm.DB
	logger *zap.Logger
}

// NewEndpointPolicyResolver creates a new resolver
func NewEndpointPolicyResolver(db *gorm.DB, logger *zap.Logger) *EndpointPolicyResolver {
	return &EndpointPolicyResolver{
		db:     db,
		logger: logger,
	}
}

// ResolveEndpointPolicies finds all policies that apply to a given endpoint
func (r *EndpointPolicyResolver) ResolveEndpointPolicies(ctx context.Context, endpoint string, method string, customizationID *string) ([]models.EndpointPolicyInfo, bool, error) {
	var policies []models.EndpointPolicyInfo
	
	query := `
		SELECT 
			epm.policy_template_id,
			pt.name AS policy_name,
			epm.is_required,
			epm.priority,
			epm.applies_to_scope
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
	
	customizationIDValue := ""
	if customizationID != nil {
		customizationIDValue = *customizationID
	}
	
	err := r.db.WithContext(ctx).Raw(query, endpoint, method, customizationIDValue).Scan(&policies).Error
	if err != nil {
		r.logger.Error("Failed to resolve endpoint policies",
			zap.Error(err),
			zap.String("endpoint", endpoint),
			zap.String("method", method))
		return nil, false, err
	}
	
	// Check if this is a common API endpoint (allows access without policy)
	isCommonAPI := r.IsCommonAPIEndpoint(ctx, endpoint, method)
	
	r.logger.Debug("Resolved endpoint policies",
		zap.String("endpoint", endpoint),
		zap.String("method", method),
		zap.Int("policy_count", len(policies)),
		zap.Bool("is_common_api", isCommonAPI))
	
	return policies, isCommonAPI, nil
}

// IsCommonAPIEndpoint checks if an endpoint is marked as common API (allow without policy)
func (r *EndpointPolicyResolver) IsCommonAPIEndpoint(ctx context.Context, endpoint string, method string) bool {
	var allowWithoutPolicy bool
	
	err := r.db.WithContext(ctx).
		Model(&models.EndpointPolicyMapping{}).
		Select("allow_without_policy").
		Where("endpoint_pattern = ? AND (http_method = ? OR http_method = '*') AND is_active = true",
			endpoint, method).
		Limit(1).
		Scan(&allowWithoutPolicy).Error
	
	if err != nil {
		return false
	}
	
	return allowWithoutPolicy
}

// GetRequiredPoliciesForEndpoint returns only required policies
func (r *EndpointPolicyResolver) GetRequiredPoliciesForEndpoint(ctx context.Context, endpoint string, method string, customizationID *string) ([]models.EndpointPolicyInfo, error) {
	allPolicies, _, err := r.ResolveEndpointPolicies(ctx, endpoint, method, customizationID)
	if err != nil {
		return nil, err
	}
	
	var required []models.EndpointPolicyInfo
	for _, p := range allPolicies {
		if p.IsRequired {
			required = append(required, p)
		}
	}
	
	return required, nil
}

// MatchEndpoint checks if a request path matches an endpoint pattern
// Supports exact matches and wildcard patterns
func (r *EndpointPolicyResolver) MatchEndpoint(pattern string, path string) bool {
	// Exact match
	if pattern == path {
		return true
	}
	
	// Wildcard match
	if strings.HasSuffix(pattern, "*") {
		prefix := strings.TrimSuffix(pattern, "*")
		return strings.HasPrefix(path, prefix)
	}
	
	// Path parameter match (e.g., /api/v1/users/:id)
	if strings.Contains(pattern, ":") {
		return r.matchPathParameters(pattern, path)
	}
	
	return false
}

// matchPathParameters handles path parameter patterns like /api/v1/users/:id
func (r *EndpointPolicyResolver) matchPathParameters(pattern string, path string) bool {
	patternParts := strings.Split(pattern, "/")
	pathParts := strings.Split(path, "/")
	
	if len(patternParts) != len(pathParts) {
		return false
	}
	
	for i, part := range patternParts {
		if strings.HasPrefix(part, ":") {
			// This is a parameter, matches any value
			continue
		}
		if part != pathParts[i] {
			return false
		}
	}
	
	return true
}

// ValidateEndpointAccess checks if a tenant has the necessary policy bindings for an endpoint
func (r *EndpointPolicyResolver) ValidateEndpointAccess(ctx context.Context, tenantID string, endpoint string, method string, customizationID *string) (bool, string, error) {
	// Get required policies for this endpoint
	requiredPolicies, err := r.GetRequiredPoliciesForEndpoint(ctx, endpoint, method, customizationID)
	if err != nil {
		return false, "", err
	}
	
	// If no required policies, check if it's a common API
	if len(requiredPolicies) == 0 {
		isCommonAPI := r.IsCommonAPIEndpoint(ctx, endpoint, method)
		if isCommonAPI {
			return true, "common_api", nil
		}
		return true, "no_policy_required", nil
	}
	
	// Check if tenant has active bindings for all required policies
	for _, policy := range requiredPolicies {
		var count int64
		query := r.db.WithContext(ctx).
			Model(&models.TenantPolicyBinding{}).
			Where("tenant_id = ? AND policy_template_id = ? AND is_active = true", tenantID, policy.PolicyTemplateID)
		
		// Filter by customization if specified
		if customizationID != nil && policy.AppliesToScope == "CUSTOMIZATION" {
			query = query.Where("customization_id = ?", *customizationID)
		}
		
		err := query.Count(&count).Error
		if err != nil {
			return false, "", err
		}
		
		if count == 0 {
			return false, fmt.Sprintf("missing_policy: %s", policy.PolicyName), nil
		}
	}
	
	return true, "all_policies_bound", nil
}

// GetEndpointCoverage returns coverage information for all endpoints
func (r *EndpointPolicyResolver) GetEndpointCoverage(ctx context.Context) ([]models.EndpointPolicyCoverage, error) {
	var coverage []models.EndpointPolicyCoverage
	
	err := r.db.WithContext(ctx).
		Table("endpoint_policy_coverage").
		Order("endpoint_pattern, priority DESC").
		Find(&coverage).Error
	
	if err != nil {
		r.logger.Error("Failed to get endpoint coverage", zap.Error(err))
		return nil, err
	}
	
	return coverage, nil
}
