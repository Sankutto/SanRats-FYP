// API client configuration
import axios from "axios";

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || "http://localhost:8080";

// Create axios instance with default config
export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    "Content-Type": "application/json",
  },
});

// Add auth token to requests
apiClient.interceptors.request.use((config) => {
  const token = localStorage.getItem("auth_token");
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// Handle auth errors
apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      // Token expired or invalid
      localStorage.removeItem("auth_token");
      window.location.href = "/login";
    }
    return Promise.reject(error);
  }
);

// Policy types
export interface Policy {
  id: string;
  name: string;
  version: string;
  rego_content: string;
  author: string;
  changelog: string;
  approval_status: "draft" | "pending" | "approved" | "rejected";
  approved_by?: string;
  approved_at?: string;
  rejected_by?: string;
  rejected_at?: string;
  rejection_reason?: string;
  is_active: boolean;
  is_shadow: boolean;
  rollout_percentage: number;
  evaluation_count: number;
  decision_divergence: number;
  created_at: string;
  activated_at?: string;
  updated_at: string;
}

export interface PolicyFormData {
  name: string;
  version: string;
  author: string;
  changelog: string;
  rego_content: string;
}

export interface PolicyBuilderFormData {
  policyType: "tenant_extension" | "tenant_route" | "breaking_change";
  tenantTier?: string;
  extensions?: string[];
  routeCategory?: string;
  pathPattern?: string;
  severity?: string;
  ruleType?: string;
  description?: string;
}

// Policy API service
export const policyAPI = {
  // List all policies
  list: async (params?: {
    name?: string;
    active_only?: boolean;
  }): Promise<Policy[]> => {
    const response = await apiClient.get<{ policies: Policy[] }>(
      "/admin/policies",
      {
        params: params || {},
      }
    );
    return response.data.policies || [];
  },

  // Get single policy
  get: async (id: string) => {
    const response = await apiClient.get<Policy>(`/admin/policies/${id}`);
    return response.data;
  },

  // Create new policy (from Rego)
  create: async (data: PolicyFormData) => {
    const response = await apiClient.post<Policy>("/admin/policies", data);
    return response.data;
  },

  // Create policy from builder (generates Rego)
  createFromBuilder: async (data: PolicyBuilderFormData) => {
    const rego = generateRegoFromBuilder(data);
    const policyData: PolicyFormData = {
      name: data.policyType,
      version: "v1.0.0", // Auto-generate or prompt user
      author: localStorage.getItem("user_email") || "admin",
      changelog: `Generated from builder: ${
        data.description || "Policy created"
      }`,
      rego_content: rego,
    };
    return policyAPI.create(policyData);
  },

  // Submit for approval
  submit: async (id: string) => {
    const response = await apiClient.post(`/admin/policies/${id}/submit`);
    return response.data;
  },

  // Approve policy
  approve: async (id: string) => {
    const response = await apiClient.put(`/admin/policies/${id}/approve`);
    return response.data;
  },

  // Reject policy
  reject: async (id: string, reason: string) => {
    const response = await apiClient.put(`/admin/policies/${id}/reject`, {
      reason,
    });
    return response.data;
  },

  // Activate policy
  activate: async (id: string) => {
    const response = await apiClient.put(`/admin/policies/${id}/activate`);
    return response.data;
  },

  // Deactivate policy
  deactivate: async (id: string) => {
    const response = await apiClient.put(`/admin/policies/${id}/deactivate`);
    return response.data;
  },

  // Enable shadow mode
  enableShadow: async (id: string, enable: boolean) => {
    const response = await apiClient.put(`/admin/policies/${id}/shadow`, {
      enable,
    });
    return response.data;
  },

  // Update rollout percentage
  updateRollout: async (id: string, percentage: number) => {
    const response = await apiClient.put(`/admin/policies/${id}/rollout`, {
      percentage,
    });
    return response.data;
  },

  // Test policy with sample input
  test: async (id: string, testInput: any) => {
    const response = await apiClient.post(
      `/admin/policies/${id}/test`,
      testInput
    );
    return response.data;
  },
};

// Rego generator from builder form
function generateRegoFromBuilder(data: PolicyBuilderFormData): string {
  switch (data.policyType) {
    case "tenant_extension":
      return generateExtensionPolicy(data);
    case "tenant_route":
      return generateRoutePolicy(data);
    case "breaking_change":
      return generateBreakingChangePolicy(data);
    default:
      throw new Error("Unknown policy type");
  }
}

function generateExtensionPolicy(data: PolicyBuilderFormData): string {
  const tier = data.tenantTier || "free";
  const extensions = data.extensions || [];

  return `# Tenant Extension Policy - Generated
# Tier: ${tier}

package tenant.extension

import future.keywords.if
import future.keywords.in

default allow := false

# Custom tenant configuration
custom_tenant_config := {
    "generated-tenant": {
        "tier": "${tier}",
        "custom_extensions": ${JSON.stringify(extensions)}
    }
}

# Get tenant tier
tenant_tier(tenant_id) := tier if {
    config := custom_tenant_config[tenant_id]
    tier := config.tier
} else := "free"

# Get allowed extensions for tenant
allowed_extensions(tenant_id) := extensions if {
    config := custom_tenant_config[tenant_id]
    extensions := config.custom_extensions
}

# Allow if extension is in tenant's allowed list
allow if {
    input.tenant_id
    input.resource in allowed_extensions(input.tenant_id)
}
`;
}

function generateRoutePolicy(data: PolicyBuilderFormData): string {
  const category = data.routeCategory || "public";
  const pathPattern = data.pathPattern || "/*";

  return `# Tenant Route Policy - Generated
# Category: ${category}
# Path: ${pathPattern}

package tenant.route

import future.keywords.if
import future.keywords.in

default allow := false

# Custom route access
custom_route_access := {
    "generated-tenant": {
        "allowed_categories": ["${category}"],
        "allowed_paths": ["${pathPattern}"]
    }
}

# Check if path is explicitly allowed
path_explicitly_allowed(tenant_id, path) if {
    custom := custom_route_access[tenant_id]
    allowed := custom.allowed_paths
    some allowed_path in allowed
    path == allowed_path
}

# Main allow rule
allow if {
    input.tenant_id
    input.path
    path_explicitly_allowed(input.tenant_id, input.path)
}
`;
}

function generateBreakingChangePolicy(data: PolicyBuilderFormData): string {
  const severity = data.severity || "HIGH";
  const ruleType = data.ruleType || "ENDPOINT";

  return `# Breaking Change Rule - Generated
# Severity: ${severity}
# Type: ${ruleType}

package schema.breaking_change

import future.keywords.if

default is_breaking := false

# Generated rule
is_breaking if {
    input.change_type == "${ruleType.toLowerCase()}"
    input.rule_config.severity == "${severity}"
}

result := {
    "is_breaking": is_breaking,
    "severity": "${severity}",
    "reason": "Generated rule matched",
    "recommendation": "Review changes before deployment"
}
`;
}
