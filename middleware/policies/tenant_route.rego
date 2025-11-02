# Tenant Route Access Policy
# Defines which routes each tenant can access

package tenant.route

import future.keywords.if
import future.keywords.in

# Default deny all
default allow := false

# Route access patterns
route_patterns := {
    "public": {
        "paths": [
            "/health",
            "/metrics",
            "/api/v1/public/*"
        ]
    },
    "authenticated": {
        "paths": [
            "/api/v1/users/*",
            "/api/v1/data/*"
        ]
    },
    "premium": {
        "paths": [
            "/api/v1/analytics/*",
            "/api/v1/reports/*"
        ]
    },
    "admin": {
        "paths": [
            "/api/v1/admin/*",
            "/api/v1/tenants/*"
        ]
    }
}

# Tenant route access based on tier
tenant_route_access := {
    "free": ["public"],
    "basic": ["public", "authenticated"],
    "pro": ["public", "authenticated", "premium"],
    "enterprise": ["public", "authenticated", "premium", "admin"]
}

# Custom tenant route configurations
custom_route_access := {
    "tenant-demo-123": {
        "allowed_categories": ["public", "authenticated", "premium"],
        "blocked_paths": ["/api/v1/analytics/expensive"],
        "allowed_paths": ["/api/v1/reports/demo"]
    }
}

# Get tenant tier (reuse from extension policy)
tenant_tier(tenant_id) := "basic"  # Simplified - should be retrieved from data

# Check if path matches pattern
path_matches(path, pattern) if {
    # Exact match
    path == pattern
}

path_matches(path, pattern) if {
    # Wildcard match
    endswith(pattern, "/*")
    prefix := trim_suffix(pattern, "/*")
    startswith(path, prefix)
}

# Get allowed route categories for tenant
allowed_categories(tenant_id) := categories if {
    custom := custom_route_access[tenant_id]
    categories := custom.allowed_categories
} else := tenant_route_access[tenant_tier(tenant_id)]

# Check if path is in allowed categories
path_in_allowed_categories(tenant_id, path) if {
    categories := allowed_categories(tenant_id)
    some category in categories
    patterns := route_patterns[category].paths
    some pattern in patterns
    path_matches(path, pattern)
}

# Check if path is explicitly blocked
path_blocked(tenant_id, path) if {
    custom := custom_route_access[tenant_id]
    blocked := custom.blocked_paths
    some blocked_path in blocked
    path_matches(path, blocked_path)
}

# Check if path is explicitly allowed
path_explicitly_allowed(tenant_id, path) if {
    custom := custom_route_access[tenant_id]
    allowed := custom.allowed_paths
    some allowed_path in allowed
    path_matches(path, allowed_path)
}

# Main allow rule
allow if {
    input.tenant_id
    input.path
    
    # Check explicit blocks first
    not path_blocked(input.tenant_id, input.path)
    
    # Then check if explicitly allowed or in allowed categories
    path_explicitly_allowed(input.tenant_id, input.path)
}

allow if {
    input.tenant_id
    input.path
    
    not path_blocked(input.tenant_id, input.path)
    path_in_allowed_categories(input.tenant_id, input.path)
}

# Return detailed result
allow_result := {
    "allowed": allow,
    "reason": reason,
    "tier": tenant_tier(input.tenant_id),
    "categories": allowed_categories(input.tenant_id)
} if {
    allow
    reason := sprintf("Route %s %s is allowed for tenant %s", [
        input.method,
        input.path,
        input.tenant_id
    ])
}

allow_result := {
    "allowed": false,
    "reason": reason,
    "tier": tenant_tier(input.tenant_id),
    "categories": allowed_categories(input.tenant_id)
} if {
    not allow
    reason := sprintf("Route %s %s is not allowed for tenant %s", [
        input.method,
        input.path,
        input.tenant_id
    ])
}
