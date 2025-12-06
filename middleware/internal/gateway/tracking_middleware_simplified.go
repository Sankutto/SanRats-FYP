package gateway

import (
	"time"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"go.uber.org/zap"
	"gorm.io/gorm"

	"sanrats-middleware/internal/models"
)

// RequestTrackingMiddlewareSimplified tracks requests using simplified schema
func RequestTrackingMiddlewareSimplified(db *gorm.DB, logger *zap.Logger) gin.HandlerFunc {
	return func(c *gin.Context) {
		start := time.Now()
		
		// Generate request ID if not exists
		requestID := c.GetString("request_id")
		if requestID == "" {
			requestID = uuid.New().String()
			c.Set("request_id", requestID)
		}

		// Process request
		c.Next()

		// Calculate latency
		latency := time.Since(start)

		// Build metadata
		metadata := map[string]interface{}{
			"user_agent":    c.Request.UserAgent(),
			"client_ip":     c.ClientIP(),
			"request_size":  c.Request.ContentLength,
			"response_size": c.Writer.Size(),
		}

		// Add policy info if available
		if policyResult, exists := c.Get("policy_result"); exists {
			metadata["policy_result"] = policyResult
		}
		if customizationName, exists := c.Get("customization_name"); exists {
			metadata["customization_name"] = customizationName
		}

		// Create request log
		requestLog := models.SimpleRequestLog{
			ID:              uuid.New(),
			RequestID:       requestID,
			TenantID:        c.GetString("tenant_id"),
			CustomizationID: c.GetString("customization_id"),
			Method:          c.Request.Method,
			Path:            c.Request.URL.Path,
			StatusCode:      c.Writer.Status(),
			LatencyMs:       int(latency.Milliseconds()),
			LogType:         "request",
			Message:         "Request completed",
			Metadata:        metadata,
			CreatedAt:       start,
		}

		// Save asynchronously
		go func() {
			if err := db.Create(&requestLog).Error; err != nil {
				logger.Error("Failed to create request log",
					zap.Error(err),
					zap.String("request_id", requestID),
				)
			}
		}()

		// Log to console
		logger.Info("Request completed",
			zap.String("tenant_id", requestLog.TenantID),
			zap.String("customization_id", requestLog.CustomizationID),
			zap.String("request_id", requestID),
			zap.String("method", requestLog.Method),
			zap.String("path", requestLog.Path),
			zap.Int("status", requestLog.StatusCode),
			zap.Int("latency_ms", requestLog.LatencyMs),
		)
	}
}

// ErrorTrackingMiddlewareSimplified tracks errors using simplified schema
func ErrorTrackingMiddlewareSimplified(db *gorm.DB, logger *zap.Logger) gin.HandlerFunc {
	return func(c *gin.Context) {
		c.Next()

		// Check for errors
		if len(c.Errors) > 0 {
			requestID := c.GetString("request_id")
			if requestID == "" {
				requestID = uuid.New().String()
			}

			errorLog := models.SimpleRequestLog{
				ID:              uuid.New(),
				RequestID:       requestID,
				TenantID:        c.GetString("tenant_id"),
				CustomizationID: c.GetString("customization_id"),
				Method:          c.Request.Method,
				Path:            c.Request.URL.Path,
				StatusCode:      c.Writer.Status(),
				LogType:         "error",
				Message:         c.Errors.String(),
				Metadata: map[string]interface{}{
					"error_count": len(c.Errors),
					"errors":      c.Errors.Errors(),
				},
				CreatedAt: time.Now(),
			}

			// Save asynchronously
			go func() {
				if err := db.Create(&errorLog).Error; err != nil {
					logger.Error("Failed to create error log",
						zap.Error(err),
						zap.String("request_id", requestID),
					)
				}
			}()
		}
	}
}

// CustomizationTrackingMiddlewareSimplified tracks customization usage
func CustomizationTrackingMiddlewareSimplified(db *gorm.DB, logger *zap.Logger) gin.HandlerFunc {
	return func(c *gin.Context) {
		c.Next()

		// Only track if customization is present and validated
		customizationID := c.GetString("customization_id")
		if customizationID == "" {
			return
		}

		validated, _ := c.Get("customization_validated")
		if validatedBool, ok := validated.(bool); !ok || !validatedBool {
			return
		}

		requestID := c.GetString("request_id")
		if requestID == "" {
			requestID = uuid.New().String()
		}

		customizationLog := models.SimpleRequestLog{
			ID:              uuid.New(),
			RequestID:       requestID,
			TenantID:        c.GetString("tenant_id"),
			CustomizationID: customizationID,
			Method:          c.Request.Method,
			Path:            c.Request.URL.Path,
			StatusCode:      c.Writer.Status(),
			LogType:         "customization",
			Message:         "Customization applied",
			Metadata: map[string]interface{}{
				"customization_name": c.GetString("customization_name"),
				"endpoint":           c.Request.URL.Path,
			},
			CreatedAt: time.Now(),
		}

		// Save asynchronously
		go func() {
			if err := db.Create(&customizationLog).Error; err != nil {
				logger.Error("Failed to create customization log",
					zap.Error(err),
					zap.String("request_id", requestID),
				)
			}
		}()
	}
}
