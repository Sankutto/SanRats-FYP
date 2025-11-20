# Architecture Design: Version-Aware Schema Validation Middleware

## Document Information
- **Project**: SAN-RATS Middleware Component
- **Version**: 1.0
- **Date**: November 2025
- **Status**: Design Phase

---

## Table of Contents
1. [System Overview](#system-overview)
2. [Component Architecture](#component-architecture)
3. [Request Flow](#request-flow)
4. [Data Models](#data-models)
5. [Technology Stack](#technology-stack)
6. [Performance Optimizations](#performance-optimizations)

---

## 1. System Overview

### 1.1 Architecture Pattern
**Multi-Layered Gateway Architecture** with embedded validation and policy enforcement.

```
┌─────────────────────────────────────────────────────┐
│              Client Layer (Frontend)                 │
└──────────────────────┬──────────────────────────────┘
                       │ HTTP/HTTPS
                       ▼
┌─────────────────────────────────────────────────────┐
│           Middleware Gateway (Go/Gin)               │
│  ┌───────────────────────────────────────────────┐  │
│  │  Ingress Layer                                │  │
│  │  - TLS Termination                            │  │
│  │  - Request Logging                            │  │
│  └────────────────────┬──────────────────────────┘  │
│                       │                              │
│  ┌────────────────────▼──────────────────────────┐  │
│  │  Validation Layer                             │  │
│  │  - Version Negotiation                        │  │
│  │  - Schema Validation                          │  │
│  │  - Policy Enforcement                         │  │
│  └────────────────────┬──────────────────────────┘  │
│                       │                              │
│  ┌────────────────────▼──────────────────────────┐  │
│  │  Routing Layer                                │  │
│  │  - Backend Selection                          │  │
│  │  - Load Balancing                             │  │
│  │  - Circuit Breaking                           │  │
│  └────────────────────┬──────────────────────────┘  │
│                       │                              │
│  ┌────────────────────▼──────────────────────────┐  │
│  │  Proxy Layer                                  │  │
│  │  - Request Forwarding                         │  │
│  │  - Response Validation                        │  │
│  └────────────────────┬──────────────────────────┘  │
└─────────────────────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────┐
│         Backend Services (Microservices)             │
│  [Service A v1] [Service A v2] [Service B v1]       │
└─────────────────────────────────────────────────────┘
```

### 1.2 Design Principles
1. **Fail-Fast Validation**: Reject invalid requests at gateway edge
2. **Zero-Trust**: Validate every request/response regardless of source
3. **Performance-First**: <10ms P95 total middleware overhead
4. **Graceful Degradation**: Continue operating with reduced functionality on component failures
5. **Observability**: Comprehensive metrics and tracing

---

## 2. Component Architecture

### 2.1 Embedded Schema Registry

**Purpose**: Store and serve OpenAPI specifications with high performance

**Components**:
```
SchemaRegistry
├── Storage Layer
│   ├── PostgreSQL (persistent store)
│   │   └── Tables: schema_versions, schema_metadata
│   └── Redis (L1 cache)
│       └── Keys: schema:{service}:{version}
├── Validation Engine
│   ├── OpenAPI 3.x Validator
│   └── JSON Schema Validator
└── API Layer
    ├── Registration (POST /internal/schemas)
    ├── Retrieval (GET /internal/schemas/{service}/{version})
    └── Diff Analysis (POST /internal/schemas/diff)
```

**Data Flow**:
```
Backend Startup → Publish OpenAPI Spec → Registry validates → Store in PostgreSQL
                                                             → Cache in Redis
                                                             → Update compatibility matrix
Request Validation → Lookup schema (Redis) → Validate request → Return result
                                          ↓ (cache miss)
                                   Fetch from PostgreSQL → Cache in Redis
```

**Performance Targets**:
- Cache hit rate: >95%
- Cache lookup: <1ms
- Database lookup: <10ms
- Spec size limit: 5MB per service

---

### 2.2 Version Negotiation Layer

**Purpose**: Extract and resolve API version from requests

**Extraction Methods** (in precedence order):
1. **URL Path**: `/api/v2/users` → version = `v2`
2. **Accept-Version Header**: `Accept-Version: v2` → version = `v2`
3. **Custom Header**: `X-API-Version: 2.0.0` → version = `v2.0.0`
4. **Default**: Use tenant's preferred version or latest compatible

**Algorithm**:
```go
func NegotiateVersion(ctx *gin.Context, tenantID string) (string, error) {
    // 1. Check URL path pattern
    if version := extractFromPath(ctx.Request.URL.Path); version != "" {
        return version, nil
    }
    
    // 2. Check headers
    if version := ctx.GetHeader("Accept-Version"); version != "" {
        return version, nil
    }
    
    // 3. Check tenant preference
    if config := getTenantVersionConfig(tenantID); config != nil {
        return config.PreferredAPIVersion, nil
    }
    
    // 4. Default to latest compatible
    return getLatestCompatibleVersion(tenantID), nil
}
```

**Version Format**: Semantic versioning `v{major}.{minor}.{patch}` or short form `v{major}`

---

### 2.3 Schema Validation Pipeline

**Purpose**: Validate requests and responses against OpenAPI contracts

**Stages**:

#### Stage 1: Pre-Flight Validation (Request)
```
Extract API version → Load OpenAPI spec → Validate:
                                          - Path exists
                                          - Method allowed
                                          - Required headers present
                                          - Request body schema
                                          - Query parameters
                                          - Content-Type
```

#### Stage 2: Extension Point Validation
```
Check if route uses extension point → Load ContractSchema
                                    → Validate InputSchema
                                    → Store validation context
```

#### Stage 3: Post-Flight Validation (Response)
```
Backend returns response → Validate:
                           - Status code in allowed set
                           - Response body schema
                           - Required headers
                          → Log violations (non-blocking)
                          → Return to client
```

**Error Response Format**:
```json
{
  "error": "schema_validation_failed",
  "message": "Request validation failed",
  "details": {
    "field": "user.email",
    "issue": "required field missing",
    "schema_version": "v2.1.0"
  },
  "request_id": "req_abc123"
}
```

---

### 2.4 Version-Aware Backend Selector

**Purpose**: Route requests to compatible backend versions

**Selection Logic**:
```
┌─────────────────────────────────────────┐
│ 1. Load TenantVersionConfig             │
│    - PreferredAPIVersion                │
│    - FallbackAPIVersion                 │
│    - EnabledFeatures                    │
└────────────────┬────────────────────────┘
                 │
┌────────────────▼────────────────────────┐
│ 2. Filter Backends                      │
│    - IsActive = true                    │
│    - IsHealthy = true                   │
│    - Circuit state != OPEN              │
│    - APIVersion in CompatibleVersions   │
└────────────────┬────────────────────────┘
                 │
┌────────────────▼────────────────────────┐
│ 3. Apply Load Balancing Strategy        │
│    - Round Robin                        │
│    - Least Connections                  │
│    - Weighted                           │
└────────────────┬────────────────────────┘
                 │
┌────────────────▼────────────────────────┐
│ 4. Return Selected Backend              │
└─────────────────────────────────────────┘
```

**Compatibility Matrix Example**:
```json
{
  "service": "user-service",
  "version": "v2.0.0",
  "compatible_api_versions": ["v2", "v2.0", "v2.0.0"],
  "breaking_changes": ["removed_field_phone"],
  "supported_features": ["pagination", "filtering", "sorting"]
}
```

---

### 2.5 Breaking Change Detector

**Purpose**: Analyze OpenAPI diffs and prevent incompatible deployments

**Integration Point**: CI/CD Webhook

**Webhook Flow**:
```
CI/CD Pipeline → POST /webhooks/schema-validation
                 Body: {
                   "service": "user-service",
                   "new_version": "v2.0.0",
                   "openapi_spec": {...}
                 }
                 ↓
              Fetch previous version spec
                 ↓
              Run openapi-diff
                 ↓
              Classify changes:
              - BREAKING (reject)
              - NON_BREAKING (approve)
                 ↓
              Update compatibility matrix
                 ↓
              Return approval/rejection
```

**Breaking Change Classification**:
```yaml
BREAKING:
  - Required field removed
  - Field type changed (string → int)
  - Enum value removed
  - New required field added
  - Response format changed
  - Authentication requirement added
  
NON_BREAKING:
  - Optional field added
  - New enum value added
  - Documentation updated
  - Default value changed
  - New endpoint added
```

**Response Format**:
```json
{
  "approved": false,
  "reason": "breaking_changes_detected",
  "changes": [
    {
      "type": "BREAKING",
      "category": "field_removed",
      "path": "/components/schemas/User/properties/phone",
      "severity": "HIGH",
      "message": "Required field 'phone' was removed"
    }
  ],
  "recommendations": [
    "Increment major version to v3.0.0",
    "Or make field optional in v2.1.0"
  ]
}
```

---

### 2.6 Versioned Policy Engine

**Purpose**: Manage OPA policies with version control and safe updates

**Architecture**:
```
PolicyEngine
├── Storage
│   ├── PolicyVersion table (PostgreSQL)
│   │   └── Fields: id, version, rego_content, active, created_at
│   └── In-Memory Cache
│       └── Current active policy (compiled)
├── Hot-Reload Manager
│   ├── File Watcher (policies/*.rego)
│   └── API Trigger (/admin/policies/reload)
├── Shadow Mode Evaluator
│   ├── Dual Evaluation (current + shadow)
│   └── Decision Comparator
└── Rollback Manager
    └── Automatic revert on errors
```

**Update Flow**:
```
1. Upload new policy version → Store in database (inactive)
2. Enable shadow mode → Evaluate both policies in parallel
3. Monitor divergence → Log decision differences
4. If divergence <1% → Activate new policy (atomic swap)
5. If errors detected → Automatic rollback to previous version
```

**Policy Versioning**:
```
policies/
├── tenant_route_v1.rego        (deprecated)
├── tenant_route_v2.rego        (current)
└── tenant_route_v3.rego        (shadow)
```

---

## 3. Request Flow

### 3.1 Happy Path (Successful Request)

```
1. Client Request
   ↓
2. TLS Termination & Logging
   ↓
3. Tenant Extraction (header/subdomain/query)
   ↓
4. Version Negotiation (URL > Header > Config > Default)
   ↓
5. Schema Validation (Pre-Flight)
   ├─ Load OpenAPI spec from cache
   ├─ Validate path, method, headers, body
   └─ [PASS] → Continue
   
6. OPA Policy Check
   ├─ Check route access (tenant tier, permissions)
   ├─ Check extension access (feature flags)
   └─ [ALLOW] → Continue
   
7. Backend Selection
   ├─ Fetch TenantVersionConfig
   ├─ Filter backends by compatibility
   ├─ Apply load balancing
   ├─ Check circuit breaker
   └─ Select backend
   
8. Proxy Request
   ├─ Add tracking headers (X-Request-ID, X-Tenant-ID)
   ├─ Forward to backend
   └─ Await response
   
9. Backend Response
   ↓
10. Schema Validation (Post-Flight)
    ├─ Validate response schema
    ├─ [PASS] → Continue
    └─ [FAIL] → Log warning (non-blocking)
    
11. Add Response Headers
    ├─ X-API-Version: v2.0.0
    ├─ X-Backend-Instance: backend-1
    └─ X-Request-Duration: 45ms
    
12. Return to Client
```

**Latency Budget** (Target: <10ms P95):
- Version negotiation: 0.5ms
- Schema validation (cached): 2ms
- Policy evaluation: 0.5ms
- Backend selection: 1ms
- Proxy overhead: 2ms
- Response validation: 1ms
- Total: ~7ms

---

### 3.2 Error Paths

#### Path A: Schema Validation Failure
```
Request → Validate → [FAIL]
                      ↓
        Return 400 Bad Request
        {
          "error": "schema_validation_failed",
          "details": {...}
        }
        
        Metrics:
        - schema_validation_failures_total++
        - Log: validation_error
```

#### Path B: Policy Denial
```
Request → OPA Check → [DENY]
                       ↓
         Return 403 Forbidden
         {
           "error": "access_denied",
           "reason": "tenant_tier_insufficient"
         }
         
         Metrics:
         - policy_denials_total{reason="tier"}++
```

#### Path C: No Compatible Backend
```
Request → Backend Selection → [EMPTY]
                                ↓
          Return 503 Service Unavailable
          {
            "error": "no_compatible_backend",
            "message": "No backends support API version v3"
          }
```

#### Path D: Circuit Breaker Open
```
Request → Circuit Check → [OPEN]
                           ↓
         Return 503 Service Unavailable
         {
           "error": "circuit_breaker_open",
           "retry_after": 60
         }
```

---

## 4. Data Models

### 4.1 Enhanced Backend Model
```go
type Backend struct {
    ID          uuid.UUID `gorm:"primaryKey"`
    RouteID     uuid.UUID
    
    // Basic info
    Name        string
    URL         string
    Weight      int
    IsActive    bool
    IsHealthy   bool
    
    // VERSION MANAGEMENT (NEW)
    ServiceVersion          string   // e.g., "1.2.3"
    APIVersion              string   // e.g., "v2"
    SchemaID                uuid.UUID
    CompatibleAPIVersions   []string `gorm:"type:jsonb"`
    SupportedFeatures       []string `gorm:"type:jsonb"`
    BreakingChanges         []string `gorm:"type:jsonb"`
    
    // Health & metrics
    HealthCheckURL          string
    LastHealthCheck         time.Time
    ActiveConnections       int
    TotalRequests           int64
    FailedRequests          int64
    
    // Timestamps
    CreatedAt    time.Time
    UpdatedAt    time.Time
}
```

### 4.2 Schema Version Model
```go
type SchemaVersion struct {
    ID               uuid.UUID `gorm:"primaryKey"`
    ServiceName      string    `gorm:"index"`
    Version          string    `gorm:"index"`
    APIVersion       string
    
    // OpenAPI spec
    OpenAPISpec      map[string]interface{} `gorm:"type:jsonb"`
    SchemaHash       string    // SHA256 of spec
    
    // Compatibility
    BreakingChanges  []string  `gorm:"type:jsonb"`
    PreviousVersion  string
    
    // Metadata
    RegisteredBy     string
    RegisteredAt     time.Time
    IsActive         bool
}

// Indexes
CREATE INDEX idx_schema_service_version ON schema_versions(service_name, version);
CREATE INDEX idx_schema_active ON schema_versions(is_active) WHERE is_active = true;
```

### 4.3 Tenant Version Config Model
```go
type TenantVersionConfig struct {
    ID                   uuid.UUID `gorm:"primaryKey"`
    TenantID             uuid.UUID `gorm:"uniqueIndex"`
    
    // Version preferences
    PreferredAPIVersion  string
    FallbackAPIVersion   string
    PinnedBackendVersion string  // Optional: force specific backend version
    
    // Feature flags
    EnabledFeatures      []string `gorm:"type:jsonb"`
    
    // Rollout control
    RolloutPercentage    int      // 0-100 for gradual rollout
    
    // Migration tracking
    MigrationStatus      string   // NONE, IN_PROGRESS, COMPLETED
    MigratedAt           *time.Time
    
    // Timestamps
    CreatedAt   time.Time
    UpdatedAt   time.Time
}
```

### 4.4 Policy Version Model
```go
type PolicyVersion struct {
    ID          uuid.UUID `gorm:"primaryKey"`
    Name        string    `gorm:"index"` // e.g., "tenant_route"
    Version     string    `gorm:"index"` // e.g., "v2.1.0"
    
    // Policy content
    RegoContent string    `gorm:"type:text"`
    Compiled    []byte    // Compiled OPA bundle
    
    // Status
    IsActive    bool      `gorm:"default:false"`
    IsShadow    bool      `gorm:"default:false"`
    
    // Metadata
    Author      string
    Changelog   string
    
    // Shadow mode metrics
    EvaluationCount      int64
    DecisionDivergence   float64  // Percentage
    
    // Timestamps
    CreatedAt   time.Time
    ActivatedAt *time.Time
}
```

---

## 5. Technology Stack

### 5.1 Core Technologies
```yaml
Language: Go 1.21+
Framework: Gin (HTTP routing)
Database: PostgreSQL 14+
Cache: Redis 7+
Policy Engine: Open Policy Agent SDK
Validation: openapi3 (kin-openapi)
Diff Tool: openapi-diff
```

### 5.2 Libraries
```go
// go.mod additions
require (
    github.com/getkin/kin-openapi v0.120.0
    github.com/tufin/oasdiff v1.10.0
    github.com/go-redis/redis/v8 v8.11.5
    github.com/open-policy-agent/opa v0.60.0
    github.com/gin-gonic/gin v1.9.1
    gorm.io/gorm v1.25.5
    github.com/prometheus/client_golang v1.17.0
)
```

### 5.3 Infrastructure
```yaml
Container: Docker
Orchestration: Docker Compose (dev), Kubernetes (prod)
Monitoring: Prometheus + Grafana
Logging: Zap (JSON structured logs)
Tracing: OpenTelemetry (optional)
```

---

## 6. Performance Optimizations

### 6.1 Caching Strategy

**L1 Cache (Redis)**:
```
Key Pattern: schema:{service}:{version}
TTL: 1 hour
Eviction: LRU
Max Memory: 2GB
```

**L2 Cache (In-Memory)**:
```
Compiled validators (pre-computed)
OPA policy (compiled bundle)
Backend health status (refreshed every 10s)
Tenant version configs (refreshed on change)
```

### 6.2 Connection Pooling

**PostgreSQL**:
```yaml
Max Open Connections: 50
Max Idle Connections: 10
Connection Lifetime: 5 minutes
```

**Redis**:
```yaml
Pool Size: 100
Min Idle Connections: 20
Dial Timeout: 5s
Read/Write Timeout: 3s
```

**HTTP Client (Backend Proxy)**:
```yaml
Max Idle Connections: 100
Max Idle Connections Per Host: 100
Idle Connection Timeout: 90s
Disable Keep-Alives: false
```

### 6.3 Pre-Compilation

**OpenAPI Validators**:
- Compile validators on schema registration
- Store compiled validator in memory
- Lazy load on first request

**OPA Policies**:
- Compile Rego to intermediate representation
- Cache compiled bundles
- Hot-reload without re-parsing

---

## 7. Security Considerations

### 7.1 Threat Model
- **SQL Injection**: Parameterized queries (GORM)
- **Schema Poisoning**: Validate OpenAPI specs before storage
- **Policy Injection**: Sandbox OPA evaluation
- **DoS**: Rate limiting, request size limits
- **SSRF**: Validate backend URLs on registration

### 7.2 Secrets Management
```
Database credentials: Environment variables
Redis password: Environment variables
TLS certificates: Mounted volumes
API keys: Encrypted in database
```

---

## 8. Observability

### 8.1 Metrics (Prometheus)
```yaml
Counters:
  - schema_validation_total{result, service, version}
  - policy_evaluation_total{decision, policy_version}
  - backend_requests_total{backend, status_code}
  - breaking_changes_detected_total{severity}

Histograms:
  - schema_validation_duration_seconds
  - version_negotiation_duration_seconds
  - policy_evaluation_duration_seconds
  - request_duration_seconds{route, backend}

Gauges:
  - active_backends{service, version}
  - schema_registry_size_bytes
  - circuit_breaker_state{backend}
```

### 8.2 Logging
```json
{
  "timestamp": "2025-11-20T10:30:00Z",
  "level": "info",
  "component": "schema_validator",
  "request_id": "req_abc123",
  "tenant_id": "tenant_xyz",
  "api_version": "v2.0.0",
  "backend": "user-service-v2",
  "duration_ms": 45,
  "validation_result": "pass"
}
```

---

**Document Status**: ✅ **COMPLETE**

**Next**: Implementation Roadmap

