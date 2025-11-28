package registry

import (
	"context"
	"encoding/json"
	"fmt"

	"github.com/getkin/kin-openapi/openapi3"
	"github.com/oasdiff/oasdiff/diff"
	"go.uber.org/zap"
)

// ChangeType represents the type of schema change
type ChangeType string

const (
	ChangeTypeBreaking    ChangeType = "BREAKING"
	ChangeTypeNonBreaking ChangeType = "NON_BREAKING"
)

// SchemaChange represents a detected change between schema versions
type SchemaChange struct {
	Type     ChangeType `json:"type"`
	Category string     `json:"category"`
	Path     string     `json:"path"`
	Severity string     `json:"severity,omitempty"`
	Message  string     `json:"message"`
	OldValue string     `json:"old_value,omitempty"`
	NewValue string     `json:"new_value,omitempty"`
}

// BreakingChangeDetector detects breaking changes between schema versions
type BreakingChangeDetector struct {
	registry   *SchemaRegistry
	ruleEngine RuleEngine // Interface for policy-based evaluation
	logger     *zap.Logger
}

// RuleEngine interface for policy-based breaking change detection
type RuleEngine interface {
	EvaluateChange(ctx context.Context, evalCtx interface{}) (interface{}, error)
	SaveViolations(ctx context.Context, schemaVersionID string, violations interface{}) error
}

// NewBreakingChangeDetector creates a new breaking change detector
func NewBreakingChangeDetector(registry *SchemaRegistry, ruleEngine RuleEngine, logger *zap.Logger) *BreakingChangeDetector {
	return &BreakingChangeDetector{
		registry:   registry,
		ruleEngine: ruleEngine,
		logger:     logger,
	}
}

// GetRegistry returns the schema registry
func (d *BreakingChangeDetector) GetRegistry() *SchemaRegistry {
	return d.registry
}

// DetectChangesWithPolicy compares schemas and evaluates against policy rules
func (d *BreakingChangeDetector) DetectChangesWithPolicy(ctx context.Context, serviceName, oldVersion, newVersion string, oldSpec, newSpec map[string]interface{}, tenantID *string) ([]SchemaChange, interface{}, error) {
	// First detect structural changes
	changes, err := d.DetectChanges(ctx, oldSpec, newSpec)
	if err != nil {
		return nil, nil, err
	}

	// If rule engine is configured, evaluate each change against policies
	if d.ruleEngine != nil {
		for range changes {
			// Create evaluation context (implement based on your RuleEngine interface)
			// evalCtx := &policy.EvaluationContext{...}
			// result, err := d.ruleEngine.EvaluateChange(ctx, evalCtx)
			// ... handle policy evaluation results
		}
	}

	return changes, nil, nil
}

// DetectChanges compares two schemas and returns all changes
func (d *BreakingChangeDetector) DetectChanges(ctx context.Context, oldSpec, newSpec map[string]interface{}) ([]SchemaChange, error) {
	// Convert specs to OpenAPI documents
	oldDoc, err := d.specToDoc(oldSpec)
	if err != nil {
		return nil, fmt.Errorf("failed to load old spec: %w", err)
	}
	
	newDoc, err := d.specToDoc(newSpec)
	if err != nil {
		return nil, fmt.Errorf("failed to load new spec: %w", err)
	}
	
	// Get diff configuration
	diffConfig := diff.NewConfig()
	
	// Calculate the diff
	diffResult, err := diff.Get(diffConfig, oldDoc, newDoc)
	if err != nil {
		return nil, fmt.Errorf("failed to calculate diff: %w", err)
	}
	
	changes := make([]SchemaChange, 0)
	
	// Check for structural changes
	if diffResult.PathsDiff != nil {
		deletedCount := len(diffResult.PathsDiff.Deleted)
		addedCount := len(diffResult.PathsDiff.Added)
		modifiedCount := len(diffResult.PathsDiff.Modified)
		
		if deletedCount > 0 {
			changes = append(changes, SchemaChange{
				Type:     ChangeTypeBreaking,
				Category: "endpoints_removed",
				Path:     "/",
				Severity: "HIGH",
				Message:  fmt.Sprintf("%d endpoint(s) removed", deletedCount),
			})
		}
		
		if addedCount > 0 {
			changes = append(changes, SchemaChange{
				Type:     ChangeTypeNonBreaking,
				Category: "endpoints_added",
				Path:     "/",
				Message:  fmt.Sprintf("%d endpoint(s) added", addedCount),
			})
		}
		
		if modifiedCount > 0 {
			changes = append(changes, SchemaChange{
				Type:     ChangeTypeBreaking,
				Category: "endpoints_modified",
				Path:     "/",
				Severity: "MEDIUM",
				Message:  fmt.Sprintf("%d endpoint(s) modified - review required", modifiedCount),
			})
		}
	}
	
	d.logger.Info("Schema changes detected",
		zap.Int("total", len(changes)))
	
	return changes, nil
}

// HasBreakingChanges checks if there are any breaking changes
func (d *BreakingChangeDetector) HasBreakingChanges(changes []SchemaChange) bool {
	for _, change := range changes {
		if change.Type == ChangeTypeBreaking {
			return true
		}
	}
	return false
}

// CompareVersions compares two schema versions from the registry
func (d *BreakingChangeDetector) CompareVersions(ctx context.Context, serviceName, oldVersion, newVersion string) ([]SchemaChange, error) {
	// Get old schema
	oldSchema, err := d.registry.GetSchema(ctx, serviceName, oldVersion)
	if err != nil {
		return nil, fmt.Errorf("failed to get old schema: %w", err)
	}
	
	// Get new schema
	newSchema, err := d.registry.GetSchema(ctx, serviceName, newVersion)
	if err != nil {
		return nil, fmt.Errorf("failed to get new schema: %w", err)
	}
	
	return d.DetectChanges(ctx, oldSchema.OpenAPISpec, newSchema.OpenAPISpec)
}

// GenerateRecommendations generates recommendations based on detected changes
func (d *BreakingChangeDetector) GenerateRecommendations(changes []SchemaChange, currentVersion string) []string {
	recommendations := make([]string, 0)
	
	if !d.HasBreakingChanges(changes) {
		recommendations = append(recommendations, fmt.Sprintf("No breaking changes detected. Safe to deploy as minor version update (e.g., %s)", d.suggestMinorVersion(currentVersion)))
		return recommendations
	}
	
	// Count breaking changes by category
	categoryCount := make(map[string]int)
	for _, change := range changes {
		if change.Type == ChangeTypeBreaking {
			categoryCount[change.Category]++
		}
	}
	
	recommendations = append(recommendations, fmt.Sprintf("Breaking changes detected. Increment major version to %s", d.suggestMajorVersion(currentVersion)))
	
	for category, count := range categoryCount {
		recommendations = append(recommendations, fmt.Sprintf("- %d %s change(s) detected", count, category))
	}
	
	recommendations = append(recommendations, "Consider:")
	recommendations = append(recommendations, "  - Maintaining backward compatibility by making fields optional")
	recommendations = append(recommendations, "  - Using API versioning (e.g., /v2/endpoint)")
	recommendations = append(recommendations, "  - Providing migration guide for consumers")
	
	return recommendations
}

// specToDoc converts a spec map to OpenAPI document
func (d *BreakingChangeDetector) specToDoc(spec map[string]interface{}) (*openapi3.T, error) {
	specBytes, err := json.Marshal(spec)
	if err != nil {
		return nil, err
	}
	
	loader := openapi3.NewLoader()
	return loader.LoadFromData(specBytes)
}

// categorizeChange categorizes a change based on its ID
func (d *BreakingChangeDetector) categorizeChange(id string) string {
	// Map oasdiff change IDs to human-readable categories
	categoryMap := map[string]string{
		"request-property-removed":         "field_removed",
		"response-property-removed":        "field_removed",
		"request-property-type-changed":    "type_changed",
		"response-property-type-changed":   "type_changed",
		"api-path-removed":                 "endpoint_removed",
		"api-operation-removed":            "operation_removed",
		"request-property-became-required": "field_required",
		"response-property-became-optional": "field_optional",
	}
	
	if category, exists := categoryMap[id]; exists {
		return category
	}
	
	return id
}

// getSeverity maps oasdiff level to severity
func (d *BreakingChangeDetector) getSeverity(level int) string {
	switch level {
	case 3:
		return "HIGH"
	case 2:
		return "MEDIUM"
	case 1:
		return "LOW"
	default:
		return "INFO"
	}
}

// extractNonBreakingChanges extracts non-breaking changes from diff result
func (d *BreakingChangeDetector) extractNonBreakingChanges(diffResult *diff.Diff) []SchemaChange {
	changes := make([]SchemaChange, 0)
	
	// Check for added endpoints
	if diffResult.PathsDiff != nil && diffResult.PathsDiff.Added != nil {
		for range diffResult.PathsDiff.Added {
			changes = append(changes, SchemaChange{
				Type:     ChangeTypeNonBreaking,
				Category: "endpoint_added",
				Path:     "/",
				Message:  "New endpoint added",
			})
		}
	}
	
	return changes
}

// suggestMajorVersion suggests the next major version
func (d *BreakingChangeDetector) suggestMajorVersion(current string) string {
	// Simple implementation - can be enhanced with proper semver parsing
	return "v" + current + "+1.0.0"
}

// suggestMinorVersion suggests the next minor version
func (d *BreakingChangeDetector) suggestMinorVersion(current string) string {
	// Simple implementation - can be enhanced with proper semver parsing
	return "v" + current + "+0.1.0"
}
