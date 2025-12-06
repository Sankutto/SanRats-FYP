package gateway

import (
	"encoding/json"
	"time"

	"sanrats-middleware/internal/models"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

// RequestTrackingMiddleware tracks detailed request information for tenant observability
func RequestTrackingMiddleware(db *gorm.DB, logger *zap.Logger) gin.HandlerFunc {
	return func(c *gin.Context) {
		start := time.Now()
		
		// Generate request ID if not exists
		requestID := c.GetString("request_id")
		if requestID == "" {
			requestID = uuid.New().String()
			c.Set("request_id", requestID)
		}

		// Extract tenant context
		tenantID := c.GetString("tenant_id")
		customizationID := c.GetString("customization_id")

		// Process request
		c.Next()

		// Calculate duration
		duration := time.Since(start)

		// Determine status
		status := "success"
		if c.Writer.Status() >= 400 {
			status = "error"
		} else if c.Writer.Status() >= 300 {
			status = "redirect"
		}

		// Build additional data
		additionalData := map[string]interface{}{
			"method":         c.Request.Method,
			"user_agent":     c.Request.UserAgent(),
			"client_ip":      c.ClientIP(),
			"status_code":    c.Writer.Status(),
			"request_size":   c.Request.ContentLength,
			"response_size":  c.Writer.Size(),
			"stage":          "request_complete",
		}

		// Add policy result if available
		if policyResult, exists := c.Get("policy_result"); exists {
			additionalData["policy_result"] = policyResult
		}

		// Add policy metadata if available
		if policiesEvaluated, exists := c.Get("policies_evaluated"); exists {
			additionalData["policies_evaluated"] = policiesEvaluated
		}

		// Add error if present
		errorMessage := ""
		if len(c.Errors) > 0 {
			errorMessage = c.Errors.String()
			additionalData["errors"] = c.Errors.String()
		}

		// Serialize additional data
		additionalDataJSON, _ := json.Marshal(additionalData)

		// Create metrics log
		metricsLog := models.MetricsLog{
			ID:              uuid.New().String(),
			TenantID:        tenantID,
			MetricType:      "request",
			ServiceName:     "gateway",
			Endpoint:        c.Request.URL.Path,
			Value:           float64(duration.Milliseconds()),
			Unit:            "ms",
			Status:          status,
			CustomizationID: customizationID,
			ErrorMessage:    errorMessage,
			RequestID:       requestID,
			AdditionalData:  string(additionalDataJSON),
			Timestamp:       start,
		}

		// Save asynchronously
		go func() {
			if err := db.Create(&metricsLog).Error; err != nil {
				logger.Error("Failed to create metrics log",
					zap.Error(err),
					zap.String("tenant_id", tenantID),
					zap.String("request_id", requestID),
				)
			}
		}()

		// Structured logging
		logger.Info("Request completed",
			zap.String("tenant_id", tenantID),
			zap.String("customization_id", customizationID),
			zap.String("request_id", requestID),
			zap.String("method", c.Request.Method),
			zap.String("path", c.Request.URL.Path),
			zap.Int("status", c.Writer.Status()),
			zap.Duration("duration", duration),
			zap.String("client_ip", c.ClientIP()),
		)
	}
}

// PolicyTrackingMiddleware tracks policy evaluation details
func PolicyTrackingMiddleware(db *gorm.DB, logger *zap.Logger) gin.HandlerFunc {
	return func(c *gin.Context) {
		c.Next()

		// Only track if policy was evaluated
		if policyResult, exists := c.Get("policy_result"); exists {
			tenantID := c.GetString("tenant_id")
			customizationID := c.GetString("customization_id")
			requestID := c.GetString("request_id")

			additionalData := map[string]interface{}{
				"policy_result": policyResult,
				"stage":         "policy_evaluation",
			}

			if policiesEvaluated, exists := c.Get("policies_evaluated"); exists {
				additionalData["policies_evaluated"] = policiesEvaluated
			}

			if evaluationTime, exists := c.Get("policy_evaluation_time"); exists {
				if evalTime, ok := evaluationTime.(time.Duration); ok {
					additionalDataJSON, _ := json.Marshal(additionalData)

					metricsLog := models.MetricsLog{
						ID:              uuid.New().String(),
						TenantID:        tenantID,
						MetricType:      "policy_evaluation",
						ServiceName:     "gateway",
						Endpoint:        c.Request.URL.Path,
						Value:           float64(evalTime.Milliseconds()),
						Unit:            "ms",
						Status:          policyResult.(string),
						CustomizationID: customizationID,
						RequestID:       requestID,
						AdditionalData:  string(additionalDataJSON),
						Timestamp:       time.Now(),
					}

					go func() {
						if err := db.Create(&metricsLog).Error; err != nil {
							logger.Error("Failed to create policy metrics log",
								zap.Error(err),
								zap.String("tenant_id", tenantID),
								zap.String("request_id", requestID),
							)
						}
					}()
				}
			}
		}
	}
}

// CustomizationTrackingMiddleware tracks customization-specific metrics
func CustomizationTrackingMiddleware(db *gorm.DB, logger *zap.Logger) gin.HandlerFunc {
	return func(c *gin.Context) {
		c.Next()

		// Only track if customization is present
		customizationID := c.GetString("customization_id")
		if customizationID == "" {
			return
		}

		tenantID := c.GetString("tenant_id")
		requestID := c.GetString("request_id")

		// Track customization usage
		additionalData := map[string]interface{}{
			"customization_id": customizationID,
			"stage":            "customization_applied",
			"endpoint":         c.Request.URL.Path,
			"method":           c.Request.Method,
		}

		additionalDataJSON, _ := json.Marshal(additionalData)

		metricsLog := models.MetricsLog{
			ID:              uuid.New().String(),
			TenantID:        tenantID,
			MetricType:      "customization_usage",
			ServiceName:     "gateway",
			Endpoint:        c.Request.URL.Path,
			Value:           1, // Count
			Unit:            "count",
			Status:          "tracked",
			CustomizationID: customizationID,
			RequestID:       requestID,
			AdditionalData:  string(additionalDataJSON),
			Timestamp:       time.Now(),
		}

		go func() {
			if err := db.Create(&metricsLog).Error; err != nil {
				logger.Error("Failed to create customization metrics log",
					zap.Error(err),
					zap.String("tenant_id", tenantID),
					zap.String("customization_id", customizationID),
				)
			}
		}()
	}
}
