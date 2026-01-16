package gateway

import (
	"fmt"
	"net/http"
	"time"

	"sanrats-middleware/internal/models"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

type ObservabilityHandler struct {
	db     *gorm.DB
	logger *zap.Logger
}

func NewObservabilityHandler(db *gorm.DB, logger *zap.Logger) *ObservabilityHandler {
	return &ObservabilityHandler{
		db:     db,
		logger: logger,
	}
}

// GetMetricsSummary returns aggregated metrics for a tenant
func (h *ObservabilityHandler) GetMetricsSummary(c *gin.Context) {
	tenantID := c.Query("tenant_id")
	hours := c.DefaultQuery("hours", "24")

	var results []struct {
		MetricType string  `json:"metric_type"`
		TotalCount int64   `json:"total_count"`
		AvgValue   float64 `json:"avg_value"`
		MaxValue   float64 `json:"max_value"`
		ErrorCount int64   `json:"error_count"`
	}

	query := h.db.Table("metrics_logs").
		Select(`
			metric_type,
			COUNT(*) as total_count,
			AVG(value) as avg_value,
			MAX(value) as max_value,
			COUNT(CASE WHEN status = 'error' THEN 1 END) as error_count
		`).
		Where(fmt.Sprintf("timestamp > NOW() - INTERVAL '%s hours'", hours)).
		Group("metric_type")

	if tenantID != "" {
		query = query.Where("tenant_id = ?", tenantID)
	}

	if err := query.Scan(&results).Error; err != nil {
		h.logger.Error("Failed to get metrics summary", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error": "Failed to retrieve metrics summary",
		})
		return
	}

	c.JSON(http.StatusOK, results)
}

// GetSystemHealth returns current system health status
func (h *ObservabilityHandler) GetSystemHealth(c *gin.Context) {
	var healthRecords []models.SystemHealth

	if err := h.db.Find(&healthRecords).Error; err != nil {
		h.logger.Error("Failed to get system health", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error": "Failed to retrieve system health",
		})
		return
	}

	c.JSON(http.StatusOK, healthRecords)
}

// GetTenantCustomizations returns all customizations for a tenant
func (h *ObservabilityHandler) GetTenantCustomizations(c *gin.Context) {
	tenantID := c.Param("tenant_id")

	var customizations []models.TenantCustomization

	if err := h.db.Where("tenant_id = ?", tenantID).
		Order("priority DESC, created_at DESC").
		Find(&customizations).Error; err != nil {
		h.logger.Error("Failed to get tenant customizations", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error": "Failed to retrieve customizations",
		})
		return
	}

	c.JSON(http.StatusOK, customizations)
}

// GetCustomizationPerformance returns performance metrics for customizations
func (h *ObservabilityHandler) GetCustomizationPerformance(c *gin.Context) {
	tenantID := c.Query("tenant_id")

	var results []struct {
		TenantID            string     `json:"tenant_id"`
		CustomizationID     string     `json:"customization_id"`
		CustomizationName   string     `json:"customization_name"`
		ServiceName         string     `json:"service_name"`
		ExecutionCount      int64      `json:"execution_count"`
		AverageLatencyMs    float64    `json:"average_latency_ms"`
		ErrorCount          int64      `json:"error_count"`
		ErrorRatePercentage float64    `json:"error_rate_percentage"`
		LastExecutedAt      *time.Time `json:"last_executed_at"`
		IsActive            bool       `json:"is_active"`
	}

	query := h.db.Table("v_customization_performance")

	if tenantID != "" {
		query = query.Where("tenant_id = ?", tenantID)
	}

	if err := query.Scan(&results).Error; err != nil {
		h.logger.Error("Failed to get customization performance", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error": "Failed to retrieve performance metrics",
		})
		return
	}

	c.JSON(http.StatusOK, results)
}

// GetRecentMetrics returns recent metrics logs
func (h *ObservabilityHandler) GetRecentMetrics(c *gin.Context) {
	tenantID := c.Query("tenant_id")
	metricType := c.Query("metric_type")

	var metrics []models.MetricsLog

	query := h.db.Model(&models.MetricsLog{}).
		Order("timestamp DESC").
		Limit(100)

	if tenantID != "" {
		query = query.Where("tenant_id = ?", tenantID)
	}

	if metricType != "" {
		query = query.Where("metric_type = ?", metricType)
	}

	if err := query.Limit(100).Find(&metrics).Error; err != nil {
		h.logger.Error("Failed to get recent metrics", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error": "Failed to retrieve metrics",
		})
		return
	}

	c.JSON(http.StatusOK, metrics)
}

// GetTimeSeriesMetrics returns time-series data for charts
func (h *ObservabilityHandler) GetTimeSeriesMetrics(c *gin.Context) {
	tenantID := c.Query("tenant_id")
	metricType := c.Query("metric_type")
	hours := c.DefaultQuery("hours", "24")
	interval := c.DefaultQuery("interval", "hour") // hour or minute

	var results []struct {
		Timestamp  time.Time `json:"timestamp"`
		MetricType string    `json:"metric_type"`
		AvgValue   float64   `json:"avg_value"`
		MaxValue   float64   `json:"max_value"`
		Count      int64     `json:"count"`
		ErrorCount int64     `json:"error_count"`
	}

	truncFunc := "hour"
	if interval == "minute" {
		truncFunc = "minute"
	}

	query := h.db.Table("metrics_logs").
		Select(fmt.Sprintf(`
			DATE_TRUNC('%s', timestamp) as timestamp,
			metric_type,
			AVG(value) as avg_value,
			MAX(value) as max_value,
			COUNT(*) as count,
			COUNT(CASE WHEN status = 'error' THEN 1 END) as error_count
		`, truncFunc)).
		Where(fmt.Sprintf("timestamp > NOW() - INTERVAL '%s hours'", hours)).
		Group(fmt.Sprintf("DATE_TRUNC('%s', timestamp), metric_type", truncFunc)).
		Order("timestamp DESC")

	if tenantID != "" {
		query = query.Where("tenant_id = ?", tenantID)
	}

	if metricType != "" {
		query = query.Where("metric_type = ?", metricType)
	}

	if err := query.Scan(&results).Error; err != nil {
		h.logger.Error("Failed to get time series metrics", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error": "Failed to retrieve time series data",
		})
		return
	}

	c.JSON(http.StatusOK, results)
}

// GetErrorLogs returns recent error logs
func (h *ObservabilityHandler) GetErrorLogs(c *gin.Context) {
	tenantID := c.Query("tenant_id")

	var metrics []models.MetricsLog

	query := h.db.Model(&models.MetricsLog{}).
		Where("status = ?", "error").
		Order("timestamp DESC")

	if tenantID != "" {
		query = query.Where("tenant_id = ?", tenantID)
	}

	if err := query.Limit(50).Find(&metrics).Error; err != nil {
		h.logger.Error("Failed to get error logs", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error": "Failed to retrieve error logs",
		})
		return
	}

	c.JSON(http.StatusOK, metrics)
}
