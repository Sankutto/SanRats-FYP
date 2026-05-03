import axios from "axios";

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || "http://localhost:8080";

export interface BindingRecord {
  id: number;
  tenant_id: string;
  customization_id: string;
  expected_version: string;
  binding_source: string;
  is_active: boolean;
  expires_at?: string;
  last_verified: string;
  created_at: string;
  updated_at: string;
}

class BindingAPI {
  async listBindings(tenantId?: string): Promise<BindingRecord[]> {
    const params = tenantId ? { tenant_id: tenantId } : {};
    const response = await axios.get(
      `${API_BASE_URL}/admin/api/v1/bindings`,
      { params }
    );
    return response.data;
  }

  async createBinding(tenantId: string, customizationId: string): Promise<void> {
    await axios.post(`${API_BASE_URL}/api/cache/refresh`, {
      action: "CREATE",
      tenantId,
      customizationId,
      extensionPointKey: "default",
      isActive: true,
      source: "manual",
    });
  }

  async deactivateBinding(tenantId: string, customizationId: string): Promise<void> {
    await axios.post(`${API_BASE_URL}/api/cache/refresh`, {
      action: "DELETE",
      tenantId,
      customizationId,
    });
  }

  async reactivateBinding(tenantId: string, customizationId: string): Promise<void> {
    await axios.post(`${API_BASE_URL}/api/cache/refresh`, {
      action: "UPDATE",
      tenantId,
      customizationId,
      isActive: true,
    });
  }
}

export default new BindingAPI();
