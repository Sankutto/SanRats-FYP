# Customization-Based Policy Mapping

## Overview

This system implements **dynamic policy resolution** based on the `X-Customization-ID` header in API requests. Each customization can have its own set of policies, while still inheriting default tenant policies.

## Architecture

### 1. **Three-Tier Policy System**

```
┌─────────────────────────────────────────────────────────────┐
│                    POLICY TEMPLATES                          │
│   (Reusable blueprints shared across all tenants)           │
│   - tier_based_access_template                              │
│   - role_based_access_template                              │
│   - ip_whitelist_template                                   │
└─────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────┐
│              TENANT POLICY BINDINGS                          │
│   (Links tenants to templates with parameters)              │
│                                                              │
│   ┌─────────────────────────┬──────────────────────────┐   │
│   │ DEFAULT POLICIES        │ CUSTOMIZATION POLICIES   │   │
│   │ (customization_id=NULL) │ (customization_id=C123)  │   │
│   │ - Tier: enterprise      │ - Tier: premium_plus     │   │
│   │ - Routes: ["/api/*"]    │ - Routes: ["/api/v2/*"]  │   │
│   │ - is_default = TRUE     │ - is_default = FALSE     │   │
│   └─────────────────────────┴──────────────────────────┘   │
└─────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────┐
│                 GENERATED POLICIES                           │
│   (Executable Rego code loaded into OPA)                    │
│   - tier_access_tenant_acme (default)                       │
│   - tier_access_tenant_acme_custom_c123 (customization)     │
└─────────────────────────────────────────────────────────────┘
```

### 2. **Request Flow**

```
1. CLIENT REQUEST
   ├─ Headers:
   │  ├─ X-Tenant-ID: acme-corp
   │  └─ X-Customization-ID: C123 (optional)
   │
   ▼
2. MIDDLEWARE: TenantContextMiddleware
   ├─ Extracts X-Tenant-ID → Sets context
   ├─ Extracts X-Customization-ID → Sets context (if present)
   │
   ▼
3. MIDDLEWARE: PolicyEnforcementMiddleware
   ├─ Calls PolicyResolver.ResolvePolicies()
   │  │
   │  ├─ IF customization_id IS PROVIDED:
   │  │  ├─ Load customization-specific policies
   │  │  └─ Load default tenant policies
   │  │
   │  └─ IF customization_id IS NULL:
   │     └─ Load ONLY default tenant policies
   │
   ├─ Evaluates policies via OPA
   │  ├─ All policies must ALLOW (AND logic)
   │  └─ If any policy DENIES → Return 403 Forbidden
   │
   └─ If ALLOWED → Continue to handler
```

## Database Schema

### `tenant_policy_bindings` Table

```sql
CREATE TABLE tenant_policy_bindings (
    id UUID PRIMARY KEY,
    tenant_id VARCHAR(255) NOT NULL,
    policy_template_id UUID NOT NULL,
    
    -- Customization Scope (NEW)
    customization_id VARCHAR(255),      -- Links to specific customization
    is_default BOOLEAN DEFAULT FALSE,   -- Marks default tenant policies
    
    -- Parameters & Generated Policy
    parameters JSONB,
    generated_policy_id VARCHAR(255),
    
    -- Metadata
    priority INTEGER DEFAULT 100,
    is_active BOOLEAN DEFAULT TRUE,
    auto_regenerate BOOLEAN DEFAULT TRUE,
    
    CONSTRAINT chk_policy_binding_scope 
    CHECK (
        (customization_id IS NULL AND is_default = TRUE) OR
        (customization_id IS NOT NULL AND is_default = FALSE)
    )
);
```

**Key Constraint**: A policy binding is either:
- **Default** (`is_default = TRUE`, `customization_id = NULL`)
- **Customization-specific** (`is_default = FALSE`, `customization_id = 'C123'`)

## Usage Examples

### Example 1: Request with Customization ID

```http
GET /api/v1/proxy/users HTTP/1.1
Host: middleware.example.com
X-Tenant-ID: acme-corp
X-Customization-ID: C123
```

**Policy Resolution:**
1. Load policies where `tenant_id = 'acme-corp'` AND `customization_id = 'C123'`
2. Load policies where `tenant_id = 'acme-corp'` AND `is_default = TRUE`
3. Combine and evaluate by priority

**Result**: Request evaluated against BOTH customization-specific + default policies

---

### Example 2: Request WITHOUT Customization ID

```http
GET /api/v1/proxy/users HTTP/1.1
Host: middleware.example.com
X-Tenant-ID: acme-corp
```

**Policy Resolution:**
1. Load policies where `tenant_id = 'acme-corp'` AND `is_default = TRUE`

**Result**: Request evaluated against ONLY default tenant policies

---

### Example 3: Creating Customization-Specific Policy

```bash
# Step 1: Create default tenant policy
POST /admin/tenants/acme-corp/policy-bindings
{
  "policy_template_id": "uuid-tier-template",
  "is_default": true,
  "parameters": {
    "tier": "enterprise",
    "allowed_routes": ["/api/v1/*"]
  }
}

# Step 2: Create customization-specific policy
POST /admin/tenants/acme-corp/policy-bindings
{
  "policy_template_id": "uuid-tier-template",
  "customization_id": "C123",
  "is_default": false,
  "parameters": {
    "tier": "premium_plus",
    "allowed_routes": ["/api/v1/*", "/api/v2/*"]
  }
}

# Step 3: Auto-generate policies
POST /admin/policy-bindings/{binding-id}/generate
```

## Code Components

### 1. **PolicyResolver** (`internal/policy/policy_resolver.go`)

**Responsibilities:**
- Resolve which policies apply based on tenant + customization context
- Evaluate policies using OPA engine
- Log policy resolutions for audit

**Key Methods:**
```go
// Resolve applicable policies
func (pr *PolicyResolver) ResolvePolicies(
    ctx context.Context, 
    resCtx *ResolutionContext
) (*PolicyResolutionResult, error)

// Evaluate resolved policies
func (pr *PolicyResolver) EvaluatePolicies(
    ctx context.Context,
    resCtx *ResolutionContext,
    policies []ResolvedPolicy
) (bool, string, error)
```

### 2. **PolicyEnforcementMiddleware** (`internal/gateway/policy_enforcement_middleware.go`)

**Responsibilities:**
- Extract tenant and customization context from request
- Invoke PolicyResolver to get applicable policies
- Enforce policy decisions (allow/deny)

**Usage in Router:**
```go
// Protect API routes with policy enforcement
v1 := router.Group("/api/v1")
v1.Use(TenantContextMiddleware())
v1.Use(PolicyEnforcementMiddleware(policyResolver, logger))
```

### 3. **TenantPolicyBinding Model** (`internal/models/policy_template.go`)

**New Fields:**
```go
type TenantPolicyBinding struct {
    // ...
    CustomizationID *string `json:"customization_id"`
    IsDefault       bool    `json:"is_default"`
    // ...
}
```

## Developer Workflow

### Creating a New Customization with Policies

```bash
# 1. Create customization in system
POST /admin/customizations
{
  "id": "C123",
  "name": "Premium Feature Set",
  "tenant_id": "acme-corp"
}

# 2. Bind customization to policy template
POST /admin/tenants/acme-corp/policy-bindings
{
  "policy_template_id": "tier-access-template",
  "customization_id": "C123",
  "parameters": {
    "tier": "premium",
    "features": ["advanced_analytics", "api_v2_access"]
  }
}

# 3. Generate policy from template
POST /admin/policy-bindings/{binding-id}/generate

# 4. Approve and activate
POST /admin/policies/{policy-id}/approve
POST /admin/policies/{policy-id}/activate

# 5. Test with customization ID
curl -H "X-Tenant-ID: acme-corp" \
     -H "X-Customization-ID: C123" \
     http://localhost:8080/api/v1/proxy/advanced-analytics
```

## Benefits

### 1. **Flexibility**
- Different customizations can have completely different access rules
- Default policies provide baseline security

### 2. **Reusability**
- One template can generate policies for multiple customizations
- Parameters customize behavior without duplicating templates

### 3. **Maintainability**
- Clear separation between default and customization policies
- Easy to audit which policies apply to each request

### 4. **Developer Experience**
- Simple header-based routing (`X-Customization-ID`)
- Automatic policy resolution - no manual configuration needed
- Audit logs for debugging policy issues

## Migration Path

### Existing Tenants
1. Run migration `015_add_customization_policy_mapping.sql`
2. All existing bindings automatically marked as `is_default = TRUE`
3. No breaking changes - system works without customization IDs

### New Customizations
1. Create customization-specific bindings with `customization_id` set
2. System automatically resolves correct policies at runtime

## Monitoring & Debugging

### Policy Resolution Logs
```sql
SELECT 
    tenant_id,
    customization_id,
    request_path,
    resolution_type,
    resolved_policy_ids,
    evaluation_result,
    created_at
FROM policy_resolution_logs
WHERE tenant_id = 'acme-corp'
ORDER BY created_at DESC
LIMIT 100;
```

### View Active Policy Bindings
```sql
SELECT * FROM policy_resolution_view
WHERE tenant_id = 'acme-corp'
AND customization_id = 'C123';
```

### Get Applicable Policies for Customization
```sql
SELECT * FROM get_applicable_policies('acme-corp', 'C123');
```

## Security Considerations

1. **Validation**: Customization IDs must belong to the tenant
2. **Isolation**: Policies are tenant-scoped - no cross-tenant access
3. **Audit**: All policy evaluations logged for compliance
4. **Default Deny**: No policies = access denied (configurable)

## Future Enhancements

1. **Policy Composition**: Merge multiple policies into one
2. **Policy Inheritance**: Base policies with overrides
3. **Dynamic Policy Loading**: Skip file I/O, load directly to OPA
4. **Policy Testing UI**: Test policies before activation
