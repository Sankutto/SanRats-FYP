package integration

import (
	"context"
	"fmt"
	"testing"
	"time"

	"github.com/go-redis/redis/v8"
	"github.com/stretchr/testify/suite"
	"github.com/testcontainers/testcontainers-go"
	"github.com/testcontainers/testcontainers-go/wait"
	"gorm.io/driver/postgres"
	"gorm.io/gorm"

	"sanrats-middleware/internal/models"
)

// IntegrationTestSuite provides a base test suite with PostgreSQL and Redis containers
type IntegrationTestSuite struct {
	suite.Suite
	ctx             context.Context
	pgContainer     testcontainers.Container
	redisContainer  testcontainers.Container
	db              *gorm.DB
	redisClient     *redis.Client
	PostgresDSN     string
	RedisAddr       string
}

// SetupSuite runs once before all tests
func (s *IntegrationTestSuite) SetupSuite() {
	s.ctx = context.Background()

	// Start PostgreSQL container
	pgContainer, dsn, err := s.startPostgresContainer()
	s.Require().NoError(err, "Failed to start PostgreSQL container")
	s.pgContainer = pgContainer
	s.PostgresDSN = dsn

	// Start Redis container
	redisContainer, redisAddr, err := s.startRedisContainer()
	s.Require().NoError(err, "Failed to start Redis container")
	s.redisContainer = redisContainer
	s.RedisAddr = redisAddr

	// Connect to PostgreSQL
	db, err := gorm.Open(postgres.Open(dsn), &gorm.Config{})
	s.Require().NoError(err, "Failed to connect to PostgreSQL")
	s.db = db

	// Connect to Redis
	s.redisClient = redis.NewClient(&redis.Options{
		Addr: redisAddr,
	})
	_, err = s.redisClient.Ping(s.ctx).Result()
	s.Require().NoError(err, "Failed to connect to Redis")

	// Run migrations
	s.runMigrations()
}

// TearDownSuite runs once after all tests
func (s *IntegrationTestSuite) TearDownSuite() {
	// Close connections
	if s.redisClient != nil {
		s.redisClient.Close()
	}

	// Terminate containers
	if s.pgContainer != nil {
		s.pgContainer.Terminate(s.ctx)
	}
	if s.redisContainer != nil {
		s.redisContainer.Terminate(s.ctx)
	}
}

// SetupTest runs before each test
func (s *IntegrationTestSuite) SetupTest() {
	// Clean database tables
	s.db.Exec("TRUNCATE TABLE backends, schema_versions, tenant_version_configs, policy_versions, tenants, routes RESTART IDENTITY CASCADE")
}

// TearDownTest runs after each test
func (s *IntegrationTestSuite) TearDownTest() {
	// Flush Redis cache
	s.redisClient.FlushAll(s.ctx)
}

// startPostgresContainer starts a PostgreSQL container and returns the DSN
func (s *IntegrationTestSuite) startPostgresContainer() (testcontainers.Container, string, error) {
	req := testcontainers.ContainerRequest{
		Image:        "postgres:15-alpine",
		ExposedPorts: []string{"5432/tcp"},
		Env: map[string]string{
			"POSTGRES_USER":     "test",
			"POSTGRES_PASSWORD": "test",
			"POSTGRES_DB":       "testdb",
		},
		WaitingFor: wait.ForAll(
			wait.ForLog("database system is ready to accept connections").
				WithOccurrence(2).
				WithStartupTimeout(60 * time.Second),
			wait.ForListeningPort("5432/tcp"),
		),
	}

	container, err := testcontainers.GenericContainer(s.ctx, testcontainers.GenericContainerRequest{
		ContainerRequest: req,
		Started:          true,
	})
	if err != nil {
		return nil, "", fmt.Errorf("failed to start PostgreSQL container: %w", err)
	}

	host, err := container.Host(s.ctx)
	if err != nil {
		return nil, "", fmt.Errorf("failed to get container host: %w", err)
	}

	port, err := container.MappedPort(s.ctx, "5432")
	if err != nil {
		return nil, "", fmt.Errorf("failed to get container port: %w", err)
	}

	dsn := fmt.Sprintf("host=%s port=%s user=test password=test dbname=testdb sslmode=disable", host, port.Port())
	return container, dsn, nil
}

// startRedisContainer starts a Redis container and returns the address
func (s *IntegrationTestSuite) startRedisContainer() (testcontainers.Container, string, error) {
	req := testcontainers.ContainerRequest{
		Image:        "redis:7-alpine",
		ExposedPorts: []string{"6379/tcp"},
		WaitingFor: wait.ForAll(
			wait.ForLog("Ready to accept connections"),
			wait.ForListeningPort("6379/tcp"),
		),
	}

	container, err := testcontainers.GenericContainer(s.ctx, testcontainers.GenericContainerRequest{
		ContainerRequest: req,
		Started:          true,
	})
	if err != nil {
		return nil, "", fmt.Errorf("failed to start Redis container: %w", err)
	}

	host, err := container.Host(s.ctx)
	if err != nil {
		return nil, "", fmt.Errorf("failed to get container host: %w", err)
	}

	port, err := container.MappedPort(s.ctx, "6379")
	if err != nil {
		return nil, "", fmt.Errorf("failed to get container port: %w", err)
	}

	addr := fmt.Sprintf("%s:%s", host, port.Port())
	return container, addr, nil
}

// runMigrations runs database migrations
func (s *IntegrationTestSuite) runMigrations() {
	// Auto-migrate models
	err := s.db.AutoMigrate(
		&models.Tenant{},
		&models.Backend{},
		&models.Route{},
		&models.SchemaVersion{},
		&models.TenantVersionConfig{},
		&models.PolicyVersion{},
	)
	s.Require().NoError(err, "Failed to run migrations")
}

// GetDB returns the database connection
func (s *IntegrationTestSuite) GetDB() *gorm.DB {
	return s.db
}

// GetRedisClient returns the Redis client
func (s *IntegrationTestSuite) GetRedisClient() *redis.Client {
	return s.redisClient
}

// SeedTestData inserts common test data
func (s *IntegrationTestSuite) SeedTestData() {
	// Create test tenant
	tenant := &models.Tenant{
		Name:      "test-tenant",
		Subdomain: "test",
		Status:    "ACTIVE",
		Config:    map[string]interface{}{"environment": "test"},
	}
	s.db.Create(tenant)

	// Create test backends
	backends := []*models.Backend{
		{
			ID:                     "backend-v1",
			Name:                   "user-service-v1",
			URL:                    "http://user-service-v1:8080",
			HealthCheckURL:         "/health",
			IsHealthy:              true,
			Weight:                 100,
			ServiceVersion:         "v1.0.0",
			APIVersion:             "v1",
			CompatibleAPIVersions:  models.StringArray{"v1"},
			SupportedFeatures:      models.StringArray{"basic-auth"},
		},
		{
			ID:                     "backend-v2",
			Name:                   "user-service-v2",
			URL:                    "http://user-service-v2:8080",
			HealthCheckURL:         "/health",
			IsHealthy:              true,
			Weight:                 100,
			ServiceVersion:         "v2.0.0",
			APIVersion:             "v2",
			CompatibleAPIVersions:  models.StringArray{"v2", "v1"},
			SupportedFeatures:      models.StringArray{"basic-auth", "oauth2"},
		},
	}
	s.db.Create(&backends)

	// Create test schema
	schema := &models.SchemaVersion{
		ServiceName: "user-service",
		Version:     "v1",
		SchemaHash:  "hash123",
		OpenAPISpec: models.JSONMap{
			"openapi": "3.0.0",
			"info": map[string]interface{}{
				"title":   "User Service API",
				"version": "1.0.0",
			},
			"paths": map[string]interface{}{
				"/users": map[string]interface{}{
					"get": map[string]interface{}{
						"summary": "List users",
						"responses": map[string]interface{}{
							"200": map[string]interface{}{
								"description": "Success",
							},
						},
					},
				},
			},
		},
		IsActive:        true,
		BreakingChanges: models.StringArray{},
	}
	s.db.Create(schema)
}

// TestIntegrationSuite is the entry point for running the integration test suite
func TestIntegrationSuite(t *testing.T) {
	if testing.Short() {
		t.Skip("Skipping integration tests in short mode")
	}

	suite.Run(t, new(IntegrationTestSuite))
}
