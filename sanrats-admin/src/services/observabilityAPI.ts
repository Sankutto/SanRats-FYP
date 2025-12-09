import axios from "axios";

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || "http://localhost:8080";

export const observabilityClient = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    "Content-Type": "application/json",
  },
});

// Add auth token to requests
observabilityClient.interceptors.request.use((config) => {
  const token = localStorage.getItem("auth_token");
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

export interface MetricsSummary {
  metric_type: string;
  total_count: number;
  avg_value: number;
  max_value: number;
  error_count: number;
}

export interface SystemHealth {
  id: string;
  component_name: string;
  status: "healthy" | "degraded" | "down";
  response_time_ms: number;
  error_rate: number;
  cpu: number;
  memory: number;
  message: string;
  last_health_check: string;
  updated_at: string;
  database_status?: string;
  redis_status?: string;
  policy_engine_status?: string;
  overall_status?: string;
}

export interface TenantCustomization {
  id: string;
  tenant_id: string;
  customization_id: string;
  customization_name: string;
  service_name: string;
  extension_point: string;
  customization_type: string;
  configuration: string;
  is_active: boolean;
  priority: number;
  execution_count: number;
  average_latency_ms: number;
  error_count: number;
  last_executed_at?: string;
  created_by: string;
  updated_by: string;
  created_at: string;
  updated_at: string;
}

export interface CustomizationPerformance {
  tenant_id: string;
  customization_id: string;
  customization_name: string;
  service_name: string;
  execution_count: number;
  average_latency_ms: number;
  error_count: number;
  error_rate_percentage: number;
  last_executed_at?: string;
  is_active: boolean;
}

export interface MetricsLog {
  id: string;
  tenant_id: string;
  metric_type: string;
  service_name: string;
  endpoint: string;
  value: number;
  unit: string;
  status: string;
  customization_id?: string;
  error_message?: string;
  request_id?: string;
  user_id?: string;
  additional_data: string;
  timestamp: string;
}

export interface TimeSeriesMetric {
  timestamp: string;
  metric_type: string;
  avg_value: number;
  max_value: number;
  count: number;
  error_count: number;
}

export const observabilityAPI = {
  // Get aggregated metrics summary
  getMetricsSummary: async (params?: {
    tenant_id?: string;
    hours?: string;
  }): Promise<MetricsSummary[]> => {
    const response = await observabilityClient.get<MetricsSummary[]>(
      "/admin/metrics/summary",
      { params }
    );
    return response.data;
  },

  // Get system health status
  getSystemHealth: async (): Promise<SystemHealth[]> => {
    const response = await observabilityClient.get<SystemHealth[]>(
      "/admin/system/health"
    );
    return response.data;
  },

  // Get tenant customizations
  getTenantCustomizations: async (
    tenantId: string
  ): Promise<TenantCustomization[]> => {
    const response = await observabilityClient.get<TenantCustomization[]>(
      `/admin/tenants/${tenantId}/customizations`
    );
    return response.data;
  },

  // Get customization performance metrics
  getCustomizationPerformance: async (
    tenantId?: string
  ): Promise<CustomizationPerformance[]> => {
    const response = await observabilityClient.get<CustomizationPerformance[]>(
      "/admin/customizations/performance",
      { params: { tenant_id: tenantId } }
    );
    return response.data;
  },

  // Get recent metrics logs
  getRecentMetrics: async (params?: {
    tenant_id?: string;
    metric_type?: string;
    limit?: string;
  }): Promise<MetricsLog[]> => {
    const response = await observabilityClient.get<MetricsLog[]>(
      "/admin/metrics/recent",
      { params }
    );
    return response.data;
  },

  // Get time series metrics for charts
  getTimeSeriesMetrics: async (params?: {
    tenant_id?: string;
    metric_type?: string;
    hours?: string;
    interval?: "hour" | "minute";
  }): Promise<TimeSeriesMetric[]> => {
    const response = await observabilityClient.get<TimeSeriesMetric[]>(
      "/admin/metrics/timeseries",
      { params }
    );
    return response.data;
  },

  // Get error logs
  getErrorLogs: async (params?: {
    tenant_id?: string;
    limit?: string;
  }): Promise<MetricsLog[]> => {
    const response = await observabilityClient.get<MetricsLog[]>(
      "/admin/logs/errors",
      { params }
    );
    return response.data;
  },
};
