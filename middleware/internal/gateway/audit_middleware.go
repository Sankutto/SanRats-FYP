package gateway

import (
	"bytes"
	"io"
	"time"

	"sanrats-middleware/internal/models"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

// AuditLogMiddleware logs all admin actions to database
func AuditLogMiddleware(db *gorm.DB, logger *zap.Logger) gin.HandlerFunc {
	return func(c *gin.Context) {
		start := time.Now()

		// Capture request body for audit trail (only for sensitive operations)
		var requestBody string
		if c.Request.Method == "POST" || c.Request.Method == "PUT" || c.Request.Method == "DELETE" {
			bodyBytes, err := io.ReadAll(c.Request.Body)
			if err == nil {
				requestBody = string(bodyBytes)
				// Restore the body for downstream handlers
				c.Request.Body = io.NopCloser(bytes.NewBuffer(bodyBytes))
			}
		}

		// Capture response status
		blw := &bodyLogWriter{body: bytes.NewBufferString(""), ResponseWriter: c.Writer}
		c.Writer = blw

		// Process request
		c.Next()

		// Calculate duration
		duration := time.Since(start)

		// Extract user info from context
		userID := c.GetString("user_id")
		email := c.GetString("email")
		role := c.GetString("role")

		// Create audit log entry
		auditLog := models.AuditLog{
			UserID:       userID,
			Email:        email,
			Role:         role,
			Action:       c.Request.Method,
			Resource:     c.Request.URL.Path,
			IPAddress:    c.ClientIP(),
			UserAgent:    c.Request.UserAgent(),
			RequestBody:  requestBody,
			ResponseCode: c.Writer.Status(),
			Duration:     duration,
			Success:      c.Writer.Status() < 400,
			Timestamp:    start,
		}

		// Save to database asynchronously to not block response
		go func() {
			if err := db.Create(&auditLog).Error; err != nil {
				logger.Error("Failed to create audit log",
					zap.Error(err),
					zap.String("user_id", userID),
					zap.String("action", auditLog.Action),
				)
			}
		}()

		// Also log to structured logger
		logger.Info("Admin action",
			zap.String("user_id", userID),
			zap.String("email", email),
			zap.String("role", role),
			zap.String("action", c.Request.Method+" "+c.Request.URL.Path),
			zap.Int("status", c.Writer.Status()),
			zap.Duration("duration", duration),
			zap.String("ip", c.ClientIP()),
			zap.Bool("success", c.Writer.Status() < 400),
		)
	}
}

// bodyLogWriter wraps gin.ResponseWriter to capture response body
type bodyLogWriter struct {
	gin.ResponseWriter
	body *bytes.Buffer
}

func (w *bodyLogWriter) Write(b []byte) (int, error) {
	w.body.Write(b)
	return w.ResponseWriter.Write(b)
}
