package gateway

import (
	"fmt"
	"net/http"
	"strconv"
	"time"

	"sanrats-middleware/internal/models"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

type TenantObservabilityHandler struct {
	db     *gorm.DB
	logger *zap.Logger
}

func NewTenantObservabilityHandler(db *gorm.DB, logger *zap.Logger) *TenantObservabilityHandler {
	return &TenantObservabilityHandler{
		db:     db,
		logger: logger,
	}
}

// GetTenantOverview returns comprehensive overview for a tenant
func (h *TenantObservabilityHandler) GetTenantOverview(c *gin.Context) {
	tenantID := c.Param("tenant_id")
	hours := c.DefaultQuery("hours", "24")

	overview := gin.H{
		"tenant_id": tenantID,
		"timestamp": time.Now(),
	}

	// Request statistics
	var requestStats struct {
		TotalRequests   int64   `json:"total_requests"`
		SuccessRequests int64   `json:"success_requests"`
		ErrorRequests   int64   `json:"error_requests"`
		AvgLatencyMs    float64 `json:"avg_latency_ms"`
		MaxLatencyMs    float64 `json:"max_latency_ms"`
	}

	h.db.Table("metrics_logs").
		Select(`
			COUNT(*) as total_requests,
			COUNT(CASE WHEN status = 'success' THEN 1 END) as success_requests,
			COUNT(CASE WHEN status = 'error' THEN 1 END) as error_requests,
			AVG(value) as avg_latency_ms,
			MAX(value) as max_latency_ms
		`).
		Where("tenant_id = ?", tenantID).
		Where(fmt.Sprintf("timestamp > NOW() - INTERVAL '%s hours'", hours)).
		Where("metric_type IN ?", []string{"request", "latency"}).
		Scan(&requestStats)

	overview["request_stats"] = requestStats

	// Customization usage
	var customizationStats []struct {
		CustomizationID string `json:"customization_id"`
		RequestCount    int64  `json:"request_count"`
		ErrorCount      int64  `json:"error_count"`
		LastUsed        time.Time `json:"last_used"`
	}

	h.db.Table("metrics_logs").
		Select(`
			customization_id,
			COUNT(*) as request_count,
			COUNT(CASE WHEN status = 'error' THEN 1 END) as error_count,
			MAX(timestamp) as last_used
		`).
		Where("tenant_id = ?", tenantID).
		Where("customization_id IS NOT NULL AND customization_id != ''").
		Where(fmt.Sprintf("timestamp > NOW() - INTERVAL '%s hours'", hours)).
		Group("customization_id").
		Order("request_count DESC").
		Scan(&customizationStats)

	overview["customization_stats"] = customizationStats

	// Policy enforcement stats
	var policyStats struct {
		TotalEvaluations   int64 `json:"total_evaluations"`
		AllowedRequests    int64 `json:"allowed_requests"`
		DeniedRequests     int64 `json:"denied_requests"`
		PolicyViolations   int64 `json:"policy_violations"`
	}

	h.db.Table("policy_resolution_logs").
		Select(`
			COUNT(*) as total_evaluations,
			COUNT(CASE WHEN result = 'allow' THEN 1 END) as allowed_requests,
			COUNT(CASE WHEN result = 'deny' THEN 1 END) as denied_requests
		`).
		Where("tenant_id = ?", tenantID).
		Where(fmt.Sprintf("resolved_at > NOW() - INTERVAL '%s hours'", hours)).
		Scan(&policyStats)

	h.db.Table("policy_violations").
		Where("tenant_id = ?", tenantID).
		Where(fmt.Sprintf("created_at > NOW() - INTERVAL '%s hours'", hours)).
		Count(&policyStats.PolicyViolations)

	overview["policy_stats"] = policyStats

	// Active policies
	var activePolicies []struct {
		PolicyName      string `json:"policy_name"`
		CustomizationID string `json:"customization_id"`
		IsDefault       bool   `json:"is_default"`
		Priority        int    `json:"priority"`
	}

	h.db.Table("tenant_policy_bindings tpb").
		Select(`
			pv.name as policy_name,
			tpb.customization_id,
			tpb.is_default,
			tpb.priority
		`).
		Joins("JOIN policy_versions pv ON tpb.generated_policy_id = pv.id").
		Where("tpb.tenant_id = ?", tenantID).
		Where("tpb.is_active = ?", true).
		Order("tpb.priority DESC").
		Scan(&activePolicies)

	overview["active_policies"] = activePolicies

	c.JSON(http.StatusOK, overview)
}

// GetTenantRequestTraces returns detailed request traces for debugging
func (h *TenantObservabilityHandler) GetTenantRequestTraces(c *gin.Context) {
	tenantID := c.Param("tenant_id")
	customizationID := c.Query("customization_id")
	status := c.Query("status")
	limitStr := c.DefaultQuery("limit", "100")

	// Convert limit to int
	limitInt := 100
	if l, err := strconv.Atoi(limitStr); err == nil && l > 0 {
		limitInt = l
	}

	var traces []struct {
		RequestID       string    `json:"request_id"`
		Timestamp       time.Time `json:"timestamp"`
		CustomizationID string    `json:"customization_id"`
		Endpoint        string    `json:"endpoint"`
		Method          string    `json:"method"`
		Status          string    `json:"status"`
		LatencyMs       float64   `json:"latency_ms"`
		PolicyResult    string    `json:"policy_result"`
		ErrorMessage    string    `json:"error_message"`
		UserAgent       string    `json:"user_agent"`
		ClientIP        string    `json:"client_ip"`
	}

	query := h.db.Table("metrics_logs ml").
		Select(`
			ml.request_id,
			ml.timestamp,
			ml.customization_id,
			ml.endpoint,
			ml.additional_data->>'method' as method,
			ml.status,
			ml.value as latency_ms,
			ml.additional_data->>'policy_result' as policy_result,
			ml.error_message,
			ml.additional_data->>'user_agent' as user_agent,
			ml.additional_data->>'client_ip' as client_ip
		`).
		Where("ml.tenant_id = ?", tenantID).
		Order("ml.timestamp DESC").
		Limit(limitInt)

	if customizationID != "" {
		query = query.Where("ml.customization_id = ?", customizationID)
	}

	if status != "" {
		query = query.Where("ml.status = ?", status)
	}

	if err := query.Scan(&traces).Error; err != nil {
		h.logger.Error("Failed to get tenant request traces", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error": "Failed to retrieve request traces",
		})
		return
	}

	c.JSON(http.StatusOK, traces)
}

// GetTenantPolicyActivity returns policy enforcement activity
func (h *TenantObservabilityHandler) GetTenantPolicyActivity(c *gin.Context) {
	tenantID := c.Param("tenant_id")
	hours := c.DefaultQuery("hours", "24")

	var activities []struct {
		ResolvedAt      time.Time `json:"resolved_at"`
		RequestID       string    `json:"request_id"`
		CustomizationID string    `json:"customization_id"`
		Path            string    `json:"path"`
		Method          string    `json:"method"`
		PoliciesCount   int       `json:"policies_count"`
		Result          string    `json:"result"`
		EvaluationMs    float64   `json:"evaluation_ms"`
		Reason          string    `json:"reason"`
	}

	if err := h.db.Table("policy_resolution_logs").
		Where("tenant_id = ?", tenantID).
		Where(fmt.Sprintf("resolved_at > NOW() - INTERVAL '%s hours'", hours)).
		Order("resolved_at DESC").
		Limit(100).
		Scan(&activities).Error; err != nil {
		h.logger.Error("Failed to get policy activity", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error": "Failed to retrieve policy activity",
		})
		return
	}

	c.JSON(http.StatusOK, activities)
}

// GetTenantPolicyViolations returns policy violations with details
func (h *TenantObservabilityHandler) GetTenantPolicyViolations(c *gin.Context) {
	tenantID := c.Param("tenant_id")
	customizationID := c.Query("customization_id")
	violationType := c.Query("violation_type")

	var violations []models.PolicyViolation

	query := h.db.Model(&models.PolicyViolation{}).
		Where("tenant_id = ?", tenantID).
		Order("created_at DESC")

	if customizationID != "" {
		query = query.Where("request_headers->>'X-Customization-ID' = ?", customizationID)
	}

	if violationType != "" {
		query = query.Where("violation_type = ?", violationType)
	}

	if err := query.Limit(100).Find(&violations).Error; err != nil {
		h.logger.Error("Failed to get policy violations", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error": "Failed to retrieve policy violations",
		})
		return
	}

	c.JSON(http.StatusOK, violations)
}

// GetTenantMiddlewareFlow returns the middleware execution flow for debugging
func (h *TenantObservabilityHandler) GetTenantMiddlewareFlow(c *gin.Context) {
	tenantID := c.Param("tenant_id")
	requestID := c.Query("request_id")

	if requestID == "" {
		c.JSON(http.StatusBadRequest, gin.H{
			"error": "request_id query parameter is required",
		})
		return
	}

	// Get all middleware execution logs for this request
	var logs []struct {
		Timestamp       time.Time              `json:"timestamp"`
		Stage           string                 `json:"stage"`
		Details         map[string]interface{} `json:"details"`
		DurationMs      float64                `json:"duration_ms"`
		Status          string                 `json:"status"`
	}

	h.db.Table("metrics_logs").
		Select(`
			timestamp,
			additional_data->>'stage' as stage,
			additional_data as details,
			value as duration_ms,
			status
		`).
		Where("tenant_id = ?", tenantID).
		Where("request_id = ?", requestID).
		Order("timestamp ASC").
		Scan(&logs)

	// Get policy resolution for this request (if exists in metrics)
	var policyMetrics []models.MetricsLog
	h.db.Where("tenant_id = ? AND request_id = ? AND metric_type = ?", tenantID, requestID, "policy_evaluation").
		Find(&policyMetrics)

	// Get any violations for this request
	var violations []models.PolicyViolation
	h.db.Where("tenant_id = ? AND request_id = ?", tenantID, requestID).
		Find(&violations)

	response := gin.H{
		"request_id":      requestID,
		"tenant_id":       tenantID,
		"middleware_flow": logs,
		"policy_metrics":  policyMetrics,
		"violations":      violations,
	}

	c.JSON(http.StatusOK, response)
}

// GetTenantCustomizationComparison compares performance between customizations
func (h *TenantObservabilityHandler) GetTenantCustomizationComparison(c *gin.Context) {
	tenantID := c.Param("tenant_id")
	hours := c.DefaultQuery("hours", "24")

	var comparison []struct {
		CustomizationID  string  `json:"customization_id"`
		RequestCount     int64   `json:"request_count"`
		AvgLatencyMs     float64 `json:"avg_latency_ms"`
		ErrorRate        float64 `json:"error_rate"`
		PolicyDenialRate float64 `json:"policy_denial_rate"`
		UniqueEndpoints  int64   `json:"unique_endpoints"`
	}

	h.db.Raw(`
		SELECT 
			COALESCE(ml.customization_id, 'default') as customization_id,
			COUNT(*) as request_count,
			AVG(ml.value) as avg_latency_ms,
			(COUNT(CASE WHEN ml.status = 'error' THEN 1 END)::float / NULLIF(COUNT(*), 0)) * 100 as error_rate,
			(SELECT COUNT(*)::float / NULLIF(COUNT(*), 0) * 100 
				FROM policy_resolution_logs prl 
				WHERE prl.tenant_id = ml.tenant_id 
				AND prl.customization_id = ml.customization_id 
				AND prl.result = 'deny'
				AND prl.resolved_at > NOW() - INTERVAL ? || ' hours'
			) as policy_denial_rate,
			COUNT(DISTINCT ml.endpoint) as unique_endpoints
		FROM metrics_logs ml
		WHERE ml.tenant_id = ?
		AND ml.timestamp > NOW() - INTERVAL ? || ' hours'
		AND ml.metric_type = 'request'
		GROUP BY ml.customization_id
		ORDER BY request_count DESC
	`, hours, tenantID, hours).Scan(&comparison)

	c.JSON(http.StatusOK, comparison)
}

// GetTenantsList returns all tenants with their activity summary
func (h *TenantObservabilityHandler) GetTenantsList(c *gin.Context) {
	hours := c.DefaultQuery("hours", "24")

	var tenants []struct {
		TenantID             string    `json:"tenant_id"`
		TenantName           string    `json:"tenant_name"`
		RequestCount         int64     `json:"request_count"`
		CustomizationCount   int64     `json:"customization_count"`
		ActivePoliciesCount  int64     `json:"active_policies_count"`
		ErrorCount           int64     `json:"error_count"`
		ViolationCount       int64     `json:"violation_count"`
		LastActivity         time.Time `json:"last_activity"`
	}

	h.db.Raw(`
		SELECT 
			tc.tenant_id,
			tc.tenant_name,
			COALESCE(ml.request_count, 0) as request_count,
			COALESCE(ml.customization_count, 0) as customization_count,
			COALESCE(pb.active_policies_count, 0) as active_policies_count,
			COALESCE(ml.error_count, 0) as error_count,
			COALESCE(pv.violation_count, 0) as violation_count,
			ml.last_activity
		FROM tenant_configs tc
		LEFT JOIN (
			SELECT 
				tenant_id,
				COUNT(*) as request_count,
				COUNT(DISTINCT customization_id) as customization_count,
				COUNT(CASE WHEN status = 'error' THEN 1 END) as error_count,
				MAX(timestamp) as last_activity
			FROM metrics_logs
			WHERE timestamp > NOW() - INTERVAL ? || ' hours'
			GROUP BY tenant_id
		) ml ON tc.tenant_id = ml.tenant_id
		LEFT JOIN (
			SELECT 
				tenant_id,
				COUNT(*) as active_policies_count
			FROM tenant_policy_bindings
			WHERE is_active = true
			GROUP BY tenant_id
		) pb ON tc.tenant_id = pb.tenant_id
		LEFT JOIN (
			SELECT 
				tenant_id,
				COUNT(*) as violation_count
			FROM policy_violations
			WHERE created_at > NOW() - INTERVAL ? || ' hours'
			GROUP BY tenant_id
		) pv ON tc.tenant_id = pv.tenant_id
		ORDER BY ml.last_activity DESC NULLS LAST
	`, hours, hours).Scan(&tenants)

	c.JSON(http.StatusOK, tenants)
}

// GetCustomizationDetails returns detailed information about a specific customization
func (h *TenantObservabilityHandler) GetCustomizationDetails(c *gin.Context) {
	tenantID := c.Param("tenant_id")
	customizationID := c.Param("customization_id")

	details := gin.H{
		"tenant_id":        tenantID,
		"customization_id": customizationID,
	}

	// Customization config
	var customization models.TenantCustomization
	if err := h.db.Where("tenant_id = ? AND customization_id = ?", tenantID, customizationID).
		First(&customization).Error; err != nil {
		if err != gorm.ErrRecordNotFound {
			h.logger.Error("Failed to get customization", zap.Error(err))
		}
	} else {
		details["customization"] = customization
	}

	// Policies specific to this customization
	var policies []struct {
		PolicyName string `json:"policy_name"`
		Version    string `json:"version"`
		Priority   int    `json:"priority"`
		IsActive   bool   `json:"is_active"`
	}

	h.db.Table("tenant_policy_bindings tpb").
		Select("pv.name as policy_name, pv.version, tpb.priority, tpb.is_active").
		Joins("JOIN policy_versions pv ON tpb.generated_policy_id = pv.id").
		Where("tpb.tenant_id = ? AND tpb.customization_id = ?", tenantID, customizationID).
		Scan(&policies)

	details["policies"] = policies

	// Recent requests
	var recentRequests []struct {
		Timestamp    time.Time `json:"timestamp"`
		Endpoint     string    `json:"endpoint"`
		Status       string    `json:"status"`
		LatencyMs    float64   `json:"latency_ms"`
		PolicyResult string    `json:"policy_result"`
	}

	h.db.Table("metrics_logs").
		Select(`
			timestamp,
			endpoint,
			status,
			value as latency_ms,
			additional_data->>'policy_result' as policy_result
		`).
		Where("tenant_id = ? AND customization_id = ?", tenantID, customizationID).
		Order("timestamp DESC").
		Limit(50).
		Scan(&recentRequests)

	details["recent_requests"] = recentRequests

	c.JSON(http.StatusOK, details)
}
