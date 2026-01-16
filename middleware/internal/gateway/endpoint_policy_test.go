package gateway

import (
	"context"
	"encoding/json"
	"fmt"
	"net/http"
	"net/http/httptest"
	"os"
	"strings"
	"testing"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/internal/policy"
	"sanrats-middleware/pkg/opa"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.uber.org/zap"
	"gorm.io/driver/postgres"
	"gorm.io/driver/sqlite"
	"gorm.io/gorm"
	"gorm.io/gorm/logger"
)

func setupEndpointPolicyTestDB(t *testing.T) *gorm.DB {
	// Try to use PostgreSQL from environment (Docker/CI)
	dbURL := os.Getenv("DATABASE_URL")
	if dbURL == "" {
		dbURL = os.Getenv("TEST_DATABASE_URL")
	}

	var db *gorm.DB
	var err error

	if dbURL != "" {
		// Use PostgreSQL from Docker
		db, err = gorm.Open(postgres.Open(dbURL), &gorm.Config{
			Logger: logger.Default.LogMode(logger.Silent),
		})
		if err != nil {
			t.Skipf("PostgreSQL not available: %v. Set DATABASE_URL to run these tests.", err)
		}
	} else {
		// Skip if running in short mode without database
		if testing.Short() {
			t.Skip("Skipping database test in short mode. Use Docker or set DATABASE_URL to run these tests.")
		}

		// Fallback to SQLite for local testing (may have compatibility issues)
		db, err = gorm.Open(sqlite.Open("file::memory:?cache=shared"), &gorm.Config{
			Logger:                                   logger.Default.LogMode(logger.Silent),
			DisableForeignKeyConstraintWhenMigrating: true,
		})
		if err != nil {
			t.Skipf("Cannot create test database: %v", err)
		}
	}

	// Create a unique schema for PostgreSQL or use main for SQLite
	testSchema := fmt.Sprintf("test_%s", strings.ReplaceAll(uuid.New().String(), "-", "_"))
	
	if dbURL != "" {
		// Create schema for PostgreSQL
		db.Exec(fmt.Sprintf("CREATE SCHEMA IF NOT EXISTS %s", testSchema))
		db.Exec(fmt.Sprintf("SET search_path TO %s", testSchema))
	}

	// Migrate all required tables
	err = db.AutoMigrate(
		&models.Tenant{},
		&models.PolicyTemplate{},
		&models.EndpointPolicyMapping{},
		&models.TenantPolicyBinding{},
		&models.CustomizationVersionBinding{},
		&models.CustomizationRoute{},
		&models.PolicyVersion{},
	)
	require.NoError(t, err)

	// Cleanup function
	t.Cleanup(func() {
		if dbURL != "" {
			// Drop schema after test
			db.Exec(fmt.Sprintf("DROP SCHEMA IF EXISTS %s CASCADE", testSchema))
		}
	})

	return db
}

func TestEndpointPolicyHandler_CreateMapping(t *testing.T) {
	db := setupEndpointPolicyTestDB(t)
	logger := zap.NewNop()
	handler := NewEndpointPolicyHandler(db, logger)

	// Create test policy template
	policyTemplateID := uuid.New().String()
	policyTemplate := models.PolicyTemplate{
		ID:          policyTemplateID,
		Name:        "Test Access Policy",
		Category:    "ACCESS_CONTROL",
		Description: "Test policy",
		IsActive:    true,
	}
	require.NoError(t, db.Create(&policyTemplate).Error)

	tests := []struct {
		name           string
		requestBody    string
		expectedStatus int
		validateFunc   func(t *testing.T, response map[string]interface{})
	}{
		{
			name: "Create valid endpoint policy mapping",
			requestBody: `{
				"endpoint_pattern": "/api/v1/users",
				"http_method": "GET",
				"policy_template_id": "` + policyTemplateID + `",
				"applies_to_scope": "ALL",
				"is_required": true,
				"priority": 100,
				"description": "User endpoints require access control"
			}`,
			expectedStatus: http.StatusCreated,
			validateFunc: func(t *testing.T, response map[string]interface{}) {
				assert.Equal(t, "/api/v1/users", response["endpoint_pattern"])
				assert.Equal(t, "GET", response["http_method"])
				assert.True(t, response["is_required"].(bool))
				assert.NotEmpty(t, response["id"])
			},
		},
		{
			name: "Create with invalid policy template ID",
			requestBody: `{
				"endpoint_pattern": "/api/v1/admin",
				"http_method": "POST",
				"policy_template_id": "00000000-0000-0000-0000-000000000000",
				"applies_to_scope": "ALL",
				"is_required": true
			}`,
			expectedStatus: http.StatusBadRequest,
			validateFunc: func(t *testing.T, response map[string]interface{}) {
				assert.Contains(t, response["error"], "invalid_policy_template")
			},
		},
		{
			name: "Create customization-scoped without customization_id",
			requestBody: `{
				"endpoint_pattern": "/api/v1/analytics",
				"http_method": "GET",
				"policy_template_id": "` + policyTemplateID + `",
				"applies_to_scope": "CUSTOMIZATION",
				"is_required": true
			}`,
			expectedStatus: http.StatusBadRequest,
			validateFunc: func(t *testing.T, response map[string]interface{}) {
				assert.Contains(t, response["error"], "missing_customization_id")
			},
		},
		{
			name: "Create common API endpoint (allow without policy)",
			requestBody: `{
				"endpoint_pattern": "/api/v1/health",
				"http_method": "GET",
				"policy_template_id": "` + policyTemplateID + `",
				"applies_to_scope": "ALL",
				"is_required": false,
				"allow_without_policy": true,
				"priority": 50
			}`,
			expectedStatus: http.StatusCreated,
			validateFunc: func(t *testing.T, response map[string]interface{}) {
				assert.True(t, response["allow_without_policy"].(bool))
				assert.False(t, response["is_required"].(bool))
			},
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			gin.SetMode(gin.TestMode)
			w := httptest.NewRecorder()
			c, _ := gin.CreateTestContext(w)

			req := httptest.NewRequest("POST", "/admin/endpoint-policies", strings.NewReader(tt.requestBody))
			req.Header.Set("Content-Type", "application/json")
			c.Request = req

			handler.CreateEndpointPolicyMapping(c)

			assert.Equal(t, tt.expectedStatus, w.Code)

			if tt.validateFunc != nil {
				var response map[string]interface{}
				err := json.Unmarshal(w.Body.Bytes(), &response)
				require.NoError(t, err)
				tt.validateFunc(t, response)
			}
		})
	}
}

func TestEndpointPolicyHandler_ResolveEndpointPolicies(t *testing.T) {
	db := setupEndpointPolicyTestDB(t)
	logger := zap.NewNop()
	handler := NewEndpointPolicyHandler(db, logger)

	// Setup test data
	policyTemplateID := uuid.New().String()
	policyTemplate := models.PolicyTemplate{
		ID:          policyTemplateID,
		Name:        "Analytics Access Policy",
		Category:    "ACCESS_CONTROL",
		Description: "Analytics policy",
		IsActive:    true,
	}
	require.NoError(t, db.Create(&policyTemplate).Error)

	policyTemplateUUID, _ := uuid.Parse(policyTemplateID)

	// Create endpoint policy mappings
	mappings := []models.EndpointPolicyMapping{
		{
			ID:               uuid.New(),
			EndpointPattern:  "/api/v1/analytics/reports",
			HTTPMethod:       "GET",
			PolicyTemplateID: policyTemplateUUID,
			AppliesToScope:   "CUSTOMIZATION",
			CustomizationID:  stringPtr("analytics-v2"),
			IsRequired:       true,
			Priority:         100,
			IsActive:         true,
		},
		{
			ID:                 uuid.New(),
			EndpointPattern:    "/api/v1/health",
			HTTPMethod:         "GET",
			PolicyTemplateID:   policyTemplateUUID,
			AppliesToScope:     "ALL",
			IsRequired:         false,
			AllowWithoutPolicy: true,
			Priority:           50,
			IsActive:           true,
		},
		{
			ID:               uuid.New(),
			EndpointPattern:  "/api/v1/users",
			HTTPMethod:       "*",
			PolicyTemplateID: policyTemplateUUID,
			AppliesToScope:   "ALL",
			IsRequired:       true,
			Priority:         90,
			IsActive:         true,
		},
	}

	for _, m := range mappings {
		require.NoError(t, db.Create(&m).Error)
	}

	tests := []struct {
		name                 string
		endpoint             string
		method               string
		customizationID      string
		expectedPolicyCount  int
		expectedAllowWithout bool
	}{
		{
			name:                 "Resolve analytics endpoint with customization",
			endpoint:             "/api/v1/analytics/reports",
			method:               "GET",
			customizationID:      "analytics-v2",
			expectedPolicyCount:  1,
			expectedAllowWithout: false,
		},
		{
			name:                 "Resolve health endpoint (common API)",
			endpoint:             "/api/v1/health",
			method:               "GET",
			customizationID:      "",
			expectedPolicyCount:  1,
			expectedAllowWithout: true,
		},
		{
			name:                 "Resolve users endpoint with wildcard method",
			endpoint:             "/api/v1/users",
			method:               "GET",
			customizationID:      "",
			expectedPolicyCount:  1,
			expectedAllowWithout: false,
		},
		{
			name:                 "Resolve non-existent endpoint",
			endpoint:             "/api/v1/nonexistent",
			method:               "GET",
			customizationID:      "",
			expectedPolicyCount:  0,
			expectedAllowWithout: false,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			gin.SetMode(gin.TestMode)
			w := httptest.NewRecorder()
			c, _ := gin.CreateTestContext(w)

			url := "/admin/endpoint-policies/resolve?endpoint=" + tt.endpoint + "&method=" + tt.method
			if tt.customizationID != "" {
				url += "&customization_id=" + tt.customizationID
			}

			req := httptest.NewRequest("GET", url, nil)
			c.Request = req

			handler.GetEndpointPoliciesForRequest(c)

			assert.Equal(t, http.StatusOK, w.Code)

			var response map[string]interface{}
			err := json.Unmarshal(w.Body.Bytes(), &response)
			require.NoError(t, err)

			assert.Equal(t, tt.endpoint, response["endpoint"])
			assert.Equal(t, tt.method, response["method"])

			policies := response["policies"].([]interface{})
			assert.Equal(t, tt.expectedPolicyCount, len(policies))
			assert.Equal(t, tt.expectedAllowWithout, response["allow_without_policy"])
		})
	}
}

func TestEndpointPolicyResolver_Integration(t *testing.T) {
	db := setupEndpointPolicyTestDB(t)
	logger := zap.NewNop()
	resolver := policy.NewEndpointPolicyResolver(db, logger)

	// Setup test data
	policyTemplateID := uuid.New().String()
	policyTemplate := models.PolicyTemplate{
		ID:       policyTemplateID,
		Name:     "Test Policy",
		Category: "ACCESS_CONTROL",
		IsActive: true,
	}
	require.NoError(t, db.Create(&policyTemplate).Error)

	policyTemplateUUID, _ := uuid.Parse(policyTemplateID)

	mapping := models.EndpointPolicyMapping{
		ID:               uuid.New(),
		EndpointPattern:  "/api/v1/analytics/reports",
		HTTPMethod:       "GET",
		PolicyTemplateID: policyTemplateUUID,
		AppliesToScope:   "CUSTOMIZATION",
		CustomizationID:  stringPtr("analytics-v2"),
		IsRequired:       true,
		Priority:         100,
		IsActive:         true,
	}
	require.NoError(t, db.Create(&mapping).Error)

	tests := []struct {
		name            string
		endpoint        string
		method          string
		customizationID *string
		expectPolicies  bool
		expectCommonAPI bool
	}{
		{
			name:            "Resolve with matching customization",
			endpoint:        "/api/v1/analytics/reports",
			method:          "GET",
			customizationID: stringPtr("analytics-v2"),
			expectPolicies:  true,
			expectCommonAPI: false,
		},
		{
			name:            "Resolve without customization (should not match)",
			endpoint:        "/api/v1/analytics/reports",
			method:          "GET",
			customizationID: nil,
			expectPolicies:  false,
			expectCommonAPI: false,
		},
		{
			name:            "Resolve wrong customization",
			endpoint:        "/api/v1/analytics/reports",
			method:          "GET",
			customizationID: stringPtr("wrong-customization"),
			expectPolicies:  false,
			expectCommonAPI: false,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			ctx := context.Background()
			policies, isCommonAPI, err := resolver.ResolveEndpointPolicies(ctx, tt.endpoint, tt.method, tt.customizationID)

			require.NoError(t, err)
			assert.Equal(t, tt.expectCommonAPI, isCommonAPI)

			if tt.expectPolicies {
				assert.Greater(t, len(policies), 0, "Expected to find policies")
			} else {
				assert.Equal(t, 0, len(policies), "Expected no policies")
			}
		})
	}
}

func TestPolicyResolver_EndpointBasedFiltering(t *testing.T) {
	db := setupEndpointPolicyTestDB(t)
	logger := zap.NewNop()

	// Create mock OPA engine
	opaEngine := &opa.PolicyEngine{}
	policyResolver := policy.NewPolicyResolver(db, logger, opaEngine)

	// Setup test tenant
	tenant := models.Tenant{
		ID:        uuid.New(),
		Name:      "Test Tenant",
		Subdomain: "testorg",
		Status:    "ACTIVE",
	}
	require.NoError(t, db.Create(&tenant).Error)

	// Setup policy template
	policyTemplateID := uuid.New().String()
	policyTemplate := models.PolicyTemplate{
		ID:              policyTemplateID,
		Name:            "Analytics Policy",
		Category:        "ACCESS_CONTROL",
		TemplateContent: "package test\ndefault allow := true",
		IsActive:        true,
	}
	require.NoError(t, db.Create(&policyTemplate).Error)

	// Create policy version (generated policy)
	policyVersionID := uuid.New().String()
	policyVersion := models.PolicyVersion{
		ID:          policyVersionID,
		Name:        "Analytics Policy v1",
		Version:     "v1.0.0",
		RegoContent: "package test\ndefault allow := true",
		IsActive:    true,
	}
	require.NoError(t, db.Create(&policyVersion).Error)

	// Setup tenant policy binding
	binding := models.TenantPolicyBinding{
		ID:                uuid.New().String(),
		TenantID:          tenant.ID.String(),
		PolicyTemplateID:  policyTemplateID,
		GeneratedPolicyID: &policyVersionID,
		IsDefault:         true,
		IsActive:          true,
		Priority:          100,
	}
	require.NoError(t, db.Create(&binding).Error)

	policyTemplateUUID, _ := uuid.Parse(policyTemplateID)

	// Setup endpoint policy mapping
	endpointMapping := models.EndpointPolicyMapping{
		ID:               uuid.New(),
		EndpointPattern:  "/api/v1/analytics/reports",
		HTTPMethod:       "GET",
		PolicyTemplateID: policyTemplateUUID,
		AppliesToScope:   "ALL",
		IsRequired:       true,
		Priority:         100,
		IsActive:         true,
	}
	require.NoError(t, db.Create(&endpointMapping).Error)

	tests := []struct {
		name                   string
		endpoint               string
		method                 string
		expectPoliciesFiltered bool
	}{
		{
			name:                   "Endpoint with policy requirement",
			endpoint:               "/api/v1/analytics/reports",
			method:                 "GET",
			expectPoliciesFiltered: true,
		},
		{
			name:                   "Endpoint without policy requirement",
			endpoint:               "/api/v1/health",
			method:                 "GET",
			expectPoliciesFiltered: false,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			resCtx := &policy.ResolutionContext{
				TenantID:      tenant.ID.String(),
				RequestPath:   tt.endpoint,
				RequestMethod: tt.method,
			}

			result, err := policyResolver.ResolvePolicies(context.Background(), resCtx)
			require.NoError(t, err)
			require.NotNil(t, result)

			if tt.expectPoliciesFiltered {
				// Should have policies when endpoint has requirements
				assert.Greater(t, len(result.Policies), 0, "Expected policies to be resolved")
			}
			// Note: When no endpoint requirements, may still have default policies
		})
	}
}

func TestDefaultPolicyEnforcement_CommonAPI(t *testing.T) {
	db := setupEndpointPolicyTestDB(t)

	// Setup policy template
	policyTemplateID := uuid.New().String()
	policyTemplate := models.PolicyTemplate{
		ID:       policyTemplateID,
		Name:     "Health Check Policy",
		Category: "ACCESS_CONTROL",
		IsActive: true,
	}
	require.NoError(t, db.Create(&policyTemplate).Error)

	policyTemplateUUID, _ := uuid.Parse(policyTemplateID)

	// Create common API endpoint (allow without policy)
	commonAPIMapping := models.EndpointPolicyMapping{
		ID:                 uuid.New(),
		EndpointPattern:    "/api/v1/health",
		HTTPMethod:         "GET",
		PolicyTemplateID:   policyTemplateUUID,
		AppliesToScope:     "ALL",
		IsRequired:         false,
		AllowWithoutPolicy: true,
		Priority:           50,
		IsActive:           true,
	}
	require.NoError(t, db.Create(&commonAPIMapping).Error)

	tests := []struct {
		name            string
		endpoint        string
		method          string
		expectCommonAPI bool
	}{
		{
			name:            "Health endpoint is common API",
			endpoint:        "/api/v1/health",
			method:          "GET",
			expectCommonAPI: true,
		},
		{
			name:            "Regular endpoint is not common API",
			endpoint:        "/api/v1/users",
			method:          "GET",
			expectCommonAPI: false,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			var allowWithoutPolicy bool
			err := db.Model(&models.EndpointPolicyMapping{}).
				Select("COALESCE(MAX(allow_without_policy), false)").
				Where("(endpoint_pattern = ? OR endpoint_pattern = '*') AND (http_method = ? OR http_method = '*') AND is_active = true",
					tt.endpoint, tt.method).
				Scan(&allowWithoutPolicy).Error

			require.NoError(t, err)
			assert.Equal(t, tt.expectCommonAPI, allowWithoutPolicy)
		})
	}
}

func TestEndpointPolicyMapping_CRUD(t *testing.T) {
	db := setupEndpointPolicyTestDB(t)

	// Create policy template
	policyTemplateID := uuid.New().String()
	policyTemplate := models.PolicyTemplate{
		ID:       policyTemplateID,
		Name:     "Test Policy",
		Category: "ACCESS_CONTROL",
		IsActive: true,
	}
	require.NoError(t, db.Create(&policyTemplate).Error)

	policyTemplateUUID, _ := uuid.Parse(policyTemplateID)

	t.Run("Create endpoint policy mapping", func(t *testing.T) {
		mapping := models.EndpointPolicyMapping{
			ID:               uuid.New(),
			EndpointPattern:  "/api/v1/test",
			HTTPMethod:       "POST",
			PolicyTemplateID: policyTemplateUUID,
			AppliesToScope:   "ALL",
			IsRequired:       true,
			Priority:         100,
			IsActive:         true,
		}

		err := db.Create(&mapping).Error
		require.NoError(t, err)

		// Verify created
		var retrieved models.EndpointPolicyMapping
		err = db.First(&retrieved, "id = ?", mapping.ID).Error
		require.NoError(t, err)
		assert.Equal(t, mapping.EndpointPattern, retrieved.EndpointPattern)
	})

	t.Run("Update endpoint policy mapping", func(t *testing.T) {
		mapping := models.EndpointPolicyMapping{
			ID:               uuid.New(),
			EndpointPattern:  "/api/v1/update-test",
			HTTPMethod:       "PUT",
			PolicyTemplateID: policyTemplateUUID,
			AppliesToScope:   "ALL",
			IsRequired:       true,
			Priority:         100,
			IsActive:         true,
		}
		require.NoError(t, db.Create(&mapping).Error)

		// Update priority
		mapping.Priority = 200
		err := db.Save(&mapping).Error
		require.NoError(t, err)

		// Verify updated
		var retrieved models.EndpointPolicyMapping
		err = db.First(&retrieved, "id = ?", mapping.ID).Error
		require.NoError(t, err)
		assert.Equal(t, 200, retrieved.Priority)
	})

	t.Run("Delete endpoint policy mapping", func(t *testing.T) {
		mapping := models.EndpointPolicyMapping{
			ID:               uuid.New(),
			EndpointPattern:  "/api/v1/delete-test",
			HTTPMethod:       "DELETE",
			PolicyTemplateID: policyTemplateUUID,
			AppliesToScope:   "ALL",
			IsRequired:       true,
			Priority:         100,
			IsActive:         true,
		}
		require.NoError(t, db.Create(&mapping).Error)

		// Delete
		err := db.Delete(&mapping).Error
		require.NoError(t, err)

		// Verify deleted
		var retrieved models.EndpointPolicyMapping
		err = db.First(&retrieved, "id = ?", mapping.ID).Error
		assert.Error(t, err)
		assert.Equal(t, gorm.ErrRecordNotFound, err)
	})
}

// Helper function
func stringPtr(s string) *string {
	return &s
}
