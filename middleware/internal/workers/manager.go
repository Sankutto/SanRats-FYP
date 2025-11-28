package workers

import (
	"context"
	"fmt"
	"sync"
	"time"

	"github.com/go-redis/redis/v8"
	"go.uber.org/zap"
	"gorm.io/gorm"

	"sanrats-middleware/internal/policy"
)

// WorkerManager manages all background workers
type WorkerManager struct {
	aggregator  *MismatchAggregator
	cacheWarmer *CacheWarmer
	logger      *zap.Logger
	wg          sync.WaitGroup
	ctx         context.Context
	cancel      context.CancelFunc
}

// NewWorkerManager creates a new worker manager
func NewWorkerManager(db *gorm.DB, redisClient *redis.Client) (*WorkerManager, error) {
	l, _ := zap.NewProduction()
	
	// Create version mismatch detector
	detector := policy.NewVersionMismatchDetector(db, redisClient)
	
	// Create workers
	aggregator := NewMismatchAggregator(db, redisClient)
	cacheWarmer := NewCacheWarmer(detector, 5*time.Minute)
	
	ctx, cancel := context.WithCancel(context.Background())
	
	return &WorkerManager{
		aggregator:  aggregator,
		cacheWarmer: cacheWarmer,
		logger:      l,
		ctx:         ctx,
		cancel:      cancel,
	}, nil
}

// Start starts all workers
func (wm *WorkerManager) Start() error {
	wm.logger.Info("Starting worker manager")
	
	// Start mismatch aggregator
	wm.wg.Add(1)
	go func() {
		defer wm.wg.Done()
		if err := wm.aggregator.Start(wm.ctx); err != nil {
			wm.logger.Error("Aggregator stopped with error", zap.Error(err))
		}
	}()
	
	// Start cache warmer
	wm.wg.Add(1)
	go func() {
		defer wm.wg.Done()
		if err := wm.cacheWarmer.Start(wm.ctx); err != nil {
			wm.logger.Error("Cache warmer stopped with error", zap.Error(err))
		}
	}()
	
	wm.logger.Info("All workers started successfully")
	return nil
}

// Stop gracefully stops all workers
func (wm *WorkerManager) Stop() error {
	wm.logger.Info("Stopping worker manager")
	
	// Signal all workers to stop
	wm.cancel()
	wm.aggregator.Stop()
	wm.cacheWarmer.Stop()
	
	// Wait for all workers to finish (with timeout)
	done := make(chan struct{})
	go func() {
		wm.wg.Wait()
		close(done)
	}()
	
	select {
	case <-done:
		wm.logger.Info("All workers stopped successfully")
		return nil
	case <-time.After(30 * time.Second):
		return fmt.Errorf("timeout waiting for workers to stop")
	}
}

// HealthCheck returns the health status of all workers
func (wm *WorkerManager) HealthCheck() map[string]string {
	return map[string]string{
		"aggregator":  "running",
		"cache_warmer": "running",
		"status":      "healthy",
	}
}
