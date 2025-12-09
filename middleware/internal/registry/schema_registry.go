package registry

import (
	"context"
	"encoding/json"
	"fmt"
	"time"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/pkg/cache"

	"go.uber.org/zap"
	"gorm.io/gorm"
)

// SchemaRegistry manages OpenAPI schema versions with caching
type SchemaRegistry struct {
	db     *gorm.DB
	cache  *cache.RedisCache
	logger *zap.Logger
}

// NewSchemaRegistry creates a new schema registry instance
func NewSchemaRegistry(db *gorm.DB, cache *cache.RedisCache, logger *zap.Logger) *SchemaRegistry {
	return &SchemaRegistry{
		db:     db,
		cache:  cache,
		logger: logger,
	}
}

// RegisterSchema registers a new OpenAPI schema version
func (r *SchemaRegistry) RegisterSchema(ctx context.Context, schema *models.SchemaVersion) error {
	// Calculate hash if not already set
	if schema.SchemaHash == "" {
		hash, err := schema.CalculateHash()
		if err != nil {
			return fmt.Errorf("failed to calculate schema hash: %w", err)
		}
		schema.SchemaHash = hash
	}
	
	// Check if schema with same hash already exists (deduplication)
	var existing models.SchemaVersion
	err := r.db.WithContext(ctx).
		Where("schema_hash = ?", schema.SchemaHash).
		First(&existing).Error
	
	if err == nil {
		r.logger.Info("Schema with same hash already exists",
			zap.String("existing_id", existing.ID),
			zap.String("service", schema.ServiceName),
			zap.String("version", schema.Version))
		return fmt.Errorf("schema with hash %s already exists as %s@%s", 
			schema.SchemaHash, existing.ServiceName, existing.Version)
	}
	
	if err != gorm.ErrRecordNotFound {
		return fmt.Errorf("failed to check for duplicate schema: %w", err)
	}
	
	// Check if same service@version already exists
	err = r.db.WithContext(ctx).
		Where("service_name = ? AND version = ?", schema.ServiceName, schema.Version).
		First(&existing).Error
	
	if err == nil {
		return fmt.Errorf("schema %s@%s already exists", schema.ServiceName, schema.Version)
	}
	
	if err != gorm.ErrRecordNotFound {
		return fmt.Errorf("failed to check for existing schema version: %w", err)
	}
	
	// Create the schema
	if err := r.db.WithContext(ctx).Create(schema).Error; err != nil {
		return fmt.Errorf("failed to register schema: %w", err)
	}
	
	// Cache the schema
	if err := r.cacheSchema(ctx, schema); err != nil {
		r.logger.Warn("Failed to cache schema", zap.Error(err))
	}
	
	r.logger.Info("Schema registered successfully",
		zap.String("id", schema.ID),
		zap.String("service", schema.ServiceName),
		zap.String("version", schema.Version))
	
	return nil
}

// GetSchema retrieves a schema by service name and version
func (r *SchemaRegistry) GetSchema(ctx context.Context, serviceName, version string) (*models.SchemaVersion, error) {
	// Try cache first (if cache is available)
	if r.cache != nil {
		cacheKey := r.getSchemaCacheKey(serviceName, version)
		cached, err := r.cache.Get(ctx, cacheKey)
		
		if err == nil && cached != "" {
			var schema models.SchemaVersion
			if err := json.Unmarshal([]byte(cached), &schema); err == nil {
				r.logger.Debug("Schema retrieved from cache",
					zap.String("service", serviceName),
					zap.String("version", version))
				return &schema, nil
			}
		}
	}
	
	// Cache miss - fetch from database
	var schema models.SchemaVersion
	err := r.db.WithContext(ctx).
		Where("service_name = ? AND version = ?", serviceName, version).
		First(&schema).Error
	
	if err == gorm.ErrRecordNotFound {
		return nil, fmt.Errorf("schema not found: %s@%s", serviceName, version)
	}
	
	if err != nil {
		return nil, fmt.Errorf("failed to retrieve schema: %w", err)
	}
	
	// Cache the result (if cache is available)
	if r.cache != nil {
		if err := r.cacheSchema(ctx, &schema); err != nil {
			r.logger.Warn("Failed to cache schema", zap.Error(err))
		}
	}
	
	return &schema, nil
}

// GetSchemaByID retrieves a schema by its ID
func (r *SchemaRegistry) GetSchemaByID(ctx context.Context, id string) (*models.SchemaVersion, error) {
	var schema models.SchemaVersion
	err := r.db.WithContext(ctx).Where("id = ?", id).First(&schema).Error
	
	if err == gorm.ErrRecordNotFound {
		return nil, fmt.Errorf("schema not found: %s", id)
	}
	
	if err != nil {
		return nil, fmt.Errorf("failed to retrieve schema: %w", err)
	}
	
	return &schema, nil
}

// ListSchemaVersions lists all versions for a service
func (r *SchemaRegistry) ListSchemaVersions(ctx context.Context, serviceName string, activeOnly bool, limit, offset int) ([]models.SchemaVersion, int64, error) {
	query := r.db.WithContext(ctx).Where("service_name = ?", serviceName)
	
	if activeOnly {
		query = query.Where("is_active = ?", true)
	}
	
	// Get total count
	var total int64
	if err := query.Model(&models.SchemaVersion{}).Count(&total).Error; err != nil {
		return nil, 0, fmt.Errorf("failed to count schemas: %w", err)
	}
	
	// Get paginated results
	var schemas []models.SchemaVersion
	err := query.Order("registered_at DESC").
		Limit(limit).
		Offset(offset).
		Find(&schemas).Error
	
	if err != nil {
		return nil, 0, fmt.Errorf("failed to list schemas: %w", err)
	}
	
	return schemas, total, nil
}

// DeleteSchema soft-deletes a schema (marks as inactive)
func (r *SchemaRegistry) DeleteSchema(ctx context.Context, id string) error {
	// Check if schema is in use by any backends
	var count int64
	err := r.db.WithContext(ctx).
		Model(&models.Backend{}).
		Where("schema_id = ? AND is_active = ?", id, true).
		Count(&count).Error
	
	if err != nil {
		return fmt.Errorf("failed to check schema usage: %w", err)
	}
	
	if count > 0 {
		return fmt.Errorf("cannot delete schema: %d active backends using it", count)
	}
	
	// Soft delete by marking as inactive
	err = r.db.WithContext(ctx).
		Model(&models.SchemaVersion{}).
		Where("id = ?", id).
		Update("is_active", false).Error
	
	if err != nil {
		return fmt.Errorf("failed to delete schema: %w", err)
	}
	
	// Invalidate cache (if cache is available)
	if r.cache != nil {
		var schema models.SchemaVersion
		if err := r.db.WithContext(ctx).Where("id = ?", id).First(&schema).Error; err == nil {
			cacheKey := r.getSchemaCacheKey(schema.ServiceName, schema.Version)
			_ = r.cache.Delete(ctx, cacheKey)
		}
	}
	
	r.logger.Info("Schema soft-deleted", zap.String("id", id))
	return nil
}

// GetBackendsUsingSchema returns list of backends using a specific schema
func (r *SchemaRegistry) GetBackendsUsingSchema(ctx context.Context, schemaID string) ([]models.Backend, error) {
	var backends []models.Backend
	err := r.db.WithContext(ctx).
		Where("schema_id = ? AND is_active = ?", schemaID, true).
		Find(&backends).Error
	
	if err != nil {
		return nil, fmt.Errorf("failed to get backends using schema: %w", err)
	}
	
	return backends, nil
}

// cacheSchema stores a schema in Redis cache
func (r *SchemaRegistry) cacheSchema(ctx context.Context, schema *models.SchemaVersion) error {
	if r.cache == nil {
		return nil
	}
	
	data, err := json.Marshal(schema)
	if err != nil {
		return err
	}
	
	cacheKey := r.getSchemaCacheKey(schema.ServiceName, schema.Version)
	return r.cache.Set(ctx, cacheKey, string(data), 1*time.Hour)
}

// getSchemaCacheKey generates a cache key for a schema
func (r *SchemaRegistry) getSchemaCacheKey(serviceName, version string) string {
	return fmt.Sprintf("schema:%s:%s", serviceName, version)
}

// InvalidateCache removes a schema from cache
func (r *SchemaRegistry) InvalidateCache(ctx context.Context, serviceName, version string) error {
	if r.cache == nil {
		return nil
	}
	
	cacheKey := r.getSchemaCacheKey(serviceName, version)
	return r.cache.Delete(ctx, cacheKey)
}
