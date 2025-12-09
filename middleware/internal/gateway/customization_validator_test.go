package gateway

import (
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"
	"time"

	"sanrats-middleware/internal/models"

	"github.com/gin-gonic/gin"
	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.uber.org/zap"
	"gorm.io/driver/sqlite"
	"gorm.io/gorm"
	"gorm.io/gorm/logger"
)

func setupCustomizationTestDB(t *testing.T) *gorm.DB {
	db, err := gorm.Open(sqlite.Open(":memory:"), &gorm.Config{
		Logger: logger.Default.LogMode(logger.Silent),
	})
	require.NoError(t, err)

	// Use AutoMigrate to let GORM handle SQLite type conversions
	err = db.AutoMigrate(&models.CustomizationVersionBinding{})
	require.NoError(t, err)

	return db
}

func TestCustomizationValidator_ValidateCustomizationAccess(t *testing.T) {
	db := setupCustomizationTestDB(t)
	logger := zap.NewNop()
	validator := NewCustomizationValidator(db, logger)

	// Setup test data
	futureExpiry := time.Now().Add(24 * time.Hour)
	pastExpiry := time.Now().Add(-24 * time.Hour)

	bindings := []models.CustomizationVersionBinding{
		{
			TenantID:        "tenant-active",
			CustomizationID: "custom-feature-1",
			ExpectedVersion: "v1.0.0",
			BindingSource:   "manual",
			IsActive:        true,
			ExpiresAt:       &futureExpiry,
		},
		{
			TenantID:        "tenant-expired",
			CustomizationID: "custom-feature-2",
			ExpectedVersion: "v1.0.0",
			BindingSource:   "manual",
			IsActive:        true,
			ExpiresAt:       &pastExpiry,
		},
		{
			TenantID:        "tenant-inactive",
			CustomizationID: "custom-feature-3",
			ExpectedVersion: "v1.0.0",
			BindingSource:   "manual",
			IsActive:        false,
			ExpiresAt:       nil,
		},
	}

	for _, b := range bindings {
		result := db.Create(&b)
		require.NoError(t, result.Error, "Failed to create binding for tenant %s", b.TenantID)
	}

	// Explicitly set inactive status for the third binding (GORM default:true overrides false on create)
	db.Model(&models.CustomizationVersionBinding{}).
		Where("tenant_id = ? AND customization_id = ?", "tenant-inactive", "custom-feature-3").
		Update("is_active", false)

	// Verify the inactive binding exists but is_active=false
	var verifyBinding models.CustomizationVersionBinding
	err := db.Where("tenant_id = ? AND customization_id = ?", "tenant-inactive", "custom-feature-3").First(&verifyBinding).Error
	require.NoError(t, err, "Should find inactive binding")
	require.False(t, verifyBinding.IsActive, "Binding should be inactive")

	tests := []struct {
		name            string
		tenantID        string
		customizationID string
		expectedStatus  int
		expectedError   string
		shouldAbort     bool
	}{
		{
			name:            "Valid customization access",
			tenantID:        "tenant-active",
			customizationID: "custom-feature-1",
			expectedStatus:  0, // No response set
			shouldAbort:     false,
		},
		{
			name:            "No customization required",
			tenantID:        "tenant-any",
			customizationID: "",
			expectedStatus:  0,
			shouldAbort:     false,
		},
		{
			name:            "Customization not authorized",
			tenantID:        "tenant-unauthorized",
			customizationID: "custom-feature-1",
			expectedStatus:  http.StatusForbidden,
			expectedError:   "CUSTOMIZATION_NOT_AUTHORIZED",
			shouldAbort:     true,
		},
		{
			name:            "Expired customization",
			tenantID:        "tenant-expired",
			customizationID: "custom-feature-2",
			expectedStatus:  http.StatusForbidden,
			expectedError:   "CUSTOMIZATION_EXPIRED",
			shouldAbort:     true,
		},
		{
			name:            "Inactive customization",
			tenantID:        "tenant-inactive",
			customizationID: "custom-feature-3",
			expectedStatus:  http.StatusForbidden,
			expectedError:   "CUSTOMIZATION_NOT_AUTHORIZED",
			shouldAbort:     true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			gin.SetMode(gin.TestMode)
			w := httptest.NewRecorder()
			c, _ := gin.CreateTestContext(w)
			c.Request = httptest.NewRequest("GET", "/api/test", nil)
			c.Set("request_id", "test-req-123")

			err := validator.ValidateCustomizationAccess(c, tt.tenantID, tt.customizationID)

			if tt.shouldAbort {
				assert.Error(t, err)
				assert.Equal(t, tt.expectedStatus, w.Code)
				assert.True(t, c.IsAborted())

				if tt.expectedError != "" {
					var resp models.ErrorResponse
					require.NoError(t, json.NewDecoder(w.Body).Decode(&resp))
					assert.Equal(t, tt.expectedError, resp.Code)
				}
			} else {
				assert.NoError(t, err)
				assert.False(t, c.IsAborted())
			}
		})
	}
}

func TestCustomizationValidator_ValidateBulkCustomizationAccess(t *testing.T) {
	db := setupCustomizationTestDB(t)
	logger := zap.NewNop()
	validator := NewCustomizationValidator(db, logger)

	// Setup test data
	bindings := []models.CustomizationVersionBinding{
		{
			TenantID:        "tenant-multi",
			CustomizationID: "custom-A",
			ExpectedVersion: "v1.0.0",
			IsActive:        true,
		},
		{
			TenantID:        "tenant-multi",
			CustomizationID: "custom-B",
			ExpectedVersion: "v1.0.0",
			IsActive:        true,
		},
	}

	for _, b := range bindings {
		db.Create(&b)
	}

	tests := []struct {
		name             string
		tenantID         string
		customizationIDs []string
		expectedStatus   int
		shouldAbort      bool
	}{
		{
			name:             "All customizations authorized",
			tenantID:         "tenant-multi",
			customizationIDs: []string{"custom-A", "custom-B"},
			expectedStatus:   0,
			shouldAbort:      false,
		},
		{
			name:             "Empty customizations list",
			tenantID:         "tenant-any",
			customizationIDs: []string{},
			expectedStatus:   0,
			shouldAbort:      false,
		},
		{
			name:             "Missing one customization",
			tenantID:         "tenant-multi",
			customizationIDs: []string{"custom-A", "custom-B", "custom-C"},
			expectedStatus:   http.StatusForbidden,
			shouldAbort:      true,
		},
		{
			name:             "Tenant has no customizations",
			tenantID:         "tenant-none",
			customizationIDs: []string{"custom-A"},
			expectedStatus:   http.StatusForbidden,
			shouldAbort:      true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			gin.SetMode(gin.TestMode)
			w := httptest.NewRecorder()
			c, _ := gin.CreateTestContext(w)
			c.Request = httptest.NewRequest("GET", "/api/test", nil)
			c.Set("request_id", "test-req-123")

			err := validator.ValidateBulkCustomizationAccess(c, tt.tenantID, tt.customizationIDs)

			if tt.shouldAbort {
				assert.Error(t, err)
				assert.Equal(t, tt.expectedStatus, w.Code)
				assert.True(t, c.IsAborted())
			} else {
				assert.NoError(t, err)
				assert.False(t, c.IsAborted())
			}
		})
	}
}

// TestCustomizationValidator_Integration tests the validator in scenarios similar to proxy handler usage
func TestCustomizationValidator_Integration(t *testing.T) {
	db := setupCustomizationTestDB(t)
	logger := zap.NewNop()
	validator := NewCustomizationValidator(db, logger)

	// Create tenant with customization binding
	binding := &models.CustomizationVersionBinding{
		TenantID:        "tenant-premium",
		CustomizationID: "custom-premium",
		ExpectedVersion: "1.0.0",
		BindingSource:   "manual",
		IsActive:        true,
	}
	db.Create(binding)

	tests := []struct {
		name                       string
		tenantID                   string
		routeRequirements          []string
		allowWithoutCustomization  bool
		expectValidationError      bool
		expectedStatus             int
	}{
		{
			name:                      "Tenant with required customization - should pass",
			tenantID:                  "tenant-premium",
			routeRequirements:         []string{"custom-premium"},
			allowWithoutCustomization: false,
			expectValidationError:     false,
			expectedStatus:            0,
		},
		{
			name:                      "Tenant without required customization - should fail",
			tenantID:                  "tenant-basic",
			routeRequirements:         []string{"custom-premium"},
			allowWithoutCustomization: false,
			expectValidationError:     true,
			expectedStatus:            http.StatusForbidden,
		},
		{
			name:                      "No customization required - should pass",
			tenantID:                  "tenant-any",
			routeRequirements:         []string{},
			allowWithoutCustomization: true,
			expectValidationError:     false,
			expectedStatus:            0,
		},
		{
			name:                      "Allow without customization - default tenant should pass",
			tenantID:                  "tenant-default",
			routeRequirements:         []string{"custom-premium"},
			allowWithoutCustomization: true,
			expectValidationError:     false,
			expectedStatus:            0,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			gin.SetMode(gin.TestMode)
			w := httptest.NewRecorder()
			c, _ := gin.CreateTestContext(w)
			c.Request = httptest.NewRequest("GET", "/api/test", nil)
			c.Set("request_id", "test-123")

			// Simulate validation as done in proxy handler
			if len(tt.routeRequirements) > 0 && !tt.allowWithoutCustomization {
				err := validator.ValidateBulkCustomizationAccess(c, tt.tenantID, tt.routeRequirements)
				if tt.expectValidationError {
					assert.Error(t, err, "Should return validation error")
					assert.Equal(t, tt.expectedStatus, w.Code, "Status code should match")
					assert.True(t, c.IsAborted(), "Request should be aborted")
				} else {
					assert.NoError(t, err, "Should not return validation error")
					assert.False(t, c.IsAborted(), "Request should not be aborted")
				}
			} else {
				// No validation needed or allowed without customization
				assert.False(t, c.IsAborted(), "Request should proceed without validation")
			}
		})
	}
}
