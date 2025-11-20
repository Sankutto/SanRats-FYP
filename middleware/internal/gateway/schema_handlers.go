package gateway

import (
	"net/http"
	"strconv"
	"time"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/internal/registry"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"go.uber.org/zap"
)

// SchemaHandler handles schema registry HTTP requests
type SchemaHandler struct {
	registry  *registry.SchemaRegistry
	validator *registry.SchemaValidator
	logger    *zap.Logger
}

// NewSchemaHandler creates a new schema handler
func NewSchemaHandler(reg *registry.SchemaRegistry, validator *registry.SchemaValidator, logger *zap.Logger) *SchemaHandler {
	return &SchemaHandler{
		registry:  reg,
		validator: validator,
		logger:    logger,
	}
}

// RegisterSchemaRequest represents the request to register a schema
type RegisterSchemaRequest struct {
	ServiceName  string                 `json:"service_name" binding:"required"`
	Version      string                 `json:"version" binding:"required"`
	APIVersion   string                 `json:"api_version" binding:"required"`
	OpenAPISpec  map[string]interface{} `json:"openapi_spec" binding:"required"`
	RegisteredBy string                 `json:"registered_by" binding:"required"`
}

// RegisterSchemaResponse represents the response after registering a schema
type RegisterSchemaResponse struct {
	ID           string    `json:"id"`
	ServiceName  string    `json:"service_name"`
	Version      string    `json:"version"`
	APIVersion   string    `json:"api_version"`
	SchemaHash   string    `json:"schema_hash"`
	RegisteredAt time.Time `json:"registered_at"`
	IsActive     bool      `json:"is_active"`
}

// ListSchemasResponse represents the response for listing schemas
type ListSchemasResponse struct {
	ServiceName string                   `json:"service_name"`
	Total       int64                    `json:"total"`
	Versions    []SchemaVersionSummary   `json:"versions"`
}

// SchemaVersionSummary represents a summary of a schema version
type SchemaVersionSummary struct {
	Version      string    `json:"version"`
	APIVersion   string    `json:"api_version"`
	RegisteredAt time.Time `json:"registered_at"`
	IsActive     bool      `json:"is_active"`
}

// RegisterSchema handles POST /internal/schemas
func (h *SchemaHandler) RegisterSchema(c *gin.Context) {
	var req RegisterSchemaRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":      "invalid_request",
			"message":    "Invalid request body",
			"details":    err.Error(),
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	// Validate the OpenAPI spec
	if err := h.validator.ValidateOpenAPISpec(c.Request.Context(), req.OpenAPISpec); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":      "invalid_schema",
			"message":    "OpenAPI spec validation failed",
			"details":    err.Error(),
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	// Create schema version
	schema := &models.SchemaVersion{
		ID:           uuid.New().String(),
		ServiceName:  req.ServiceName,
		Version:      req.Version,
		APIVersion:   req.APIVersion,
		OpenAPISpec:  models.JSONMap(req.OpenAPISpec),
		RegisteredBy: req.RegisteredBy,
		RegisteredAt: time.Now(),
		IsActive:     true,
	}

	// Calculate hash before saving
	if err := schema.BeforeCreate(); err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":      "internal_error",
			"message":    "Failed to process schema",
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	// Register the schema
	if err := h.registry.RegisterSchema(c.Request.Context(), schema); err != nil {
		h.logger.Error("Failed to register schema", zap.Error(err))
		c.JSON(http.StatusConflict, gin.H{
			"error":      "schema_exists",
			"message":    err.Error(),
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	// Return response
	c.JSON(http.StatusCreated, RegisterSchemaResponse{
		ID:           schema.ID,
		ServiceName:  schema.ServiceName,
		Version:      schema.Version,
		APIVersion:   schema.APIVersion,
		SchemaHash:   schema.SchemaHash,
		RegisteredAt: schema.RegisteredAt,
		IsActive:     schema.IsActive,
	})
}

// GetSchema handles GET /internal/schemas/:service/:version
func (h *SchemaHandler) GetSchema(c *gin.Context) {
	serviceName := c.Param("service")
	version := c.Param("version")

	schema, err := h.registry.GetSchema(c.Request.Context(), serviceName, version)
	if err != nil {
		c.JSON(http.StatusNotFound, gin.H{
			"error":      "schema_not_found",
			"message":    err.Error(),
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	c.JSON(http.StatusOK, schema)
}

// ListSchemaVersions handles GET /internal/schemas/:service
func (h *SchemaHandler) ListSchemaVersions(c *gin.Context) {
	serviceName := c.Param("service")
	
	// Parse query parameters
	activeOnly := c.DefaultQuery("active_only", "false") == "true"
	limit, _ := strconv.Atoi(c.DefaultQuery("limit", "10"))
	offset, _ := strconv.Atoi(c.DefaultQuery("offset", "0"))

	// Get schemas
	schemas, total, err := h.registry.ListSchemaVersions(c.Request.Context(), serviceName, activeOnly, limit, offset)
	if err != nil {
		h.logger.Error("Failed to list schemas", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":      "internal_error",
			"message":    "Failed to list schemas",
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	// Convert to summary
	versions := make([]SchemaVersionSummary, len(schemas))
	for i, schema := range schemas {
		versions[i] = SchemaVersionSummary{
			Version:      schema.Version,
			APIVersion:   schema.APIVersion,
			RegisteredAt: schema.RegisteredAt,
			IsActive:     schema.IsActive,
		}
	}

	c.JSON(http.StatusOK, ListSchemasResponse{
		ServiceName: serviceName,
		Total:       total,
		Versions:    versions,
	})
}

// DeleteSchema handles DELETE /internal/schemas/:id
func (h *SchemaHandler) DeleteSchema(c *gin.Context) {
	id := c.Param("id")

	// Check if schema is in use
	backends, err := h.registry.GetBackendsUsingSchema(c.Request.Context(), id)
	if err != nil {
		h.logger.Error("Failed to check schema usage", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":      "internal_error",
			"message":    "Failed to check schema usage",
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	if len(backends) > 0 {
		backendNames := make([]string, len(backends))
		for i, backend := range backends {
			backendNames[i] = backend.Name
		}
		c.JSON(http.StatusConflict, gin.H{
			"error":      "schema_in_use",
			"message":    "Cannot delete schema - backends currently using it",
			"backends":   backendNames,
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	// Delete the schema
	if err := h.registry.DeleteSchema(c.Request.Context(), id); err != nil {
		h.logger.Error("Failed to delete schema", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":      "internal_error",
			"message":    "Failed to delete schema",
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	c.Status(http.StatusNoContent)
}
