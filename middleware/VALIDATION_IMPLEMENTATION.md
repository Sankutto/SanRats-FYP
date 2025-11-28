# Request Validation & Policy Enforcement - Implementation Guide

## Overview

Implemented a comprehensive request validation and policy enforcement system that returns structured error responses to the frontend when requests violate policies or have invalid configurations.

## Components

### 1. Policy Violation Model (`internal/models/policy_violation.go`)

**PolicyViolation** - Tracks all policy violation events:
```go
type PolicyViolation struct {
    ViolationType   PolicyViolationType  // Type of violation
    PolicyName      string               // Policy that was violated
    ViolationReason string               // Human-readable reason
    PolicyDecision  map[string]interface{} // Full OPA decision
    HTTPStatusCode  int                  // Response status code
    // ... tracking fields
}
```

**Violation Types:**
- `ACCESS_DENIED` - Authorization/permission denied
- `RATE_LIMIT_EXCEEDED` - Too many requests
- `QUOTA_EXCEEDED` - Usage quota exhausted
- `INVALID_INPUT` - Request validation failed
- `BREAKING_CHANGE` - Breaking change detected
- `VERSION_MISMATCH` - API version incompatibility
- `CUSTOM_POLICY` - Custom policy violation

**ErrorResponse** - Structured error format for frontend:
```go
type ErrorResponse struct {
    Error            string            // HTTP error name
    Message          string            // User-friendly message
    Code             string            // Error code (e.g., "ROUTE_NOT_FOUND")
    HTTPStatusCode   int               // HTTP status code
    RequestID        string            // For tracing
    Timestamp        time.Time         // When error occurred
    ValidationErrors []ValidationError // Field-specific errors
    Details          map[string]interface{} // Additional context
}
```

### 2. Policy Validator (`internal/gateway/policy_validator.go`)

Validates requests against OPA policies:

**Key Methods:**
- `ValidateRequest()` - Evaluates request against tenant policies
- `handlePolicyViolation()` - Creates structured error response
- `saveViolation()` - Logs violation to database (async)

**Example Response (403 Forbidden):**
```json
{
  "error": "Forbidden",
  "message": "Access denied: You do not have permission to access this resource",
  "code": "ACCESS_DENIED",
  "status_code": 403,
  "request_id": "req-12345",
  "timestamp": "2025-11-28T10:30:00Z",
  "details": {
    "policy": "tenant_access_control",
    "tenant_id": "tenant-001"
  }
}
```

### 3. Configuration Validator (`internal/gateway/config_validator.go`)

Validates route and backend configurations:

**Validation Methods:**
- `ValidateRouteConfig()` - Ensures route is active and has healthy backends
- `ValidateBackendConfig()` - Validates backend health and configuration
- `ValidateAPIVersion()` - Checks version compatibility
- `ValidateTenantConfig()` - Validates tenant identification
- `ValidateRequestHeaders()` - Checks required headers

**Example Response (503 Service Unavailable):**
```json
{
  "error": "Service Unavailable",
  "message": "Route configuration is invalid or incomplete",
  "code": "INVALID_ROUTE_CONFIG",
  "status_code": 503,
  "request_id": "req-12345",
  "timestamp": "2025-11-28T10:30:00Z",
  "validation_errors": [
    {
      "field": "backends",
      "message": "No healthy backends available for this route"
    }
  ]
}
```

**Example Response (409 Conflict - Version Mismatch):**
```json
{
  "error": "Conflict",
  "message": "Requested API version is not supported by the backend",
  "code": "VERSION_NOT_SUPPORTED",
  "status_code": 409,
  "request_id": "req-12345",
  "timestamp": "2025-11-28T10:30:00Z",
  "details": {
    "requested_version": "v3",
    "supported_versions": ["v1", "v2"],
    "backend_url": "http://api-backend:8080"
  }
}
```

### 4. Proxy Integration (`internal/gateway/proxy.go`)

The proxy handler now includes validation at multiple stages:

**Validation Flow:**
1. **Tenant Configuration** - Validates tenant ID present
2. **Policy Validation** - Checks OPA policies (if configured)
3. **Route Lookup** - Finds matching route
4. **Route Configuration** - Validates route has healthy backends
5. **Backend Selection** - Selects backend using load balancing
6. **Backend Configuration** - Validates backend health
7. **Version Compatibility** - Checks API version support
8. **Request Forwarding** - Proxies to backend

Each validation step returns structured error response on failure.

## HTTP Status Codes & Error Codes

| HTTP Status | Error Code | Description |
|-------------|-----------|-------------|
| 400 | MISSING_REQUIRED_HEADERS | Required headers missing |
| 400 | MISSING_TENANT_ID | Tenant identification required |
| 400 | INVALID_INPUT | Request validation failed |
| 403 | ACCESS_DENIED | Permission denied by policy |
| 404 | ROUTE_NOT_FOUND | No route configured |
| 409 | VERSION_NOT_SUPPORTED | API version incompatibility |
| 409 | BREAKING_CHANGE | Breaking change detected |
| 422 | INVALID_ROUTE_CONFIG | Route configuration invalid |
| 422 | INVALID_BACKEND_CONFIG | Backend configuration invalid |
| 429 | RATE_LIMIT_EXCEEDED | Too many requests |
| 429 | QUOTA_EXCEEDED | Usage quota exhausted |
| 502 | BACKEND_ERROR | Backend processing error |
| 503 | BACKEND_UNAVAILABLE | No healthy backends |
| 503 | CIRCUIT_BREAKER_OPEN | Circuit breaker protecting backend |

## Database Schema

**Migration:** `scripts/migrations/008_add_policy_violations.sql`

**Tables:**
- `policy_violations` - All violation events

**Views:**
- `recent_policy_violations` - Last 24 hours summary
- `violation_statistics` - Aggregated stats by type
- `tenant_violation_dashboard` - Detailed tenant view

**Indexes:**
- `tenant_id`, `violation_type`, `endpoint`, `created_at`
- Composite: `(tenant_id, violation_type, created_at)`

## Usage Examples

### 1. Frontend Error Handling

```typescript
interface ErrorResponse {
  error: string;
  message: string;
  code: string;
  status_code: number;
  request_id?: string;
  timestamp: string;
  validation_errors?: ValidationError[];
  details?: Record<string, any>;
}

interface ValidationError {
  field: string;
  message: string;
  value?: string;
}

// Axios interceptor
axios.interceptors.response.use(
  (response) => response,
  (error) => {
    const errorResponse: ErrorResponse = error.response?.data;
    
    switch (errorResponse.code) {
      case 'ACCESS_DENIED':
        // Show permission denied message
        showError('Access Denied', errorResponse.message);
        break;
        
      case 'ROUTE_NOT_FOUND':
        // Navigate to 404 page
        router.push('/404');
        break;
        
      case 'VERSION_NOT_SUPPORTED':
        // Show version upgrade prompt
        showVersionMismatch(errorResponse.details);
        break;
        
      case 'INVALID_ROUTE_CONFIG':
        // Show validation errors
        showValidationErrors(errorResponse.validation_errors);
        break;
        
      case 'CIRCUIT_BREAKER_OPEN':
        // Show retry with backoff
        showRetryMessage(errorResponse.details.retry_after);
        break;
        
      default:
        // Generic error handler
        showError('Error', errorResponse.message);
    }
    
    // Log for debugging
    console.error('Request ID:', errorResponse.request_id);
    console.error('Timestamp:', errorResponse.timestamp);
    console.error('Details:', errorResponse.details);
    
    return Promise.reject(error);
  }
);
```

### 2. Query Policy Violations

```sql
-- Recent violations for a tenant
SELECT * FROM recent_policy_violations
WHERE tenant_id = 'tenant-001';

-- Violation trends
SELECT 
    DATE_TRUNC('hour', created_at) as hour,
    violation_type,
    COUNT(*) as count
FROM policy_violations
WHERE tenant_id = 'tenant-001'
    AND created_at >= NOW() - INTERVAL '7 days'
GROUP BY hour, violation_type
ORDER BY hour DESC;

-- Most violated endpoints
SELECT 
    endpoint,
    violation_type,
    COUNT(*) as violations,
    MAX(created_at) as last_violation
FROM policy_violations
WHERE tenant_id = 'tenant-001'
    AND created_at >= NOW() - INTERVAL '24 hours'
GROUP BY endpoint, violation_type
ORDER BY violations DESC
LIMIT 10;
```

### 3. Monitoring & Alerts

**Prometheus Metrics** (can be added):
```go
// In internal/observability/metrics.go
policyViolationsTotal = prometheus.NewCounterVec(
    prometheus.CounterOpts{
        Name: "policy_violations_total",
        Help: "Total number of policy violations",
    },
    []string{"tenant_id", "violation_type", "endpoint"},
)
```

**Alert Rules:**
```yaml
- alert: HighPolicyViolationRate
  expr: rate(policy_violations_total[5m]) > 10
  labels:
    severity: warning
  annotations:
    summary: "High policy violation rate detected"
    
- alert: CriticalAccessDenials
  expr: sum(rate(policy_violations_total{violation_type="ACCESS_DENIED"}[5m])) by (tenant_id) > 5
  labels:
    severity: critical
  annotations:
    summary: "Multiple access denials for tenant {{ $labels.tenant_id }}"
```

## Configuration

### Enable Policy Validation

In `main.go` or configuration:

```go
// Initialize OPA engine
opaEngine, err := opa.NewPolicyEngine(opa.PolicyConfig{
    BundlePath:   "./policies",
    BundleName:   "tenant_policies",
    DecisionPath: "tenant/access/allow",
})

// Create policy validator
logger, _ := zap.NewProduction()
policyValidator := gateway.NewPolicyValidator(opaEngine, db, logger)

// Pass to proxy handler
// ProxyConfig will use policyValidator if not nil
```

### OPA Policy Example

`policies/tenant_access.rego`:
```rego
package tenant.access

import future.keywords.if

default allow = false

# Allow if tenant is active
allow if {
    input.tenant_id
    tenant := data.tenants[input.tenant_id]
    tenant.status == "ACTIVE"
}

# Deny if rate limit exceeded
allow = false if {
    input.metadata.rate_limit_exceeded == true
}
```

## Testing

### Unit Tests

```go
func TestConfigValidator_ValidateRouteConfig(t *testing.T) {
    validator := NewConfigValidator(zap.NewNop())
    
    // Test invalid route
    route := &models.Route{
        IsActive: false,
        Backends: []models.Backend{},
    }
    
    c, _ := gin.CreateTestContext(httptest.NewRecorder())
    c.Set("request_id", "test-123")
    
    err := validator.ValidateRouteConfig(c, route)
    assert.Error(t, err)
    assert.IsType(t, &ConfigValidationError{}, err)
}
```

### Integration Tests

```bash
# Test access denied
curl -X GET http://localhost:8080/api/users \
  -H "X-Tenant-ID: inactive-tenant" \
  -v

# Expected: 403 with ACCESS_DENIED code

# Test route not found
curl -X GET http://localhost:8080/api/nonexistent \
  -H "X-Tenant-ID: tenant-001" \
  -v

# Expected: 404 with ROUTE_NOT_FOUND code

# Test version mismatch
curl -X GET http://localhost:8080/api/users \
  -H "X-Tenant-ID: tenant-001" \
  -H "X-API-Version: v99" \
  -v

# Expected: 409 with VERSION_NOT_SUPPORTED code
```

## Migration Steps

1. **Run Database Migration:**
   ```bash
   psql -U postgres -d sanrats -f scripts/migrations/008_add_policy_violations.sql
   ```

2. **Configure OPA** (optional for policy validation)

3. **Update Frontend** error handling to parse ErrorResponse

4. **Set up Monitoring** for policy violations

5. **Test** all error scenarios

## Benefits

✅ **Consistent Error Format** - All errors follow same structure  
✅ **Frontend-Friendly** - Easy to parse and display  
✅ **Detailed Context** - Request ID, validation errors, details  
✅ **Audit Trail** - All violations logged to database  
✅ **Monitoring Ready** - Queryable views for dashboards  
✅ **HTTP Standards** - Proper status codes  
✅ **Type Safety** - Structured validation errors  
✅ **Debuggable** - Request IDs for tracing

## Error Response Best Practices

1. **Always include request_id** for debugging
2. **Use appropriate HTTP status codes** 
3. **Provide actionable messages** for users
4. **Include details** for developers
5. **Log violations** for security monitoring
6. **Return quickly** - don't block on logging
7. **Be consistent** - same format for all errors

---

**Status**: ✅ Complete  
**Build Status**: ✅ Success  
**Migration**: 008_add_policy_violations.sql  
**Version**: 1.0.0
