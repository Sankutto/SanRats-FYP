# DEPLOYMENT REPORT

## SanRats: Multi-Tenant HR SaaS Platform with Binding Table Architecture

---

### Team Members

| Name | Role | Component |
|------|------|-----------|
| Rivin Sandeepa | Frontend | Component 1: Micro-Frontend Shell |
| Thusala | Middleware | Component 3: API Gateway & Policy Engine |
| Avishka | Backend | Component 2: Extension Point Services |
| Sachila | Custom Workflow Engine | Component 4: Tenant Customizations |

---

## 1. PROJECT OVERVIEW AND SDLC PROCESS

### 1.1 Project Overview

SanRats is a research-driven proof-of-concept for a multi-tenant HR management SaaS platform. The system demonstrates a novel binding table architecture that enables per-tenant customization without code duplication across four architectural layers: frontend, middleware, backend, and custom workflow engine.

The platform manages core HR functions (employee management, leave, attendance, payroll) while allowing each tenant (TechCorp, HealthCare Inc, ManufacturingCo) to have unique UI components, business logic extensions, and approval workflows driven entirely by configuration rather than conditional code.

### 1.2 SDLC Process

The project follows an **Agile/Iterative** development methodology with the following practices:

**Sprint-Based Development**
Work organized into focused sprints, each targeting specific architectural components and research scenarios.

**Feature Branching**
Git-based workflow with feature branches per component. Each team member maintains branches under their component area. Pull requests are used for code review and integration.

**Continuous Integration**
GitHub Actions CI/CD pipelines automate testing, linting, security scanning, and Docker image publishing on every push to main and develop branches.

**Research-Driven Iteration**
Each sprint validates specific research hypotheses (component swap, feature existence, multi-step workflow customization) with measurable metrics.

**Docker-Based Integration Testing**
All four components are orchestrated via Docker Compose for end-to-end integration validation.

### 1.3 Repository Structure

| Directory | Description | Owner |
|-----------|-------------|-------|
| `sanratsFE/` | Frontend monorepo | Rivin |
| `middleware/` | Go API Gateway | Thusala |
| `sanratsbe/` | Spring Boot backend services | Avishka + Sachila |
| `sanrats-admin/` | Admin dashboard UI | - |
| `docker-compose.yml` | Full system orchestration | Shared |

---

## 2. SOFTWARE SPECIFICATIONS

### 2.1 Operating Systems

| Environment | OS |
|-------------|-----|
| Development | macOS (Darwin 25.2.0) |
| CI/CD Runners | Linux (Ubuntu) |
| PostgreSQL / Redis / MW | Alpine Linux |
| Spring Boot Services | Ubuntu (Eclipse Temurin JRE 23) |

### 2.2 Programming Languages

| Language | Version | Component |
|----------|---------|-----------|
| TypeScript | 5.9.3 | Frontend (shell + 5 remote micro-frontends) |
| Go | 1.24.6 | Middleware / API Gateway |
| Java | 23 | Backend services + custom workflow engine |
| SQL | - | Database schema and seed scripts |
| Rego | - | OPA policy definitions (middleware) |

### 2.3 Frameworks and Runtimes

| Framework / Runtime | Version | Component |
|---------------------|---------|-----------|
| React | 19.1.1 | Frontend UI rendering |
| Webpack (Module Federation) | 5.90.0 | Frontend micro-frontend composition |
| Gin (Go HTTP framework) | 1.9.1 | Middleware HTTP routing |
| Spring Boot | 3.3.5 | Backend services framework |
| Node.js | LTS | Frontend dev server and build tools |

### 2.4 Databases and Data Stores

| Technology | Version | Purpose |
|------------|---------|---------|
| PostgreSQL | 16-alpine | Primary relational database (schema-per-tenant) |
| Redis | 7-alpine | Caching layer (session, config, policy cache) |
| IndexedDB | Browser API | Frontend manifest caching (5-10ms reads) |

### 2.5 Container Runtime

| Technology | Version | Purpose |
|------------|---------|---------|
| Docker | Latest | Containerization of all services |
| Docker Compose | v2 | Multi-service orchestration (12 services) |

---

## 3. TOOLS, PACKAGES, AND THIRD-PARTY LIBRARIES

### 3.1 Frontend | Component 1 | Rivin

#### Shell Application (Host) - Production Dependencies

| Package | Version | Purpose |
|---------|---------|---------|
| react | 19.1.1 | UI rendering library |
| react-dom | 19.1.1 | React DOM renderer |
| react-router-dom | 6.22.0 | Client-side routing |
| @tanstack/react-query | 5.20.0 | Server state management |
| zustand | 4.5.0 | Client state management |
| axios | 1.6.7 | HTTP client for API calls |
| ajv | 8.17.1 | JSON Schema validation |
| lucide-react | 0.323.0 | Icon library |

#### Shell Application (Host) - Development Dependencies

| Package | Version | Purpose |
|---------|---------|---------|
| webpack | 5.90.0 | Module bundler |
| webpack-cli | 5.1.4 | Webpack command-line interface |
| webpack-dev-server | 5.0.2 | Development server with HMR |
| html-webpack-plugin | 5.6.0 | HTML template generation |
| @module-federation/typescript | 2.1.0 | Module Federation type support |
| typescript | 5.9.3 | TypeScript compiler |
| ts-loader | 9.5.1 | TypeScript loader for Webpack |
| tailwindcss | 3.4.1 | Utility-first CSS framework |
| postcss | 8.4.33 | CSS post-processing |
| autoprefixer | 10.4.17 | CSS vendor prefix automation |
| css-loader | 6.9.1 | CSS module loading |
| style-loader | 3.3.4 | CSS injection into DOM |
| postcss-loader | 8.1.0 | PostCSS integration for Webpack |
| eslint | 8.56.0 | JavaScript/TypeScript linter |
| @typescript-eslint/eslint-plugin | 6.19.0 | TypeScript ESLint rules |
| @typescript-eslint/parser | 6.19.0 | TypeScript ESLint parser |
| eslint-plugin-react | 7.33.2 | React-specific ESLint rules |
| eslint-plugin-react-hooks | 4.6.0 | React Hooks linting |
| vitest | 1.2.0 | Unit testing framework |
| @testing-library/react | 14.1.2 | React component testing |
| @testing-library/jest-dom | 6.2.0 | DOM assertion matchers |
| @testing-library/user-event | 14.5.2 | User interaction simulation |
| jsdom | 24.0.0 | Browser environment for tests |

#### Remote Micro-Frontend Packages (5 remotes, shared stack)

| Package | Version | Purpose |
|---------|---------|---------|
| react | 19.1.1 | Shared singleton (not bundled) |
| react-dom | 19.1.1 | Shared singleton (not bundled) |
| lucide-react | 0.323.0 | Icons |
| @sanrats/types | 1.0.0 | Shared TypeScript types (local) |
| @sanrats/utils | 1.0.0 | Shared utilities (local) |
| typescript | 5.9.3 | TypeScript compiler |
| webpack | 5.90.0 | Module bundler |
| webpack-cli | 5.1.4 | CLI |
| webpack-dev-server | 5.0.2 | Dev server |
| html-webpack-plugin | 5.6.0 | HTML template |
| ts-loader | 9.5.1 | TypeScript loader |

#### Remote Packages

| Package Name | Dev Port |
|-------------|----------|
| @sanrats/remote-tech-onboarding | 3001 |
| @sanrats/remote-healthcare-license | 3002 |
| @sanrats/remote-tech-commission | 3003 |
| @sanrats/remote-manufacturing-leave | 3004 |
| @sanrats/remote-tech-project-approval | 3005 |

#### Shared Internal Packages

| Package Name | Description |
|-------------|-------------|
| @sanrats/types | TypeScript type definitions for manifests, tenants, API contracts |
| @sanrats/utils | Shared utility functions across shell and remotes |

---

### 3.2 Middleware | Component 3 | Thusala

#### Core Dependencies

| Package | Version | Purpose |
|---------|---------|---------|
| github.com/gin-gonic/gin | 1.9.1 | HTTP web framework |
| github.com/open-policy-agent/opa | 1.10.0 | Policy engine (Rego evaluation) |
| gorm.io/gorm | 1.31.0 | ORM for PostgreSQL |
| gorm.io/driver/postgres | 1.6.0 | PostgreSQL driver for GORM |
| gorm.io/driver/sqlite | 1.6.0 | SQLite driver (testing) |
| github.com/go-redis/redis/v8 | 8.11.5 | Redis client for caching |
| github.com/golang-jwt/jwt/v5 | 5.3.0 | JWT token handling |
| github.com/google/uuid | 1.6.0 | UUID generation |
| github.com/lib/pq | 1.10.9 | PostgreSQL driver (raw SQL) |
| github.com/spf13/viper | 1.21.0 | Configuration management |
| github.com/fsnotify/fsnotify | 1.9.0 | File system notifications |

#### API and Documentation

| Package | Version | Purpose |
|---------|---------|---------|
| github.com/getkin/kin-openapi | 0.129.0 | OpenAPI schema parsing |
| github.com/oasdiff/oasdiff | 1.11.0 | OpenAPI diff / compatibility checking |
| github.com/swaggo/swag | 1.16.4 | Swagger documentation generation |
| github.com/swaggo/gin-swagger | 1.6.0 | Swagger UI middleware |
| github.com/swaggo/files | 1.0.1 | Swagger static files |

#### Observability

| Package | Version | Purpose |
|---------|---------|---------|
| github.com/prometheus/client_golang | 1.23.2 | Prometheus metrics export |
| go.uber.org/zap | 1.27.0 | Structured logging |
| gopkg.in/natefinch/lumberjack.v2 | 2.2.1 | Log file rotation |

#### Testing and Quality

| Package | Version | Purpose |
|---------|---------|---------|
| github.com/stretchr/testify | 1.11.1 | Test assertions and mocking |
| github.com/testcontainers/testcontainers-go | 0.40.0 | Container-based integration tests |

---

### 3.3 Backend Services | Component 2 | Avishka

#### Spring Boot Starters

| Dependency | Version | Purpose |
|-----------|---------|---------|
| Spring Boot Starter Web | 3.3.5 | REST API support |
| Spring Boot Starter Data JPA | 3.3.5 | ORM / database access |
| Spring Boot Starter Validation | 3.3.5 | Input validation |
| Spring Boot Starter AOP | 3.3.5 | Aspect-oriented programming |
| Spring Boot Starter Actuator | 3.3.5 | Health checks and metrics |
| Spring Boot Starter Data Redis | 3.3.5 | Redis integration |
| Spring Boot Starter Test | 3.3.5 | Testing support |

#### Third-Party Libraries

| Dependency | Version | Purpose |
|-----------|---------|---------|
| PostgreSQL JDBC Driver | (managed) | Database connectivity |
| Flyway Core | 10.4.1 | Database migrations |
| Flyway Database PostgreSQL | 10.4.1 | PostgreSQL migration support |
| Lombok | 1.18.34 | Boilerplate code reduction |
| JJWT (API + Impl + Jackson) | 0.12.6 | JWT authentication |
| Hypersistence Utils | 3.8.3 | JSONB column support |
| Resilience4j Spring Boot 3 | 2.2.0 | Circuit breaker / retry patterns |
| SpringDoc OpenAPI | 2.6.0 | API documentation (Swagger UI) |

#### Testing

| Dependency | Version | Purpose |
|-----------|---------|---------|
| JUnit 5 | (managed) | Unit testing framework |
| Mockito Core | 5.14.2 | Mocking framework |
| Mockito Subclass | 5.14.2 | Java 23 mock support |

#### Build Tools

| Tool | Version | Purpose |
|------|---------|---------|
| Maven | 3.9 | Build and dependency management |
| Maven Compiler Plugin | 3.13.0 | Java 23 compilation |
| Maven Surefire Plugin | 3.5.2 | Test execution |

---

### 3.4 Custom Workflow Engine | Component 4 | Sachila

The custom workflow engine is implemented as tenant-specific customization modules within the backend monorepo.

| Module | Purpose |
|--------|---------|
| extension-point-sdk | SDK for defining @ExtensionPoint annotations |
| techcorp-customizations | TechCorp-specific business logic |
| healthcare-customizations | HealthCare-specific business logic |
| manufacturing-customizations | Manufacturing-specific business logic |

These modules use Spring AOP (Aspect-Oriented Programming) to intercept annotated extension points in base services and apply tenant-specific logic at runtime. Each customization module is deployed as a separate Spring Boot service with its own Docker container.

Key dependencies are the same as the backend (Spring Boot 3.3.5, Java 23) plus the extension-point-sdk which provides the @ExtensionPoint annotation and the AOP-based resolution mechanism.

---

## 4. DEPLOYMENT PROCESS

### 4.1 Prerequisites

| Tool | Version | Required For |
|------|---------|-------------|
| Docker + Docker Compose | v2 | Container orchestration |
| Git | Latest | Source code checkout |
| Node.js + npm | LTS | Frontend development |
| Go | 1.24.6 | Middleware development (optional*) |
| Java + Maven | 23 / 3.9 | Backend development (optional*) |

> *Docker handles the build for middleware and backend. Local installs only needed for development outside containers.*

### 4.2 Full System Deployment (Docker Compose)

**Step 1 - Clone the repository**
```
git clone <repository-url>
cd SanRats-FYP
```

**Step 2 - Start all services**
```
docker-compose up -d
```

**Startup Order (12 services):**

| Order | Service | Port | Depends On |
|-------|---------|------|-----------|
| 1 | PostgreSQL | 5432 | (none - starts first, runs init-tenants.sql) |
| 2 | Redis | 6379 | (none - starts alongside PostgreSQL) |
| 3 | TABEPM Service | 8085 | PostgreSQL, Redis |
| 4 | Employee Service | 8081 | TABEPM |
| 5 | Leave Service | 8082 | TABEPM |
| 6 | Attendance Service | 8083 | TABEPM |
| 7 | Payroll Service | 8084 | TABEPM |
| 8 | TechCorp Customizations | 8091 | TABEPM |
| 9 | HealthCare Customizations | 8092 | TABEPM |
| 10 | Manufacturing Customizations | 8093 | TABEPM |
| 11 | Middleware / API Gateway | 8080 | All backend services |
| 12 | Admin UI | 5927 | Middleware |

**Step 3 - Verify services**
```
docker-compose ps
curl http://localhost:8080/health
curl http://localhost:8085/actuator/health
```

**Step 4 - Start frontend dev servers (not containerized)**
```
cd sanratsFE/packages/shell && npm run dev                          # port 3000
cd sanratsFE/packages/remote-tech-onboarding && npm run dev         # port 3001
cd sanratsFE/packages/remote-healthcare-license && npm run dev      # port 3002
cd sanratsFE/packages/remote-tech-commission && npm run dev          # port 3003
cd sanratsFE/packages/remote-manufacturing-leave && npm run dev      # port 3004
cd sanratsFE/packages/remote-tech-project-approval && npm run dev    # port 3005
```

### 4.3 Build Process Per Component

#### Frontend Build
```
cd sanratsFE/packages/shell
npm install
npm run build
# Output: dist/ directory with bundled JS, CSS, and HTML
```

Each remote micro-frontend:
```
cd sanratsFE/packages/remote-<name>
npm install && npm run build
# Output: dist/remoteEntry.js (Module Federation entry point)
```

#### Middleware Build (Docker multi-stage)

| Stage | Base Image | Commands |
|-------|-----------|----------|
| Builder | golang:1.25.3-alpine | `go mod download` then `CGO_ENABLED=0 GOOS=linux go build -a -installsuffix cgo -o middleware ./cmd/server` |
| Runtime | alpine:latest | Copies binary, configs, docs, and API specs. Exposes port 8080 |

#### Backend Build (Docker multi-stage)

| Stage | Base Image | Commands |
|-------|-----------|----------|
| Builder | maven:3.9-eclipse-temurin-23 | `mvn dependency:go-offline -B` then `mvn clean package -DskipTests -B` |
| Runtime | eclipse-temurin:23-jre | 8 separate targets: tabepm, employee, leave, attendance, payroll, techcorp, healthcare, manufacturing. Each copies its JAR and exposes its port. |

### 4.4 CI/CD Pipeline

#### Workflow: `middleware-ci.yml`
**Triggers:** Push/PR to main or develop (middleware/ path changes)

| Job | Description |
|-----|-------------|
| Lint & Format Check | gofmt, go vet, golangci-lint v1.61.0 |
| Unit Tests | go test with race detection and coverage |
| Integration Tests | PostgreSQL 15, Redis 7, OPA 0.60.0 service containers |
| Coverage Report | Merged unit + integration, 70% threshold enforced |
| Build Binary | middleware + migrate binaries |
| Docker Build Test | Validates Dockerfile builds successfully |
| Security Scan | gosec vulnerability scanner |

#### Workflow: `docker-publish.yml`
**Triggers:** Manual (workflow_dispatch)

| Job | Description |
|-----|-------------|
| Prepare Build Matrix | Detects which services changed |
| Build Middleware | Builds and pushes to ghcr.io |
| Build Admin Frontend | Builds and pushes to ghcr.io |
| Build Backend Services | Builds and pushes to ghcr.io |
| Security Scan | Trivy vulnerability scanner on all images |

**Registry:** GitHub Container Registry (ghcr.io)
**Platforms:** linux/amd64, linux/arm64

---

## 5. PLATFORM, SERVER, AND CLOUD CONFIGURATION

### 5.1 Service Port Allocation

| Service | Container Name | Port |
|---------|---------------|------|
| PostgreSQL | sanrats-postgres | 5432 |
| Redis | sanrats-redis | 6379 |
| Middleware / API Gateway | sanrats-middleware | 8080 |
| TABEPM Service | sanrats-tabepm | 8085 |
| Employee Service | sanrats-employee | 8081 |
| Leave Service | sanrats-leave | 8082 |
| Attendance Service | sanrats-attendance | 8083 |
| Payroll Service | sanrats-payroll | 8084 |
| TechCorp Customizations | sanrats-techcorp | 8091 |
| HealthCare Customizations | sanrats-healthcare | 8092 |
| Manufacturing Customizations | sanrats-manufacturing | 8093 |
| Admin UI | sanrats-admin-ui | 5927 |
| Frontend Shell (dev) | - | 3000 |
| Remote: Tech Onboarding | - | 3001 |
| Remote: Healthcare License | - | 3002 |
| Remote: Tech Commission | - | 3003 |
| Remote: Manufacturing Leave | - | 3004 |
| Remote: Tech Project Approval | - | 3005 |

### 5.2 Network Configuration

| Property | Value |
|----------|-------|
| Network Name | sanrats-network |
| Driver | Docker bridge |
| Communication | All containerized services communicate on this internal network |
| External Access | Port mappings expose services to the host for development |
| Frontend CORS | Remote micro-frontends set `Access-Control-Allow-Origin: *` for cross-origin Module Federation script loading |

### 5.3 Database Configuration

| Property | Value |
|----------|-------|
| Database Name | sanratsdb |
| Engine | PostgreSQL 16 |
| Username | postgres |
| Password | root (development only) |
| Connection URL | `jdbc:postgresql://postgres:5432/sanratsdb` |

**Multi-Tenancy Strategy: Schema-per-tenant**

| Schema | Tenant |
|--------|--------|
| tenant_001 | TechCorp |
| tenant_002 | HealthCare Inc |
| tenant_003 | ManufacturingCo |

- **Tables per schema:** employee, leave, leave_balance, attendance, payroll
- **Schema switching:** Based on `X-Tenant-ID` request header
- **Init script:** `sanratsbe/docker/init-scripts/init-tenants.sql` (creates schemas, tables, indexes, and seeds 3 test employees per tenant)
- **Data volume:** `postgres_data` (Docker named volume, persists across restarts)

### 5.4 Redis Configuration

| Property | Value |
|----------|-------|
| Host | redis (internal) / localhost (external) |
| Port | 6379 |
| Volume | redis_data (Docker named volume) |
| Purpose | Session caching, configuration caching, policy evaluation caching |

### 5.5 Environment Variables

#### Backend Services (Spring Boot)

| Variable | Description |
|----------|-------------|
| SPRING_DATASOURCE_URL | PostgreSQL connection string |
| SPRING_DATASOURCE_USERNAME | Database username |
| SPRING_DATASOURCE_PASSWORD | Database password |
| SPRING_DATA_REDIS_HOST | Redis hostname |
| SPRING_DATA_REDIS_PORT | Redis port |
| TABEPM_SERVICE_URL | TABEPM service endpoint |

#### Middleware (Go)

| Variable | Description |
|----------|-------------|
| POSTGRES_HOST | PostgreSQL hostname |
| POSTGRES_PORT | PostgreSQL port |
| POSTGRES_DB | Database name |
| POSTGRES_USER | Database username |
| POSTGRES_PASSWORD | Database password |
| REDIS_HOST | Redis hostname |
| REDIS_PORT | Redis port |
| BACKEND_BASE_URL | Default backend service URL |
| TABEPM_SERVICE_URL | TABEPM service URL |
| LOG_LEVEL | Logging level (info / debug / warn / error) |
| ENABLE_FILE_LOGGING | Enable file-based logging |

#### Admin UI

| Variable | Description |
|----------|-------------|
| VITE_API_BASE_URL | API base URL (middleware) |
| VITE_MIDDLEWARE_URL | Middleware URL |

#### Frontend (Runtime Config)

| Key | Value |
|-----|-------|
| API_CONFIG.baseURL | `http://localhost:8080/api/v1` |
| BACKEND_SERVICES.leave | `http://localhost:8082` |
| BACKEND_SERVICES.employee | `http://localhost:8081` |
| BACKEND_SERVICES.attendance | `http://localhost:8083` |
| BACKEND_SERVICES.payroll | `http://localhost:8084` |

### 5.6 Health Checks

| Service | Command | Interval | Start Period |
|---------|---------|----------|-------------|
| PostgreSQL | `pg_isready -U postgres` | 10s | - |
| Redis | `redis-cli ping` | 10s | - |
| Middleware | `curl -f http://localhost:8080/health` | 30s | 30s |
| Spring Boot | `wget http://localhost:<port>/actuator/health` | 10s | 90s (JVM warmup) |

### 5.7 Docker Volumes

| Volume Name | Purpose |
|------------|---------|
| postgres_data | PostgreSQL data persistence |
| redis_data | Redis data persistence |
| go_modules_cache | Go module cache (build optimization) |
| admin_node_modules | Admin UI node_modules persistence |
| middleware_logs | Middleware log file storage |

---

## 6. TEST CASES AND TEST SCRIPTS

### 6.1 Frontend Testing | Vitest + React Testing Library

| Property | Value |
|----------|-------|
| Framework | Vitest 1.2.0 with jsdom 24.0.0 environment |
| Assertion Library | @testing-library/jest-dom 6.2.0 |
| Component Testing | @testing-library/react 14.1.2 |

| Test File | What It Tests |
|-----------|--------------|
| `sanratsFE/packages/shell/src/App.test.tsx` | Basic React rendering and component setup |

**Run Commands:**

| Command | Purpose |
|---------|---------|
| `npm run test` | Run unit tests |
| `npm run test:integration` | Run integration tests (separate config) |
| `npm run type-check` | TypeScript type validation (`tsc --noEmit`) |
| `npm run lint` | ESLint linting (`src --ext .ts,.tsx`) |

**Build Verification (`npm run build`):**

| Metric | Value |
|--------|-------|
| Shell bundle size | 142.7 KB gzipped |
| Remote bundle size (avg) | ~11 KB gzipped |
| Hardcoded remotes | 0 |
| Tenant conditionals | 0 |

---

### 6.2 Middleware Testing | Go testing + Testify

| Property | Value |
|----------|-------|
| Framework | Go standard testing package |
| Assertion Library | github.com/stretchr/testify 1.11.1 |
| Integration | github.com/testcontainers/testcontainers-go 0.40.0 |

#### Unit Tests (11 files)

| Test File | What It Tests |
|-----------|--------------|
| `internal/resolution/version_resolver_test.go` | API version negotiation and compatibility |
| `internal/resolution/backend_selector_test.go` | Tenant-to-backend routing resolution |
| `internal/gateway/circuit_breaker_test.go` | Circuit breaker state transitions |
| `internal/gateway/proxy_circuit_breaker_test.go` | Proxy-level circuit breaker integration |
| `internal/gateway/customization_validator_test.go` | Customization payload validation |
| `internal/gateway/endpoint_policy_test.go` | Endpoint-level OPA policy enforcement |
| `internal/gateway/middleware_test.go` | HTTP middleware chain (auth, tenant, logging) |
| `internal/gateway/proxy_test.go` | Reverse proxy routing and header injection |
| `internal/policy/policy_version_service_test.go` | Policy versioning and cache invalidation |
| `internal/registry/schema_registry_test.go` | OpenAPI schema registration and retrieval |
| `pkg/opa/engine_test.go` | OPA engine initialization and evaluation |

#### Integration Tests (4 files)

| Test File | What It Tests |
|-----------|--------------|
| `test/integration/integration_suite_test.go` | Suite setup (PostgreSQL, Redis, OPA containers) |
| `test/integration/policy_management_integration_test.go` | End-to-end policy CRUD and enforcement |
| `test/integration/schema_registry_integration_test.go` | End-to-end schema registration and compatibility |
| `test/integration/version_negotiation_integration_test.go` | End-to-end API version negotiation |

**Run Commands:**

| Command | Purpose |
|---------|---------|
| `go test ./internal/... ./pkg/... -v -short -race` | Unit tests with race detection |
| `go test ./test/integration/... -v -timeout 10m` | Integration tests |

**CI Coverage:** Merged unit + integration reports, 70% threshold enforced

---

### 6.3 Backend Testing | JUnit 5 + Mockito

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Spring Boot Starter Test) |
| Mocking | Mockito 5.14.2 with Mockito Subclass (Java 23 support) |
| Integration | Spring Boot Test with @SpringBootTest |

#### Service Layer Tests

| Test Class | What It Tests |
|-----------|--------------|
| `ResolutionServiceTest.java` | Binding table resolution for tenant + customization |
| `TenantServiceTest.java` | Tenant CRUD and configuration management |
| `ValidationServiceTest.java` | Input validation for configurations and policies |
| `SessionCustomizationServiceTest.java` | Session-based customization caching and resolution |
| `BulkValidationServiceTest.java` | Bulk validation of multiple configurations |

#### Controller Integration Tests

| Test Class | What It Tests |
|-----------|--------------|
| `ResolutionControllerIntegrationTest.java` | End-to-end REST API for resolution endpoints |
| `SessionControllerIntegrationTest.java` | End-to-end REST API for session management |
| `ConfigurationControllerTest.java` | Configuration CRUD REST endpoints |
| `BulkValidationControllerTest.java` | Bulk validation REST endpoints |

**Run Commands:**

| Command | Purpose |
|---------|---------|
| `mvn test` | Run all tests |
| `mvn test -pl tabepm-service` | Run tests for specific module |
| `mvn clean package -DskipTests -B` | Build without tests |

**JVM Arguments for Java 23 Compatibility:**
```
--add-opens java.base/java.lang=ALL-UNNAMED
--add-opens java.base/java.lang.reflect=ALL-UNNAMED
--add-opens java.base/java.util=ALL-UNNAMED
--add-opens java.base/java.time=ALL-UNNAMED
```

---

### 6.4 Security Testing

**Middleware:**
- gosec (Go Security Checker) - scans for common vulnerabilities, runs in CI pipeline

**Docker Images:**
- Trivy vulnerability scanner - runs against all published images, results uploaded to GitHub Security tab

**CI Linting:**
- golangci-lint v1.61.0 - Go code quality
- ESLint 8.56.0 - TypeScript and React code quality

---

*End of Deployment Report*
