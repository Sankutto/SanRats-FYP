import api from "./api";

export const tenantService = {
  async createTenant(tenantData) {
    const response = await api.post("/tenants", tenantData);
    return response.data;
  },

  async listTenants() {
    const response = await api.get("/tenants");
    return response.data;
  },

  async getTenant(tenantId) {
    const response = await api.get(`/tenants/${tenantId}`);
    return response.data;
  },
};
