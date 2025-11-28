# Breaking Change Rules Policy
# Defines rules for detecting breaking changes in API schemas

package schema.breaking_change

import future.keywords.if
import future.keywords.in

# Default: no breaking change
default is_breaking := false

# ============================================================
# CRITICAL BREAKING CHANGES (Deployment Blocked)
# ============================================================

# Rule: Endpoint Removed
is_breaking if {
    input.change_type == "endpoint_removed"
    input.rule_config.block_endpoint_removal == true
}

# Rule: Required Field Added to Request
is_breaking if {
    input.change_type == "field_added"
    input.location == "request"
    input.required == true
    input.rule_config.block_new_required_fields == true
}

# Rule: Response Field Removed
is_breaking if {
    input.change_type == "field_removed"
    input.location == "response"
    input.rule_config.protect_response_fields == true
}

# Rule: Authentication Requirement Added
is_breaking if {
    input.change_type == "auth_added"
    input.rule_config.protect_unauthenticated_access == true
}

# Rule: Field Type Changed (incompatible)
is_breaking if {
    input.change_type == "type_changed"
    incompatible_type_change(input.old_type, input.new_type)
}

# ============================================================
# HIGH SEVERITY CHANGES (Requires Approval)
# ============================================================

# Rule: Endpoint Method Changed
requires_approval if {
    input.change_type == "method_changed"
}

# Rule: Response Status Code Changed
requires_approval if {
    input.change_type == "status_code_changed"
    input.old_code in [200, 201, 204]
}

# Rule: Rate Limit Decreased
requires_approval if {
    input.change_type == "rate_limit_changed"
    input.new_limit < input.old_limit
}

# Rule: Enum Value Removed
requires_approval if {
    input.change_type == "enum_value_removed"
    input.rule_config.protect_enum_values == true
}

# ============================================================
# TENANT-SPECIFIC RULES
# ============================================================

# Tenant can define protected fields
is_breaking if {
    input.change_type == "field_removed"
    input.tenant_id
    protected_fields := data.tenants[input.tenant_id].protected_fields
    some field in protected_fields
    input.field == field
}

# Tenant can define critical endpoints
is_breaking if {
    input.change_type == "endpoint_removed"
    input.tenant_id
    critical_endpoints := data.tenants[input.tenant_id].critical_endpoints
    some endpoint in critical_endpoints
    input.path == endpoint
}

# Tenant can define strict version policy
is_breaking if {
    input.tenant_id
    policy := data.tenants[input.tenant_id].version_policy
    policy == "STRICT"
    input.change_type in [
        "field_removed",
        "field_type_changed",
        "endpoint_removed",
        "required_field_added"
    ]
}

# ============================================================
# CUSTOMIZATION-SPECIFIC RULES
# ============================================================

# Customization depends on specific field
is_breaking if {
    input.customization_id
    customization := data.customizations[input.customization_id]
    dependencies := customization.field_dependencies
    some dep in dependencies
    input.change_type == "field_removed"
    input.field == dep
}

# Customization depends on specific endpoint
is_breaking if {
    input.customization_id
    customization := data.customizations[input.customization_id]
    dependencies := customization.endpoint_dependencies
    some dep in dependencies
    input.change_type == "endpoint_removed"
    input.path == dep
}

# Customization depends on field type
is_breaking if {
    input.customization_id
    customization := data.customizations[input.customization_id]
    type_deps := customization.type_dependencies
    some dep in type_deps
    input.change_type == "type_changed"
    input.field == dep.field
    input.new_type != dep.expected_type
}

# ============================================================
# HELPER FUNCTIONS
# ============================================================

# Check if type change is incompatible
incompatible_type_change(old_type, new_type) if {
    type_incompatibilities := {
        "string": ["number", "integer", "boolean", "array", "object"],
        "number": ["string", "boolean", "array", "object"],
        "integer": ["string", "boolean", "array", "object"],
        "boolean": ["string", "number", "integer", "array", "object"],
        "array": ["string", "number", "integer", "boolean", "object"],
        "object": ["string", "number", "integer", "boolean", "array"]
    }
    
    incompatible := type_incompatibilities[old_type]
    new_type in incompatible
}

# Calculate severity score
severity_score := score if {
    is_breaking
    score := 100
} else := score if {
    requires_approval
    score := 75
} else := 0

# Generate detailed result
result := {
    "is_breaking": is_breaking,
    "requires_approval": requires_approval,
    "severity_score": severity_score,
    "severity": severity,
    "reason": reason,
    "recommendation": recommendation
} if {
    is_breaking
    severity := "CRITICAL"
    reason := sprintf("Breaking change detected: %s", [input.change_type])
    recommendation := "Increment major version or revert changes"
}

result := {
    "is_breaking": is_breaking,
    "requires_approval": requires_approval,
    "severity_score": severity_score,
    "severity": severity,
    "reason": reason,
    "recommendation": recommendation
} if {
    not is_breaking
    requires_approval
    severity := "HIGH"
    reason := sprintf("High-impact change detected: %s", [input.change_type])
    recommendation := "Review with stakeholders before deployment"
}

result := {
    "is_breaking": false,
    "requires_approval": false,
    "severity_score": 0,
    "severity": "LOW",
    "reason": "No breaking changes detected",
    "recommendation": "Safe to deploy"
} if {
    not is_breaking
    not requires_approval
}
