package opa

import (
	"bytes"
	"context"
	"fmt"

	"sanrats-middleware/pkg/logger"

	"github.com/open-policy-agent/opa/v1/sdk"
)

// PolicyEngine wraps OPA SDK for policy evaluation
type PolicyEngine struct {
	opa *sdk.OPA
}

// PolicyConfig holds OPA configuration
type PolicyConfig struct {
	BundlePath    string // Path to policy bundle directory or URL
	BundleName    string // Name of the policy bundle
	DecisionPath  string // Path to the decision in OPA (e.g., "authz/allow")
	ConsoleLogger bool   // Enable console logging for debugging
}

// NewPolicyEngine creates a new OPA policy engine
func NewPolicyEngine(config PolicyConfig) (*PolicyEngine, error) {
	ctx := context.Background()

	// Prepare OPA configuration as YAML
	configYAML := fmt.Sprintf(`
services:
  local:
    url: file://%s

bundles:
  %s:
    service: local
    resource: /

decision_logs:
  console: %t
`, config.BundlePath, config.BundleName, config.ConsoleLogger)

	// Configure OPA SDK
	opaConfig := sdk.Options{
		ID:           "sanrats-middleware-opa",
		Config:       bytes.NewReader([]byte(configYAML)),
		V1Compatible: true, // Use Rego v1 syntax
	}

	// Create OPA instance
	opa, err := sdk.New(ctx, opaConfig)
	if err != nil {
		return nil, fmt.Errorf("failed to create OPA instance: %w", err)
	}

	logger.Info("OPA policy engine initialized",
		"bundle_path", config.BundlePath,
		"bundle_name", config.BundleName,
		"decision_path", config.DecisionPath,
	)

	return &PolicyEngine{
		opa: opa,
	}, nil
}

// PolicyInput represents input data for policy evaluation
type PolicyInput struct {
	TenantID   string                 `json:"tenant_id"`
	Path       string                 `json:"path"`
	Method     string                 `json:"method"`
	Action     string                 `json:"action"`
	Resource   string                 `json:"resource"`
	User       map[string]interface{} `json:"user,omitempty"`
	Extensions []string               `json:"extensions,omitempty"`
	Metadata   map[string]interface{} `json:"metadata,omitempty"`
}

// PolicyResult represents the result of policy evaluation
type PolicyResult struct {
	Allowed    bool                   `json:"allowed"`
	Reason     string                 `json:"reason,omitempty"`
	Extensions []string               `json:"extensions,omitempty"`
	Metadata   map[string]interface{} `json:"metadata,omitempty"`
}

// Evaluate evaluates a policy decision
func (pe *PolicyEngine) Evaluate(ctx context.Context, decisionPath string, input *PolicyInput) (*PolicyResult, error) {
	// Prepare input for OPA
	inputMap := map[string]interface{}{
		"input": input,
	}

	// Make decision
	decision, err := pe.opa.Decision(ctx, sdk.DecisionOptions{
		Path:  decisionPath,
		Input: inputMap,
	})
	if err != nil {
		return nil, fmt.Errorf("policy evaluation failed: %w", err)
	}

	// Parse result
	result := &PolicyResult{
		Allowed: false,
	}

	// Extract decision result
	if decision.Result != nil {
		switch v := decision.Result.(type) {
		case bool:
			result.Allowed = v
		case map[string]interface{}:
			// Handle structured response
			if allowed, ok := v["allowed"].(bool); ok {
				result.Allowed = allowed
			}
			if reason, ok := v["reason"].(string); ok {
				result.Reason = reason
			}
			if extensions, ok := v["extensions"].([]interface{}); ok {
				result.Extensions = make([]string, len(extensions))
				for i, ext := range extensions {
					if extStr, ok := ext.(string); ok {
						result.Extensions[i] = extStr
					}
				}
			}
			if metadata, ok := v["metadata"].(map[string]interface{}); ok {
				result.Metadata = metadata
			}
		}
	}

	logger.Debug("Policy evaluated",
		"decision_path", decisionPath,
		"tenant_id", input.TenantID,
		"allowed", result.Allowed,
		"reason", result.Reason,
	)

	return result, nil
}

// CheckTenantExtension checks if a tenant has access to specific extension
func (pe *PolicyEngine) CheckTenantExtension(ctx context.Context, tenantID string, extension string) (bool, error) {
	input := &PolicyInput{
		TenantID:   tenantID,
		Action:     "use_extension",
		Resource:   extension,
		Extensions: []string{extension},
	}

	result, err := pe.Evaluate(ctx, "tenant/extension/allow", input)
	if err != nil {
		return false, err
	}

	return result.Allowed, nil
}

// CheckRouteAccess checks if a tenant has access to a specific route
func (pe *PolicyEngine) CheckRouteAccess(ctx context.Context, tenantID, path, method string) (bool, error) {
	input := &PolicyInput{
		TenantID: tenantID,
		Path:     path,
		Method:   method,
		Action:   "access_route",
		Resource: path,
	}

	result, err := pe.Evaluate(ctx, "tenant/route/allow", input)
	if err != nil {
		return false, err
	}

	return result.Allowed, nil
}

// GetTenantExtensions retrieves allowed extensions for a tenant
func (pe *PolicyEngine) GetTenantExtensions(ctx context.Context, tenantID string) ([]string, error) {
	input := &PolicyInput{
		TenantID: tenantID,
		Action:   "list_extensions",
	}

	result, err := pe.Evaluate(ctx, "tenant/extensions", input)
	if err != nil {
		return nil, err
	}

	return result.Extensions, nil
}

// Close stops the OPA instance
func (pe *PolicyEngine) Close() {
	pe.opa.Stop(context.Background())
	logger.Info("OPA policy engine stopped")
}
