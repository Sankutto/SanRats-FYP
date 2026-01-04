# OPA Policies for Customization Validation

## Overview
These policies enforce that tenants can only use customizations they've explicitly enabled in their configuration.

---

## Policy 1: Tenant Customization Validation

**File:** `policies/tenant_customization_validation.rego`

```rego
package tenant.customization

import future.keywords.if
import future.keywords.in

# Default deny
default allow = false
default require_customization = false

# Allow if tenant doesn't have customizations enabled
allow if {
    not tenant_has_customizations
}

# Allow if tenant has customizations and provides valid one
allow if {
    tenant_has_customizations
    customization_is_valid
}

# Check if tenant has any customizations enabled
tenant_has_customizations if {
    count(input.tenant.enabled_extensions) > 0
}

# Check if requested customization is in tenant's enabled list
customization_is_valid if {
    tenant_has_customizations
    input.customization_id
    input.customization_id in input.tenant.enabled_extensions
}

# Require customization header if tenant has customizations
require_customization if {
    tenant_has_customizations
    not input.customization_id
}

# Generate denial reasons
denial_reason = reason if {
    not allow
    reason := get_denial_reason
}

get_denial_reason = "CUSTOMIZATION_ID_REQUIRED" if {
    require_customization
} else = "INVALID_CUSTOMIZATION_ID" if {
    tenant_has_customizations
    input.customization_id
    not customization_is_valid
} else = "CUSTOMIZATION_NOT_SUPPORTED" if {
    not tenant_has_customizations
    input.customization_id
} else = "UNKNOWN_ERROR"

# Generate detailed error message
error_details = details if {
    not allow
    details := {
        "tenant_id": input.tenant.tenant_id,
        "requested_customization": input.customization_id,
        "enabled_customizations": input.tenant.enabled_extensions,
        "has_customizations": tenant_has_customizations
    }
}
```

---

## Policy 2: Route-Based Customization Access

**File:** `policies/route_customization_mapping.rego`

```rego
package route.customization

import future.keywords.if
import future.keywords.in

default allow = false

# Allow if route is allowed for tenant
allow if {
    route_is_allowed
    customization_is_valid_for_route
}

# Check if route is in tenant's allowed routes
route_is_allowed if {
    route_pattern := concat(" ", [input.method, input.path])
    some allowed_route in input.tenant.allowed_routes
    glob.match(allowed_route, ["/"], route_pattern)
}

# Check if customization is valid for this route
customization_is_valid_for_route if {
    not input.customization_id
} else if {
    input.customization_id in input.tenant.enabled_extensions
}

denial_reason = "ROUTE_NOT_ALLOWED" if {
    not route_is_allowed
} else = "INVALID_CUSTOMIZATION_FOR_ROUTE" if {
    route_is_allowed
    not customization_is_valid_for_route
}
```

---

## Policy 3: Customization Approval Status

**File:** `policies/customization_approval.rego`

```rego
package customization.approval

import future.keywords.if
import future.keywords.in

default allow = false

# Only allow approved customizations
allow if {
    input.customization.approval_status == "approved"
    input.customization.enabled == true
}

# Check if customization is pending approval
is_pending if {
    input.customization.approval_status == "pending"
}

# Check if customization is rejected
is_rejected if {
    input.customization.approval_status == "rejected"
}

# Check if customization is disabled
is_disabled if {
    input.customization.enabled == false
}

denial_reason = "CUSTOMIZATION_PENDING_APPROVAL" if {
    is_pending
} else = "CUSTOMIZATION_REJECTED" if {
    is_rejected
} else = "CUSTOMIZATION_DISABLED" if {
    is_disabled
} else = "CUSTOMIZATION_NOT_APPROVED" if {
    not allow
}
```

---

## Policy 4: Tier-Based Customization Limits

**File:** `policies/tier_customization_limits.rego`

```rego
package tier.customization

import future.keywords.if
import future.keywords.in

default allow = false
default max_customizations = 0

# Set max customizations based on tier
max_customizations = 0 if {
    input.tenant.tier == "free"
}

max_customizations = 0 if {
    input.tenant.tier == "basic"
}

max_customizations = 2 if {
    input.tenant.tier == "pro"
}

max_customizations = 10 if {
    input.tenant.tier == "enterprise"
}

# Check if tenant is within their customization limit
allow if {
    count(input.tenant.enabled_extensions) <= max_customizations
}

# Check if tenant can add more customizations
can_add_customization if {
    current_count := count(input.tenant.enabled_extensions)
    current_count < max_customizations
}

denial_reason = "CUSTOMIZATION_LIMIT_EXCEEDED" if {
    not allow
    count(input.tenant.enabled_extensions) > max_customizations
}

limit_info = {
    "tier": input.tenant.tier,
    "max_allowed": max_customizations,
    "current_count": count(input.tenant.enabled_extensions),
    "can_add_more": can_add_customization
}
```

---

## Policy 5: Complete Validation Chain

**File:** `policies/complete_validation.rego`

```rego
package middleware.validation

import future.keywords.if
import future.keywords.in

import data.tenant.customization as tenant_custom
import data.route.customization as route_custom
import data.customization.approval as approval
import data.tier.customization as tier

default allow = false

# Main allow rule - all validations must pass
allow if {
    tenant_custom.allow
    route_custom.allow
    approval.allow
    tier.allow
}

# Collect all denial reasons
denial_reasons = reasons if {
    not allow
    reasons := array.concat(
        array_if_not_empty(tenant_custom.denial_reason),
        array.concat(
            array_if_not_empty(route_custom.denial_reason),
            array.concat(
                array_if_not_empty(approval.denial_reason),
                array_if_not_empty(tier.denial_reason)
            )
        )
    )
}

# Helper to create array if reason exists
array_if_not_empty(reason) = [reason] if {
    reason
} else = []

# Primary denial reason (first in list)
primary_denial = denial_reasons[0] if {
    count(denial_reasons) > 0
} else = "VALIDATION_FAILED"

# Complete error response
error_response = {
    "allowed": allow,
    "denial_reasons": denial_reasons,
    "primary_reason": primary_denial,
    "details": {
        "tenant": tenant_custom.error_details,
        "tier": tier.limit_info
    }
}
```

---

## Testing the Policies

### Test Case 1: Valid Customization

**Input:**
```json
{
  "tenant": {
    "tenant_id": "demo-retail-corp",
    "tier": "enterprise",
    "enabled_extensions": ["RETAIL-001", "RETAIL-002", "RETAIL-003"],
    "allowed_routes": ["POST /api/v1/products"]
  },
  "customization_id": "RETAIL-001",
  "customization": {
    "approval_status": "approved",
    "enabled": true
  },
  "method": "POST",
  "path": "/api/v1/products"
}
```

**Expected Output:**
```json
{
  "allow": true
}
```

### Test Case 2: Invalid Customization (Not in enabled_extensions)

**Input:**
```json
{
  "tenant": {
    "tenant_id": "demo-retail-corp",
    "tier": "enterprise",
    "enabled_extensions": ["RETAIL-001", "RETAIL-002", "RETAIL-003"],
    "allowed_routes": ["POST /api/v1/products"]
  },
  "customization_id": "RETAIL-INVALID",
  "customization": {
    "approval_status": "approved",
    "enabled": true
  },
  "method": "POST",
  "path": "/api/v1/products"
}
```

**Expected Output:**
```json
{
  "allow": false,
  "denial_reason": "INVALID_CUSTOMIZATION_ID",
  "error_details": {
    "tenant_id": "demo-retail-corp",
    "requested_customization": "RETAIL-INVALID",
    "enabled_customizations": ["RETAIL-001", "RETAIL-002", "RETAIL-003"],
    "has_customizations": true
  }
}
```

### Test Case 3: Missing Customization Header (Required)

**Input:**
```json
{
  "tenant": {
    "tenant_id": "demo-retail-corp",
    "tier": "enterprise",
    "enabled_extensions": ["RETAIL-001", "RETAIL-002", "RETAIL-003"],
    "allowed_routes": ["POST /api/v1/products"]
  },
  "customization_id": null,
  "method": "POST",
  "path": "/api/v1/products"
}
```

**Expected Output:**
```json
{
  "allow": false,
  "denial_reason": "CUSTOMIZATION_ID_REQUIRED",
  "error_details": {
    "tenant_id": "demo-retail-corp",
    "requested_customization": null,
    "enabled_customizations": ["RETAIL-001", "RETAIL-002", "RETAIL-003"],
    "has_customizations": true
  }
}
```

### Test Case 4: Customization Not Supported (Basic Tier)

**Input:**
```json
{
  "tenant": {
    "tenant_id": "ecommerce-basic",
    "tier": "basic",
    "enabled_extensions": [],
    "allowed_routes": ["GET /api/v1/products"]
  },
  "customization_id": "CUSTOM-001",
  "method": "GET",
  "path": "/api/v1/products"
}
```

**Expected Output:**
```json
{
  "allow": false,
  "denial_reason": "CUSTOMIZATION_NOT_SUPPORTED",
  "error_details": {
    "tenant_id": "ecommerce-basic",
    "requested_customization": "CUSTOM-001",
    "enabled_customizations": [],
    "has_customizations": false
  }
}
```

---

## Policy Testing with OPA CLI

### Install OPA (if not already)
```bash
# Windows (via Chocolatey)
choco install opa

# Or download from https://www.openpolicyagent.org/docs/latest/#running-opa
```

### Test Policy Locally

**1. Create test directory:**
```bash
mkdir opa-test
cd opa-test
```

**2. Save policy:**
```bash
# Save the tenant_customization_validation.rego policy
```

**3. Create test input:**
```bash
echo '{
  "tenant": {
    "tenant_id": "demo-retail-corp",
    "enabled_extensions": ["RETAIL-001", "RETAIL-002"]
  },
  "customization_id": "RETAIL-INVALID"
}' > input.json
```

**4. Evaluate policy:**
```bash
opa eval -d tenant_customization_validation.rego -i input.json "data.tenant.customization"
```

**Expected output:**
```json
{
  "allow": false,
  "denial_reason": "INVALID_CUSTOMIZATION_ID",
  "error_details": {
    "tenant_id": "demo-retail-corp",
    "requested_customization": "RETAIL-INVALID",
    "enabled_customizations": ["RETAIL-001", "RETAIL-002"],
    "has_customizations": true
  }
}
```

---

## Integration with Middleware

### How Policies Are Used

**1. Request Flow:**
```
Client Request
    ↓
Middleware Gateway
    ↓
Extract Headers (X-Tenant-ID, X-Customization-ID)
    ↓
Fetch Tenant Config from DB
    ↓
Build OPA Input
    ↓
Query OPA Policy Engine
    ↓
[If allow = true] → Process Request
[If allow = false] → Return 403 with denial_reason
```

**2. OPA Query in Go (Middleware):**
```go
// Build input for OPA
input := map[string]interface{}{
    "tenant": map[string]interface{}{
        "tenant_id":          tenant.TenantID,
        "tier":              tenant.Tier,
        "enabled_extensions": tenant.EnabledExtensions,
        "allowed_routes":     tenant.AllowedRoutes,
    },
    "customization_id": r.Header.Get("X-Customization-ID"),
    "method":           r.Method,
    "path":             r.URL.Path,
}

// Query OPA
result, err := opaClient.Query("data.middleware.validation.allow", input)
if err != nil {
    return fmt.Errorf("OPA query failed: %w", err)
}

// Check result
if !result.Allow {
    denialReason := result.PrimaryDenial
    errorDetails := result.ErrorResponse
    
    return &CustomizationError{
        Code:    403,
        Reason:  denialReason,
        Details: errorDetails,
    }
}

// Proceed with request
```

---

## Summary

These OPA policies provide:

✅ **Tenant-level customization validation**
- Ensures only enabled customizations are used
- Prevents unauthorized customization access

✅ **Route-based access control**
- Validates customization is allowed for the route
- Enforces route patterns

✅ **Approval workflow enforcement**
- Only approved customizations can execute
- Prevents pending/rejected customizations

✅ **Tier-based limits**
- Enforces customization quotas per tier
- Prevents tier escalation

✅ **Complete validation chain**
- Combines all policies for comprehensive validation
- Provides detailed error messages

These policies are the **core security mechanism** that demonstrates your research contribution!
