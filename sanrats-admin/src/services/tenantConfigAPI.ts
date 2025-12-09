import axios from "axios";

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || "http://localhost:8080";

export const tenantConfigClient = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    "Content-Type": "application/json",
  },
});

// Add auth token to requests
tenantConfigClient.interceptors.request.use((config) => {
  const token = localStorage.getItem("auth_token");
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

export interface TenantConfig {
  id: string;
  tenant_id: string;
  tenant_name: string;
  tier: "free" | "basic" | "pro" | "enterprise";
  status: "active" | "suspended" | "inactive";
  allowed_routes: string[];
  blocked_routes: string[];
  route_patterns: string[];
  enabled_extensions: string[];
  customization_config: string;
  rate_limit_per_minute: number;
  rate_limit_per_hour: number;
  burst_limit: number;
  circuit_breaker_enabled: boolean;
  circuit_breaker_threshold: number;
  circuit_breaker_timeout: number;
  cache_enabled: boolean;
  cache_ttl: number;
  created_by: string;
  updated_by: string;
  created_at: string;
  updated_at: string;
}

export interface TenantRoutePolicy {
  id: string;
  tenant_id: string;
  route_pattern: string;
  method: string;
  allowed: boolean;
  require_auth: boolean;
  allowed_roles: string[];
  custom_rate_limit?: number;
  description: string;
  created_by: string;
  created_at: string;
  updated_at: string;
}

export interface CreateTenantConfigRequest {
  tenant_id: string;
  tenant_name: string;
  tier: string;
  allowed_routes?: string[];
  blocked_routes?: string[];
  route_patterns?: string[];
  enabled_extensions?: string[];
  customization_config?: string;
  rate_limit_per_minute?: number;
  rate_limit_per_hour?: number;
  burst_limit?: number;
  circuit_breaker_enabled?: boolean;
  circuit_breaker_threshold?: number;
  circuit_breaker_timeout?: number;
  cache_enabled?: boolean;
  cache_ttl?: number;
}

export const tenantConfigAPI = {
  // List all tenant configurations
  list: async (params?: {
    tier?: string;
    status?: string;
  }): Promise<TenantConfig[]> => {
    const response = await tenantConfigClient.get<TenantConfig[]>(
      "/admin/tenants",
      {
        params: params || {},
      }
    );
    return response.data;
  },

  // Get specific tenant configuration
  get: async (tenantId: string): Promise<TenantConfig> => {
    const response = await tenantConfigClient.get<TenantConfig>(
      `/admin/tenants/${tenantId}`
    );
    return response.data;
  },

  // Create new tenant configuration
  create: async (data: CreateTenantConfigRequest): Promise<TenantConfig> => {
    const response = await tenantConfigClient.post<TenantConfig>(
      "/admin/tenants",
      data
    );
    return response.data;
  },

  // Update tenant configuration
  update: async (
    tenantId: string,
    data: Partial<CreateTenantConfigRequest>
  ): Promise<TenantConfig> => {
    const response = await tenantConfigClient.put<TenantConfig>(
      `/admin/tenants/${tenantId}`,
      data
    );
    return response.data;
  },

  // Delete tenant configuration
  delete: async (tenantId: string): Promise<void> => {
    await tenantConfigClient.delete(`/admin/tenants/${tenantId}`);
  },

  // Route Policy Management
  listRoutePolicies: async (tenantId: string): Promise<TenantRoutePolicy[]> => {
    const response = await tenantConfigClient.get<TenantRoutePolicy[]>(
      `/admin/tenants/${tenantId}/routes`
    );
    return response.data;
  },

  addRoutePolicy: async (
    tenantId: string,
    policy: {
      route_pattern: string;
      method: string;
      allowed: boolean;
      require_auth: boolean;
      allowed_roles?: string[];
      custom_rate_limit?: number;
      description?: string;
    }
  ): Promise<TenantRoutePolicy> => {
    const response = await tenantConfigClient.post<TenantRoutePolicy>(
      `/admin/tenants/${tenantId}/routes`,
      policy
    );
    return response.data;
  },

  deleteRoutePolicy: async (policyId: string): Promise<void> => {
    await tenantConfigClient.delete(`/admin/tenants/routes/${policyId}`);
  },
};
