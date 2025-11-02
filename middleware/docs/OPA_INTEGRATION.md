# Open Policy Agent (OPA) Integration

## Overview

The middleware integrates Open Policy Agent (OPA) for fine-grained, policy-based access control. This allows you to define tenant-specific policies that control:

- Route access per tenant
- Extension point availability per tenant
- Feature tier enforcement
- Custom access rules

## Architecture

```
┌─────────────┐
│   Request   │
└──────┬──────┘
       │
       ▼
┌─────────────────┐
│ Tenant Middleware│  (Extract tenant ID)
└──────┬──────────┘
       │
       ▼
┌─────────────────┐
│  OPA Middleware  │  (Check route policy)
└──────┬──────────┘
       │
       ▼
┌─────────────────┐
│   Extension     │  (Check extension policy)
│   Middleware    │
└──────┬──────────┘
       │
       ▼
┌─────────────────┐
│  Route Handler  │
└─────────────────┘
```

## Policy Structure

### Tenant Tiers

Policies define four tenant tiers with different capabilities:

1. **Free Tier**
   - Extensions: compression, cors
   - Routes: public endpoints only

2. **Basic Tier**
   - Extensions: compression, cors, authentication, rate_limiting
   - Routes: public + authenticated endpoints

3. **Pro Tier**
   - Extensions: basic + load_balancing, caching
   - Routes: public + authenticated + premium endpoints

4. **Enterprise Tier**
   - Extensions: all (including circuit_breaker, monitoring)
   - Routes: all (including admin endpoints)

### Extension Points

Available extensions that can be controlled per tenant:

- `circuit_breaker` - Fault tolerance with circuit breaker pattern
- `rate_limiting` - Request rate limiting
- `load_balancing` - Backend load distribution
- `caching` - Response caching
- `compression` - Response compression (gzip, deflate)
- `authentication` - Auth middleware
- `cors` - CORS headers
- `monitoring` - Metrics and tracing

## Configuration

### 1. Policy Files Location

Policies are stored in `policies/` directory:

```
policies/
├── .manifest                 # Bundle manifest
├── tenant_extension.rego     # Extension access policies
└── tenant_route.rego         # Route access policies
```

### 2. Initialize OPA Engine

```go
import "sanrats-middleware/pkg/opa"

// Create OPA engine
opaEngine, err := opa.NewPolicyEngine(opa.PolicyConfig{
    BundlePath:    "./policies",
    BundleName:    "sanrats",
    DecisionPath:  "tenant/allow",
    ConsoleLogger: false,
})
if err != nil {
    log.Fatal(err)
}
defer opaEngine.Close()
```

### 3. Add OPA Middleware

```go
import "sanrats-middleware/internal/gateway"

// Create OPA middleware
opaMiddleware := gateway.NewOPAMiddleware(opaEngine)

// Apply to routes
router.Use(opaMiddleware.EnforceRoutePolicy())

// Or check specific extensions
router.Use(opaMiddleware.EnforceExtensionPolicy("circuit_breaker"))
```

## Policy Examples

### Custom Tenant Configuration

Edit `policies/tenant_extension.rego`:

```rego
custom_tenant_config := {
    "tenant-abc-123": {
        "tier": "basic",
        "custom_extensions": [
            "circuit_breaker",  # Allow CB for basic tier tenant
            "monitoring"
        ]
    },
    "tenant-xyz-789": {
        "tier": "pro",
        "custom_extensions": []
    }
}
```

### Custom Route Access

Edit `policies/tenant_route.rego`:

```rego
custom_route_access := {
    "tenant-abc-123": {
        "allowed_categories": ["public", "authenticated", "premium"],
        "blocked_paths": [
            "/api/v1/analytics/expensive"
        ],
        "allowed_paths": [
            "/api/v1/reports/special"
        ]
    }
}
```

## Usage

### Check Extension in Handler

```go
func MyHandler(c *gin.Context) {
    opaMiddleware := c.MustGet("opa_middleware").(*gateway.OPAMiddleware)
    
    // Check if tenant can use circuit breaker
    if opaMiddleware.CheckExtensionInContext(c, "circuit_breaker") {
        // Use circuit breaker
        result := circuitBreaker.Execute(...)
    } else {
        // Direct call without circuit breaker
        result := directCall()
    }
}
```

### Get Tenant Extensions

```go
func GetExtensionsHandler(c *gin.Context) {
    opaMiddleware := c.MustGet("opa_middleware").(*gateway.OPAMiddleware)
    
    extensions, err := opaMiddleware.GetTenantExtensions(c)
    if err != nil {
        c.JSON(500, gin.H{"error": err.Error()})
        return
    }
    
    c.JSON(200, gin.H{"extensions": extensions})
}
```

## Testing Policies

### Test with OPA CLI

```bash
# Install OPA CLI
go install github.com/open-policy-agent/opa@latest

# Test a policy
opa eval -d policies/ -i input.json "data.tenant.extension.allow"
```

Example `input.json`:

```json
{
  "input": {
    "tenant_id": "tenant-abc-123",
    "resource": "circuit_breaker",
    "action": "use_extension"
  }
}
```

### Unit Tests

Run policy tests:

```bash
cd pkg/opa
go test -v
```

## Performance

OPA policy evaluation is highly optimized:

- **Cached decisions**: Results cached in Gin context
- **Fast evaluation**: ~100μs per decision
- **Timeout protection**: 50-100ms timeout on evaluation
- **Parallel evaluation**: Multiple policies evaluated concurrently

Benchmark results:
```
BenchmarkPolicyEngine_Evaluate    10000    ~100 μs/op
```

## Monitoring

Policy decisions are logged with:

- Tenant ID
- Policy path
- Decision result (allow/deny)
- Evaluation duration
- Reason for denial

Example log:

```json
{
  "level": "warn",
  "msg": "Route access denied by policy",
  "tenant_id": "tenant-xyz-789",
  "path": "/api/v1/admin/users",
  "method": "GET",
  "reason": "Route /api/v1/admin/users is not allowed for tenant tenant-xyz-789",
  "duration_ms": 2
}
```

## Best Practices

1. **Default Deny**: Always start with `default allow := false`
2. **Explicit Allow**: Explicitly list what's allowed
3. **Audit Logs**: Enable decision logging for compliance
4. **Policy Versioning**: Use manifest revision for tracking
5. **Testing**: Test policies before deploying
6. **Performance**: Cache policy results in request context
7. **Fallback**: Handle policy evaluation errors gracefully

## Troubleshooting

### Policy Not Loading

Check bundle manifest and file paths:

```bash
ls -la policies/
cat policies/.manifest
```

### Policy Always Denies

Test policy with OPA CLI:

```bash
opa eval -d policies/ -i test_input.json "data.tenant.route.allow" -f pretty
```

### Slow Policy Evaluation

- Check policy complexity
- Review timeout settings
- Enable caching
- Optimize Rego rules

## API Endpoints

### Get Tenant Extensions

```http
GET /api/v1/extensions
X-Tenant-ID: tenant-abc-123
```

Response:

```json
{
  "extensions": [
    "compression",
    "cors",
    "authentication",
    "rate_limiting",
    "circuit_breaker"
  ]
}
```

### Check Extension Access

```http
POST /api/v1/extensions/check
X-Tenant-ID: tenant-abc-123
Content-Type: application/json

{
  "extension": "circuit_breaker"
}
```

Response:

```json
{
  "allowed": true,
  "reason": "Extension circuit_breaker is allowed for tenant tenant-abc-123"
}
```

## Security Considerations

1. **Policy Files**: Protect policy files from unauthorized modification
2. **Tenant ID**: Validate tenant ID before policy evaluation
3. **Injection**: OPA is safe from injection attacks
4. **Audit**: Log all policy decisions for security audit
5. **Separation**: Keep policies separate from code

## References

- [OPA Documentation](https://www.openpolicyagent.org/docs/)
- [Rego Language Guide](https://www.openpolicyagent.org/docs/latest/policy-language/)
- [OPA Go SDK](https://github.com/open-policy-agent/opa/tree/main/sdk)
