package registry

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"io"
	"net/http"

	"sanrats-middleware/internal/models"

	"github.com/getkin/kin-openapi/openapi3"
	"github.com/getkin/kin-openapi/openapi3filter"
	"github.com/getkin/kin-openapi/routers"
	"github.com/getkin/kin-openapi/routers/gorillamux"
	"go.uber.org/zap"
)

// SchemaValidator validates HTTP requests/responses against OpenAPI schemas
type SchemaValidator struct {
	registry *SchemaRegistry
	logger   *zap.Logger
	routers  map[string]routers.Router // Cache of routers per service@version
}

// NewSchemaValidator creates a new schema validator
func NewSchemaValidator(registry *SchemaRegistry, logger *zap.Logger) *SchemaValidator {
	return &SchemaValidator{
		registry: registry,
		logger:   logger,
		routers:  make(map[string]routers.Router),
	}
}

// ValidateRequest validates an HTTP request against a schema
func (v *SchemaValidator) ValidateRequest(ctx context.Context, serviceName, version string, req *http.Request) error {
	// Get the schema
	schema, err := v.registry.GetSchema(ctx, serviceName, version)
	if err != nil {
		return fmt.Errorf("failed to get schema: %w", err)
	}
	
	// Get or create router for this schema
	router, err := v.getRouter(schema)
	if err != nil {
		return fmt.Errorf("failed to get router: %w", err)
	}
	
	// Find the route
	route, pathParams, err := router.FindRoute(req)
	if err != nil {
		return fmt.Errorf("route not found in schema: %w", err)
	}
	
	// Validate the request
	requestValidationInput := &openapi3filter.RequestValidationInput{
		Request:    req,
		PathParams: pathParams,
		Route:      route,
	}
	
	if err := openapi3filter.ValidateRequest(ctx, requestValidationInput); err != nil {
		return fmt.Errorf("request validation failed: %w", err)
	}
	
	v.logger.Debug("Request validated successfully",
		zap.String("service", serviceName),
		zap.String("version", version),
		zap.String("path", req.URL.Path),
		zap.String("method", req.Method))
	
	return nil
}

// ValidateResponse validates an HTTP response against a schema
func (v *SchemaValidator) ValidateResponse(ctx context.Context, serviceName, version string, req *http.Request, resp *http.Response) error {
	// Get the schema
	schema, err := v.registry.GetSchema(ctx, serviceName, version)
	if err != nil {
		return fmt.Errorf("failed to get schema: %w", err)
	}
	
	// Get or create router for this schema
	router, err := v.getRouter(schema)
	if err != nil {
		return fmt.Errorf("failed to get router: %w", err)
	}
	
	// Find the route
	route, pathParams, err := router.FindRoute(req)
	if err != nil {
		return fmt.Errorf("route not found in schema: %w", err)
	}
	
	// Read response body
	bodyBytes, err := io.ReadAll(resp.Body)
	if err != nil {
		return fmt.Errorf("failed to read response body: %w", err)
	}
	
	// Restore response body for downstream consumption
	resp.Body = io.NopCloser(bytes.NewBuffer(bodyBytes))
	
	// Validate the response
	responseValidationInput := &openapi3filter.ResponseValidationInput{
		RequestValidationInput: &openapi3filter.RequestValidationInput{
			Request:    req,
			PathParams: pathParams,
			Route:      route,
		},
		Status: resp.StatusCode,
		Header: resp.Header,
		Body:   io.NopCloser(bytes.NewBuffer(bodyBytes)),
	}
	
	if err := openapi3filter.ValidateResponse(ctx, responseValidationInput); err != nil {
		return fmt.Errorf("response validation failed: %w", err)
	}
	
	v.logger.Debug("Response validated successfully",
		zap.String("service", serviceName),
		zap.String("version", version),
		zap.Int("status", resp.StatusCode))
	
	return nil
}

// ValidateOpenAPISpec validates an OpenAPI specification
func (v *SchemaValidator) ValidateOpenAPISpec(ctx context.Context, spec map[string]interface{}) error {
	// Convert to JSON bytes
	specBytes, err := json.Marshal(spec)
	if err != nil {
		return fmt.Errorf("failed to marshal spec: %w", err)
	}
	
	// Parse as OpenAPI 3.x document
	loader := openapi3.NewLoader()
	doc, err := loader.LoadFromData(specBytes)
	if err != nil {
		return fmt.Errorf("invalid OpenAPI spec: %w", err)
	}
	
	// Validate the document
	if err := doc.Validate(ctx); err != nil {
		return fmt.Errorf("OpenAPI validation failed: %w", err)
	}
	
	return nil
}

// getRouter gets or creates a router for a schema
func (v *SchemaValidator) getRouter(schema *models.SchemaVersion) (routers.Router, error) {
	key := schema.GetFullVersion()
	
	// Check cache
	if router, exists := v.routers[key]; exists {
		return router, nil
	}
	
	// Convert schema to OpenAPI document
	specBytes, err := json.Marshal(schema.OpenAPISpec)
	if err != nil {
		return nil, fmt.Errorf("failed to marshal OpenAPI spec: %w", err)
	}
	
	loader := openapi3.NewLoader()
	doc, err := loader.LoadFromData(specBytes)
	if err != nil {
		return nil, fmt.Errorf("failed to load OpenAPI doc: %w", err)
	}
	
	// Create router
	router, err := gorillamux.NewRouter(doc)
	if err != nil {
		return nil, fmt.Errorf("failed to create router: %w", err)
	}
	
	// Cache the router
	v.routers[key] = router
	
	v.logger.Debug("Router created and cached",
		zap.String("schema", key))
	
	return router, nil
}

// InvalidateRouterCache removes a router from cache
func (v *SchemaValidator) InvalidateRouterCache(serviceName, version string) {
	key := fmt.Sprintf("%s@%s", serviceName, version)
	delete(v.routers, key)
}
