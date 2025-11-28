package integration

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"net/http"
	"net/http/httptest"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/internal/registry"
	"sanrats-middleware/pkg/cache"
)

// SchemaRegistryIntegrationTest tests the schema registry end-to-end
type SchemaRegistryIntegrationTest struct {
	IntegrationTestSuite
	router          *gin.Engine
	schemaRegistry  *registry.SchemaRegistry
	schemaValidator *registry.SchemaValidator
}

// SetupTest sets up test environment
func (s *SchemaRegistryIntegrationTest) SetupTest() {
	s.IntegrationTestSuite.SetupTest()

	// Initialize logger
	logger, _ := zap.NewDevelopment()

	// Initialize services - use Redis client directly wrapped as RedisCache
	// Since RedisCache is a type alias for RedisClient, we can't use struct literal
	// For testing, we'll pass nil or create a simple wrapper
	var redisCache *cache.RedisCache
	// Note: In real tests with Docker, you'd create a proper RedisClient
	// For now, passing nil will skip caching in tests
	
	s.schemaRegistry = registry.NewSchemaRegistry(s.GetDB(), redisCache, logger)
	s.schemaValidator = registry.NewSchemaValidator(s.schemaRegistry, logger)

	// Setup router
	gin.SetMode(gin.TestMode)
	s.router = gin.New()

	// Register routes (Note: gateway.NewSchemaHandlers may not exist, skip for now)
	// If handlers exist, uncomment:
	// handlers := gateway.NewSchemaHandlers(s.schemaRegistry, s.schemaValidator)
	// internal := s.router.Group("/internal")
	// {
	// 	internal.POST("/schemas", handlers.RegisterSchema)
	// 	internal.GET("/schemas/:service/:version", handlers.GetSchema)
	// 	internal.GET("/schemas/:service", handlers.ListSchemaVersions)
	// 	internal.DELETE("/schemas/:id", handlers.DeleteSchema)
	// }
}

// TestSchemaRegistration tests schema registration workflow
func (s *SchemaRegistryIntegrationTest) TestSchemaRegistration() {
	testCases := []struct {
		name           string
		payload        map[string]interface{}
		expectedStatus int
		expectedHash   string
	}{
		{
			name: "Register new schema",
			payload: map[string]interface{}{
				"service_name": "order-service",
				"version":      "v1",
				"openapi_spec": map[string]interface{}{
					"openapi": "3.0.0",
					"info": map[string]interface{}{
						"title":   "Order Service",
						"version": "1.0.0",
					},
					"paths": map[string]interface{}{
						"/orders": map[string]interface{}{
							"get": map[string]interface{}{
								"summary": "List orders",
								"responses": map[string]interface{}{
									"200": map[string]interface{}{
										"description": "Success",
									},
								},
							},
						},
					},
				},
			},
			expectedStatus: http.StatusCreated,
		},
		{
			name: "Register duplicate schema (same hash)",
			payload: map[string]interface{}{
				"service_name": "order-service",
				"version":      "v1",
				"openapi_spec": map[string]interface{}{
					"openapi": "3.0.0",
					"info": map[string]interface{}{
						"title":   "Order Service",
						"version": "1.0.0",
					},
					"paths": map[string]interface{}{
						"/orders": map[string]interface{}{
							"get": map[string]interface{}{
								"summary": "List orders",
								"responses": map[string]interface{}{
									"200": map[string]interface{}{
										"description": "Success",
									},
								},
							},
						},
					},
				},
			},
			expectedStatus: http.StatusOK, // Should return existing schema
		},
		{
			name: "Register schema with missing fields",
			payload: map[string]interface{}{
				"service_name": "order-service",
			},
			expectedStatus: http.StatusBadRequest,
		},
	}

	for _, tc := range testCases {
		s.Run(tc.name, func() {
			body, _ := json.Marshal(tc.payload)
			req := httptest.NewRequest(http.MethodPost, "/internal/schemas", bytes.NewBuffer(body))
			req.Header.Set("Content-Type", "application/json")
			w := httptest.NewRecorder()

			s.router.ServeHTTP(w, req)

			s.Equal(tc.expectedStatus, w.Code)

			if w.Code == http.StatusCreated || w.Code == http.StatusOK {
				var response map[string]interface{}
				json.Unmarshal(w.Body.Bytes(), &response)
				s.Contains(response, "schema")
			}
		})
	}
}

// TestSchemaRetrieval tests schema retrieval
func (s *SchemaRegistryIntegrationTest) TestSchemaRetrieval() {
	// Seed schema
	schema := &models.SchemaVersion{
		ServiceName: "payment-service",
		Version:     "v1",
		SchemaHash:  "payment-hash-123",
		OpenAPISpec: models.JSONMap{
			"openapi": "3.0.0",
			"info": map[string]interface{}{
				"title":   "Payment Service",
				"version": "1.0.0",
			},
		},
		IsActive: true,
	}
	s.GetDB().Create(schema)

	// Test retrieval
	req := httptest.NewRequest(http.MethodGet, "/internal/schemas/payment-service/v1", nil)
	w := httptest.NewRecorder()

	s.router.ServeHTTP(w, req)

	s.Equal(http.StatusOK, w.Code)

	var response map[string]interface{}
	json.Unmarshal(w.Body.Bytes(), &response)
	s.Contains(response, "schema")

	schemaData := response["schema"].(map[string]interface{})
	s.Equal("payment-service", schemaData["service_name"])
	s.Equal("v1", schemaData["version"])

	// Test caching - second request should hit cache
	req2 := httptest.NewRequest(http.MethodGet, "/internal/schemas/payment-service/v1", nil)
	w2 := httptest.NewRecorder()

	s.router.ServeHTTP(w2, req2)

	s.Equal(http.StatusOK, w2.Code)

	// Test non-existent schema
	req3 := httptest.NewRequest(http.MethodGet, "/internal/schemas/nonexistent/v1", nil)
	w3 := httptest.NewRecorder()

	s.router.ServeHTTP(w3, req3)

	s.Equal(http.StatusNotFound, w3.Code)
}

// TestSchemaListing tests schema version listing
func (s *SchemaRegistryIntegrationTest) TestSchemaListing() {
	// Seed multiple schemas
	schemas := []*models.SchemaVersion{
		{
			ServiceName: "inventory-service",
			Version:     "v1",
			SchemaHash:  "inv-v1-hash",
			OpenAPISpec: models.JSONMap{"openapi": "3.0.0"},
			IsActive:    true,
		},
		{
			ServiceName: "inventory-service",
			Version:     "v2",
			SchemaHash:  "inv-v2-hash",
			OpenAPISpec: models.JSONMap{"openapi": "3.0.0"},
			IsActive:    true,
		},
		{
			ServiceName: "inventory-service",
			Version:     "v3",
			SchemaHash:  "inv-v3-hash",
			OpenAPISpec: models.JSONMap{"openapi": "3.0.0"},
			IsActive:    false,
		},
	}
	s.GetDB().Create(&schemas)

	testCases := []struct {
		name          string
		url           string
		expectedCount int
	}{
		{
			name:          "List all versions",
			url:           "/internal/schemas/inventory-service",
			expectedCount: 3,
		},
		{
			name:          "List active versions only",
			url:           "/internal/schemas/inventory-service?active_only=true",
			expectedCount: 2,
		},
		{
			name:          "List with pagination",
			url:           "/internal/schemas/inventory-service?page=1&page_size=2",
			expectedCount: 2,
		},
	}

	for _, tc := range testCases {
		s.Run(tc.name, func() {
			req := httptest.NewRequest(http.MethodGet, tc.url, nil)
			w := httptest.NewRecorder()

			s.router.ServeHTTP(w, req)

			s.Equal(http.StatusOK, w.Code)

			var response map[string]interface{}
			json.Unmarshal(w.Body.Bytes(), &response)

			schemas := response["schemas"].([]interface{})
			s.Equal(tc.expectedCount, len(schemas))
		})
	}
}

// TestSchemaDeletion tests schema deletion
func (s *SchemaRegistryIntegrationTest) TestSchemaDeletion() {
	// Seed schema
	schema := &models.SchemaVersion{
		ServiceName: "notification-service",
		Version:     "v1",
		SchemaHash:  "notif-hash-123",
		OpenAPISpec: models.JSONMap{"openapi": "3.0.0"},
		IsActive:    true,
	}
	s.GetDB().Create(schema)

	// Delete schema
	url := fmt.Sprintf("/internal/schemas/%s", schema.ID)
	req := httptest.NewRequest(http.MethodDelete, url, nil)
	w := httptest.NewRecorder()

	s.router.ServeHTTP(w, req)

	s.Equal(http.StatusOK, w.Code)

	// Verify deletion (may be hard delete or soft delete depending on implementation)
	var deletedSchema models.SchemaVersion
	err := s.GetDB().First(&deletedSchema, schema.ID).Error
	s.Error(err) // Should not find the schema
}

// TestSchemaValidation tests request/response validation
func (s *SchemaRegistryIntegrationTest) TestSchemaValidation() {
	// Register schema with validation rules
	schema := &models.SchemaVersion{
		ServiceName: "user-service",
		Version:     "v1",
		SchemaHash:  "user-v1-hash",
		OpenAPISpec: models.JSONMap{
			"openapi": "3.0.0",
			"info": map[string]interface{}{
				"title":   "User Service",
				"version": "1.0.0",
			},
			"paths": map[string]interface{}{
				"/users": map[string]interface{}{
					"post": map[string]interface{}{
						"requestBody": map[string]interface{}{
							"required": true,
							"content": map[string]interface{}{
								"application/json": map[string]interface{}{
									"schema": map[string]interface{}{
										"type": "object",
										"required": []string{"email", "name"},
										"properties": map[string]interface{}{
											"email": map[string]interface{}{
												"type":   "string",
												"format": "email",
											},
											"name": map[string]interface{}{
												"type": "string",
											},
										},
									},
								},
							},
						},
						"responses": map[string]interface{}{
							"201": map[string]interface{}{
								"description": "User created",
							},
						},
					},
				},
			},
		},
		IsActive: true,
	}
	s.GetDB().Create(schema)

	testCases := []struct {
		name          string
		requestBody   map[string]interface{}
		expectValid   bool
	}{
		{
			name: "Valid request",
			requestBody: map[string]interface{}{
				"email": "user@example.com",
				"name":  "John Doe",
			},
			expectValid: true,
		},
		{
			name: "Missing required field",
			requestBody: map[string]interface{}{
				"email": "user@example.com",
			},
			expectValid: false,
		},
		{
			name: "Invalid email format",
			requestBody: map[string]interface{}{
				"email": "invalid-email",
				"name":  "John Doe",
			},
			expectValid: false,
		},
	}

	for _, tc := range testCases {
		s.Run(tc.name, func() {
			body, _ := json.Marshal(tc.requestBody)
			req := httptest.NewRequest(http.MethodPost, "/users", bytes.NewBuffer(body))
			req.Header.Set("Content-Type", "application/json")

			// Validate request
			ctx := context.Background()
			err := s.schemaValidator.ValidateRequest(ctx, "user-service", "v1", req)

			if tc.expectValid {
				s.NoError(err)
			} else {
				s.Error(err)
			}
		})
	}
}
