# Tenant Extension Policy
# Defines which extensions each tenant can access

package tenant.extension

import future.keywords.if
import future.keywords.in

# Default deny all
default allow := false

# Extension definitions
extensions := {
    "circuit_breaker": "circuit_breaker",
    "rate_limiting": "rate_limiting",
    "load_balancing": "load_balancing",
    "caching": "caching",
    "compression": "compression",
    "authentication": "authentication",
    "cors": "cors",
    "monitoring": "monitoring"
}

# Tenant tier definitions
tenant_tiers := {
    "free": {
        "extensions": [
            "compression",
            "cors"
        ]
    },
    "basic": {
        "extensions": [
            "compression",
            "cors",
            "authentication",
            "rate_limiting"
        ]
    },
    "pro": {
        "extensions": [
            "compression",
            "cors",
            "authentication",
            "rate_limiting",
            "load_balancing",
            "caching"
        ]
    },
    "enterprise": {
        "extensions": [
            "compression",
            "cors",
            "authentication",
            "rate_limiting",
            "load_balancing",
            "caching",
            "circuit_breaker",
            "monitoring"
        ]
    }
}

# Custom tenant configurations (override tier defaults)
custom_tenant_config := {
    "tenant-demo-123": {
        "tier": "basic",
        "custom_extensions": [
            "circuit_breaker"  # Allow circuit breaker for demo
        ]
    },
    "tenant-trial-456": {
        "tier": "pro",
        "custom_extensions": []
    }
}

# Get tenant tier
tenant_tier(tenant_id) := tier if {
    config := custom_tenant_config[tenant_id]
    tier := config.tier
} else := "free"  # Default to free tier

# Get allowed extensions for tenant
allowed_extensions(tenant_id) := extensions if {
    tier := tenant_tier(tenant_id)
    base_extensions := tenant_tiers[tier].extensions
    
    # Add custom extensions if defined
    config := custom_tenant_config[tenant_id]
    custom_exts := config.custom_extensions
    
    extensions := array.concat(base_extensions, custom_exts)
} else := tenant_tiers["free"].extensions

# Allow if extension is in tenant's allowed list
allow if {
    input.tenant_id
    input.resource in allowed_extensions(input.tenant_id)
}

# Allow if checking multiple extensions and all are allowed
allow if {
    input.tenant_id
    input.extensions
    count(input.extensions) > 0
    
    allowed := allowed_extensions(input.tenant_id)
    every ext in input.extensions {
        ext in allowed
    }
}

# Return allowed extensions for tenant
extensions_result := {
    "allowed": allow,
    "extensions": allowed_extensions(input.tenant_id),
    "tier": tenant_tier(input.tenant_id),
    "reason": reason
} if {
    input.action == "list_extensions"
    reason := sprintf("Tenant %s has %s tier access", [input.tenant_id, tenant_tier(input.tenant_id)])
}

# Return extension check result
allow_result := {
    "allowed": allow,
    "reason": reason
} if {
    allow
    reason := sprintf("Extension %s is allowed for tenant %s", [input.resource, input.tenant_id])
}

allow_result := {
    "allowed": false,
    "reason": reason
} if {
    not allow
    reason := sprintf("Extension %s is not allowed for tenant %s (tier: %s)", [
        input.resource, 
        input.tenant_id, 
        tenant_tier(input.tenant_id)
    ])
}
