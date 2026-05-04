import api from "./api";

export const policyService = {
  // ===== Injection Policies =====
  async getPolicies(tenantId, processKey) {
    const params = new URLSearchParams();
    if (tenantId) params.append("tenantId", tenantId);
    if (processKey) params.append("processKey", processKey);
    const response = await api.get(`/api/policies?${params.toString()}`);
    return response.data;
  },

  async getPolicy(id) {
    const response = await api.get(`/api/policies/${id}`);
    return response.data;
  },

  async createPolicy(policyData) {
    const response = await api.post("/api/policies", policyData);
    return response.data;
  },

  async updatePolicy(id, policyData) {
    const response = await api.put(`/api/policies/${id}`, policyData);
    return response.data;
  },

  async deletePolicy(id) {
    const response = await api.delete(`/api/policies/${id}`);
    return response.data;
  },

  async deactivatePolicy(id) {
    const response = await api.post(`/api/policies/${id}/deactivate`);
    return response.data;
  },

  async submitPolicy(id) {
    const response = await api.post(`/api/policies/${id}/submit`);
    return response.data;
  },

  async approvePolicy(id) {
    const response = await api.post(`/api/policies/${id}/approve`);
    return response.data;
  },

  async activatePolicy(id) {
    const response = await api.post(`/api/policies/${id}/activate`);
    return response.data;
  },

  async retirePolicy(id) {
    const response = await api.post(`/api/policies/${id}/retire`);
    return response.data;
  },

  async getPolicyVersions(id) {
    const response = await api.get(`/api/policies/${id}/versions`);
    return response.data;
  },

  async rollbackPolicy(id, targetVersion) {
    const response = await api.post(
      `/api/policies/${id}/rollback?targetVersion=${encodeURIComponent(
        targetVersion
      )}`
    );
    return response.data;
  },

  async getPolicyAuditLogs({ tenantId, policyId, from, to } = {}) {
    const params = new URLSearchParams();
    if (tenantId) params.append("tenantId", tenantId);
    if (policyId) params.append("policyId", policyId);
    if (from) params.append("from", from);
    if (to) params.append("to", to);
    const query = params.toString();
    const response = await api.get(
      `/api/policies/audit-logs${query ? `?${query}` : ""}`
    );
    return response.data;
  },

  // ===== Service Registry =====
  async getServices(activeOnly = false) {
    const params = activeOnly ? "?active=true" : "";
    const response = await api.get(`/api/services${params}`);
    return response.data;
  },

  async getService(id) {
    const response = await api.get(`/api/services/${id}`);
    return response.data;
  },

  async getServiceByKey(serviceKey) {
    const response = await api.get(`/api/services/key/${serviceKey}`);
    return response.data;
  },

  async createService(serviceData) {
    const response = await api.post("/api/services", serviceData);
    return response.data;
  },

  async updateService(id, serviceData) {
    const response = await api.put(`/api/services/${id}`, serviceData);
    return response.data;
  },

  async deleteService(id) {
    const response = await api.delete(`/api/services/${id}`);
    return response.data;
  },

  // ===== Injection Executions (Audit) =====
  async getExecutions(processInstanceId, tenantId, status) {
    const params = new URLSearchParams();
    if (processInstanceId)
      params.append("processInstanceId", processInstanceId);
    if (tenantId) params.append("tenantId", tenantId);
    if (status) params.append("status", status);
    const response = await api.get(`/api/injections?${params.toString()}`);
    return response.data;
  },

  // ===== Tenant / Process / Activity discovery =====
  async getTenants() {
    const response = await api.get("/tenants");
    return response.data;
  },

  async getAllProcesses() {
    const response = await api.get("/api/processes");
    return response.data;
  },

  async getProcessActivities(processKey) {
    const response = await api.get(
      `/api/processes/${encodeURIComponent(processKey)}/activities`
    );
    return response.data;
  },

  async validatePolicies(tenantId, processKey) {
    const response = await api.get(
      `/api/policies/validate?tenantId=${encodeURIComponent(tenantId)}&processKey=${encodeURIComponent(processKey)}`
    );
    return response.data;
  },
};
