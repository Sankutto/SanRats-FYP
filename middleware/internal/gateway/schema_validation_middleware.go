package gateway

import (
	"bytes"
	"io"
	"net/http"
	"time"

	"sanrats-middleware/internal/registry"
	"sanrats-middleware/internal/resolution"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
)

// SchemaValidationMiddleware validates requests and responses against OpenAPI schemas
type SchemaValidationMiddleware struct {
	validator *registry.SchemaValidator
	resolver  *resolution.VersionResolver
	logger    *zap.Logger
}

// NewSchemaValidationMiddleware creates a new schema validation middleware
func NewSchemaValidationMiddleware(
	validator *registry.SchemaValidator,
	resolver *resolution.VersionResolver,
	logger *zap.Logger,
) *SchemaValidationMiddleware {
	return &SchemaValidationMiddleware{
		validator: validator,
		resolver:  resolver,
		logger:    logger,
	}
}

// ValidateRequest is a Gin middleware that validates incoming requests
func (m *SchemaValidationMiddleware) ValidateRequest() gin.HandlerFunc {
	return func(c *gin.Context) {
		startTime := time.Now()

		// Get tenant ID from context
		tenantID := c.GetString("tenant_id")
		if tenantID == "" {
			// Skip validation if no tenant (internal endpoints)
			c.Next()
			return
		}

		// Get service name from route
		serviceName := c.GetString("service_name")
		if serviceName == "" {
			// Skip if service name not set
			c.Next()
			return
		}

		// Resolve version
		versionResult, err := m.resolver.ResolveVersion(c.Request.Context(), c.Request, tenantID)
		if err != nil {
			m.logger.Error("Failed to resolve version", zap.Error(err))
			c.AbortWithStatusJSON(http.StatusInternalServerError, gin.H{
				"error":      "version_resolution_failed",
				"message":    "Failed to determine API version",
				"request_id": c.GetString("request_id"),
				"timestamp":  time.Now(),
			})
			return
		}

		// Store resolved version in context for downstream use
		c.Set("api_version", versionResult.APIVersion)
		c.Set("version_source", versionResult.Source)

		// Validate request against schema
		err = m.validator.ValidateRequest(c.Request.Context(), serviceName, versionResult.APIVersion, c.Request)
		if err != nil {
			m.logger.Warn("Request validation failed",
				zap.String("service", serviceName),
				zap.String("version", versionResult.APIVersion),
				zap.Error(err))

			c.AbortWithStatusJSON(http.StatusBadRequest, gin.H{
				"error":      "invalid_request",
				"message":    "Request does not conform to schema",
				"details":    err.Error(),
				"version":    versionResult.APIVersion,
				"request_id": c.GetString("request_id"),
				"timestamp":  time.Now(),
			})
			return
		}

		// Log validation success
		duration := time.Since(startTime)
		m.logger.Debug("Request validated successfully",
			zap.String("service", serviceName),
			zap.String("version", versionResult.APIVersion),
			zap.String("source", versionResult.Source),
			zap.Duration("duration", duration))

		c.Next()
	}
}

// ValidateResponse is a Gin middleware that validates outgoing responses
func (m *SchemaValidationMiddleware) ValidateResponse() gin.HandlerFunc {
	return func(c *gin.Context) {
		// Capture the response
		writer := &responseWriter{
			ResponseWriter: c.Writer,
			body:           &bytes.Buffer{},
		}
		c.Writer = writer

		// Process request
		c.Next()

		// Get service and version from context
		serviceName := c.GetString("service_name")
		apiVersion := c.GetString("api_version")

		if serviceName == "" || apiVersion == "" {
			// Skip validation if not set
			return
		}

		// Create response for validation
		resp := &http.Response{
			StatusCode: writer.Status(),
			Header:     writer.Header(),
			Body:       io.NopCloser(bytes.NewReader(writer.body.Bytes())),
		}

		// Validate response
		err := m.validator.ValidateResponse(c.Request.Context(), serviceName, apiVersion, c.Request, resp)
		if err != nil {
			m.logger.Error("Response validation failed",
				zap.String("service", serviceName),
				zap.String("version", apiVersion),
				zap.Int("status", resp.StatusCode),
				zap.Error(err))

			// Log but don't abort - response already sent
			// In production, you might want to send alerts or metrics
		}
	}
}

// responseWriter captures the response body for validation
type responseWriter struct {
	gin.ResponseWriter
	body *bytes.Buffer
}

func (w *responseWriter) Write(b []byte) (int, error) {
	w.body.Write(b)
	return w.ResponseWriter.Write(b)
}

func (w *responseWriter) WriteString(s string) (int, error) {
	w.body.WriteString(s)
	return w.ResponseWriter.WriteString(s)
}
