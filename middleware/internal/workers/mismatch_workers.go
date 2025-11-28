package workers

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
	"sanrats-middleware/internal/policy"
)

const (
	mismatchQueueKey = "version:mismatch:queue"
	batchSize        = 100
	batchTimeout     = 5 * time.Second
	workerCount      = 4
)

// MismatchAggregator processes mismatch events from the queue and aggregates them
type MismatchAggregator struct {
	db          *gorm.DB
	redisClient *redis.Client
	logger      *zap.Logger
	stopChan    chan struct{}
}

// NewMismatchAggregator creates a new aggregator instance
func NewMismatchAggregator(db *gorm.DB, redisClient *redis.Client) *MismatchAggregator {
	l, _ := zap.NewProduction()
	return &MismatchAggregator{
		db:          db,
		redisClient: redisClient,
		logger:      l,
		stopChan:    make(chan struct{}),
	}
}

// Start begins processing events from the queue
func (ma *MismatchAggregator) Start(ctx context.Context) error {
	ma.logger.Info("Starting mismatch aggregator workers",
		zap.Int("worker_count", workerCount),
	)

	// Start multiple worker goroutines for parallel processing
	for i := 0; i < workerCount; i++ {
		go ma.worker(ctx, i)
	}

	// Wait for stop signal
	<-ma.stopChan
	ma.logger.Info("Mismatch aggregator stopped")
	return nil
}

// Stop gracefully stops the aggregator
func (ma *MismatchAggregator) Stop() {
	close(ma.stopChan)
}

// worker processes events from the queue
func (ma *MismatchAggregator) worker(ctx context.Context, workerID int) {
	logger := ma.logger.With(zap.Int("worker_id", workerID))
	logger.Info("Worker started")

	batch := make(map[string]*models.VersionMismatch)
	batchTimer := time.NewTimer(batchTimeout)

	for {
		select {
		case <-ma.stopChan:
			// Flush remaining batch before stopping
			ma.flushBatch(ctx, batch)
			logger.Info("Worker stopped")
			return

		case <-batchTimer.C:
			// Timeout reached - flush batch
			if len(batch) > 0 {
				ma.flushBatch(ctx, batch)
				batch = make(map[string]*models.VersionMismatch)
			}
			batchTimer.Reset(batchTimeout)

		default:
			// Try to pop event from queue (non-blocking with timeout)
			result, err := ma.redisClient.BRPop(ctx, 100*time.Millisecond, mismatchQueueKey).Result()
			if err == redis.Nil {
				// No events available - continue
				continue
			}
			if err != nil {
				logger.Error("Failed to pop from queue", zap.Error(err))
				time.Sleep(1 * time.Second)
				continue
			}

			// Parse event (result[0] is key, result[1] is value)
			var event models.MismatchEvent
			if err := json.Unmarshal([]byte(result[1]), &event); err != nil {
				logger.Error("Failed to unmarshal event",
					zap.Error(err),
					zap.String("data", result[1]),
				)
				continue
			}

			// Aggregate event into batch
			ma.aggregateEvent(&event, batch)

			// Flush if batch is full
			if len(batch) >= batchSize {
				ma.flushBatch(ctx, batch)
				batch = make(map[string]*models.VersionMismatch)
				batchTimer.Reset(batchTimeout)
			}
		}
	}
}

// aggregateEvent adds event to the batch, merging with existing entries
func (ma *MismatchAggregator) aggregateEvent(event *models.MismatchEvent, batch map[string]*models.VersionMismatch) {
	key := event.MismatchKey()

	if existing, found := batch[key]; found {
		// Update existing entry
		existing.OccurrenceCount++
		if event.Timestamp.After(existing.LastOccurrence) {
			existing.LastOccurrence = event.Timestamp
		}
		if event.Timestamp.Before(existing.FirstOccurrence) {
			existing.FirstOccurrence = event.Timestamp
		}
	} else {
		// Create new entry
		batch[key] = &models.VersionMismatch{
			TenantID:         event.TenantID,
			CustomizationID:  event.CustomizationID,
			ExpectedVersion:  event.ExpectedVersion,
			RequestedVersion: event.RequestedVersion,
			Endpoint:         event.Endpoint,
			HTTPMethod:       event.HTTPMethod,
			FirstOccurrence:  event.Timestamp,
			LastOccurrence:   event.Timestamp,
			OccurrenceCount:  1,
			Severity:         ma.calculateSeverity(event),
			ResolutionStatus: "UNRESOLVED",
		}
	}
}

// calculateSeverity determines severity based on version difference
func (ma *MismatchAggregator) calculateSeverity(event *models.MismatchEvent) string {
	// Simple heuristic - can be enhanced with schema analysis
	// Major version change = CRITICAL
	// Minor version change = HIGH
	// Patch version change = MEDIUM

	if event.ExpectedVersion[0:2] != event.RequestedVersion[0:2] {
		return "CRITICAL" // Major version mismatch
	}
	if event.ExpectedVersion[0:3] != event.RequestedVersion[0:3] {
		return "HIGH" // Minor version mismatch
	}
	return "MEDIUM" // Patch or same version
}

// flushBatch writes aggregated mismatches to database
func (ma *MismatchAggregator) flushBatch(ctx context.Context, batch map[string]*models.VersionMismatch) {
	if len(batch) == 0 {
		return
	}

	start := time.Now()
	ma.logger.Info("Flushing mismatch batch",
		zap.Int("batch_size", len(batch)),
	)

	// Record batch size metric
	observability.RecordMismatchBatchSize(float64(len(batch)))

	// Use transaction for batch upsert
	err := ma.db.WithContext(ctx).Transaction(func(tx *gorm.DB) error {
		for _, mismatch := range batch {
			// Try to find existing record
			var existing models.VersionMismatch
			err := tx.Where(
				"tenant_id = ? AND customization_id = ? AND expected_version = ? AND requested_version = ? AND endpoint = ? AND http_method = ?",
				mismatch.TenantID,
				mismatch.CustomizationID,
				mismatch.ExpectedVersion,
				mismatch.RequestedVersion,
				mismatch.Endpoint,
				mismatch.HTTPMethod,
			).First(&existing).Error

			if err == gorm.ErrRecordNotFound {
				// Create new record
				if err := tx.Create(mismatch).Error; err != nil {
					return fmt.Errorf("failed to create mismatch: %w", err)
				}
			} else if err != nil {
				return fmt.Errorf("failed to query existing mismatch: %w", err)
			} else {
				// Update existing record
				updates := map[string]interface{}{
					"occurrence_count": gorm.Expr("occurrence_count + ?", mismatch.OccurrenceCount),
					"last_occurrence":  mismatch.LastOccurrence,
				}

				// Update first occurrence if earlier
				if mismatch.FirstOccurrence.Before(existing.FirstOccurrence) {
					updates["first_occurrence"] = mismatch.FirstOccurrence
				}

				if err := tx.Model(&existing).Updates(updates).Error; err != nil {
					return fmt.Errorf("failed to update mismatch: %w", err)
				}
			}
		}
		return nil
	})

	if err != nil {
		ma.logger.Error("Failed to flush batch",
			zap.Error(err),
			zap.Int("batch_size", len(batch)),
		)
	} else {
		duration := time.Since(start)
		ma.logger.Info("Batch flushed successfully",
			zap.Int("records", len(batch)),
			zap.Duration("duration", duration),
		)
		
		// Record processing duration metric
		observability.RecordMismatchProcessingDuration(duration.Seconds())
	}
}

// CacheWarmer periodically refreshes the version binding cache
type CacheWarmer struct {
	detector *policy.VersionMismatchDetector
	logger   *zap.Logger
	interval time.Duration
	stopChan chan struct{}
}

// NewCacheWarmer creates a new cache warmer instance
func NewCacheWarmer(detector *policy.VersionMismatchDetector, interval time.Duration) *CacheWarmer {
	l, _ := zap.NewProduction()
	return &CacheWarmer{
		detector: detector,
		logger:   l,
		interval: interval,
		stopChan: make(chan struct{}),
	}
}

// Start begins periodic cache warming
func (cw *CacheWarmer) Start(ctx context.Context) error {
	cw.logger.Info("Starting cache warmer",
		zap.Duration("interval", cw.interval),
	)

	// Initial warm-up
	if err := cw.detector.WarmCache(ctx); err != nil {
		cw.logger.Error("Initial cache warm failed", zap.Error(err))
	}

	ticker := time.NewTicker(cw.interval)
	defer ticker.Stop()

	for {
		select {
		case <-cw.stopChan:
			cw.logger.Info("Cache warmer stopped")
			return nil

		case <-ticker.C:
			cw.logger.Debug("Running periodic cache warm")
			if err := cw.detector.WarmCache(ctx); err != nil {
				cw.logger.Error("Periodic cache warm failed", zap.Error(err))
			}
		}
	}
}

// Stop gracefully stops the cache warmer
func (cw *CacheWarmer) Stop() {
	close(cw.stopChan)
}
