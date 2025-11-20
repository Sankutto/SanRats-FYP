package registry

import (
	"testing"
	"time"

	"sanrats-middleware/internal/models"

	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.uber.org/zap"
	"gorm.io/driver/sqlite"
	"gorm.io/gorm"
)

func setupRegistryTestDB(t *testing.T) *gorm.DB {
	db, err := gorm.Open(sqlite.Open(":memory:"), &gorm.Config{})
	require.NoError(t, err)

	err = db.AutoMigrate(&models.SchemaVersion{}, &models.Backend{})
	require.NoError(t, err)

	return db
}

func TestSchemaRegistry_RegisterSchema(t *testing.T) {
	db := setupRegistryTestDB(t)
	logger := zap.NewNop()
	// Use nil cache for unit tests
	registry := NewSchemaRegistry(db, nil, logger)

	openAPISpec := map[string]interface{}{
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
		schema, err := registry.RegisterSchema(
			"user-service",
			"1.0.0",
			"v1",
			openAPISpec,
			"test@example.com",
		)

		assert.NoError(t, err)
		assert.NotNil(t, schema)
		assert.Equal(t, "user-service", schema.ServiceName)
		assert.Equal(t, "1.0.0", schema.Version)
		assert.Equal(t, "v1", schema.APIVersion)
		assert.True(t, schema.IsActive)
		assert.NotEmpty(t, schema.SchemaHash)
	})

	t.Run("Register duplicate schema (deduplication)", func(t *testing.T) {
		// Register same schema again
		schema1, err := registry.RegisterSchema(
			"user-service",
			"1.0.1",
			"v1",
			openAPISpec,
			"test@example.com",
		)
		assert.NoError(t, err)

		schema2, err := registry.RegisterSchema(
			"user-service",
			"1.0.2",
			"v1",
			openAPISpec, // Same spec
			"test@example.com",
		)
		assert.NoError(t, err)

		// Should have same hash
		assert.Equal(t, schema1.SchemaHash, schema2.SchemaHash)
	})
}

func TestSchemaRegistry_GetSchema(t *testing.T) {
	db := setupRegistryTestDB(t)
	logger := zap.NewNop()
	registry := NewSchemaRegistry(db, nil, logger)

	// Create test schema
	schema := &models.SchemaVersion{
		ID:          "schema-1",
		ServiceName: "user-service",
		Version:     "1.0.0",
		APIVersion:  "v1",
		OpenAPISpec: models.JSONMap{
			"openapi": "3.0.0",
		},
		IsActive: true,
	}
	db.Create(schema)

	t.Run("Get existing schema", func(t *testing.T) {
		result, err := registry.GetSchema("user-service", "1.0.0")
		assert.NoError(t, err)
		assert.NotNil(t, result)
		assert.Equal(t, "schema-1", result.ID)
		assert.Equal(t, "user-service", result.ServiceName)
	})

	t.Run("Get non-existent schema", func(t *testing.T) {
		result, err := registry.GetSchema("user-service", "2.0.0")
		assert.Error(t, err)
		assert.Nil(t, result)
		assert.Contains(t, err.Error(), "not found")
	})
}

func TestSchemaRegistry_ListSchemaVersions(t *testing.T) {
	db := setupRegistryTestDB(t)
	logger := zap.NewNop()
	registry := NewSchemaRegistry(db, nil, logger)

	// Create test schemas
	schemas := []models.SchemaVersion{
		{
			ID:          "schema-1",
			ServiceName: "user-service",
			Version:     "1.0.0",
			APIVersion:  "v1",
			IsActive:    true,
			RegisteredAt: time.Now().Add(-2 * time.Hour),
		},
		{
			ID:          "schema-2",
			ServiceName: "user-service",
			Version:     "2.0.0",
			APIVersion:  "v2",
			IsActive:    true,
			RegisteredAt: time.Now().Add(-1 * time.Hour),
		},
		{
			ID:          "schema-3",
			ServiceName: "user-service",
			Version:     "3.0.0",
			APIVersion:  "v3",
			IsActive:    false,
			RegisteredAt: time.Now(),
		},
	}

	for _, s := range schemas {
		db.Create(&s)
	}

	t.Run("List all versions", func(t *testing.T) {
		result, err := registry.ListSchemaVersions("user-service", false, 10, 0)
		assert.NoError(t, err)
		assert.Len(t, result, 3)
		// Should be ordered by registered_at DESC
		assert.Equal(t, "3.0.0", result[0].Version)
	})

	t.Run("List active only", func(t *testing.T) {
		result, err := registry.ListSchemaVersions("user-service", true, 10, 0)
		assert.NoError(t, err)
		assert.Len(t, result, 2) // schema-1 and schema-2
	})

	t.Run("List with pagination", func(t *testing.T) {
		result, err := registry.ListSchemaVersions("user-service", false, 2, 0)
		assert.NoError(t, err)
		assert.Len(t, result, 2)

		result, err = registry.ListSchemaVersions("user-service", false, 2, 2)
		assert.NoError(t, err)
		assert.Len(t, result, 1) // Only 1 remaining
	})
}

func TestSchemaRegistry_DeleteSchema(t *testing.T) {
	db := setupRegistryTestDB(t)
	logger := zap.NewNop()
	registry := NewSchemaRegistry(db, nil, logger)

	// Create test schema
	schema := &models.SchemaVersion{
		ID:          "schema-1",
		ServiceName: "user-service",
		Version:     "1.0.0",
		APIVersion:  "v1",
		IsActive:    true,
	}
	db.Create(schema)

	t.Run("Delete schema without backends", func(t *testing.T) {
		err := registry.DeleteSchema("schema-1")
		assert.NoError(t, err)

		// Verify soft delete
		var deleted models.SchemaVersion
		result := db.Unscoped().First(&deleted, "id = ?", "schema-1")
		assert.NoError(t, result.Error)
		assert.False(t, deleted.IsActive)
	})

	t.Run("Delete schema with backends in use", func(t *testing.T) {
		schema2 := &models.SchemaVersion{
			ID:          "schema-2",
			ServiceName: "user-service",
			Version:     "2.0.0",
			APIVersion:  "v2",
			IsActive:    true,
		}
		db.Create(schema2)

		// Create backend using this schema
		backend := &models.Backend{
			ID:       "backend-1",
			SchemaID: "schema-2",
			IsActive: true,
		}
		db.Create(backend)

		err := registry.DeleteSchema("schema-2")
		assert.Error(t, err)
		assert.Contains(t, err.Error(), "in use")
	})

	t.Run("Delete non-existent schema", func(t *testing.T) {
		err := registry.DeleteSchema("schema-999")
		assert.Error(t, err)
		assert.Contains(t, err.Error(), "not found")
	})
}
