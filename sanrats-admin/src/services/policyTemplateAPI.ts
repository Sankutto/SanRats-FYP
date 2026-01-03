// API Client for Policy Templates and Tenant Bindings

import axios from "axios";

const API_BASE_URL =
  (import.meta as any).env?.VITE_API_BASE_URL || "http://localhost:8080";

// ===== Types =====

export interface PolicyTemplate {
  id: string;
  name: string;
  category:
    | "SECURITY"
    | "ACCESS_CONTROL"
    | "FEATURE_MANAGEMENT"
    | "BREAKING_CHANGES";
  policy_scope?: string;
  description: string;
  template_content: string;
  parameter_schema: Record<string, any>;
  example_parameters: Record<string, any>;
  version: string;
  is_system_defined: boolean;
  is_active: boolean;
  tags: string[];
  created_by: string;
  updated_by: string;
  created_at: string;
  updated_at: string;
}

export interface TenantPolicyBinding {
  id: string;
  tenant_id: string;
  policy_template_id: string;
  policy_template?: PolicyTemplate;
  parameters: Record<string, any>;
  generated_policy_id?: string;
  binding_name: string;
  priority: number;
  is_active: boolean;
  auto_regenerate: boolean;
  customization_id?: string;
  is_default: boolean;
  last_generated_at?: string;
  generation_status: "PENDING" | "GENERATED" | "FAILED" | "NEEDS_REGENERATION";
  generation_error?: string;
  created_by: string;
  updated_by: string;
  created_at: string;
  updated_at: string;
}

export interface CreateTemplateRequest {
  name: string;
  category: string;
  description: string;
  template_content: string;
  parameter_schema: Record<string, any>;
  example_parameters: Record<string, any>;
  version?: string;
  tags?: string[];
}

export interface UpdateTemplateRequest {
  description?: string;
  template_content?: string;
  parameter_schema?: Record<string, any>;
  example_parameters?: Record<string, any>;
  version?: string;
  tags?: string[];
  is_active?: boolean;
}

export interface CreateBindingRequest {
  policy_template_id: string;
  parameters: Record<string, any>;
  binding_name?: string;
  priority?: number;
  auto_regenerate?: boolean;
}

export interface UpdateBindingRequest {
  parameters?: Record<string, any>;
  binding_name?: string;
  priority?: number;
  auto_regenerate?: boolean;
  is_active?: boolean;
}

export interface AutoAssignRequest {
  tier: "free" | "basic" | "pro" | "enterprise";
}

export interface TemplateUsage {
  template_id: string;
  template_name: string;
  category: string;
  total_bindings: number;
  active_bindings: number;
  successful_generations: number;
  failed_generations: number;
  last_generation_time?: string;
}

export interface GenerationStats {
  tenant_id: string;
  total_bindings: number;
  active_bindings: number;
  pending_generation: number;
  failed_generation: number;
}

// ===== Policy Template API =====

const policyTemplateAPI = {
  // List all templates
  list: async (
    category?: string,
    activeOnly?: boolean
  ): Promise<PolicyTemplate[]> => {
    const params: any = {};
    if (category) params.category = category;
    if (activeOnly) params.active_only = activeOnly;

    const response = await axios.get(`${API_BASE_URL}/admin/policy-templates`, {
      params,
    });
    return response.data;
  },

  // Get single template
  getById: async (id: string): Promise<PolicyTemplate> => {
    const response = await axios.get(
      `${API_BASE_URL}/admin/policy-templates/${id}`
    );
    return response.data;
  },

  // Create new template
  create: async (data: CreateTemplateRequest): Promise<PolicyTemplate> => {
    const response = await axios.post(
      `${API_BASE_URL}/admin/policy-templates`,
      data
    );
    return response.data;
  },

  // Update template
  update: async (
    id: string,
    data: UpdateTemplateRequest
  ): Promise<PolicyTemplate> => {
    const response = await axios.put(
      `${API_BASE_URL}/admin/policy-templates/${id}`,
      data
    );
    return response.data;
  },

  // Delete template
  delete: async (id: string): Promise<void> => {
    await axios.delete(`${API_BASE_URL}/admin/policy-templates/${id}`);
  },

  // Get template usage statistics
  getUsageStats: async (): Promise<TemplateUsage[]> => {
    const response = await axios.get(
      `${API_BASE_URL}/admin/policy-templates/usage`
    );
    return response.data;
  },
};

// ===== Tenant Policy Binding API =====

const tenantPolicyBindingAPI = {
  // List all bindings (across all tenants)
  listAll: async (): Promise<TenantPolicyBinding[]> => {
    const response = await axios.get(`${API_BASE_URL}/admin/policy-bindings`);
    return response.data;
  },

  // List tenant bindings
  list: async (tenantId: string): Promise<TenantPolicyBinding[]> => {
    const response = await axios.get(
      `${API_BASE_URL}/admin/tenants/${tenantId}/policy-bindings`
    );
    return response.data;
  },

  // Create binding
  create: async (
    tenantId: string,
    data: CreateBindingRequest
  ): Promise<TenantPolicyBinding> => {
    const response = await axios.post(
      `${API_BASE_URL}/admin/tenants/${tenantId}/policy-bindings`,
      data
    );
    return response.data;
  },

  // Update binding
  update: async (
    bindingId: string,
    data: UpdateBindingRequest
  ): Promise<TenantPolicyBinding> => {
    const response = await axios.put(
      `${API_BASE_URL}/admin/policy-bindings/${bindingId}`,
      data
    );
    return response.data;
  },

  // Delete binding
  delete: async (bindingId: string): Promise<void> => {
    await axios.delete(`${API_BASE_URL}/admin/policy-bindings/${bindingId}`);
  },

  // Generate policy from binding
  generatePolicy: async (bindingId: string): Promise<any> => {
    const response = await axios.post(
      `${API_BASE_URL}/admin/policy-bindings/${bindingId}/generate`
    );
    return response.data;
  },

  // Auto-assign tier policies
  autoAssignPolicies: async (
    tenantId: string,
    data: AutoAssignRequest
  ): Promise<any> => {
    const response = await axios.post(
      `${API_BASE_URL}/admin/tenants/${tenantId}/auto-assign-policies`,
      data
    );
    return response.data;
  },

  // Generate all tenant policies
  generateAllPolicies: async (tenantId: string): Promise<any> => {
    const response = await axios.post(
      `${API_BASE_URL}/admin/tenants/${tenantId}/generate-policies`
    );
    return response.data;
  },

  // Get generation statistics
  getGenerationStats: async (tenantId: string): Promise<GenerationStats> => {
    const response = await axios.get(
      `${API_BASE_URL}/admin/tenants/${tenantId}/generation-stats`
    );
    return response.data;
  },

  // Regenerate stale bindings
  regenerateStale: async (): Promise<any> => {
    const response = await axios.post(
      `${API_BASE_URL}/admin/policies/regenerate-stale`
    );
    return response.data;
  },
};

export { policyTemplateAPI, tenantPolicyBindingAPI };
