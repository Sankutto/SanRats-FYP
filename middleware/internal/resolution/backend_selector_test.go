package resolution

import (
	"context"
	"testing"

	"sanrats-middleware/internal/models"

	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.uber.org/zap"
	"gorm.io/driver/sqlite"
	"gorm.io/gorm"
	"gorm.io/gorm/logger"
)

func TestBackendSelector_SelectBackend(t *testing.T) {
	db, err := gorm.Open(sqlite.Open(":memory:"), &gorm.Config{
		Logger: logger.Default.LogMode(logger.Silent),
	})
	require.NoError(t, err)

	err = db.AutoMigrate(&models.Backend{}, &models.Route{})
	require.NoError(t, err)

	logger := zap.NewNop()
	resolver := NewVersionResolver(db, logger)
	selector := NewBackendSelector(db, resolver, logger)

	// Create test route
	route := &models.Route{
		ID:       "route-1",
		TenantID: "tenant-123",
		Path:     "/users",
		Method:   "GET",
	}
	db.Create(route)

	// Create test backends
	backends := []models.Backend{
		{
			ID:                    "backend-1",
			RouteID:               "route-1",
			ServiceVersion:        "2.0.0",
			APIVersion:            "v2",
			CompatibleAPIVersions: models.StringArray{"v2", "v2.0"},
			SupportedFeatures:     models.StringArray{"pagination", "filtering"},
			IsActive:              true,
			IsHealthy:             true,
			Weight:                100,
			ActiveConnections:     10,
		},
		{
			ID:                    "backend-2",
			RouteID:               "route-1",
			ServiceVersion:        "2.1.0",
			APIVersion:            "v2",
			CompatibleAPIVersions: models.StringArray{"v2", "v2.0", "v2.1"},
			SupportedFeatures:     models.StringArray{"pagination", "filtering", "sorting"},
			IsActive:              true,
			IsHealthy:             true,
			Weight:                100,
			ActiveConnections:     5,
		},
		{
			ID:                    "backend-3",
			RouteID:               "route-1",
			ServiceVersion:        "1.0.0",
			APIVersion:            "v1",
			CompatibleAPIVersions: models.StringArray{"v1"},
			SupportedFeatures:     models.StringArray{},
			IsActive:              true,
			IsHealthy:             true,
			Weight:                50,
			ActiveConnections:     20,
		},
		{
			ID:                    "backend-4",
			RouteID:               "route-1",
			ServiceVersion:        "2.0.0",
			APIVersion:            "v2",
			CompatibleAPIVersions: models.StringArray{"v2"},
			SupportedFeatures:     models.StringArray{"pagination"},
			IsActive:              false, // Inactive
			IsHealthy:             true,
			Weight:                100,
			ActiveConnections:     0,
		},
	}

	for _, b := range backends {
		db.Create(&b)
	}
	
	// SQLite workaround: Explicitly set IsActive=false for backend-4
	db.Exec("UPDATE backends SET is_active = ? WHERE id = ?", false, "backend-4")

	tests := []struct {
		name             string
		routeID          string
		requestedVersion string
		requiredFeatures []string
		expectBackendID  string
		expectError      bool
	}{
		{
			name:             "Select v2 backend with lowest load",
			routeID:          "route-1",
			requestedVersion: "v2",
			requiredFeatures: []string{"pagination"},
			expectBackendID:  "backend-2", // Lower load ratio (5/100 < 10/100)
			expectError:      false,
		},
		{
			name:             "Select backend with required features",
			routeID:          "route-1",
			requestedVersion: "v2",
			requiredFeatures: []string{"sorting"},
			expectBackendID:  "backend-2", // Only one with sorting
			expectError:      false,
		},
		{
			name:             "No compatible backend",
			routeID:          "route-1",
			requestedVersion: "v3",
			requiredFeatures: []string{},
			expectBackendID:  "",
			expectError:      true,
		},
		{
			name:             "Missing required features",
			routeID:          "route-1",
			requestedVersion: "v1",
			requiredFeatures: []string{"pagination"},
			expectBackendID:  "",
			expectError:      true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			criteria := SelectionCriteria{
				RouteID:          tt.routeID,
				RequestedVersion: tt.requestedVersion,
				RequiredFeatures: tt.requiredFeatures,
				TenantID:         "tenant-123",
			}
			backend, err := selector.SelectBackend(context.Background(), criteria)

			if tt.expectError {
				assert.Error(t, err)
				assert.Nil(t, backend)
			} else {
				assert.NoError(t, err)
				assert.NotNil(t, backend)
				assert.Equal(t, tt.expectBackendID, backend.ID)
			}
		})
	}
}

func TestBackendSelector_GetCompatibleBackends(t *testing.T) {
	db, err := gorm.Open(sqlite.Open(":memory:"), &gorm.Config{
		Logger: logger.Default.LogMode(logger.Silent),
	})
	require.NoError(t, err)

	err = db.AutoMigrate(&models.Backend{})
	require.NoError(t, err)

	logger := zap.NewNop()
	resolver := NewVersionResolver(db, logger)
	selector := NewBackendSelector(db, resolver, logger)

	// Create test backends
	backends := []models.Backend{
		{
			ID:                    "backend-1",
			RouteID:               "route-1",
			APIVersion:            "v2",
			CompatibleAPIVersions: models.StringArray{"v2", "v2.0"},
			SupportedFeatures:     models.StringArray{"pagination"},
			IsActive:              true,
			IsHealthy:             true,
		},
		{
			ID:                    "backend-2",
			RouteID:               "route-1",
			APIVersion:            "v2",
			CompatibleAPIVersions: models.StringArray{"v2", "v2.1"},
			SupportedFeatures:     models.StringArray{"pagination", "filtering"},
			IsActive:              true,
			IsHealthy:             true,
		},
		{
			ID:                    "backend-3",
			RouteID:               "route-2",
			APIVersion:            "v2",
			CompatibleAPIVersions: models.StringArray{"v2"},
			SupportedFeatures:     models.StringArray{},
			IsActive:              true,
			IsHealthy:             true,
		},
	}

	for _, b := range backends {
		db.Create(&b)
	}

	criteria := SelectionCriteria{
		RouteID:          "route-1",
		RequestedVersion: "v2",
		RequiredFeatures: []string{"pagination"},
	}
	backends, err = selector.GetCompatibleBackends(context.Background(), criteria)
	assert.NoError(t, err)
	assert.Len(t, backends, 2) // backend-1 and backend-2
}

func TestBackendSelector_CountCompatibleTenants(t *testing.T) {
	db, err := gorm.Open(sqlite.Open(":memory:"), &gorm.Config{
		Logger: logger.Default.LogMode(logger.Silent),
	})
	require.NoError(t, err)

	err = db.AutoMigrate(&models.Backend{}, &models.TenantVersionConfig{})
	require.NoError(t, err)

	logger := zap.NewNop()
	resolver := NewVersionResolver(db, logger)
	selector := NewBackendSelector(db, resolver, logger)

	// Create test backend
	backend := &models.Backend{
		ID:                    "backend-1",
		APIVersion:            "v2",
		CompatibleAPIVersions: models.StringArray{"v2", "v2.0", "v2.1"},
	}
	db.Create(backend)

	// Create tenant configs
	configs := []models.TenantVersionConfig{
		{ID: "config-1", TenantID: "tenant-1", PreferredAPIVersion: "v2"},
		{ID: "config-2", TenantID: "tenant-2", PreferredAPIVersion: "v2.0"},
		{ID: "config-3", TenantID: "tenant-3", PreferredAPIVersion: "v2.1"},
		{ID: "config-4", TenantID: "tenant-4", PreferredAPIVersion: "v3"}, // Incompatible
	}

	for _, c := range configs {
		db.Create(&c)
	}

	count, err := selector.CountCompatibleTenants(context.Background(), "backend-1")
	assert.NoError(t, err)
	assert.Equal(t, int64(3), count) // tenant-1, tenant-2, tenant-3
}
