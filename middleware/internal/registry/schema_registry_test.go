package registry

import (
	"context"
	"testing"
	"time"

	"sanrats-middleware/internal/models"

	"github.com/google/uuid"
	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.uber.org/zap"
	"gorm.io/driver/sqlite"
	"gorm.io/gorm"
	"gorm.io/gorm/logger"
)

func setupRegistryTestDB(t *testing.T) *gorm.DB {
	db, err := gorm.Open(sqlite.Open(":memory:"), &gorm.Config{
		Logger: logger.Default.LogMode(logger.Silent), // Suppress GORM logs in tests
	})
	require.NoError(t, err)

	err = db.AutoMigrate(&models.SchemaVersion{}, &models.Backend{})
	require.NoError(t, err)

	return db
}

func TestSchemaRegistry_RegisterSchema(t *testing.T) {
	openAPISpec := models.JSONMap{
		"openapi": "3.0.0",
		"info": map[string]interface{}{
			"title":   "Test API",
			"version": "1.0.0",
		},
		"paths": map[string]interface{}{
			"/test": map[string]interface{}{
				"get": map[string]interface{}{
					"responses": map[string]interface{}{
						"200": map[string]interface{}{
							"description": "Success",
						},
					},
				},
			},
		},
	}

	t.Run("Register new schema", func(t *testing.T) {
		db := setupRegistryTestDB(t)
		logger := zap.NewNop()
		registry := NewSchemaRegistry(db, nil, logger)
		ctx := context.Background()
		
		schema := &models.SchemaVersion{
			ServiceName:  "user-service",
			Version:      "1.0.0",
			APIVersion:   "v1",
			OpenAPISpec:  openAPISpec,
			RegisteredBy: "test@example.com",
			RegisteredAt: time.Now(),
		}

		err := registry.RegisterSchema(ctx, schema)
		assert.NoError(t, err)
		assert.NotNil(t, schema)
		assert.Equal(t, "user-service", schema.ServiceName)
		assert.Equal(t, "1.0.0", schema.Version)
		assert.Equal(t, "v1", schema.APIVersion)
		assert.True(t, schema.IsActive)
		assert.NotEmpty(t, schema.SchemaHash)
		assert.NotEmpty(t, schema.ID)
	})

	t.Run("Register duplicate schema with same hash (deduplication)", func(t *testing.T) {
		db := setupRegistryTestDB(t)
		logger := zap.NewNop()
		registry := NewSchemaRegistry(db, nil, logger)
		ctx := context.Background()
		
		schema1 := &models.SchemaVersion{
			ServiceName:  "user-service",
			Version:      "1.0.1",
			APIVersion:   "v1",
			OpenAPISpec:  openAPISpec,
			RegisteredBy: "test@example.com",
			RegisteredAt: time.Now(),
		}
		err := registry.RegisterSchema(ctx, schema1)
		assert.NoError(t, err)

		schema2 := &models.SchemaVersion{
			ServiceName:  "user-service",
			Version:      "1.0.2",
			APIVersion:   "v1",
			OpenAPISpec:  openAPISpec, // Same spec
			RegisteredBy: "test@example.com",
			RegisteredAt: time.Now(),
		}

		// Calculate hash before registering to compare
		hash1, _ := schema1.CalculateHash()
		hash2, _ := schema2.CalculateHash()
		assert.Equal(t, hash1, hash2)

		// Should fail due to duplicate hash
		err = registry.RegisterSchema(ctx, schema2)
		assert.Error(t, err)
		assert.Contains(t, err.Error(), "already exists")
	})

	t.Run("Register duplicate service@version", func(t *testing.T) {
		db := setupRegistryTestDB(t)
		logger := zap.NewNop()
		registry := NewSchemaRegistry(db, nil, logger)
		ctx := context.Background()
		
		// First schema
		schema := &models.SchemaVersion{
			ServiceName:  "payment-service",
			Version:      "1.0.0",
			APIVersion:   "v1",
			OpenAPISpec:  openAPISpec,
			RegisteredBy: "test@example.com",
			RegisteredAt: time.Now(),
		}

		err := registry.RegisterSchema(ctx, schema)
		assert.NoError(t, err)

		// Try to register again with same service@version but different spec
		schema2 := &models.SchemaVersion{
			ServiceName:  "payment-service",
			Version:      "1.0.0",
			APIVersion:   "v1",
			OpenAPISpec: models.JSONMap{
				"openapi": "3.0.0",
				"info": map[string]interface{}{
					"title":   "Different API",
					"version": "2.0.0", // Make spec different
				},
			},
			RegisteredBy: "test@example.com",
			RegisteredAt: time.Now(),
		}

		err = registry.RegisterSchema(ctx, schema2)
		assert.Error(t, err)
		assert.Contains(t, err.Error(), "already exists")
	})
}

func TestSchemaRegistry_GetSchema(t *testing.T) {
	db := setupRegistryTestDB(t)
	logger := zap.NewNop()
	registry := NewSchemaRegistry(db, nil, logger)
	ctx := context.Background()

	// Create test schema
	schema := &models.SchemaVersion{
		ID:          uuid.New().String(),
		ServiceName: "user-service",
		Version:     "1.0.0",
		APIVersion:  "v1",
		OpenAPISpec: models.JSONMap{
			"openapi": "3.0.0",
		},
		IsActive:     true,
		RegisteredAt: time.Now(),
		RegisteredBy: "test@example.com",
	}
	db.Create(schema)

	t.Run("Get existing schema", func(t *testing.T) {
		result, err := registry.GetSchema(ctx, "user-service", "1.0.0")
		assert.NoError(t, err)
		assert.NotNil(t, result)
		assert.Equal(t, schema.ID, result.ID)
		assert.Equal(t, "user-service", result.ServiceName)
	})

	t.Run("Get non-existent schema", func(t *testing.T) {
		result, err := registry.GetSchema(ctx, "user-service", "2.0.0")
		assert.Error(t, err)
		assert.Nil(t, result)
		assert.Contains(t, err.Error(), "not found")
	})
}

func TestSchemaRegistry_GetSchemaByID(t *testing.T) {
	db := setupRegistryTestDB(t)
	logger := zap.NewNop()
	registry := NewSchemaRegistry(db, nil, logger)
	ctx := context.Background()

	// Create test schema
	schema := &models.SchemaVersion{
		ID:          uuid.New().String(),
		ServiceName: "user-service",
		Version:     "1.0.0",
		APIVersion:  "v1",
		OpenAPISpec: models.JSONMap{
			"openapi": "3.0.0",
		},
		IsActive:     true,
		RegisteredAt: time.Now(),
		RegisteredBy: "test@example.com",
	}
	db.Create(schema)

	t.Run("Get existing schema by ID", func(t *testing.T) {
		result, err := registry.GetSchemaByID(ctx, schema.ID)
		assert.NoError(t, err)
		assert.NotNil(t, result)
		assert.Equal(t, schema.ID, result.ID)
		assert.Equal(t, "user-service", result.ServiceName)
	})

	t.Run("Get non-existent schema by ID", func(t *testing.T) {
		result, err := registry.GetSchemaByID(ctx, "non-existent-id")
		assert.Error(t, err)
		assert.Nil(t, result)
		assert.Contains(t, err.Error(), "not found")
	})
}

func TestSchemaRegistry_ListSchemaVersions(t *testing.T) {
	db := setupRegistryTestDB(t)
	logger := zap.NewNop()
	registry := NewSchemaRegistry(db, nil, logger)
	ctx := context.Background()

	// Create test schemas
	schemas := []models.SchemaVersion{
		{
			ID:           uuid.New().String(),
			ServiceName:  "user-service",
			Version:      "1.0.0",
			APIVersion:   "v1",
			IsActive:     true,
			RegisteredAt: time.Now().Add(-2 * time.Hour),
			RegisteredBy: "test@example.com",
		},
		{
			ID:           uuid.New().String(),
			ServiceName:  "user-service",
			Version:      "2.0.0",
			APIVersion:   "v2",
			IsActive:     true,
			RegisteredAt: time.Now().Add(-1 * time.Hour),
			RegisteredBy: "test@example.com",
		},
		{
			ID:           uuid.New().String(),
			ServiceName:  "user-service",
			Version:      "3.0.0",
			APIVersion:   "v3",
			IsActive:     true, // Will be set to false below
			RegisteredAt: time.Now(),
			RegisteredBy: "test@example.com",
		},
	}

	for _, s := range schemas {
		db.Create(&s)
	}
	
	// Manually set the third schema to inactive to test filtering
	db.Model(&models.SchemaVersion{}).Where("version = ?", "3.0.0").Update("is_active", false)

	t.Run("List all versions", func(t *testing.T) {
		result, total, err := registry.ListSchemaVersions(ctx, "user-service", false, 10, 0)
		assert.NoError(t, err)
		assert.Len(t, result, 3)
		assert.Equal(t, int64(3), total)
		// Should be ordered by registered_at DESC
		assert.Equal(t, "3.0.0", result[0].Version)
	})

	t.Run("List active only", func(t *testing.T) {
		result, total, err := registry.ListSchemaVersions(ctx, "user-service", true, 10, 0)
		assert.NoError(t, err)
		assert.Len(t, result, 2) // schema-1 and schema-2
		assert.Equal(t, int64(2), total)
	})

	t.Run("List with pagination", func(t *testing.T) {
		result, total, err := registry.ListSchemaVersions(ctx, "user-service", false, 2, 0)
		assert.NoError(t, err)
		assert.Len(t, result, 2)
		assert.Equal(t, int64(3), total)

		result, _, err = registry.ListSchemaVersions(ctx, "user-service", false, 2, 2)
		assert.NoError(t, err)
		assert.Len(t, result, 1) // Only 1 remaining
	})

	t.Run("List non-existent service", func(t *testing.T) {
		result, total, err := registry.ListSchemaVersions(ctx, "non-existent-service", false, 10, 0)
		assert.NoError(t, err)
		assert.Len(t, result, 0)
		assert.Equal(t, int64(0), total)
	})
}

func TestSchemaRegistry_DeleteSchema(t *testing.T) {
	db := setupRegistryTestDB(t)
	logger := zap.NewNop()
	registry := NewSchemaRegistry(db, nil, logger)
	ctx := context.Background()

	t.Run("Delete schema without backends", func(t *testing.T) {
		// Create test schema
		schema := &models.SchemaVersion{
			ID:           uuid.New().String(),
			ServiceName:  "user-service",
			Version:      "1.0.0",
			APIVersion:   "v1",
			IsActive:     true,
			RegisteredAt: time.Now(),
			RegisteredBy: "test@example.com",
		}
		db.Create(schema)

		err := registry.DeleteSchema(ctx, schema.ID)
		assert.NoError(t, err)

		// Verify soft delete (is_active = false)
		var deleted models.SchemaVersion
		result := db.First(&deleted, "id = ?", schema.ID)
		assert.NoError(t, result.Error)
		assert.False(t, deleted.IsActive)
	})

	t.Run("Delete schema with backends in use", func(t *testing.T) {
		schema2 := &models.SchemaVersion{
			ID:           uuid.New().String(),
			ServiceName:  "payment-service",
			Version:      "2.0.0",
			APIVersion:   "v2",
			IsActive:     true,
			RegisteredAt: time.Now(),
			RegisteredBy: "test@example.com",
		}
		db.Create(schema2)

		// Create backend using this schema
		backend := &models.Backend{
			ID:       uuid.New().String(),
			Name:     "backend-1",
			URL:      "http://localhost:8081",
			SchemaID: schema2.ID,
			IsActive: true,
		}
		db.Create(backend)

		err := registry.DeleteSchema(ctx, schema2.ID)
		assert.Error(t, err)
		assert.Contains(t, err.Error(), "backend")
	})

	t.Run("Delete non-existent schema", func(t *testing.T) {
		err := registry.DeleteSchema(ctx, "non-existent-id")
		assert.NoError(t, err) // Soft delete doesn't error if not found, just updates 0 rows
	})
}

func TestSchemaRegistry_GetBackendsUsingSchema(t *testing.T) {
	db := setupRegistryTestDB(t)
	logger := zap.NewNop()
	registry := NewSchemaRegistry(db, nil, logger)
	ctx := context.Background()

	// Create test schema
	schema := &models.SchemaVersion{
		ID:           uuid.New().String(),
		ServiceName:  "user-service",
		Version:      "1.0.0",
		APIVersion:   "v1",
		IsActive:     true,
		RegisteredAt: time.Now(),
		RegisteredBy: "test@example.com",
	}
	db.Create(schema)

	// Create backends using this schema
	backends := []models.Backend{
		{
			ID:       uuid.New().String(),
			Name:     "backend-1",
			URL:      "http://localhost:8081",
			SchemaID: schema.ID,
			IsActive: true,
		},
		{
			ID:       uuid.New().String(),
			Name:     "backend-2",
			URL:      "http://localhost:8082",
			SchemaID: schema.ID,
			IsActive: true,
		},
		{
			ID:       uuid.New().String(),
			Name:     "backend-3",
			URL:      "http://localhost:8083",
			SchemaID: schema.ID,
			IsActive: true, // Will be set to false below
		},
	}

	for _, b := range backends {
		db.Create(&b)
	}
	
	// Manually set the third backend to inactive
	db.Model(&models.Backend{}).Where("name = ?", "backend-3").Update("is_active", false)

	t.Run("Get active backends using schema", func(t *testing.T) {
		result, err := registry.GetBackendsUsingSchema(ctx, schema.ID)
		assert.NoError(t, err)
		assert.Len(t, result, 2) // Only active backends
	})

	t.Run("Get backends for schema with no backends", func(t *testing.T) {
		result, err := registry.GetBackendsUsingSchema(ctx, "non-existent-schema")
		assert.NoError(t, err)
		assert.Len(t, result, 0)
	})
}

func TestSchemaRegistry_InvalidateCache(t *testing.T) {
	db := setupRegistryTestDB(t)
	logger := zap.NewNop()
	registry := NewSchemaRegistry(db, nil, logger)
	ctx := context.Background()

	// Create and cache a schema
	schema := &models.SchemaVersion{
		ID:           uuid.New().String(),
		ServiceName:  "user-service",
		Version:      "1.0.0",
		APIVersion:   "v1",
		OpenAPISpec:  models.JSONMap{"openapi": "3.0.0"},
		IsActive:     true,
		RegisteredAt: time.Now(),
		RegisteredBy: "test@example.com",
	}
	db.Create(schema)

	t.Run("Invalidate cache with nil cache should not error", func(t *testing.T) {
		err := registry.InvalidateCache(ctx, "user-service", "1.0.0")
		assert.NoError(t, err)
	})
}

func TestSchemaRegistry_CacheIntegration(t *testing.T) {
	db := setupRegistryTestDB(t)
	logger := zap.NewNop()
	registry := NewSchemaRegistry(db, nil, logger)
	ctx := context.Background()

	openAPISpec := models.JSONMap{
		"openapi": "3.0.0",
		"info": map[string]interface{}{
			"title":   "Test API",
			"version": "1.0.0",
		},
	}

	schema := &models.SchemaVersion{
		ServiceName:  "cache-test-service",
		Version:      "1.0.0",
		APIVersion:   "v1",
		OpenAPISpec:  openAPISpec,
		RegisteredBy: "test@example.com",
		RegisteredAt: time.Now(),
	}

	t.Run("Register schema with nil cache should not error", func(t *testing.T) {
		err := registry.RegisterSchema(ctx, schema)
		assert.NoError(t, err)
	})

	t.Run("GetSchema works without cache", func(t *testing.T) {
		// First call
		result1, err := registry.GetSchema(ctx, "cache-test-service", "1.0.0")
		assert.NoError(t, err)
		assert.NotNil(t, result1)

		// Second call should also work
		result2, err := registry.GetSchema(ctx, "cache-test-service", "1.0.0")
		assert.NoError(t, err)
		assert.NotNil(t, result2)
		assert.Equal(t, result1.ID, result2.ID)
	})

	t.Run("Delete schema with nil cache should not error", func(t *testing.T) {
		err := registry.DeleteSchema(ctx, schema.ID)
		assert.NoError(t, err)
	})
}
