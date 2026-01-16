package policy

import (
	"context"
	"encoding/json"
	"fmt"
	"time"

	"github.com/go-redis/redis/v8"
	"go.uber.org/zap"
	"gorm.io/gorm"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/internal/observability"
)

const (
	// Redis key prefixes
	bindingCachePrefix = "version:binding:"
	mismatchQueueKey   = "version:mismatch:queue"

	// Cache TTL
	bindingCacheTTL = 5 * time.Minute

	// Performance thresholds
	maxCacheLookupTime = 3 * time.Millisecond
)

// VersionMismatchDetector provides scalable runtime version mismatch detection
type VersionMismatchDetector struct {
	db          *gorm.DB
	redisClient *redis.Client
	logger      *zap.Logger
}

// NewVersionMismatchDetector creates a new detector instance
func NewVersionMismatchDetector(db *gorm.DB, redisClient *redis.Client) *VersionMismatchDetector {
	l, _ := zap.NewProduction()
	return &VersionMismatchDetector{
		db:          db,
		redisClient: redisClient,
		logger:      l,
	}
}

// CheckVersionMismatch performs O(1) cache lookup for version binding
// This is called in the request path and must be extremely fast (< 3ms)
func (vmd *VersionMismatchDetector) CheckVersionMismatch(ctx context.Context, tenantID, customizationID, requestedVersion, endpoint, httpMethod string) error {
	start := time.Now()
	defer func() {
		duration := time.Since(start)
		if duration > maxCacheLookupTime {
			vmd.logger.Warn("Cache lookup exceeded threshold",
				zap.Duration("duration", duration),
				zap.String("tenant_id", tenantID),
				zap.String("customization_id", customizationID),
			)
		}
	}()

	// O(1) Redis lookup for version binding
	expectedVersion, err := vmd.getCachedBinding(ctx, tenantID, customizationID)
	if err != nil {
		// Cache miss or error - fail open but log for async processing
		vmd.logger.Debug("Cache miss for version binding",
			zap.String("tenant_id", tenantID),
			zap.String("customization_id", customizationID),
			zap.Error(err),
		)
		// Trigger async cache warming
		go vmd.warmCacheAsync(tenantID, customizationID)
		return nil
	}

	// Check for version mismatch
	if expectedVersion != "" && expectedVersion != requestedVersion {
		// Emit mismatch event to queue (async, non-blocking)
		event := models.MismatchEvent{
			TenantID:         tenantID,
			CustomizationID:  customizationID,
			ExpectedVersion:  expectedVersion,
			RequestedVersion: requestedVersion,
			Endpoint:         endpoint,
			HTTPMethod:       httpMethod,
			Timestamp:        time.Now(),
		}

		// Fire-and-forget event emission (does not block request)
		go vmd.emitMismatchEvent(ctx, event)

		// Record metrics
		severity := vmd.calculateSeverity(expectedVersion, requestedVersion)
		observability.RecordVersionMismatch(tenantID, severity)

		vmd.logger.Info("Version mismatch detected",
			zap.String("tenant_id", tenantID),
			zap.String("customization_id", customizationID),
			zap.String("expected_version", expectedVersion),
			zap.String("requested_version", requestedVersion),
			zap.String("endpoint", endpoint),
			zap.String("severity", severity),
		)
	}

	return nil
}

// getCachedBinding retrieves version binding from Redis cache
// Returns empty string if not found, error only for Redis failures
func (vmd *VersionMismatchDetector) getCachedBinding(ctx context.Context, tenantID, customizationID string) (string, error) {
	key := vmd.bindingCacheKey(tenantID, customizationID)

	result, err := vmd.redisClient.Get(ctx, key).Result()
	if err == redis.Nil {
		// Cache miss - not an error condition
		observability.RecordVersionBindingCacheMiss()
		return "", nil
	}
	if err != nil {
		// Redis error - log but don't fail the request
		vmd.logger.Error("Redis GET error",
			zap.Error(err),
			zap.String("key", key),
		)
		observability.RecordVersionBindingCacheMiss()
		return "", err
	}

	observability.RecordVersionBindingCacheHit()
	return result, nil
}

// emitMismatchEvent pushes event to Redis queue for async processing
// This must not block the request - fire and forget
func (vmd *VersionMismatchDetector) emitMismatchEvent(ctx context.Context, event models.MismatchEvent) {
	eventJSON, err := json.Marshal(event)
	if err != nil {
		vmd.logger.Error("Failed to marshal mismatch event",
			zap.Error(err),
			zap.String("tenant_id", event.TenantID),
		)
		return
	}

	// Use Redis List as simple queue (LPUSH for producer, BRPOP for consumer)
	err = vmd.redisClient.LPush(ctx, mismatchQueueKey, eventJSON).Err()
	if err != nil {
		vmd.logger.Error("Failed to push event to queue",
			zap.Error(err),
			zap.String("event", string(eventJSON)),
		)
	}
}

// WarmCache loads version bindings from database into Redis
// This should be called on startup and periodically
func (vmd *VersionMismatchDetector) WarmCache(ctx context.Context) error {
	vmd.logger.Info("Starting cache warming for version bindings")

	var bindings []models.CustomizationVersionBinding
	if err := vmd.db.WithContext(ctx).Find(&bindings).Error; err != nil {
		return fmt.Errorf("failed to load bindings from database: %w", err)
	}

	// Batch SET operations using pipeline
	pipe := vmd.redisClient.Pipeline()
	for _, binding := range bindings {
		key := vmd.bindingCacheKey(binding.TenantID, binding.CustomizationID)
		pipe.Set(ctx, key, binding.ExpectedVersion, bindingCacheTTL)
	}

	_, err := pipe.Exec(ctx)
	if err != nil {
		return fmt.Errorf("failed to execute pipeline: %w", err)
	}

	vmd.logger.Info("Cache warming completed",
		zap.Int("bindings_loaded", len(bindings)),
	)

	return nil
}

// warmCacheAsync loads a single binding into cache (background task)
func (vmd *VersionMismatchDetector) warmCacheAsync(tenantID, customizationID string) {
	ctx := context.Background()

	var binding models.CustomizationVersionBinding
	err := vmd.db.WithContext(ctx).
		Where("tenant_id = ? AND customization_id = ?", tenantID, customizationID).
		First(&binding).Error

	if err != nil {
		if err == gorm.ErrRecordNotFound {
			// No binding exists - this is normal for new customizations
			vmd.logger.Debug("No binding found for customization",
				zap.String("tenant_id", tenantID),
				zap.String("customization_id", customizationID),
			)
			return
		}
		vmd.logger.Error("Failed to load binding from database",
			zap.Error(err),
			zap.String("tenant_id", tenantID),
			zap.String("customization_id", customizationID),
		)
		return
	}

	// Update cache
	key := vmd.bindingCacheKey(binding.TenantID, binding.CustomizationID)
	err = vmd.redisClient.Set(ctx, key, binding.ExpectedVersion, bindingCacheTTL).Err()
	if err != nil {
		vmd.logger.Error("Failed to update cache",
			zap.Error(err),
			zap.String("key", key),
		)
	}
}

// InvalidateCache removes binding from cache (called when binding is updated/deleted)
func (vmd *VersionMismatchDetector) InvalidateCache(ctx context.Context, tenantID, customizationID string) error {
	key := vmd.bindingCacheKey(tenantID, customizationID)
	return vmd.redisClient.Del(ctx, key).Err()
}

// RegisterBinding creates or updates a version binding and updates cache
func (vmd *VersionMismatchDetector) RegisterBinding(ctx context.Context, binding *models.CustomizationVersionBinding) error {
	// Upsert to database
	err := vmd.db.WithContext(ctx).
		Clauses().
		Create(binding).Error

	if err != nil {
		// Try update if insert failed
		err = vmd.db.WithContext(ctx).
			Model(&models.CustomizationVersionBinding{}).
			Where("tenant_id = ? AND customization_id = ?", binding.TenantID, binding.CustomizationID).
			Updates(map[string]interface{}{
				"expected_version":  binding.ExpectedVersion,
				"binding_source":    binding.BindingSource,
				"confidence":        binding.Confidence,
				"last_verified":     binding.LastVerified,
				"verification_data": binding.VerificationData,
			}).Error
	}

	if err != nil {
		return fmt.Errorf("failed to save binding: %w", err)
	}

	// Update cache immediately
	key := vmd.bindingCacheKey(binding.TenantID, binding.CustomizationID)
	err = vmd.redisClient.Set(ctx, key, binding.ExpectedVersion, bindingCacheTTL).Err()
	if err != nil {
		vmd.logger.Error("Failed to update cache after binding registration",
			zap.Error(err),
			zap.String("tenant_id", binding.TenantID),
			zap.String("customization_id", binding.CustomizationID),
		)
	}

	return nil
}

// bindingCacheKey generates Redis key for a version binding
func (vmd *VersionMismatchDetector) bindingCacheKey(tenantID, customizationID string) string {
	return fmt.Sprintf("%s%s:%s", bindingCachePrefix, tenantID, customizationID)
}

// calculateSeverity determines severity based on version difference
func (vmd *VersionMismatchDetector) calculateSeverity(expectedVersion, requestedVersion string) string {
	// Simple heuristic - can be enhanced with schema analysis
	// Major version change = CRITICAL
	// Minor version change = HIGH
	// Patch version change = MEDIUM

	if len(expectedVersion) >= 2 && len(requestedVersion) >= 2 {
		if expectedVersion[0:2] != requestedVersion[0:2] {
			return "CRITICAL" // Major version mismatch
		}
	}
	if len(expectedVersion) >= 3 && len(requestedVersion) >= 3 {
		if expectedVersion[0:3] != requestedVersion[0:3] {
			return "HIGH" // Minor version mismatch
		}
	}
	return "MEDIUM" // Patch or same version
}

// GetMismatchStats returns statistics about version mismatches for a tenant
func (vmd *VersionMismatchDetector) GetMismatchStats(ctx context.Context, tenantID string) (map[string]interface{}, error) {
	var stats struct {
		TotalMismatches      int64
		UnresolvedCount      int64
		CriticalCount        int64
		UniqueCustomizations int64
	}

	// Total mismatches
	if err := vmd.db.WithContext(ctx).
		Model(&models.VersionMismatch{}).
		Where("tenant_id = ?", tenantID).
		Count(&stats.TotalMismatches).Error; err != nil {
		return nil, err
	}

	// Unresolved mismatches
	if err := vmd.db.WithContext(ctx).
		Model(&models.VersionMismatch{}).
		Where("tenant_id = ? AND resolution_status IN (?)", tenantID, []string{"UNRESOLVED", "ACKNOWLEDGED"}).
		Count(&stats.UnresolvedCount).Error; err != nil {
		return nil, err
	}

	// Critical severity count
	if err := vmd.db.WithContext(ctx).
		Model(&models.VersionMismatch{}).
		Where("tenant_id = ? AND severity = ?", tenantID, "CRITICAL").
		Count(&stats.CriticalCount).Error; err != nil {
		return nil, err
	}

	// Unique customizations with mismatches
	if err := vmd.db.WithContext(ctx).
		Model(&models.VersionMismatch{}).
		Where("tenant_id = ?", tenantID).
		Distinct("customization_id").
		Count(&stats.UniqueCustomizations).Error; err != nil {
		return nil, err
	}

	return map[string]interface{}{
		"total_mismatches":      stats.TotalMismatches,
		"unresolved_count":      stats.UnresolvedCount,
		"critical_count":        stats.CriticalCount,
		"unique_customizations": stats.UniqueCustomizations,
	}, nil
}
