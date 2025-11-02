package opa

import (
	"bytes"
	"context"
	"testing"

	"github.com/open-policy-agent/opa/v1/sdk"
)

// createTestOPA creates a minimal OPA instance for testing without file bundles
func createTestOPA(t *testing.T) *sdk.OPA {
	// Simple inline policy for testing
	config := `
bundles:
  test:
    resource: ""
`

	opts := sdk.Options{
		ID:           "test-opa",
		Config:       bytes.NewReader([]byte(config)),
		V1Compatible: true,
	}

	// Create OPA instance without waiting for bundle
	ready := make(chan struct{})
	opts.Ready = ready

	opa, err := sdk.New(context.Background(), opts)
	if err != nil {
		t.Fatalf("Failed to create OPA: %v", err)
	}

	// Don't wait for ready - we'll skip bundle loading
	return opa
}

func TestPolicyEngine_Creation(t *testing.T) {
	t.Skip("Skipping OPA bundle-based tests - bundles require HTTP server")
	
	// Basic struct validation test
	engine := &PolicyEngine{
		opa: nil, // We can't create a real OPA without bundle server
	}

	if engine == nil {
		t.Fatal("Expected policy engine struct to be created")
	}
}

func TestPolicyInput_Structure(t *testing.T) {
	// Test PolicyInput structure
	input := &PolicyInput{
		TenantID:   "test-tenant",
		Path:       "/api/test",
		Method:     "GET",
		Action:     "access_route",
		Resource:   "/api/test",
		Extensions: []string{"circuit_breaker", "rate_limiting"},
		Metadata: map[string]interface{}{
			"tier": "pro",
		},
	}

	if input.TenantID != "test-tenant" {
		t.Errorf("Expected tenant_id to be 'test-tenant', got %s", input.TenantID)
	}

	if len(input.Extensions) != 2 {
		t.Errorf("Expected 2 extensions, got %d", len(input.Extensions))
	}

	if input.Metadata["tier"] != "pro" {
		t.Error("Expected metadata tier to be 'pro'")
	}
}

func TestPolicyResult_Structure(t *testing.T) {
	// Test PolicyResult structure
	result := &PolicyResult{
		Allowed:    true,
		Reason:     "Test policy allows access",
		Extensions: []string{"circuit_breaker"},
		Metadata: map[string]interface{}{
			"tier": "enterprise",
		},
	}

	if !result.Allowed {
		t.Error("Expected allowed to be true")
	}

	if result.Reason == "" {
		t.Error("Expected reason to be set")
	}

	if len(result.Extensions) != 1 {
		t.Errorf("Expected 1 extension, got %d", len(result.Extensions))
	}
}

func TestPolicyConfig_Structure(t *testing.T) {
	// Test PolicyConfig structure
	config := PolicyConfig{
		BundlePath:    "./policies",
		BundleName:    "sanrats",
		DecisionPath:  "tenant/allow",
		ConsoleLogger: false,
	}

	if config.BundlePath != "./policies" {
		t.Errorf("Expected bundle path './policies', got %s", config.BundlePath)
	}

	if config.BundleName != "sanrats" {
		t.Errorf("Expected bundle name 'sanrats', got %s", config.BundleName)
	}

	if config.DecisionPath != "tenant/allow" {
		t.Errorf("Expected decision path 'tenant/allow', got %s", config.DecisionPath)
	}
}

func TestPolicyEngine_MethodSignatures(t *testing.T) {
	// Test that methods have correct signatures (compile-time check)
	var engine *PolicyEngine
	
	// These should compile without errors
	_ = func() (*PolicyResult, error) {
		return engine.Evaluate(context.Background(), "test/allow", &PolicyInput{})
	}
	
	_ = func() (bool, error) {
		return engine.CheckTenantExtension(context.Background(), "tenant-id", "extension")
	}
	
	_ = func() (bool, error) {
		return engine.CheckRouteAccess(context.Background(), "tenant-id", "/path", "GET")
	}
	
	_ = func() ([]string, error) {
		return engine.GetTenantExtensions(context.Background(), "tenant-id")
	}
	
	_ = func() {
		engine.Close()
	}
}

// Integration test marker - these require a full setup
func TestPolicyEngine_Integration(t *testing.T) {
	t.Skip("Integration tests require policy bundle setup - run manually with policy files")
	
	// This test would run with actual policy files:
	// config := PolicyConfig{
	//     BundlePath:    "../../policies",
	//     BundleName:    "sanrats",
	//     DecisionPath:  "tenant/extension/allow",
	//     ConsoleLogger: false,
	// }
	// 
	// engine, err := NewPolicyEngine(config)
	// if err != nil {
	//     t.Fatalf("Failed to create engine: %v", err)
	// }
	// defer engine.Close()
}
