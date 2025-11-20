# Integration Tests

This directory contains integration tests for the SAN-RATS middleware using testcontainers.

## Overview

Integration tests validate the complete workflow of the middleware components working together with real external dependencies (PostgreSQL, Redis, OPA).

## Test Suites

### 1. Schema Registry Integration Tests
**File**: `schema_registry_integration_test.go`

Tests end-to-end schema management:
- Schema registration with deduplication
- Schema retrieval with Redis caching
- Schema version listing with pagination
- Schema deletion with usage protection
- Request/response validation using OpenAPI specs

**Key Test Cases**:
- ✅ Register new schema
- ✅ Duplicate schema handling (same hash)
- ✅ Schema retrieval from database and cache
- ✅ List schemas with filtering (active_only, pagination)
- ✅ Soft delete with constraints
- ✅ Request validation against OpenAPI spec

### 2. Version Negotiation Integration Tests
**File**: `version_negotiation_integration_test.go`

Tests version resolution and backend selection:
- Multi-source version precedence (URL > Header > Config > Default)
- Backend selection with version compatibility
- Load balancing with weighted distribution
- Tenant version configuration management
- Version migration workflows

**Key Test Cases**:
- ✅ Version precedence (URL, Accept-Version, X-API-Version, tenant config)
- ✅ Backend selection with feature matching
- ✅ Load balancing across multiple backends
- ✅ Tenant version config CRUD operations
- ✅ Migration with dry-run support
- ✅ Version usage statistics

### 3. Policy Management Integration Tests
**File**: `policy_management_integration_test.go`

Tests policy versioning and shadow mode:
- Policy creation with Rego validation
- Policy activation/deactivation
- Shadow mode for A/B testing
- Divergence tracking and metrics
- Hot-reload from filesystem

**Key Test Cases**:
- ✅ Create policy with Rego validation
- ✅ List policies with filtering
- ✅ Activate/deactivate policies (atomic)
- ✅ Shadow mode toggle
- ✅ Divergence metrics collection
- ✅ Hot-reload from .rego files

## Prerequisites

### Required Software
1. **Docker Desktop** (or Docker Engine + Docker Compose)
   - Version 20.10 or higher
   - Required for testcontainers to spin up PostgreSQL and Redis

2. **Go 1.25+**
   - With CGO enabled (required for some dependencies)

3. **Git** (for version control)

### Environment Setup

#### Windows
```powershell
# Ensure Docker is running
docker ps

# Set CGO if needed (for some test dependencies)
$env:CGO_ENABLED=1

# Verify Go installation
go version
```

#### Linux/macOS
```bash
# Ensure Docker is running
docker ps

# Set CGO if needed
export CGO_ENABLED=1

# Verify Go installation
go version
```

## Running Integration Tests

### Run All Integration Tests
```bash
cd middleware
go test ./test/integration/... -v
```

### Run Specific Test Suite
```bash
# Schema Registry tests only
go test ./test/integration/... -v -run TestSchemaRegistry

# Version Negotiation tests only
go test ./test/integration/... -v -run TestVersionNegotiation

# Policy Management tests only
go test ./test/integration/... -v -run TestPolicyManagement
```

### Run with Coverage
```bash
go test ./test/integration/... -v -cover -coverprofile=coverage_integration.out

# View coverage report
go tool cover -html=coverage_integration.out
```

### Skip Integration Tests (for CI without Docker)
```bash
# Run only fast unit tests
go test ./... -v -short
```

## Test Architecture

### Base Test Suite
**File**: `integration_suite_test.go`

Provides shared infrastructure for all integration tests:
- `IntegrationTestSuite`: Base suite with testcontainers setup
- PostgreSQL container lifecycle management
- Redis container lifecycle management
- Database migrations and seeding
- Setup/teardown hooks

### Lifecycle Hooks

1. **SetupSuite** (once before all tests)
   - Start PostgreSQL container
   - Start Redis container
   - Connect to databases
   - Run migrations

2. **SetupTest** (before each test)
   - Truncate database tables
   - Seed common test data

3. **TearDownTest** (after each test)
   - Flush Redis cache
   - Clean up test data

4. **TearDownSuite** (once after all tests)
   - Close connections
   - Terminate containers

## Test Data

### Common Test Data (auto-seeded)

**Tenant**:
```go
{
    Name:        "test-tenant",
    APIKey:      "test-api-key",
    Active:      true,
    RateLimit:   1000,
    Permissions: ["read", "write"]
}
```

**Backends** (2 versions):
```go
{
    ServiceName: "user-service",
    APIVersion:  "v1" | "v2",
    URL:         "http://user-service-v{X}:8080",
    Healthy:     true
}
```

**Schema**:
```go
{
    ServiceName: "user-service",
    Version:     "v1",
    OpenAPISpec: { /* valid OpenAPI 3.0 spec */ }
}
```

## Docker Containers

### PostgreSQL Container
- **Image**: `postgres:15-alpine`
- **Port**: Randomly assigned by testcontainers
- **Credentials**: `test:test@testdb`
- **Wait Strategy**: "ready to accept connections" log + port listening

### Redis Container
- **Image**: `redis:7-alpine`
- **Port**: Randomly assigned by testcontainers
- **Wait Strategy**: "Ready to accept connections" log + port listening

## Performance Considerations

### Test Execution Time
- **Cold start** (first run): ~30-60 seconds
  - Container image pulls
  - Container startup
  - Database initialization

- **Warm runs** (cached images): ~10-20 seconds
  - Container startup only
  - No image downloads

### Optimization Tips
1. **Parallel execution**: Avoid with Docker containers (resource contention)
2. **Container reuse**: testcontainers handles cleanup automatically
3. **Selective testing**: Use `-run` flag to test specific suites

## CI/CD Integration

### GitHub Actions Example
```yaml
name: Integration Tests

on: [push, pull_request]

jobs:
  integration:
    runs-on: ubuntu-latest
    
    services:
      docker:
        image: docker:24-dind
        options: --privileged
    
    steps:
      - uses: actions/checkout@v3
      
      - name: Set up Go
        uses: actions/setup-go@v4
        with:
          go-version: '1.25'
      
      - name: Run Integration Tests
        run: |
          go test ./test/integration/... -v -cover
```

### GitLab CI Example
```yaml
integration-tests:
  stage: test
  image: golang:1.25
  services:
    - docker:24-dind
  variables:
    DOCKER_HOST: tcp://docker:2375
  script:
    - go test ./test/integration/... -v -cover
```

## Troubleshooting

### Issue: "Cannot connect to Docker daemon"
**Solution**: Ensure Docker Desktop is running
```bash
# Windows
Get-Service docker

# Linux/macOS
systemctl status docker
```

### Issue: "Container startup timeout"
**Solution**: Increase wait timeout or check Docker resources
```go
// In integration_suite_test.go
WaitingFor: wait.ForLog("ready").WithStartupTimeout(120 * time.Second)
```

### Issue: "Port already in use"
**Solution**: testcontainers uses random ports; ensure no conflicts
```bash
# Check for port conflicts
netstat -ano | findstr :5432
netstat -ano | findstr :6379
```

### Issue: "Database migration failed"
**Solution**: Check migration files and PostgreSQL logs
```bash
# View container logs
docker logs <container_id>
```

### Issue: "Tests fail on CI but pass locally"
**Solution**: Ensure Docker-in-Docker (dind) is configured in CI

## Best Practices

1. **Clean State**: Each test should start with a clean database
2. **Isolation**: Tests should not depend on each other
3. **Cleanup**: Use `TearDown` hooks to clean up resources
4. **Idempotency**: Tests should be repeatable with same results
5. **Realistic Data**: Use production-like test data
6. **Error Messages**: Provide clear assertions with meaningful messages

## Test Coverage Goals

| Component | Target Coverage | Current Coverage |
|-----------|----------------|------------------|
| Schema Registry | >85% | ~75% |
| Version Negotiation | >85% | ~70% |
| Policy Management | >80% | ~65% |
| **Overall** | **>80%** | **~70%** |

## Contributing

When adding new integration tests:

1. Extend the appropriate test suite
2. Follow existing naming conventions
3. Add test case to this README
4. Ensure tests pass in isolation
5. Update coverage goals if needed

## Resources

- [testcontainers-go documentation](https://golang.testcontainers.org/)
- [testify assertions](https://pkg.go.dev/github.com/stretchr/testify/assert)
- [Docker Desktop](https://www.docker.com/products/docker-desktop/)

## License

Same as parent project (see root LICENSE file)
