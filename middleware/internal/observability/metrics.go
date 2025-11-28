package observability

import (
	"fmt"
	"net/http"

	"github.com/prometheus/client_golang/prometheus"
	"github.com/prometheus/client_golang/prometheus/promhttp"
)

var (
	// HTTP metrics
	httpRequestsTotal = prometheus.NewCounterVec(
		prometheus.CounterOpts{
			Name: "http_requests_total",
			Help: "Total number of HTTP requests",
		},
		[]string{"method", "endpoint", "status"},
	)

	httpRequestDuration = prometheus.NewHistogramVec(
		prometheus.HistogramOpts{
			Name:    "http_request_duration_seconds",
			Help:    "HTTP request duration in seconds",
			Buckets: prometheus.DefBuckets,
		},
		[]string{"method", "endpoint"},
	)

	// Database metrics
	dbConnectionsActive = prometheus.NewGauge(
		prometheus.GaugeOpts{
			Name: "db_connections_active",
			Help: "Number of active database connections",
		},
	)

	// Cache metrics
	cacheHitsTotal = prometheus.NewCounter(
		prometheus.CounterOpts{
			Name: "cache_hits_total",
			Help: "Total number of cache hits",
		},
	)

	cacheMissesTotal = prometheus.NewCounter(
		prometheus.CounterOpts{
			Name: "cache_misses_total",
			Help: "Total number of cache misses",
		},
	)

	// Version mismatch detection metrics
	versionMismatchDetections = prometheus.NewCounterVec(
		prometheus.CounterOpts{
			Name: "version_mismatch_detections_total",
			Help: "Total number of version mismatches detected",
		},
		[]string{"tenant_id", "severity"},
	)

	versionBindingCacheHits = prometheus.NewCounter(
		prometheus.CounterOpts{
			Name: "version_binding_cache_hits_total",
			Help: "Total number of version binding cache hits",
		},
	)

	versionBindingCacheMisses = prometheus.NewCounter(
		prometheus.CounterOpts{
			Name: "version_binding_cache_misses_total",
			Help: "Total number of version binding cache misses",
		},
	)

	mismatchQueueDepth = prometheus.NewGauge(
		prometheus.GaugeOpts{
			Name: "mismatch_queue_depth",
			Help: "Current depth of the mismatch event queue",
		},
	)

	mismatchProcessingDuration = prometheus.NewHistogram(
		prometheus.HistogramOpts{
			Name:    "mismatch_processing_duration_seconds",
			Help:    "Duration of mismatch event processing in seconds",
			Buckets: []float64{.001, .003, .005, .01, .025, .05, .1, .25, .5, 1},
		},
	)

	mismatchBatchSize = prometheus.NewHistogram(
		prometheus.HistogramOpts{
			Name:    "mismatch_batch_size",
			Help:    "Size of mismatch event batches processed",
			Buckets: []float64{1, 5, 10, 25, 50, 100, 250, 500},
		},
	)

	activeMismatchCount = prometheus.NewGaugeVec(
		prometheus.GaugeOpts{
			Name: "active_mismatches",
			Help: "Number of active (unresolved) version mismatches",
		},
		[]string{"tenant_id", "severity"},
	)
)

// InitMetrics initializes Prometheus metrics
func InitMetrics() error {
	// Register metrics
	metrics := []prometheus.Collector{
		httpRequestsTotal,
		httpRequestDuration,
		dbConnectionsActive,
		cacheHitsTotal,
		cacheMissesTotal,
		versionMismatchDetections,
		versionBindingCacheHits,
		versionBindingCacheMisses,
		mismatchQueueDepth,
		mismatchProcessingDuration,
		mismatchBatchSize,
		activeMismatchCount,
	}

	for _, metric := range metrics {
		if err := prometheus.Register(metric); err != nil {
			if _, ok := err.(prometheus.AlreadyRegisteredError); !ok {
				return fmt.Errorf("failed to register metric: %w", err)
			}
		}
	}

	return nil
}

// MetricsHandler returns an HTTP handler for Prometheus metrics
func MetricsHandler() http.Handler {
	return promhttp.Handler()
}

// RecordHTTPRequest records HTTP request metrics
func RecordHTTPRequest(method, endpoint string, statusCode int, duration float64) {
	httpRequestsTotal.WithLabelValues(method, endpoint, fmt.Sprintf("%d", statusCode)).Inc()
	httpRequestDuration.WithLabelValues(method, endpoint).Observe(duration)
}

// RecordCacheHit records a cache hit
func RecordCacheHit() {
	cacheHitsTotal.Inc()
}

// RecordCacheMiss records a cache miss
func RecordCacheMiss() {
	cacheMissesTotal.Inc()
}

// SetDBConnectionsActive sets the number of active database connections
func SetDBConnectionsActive(count float64) {
	dbConnectionsActive.Set(count)
}

// RecordVersionMismatch records a version mismatch detection
func RecordVersionMismatch(tenantID, severity string) {
	versionMismatchDetections.WithLabelValues(tenantID, severity).Inc()
}

// RecordVersionBindingCacheHit records a cache hit for version binding lookup
func RecordVersionBindingCacheHit() {
	versionBindingCacheHits.Inc()
}

// RecordVersionBindingCacheMiss records a cache miss for version binding lookup
func RecordVersionBindingCacheMiss() {
	versionBindingCacheMisses.Inc()
}

// SetMismatchQueueDepth sets the current depth of the mismatch event queue
func SetMismatchQueueDepth(depth float64) {
	mismatchQueueDepth.Set(depth)
}

// RecordMismatchProcessingDuration records the duration of mismatch event processing
func RecordMismatchProcessingDuration(duration float64) {
	mismatchProcessingDuration.Observe(duration)
}

// RecordMismatchBatchSize records the size of a processed mismatch batch
func RecordMismatchBatchSize(size float64) {
	mismatchBatchSize.Observe(size)
}

// SetActiveMismatchCount sets the number of active (unresolved) mismatches
func SetActiveMismatchCount(tenantID, severity string, count float64) {
	activeMismatchCount.WithLabelValues(tenantID, severity).Set(count)
}
