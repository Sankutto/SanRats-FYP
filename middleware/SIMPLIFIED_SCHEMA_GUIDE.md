# Simplified Schema Migration Guide

## Overview

The middleware database has been simplified from **25+ tables** across 18 migration files down to **10 comprehensive tables** in a single migration. This achieves a **60% reduction in table count** while preserving all original features.

## ✅ All Features Preserved

### Rate Limiting
- Per-minute limits
- Per-hour limits
- Burst limits
- Custom per-route limits

### Circuit Breaker
- Tenant-level configuration
- Threshold settings
- Timeout configuration
- Max retries and retry delays

### Caching
- Enabled/disabled flag
- TTL configuration
- Per-tenant settings

### Version Management
- Client version tracking
- Backend version support
- Compatibility checking
- Deprecation warnings
- Breaking change detection

### Policy Management
- OPA policy templates
- Tenant-specific bindings
- Policy violations tracking
- Priority and scope configuration

### Access Control
- Role-based access
- Route-level permissions
- Allowed/blocked routes

### Observability
- Request logging
- Error tracking
- Severity levels
- Client information tracking
- Performance metrics

### Customization Support
- Approval workflows
- Version compatibility
- Service binding
- Configuration management

## 🕐 UTC Time Enforcement

All timestamp fields use PostgreSQL's `(NOW() AT TIME ZONE 'UTC')` to ensure consistent UTC time storage:

```sql
created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
approved_at TIMESTAMP
last_health_check TIMESTAMP
detected_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
last_checked_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
```

In Go models, these are represented as `time.Time` which preserves timezone information.

## 📊 10 Core Tables

### 1. `tenants`
Comprehensive tenant configuration with all features:
- Basic info (tenant_id, name, tier, status)
- Rate limiting (rate_limit_per_minute, rate_limit_per_hour, burst_limit)
- Circuit breaker (enabled, threshold, timeout)
- Caching (enabled, ttl_seconds)
- Routes (allowed_routes, blocked_routes JSONB)
- Extensions (enabled_extensions JSONB)
- Configuration (config JSONB)

**Go Model:** `SimpleTenant`

### 2. `backends`
Backend services with version support:
- Basic info (name, base_url)
- Version tracking (current_version, supported_versions, deprecated_versions)
- Health checking (health_check_path, interval, status, last_health_check)
- Circuit breaker (max_retries, retry_delay_ms)
- Timeouts (timeout_ms)

**Go Model:** `SimpleBackend`

### 3. `routes`
Route configurations with policies and versioning:
- Routing (path_pattern, methods, priority, backend_id, backend_path)
- Version requirements (min_version, max_version, required_version)
- Access control (require_auth, allowed_roles)
- Rate limiting (custom_rate_limit)
- Transformations (request_transform, response_transform JSONB)
- Policy (policy_enabled, policy_rules JSONB)

**Go Model:** `SimpleRoute`

### 4. `customizations`
Tenant customizations with approval workflow:
- Identification (tenant_id, customization_id, name)
- Version binding (compatible_versions, required_backend_version)
- Configuration (config JSONB, extensions JSONB)
- Approval (approval_status, approved_by, approved_at)
- Policy (policy_template_id, policy_config)

**Go Model:** `SimpleCustomization`

### 5. `request_logs`
Unified logging for all request types:
- Request tracking (request_id, tenant_id, customization_id)
- Request details (method, path, status_code)
- Performance (latency_ms, backend_latency_ms)
- Version tracking (client_version, backend_version)
- Severity (debug, info, warning, error, critical)
- Log types (request, policy, customization, error, version_mismatch)
- Client info (client_ip, user_agent, user_id)
- Metadata (JSONB for additional context)

**Go Model:** `SimpleRequestLog`

### 6. `policy_templates`
OPA Rego policy templates:
- Template info (name, description, category, version)
- Policy code (rego_code, variables)
- Configuration (default_config JSONB)
- Status (enabled)

**Go Model:** `SimplePolicyTemplate`

### 7. `policy_bindings`
Tenant-specific policy configurations:
- Binding (tenant_id, template_id)
- Configuration (config JSONB, priority, scope)
- Generated policy (generated_policy, last_generated_at)
- Status (enabled)

**Go Model:** `SimplePolicyBinding`

### 8. `policy_violations`
Policy violation tracking:
- Identification (tenant_id, binding_id, request_id)
- Violation details (violation_type, severity, message, details JSONB)
- Resolution (resolved, resolved_at, resolved_by)

**Go Model:** `SimplePolicyViolation`

### 9. `breaking_changes`
API breaking change tracking:
- Service identification (service_name)
- Version info (from_version, to_version)
- Change details (change_type, severity, description, impact_level)
- Affected paths (affected_paths JSONB)
- Migration guidance (migration_guide)

**Go Model:** `SimpleBreakingChange`

### 10. `version_compatibility`
Version compatibility matrix:
- Version pair (client_version, server_version, service_name)
- Compatibility (is_compatible, compatibility_score)
- Breaking changes (breaking_changes JSONB)
- Recommendations (upgrade_recommended, upgrade_message)

**Go Model:** `SimpleVersionCompatibility`

## 🗂️ File Structure

### Migration File
```
scripts/simplified_schema.sql
```
- Single comprehensive SQL file
- All 10 tables defined
- Complete indexing strategy
- Seed data included
- UTC time enforcement

### Go Models
```
internal/models/simplified_schema_models.go
```
- All 10 model structs (prefixed with "Simple" to avoid conflicts)
- JSONB helper types (JSONBArray)
- GORM tags for proper mapping
- Helper methods for common operations

### Legacy Models (Retained for Compatibility)
```
internal/models/tenant.go
internal/models/backend.go
internal/models/route.go
internal/models/customization.go
internal/models/policy_template.go
internal/models/policy_version.go
internal/models/policy_violation.go
internal/models/breaking_change_rule.go
... (other legacy models)
```

## 🔄 Migration Steps

### Option 1: Fresh Database (Recommended for Development)
```bash
# Drop existing schema
psql -h localhost -U middleware_user -d middleware_db -c "DROP SCHEMA public CASCADE; CREATE SCHEMA public;"

# Apply simplified schema
psql -h localhost -U middleware_user -d middleware_db -f scripts/simplified_schema.sql

# Verify tables
psql -h localhost -U middleware_user -d middleware_db -c "\dt"
```

### Option 2: Data Migration (Production)
```bash
# Backup existing data
pg_dump -h localhost -U middleware_user -d middleware_db -f backup_$(date +%Y%m%d).sql

# Run custom migration script (to be created)
# This would extract data from old schema and transform into new schema

# Apply simplified schema to new database
createdb -U middleware_user middleware_db_v2
psql -h localhost -U middleware_user -d middleware_db_v2 -f scripts/simplified_schema.sql

# Import transformed data
psql -h localhost -U middleware_user -d middleware_db_v2 -f migrated_data.sql
```

## 🧪 Testing with New Schema

### 1. Update Middleware to Use Simple Models

```go
// Example: Use SimpleTenant instead of Tenant
func GetTenant(tenantID string) (*models.SimpleTenant, error) {
    var tenant models.SimpleTenant
    err := db.Where("tenant_id = ?", tenantID).First(&tenant).Error
    return &tenant, err
}
```

### 2. Update Tracking Middleware

```go
// Use SimpleRequestLog with new fields
log := models.SimpleRequestLog{
    RequestID: requestID,
    TenantID: tenantID,
    Method: c.Request.Method,
    Path: c.Request.URL.Path,
    StatusCode: c.Writer.Status(),
    LatencyMs: int(latency.Milliseconds()),
    BackendLatencyMs: int(backendLatency.Milliseconds()),
    ClientVersion: c.GetHeader("X-Client-Version"),
    BackendVersion: backendVersion,
    Severity: "info",
    LogType: "request",
    ClientIP: c.ClientIP(),
    UserAgent: c.Request.UserAgent(),
    Metadata: map[string]interface{}{
        "tenant_tier": tenant.Tier,
    },
}
db.Create(&log)
```

### 3. Update Customization Validation

```go
// Check approval status
func ValidateCustomization(customizationID string) error {
    var cust models.SimpleCustomization
    err := db.Where("customization_id = ?", customizationID).First(&cust).Error
    if err != nil {
        return err
    }
    
    if !cust.Enabled {
        return errors.New("customization is disabled")
    }
    
    if !cust.IsApproved() {
        return errors.New("customization not approved")
    }
    
    return nil
}
```

## 📈 Benefits

### Database Simplification
- **60% fewer tables** (10 vs 25+)
- **Single migration file** vs 18 separate files
- **Easier to understand** and maintain
- **Faster queries** with proper indexing

### Feature Completeness
- **All original features preserved**
- **Enhanced with new capabilities** (approval workflows, severity levels)
- **Better version management**
- **Comprehensive audit trail**

### UTC Time Consistency
- **All timestamps in UTC** at database level
- **No timezone confusion**
- **Consistent across all services**
- **Proper time.Time handling** in Go

### Developer Experience
- **Clear model structure**
- **Helper methods** for common operations
- **JSONB for flexibility** without schema changes
- **Type-safe** with Go structs

## 🔑 Key JSONB Fields

### Tenants
```json
{
  "allowed_routes": ["*"],
  "blocked_routes": ["/admin/*"],
  "enabled_extensions": ["auth", "logging"],
  "config": {
    "custom_setting": "value"
  }
}
```

### Routes
```json
{
  "allowed_roles": ["admin", "user"],
  "request_transform": {
    "add_headers": {"X-Custom": "value"}
  },
  "response_transform": {
    "remove_fields": ["internal_id"]
  },
  "policy_rules": [
    {"type": "rate_limit", "max": 100}
  ]
}
```

### Customizations
```json
{
  "compatible_versions": ["1.0.0", "1.1.0"],
  "extensions": ["custom_auth"],
  "config": {
    "feature_flags": {"new_ui": true}
  },
  "policy_config": {
    "max_requests": 1000
  }
}
```

### Request Logs
```json
{
  "metadata": {
    "tenant_tier": "pro",
    "feature_used": "customization",
    "cache_hit": true
  }
}
```

## 🛠️ Next Steps

1. **Apply Migration**
   - Run `simplified_schema.sql` on development database
   - Verify all tables created correctly
   - Check seed data

2. **Update Middleware**
   - Replace model imports with `SimpleTenant`, `SimpleBackend`, etc.
   - Update all database queries
   - Test all middleware functions

3. **Update Observability Handlers**
   - Use new severity levels
   - Query version compatibility
   - Track policy violations
   - Monitor breaking changes

4. **Comprehensive Testing**
   - Test all CRUD operations
   - Verify UTC time storage
   - Test JSONB queries
   - Performance testing with indexes

5. **Documentation**
   - Update API docs
   - Document new fields
   - Update integration guides
   - Create migration runbook for production
