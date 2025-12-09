import axios from "axios";

const API_BASE_URL = `${
  import.meta.env.VITE_API_BASE_URL || "http://localhost:8080"
}/admin`;

export interface TenantOverview {
  tenant_id: string;
  timestamp: string;
  request_stats: {
    total_requests: number;
    success_requests: number;
    error_requests: number;
    avg_latency_ms: number;
    max_latency_ms: number;
  };
  customization_stats: Array<{
    customization_id: string;
    request_count: number;
    error_count: number;
    last_used: string;
  }>;
  policy_stats: {
    total_evaluations: number;
    allowed_requests: number;
    denied_requests: number;
    policy_violations: number;
  };
  active_policies: Array<{
    policy_name: string;
    customization_id: string;
    is_default: boolean;
    priority: number;
  }>;
}

export interface RequestTrace {
  request_id: string;
  timestamp: string;
  customization_id: string;
  endpoint: string;
  method: string;
  status: string;
  latency_ms: number;
  policy_result: string;
  error_message: string;
  user_agent: string;
  client_ip: string;
}

export interface PolicyActivity {
  resolved_at: string;
  request_id: string;
  customization_id: string;
  path: string;
  method: string;
  policies_count: number;
  result: string;
  evaluation_ms: number;
  reason: string;
}

export interface TenantListItem {
  tenant_id: string;
  tenant_name: string;
  request_count: number;
  customization_count: number;
  active_policies_count: number;
  error_count: number;
  violation_count: number;
  last_activity: string;
}

export interface CustomizationComparison {
  customization_id: string;
  request_count: number;
  avg_latency_ms: number;
  error_rate: number;
  policy_denial_rate: number;
  unique_endpoints: number;
}

export interface MiddlewareFlow {
  request_id: string;
  tenant_id: string;
  middleware_flow: Array<{
    timestamp: string;
    stage: string;
    details: Record<string, any>;
    duration_ms: number;
    status: string;
  }>;
  policy_resolution: any;
  violations: any[];
}

export interface CustomizationDetails {
  tenant_id: string;
  customization_id: string;
  customization: any;
  policies: Array<{
    policy_name: string;
    version: string;
    priority: number;
    is_active: boolean;
  }>;
  recent_requests: Array<{
    timestamp: string;
    endpoint: string;
    status: string;
    latency_ms: number;
    policy_result: string;
  }>;
}

export const tenantObservabilityAPI = {
  getTenantsList: async (hours: number = 24): Promise<TenantListItem[]> => {
    const response = await axios.get(`${API_BASE_URL}/observability/tenants`, {
      params: { hours },
    });
    return response.data;
  },

  getTenantOverview: async (
    tenantId: string,
    hours: number = 24
  ): Promise<TenantOverview> => {
    const response = await axios.get(
      `${API_BASE_URL}/observability/tenants/${tenantId}`,
      {
        params: { hours },
      }
    );
    return response.data;
  },

  getRequestTraces: async (
    tenantId: string,
    customizationId?: string,
    status?: string,
    limit: number = 100
  ): Promise<RequestTrace[]> => {
    const response = await axios.get(
      `${API_BASE_URL}/observability/tenants/${tenantId}/requests`,
      {
        params: { customization_id: customizationId, status, limit },
      }
    );
    return response.data;
  },

  getPolicyActivity: async (
    tenantId: string,
    hours: number = 24
  ): Promise<PolicyActivity[]> => {
    const response = await axios.get(
      `${API_BASE_URL}/observability/tenants/${tenantId}/policies`,
      {
        params: { hours },
      }
    );
    return response.data;
  },

  getPolicyViolations: async (
    tenantId: string,
    customizationId?: string,
    violationType?: string
  ): Promise<any[]> => {
    const response = await axios.get(
      `${API_BASE_URL}/observability/tenants/${tenantId}/violations`,
      {
        params: {
          customization_id: customizationId,
          violation_type: violationType,
        },
      }
    );
    return response.data;
  },

  getMiddlewareFlow: async (
    tenantId: string,
    requestId: string
  ): Promise<MiddlewareFlow> => {
    const response = await axios.get(
      `${API_BASE_URL}/observability/tenants/${tenantId}/middleware-flow`,
      {
        params: { request_id: requestId },
      }
    );
    return response.data;
  },

  getCustomizationComparison: async (
    tenantId: string,
    hours: number = 24
  ): Promise<CustomizationComparison[]> => {
    const response = await axios.get(
      `${API_BASE_URL}/observability/tenants/${tenantId}/customization-comparison`,
      { params: { hours } }
    );
    return response.data;
  },

  getCustomizationDetails: async (
    tenantId: string,
    customizationId: string
  ): Promise<CustomizationDetails> => {
    const response = await axios.get(
      `${API_BASE_URL}/observability/tenants/${tenantId}/customizations/${customizationId}`
    );
    return response.data;
  },
};
