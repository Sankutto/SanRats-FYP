package gateway

import (
	"net/http"
	"strings"

	"sanrats-middleware/internal/models"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
)

// ConfigValidator validates request configuration
type ConfigValidator struct {
	logger *zap.Logger
}

// NewConfigValidator creates a new config validator
func NewConfigValidator(logger *zap.Logger) *ConfigValidator {
	return &ConfigValidator{
		logger: logger,
	}
}

// ValidateRouteConfig validates route configuration before proxying
func (cv *ConfigValidator) ValidateRouteConfig(c *gin.Context, route *models.Route) error {
	requestID := c.GetString("request_id")
	var validationErrors []models.ValidationError

	// Validate route is active
	if !route.IsActive {
		validationErrors = append(validationErrors, models.ValidationError{
			Field:   "route",
			Message: "Route is not active",
			Value:   route.Path,
		})
	}

	// Validate route has backends
	if len(route.Backends) == 0 {
		validationErrors = append(validationErrors, models.ValidationError{
			Field:   "backends",
			Message: "No backends configured for this route",
		})
	}

	// Validate at least one healthy backend exists
	hasHealthyBackend := false
	for _, backend := range route.Backends {
		if backend.IsActive && backend.IsHealthy {
			hasHealthyBackend = true
			break
		}
	}

	if !hasHealthyBackend {
		validationErrors = append(validationErrors, models.ValidationError{
			Field:   "backends",
			Message: "No healthy backends available for this route",
		})
	}

	// If validation errors exist, return error response
	if len(validationErrors) > 0 {
		errorResp := models.NewErrorResponse(
			http.StatusServiceUnavailable,
			"INVALID_ROUTE_CONFIG",
			"Route configuration is invalid or incomplete",
		).WithRequestID(requestID).WithValidationErrors(validationErrors)

		c.JSON(http.StatusServiceUnavailable, errorResp)
		c.Abort()
		
		return &ConfigValidationError{
			Errors: validationErrors,
		}
	}

	return nil
}

// ValidateBackendConfig validates backend configuration
func (cv *ConfigValidator) ValidateBackendConfig(c *gin.Context, backend *models.Backend) error {
	requestID := c.GetString("request_id")
	var validationErrors []models.ValidationError

	// Validate backend is active
	if !backend.IsActive {
		validationErrors = append(validationErrors, models.ValidationError{
			Field:   "backend.is_active",
			Message: "Backend is not active",
			Value:   backend.URL,
		})
	}

	// Validate backend is healthy
	if !backend.IsHealthy {
		validationErrors = append(validationErrors, models.ValidationError{
			Field:   "backend.is_healthy",
			Message: "Backend is not healthy",
			Value:   backend.URL,
		})
	}

	// Validate backend URL
	if backend.URL == "" {
		validationErrors = append(validationErrors, models.ValidationError{
			Field:   "backend.url",
			Message: "Backend URL is empty",
		})
	}

	// If validation errors exist, return error response
	if len(validationErrors) > 0 {
		errorResp := models.NewErrorResponse(
			http.StatusServiceUnavailable,
			"INVALID_BACKEND_CONFIG",
			"Selected backend configuration is invalid",
		).WithRequestID(requestID).WithValidationErrors(validationErrors)

		c.JSON(http.StatusServiceUnavailable, errorResp)
		c.Abort()
		
		return &ConfigValidationError{
			Errors: validationErrors,
		}
	}

	return nil
}

// ValidateRequestHeaders validates required headers
func (cv *ConfigValidator) ValidateRequestHeaders(c *gin.Context, requiredHeaders []string) error {
	requestID := c.GetString("request_id")
	var validationErrors []models.ValidationError

	for _, header := range requiredHeaders {
		if value := c.GetHeader(header); value == "" {
			validationErrors = append(validationErrors, models.ValidationError{
				Field:   "header." + strings.ToLower(header),
				Message: "Required header is missing",
				Value:   header,
			})
		}
	}

	if len(validationErrors) > 0 {
		errorResp := models.NewErrorResponse(
			http.StatusBadRequest,
			"MISSING_REQUIRED_HEADERS",
			"One or more required headers are missing",
		).WithRequestID(requestID).WithValidationErrors(validationErrors)

		c.JSON(http.StatusBadRequest, errorResp)
		c.Abort()
		
		return &ConfigValidationError{
			Errors: validationErrors,
		}
	}

	return nil
}

// ValidateAPIVersion validates API version compatibility
func (cv *ConfigValidator) ValidateAPIVersion(c *gin.Context, backend *models.Backend, requestedVersion string) error {
	requestID := c.GetString("request_id")

	// Check if backend supports requested version
	if len(backend.CompatibleAPIVersions) > 0 {
		versionSupported := false
		for _, version := range backend.CompatibleAPIVersions {
			if version == requestedVersion {
				versionSupported = true
				break
			}
		}

		if !versionSupported {
			errorResp := models.NewErrorResponse(
				http.StatusConflict,
				"VERSION_NOT_SUPPORTED",
				"Requested API version is not supported by the backend",
			).WithRequestID(requestID).WithDetails(map[string]interface{}{
				"requested_version":    requestedVersion,
				"supported_versions":   backend.CompatibleAPIVersions,
				"backend_url":          backend.URL,
			})

			c.JSON(http.StatusConflict, errorResp)
			c.Abort()
			
			return &VersionValidationError{
				RequestedVersion:   requestedVersion,
				SupportedVersions:  backend.CompatibleAPIVersions,
			}
		}
	}

	return nil
}

// ValidateTenantConfig validates tenant-specific configuration
func (cv *ConfigValidator) ValidateTenantConfig(c *gin.Context, tenantID string) error {
	requestID := c.GetString("request_id")

	// Validate tenant ID is present
	if tenantID == "" {
		errorResp := models.NewErrorResponse(
			http.StatusBadRequest,
			"MISSING_TENANT_ID",
			"Tenant identification is required",
		).WithRequestID(requestID).WithValidationErrors([]models.ValidationError{
			{
				Field:   "tenant_id",
				Message: "Tenant ID is missing or invalid",
			},
		})

		c.JSON(http.StatusBadRequest, errorResp)
		c.Abort()
		
		return &ConfigValidationError{
			Errors: []models.ValidationError{
				{Field: "tenant_id", Message: "Missing tenant ID"},
			},
		}
	}

	return nil
}

// ConfigValidationError represents a configuration validation error
type ConfigValidationError struct {
	Errors []models.ValidationError
}

func (e *ConfigValidationError) Error() string {
	if len(e.Errors) > 0 {
		return e.Errors[0].Message
	}
	return "Configuration validation failed"
}

// VersionValidationError represents an API version validation error
type VersionValidationError struct {
	RequestedVersion  string
	SupportedVersions []string
}

func (e *VersionValidationError) Error() string {
	return "API version not supported"
}
