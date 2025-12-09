# Simplified Database Schema - ER Diagram

## Entity Relationship Diagram

```mermaid
erDiagram
    TENANTS ||--o{ ROUTES : "has"
    TENANTS ||--o{ CUSTOMIZATIONS : "has"
    TENANTS ||--o{ REQUEST_LOGS : "generates"
    TENANTS ||--o{ POLICY_BINDINGS : "configures"
    TENANTS ||--o{ POLICY_VIOLATIONS : "experiences"
    
    BACKENDS ||--o{ ROUTES : "serves"
    
    ROUTES ||--o{ REQUEST_LOGS : "tracks"
    
    CUSTOMIZATIONS ||--o{ REQUEST_LOGS : "applies_to"
    CUSTOMIZATIONS }o--|| POLICY_TEMPLATES : "uses"
    
    POLICY_TEMPLATES ||--o{ POLICY_BINDINGS : "bound_to"
    
    POLICY_BINDINGS ||--o{ POLICY_VIOLATIONS : "violated_by"
    
    BREAKING_CHANGES }o--|| VERSION_COMPATIBILITY : "affects"

    TENANTS {
        uuid id PK
        varchar tenant_id UK "Unique tenant identifier"
        varchar name "Tenant name"
        varchar tier "basic, pro, enterprise"
        varchar status "active, suspended, inactive"
        boolean has_customizations "Has custom configs"
        int rate_limit_per_minute "Rate limit per minute"
        int rate_limit_per_hour "Rate limit per hour"
        int burst_limit "Burst limit"
        boolean circuit_breaker_enabled "Circuit breaker enabled"
        int circuit_breaker_threshold "Failure threshold"
        int circuit_breaker_timeout_seconds "Timeout in seconds"
        boolean cache_enabled "Cache enabled"
        int cache_ttl_seconds "Cache TTL"
        jsonb allowed_routes "Allowed route patterns"
        jsonb blocked_routes "Blocked route patterns"
        jsonb enabled_extensions "Enabled extensions"
        jsonb config "Additional configuration"
        timestamp created_at "UTC timestamp"
        timestamp updated_at "UTC timestamp"
        varchar created_by "Creator user ID"
        varchar updated_by "Updater user ID"
    }

    BACKENDS {
        uuid id PK
        varchar name "Backend service name"
        varchar base_url "Backend base URL"
        varchar current_version "Current version"
        jsonb supported_versions "Supported versions array"
        jsonb deprecated_versions "Deprecated versions array"
        varchar health_check_path "Health check endpoint"
        int health_check_interval_seconds "Health check interval"
        int timeout_ms "Request timeout"
        int max_retries "Max retry attempts"
        int retry_delay_ms "Retry delay"
        boolean enabled "Backend enabled"
        varchar health_status "healthy, unhealthy, unknown"
        timestamp last_health_check "Last health check time"
        timestamp created_at "UTC timestamp"
        timestamp updated_at "UTC timestamp"
    }

    ROUTES {
        uuid id PK
        varchar tenant_id FK "Tenant ID"
        varchar path_pattern "Route path pattern"
        text_array methods "HTTP methods"
        int priority "Route priority"
        uuid backend_id FK "Backend ID"
        varchar backend_path "Backend path"
        varchar min_version "Minimum version"
        varchar max_version "Maximum version"
        varchar required_version "Required version"
        boolean enabled "Route enabled"
        boolean require_auth "Requires authentication"
        jsonb allowed_roles "Allowed roles"
        int custom_rate_limit "Custom rate limit"
        jsonb request_transform "Request transformation"
        jsonb response_transform "Response transformation"
        boolean policy_enabled "Policy enforcement enabled"
        jsonb policy_rules "Policy rules"
        timestamp created_at "UTC timestamp"
        timestamp updated_at "UTC timestamp"
        varchar created_by "Creator user ID"
    }

    CUSTOMIZATIONS {
        uuid id PK
        varchar tenant_id FK "Tenant ID"
        varchar customization_id UK "Customization ID"
        varchar name "Customization name"
        text description "Description"
        varchar service_name "Target service"
        jsonb compatible_versions "Compatible versions"
        varchar required_backend_version "Required backend version"
        jsonb config "Configuration"
        jsonb extensions "Extensions"
        boolean enabled "Enabled status"
        varchar approval_status "pending, approved, rejected"
        varchar approved_by "Approver user ID"
        timestamp approved_at "Approval timestamp"
        uuid policy_template_id FK "Policy template ID"
        jsonb policy_config "Policy configuration"
        timestamp created_at "UTC timestamp"
        timestamp updated_at "UTC timestamp"
        varchar created_by "Creator user ID"
    }

    REQUEST_LOGS {
        uuid id PK
        varchar request_id "Unique request ID"
        varchar tenant_id FK "Tenant ID"
        varchar customization_id FK "Customization ID"
        varchar method "HTTP method"
        varchar path "Request path"
        int status_code "HTTP status code"
        int latency_ms "Total latency"
        int backend_latency_ms "Backend latency"
        varchar client_version "Client version"
        varchar backend_version "Backend version"
        varchar log_type "request, policy, error, etc"
        varchar severity "debug, info, warning, error, critical"
        text message "Log message"
        varchar client_ip "Client IP address"
        text user_agent "User agent"
        varchar user_id "User ID"
        jsonb metadata "Additional metadata"
        timestamp created_at "UTC timestamp"
    }

    POLICY_TEMPLATES {
        uuid id PK
        varchar name UK "Template name"
        text description "Template description"
        varchar category "Policy category"
        varchar version "Template version"
        text rego_code "OPA Rego code"
        text_array variables "Template variables"
        jsonb default_config "Default configuration"
        boolean enabled "Template enabled"
        timestamp created_at "UTC timestamp"
        timestamp updated_at "UTC timestamp"
        varchar created_by "Creator user ID"
    }

    POLICY_BINDINGS {
        uuid id PK
        varchar tenant_id FK "Tenant ID"
        uuid template_id FK "Template ID"
        jsonb config "Binding configuration"
        int priority "Execution priority"
        varchar scope "global, route, service"
        text generated_policy "Generated policy code"
        boolean enabled "Binding enabled"
        timestamp last_generated_at "Last generation time"
        timestamp created_at "UTC timestamp"
        timestamp updated_at "UTC timestamp"
    }

    POLICY_VIOLATIONS {
        uuid id PK
        varchar tenant_id FK "Tenant ID"
        uuid binding_id FK "Binding ID"
        varchar request_id "Request ID"
        varchar violation_type "Violation type"
        varchar severity "low, medium, high, critical"
        text message "Violation message"
        jsonb details "Violation details"
        boolean resolved "Resolution status"
        timestamp resolved_at "Resolution timestamp"
        varchar resolved_by "Resolver user ID"
        timestamp created_at "UTC timestamp"
    }

    BREAKING_CHANGES {
        uuid id PK
        varchar service_name "Service name"
        varchar from_version "Source version"
        varchar to_version "Target version"
        varchar change_type "Change type"
        varchar severity "low, medium, high, critical"
        text description "Change description"
        varchar impact_level "low, medium, high"
        jsonb affected_paths "Affected API paths"
        text migration_guide "Migration guide"
        jsonb metadata "Additional metadata"
        timestamp detected_at "UTC timestamp"
        varchar created_by "Creator user ID"
    }

    VERSION_COMPATIBILITY {
        uuid id PK
        varchar client_version "Client version"
        varchar server_version "Server version"
        varchar service_name "Service name"
        boolean is_compatible "Compatibility status"
        int compatibility_score "Score 0-100"
        jsonb breaking_changes "Breaking changes list"
        boolean upgrade_recommended "Upgrade recommended"
        text upgrade_message "Upgrade message"
        timestamp last_checked_at "UTC timestamp"
        jsonb metadata "Additional metadata"
    }
```

## Relationships Explained

### Primary Relationships

1. **TENANTS → ROUTES** (One-to-Many)
   - Each tenant has multiple routes
   - Routes belong to a specific tenant

2. **BACKENDS → ROUTES** (One-to-Many)
   - Each backend serves multiple routes
   - Routes are mapped to a backend

3. **TENANTS → CUSTOMIZATIONS** (One-to-Many)
   - Each tenant can have multiple customizations
   - Customizations are tenant-specific

4. **TENANTS → REQUEST_LOGS** (One-to-Many)
   - Tenants generate request logs
   - Logs track tenant activity

5. **ROUTES → REQUEST_LOGS** (One-to-Many)
   - Routes generate logs for tracking
   - Logs show which routes are accessed

6. **CUSTOMIZATIONS → REQUEST_LOGS** (One-to-Many)
   - Customizations can be tracked in logs
   - Logs show customization usage

### Policy Management Relationships

7. **POLICY_TEMPLATES → POLICY_BINDINGS** (One-to-Many)
   - Templates can be bound to multiple tenants
   - Bindings instantiate templates with config

8. **TENANTS → POLICY_BINDINGS** (One-to-Many)
   - Tenants configure policy bindings
   - Bindings apply policies to tenants

9. **POLICY_BINDINGS → POLICY_VIOLATIONS** (One-to-Many)
   - Bindings track their violations
   - Violations reference the binding that was violated

10. **TENANTS → POLICY_VIOLATIONS** (One-to-Many)
    - Tenants experience policy violations
    - Violations are tracked per tenant

11. **CUSTOMIZATIONS → POLICY_TEMPLATES** (Many-to-One)
    - Customizations can use policy templates
    - Templates define customization policies

### Version Management Relationships

12. **BREAKING_CHANGES → VERSION_COMPATIBILITY** (Many-to-One)
    - Breaking changes affect compatibility
    - Compatibility references breaking changes

## Key Features by Entity

### 🏢 TENANTS
- **Rate Limiting**: Per-minute, per-hour, burst
- **Circuit Breaker**: Threshold, timeout configuration
- **Caching**: TTL, enable/disable
- **Route Control**: Allowed/blocked patterns
- **Extensions**: Plugin management

### 🔌 BACKENDS
- **Version Management**: Current, supported, deprecated
- **Health Monitoring**: Status, interval, last check
- **Resilience**: Retries, delays, timeouts

### 🛣️ ROUTES
- **Version Requirements**: Min, max, required
- **Access Control**: Auth, roles
- **Transformations**: Request/response
- **Policy Enforcement**: Rules, enable/disable

### 🎨 CUSTOMIZATIONS
- **Approval Workflow**: Status, approver, timestamp
- **Version Binding**: Compatible versions
- **Policy Integration**: Template binding

### 📊 REQUEST_LOGS
- **Unified Logging**: All log types in one table
- **Severity Levels**: Debug to critical
- **Performance Tracking**: Latency metrics
- **Version Tracking**: Client and backend versions

### 📜 POLICY_TEMPLATES
- **OPA Rego**: Policy code storage
- **Reusability**: Templates for multiple tenants
- **Versioning**: Template versions

### 🔗 POLICY_BINDINGS
- **Configuration**: Tenant-specific policy config
- **Priority**: Execution order
- **Scope**: Global, route, or service level

### ⚠️ POLICY_VIOLATIONS
- **Tracking**: Violation events
- **Resolution**: Status and resolver
- **Severity**: Impact level

### 💥 BREAKING_CHANGES
- **Version Tracking**: From/to versions
- **Impact Assessment**: Severity, affected paths
- **Migration**: Guides for upgrades

### ✅ VERSION_COMPATIBILITY
- **Compatibility Matrix**: Client-server pairs
- **Scoring**: 0-100 compatibility score
- **Recommendations**: Upgrade suggestions

## Indexes

All tables have comprehensive indexes for:
- Primary keys (uuid)
- Foreign keys (tenant_id, backend_id, etc.)
- Lookup fields (tenant_id, customization_id, request_id)
- Timestamp fields (created_at for time-based queries)
- Composite indexes for common queries

## UTC Time Enforcement

All timestamp fields use PostgreSQL's `(NOW() AT TIME ZONE 'UTC')`:
- `created_at`
- `updated_at`
- `approved_at`
- `last_health_check`
- `last_generated_at`
- `resolved_at`
- `detected_at`
- `last_checked_at`
