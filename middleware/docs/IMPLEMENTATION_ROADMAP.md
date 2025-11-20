# Implementation Roadmap: Version-Aware Schema Validation Middleware

## Document Information
- **Project**: SAN-RATS Middleware Component
- **Version**: 1.0
- **Date**: November 2025
- **Status**: Planning Phase

---

## Table of Contents
1. [Implementation Phases](#implementation-phases)
2. [Phase 1: Foundation](#phase-1-foundation)
3. [Phase 2: Schema Registry](#phase-2-schema-registry)
4. [Phase 3: Version Management](#phase-3-version-management)
5. [Phase 4: Policy Engine](#phase-4-policy-engine)
6. [Phase 5: Testing & Validation](#phase-5-testing--validation)
7. [GitHub Issues Template](#github-issues-template)

---

## 1. Implementation Phases

### Overview
```
Phase 1: Foundation (Weeks 1-2)
   └─> Database models, migrations, dependencies

Phase 2: Schema Registry (Weeks 3-5)
   └─> Embedded registry, validation, CI/CD webhook

Phase 3: Version Management (Weeks 6-8)
   └─> Negotiation, routing, tenant config

Phase 4: Policy Engine (Weeks 9-10)
   └─> Versioning, hot-reload, shadow mode

Phase 5: Testing & Validation (Weeks 11-12)
   └─> Benchmarks, integration tests, documentation
```

### Effort Estimation
- **Total**: 12 weeks (3 months)
- **Phase 1**: 2 weeks
- **Phase 2**: 3 weeks
- **Phase 3**: 3 weeks
- **Phase 4**: 2 weeks
- **Phase 5**: 2 weeks

---

## 2. Phase 1: Foundation

**Goal**: Set up database models, migrations, and core dependencies

### Tasks

#### Task 1.1: Update Dependencies
**Effort**: 2 hours  
**Priority**: High  
**Dependencies**: None

**Acceptance Criteria**:
- [ ] Add `kin-openapi` v0.120.0+ to go.mod
- [ ] Add `oasdiff` v1.10.0+ to go.mod
- [ ] Add `go-redis/v8` if not present
- [ ] Run `go mod tidy`
- [ ] Verify all dependencies compile

**Files**:
- `go.mod`
- `go.sum`

---

#### Task 1.2: Extend Backend Model
**Effort**: 4 hours  
**Priority**: High  
**Dependencies**: None

**Acceptance Criteria**:
- [ ] Add `ServiceVersion string` field
- [ ] Add `APIVersion string` field
- [ ] Add `SchemaID uuid.UUID` field
- [ ] Add `CompatibleAPIVersions []string` (JSONB)
- [ ] Add `SupportedFeatures []string` (JSONB)
- [ ] Add `BreakingChanges []string` (JSONB)
- [ ] Update `TableName()` method if needed
- [ ] Add validation tags

**Files**:
- `internal/models/backend.go`

**Example**:
```go
type Backend struct {
    // Existing fields...
    
    // VERSION MANAGEMENT
    ServiceVersion        string     `json:"service_version" gorm:"type:varchar(50)"`
    APIVersion            string     `json:"api_version" gorm:"type:varchar(20);index"`
    SchemaID              *uuid.UUID `json:"schema_id" gorm:"type:uuid"`
    CompatibleAPIVersions []string   `json:"compatible_api_versions" gorm:"type:jsonb"`
    SupportedFeatures     []string   `json:"supported_features" gorm:"type:jsonb"`
    BreakingChanges       []string   `json:"breaking_changes" gorm:"type:jsonb"`
}
```

---

#### Task 1.3: Create SchemaVersion Model
**Effort**: 3 hours  
**Priority**: High  
**Dependencies**: None

**Acceptance Criteria**:
- [ ] Create `internal/models/schema_version.go`
- [ ] Define `SchemaVersion` struct with all fields
- [ ] Add GORM tags and indexes
- [ ] Add `TableName()` method
- [ ] Add validation methods

**Files**:
- `internal/models/schema_version.go` (NEW)

**Example**:
```go
type SchemaVersion struct {
    ID              uuid.UUID              `gorm:"type:uuid;primaryKey;default:gen_random_uuid()" json:"id"`
    ServiceName     string                 `gorm:"type:varchar(100);not null;index" json:"service_name"`
    Version         string                 `gorm:"type:varchar(50);not null;index" json:"version"`
    APIVersion      string                 `gorm:"type:varchar(20);not null" json:"api_version"`
    OpenAPISpec     map[string]interface{} `gorm:"type:jsonb;not null" json:"openapi_spec"`
    SchemaHash      string                 `gorm:"type:varchar(64);unique" json:"schema_hash"`
    BreakingChanges []string               `gorm:"type:jsonb" json:"breaking_changes"`
    PreviousVersion string                 `gorm:"type:varchar(50)" json:"previous_version"`
    RegisteredBy    string                 `gorm:"type:varchar(100)" json:"registered_by"`
    RegisteredAt    time.Time              `gorm:"not null" json:"registered_at"`
    IsActive        bool                   `gorm:"default:true" json:"is_active"`
    CreatedAt       time.Time              `json:"created_at"`
    UpdatedAt       time.Time              `json:"updated_at"`
}

func (SchemaVersion) TableName() string {
    return "schema_versions"
}
```

---

#### Task 1.4: Create TenantVersionConfig Model
**Effort**: 3 hours  
**Priority**: High  
**Dependencies**: None

**Acceptance Criteria**:
- [ ] Create `internal/models/tenant_version_config.go`
- [ ] Define struct with preference fields
- [ ] Add unique constraint on TenantID
- [ ] Add GORM tags
- [ ] Add `TableName()` method

**Files**:
- `internal/models/tenant_version_config.go` (NEW)

**Example**:
```go
type TenantVersionConfig struct {
    ID                   uuid.UUID  `gorm:"type:uuid;primaryKey;default:gen_random_uuid()" json:"id"`
    TenantID             uuid.UUID  `gorm:"type:uuid;uniqueIndex;not null" json:"tenant_id"`
    PreferredAPIVersion  string     `gorm:"type:varchar(20);not null" json:"preferred_api_version"`
    FallbackAPIVersion   string     `gorm:"type:varchar(20)" json:"fallback_api_version"`
    PinnedBackendVersion string     `gorm:"type:varchar(50)" json:"pinned_backend_version"`
    EnabledFeatures      []string   `gorm:"type:jsonb" json:"enabled_features"`
    RolloutPercentage    int        `gorm:"default:100" json:"rollout_percentage"`
    MigrationStatus      string     `gorm:"type:varchar(20);default:'NONE'" json:"migration_status"`
    MigratedAt           *time.Time `json:"migrated_at"`
    CreatedAt            time.Time  `json:"created_at"`
    UpdatedAt            time.Time  `json:"updated_at"`
}

func (TenantVersionConfig) TableName() string {
    return "tenant_version_configs"
}
```

---

#### Task 1.5: Create PolicyVersion Model
**Effort**: 2 hours  
**Priority**: High  
**Dependencies**: None

**Acceptance Criteria**:
- [ ] Create `internal/models/policy_version.go`
- [ ] Define struct with Rego content and metadata
- [ ] Add indexes on name and version
- [ ] Add GORM tags
- [ ] Add `TableName()` method

**Files**:
- `internal/models/policy_version.go` (NEW)

**Example**:
```go
type PolicyVersion struct {
    ID                  uuid.UUID  `gorm:"type:uuid;primaryKey;default:gen_random_uuid()" json:"id"`
    Name                string     `gorm:"type:varchar(100);not null;index" json:"name"`
    Version             string     `gorm:"type:varchar(50);not null;index" json:"version"`
    RegoContent         string     `gorm:"type:text;not null" json:"rego_content"`
    Compiled            []byte     `gorm:"type:bytea" json:"-"`
    IsActive            bool       `gorm:"default:false" json:"is_active"`
    IsShadow            bool       `gorm:"default:false" json:"is_shadow"`
    Author              string     `gorm:"type:varchar(100)" json:"author"`
    Changelog           string     `gorm:"type:text" json:"changelog"`
    EvaluationCount     int64      `gorm:"default:0" json:"evaluation_count"`
    DecisionDivergence  float64    `gorm:"default:0" json:"decision_divergence"`
    CreatedAt           time.Time  `json:"created_at"`
    ActivatedAt         *time.Time `json:"activated_at"`
}

func (PolicyVersion) TableName() string {
    return "policy_versions"
}
```

---

#### Task 1.6: Create Database Migrations
**Effort**: 4 hours  
**Priority**: High  
**Dependencies**: 1.2, 1.3, 1.4, 1.5

**Acceptance Criteria**:
- [ ] Create migration for Backend table alterations
- [ ] Create migration for schema_versions table
- [ ] Create migration for tenant_version_configs table
- [ ] Create migration for policy_versions table
- [ ] Add indexes for performance
- [ ] Test migrations (up and down)

**Files**:
- `scripts/migrations/001_add_backend_versioning.sql` (NEW)
- `scripts/migrations/002_create_schema_versions.sql` (NEW)
- `scripts/migrations/003_create_tenant_version_configs.sql` (NEW)
- `scripts/migrations/004_create_policy_versions.sql` (NEW)

**Example Migration**:
```sql
-- 001_add_backend_versioning.sql
ALTER TABLE backends ADD COLUMN service_version VARCHAR(50);
ALTER TABLE backends ADD COLUMN api_version VARCHAR(20);
ALTER TABLE backends ADD COLUMN schema_id UUID REFERENCES schema_versions(id);
ALTER TABLE backends ADD COLUMN compatible_api_versions JSONB;
ALTER TABLE backends ADD COLUMN supported_features JSONB;
ALTER TABLE backends ADD COLUMN breaking_changes JSONB;

CREATE INDEX idx_backends_api_version ON backends(api_version);
```

---

## 3. Phase 2: Schema Registry

**Goal**: Build embedded schema registry with validation and CI/CD integration

### Tasks

#### Task 2.1: Create Schema Registry Core
**Effort**: 8 hours  
**Priority**: High  
**Dependencies**: 1.3

**Acceptance Criteria**:
- [ ] Create `internal/registry/embedded_registry.go`
- [ ] Implement `SchemaRegistry` interface
- [ ] Add `RegisterSchema(spec OpenAPI) error` method
- [ ] Add `GetSchema(service, version) (*Schema, error)` method
- [ ] Add `ListSchemas(service) ([]*Schema, error)` method
- [ ] Implement PostgreSQL storage
- [ ] Implement Redis caching (1hr TTL)
- [ ] Add schema hash calculation (SHA256)

**Files**:
- `internal/registry/embedded_registry.go` (NEW)
- `internal/registry/registry_interface.go` (NEW)

**Example**:
```go
type SchemaRegistry interface {
    RegisterSchema(ctx context.Context, spec *models.SchemaVersion) error
    GetSchema(ctx context.Context, service, version string) (*models.SchemaVersion, error)
    ListSchemas(ctx context.Context, service string) ([]*models.SchemaVersion, error)
    DeleteSchema(ctx context.Context, id uuid.UUID) error
}

type EmbeddedRegistry struct {
    db    *gorm.DB
    cache *redis.Client
}
```

---

#### Task 2.2: Implement Schema Validation
**Effort**: 6 hours  
**Priority**: High  
**Dependencies**: 2.1

**Acceptance Criteria**:
- [ ] Create `internal/registry/validator.go`
- [ ] Implement OpenAPI 3.x spec validator
- [ ] Add `ValidateRequest(spec, request) error` method
- [ ] Add `ValidateResponse(spec, response) error` method
- [ ] Compile validators on schema registration
- [ ] Cache compiled validators in memory
- [ ] Return detailed error messages with field paths

**Files**:
- `internal/registry/validator.go` (NEW)

**Example**:
```go
type SchemaValidator struct {
    spec      *openapi3.T
    router    *openapi3.Router
    compiled  bool
}

func (v *SchemaValidator) ValidateRequest(r *http.Request) error {
    route, pathParams, err := v.router.FindRoute(r)
    if err != nil {
        return fmt.Errorf("route not found: %w", err)
    }
    
    // Validate request body
    if err := openapi3filter.ValidateRequest(ctx, &openapi3filter.RequestValidationInput{
        Request:    r,
        Route:      route,
        PathParams: pathParams,
    }); err != nil {
        return fmt.Errorf("request validation failed: %w", err)
    }
    
    return nil
}
```

---

#### Task 2.3: Create Breaking Change Detector
**Effort**: 8 hours  
**Priority**: High  
**Dependencies**: 2.1

**Acceptance Criteria**:
- [ ] Create `internal/registry/schema_diff.go`
- [ ] Implement `CompareSchemas(old, new OpenAPI) (*Diff, error)`
- [ ] Classify changes: BREAKING, NON_BREAKING
- [ ] Detect field removals, type changes, enum changes
- [ ] Generate compatibility matrix
- [ ] Return structured diff report

**Files**:
- `internal/registry/schema_diff.go` (NEW)

**Example**:
```go
type SchemaDiff struct {
    Breaking    []Change
    NonBreaking []Change
    Severity    string
}

type Change struct {
    Type     string // "field_removed", "type_changed", etc.
    Path     string
    OldValue interface{}
    NewValue interface{}
    Message  string
}

func CompareSchemas(old, new *openapi3.T) (*SchemaDiff, error) {
    config := oasdiff.NewConfig()
    diff, err := oasdiff.Get(config, old, new)
    // Classify changes...
}
```

---

#### Task 2.4: Build CI/CD Webhook Endpoint
**Effort**: 6 hours  
**Priority**: High  
**Dependencies**: 2.3

**Acceptance Criteria**:
- [ ] Create `internal/gateway/webhook.go`
- [ ] Add `POST /webhooks/schema-validation` endpoint
- [ ] Parse OpenAPI spec from request
- [ ] Run breaking change detection
- [ ] Update compatibility matrix
- [ ] Return approval/rejection response
- [ ] Add authentication (API key)

**Files**:
- `internal/gateway/webhook.go` (NEW)
- `cmd/server/main.go` (UPDATE - add route)

**Example**:
```go
type SchemaValidationRequest struct {
    Service     string                 `json:"service"`
    NewVersion  string                 `json:"new_version"`
    OpenAPISpec map[string]interface{} `json:"openapi_spec"`
}

type SchemaValidationResponse struct {
    Approved       bool      `json:"approved"`
    Reason         string    `json:"reason"`
    Changes        []Change  `json:"changes"`
    Recommendations []string `json:"recommendations"`
}

func (h *WebhookHandler) ValidateSchema(c *gin.Context) {
    var req SchemaValidationRequest
    // Parse, validate, diff, respond...
}
```

---

#### Task 2.5: Add Schema Registry Admin API
**Effort**: 4 hours  
**Priority**: Medium  
**Dependencies**: 2.1

**Acceptance Criteria**:
- [ ] Add `POST /internal/schemas` (register schema)
- [ ] Add `GET /internal/schemas/:service/:version` (get schema)
- [ ] Add `GET /internal/schemas/:service` (list versions)
- [ ] Add `DELETE /internal/schemas/:id` (delete schema)
- [ ] Add authentication middleware
- [ ] Return JSON responses

**Files**:
- `internal/gateway/schema_api.go` (NEW)
- `cmd/server/main.go` (UPDATE - add routes)

---

## 4. Phase 3: Version Management

**Goal**: Implement version negotiation and version-aware routing

### Tasks

#### Task 3.1: Create Version Negotiation Middleware
**Effort**: 6 hours  
**Priority**: High  
**Dependencies**: 1.4

**Acceptance Criteria**:
- [ ] Create `internal/gateway/version_negotiation.go`
- [ ] Extract version from URL path (`/api/v2/users`)
- [ ] Extract version from `Accept-Version` header
- [ ] Extract version from `X-API-Version` header
- [ ] Implement precedence: URL > Header > Tenant Config > Default
- [ ] Store negotiated version in context
- [ ] Add middleware to Gin router

**Files**:
- `internal/gateway/version_negotiation.go` (NEW)

**Example**:
```go
func VersionNegotiationMiddleware(registry *SchemaRegistry) gin.HandlerFunc {
    return func(c *gin.Context) {
        // 1. Check URL
        version := extractVersionFromPath(c.Request.URL.Path)
        
        // 2. Check headers
        if version == "" {
            version = c.GetHeader("Accept-Version")
        }
        
        // 3. Check tenant config
        if version == "" {
            tenantID := c.GetString("tenant_id")
            config := getTenantConfig(tenantID)
            version = config.PreferredAPIVersion
        }
        
        // 4. Default
        if version == "" {
            version = "v1" // or latest
        }
        
        c.Set("api_version", version)
        c.Next()
    }
}
```

---

#### Task 3.2: Enhance Schema Validation Middleware
**Effort**: 6 hours  
**Priority**: High  
**Dependencies**: 2.2, 3.1

**Acceptance Criteria**:
- [ ] Create `internal/gateway/schema_validator.go`
- [ ] Get API version from context
- [ ] Load schema from registry (with caching)
- [ ] Validate request (pre-flight)
- [ ] Validate response (post-flight, non-blocking)
- [ ] Return 400 on validation failure
- [ ] Log validation errors
- [ ] Add Prometheus metrics

**Files**:
- `internal/gateway/schema_validator.go` (NEW)

---

#### Task 3.3: Implement Version-Aware Backend Selection
**Effort**: 8 hours  
**Priority**: High  
**Dependencies**: 1.2, 1.4, 3.1

**Acceptance Criteria**:
- [ ] Update `internal/gateway/load_balancer.go`
- [ ] Filter backends by `CompatibleAPIVersions`
- [ ] Check `TenantVersionConfig.PinnedBackendVersion`
- [ ] Respect `RolloutPercentage` for gradual rollout
- [ ] Fall back to compatible version if preferred unavailable
- [ ] Return 503 if no compatible backend found
- [ ] Add version selection metrics

**Files**:
- `internal/gateway/load_balancer.go` (UPDATE)

**Example**:
```go
func selectVersionAwareBackend(
    backends []*models.Backend,
    apiVersion string,
    tenantConfig *models.TenantVersionConfig,
) (*models.Backend, error) {
    // Filter by compatibility
    compatible := filterByCompatibility(backends, apiVersion)
    
    // Check pinned version
    if tenantConfig.PinnedBackendVersion != "" {
        if b := findByVersion(compatible, tenantConfig.PinnedBackendVersion); b != nil {
            return b, nil
        }
    }
    
    // Apply load balancing
    return selectWithStrategy(compatible)
}
```

---

#### Task 3.4: Create Tenant Version Management API
**Effort**: 5 hours  
**Priority**: Medium  
**Dependencies**: 1.4

**Acceptance Criteria**:
- [ ] Add `POST /admin/tenants/:id/version-config` (set config)
- [ ] Add `GET /admin/tenants/:id/version-config` (get config)
- [ ] Add `POST /admin/tenants/:id/migrate-version` (initiate migration)
- [ ] Add `GET /admin/versions/usage` (version usage stats)
- [ ] Validate version compatibility before migration
- [ ] Add dry-run mode for migration

**Files**:
- `internal/gateway/tenant_version_api.go` (NEW)
- `cmd/server/main.go` (UPDATE - add routes)

---

## 5. Phase 4: Policy Engine

**Goal**: Implement versioned policy engine with hot-reload and shadow mode

### Tasks

#### Task 4.1: Add Policy Versioning to OPA Engine
**Effort**: 6 hours  
**Priority**: High  
**Dependencies**: 1.5

**Acceptance Criteria**:
- [ ] Update `pkg/opa/engine.go`
- [ ] Add `LoadPolicyVersion(id uuid.UUID) error` method
- [ ] Store active policy version ID
- [ ] Compile policy on load
- [ ] Add atomic policy swap (mutex-protected)
- [ ] Cache compiled policy

**Files**:
- `pkg/opa/engine.go` (UPDATE)

**Example**:
```go
type PolicyEngine struct {
    mu              sync.RWMutex
    activePolicy    *models.PolicyVersion
    compiledBundle  *bundle.Bundle
    db              *gorm.DB
}

func (e *PolicyEngine) LoadPolicyVersion(id uuid.UUID) error {
    policyVersion := &models.PolicyVersion{}
    if err := e.db.First(policyVersion, id).Error; err != nil {
        return err
    }
    
    // Compile
    compiled, err := compile(policyVersion.RegoContent)
    
    // Atomic swap
    e.mu.Lock()
    defer e.mu.Unlock()
    e.activePolicy = policyVersion
    e.compiledBundle = compiled
    
    return nil
}
```

---

#### Task 4.2: Implement Shadow Mode Evaluator
**Effort**: 8 hours  
**Priority**: High  
**Dependencies**: 4.1

**Acceptance Criteria**:
- [ ] Create `pkg/opa/shadow_mode.go`
- [ ] Evaluate both current and shadow policies
- [ ] Compare decisions
- [ ] Log divergences
- [ ] Update `DecisionDivergence` metric
- [ ] Non-blocking (don't delay requests)

**Files**:
- `pkg/opa/shadow_mode.go` (NEW)

**Example**:
```go
type ShadowEvaluator struct {
    currentEngine *PolicyEngine
    shadowEngine  *PolicyEngine
}

func (s *ShadowEvaluator) Evaluate(ctx context.Context, input map[string]interface{}) (bool, error) {
    // Evaluate current
    currentDecision, _ := s.currentEngine.Evaluate(ctx, input)
    
    // Evaluate shadow (async, non-blocking)
    go func() {
        shadowDecision, _ := s.shadowEngine.Evaluate(ctx, input)
        if currentDecision != shadowDecision {
            logDivergence(input, currentDecision, shadowDecision)
        }
    }()
    
    return currentDecision, nil
}
```

---

#### Task 4.3: Create Policy Management API
**Effort**: 6 hours  
**Priority**: High  
**Dependencies**: 4.1

**Acceptance Criteria**:
- [ ] Add `POST /admin/policies` (create policy version)
- [ ] Add `GET /admin/policies` (list versions)
- [ ] Add `PUT /admin/policies/:id/activate` (activate)
- [ ] Add `PUT /admin/policies/:id/shadow` (enable shadow mode)
- [ ] Add `POST /admin/policies/reload` (hot-reload trigger)
- [ ] Add `GET /admin/policies/:id/diff` (compare versions)

**Files**:
- `internal/gateway/policy_api.go` (NEW)
- `cmd/server/main.go` (UPDATE - add routes)

---

#### Task 4.4: Implement Hot-Reload Mechanism
**Effort**: 4 hours  
**Priority**: Medium  
**Dependencies**: 4.1

**Acceptance Criteria**:
- [ ] Watch policy files (`policies/*.rego`)
- [ ] Detect file changes
- [ ] Reload policy automatically
- [ ] Validate before activating
- [ ] Rollback on errors
- [ ] Log reload events

**Files**:
- `pkg/opa/file_watcher.go` (NEW)

---

## 6. Phase 5: Testing & Validation

**Goal**: Comprehensive testing, benchmarking, and documentation

### Tasks

#### Task 5.1: Create Unit Tests
**Effort**: 10 hours  
**Priority**: High  
**Dependencies**: All previous tasks

**Acceptance Criteria**:
- [ ] Test schema validation (valid/invalid cases)
- [ ] Test version negotiation (all precedence cases)
- [ ] Test breaking change detection (all change types)
- [ ] Test backend selection (compatibility filtering)
- [ ] Test policy versioning (activation, shadow mode)
- [ ] Achieve >80% code coverage

**Files**:
- `internal/registry/*_test.go` (NEW)
- `internal/gateway/*_test.go` (UPDATE)
- `pkg/opa/*_test.go` (UPDATE)

---

#### Task 5.2: Create Integration Tests
**Effort**: 12 hours  
**Priority**: High  
**Dependencies**: All previous tasks

**Acceptance Criteria**:
- [ ] End-to-end request flow tests
- [ ] Schema registration → validation flow
- [ ] CI/CD webhook integration test
- [ ] Version migration scenarios
- [ ] Policy shadow mode test
- [ ] Use testcontainers for PostgreSQL/Redis

**Files**:
- `test/integration/schema_registry_test.go` (NEW)
- `test/integration/version_routing_test.go` (NEW)
- `test/integration/policy_engine_test.go` (NEW)

---

#### Task 5.3: Create Performance Benchmarks
**Effort**: 8 hours  
**Priority**: High  
**Dependencies**: All previous tasks

**Acceptance Criteria**:
- [ ] Benchmark schema validation latency
- [ ] Benchmark version negotiation latency
- [ ] Benchmark policy evaluation latency
- [ ] Benchmark end-to-end request latency
- [ ] Test at 100/1000/10000 RPS
- [ ] Compare with baseline (no validation)
- [ ] Generate performance report

**Files**:
- `test/integration/benchmarks/schema_benchmark_test.go` (NEW)
- `test/integration/benchmarks/e2e_benchmark_test.go` (NEW)

---

#### Task 5.4: Update Documentation
**Effort**: 6 hours  
**Priority**: Medium  
**Dependencies**: All previous tasks

**Acceptance Criteria**:
- [ ] Update README with new features
- [ ] Document API endpoints (OpenAPI spec)
- [ ] Document configuration options
- [ ] Add usage examples
- [ ] Add troubleshooting guide
- [ ] Add migration guide

**Files**:
- `README.md` (UPDATE)
- `docs/API_SPECIFICATIONS.md` (UPDATE)
- `docs/DEPLOYMENT_OPERATIONS.md` (UPDATE)

---

## 7. GitHub Issues Template

### Issue Template: Feature Implementation

```markdown
## Title
[Phase X.Y] Feature Name

## Description
Brief description of the feature/task.

## Acceptance Criteria
- [ ] Criterion 1
- [ ] Criterion 2
- [ ] Criterion 3

## Technical Details
- Files to create/modify
- Dependencies
- Key functions/methods

## Effort Estimate
X hours

## Dependencies
- Issue #XXX
- Issue #YYY

## Testing Requirements
- Unit tests
- Integration tests
- Manual testing steps

## Definition of Done
- [ ] Code implemented
- [ ] Tests passing (>80% coverage)
- [ ] Code reviewed
- [ ] Documentation updated
- [ ] Merged to main branch
```

---

### Sample GitHub Issues

#### Issue #1: Update Dependencies
```
Title: [Phase 1.1] Add OpenAPI and Schema Diff Libraries

Labels: Phase-1, Foundation, Dependencies

Description:
Add required Go libraries for OpenAPI validation and schema diffing.

Acceptance Criteria:
- [ ] Add kin-openapi v0.120.0+ to go.mod
- [ ] Add oasdiff v1.10.0+ to go.mod
- [ ] Verify compilation
- [ ] Run go mod tidy

Effort: 2 hours
Dependencies: None
```

#### Issue #2: Extend Backend Model
```
Title: [Phase 1.2] Add Version Fields to Backend Model

Labels: Phase-1, Foundation, Database

Description:
Extend the Backend model with version management fields for multi-version support.

Acceptance Criteria:
- [ ] Add ServiceVersion, APIVersion, SchemaID fields
- [ ] Add CompatibleAPIVersions (JSONB)
- [ ] Add SupportedFeatures (JSONB)
- [ ] Add BreakingChanges (JSONB)
- [ ] Update GORM tags

Files: internal/models/backend.go

Effort: 4 hours
Dependencies: None
```

#### Issue #3: Create Schema Registry Core
```
Title: [Phase 2.1] Implement Embedded Schema Registry

Labels: Phase-2, Schema-Registry, Core

Description:
Build the core schema registry with PostgreSQL storage and Redis caching.

Acceptance Criteria:
- [ ] Create SchemaRegistry interface
- [ ] Implement RegisterSchema method
- [ ] Implement GetSchema with caching
- [ ] Add schema hash calculation (SHA256)
- [ ] Add Redis cache (1hr TTL)

Files: 
- internal/registry/embedded_registry.go (NEW)
- internal/registry/registry_interface.go (NEW)

Effort: 8 hours
Dependencies: Issue #4 (SchemaVersion model)
```

---

## Summary

**Total Tasks**: 23 tasks across 5 phases  
**Estimated Effort**: ~140 hours (3-4 person-months at 50% allocation)  
**Critical Path**: Phase 1 → Phase 2 → Phase 3  
**Parallel Work**: Phase 4 can start after Phase 2  

**Key Milestones**:
- Week 2: Foundation complete, migrations ready
- Week 5: Schema registry operational, CI/CD webhook live
- Week 8: Version-aware routing functional
- Week 10: Policy engine with shadow mode ready
- Week 12: Testing complete, production-ready

---

**Document Status**: ✅ **COMPLETE**

**Next**: API Specifications Documentation

