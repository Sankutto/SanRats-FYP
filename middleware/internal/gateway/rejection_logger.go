package gateway

import (
	"time"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
)

// RejectionLogger provides structured logging for rejection flows
type RejectionLogger struct {
	logger *zap.Logger
}

// NewRejectionLogger creates a new rejection logger
func NewRejectionLogger(logger *zap.Logger) *RejectionLogger {
	return &RejectionLogger{
		logger: logger,
	}
}

// LogRejection logs a request rejection with full context
func (rl *RejectionLogger) LogRejection(c *gin.Context, rejectionCode string, statusCode int, message string, details map[string]interface{}) {
	fields := []zap.Field{
		zap.String("rejection_code", rejectionCode),
		zap.Int("status_code", statusCode),
		zap.String("message", message),
		zap.String("client_ip", c.ClientIP()),
		zap.String("path", c.Request.URL.Path),
		zap.String("method", c.Request.Method),
		zap.String("user_agent", c.Request.UserAgent()),
		zap.String("host", c.Request.Host),
		zap.Time("timestamp", time.Now()),
	}

	// Add tenant context if available
	if tenantID := c.GetString("tenant_id"); tenantID != "" {
		fields = append(fields, zap.String("tenant_id", tenantID))
	}

	// Add customization context if available
	if customizationID := c.GetString("customization_id"); customizationID != "" {
		fields = append(fields, zap.String("customization_id", customizationID))
	}

	// Add request ID if available
	if requestID := c.GetString("request_id"); requestID != "" {
		fields = append(fields, zap.String("request_id", requestID))
	}

	// Add additional details
	if len(details) > 0 {
		fields = append(fields, zap.Any("details", details))
	}

	// Add headers for debugging (selective)
	headers := map[string]string{
		"X-Tenant-ID":        c.GetHeader("X-Tenant-ID"),
		"X-Customization-ID": c.GetHeader("X-Customization-ID"),
		"X-Request-ID":       c.GetHeader("X-Request-ID"),
		"Authorization":      maskAuthHeader(c.GetHeader("Authorization")),
	}
	fields = append(fields, zap.Any("headers", headers))

	rl.logger.Warn("[REJECTION] "+message, fields...)
}

// LogAuthRejection logs authentication/authorization rejections
func (rl *RejectionLogger) LogAuthRejection(c *gin.Context, rejectionCode string, statusCode int, message string, reason string) {
	rl.LogRejection(c, rejectionCode, statusCode, message, map[string]interface{}{
		"reason":    reason,
		"auth_type": "bearer",
	})
}

// LogValidationRejection logs validation-related rejections
func (rl *RejectionLogger) LogValidationRejection(c *gin.Context, rejectionCode string, statusCode int, message string, validationType string, validationDetails map[string]interface{}) {
	details := map[string]interface{}{
		"validation_type": validationType,
	}
	for k, v := range validationDetails {
		details[k] = v
	}
	rl.LogRejection(c, rejectionCode, statusCode, message, details)
}

// maskAuthHeader masks sensitive authorization header data
func maskAuthHeader(authHeader string) string {
	if authHeader == "" {
		return ""
	}
	if len(authHeader) > 20 {
		return authHeader[:20] + "..."
	}
	return authHeader
}
