package resolution

import (
	"context"
	"net/http"
	"testing"

	"sanrats-middleware/internal/models"

	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.uber.org/zap"
	"gorm.io/driver/sqlite"
	"gorm.io/gorm"
	"gorm.io/gorm/logger"
)

func setupTestDB(t *testing.T) *gorm.DB {
	db, err := gorm.Open(sqlite.Open(":memory:"), &gorm.Config{
		Logger: logger.Default.LogMode(logger.Silent),
	})
	require.NoError(t, err)

	// Auto-migrate models
	err = db.AutoMigrate(&models.Backend{}, &models.TenantVersionConfig{})
	require.NoError(t, err)

	return db
}

func TestVersionResolver_ResolveVersion(t *testing.T) {
	db := setupTestDB(t)
	logger := zap.NewNop()
	resolver := NewVersionResolver(db, logger)

	// Create tenant config
	tenantConfig := &models.TenantVersionConfig{
		ID:                  "config-1",
		TenantID:            "tenant-123",
		PreferredAPIVersion: "v2",
		FallbackAPIVersion:  "v1",
	}
	db.Create(tenantConfig)

	tests := []struct {
		name           string
		urlPath        string
		acceptHeader   string
		apiHeader      string
		tenantID       string
		expectedVer    string
		expectedSource string
	}{
		{
			name:           "URL version takes precedence",
			urlPath:        "/api/v3/users",
			acceptHeader:   "v2",
			apiHeader:      "v1",
			tenantID:       "tenant-123",
			expectedVer:    "v3",
			expectedSource: "url",
		},
		{
			name:           "Accept-Version header fallback",
			urlPath:        "/api/users",
			acceptHeader:   "v2",
			apiHeader:      "",
			tenantID:       "tenant-123",
			expectedVer:    "v2",
			expectedSource: "header",
		},
		{
			name:           "X-API-Version header fallback",
			urlPath:        "/api/users",
			acceptHeader:   "",
			apiHeader:      "2.1.0",
			tenantID:       "tenant-123",
			expectedVer:    "v2.1.0",
			expectedSource: "header",
		},
		{
			name:           "Tenant config fallback",
			urlPath:        "/api/users",
			acceptHeader:   "",
			apiHeader:      "",
			tenantID:       "tenant-123",
			expectedVer:    "v2",
			expectedSource: "tenant_config",
		},
		{
			name:           "Default version fallback",
			urlPath:        "/api/users",
			acceptHeader:   "",
			apiHeader:      "",
			tenantID:       "tenant-456",
			expectedVer:    "v1",
			expectedSource: "default",
		},
		{
			name:           "Complex URL version v2.0.0",
			urlPath:        "/api/v2.0.0/users",
			acceptHeader:   "",
			apiHeader:      "",
			tenantID:       "tenant-123",
			expectedVer:    "v2.0.0",
			expectedSource: "url",
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			// Create mock HTTP request
			req, _ := http.NewRequest("GET", tt.urlPath, nil)
			if tt.acceptHeader != "" {
				req.Header.Set("Accept-Version", tt.acceptHeader)
			}
			if tt.apiHeader != "" {
				req.Header.Set("X-API-Version", tt.apiHeader)
			}

			result, err := resolver.ResolveVersion(context.Background(), req, tt.tenantID)
			assert.NoError(t, err)
			assert.Equal(t, tt.expectedVer, result.APIVersion)
			assert.Equal(t, tt.expectedSource, result.Source)
		})
	}
}

func TestVersionResolver_NormalizeVersion(t *testing.T) {
	db := setupTestDB(t)
	logger := zap.NewNop()
	resolver := NewVersionResolver(db, logger)

	tests := []struct {
		input    string
		expected string
	}{
		{"2", "v2"},
		{"v2", "v2"},
		{"2.0", "v2.0"},
		{"v2.0", "v2.0"},
		{"2.0.0", "v2.0.0"},
		{"v2.0.0", "v2.0.0"},
		{"", ""},
	}

	for _, tt := range tests {
		t.Run(tt.input, func(t *testing.T) {
			result := resolver.NormalizeVersion(tt.input)
			assert.Equal(t, tt.expected, result)
		})
	}
}

func TestVersionResolver_IsVersionCompatible(t *testing.T) {
	db := setupTestDB(t)
	logger := zap.NewNop()
	resolver := NewVersionResolver(db, logger)

	compatibleVersions := []string{"v2", "v2.0", "v2.1"}

	tests := []struct {
		requested string
		expected  bool
	}{
		{"v2", true},
		{"v2.0", true},
		{"v2.1", true},
		{"v2.2", false},
		{"v3", false},
		{"v1", false},
	}

	for _, tt := range tests {
		t.Run(tt.requested, func(t *testing.T) {
			result := resolver.IsVersionCompatible(tt.requested, compatibleVersions)
			assert.Equal(t, tt.expected, result)
		})
	}
}
