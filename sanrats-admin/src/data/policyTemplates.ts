// Policy Template Library
// Predefined reusable policy templates for common scenarios

export interface PolicyTemplateDefinition {
  id: string;
  name: string;
  category:
    | "SECURITY"
    | "ACCESS_CONTROL"
    | "FEATURE_MANAGEMENT"
    | "BREAKING_CHANGES";
  description: string;
  parameters: ParameterDefinition[];
  templateContent: string;
  exampleParameters: Record<string, any>;
  tags: string[];
}

export interface ParameterDefinition {
  name: string;
  type: "string" | "number" | "boolean" | "array" | "enum";
  required: boolean;
  description: string;
  default?: any;
  options?: string[]; // For enum type
  placeholder?: string;
}

// ===== FEATURE MANAGEMENT TEMPLATES =====

export const tierBasedExtensionsTemplate: PolicyTemplateDefinition = {
  id: "tier_based_extensions",
  name: "Tier-Based Extension Access",
  category: "FEATURE_MANAGEMENT",
  description:
    "Control feature access based on tenant tier (free/basic/pro/enterprise)",
  tags: ["tier-based", "extensions", "features"],
  parameters: [
    {
      name: "TIER",
      type: "enum",
      required: true,
      description: "Tenant tier level",
      options: ["free", "basic", "pro", "enterprise"],
      default: "free",
    },
    {
      name: "TENANT_ID",
      type: "string",
      required: true,
      description: "Unique tenant identifier",
      placeholder: "tenant-123",
    },
    {
      name: "FREE_EXTENSIONS",
      type: "array",
      required: false,
      description: "Extensions available for free tier",
      default: ["basic_routing"],
    },
    {
      name: "BASIC_EXTENSIONS",
      type: "array",
      required: false,
      description: "Extensions available for basic tier",
      default: ["basic_routing", "rate_limiting"],
    },
    {
      name: "PRO_EXTENSIONS",
      type: "array",
      required: false,
      description: "Extensions available for pro tier",
      default: ["basic_routing", "rate_limiting", "caching", "monitoring"],
    },
    {
      name: "ENTERPRISE_EXTENSIONS",
      type: "array",
      required: false,
      description: "Extensions available for enterprise tier",
      default: [
        "basic_routing",
        "rate_limiting",
        "caching",
        "monitoring",
        "circuit_breaker",
        "load_balancing",
        "compression",
        "cors",
      ],
    },
  ],
  templateContent: `# Tier-Based Extension Policy
package tenant.extension

import future.keywords.if
import future.keywords.in

default allow := false

# Tenant tier configuration
tenant_tier := "{{TIER}}"

# Tier-based extension mappings
tier_extensions := {
    "free": {{FREE_EXTENSIONS}},
    "basic": {{BASIC_EXTENSIONS}},
    "pro": {{PRO_EXTENSIONS}},
    "enterprise": {{ENTERPRISE_EXTENSIONS}}
}

# Get allowed extensions for tier
allowed_extensions := tier_extensions[tenant_tier]

# Allow if extension is in tier allowlist
allow if {
    input.tenant_id == "{{TENANT_ID}}"
    input.resource in allowed_extensions
}`,
  exampleParameters: {
    TIER: "pro",
    TENANT_ID: "tenant-demo-123",
    FREE_EXTENSIONS: ["basic_routing"],
    BASIC_EXTENSIONS: ["basic_routing", "rate_limiting"],
    PRO_EXTENSIONS: ["basic_routing", "rate_limiting", "caching", "monitoring"],
    ENTERPRISE_EXTENSIONS: [
      "basic_routing",
      "rate_limiting",
      "caching",
      "monitoring",
      "circuit_breaker",
      "load_balancing",
      "compression",
      "cors",
    ],
  },
};

// ===== ACCESS CONTROL TEMPLATES =====

export const routeAccessByTierTemplate: PolicyTemplateDefinition = {
  id: "route_access_by_tier",
  name: "Route Access by Tier",
  category: "ACCESS_CONTROL",
  description: "Define which API routes are accessible based on tenant tier",
  tags: ["tier-based", "routes", "access-control"],
  parameters: [
    {
      name: "TIER",
      type: "enum",
      required: true,
      description: "Tenant tier level",
      options: ["free", "basic", "pro", "enterprise"],
      default: "basic",
    },
    {
      name: "TENANT_ID",
      type: "string",
      required: true,
      description: "Unique tenant identifier",
      placeholder: "tenant-456",
    },
    {
      name: "ALLOWED_PATHS",
      type: "array",
      required: false,
      description: "Additional allowed route paths",
      default: [],
      placeholder: "/api/v1/special",
    },
    {
      name: "BLOCKED_PATHS",
      type: "array",
      required: false,
      description: "Explicitly blocked route paths",
      default: [],
      placeholder: "/api/v1/expensive",
    },
  ],
  templateContent: `# Route Access Policy
package tenant.route

import future.keywords.if
import future.keywords.in

default allow := false

# Tenant configuration
tenant_tier := "{{TIER}}"
tenant_id := "{{TENANT_ID}}"

# Route categories by tier
tier_routes := {
    "free": ["public"],
    "basic": ["public", "authenticated"],
    "pro": ["public", "authenticated", "premium"],
    "enterprise": ["public", "authenticated", "premium", "admin"]
}

# Get allowed route categories
allowed_categories := tier_routes[tenant_tier]

# Allow if route category is permitted
allow if {
    input.tenant_id == tenant_id
    input.category in allowed_categories
}

# Additional custom paths
{{#if ALLOWED_PATHS}}
allow if {
    input.tenant_id == tenant_id
    some path in {{ALLOWED_PATHS}}
    input.path == path
}
{{/if}}

# Explicit blocks
{{#if BLOCKED_PATHS}}
deny if {
    input.tenant_id == tenant_id
    some path in {{BLOCKED_PATHS}}
    input.path == path
}
{{/if}}`,
  exampleParameters: {
    TIER: "basic",
    TENANT_ID: "tenant-456",
    ALLOWED_PATHS: ["/api/v1/special"],
    BLOCKED_PATHS: ["/api/v1/expensive"],
  },
};

export const roleBasedAccessTemplate: PolicyTemplateDefinition = {
  id: "role_based_access",
  name: "Role-Based Access Control (RBAC)",
  category: "ACCESS_CONTROL",
  description: "Control access based on user roles and permissions",
  tags: ["rbac", "roles", "permissions"],
  parameters: [
    {
      name: "TENANT_ID",
      type: "string",
      required: true,
      description: "Unique tenant identifier",
      placeholder: "tenant-789",
    },
    {
      name: "ADMIN_ROUTES",
      type: "array",
      required: false,
      description: "Routes accessible only to admins",
      default: ["/api/v1/admin/*", "/api/v1/settings/*"],
    },
    {
      name: "USER_ROUTES",
      type: "array",
      required: false,
      description: "Routes accessible to regular users",
      default: ["/api/v1/profile/*", "/api/v1/dashboard/*"],
    },
  ],
  templateContent: `# Role-Based Access Control Policy
package tenant.rbac

import future.keywords.if
import future.keywords.in

default allow := false

# Role definitions
admin_routes := {{ADMIN_ROUTES}}
user_routes := {{USER_ROUTES}}

# Path matching helper
path_matches(path, pattern) if {
    endswith(pattern, "/*")
    prefix := trim_suffix(pattern, "/*")
    startswith(path, prefix)
}

path_matches(path, pattern) if {
    path == pattern
}

# Admin access
allow if {
    input.tenant_id == "{{TENANT_ID}}"
    input.user_role == "admin"
    some pattern in admin_routes
    path_matches(input.path, pattern)
}

# User access
allow if {
    input.tenant_id == "{{TENANT_ID}}"
    input.user_role in ["admin", "user"]
    some pattern in user_routes
    path_matches(input.path, pattern)
}`,
  exampleParameters: {
    TENANT_ID: "tenant-789",
    ADMIN_ROUTES: ["/api/v1/admin/*", "/api/v1/settings/*"],
    USER_ROUTES: ["/api/v1/profile/*", "/api/v1/dashboard/*"],
  },
};

// ===== SECURITY TEMPLATES =====

export const ipWhitelistTemplate: PolicyTemplateDefinition = {
  id: "ip_whitelist",
  name: "IP Whitelist Security",
  category: "SECURITY",
  description: "Restrict access to specific IP addresses or ranges",
  tags: ["security", "ip-whitelist", "network"],
  parameters: [
    {
      name: "TENANT_ID",
      type: "string",
      required: true,
      description: "Unique tenant identifier",
      placeholder: "tenant-secure",
    },
    {
      name: "ALLOWED_IPS",
      type: "array",
      required: true,
      description: "List of allowed IP addresses",
      default: ["192.168.1.0/24", "10.0.0.100"],
      placeholder: "192.168.1.100",
    },
  ],
  templateContent: `# IP Whitelist Security Policy
package tenant.security.ip

import future.keywords.if
import future.keywords.in

default allow := false

# Allowed IP addresses/ranges
allowed_ips := {{ALLOWED_IPS}}

# Simple IP matching (production should use CIDR matching)
allow if {
    input.tenant_id == "{{TENANT_ID}}"
    some ip in allowed_ips
    input.source_ip == ip
}`,
  exampleParameters: {
    TENANT_ID: "tenant-secure",
    ALLOWED_IPS: ["192.168.1.0/24", "10.0.0.100"],
  },
};

export const rateLimitPolicyTemplate: PolicyTemplateDefinition = {
  id: "rate_limit_policy",
  name: "Rate Limiting Policy",
  category: "SECURITY",
  description: "Define rate limits for API endpoints",
  tags: ["security", "rate-limiting", "throttling"],
  parameters: [
    {
      name: "TENANT_ID",
      type: "string",
      required: true,
      description: "Unique tenant identifier",
      placeholder: "tenant-rate",
    },
    {
      name: "REQUESTS_PER_MINUTE",
      type: "number",
      required: true,
      description: "Maximum requests per minute",
      default: 60,
    },
    {
      name: "REQUESTS_PER_HOUR",
      type: "number",
      required: true,
      description: "Maximum requests per hour",
      default: 1000,
    },
    {
      name: "BURST_LIMIT",
      type: "number",
      required: false,
      description: "Burst allowance for short spikes",
      default: 10,
    },
  ],
  templateContent: `# Rate Limiting Policy
package tenant.rate_limit

import future.keywords.if

default allow := false

# Rate limit configuration
limits := {
    "per_minute": {{REQUESTS_PER_MINUTE}},
    "per_hour": {{REQUESTS_PER_HOUR}},
    "burst": {{BURST_LIMIT}}
}

# Allow if within limits
allow if {
    input.tenant_id == "{{TENANT_ID}}"
    input.current_rate.per_minute < limits.per_minute
    input.current_rate.per_hour < limits.per_hour
}

# Allow burst traffic
allow if {
    input.tenant_id == "{{TENANT_ID}}"
    input.current_rate.per_minute < (limits.per_minute + limits.burst)
    input.current_rate.burst_available > 0
}`,
  exampleParameters: {
    TENANT_ID: "tenant-rate",
    REQUESTS_PER_MINUTE: 60,
    REQUESTS_PER_HOUR: 1000,
    BURST_LIMIT: 10,
  },
};

// ===== BREAKING CHANGES TEMPLATES =====

export const breakingChangeProtectionTemplate: PolicyTemplateDefinition = {
  id: "breaking_change_protection",
  name: "Breaking Change Protection",
  category: "BREAKING_CHANGES",
  description: "Protect against breaking API changes",
  tags: ["breaking-changes", "validation", "api-safety"],
  parameters: [
    {
      name: "SEVERITY",
      type: "enum",
      required: true,
      description: "Severity level for breaking changes",
      options: ["CRITICAL", "HIGH", "MEDIUM", "LOW"],
      default: "HIGH",
    },
    {
      name: "PROTECTED_FIELDS",
      type: "array",
      required: false,
      description: "Fields that cannot be removed",
      default: ["id", "email"],
      placeholder: "user.email",
    },
    {
      name: "CRITICAL_ENDPOINTS",
      type: "array",
      required: false,
      description: "Endpoints that cannot be removed",
      default: ["/api/v1/auth", "/api/v1/users"],
      placeholder: "/api/v1/payment",
    },
  ],
  templateContent: `# Breaking Change Protection Policy
package schema.breaking_change

import future.keywords.if

default is_breaking := false

# Severity level: {{SEVERITY}}
severity := "{{SEVERITY}}"

# Protected fields
protected_fields := {{PROTECTED_FIELDS}}

# Critical endpoints
critical_endpoints := {{CRITICAL_ENDPOINTS}}

# Field removed check
is_breaking if {
    input.change_type == "field_removed"
    some field in protected_fields
    input.field == field
}

# Endpoint removed check
is_breaking if {
    input.change_type == "endpoint_removed"
    some endpoint in critical_endpoints
    input.path == endpoint
}

# Type change check
is_breaking if {
    input.change_type == "type_changed"
    severity in ["CRITICAL", "HIGH"]
}

# Required field added
is_breaking if {
    input.change_type == "field_added"
    input.required == true
    severity == "CRITICAL"
}`,
  exampleParameters: {
    SEVERITY: "HIGH",
    PROTECTED_FIELDS: ["id", "email", "created_at"],
    CRITICAL_ENDPOINTS: ["/api/v1/auth", "/api/v1/payment"],
  },
};

export const versionDeprecationTemplate: PolicyTemplateDefinition = {
  id: "version_deprecation",
  name: "API Version Deprecation",
  category: "BREAKING_CHANGES",
  description: "Manage API version deprecation and sunset dates",
  tags: ["versioning", "deprecation", "migration"],
  parameters: [
    {
      name: "DEPRECATED_VERSION",
      type: "string",
      required: true,
      description: "Version being deprecated",
      default: "v1",
      placeholder: "v1.0",
    },
    {
      name: "SUNSET_DATE",
      type: "string",
      required: true,
      description: "Date when version will be removed (YYYY-MM-DD)",
      placeholder: "2026-12-31",
    },
    {
      name: "MIGRATION_GUIDE_URL",
      type: "string",
      required: false,
      description: "URL to migration documentation",
      placeholder: "https://docs.example.com/migrate-v2",
    },
  ],
  templateContent: `# API Version Deprecation Policy
package api.deprecation

import future.keywords.if

default allow := true
default deprecated := false

# Deprecation configuration
deprecated_version := "{{DEPRECATED_VERSION}}"
sunset_date := "{{SUNSET_DATE}}"

# Check if version is deprecated
deprecated if {
    input.api_version == deprecated_version
}

# Still allow deprecated version before sunset
allow if {
    input.api_version == deprecated_version
    input.current_date < sunset_date
}

# Block after sunset date
deny if {
    input.api_version == deprecated_version
    input.current_date >= sunset_date
}

# Provide migration guidance
migration_info := {
    "deprecated_version": deprecated_version,
    "sunset_date": sunset_date,
    "migration_guide": "{{MIGRATION_GUIDE_URL}}",
    "message": "This API version is deprecated and will be removed on {{SUNSET_DATE}}"
}`,
  exampleParameters: {
    DEPRECATED_VERSION: "v1",
    SUNSET_DATE: "2026-12-31",
    MIGRATION_GUIDE_URL: "https://docs.example.com/migrate-v2",
  },
};

// ===== TEMPLATE REGISTRY =====

export const ALL_POLICY_TEMPLATES: PolicyTemplateDefinition[] = [
  // Feature Management
  tierBasedExtensionsTemplate,

  // Access Control
  routeAccessByTierTemplate,
  roleBasedAccessTemplate,

  // Security
  ipWhitelistTemplate,
  rateLimitPolicyTemplate,

  // Breaking Changes
  breakingChangeProtectionTemplate,
  versionDeprecationTemplate,
];

export const TEMPLATES_BY_CATEGORY = {
  FEATURE_MANAGEMENT: ALL_POLICY_TEMPLATES.filter(
    (t) => t.category === "FEATURE_MANAGEMENT"
  ),
  ACCESS_CONTROL: ALL_POLICY_TEMPLATES.filter(
    (t) => t.category === "ACCESS_CONTROL"
  ),
  SECURITY: ALL_POLICY_TEMPLATES.filter((t) => t.category === "SECURITY"),
  BREAKING_CHANGES: ALL_POLICY_TEMPLATES.filter(
    (t) => t.category === "BREAKING_CHANGES"
  ),
};

export function getTemplateById(
  id: string
): PolicyTemplateDefinition | undefined {
  return ALL_POLICY_TEMPLATES.find((t) => t.id === id);
}

export function getTemplatesByCategory(
  category: PolicyTemplateDefinition["category"]
): PolicyTemplateDefinition[] {
  return TEMPLATES_BY_CATEGORY[category] || [];
}
