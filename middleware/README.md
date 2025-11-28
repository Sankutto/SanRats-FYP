# SAN-RATS Middleware

**Version-Aware Schema Validation Middleware for Multi-Tenant Microservice Orchestration**

[![Go Version](https://img.shields.io/badge/Go-1.25+-00ADD8?style=flat&logo=go)](https://golang.org)
[![License](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Research](https://img.shields.io/badge/Research-SLIIT-orange)](https://www.sliit.lk)

## 🎯 Project Overview

SAN-RATS Middleware is a research-driven API gateway component that enables intelligent multi-tenant microservice orchestration through:

- **Dynamic Schema Validation**: OpenAPI 3.x schema registration and validation with breaking change detection
- **Version Negotiation**: Multi-source version resolution (URL > Header > Tenant Config > Default)
- **Policy Versioning**: Hot-reloadable OPA policies with shadow mode testing
- **Tenant Lifecycle Management**: Zero-downtime version migrations with rollback support

### Research Context

This middleware serves as the cross-layer validation component in the SAN-RATS research project, exploring:
- Schema evolution patterns in multi-tenant systems
- Policy versioning with A/B testing (shadow mode)
- Breaking change detection automation
- Version-aware load balancing algorithms

---

## 📋 Table of Contents

- [Features](#-features)
- [Architecture](#-architecture)
- [Installation](#-installation)
- [Quick Start](#-quick-start)
- [API Documentation](#-api-documentation)
- [Configuration](#-configuration)
- [Testing](#-testing)
- [Development](#-development)
- [Contributing](#-contributing)
- [License](#-license)

---

## ✨ Features

### Schema Management
- ✅ OpenAPI 3.x schema registration with validation
- ✅ Automatic schema deduplication (SHA-256 hashing)
- ✅ Breaking change detection using `oasdiff`
- ✅ CI/CD webhook integration for pre-deployment validation
- ✅ Version-aware schema caching (Redis)

### Version Negotiation
- ✅ Multi-source version resolution with precedence:
  1. URL-based (`/api/v2/users`)
  2. `Accept-Version` header
  3. `X-API-Version` header
  4. Tenant configuration
  5. Default fallback (v1)
- ✅ Semantic versioning support (v2, v2.0, v2.0.0)
- ✅ Per-tenant version pinning
- ✅ Context-aware version resolution
- ✅ Version normalization utilities

### Backend Selection
- ✅ Version compatibility filtering with PostgreSQL array types
- ✅ Feature-based backend matching
- ✅ Weighted load balancing (connection-aware)
- ✅ Health check integration
- ✅ Compatible API version tracking per backend
- ✅ Breaking changes metadata support

### Policy Versioning
- ✅ OPA (Open Policy Agent) integration
- ✅ Hot-reload from `.rego` files with `fsnotify`
- ✅ Shadow mode for policy A/B testing
- ✅ Divergence tracking and metrics
- ✅ Policy activation/deactivation

### Tenant Management
- ✅ Per-tenant version preferences
- ✅ Feature flags per tenant
- ✅ Gradual rollout support (rollout percentage)
- ✅ Migration status tracking
- ✅ Version usage statistics

---

## 🏗 Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                     Client Request                           │
└────────────────────────┬────────────────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────────────────┐
│             Version Negotiation Layer                        │
│  URL > Accept-Version > X-API-Version > Tenant Config > v1   │
└────────────────────────┬────────────────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────────────────┐
│           Schema Validation Middleware                       │
│      Request/Response validation against OpenAPI spec        │
└────────────────────────┬────────────────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────────────────┐
│              Policy Evaluation (OPA)                         │
│      Active Policy + Shadow Policies (parallel)              │
└────────────────────────┬────────────────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────────────────┐
│          Backend Selection & Load Balancing                  │
│    Version-compatible + Feature-matched + Weighted LB        │
└────────────────────────┬────────────────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────────────────┐
│                Backend Microservice                          │
└─────────────────────────────────────────────────────────────┘
```

### Technology Stack

| Component | Technology | Purpose |
|-----------|-----------|---------|
| Language | Go 1.25+ | High-performance runtime |
| HTTP Framework | Gin v1.11.0 | Web framework |
| ORM | GORM v1.31.0 | Database abstraction |
| Database | PostgreSQL 16+ | Persistent storage |
| Cache | Redis 7+ | Schema & config caching |
| Policy Engine | Open Policy Agent v1.10.0 | Policy evaluation |
| Schema Validation | kin-openapi v0.120.0 | OpenAPI 3.x validation |
| Change Detection | oasdiff v1.11.0 | Breaking change detection |
| File Watching | fsnotify v1.8.0 | Hot-reload mechanism |
| Logging | Zap v1.27.0 | Structured logging |
| Metrics | Prometheus v1.23.2 | Observability |

---

## 🚀 Installation

### Prerequisites

- **Go**: 1.25 or higher
- **PostgreSQL**: 16 or higher
- **Redis**: 7 or higher
- **GCC**: Required for CGO (SQLite tests)

### Clone Repository

```bash
git clone https://github.com/Sankutto/san-rats.git
cd san-rats/middleware
```

### Install Dependencies

```bash
go mod download
go mod tidy
```

### Database Setup

```bash
# Create database
createdb sanrats_middleware

# Run migrations (in order)
psql -d sanrats_middleware -f scripts/migrations/001_add_backend_versioning.sql
psql -d sanrats_middleware -f scripts/migrations/002_create_schema_versions.sql
psql -d sanrats_middleware -f scripts/migrations/003_create_tenant_version_configs.sql
psql -d sanrats_middleware -f scripts/migrations/004_create_policy_versions.sql

# Or use the Makefile
make migrate
```

### Configuration

Create `internal/config/config.yaml`:

```yaml
server:
  port: 8080
  host: "0.0.0.0"

database:
  host: localhost
  port: 5432
  user: postgres
  password: postgres
  dbname: sanrats_middleware
  sslmode: disable

redis:
  host: localhost
  port: 6379
  password: ""
  db: 0

opa:
  bundle_path: ./policies
  bundle_name: san-rats-policies
  decision_path: "tenant/route/allow"

logging:
  level: info
  format: json
```

---

## 🏁 Quick Start

### Start Services

```bash
# Start PostgreSQL (Docker)
docker run -d --name postgres \
  -e POSTGRES_PASSWORD=postgres \
  -e POSTGRES_DB=sanrats_middleware \
  -p 5432:5432 postgres:16

# Start Redis (Docker)
docker run -d --name redis \
  -p 6379:6379 redis:7

# Run middleware
go run cmd/server/main.go
```

### Register a Schema

```bash
curl -X POST http://localhost:8080/internal/schemas \
  -H "Content-Type: application/json" \
  -d '{
    "service_name": "user-service",
    "version": "1.0.0",
    "api_version": "v1",
    "openapi_spec": {
      "openapi": "3.0.0",
      "info": {
        "title": "User Service",
        "version": "1.0.0"
      },
      "paths": {
        "/users": {
          "get": {
            "responses": {
              "200": {
                "description": "Success"
              }
            }
          }
        }
      }
    },
    "registered_by": "admin@example.com"
  }'
```

### Configure Tenant Version

```bash
curl -X POST http://localhost:8080/admin/tenants/tenant-123/version-config \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '{
    "preferred_api_version": "v1",
    "fallback_api_version": "v1",
    "enabled_features": ["pagination", "filtering"],
    "rollout_percentage": 100
  }'
```

### Make a Versioned Request

```bash
# URL-based version
curl http://localhost:8080/api/v1/users \
  -H "X-Tenant-ID: tenant-123"

# Header-based version
curl http://localhost:8080/api/users \
  -H "Accept-Version: v1" \
  -H "X-Tenant-ID: tenant-123"
```

---

## 📚 API Documentation

### Interactive Documentation

**Swagger UI**: Visit `/docs` endpoint (when server is running)

**OpenAPI Spec**: `docs/openapi.yaml`

### API Endpoints

#### Schema Registry
- `POST /internal/schemas` - Register schema
- `GET /internal/schemas/:service/:version` - Get schema
- `GET /internal/schemas/:service` - List versions
- `DELETE /internal/schemas/:id` - Delete schema

#### CI/CD Webhooks
- `POST /webhooks/schema-validation` - Validate schema changes

#### Version Management
- `GET /admin/tenants/:id/version-config` - Get tenant config
- `POST /admin/tenants/:id/version-config` - Set tenant config
- `POST /admin/tenants/:id/migrate-version` - Migrate tenant
- `GET /admin/versions/usage` - Version statistics

#### Policy Management
- `POST /admin/policies` - Create policy
- `GET /admin/policies` - List policies
- `PUT /admin/policies/:id/activate` - Activate policy
- `PUT /admin/policies/:id/shadow` - Toggle shadow mode
- `GET /admin/policies/:id/divergence` - Divergence stats
- `POST /admin/policies/reload` - Hot-reload policies

---

## ⚙ Configuration

### Environment Variables

```bash
# Server
export SERVER_PORT=8080
export SERVER_HOST=0.0.0.0

# Database
export DB_HOST=localhost
export DB_PORT=5432
export DB_USER=postgres
export DB_PASSWORD=postgres
export DB_NAME=sanrats_middleware

# Redis
export REDIS_HOST=localhost
export REDIS_PORT=6379

# OPA
export OPA_BUNDLE_PATH=./policies
export OPA_BUNDLE_NAME=san-rats-policies

# Logging
export LOG_LEVEL=info
export LOG_FORMAT=json
```

### Feature Flags

| Flag | Default | Description |
|------|---------|-------------|
| `ENABLE_SCHEMA_CACHE` | true | Enable Redis caching |
| `ENABLE_POLICY_SHADOW` | true | Enable shadow mode |
| `ENABLE_HOT_RELOAD` | true | Enable policy hot-reload |
| `SCHEMA_CACHE_TTL` | 3600 | Cache TTL (seconds) |

---

## 🧪 Testing

### Unit Tests

```bash
# Run all tests
CGO_ENABLED=1 go test ./... -v

# Run with coverage
CGO_ENABLED=1 go test ./... -cover -coverprofile=coverage.out
go tool cover -html=coverage.out -o coverage.html

# Run specific package
CGO_ENABLED=1 go test ./internal/resolution/... -v
```

### Integration Tests

```bash
# Run integration tests (requires Docker)
docker-compose -f docker-compose.test.yml up -d
CGO_ENABLED=1 go test ./test/integration/... -v
docker-compose -f docker-compose.test.yml down
```

### Test Files

**Unit Tests:**
- `internal/resolution/version_resolver_test.go` - Version resolution logic (6 tests)
- `internal/resolution/backend_selector_test.go` - Backend selection (3 tests)
- `internal/registry/schema_registry_test.go` - Schema validation & storage
- `internal/policy/policy_version_service_test.go` - Policy management

**Integration Tests:**
- `test/integration/version_negotiation_integration_test.go` - End-to-end version flows
- `test/integration/schema_registry_integration_test.go` - Schema lifecycle
- `test/integration/policy_management_integration_test.go` - Policy hot-reload & shadow mode

**Test Coverage**: ~65% (Target: >80%)

**Note**: Tests require `CGO_ENABLED=1` for SQLite in-memory database

**See**: `TESTING_SUMMARY.md` and `INTEGRATION_TESTS_COMPLETE.md` for detailed documentation

---

## 🛠 Development

### Project Structure

```
middleware/
├── cmd/
│   └── server/
│       └── main.go                 # Entry point
├── internal/
│   ├── binding/                    # Request binding utilities
│   ├── config/                     # Configuration management
│   ├── gateway/                    # HTTP handlers & middleware
│   ├── models/                     # Data models
│   ├── observability/              # Metrics & monitoring
│   ├── policy/                     # Policy management
│   ├── proxy/                      # Reverse proxy logic
│   ├── registry/                   # Schema registry
│   ├── resolution/                 # Version resolution & backend selection
│   └── tests/                      # Integration tests
├── pkg/
│   ├── cache/                      # Redis cache client
│   ├── database/                   # PostgreSQL client
│   ├── errors/                     # Error handling
│   ├── logger/                     # Logging utilities
│   └── opa/                        # OPA engine wrapper
├── policies/                       # Rego policy files
├── scripts/
│   └── migrations/                 # SQL migrations
├── docs/                           # Documentation
└── go.mod                          # Go dependencies
```

### Build

```bash
# Development build
go build -o bin/middleware cmd/server/main.go

# Production build (optimized)
go build -ldflags="-s -w" -o bin/middleware cmd/server/main.go

# Build all packages
go build ./...

# Using Makefile
make build        # Development build
make build-prod   # Production build
```

### Run

```bash
# Development mode (hot-reload recommended: air)
go run cmd/server/main.go

# Production mode
./bin/middleware

# Using Makefile
make run          # Development mode
make test         # Run tests
make migrate      # Run database migrations
```

### Docker

```bash
# Build image
docker build -t sanrats-middleware:latest .

# Run container
docker run -d \
  -p 8080:8080 \
  -e DB_HOST=postgres \
  -e REDIS_HOST=redis \
  sanrats-middleware:latest
```

---

## 👥 Contributing

This is a research project. Contributions are welcome!

### Development Workflow

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/amazing-feature`)
3. Commit changes (`git commit -m 'Add amazing feature'`)
4. Push to branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

### Coding Standards

- Follow [Effective Go](https://golang.org/doc/effective_go.html)
- Run `gofmt` before committing
- Write tests for new features
- Update documentation as needed

---

## 📄 License

This project is licensed under the MIT License - see [LICENSE](LICENSE) file for details.

---

## 📧 Contact

**Research Team**: SLIIT - Faculty of Computing

**Project Maintainer**: Sankutto ([GitHub](https://github.com/Sankutto))

**Institution**: Sri Lanka Institute of Information Technology (SLIIT)

---

## 🙏 Acknowledgments

- **Open Policy Agent** community for policy engine
- **kin-openapi** team for OpenAPI validation
- **oasdiff** for breaking change detection
- **SLIIT** for research support

---

## 📊 Project Status

**Current Phase**: Implementation & Testing Complete (v1.0)

**Implementation Progress**: 23/23 tasks complete (100%)

✅ Phase 1: Foundation (Models & Migrations) - **Complete**  
✅ Phase 2: Schema Registry Core - **Complete**  
✅ Phase 3: Version Negotiation & Routing - **Complete**  
✅ Phase 4: Policy Versioning - **Complete**  
✅ Phase 5: Testing & Documentation - **Complete**

**Implemented Features:**
- ✅ Schema registry with breaking change detection
- ✅ Version negotiation (URL/Header/Tenant Config)
- ✅ Backend version compatibility matching
- ✅ Policy hot-reload with shadow mode
- ✅ Tenant version migration workflows
- ✅ Integration test suite with Docker Compose
- ✅ CI/CD webhook validation endpoints

**Next Steps**:
1. Performance benchmarking & optimization
2. Production deployment with Kubernetes
3. Monitoring & alerting integration
4. Research paper publication

---

*Built with ❤️ for Multi-Tenant Microservice Research*
