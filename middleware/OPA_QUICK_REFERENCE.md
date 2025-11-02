# OPA Quick Reference

## 🚀 Quick Start

```go
// 1. Initialize OPA
engine, _ := opa.NewPolicyEngine(opa.PolicyConfig{
    BundlePath: "./policies",
    BundleName: "sanrats",
})
defer engine.Close()

// 2. Create middleware
opaMiddleware := gateway.NewOPAMiddleware(engine)

// 3. Apply to router
router.Use(opaMiddleware.EnforceRoutePolicy())
```

## 📋 Extension Points

| Extension | Tier Requirement | Description |
|-----------|------------------|-------------|
| `compression` | Free | Gzip/Deflate compression |
| `cors` | Free | CORS headers |
| `authentication` | Basic | JWT/OAuth auth |
| `rate_limiting` | Basic | Request throttling |
| `caching` | Pro | Response caching |
| `load_balancing` | Pro | Backend distribution |
| `circuit_breaker` | Enterprise | Fault tolerance |
| `monitoring` | Enterprise | Metrics/tracing |

## 🎯 Tier System

- **Free**: Public routes only, basic extensions
- **Basic**: Authenticated routes, rate limiting
- **Pro**: Premium features, load balancing
- **Enterprise**: All features, circuit breaker

## 💻 Code Examples

### Check Extension in Handler
```go
func MyHandler(c *gin.Context) {
    opaMiddleware := c.MustGet("opa_middleware").(*gateway.OPAMiddleware)
    
    if opaMiddleware.CheckExtensionInContext(c, "circuit_breaker") {
        // Use circuit breaker
    }
}
```

### Get Tenant Extensions
```go
extensions, err := opaMiddleware.GetTenantExtensions(c)
// Returns: ["compression", "cors", "authentication", ...]
```

### Enforce Extension Required
```go
router.Use(opaMiddleware.EnforceExtensionPolicy("rate_limiting"))
// Returns 403 if tenant doesn't have access
```

## 📝 Policy Customization

### Add Custom Tenant (`policies/tenant_extension.rego`)
```rego
custom_tenant_config := {
    "tenant-new-123": {
        "tier": "pro",
        "custom_extensions": [
            "circuit_breaker"  // Allow extra extension
        ]
    }
}
```

### Block Specific Route (`policies/tenant_route.rego`)
```rego
custom_route_access := {
    "tenant-abc": {
        "blocked_paths": ["/api/v1/expensive"]
    }
}
```

## 🧪 Testing Policies

### With OPA CLI
```bash
# Install OPA CLI
go install github.com/open-policy-agent/opa@latest

# Test extension policy
opa eval -d policies/ --input input.json "data.tenant.extension.allow"
```

### Example Input
```json
{
  "input": {
    "tenant_id": "tenant-123",
    "resource": "circuit_breaker",
    "action": "use_extension"
  }
}
```

## 📊 Decision Paths

- `tenant/extension/allow` - Check extension access
- `tenant/route/allow` - Check route access
- `tenant/extensions` - List tenant extensions

## 🔍 Debugging

### Enable Console Logging
```go
engine, _ := opa.NewPolicyEngine(opa.PolicyConfig{
    ConsoleLogger: true,  // Enable decision logging
})
```

### Check Logs
```json
{
  "level": "warn",
  "msg": "Route access denied by policy",
  "tenant_id": "tenant-123",
  "path": "/api/admin",
  "reason": "Route not allowed for tenant tier: basic"
}
```

## ⚡ Performance

- Evaluation: ~100μs per decision
- Timeout: 50-100ms max
- Caching: Results cached in request context
- No external dependencies

## 🔒 Security Best Practices

1. **Default Deny**: All policies start with `default allow := false`
2. **Explicit Allow**: Always explicitly allow what's needed
3. **Validate Tenant ID**: Always check tenant exists
4. **Audit Logs**: Enable decision logging for compliance
5. **Immutable Policies**: Don't modify policies at runtime

## 📂 File Locations

- **Policies**: `middleware/policies/`
- **Config**: `middleware/configs/opa.yaml`
- **Engine**: `middleware/pkg/opa/engine.go`
- **Middleware**: `middleware/internal/gateway/opa_middleware.go`
- **Docs**: `middleware/docs/OPA_INTEGRATION.md`

## 🆘 Common Issues

### Policy Not Loading
```bash
# Check manifest
cat policies/.manifest

# Verify policy syntax
opa check policies/
```

### Policy Always Denies
```bash
# Test with OPA CLI
opa eval -d policies/ -i test.json "data.tenant.route.allow" -f pretty
```

### Slow Evaluation
- Check policy complexity
- Increase timeout in config
- Enable result caching

## 📞 Support

- **Documentation**: `docs/OPA_INTEGRATION.md`
- **OPA Docs**: https://www.openpolicyagent.org/docs/
- **Rego Guide**: https://www.openpolicyagent.org/docs/latest/policy-language/

---

**Version**: 1.0.0  
**Last Updated**: 2025-11-02  
**Status**: ✅ Production Ready
