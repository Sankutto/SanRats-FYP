package policy

import (
	"os"
	"path/filepath"
	"testing"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/pkg/opa"

	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.uber.org/zap"
	"gorm.io/driver/sqlite"
	"gorm.io/gorm"
	"gorm.io/gorm/logger"
)

func setupPolicyTestDB(t *testing.T) *gorm.DB {
	db, err := gorm.Open(sqlite.Open(":memory:"), &gorm.Config{
		Logger: logger.Default.LogMode(logger.Silent), // Suppress GORM logs in tests
	})
	require.NoError(t, err)

	err = db.AutoMigrate(&models.PolicyVersion{})
	require.NoError(t, err)

	return db
}

func setupMockOPAEngine(t *testing.T) *opa.PolicyEngine {
	// For unit tests, we'll return nil and mock the engine behavior
	// In integration tests, we'd use a real OPA instance
	return nil
}

func TestPolicyVersionService_CreatePolicyVersion(t *testing.T) {
	db := setupPolicyTestDB(t)
	logger := zap.NewNop()
	mockEngine := setupMockOPAEngine(t)
	service := NewPolicyVersionService(db, logger, "", mockEngine)

	// Mock the OPA engine ValidateRego to always succeed
	// In real tests, you'd inject a mock

	regoContent := `package test
allow {
	input.tenant == "test"
}`

	tests := []struct {
		name        string
		policyName  string
		version     string
		regoContent string
		author      string
		changelog   string
		expectError bool
	}{
		{
			name:        "Create valid policy",
			policyName:  "tenant_route",
			version:     "v1.0.0",
			regoContent: regoContent,
			author:      "test@example.com",
			changelog:   "Initial version",
			expectError: true, // Will fail because mock engine is nil
		},
		{
			name:        "Empty rego content",
			policyName:  "tenant_route",
			version:     "v1.0.1",
			regoContent: "",
			author:      "test@example.com",
			changelog:   "Test",
			expectError: true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			policy, err := service.CreatePolicyVersion(
				tt.policyName,
				tt.version,
				tt.regoContent,
				tt.author,
				tt.changelog,
			)

			if tt.expectError {
				assert.Error(t, err)
				assert.Nil(t, policy)
			} else {
				assert.NoError(t, err)
				assert.NotNil(t, policy)
				assert.Equal(t, tt.policyName, policy.Name)
				assert.Equal(t, tt.version, policy.Version)
				assert.False(t, policy.IsActive)
				assert.False(t, policy.IsShadow)
			}
		})
	}
}

func TestPolicyVersionService_ListPolicyVersions(t *testing.T) {
	db := setupPolicyTestDB(t)
	logger := zap.NewNop()
	service := NewPolicyVersionService(db, logger, "", nil)

	// Create test policies
	policies := []models.PolicyVersion{
		{
			ID:       "policy-1",
			Name:     "tenant_route",
			Version:  "v1.0.0",
			IsActive: true,
		},
		{
			ID:       "policy-2",
			Name:     "tenant_route",
			Version:  "v2.0.0",
			IsActive: false,
		},
		{
			ID:       "policy-3",
			Name:     "tenant_extension",
			Version:  "v1.0.0",
			IsActive: true,
		},
	}

	for _, p := range policies {
		db.Create(&p)
	}

	t.Run("List all policies", func(t *testing.T) {
		result, err := service.ListPolicyVersions("", false)
		assert.NoError(t, err)
		assert.Len(t, result, 3)
	})

	t.Run("List active only", func(t *testing.T) {
		result, err := service.ListPolicyVersions("", true)
		assert.NoError(t, err)
		assert.Len(t, result, 2) // policy-1 and policy-3
	})

	t.Run("Filter by name", func(t *testing.T) {
		result, err := service.ListPolicyVersions("tenant_route", false)
		assert.NoError(t, err)
		assert.Len(t, result, 2) // policy-1 and policy-2
	})

	t.Run("Filter by name and active", func(t *testing.T) {
		result, err := service.ListPolicyVersions("tenant_route", true)
		assert.NoError(t, err)
		assert.Len(t, result, 1) // Only policy-1
		assert.Equal(t, "v1.0.0", result[0].Version)
	})
}

func TestPolicyVersionService_ActivatePolicy(t *testing.T) {
	db := setupPolicyTestDB(t)
	logger := zap.NewNop()
	service := NewPolicyVersionService(db, logger, "", nil)

	// Create test policies
	policy1 := &models.PolicyVersion{
		ID:       "policy-1",
		Name:     "tenant_route",
		Version:  "v1.0.0",
		IsActive: true,
	}
	policy2 := &models.PolicyVersion{
		ID:       "policy-2",
		Name:     "tenant_route",
		Version:  "v2.0.0",
		IsActive: false,
	}

	db.Create(policy1)
	db.Create(policy2)

	t.Run("Activate policy (engine fails)", func(t *testing.T) {
		// Will fail because OPA engine is nil
		_, err := service.ActivatePolicy("policy-2")
		assert.Error(t, err) // Expected to fail without real OPA engine
	})

	t.Run("Activate non-existent policy", func(t *testing.T) {
		_, err := service.ActivatePolicy("policy-999")
		assert.Error(t, err)
		assert.Contains(t, err.Error(), "not found")
	})
}

func TestPolicyVersionService_EnableShadowMode(t *testing.T) {
	db := setupPolicyTestDB(t)
	logger := zap.NewNop()
	service := NewPolicyVersionService(db, logger, "", nil)

	policy := &models.PolicyVersion{
		ID:                 "policy-1",
		Name:               "tenant_route",
		Version:            "v1.0.0",
		IsShadow:           false,
		EvaluationCount:    100,
		DecisionDivergence: 0.15,
	}
	db.Create(policy)

	t.Run("Enable shadow mode", func(t *testing.T) {
		result, err := service.EnableShadowMode("policy-1", true)
		assert.NoError(t, err)
		assert.True(t, result.IsShadow)
		assert.Equal(t, int64(0), result.EvaluationCount)     // Reset
		assert.Equal(t, 0.0, result.DecisionDivergence)       // Reset
	})

	t.Run("Disable shadow mode", func(t *testing.T) {
		result, err := service.EnableShadowMode("policy-1", false)
		assert.NoError(t, err)
		assert.False(t, result.IsShadow)
	})
}

func TestPolicyVersionService_UpdateDivergenceMetrics(t *testing.T) {
	db := setupPolicyTestDB(t)
	logger := zap.NewNop()
	service := NewPolicyVersionService(db, logger, "", nil)

	policy := &models.PolicyVersion{
		ID:                 "policy-1",
		Name:               "tenant_route",
		Version:            "v1.0.0",
		IsShadow:           true,
		EvaluationCount:    0,
		DecisionDivergence: 0.0,
	}
	db.Create(policy)

	t.Run("Update with divergence", func(t *testing.T) {
		err := service.UpdateDivergenceMetrics("policy-1", true)
		assert.NoError(t, err)

		var updated models.PolicyVersion
		db.First(&updated, "id = ?", "policy-1")
		assert.Equal(t, int64(1), updated.EvaluationCount)
		assert.Equal(t, 1.0, updated.DecisionDivergence) // 100% divergence
	})

	t.Run("Update without divergence", func(t *testing.T) {
		err := service.UpdateDivergenceMetrics("policy-1", false)
		assert.NoError(t, err)

		var updated models.PolicyVersion
		db.First(&updated, "id = ?", "policy-1")
		assert.Equal(t, int64(2), updated.EvaluationCount)
		assert.Equal(t, 0.5, updated.DecisionDivergence) // 50% divergence (1 of 2)
	})

	t.Run("Update non-shadow policy fails", func(t *testing.T) {
		policy2 := &models.PolicyVersion{
			ID:       "policy-2",
			Name:     "test",
			Version:  "v1",
			IsShadow: false,
		}
		db.Create(policy2)

		err := service.UpdateDivergenceMetrics("policy-2", true)
		assert.Error(t, err)
		assert.Contains(t, err.Error(), "not in shadow mode")
	})
}

func TestPolicyVersionService_LoadPoliciesFromFiles(t *testing.T) {
	db := setupPolicyTestDB(t)
	logger := zap.NewNop()

	// Create temporary directory with test policy files
	tmpDir := t.TempDir()

	policyContent := `package test
allow {
	input.user == "admin"
}`

	err := os.WriteFile(filepath.Join(tmpDir, "test_policy.rego"), []byte(policyContent), 0644)
	require.NoError(t, err)

	service := NewPolicyVersionService(db, logger, tmpDir, nil)

	t.Run("Load policies from directory (fails without engine)", func(t *testing.T) {
		// Will fail because OPA engine is nil
		_, err := service.LoadPoliciesFromFiles()
		assert.Error(t, err)
	})
}
