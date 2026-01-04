import axios from "axios";

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || "http://localhost:8080";

export interface Customization {
  id?: number;
  customization_id: string;
  tenant_id: string;
  name: string;
  description: string;
  type: string;
  status: "Pending" | "Approved" | "Rejected" | "Disabled";
  config: Record<string, any>;
  version: string;
  created_at?: string;
  updated_at?: string;
  approved_at?: string;
  approved_by?: string;
}

export interface CreateCustomizationRequest {
  customization_id: string;
  tenant_id: string;
  name: string;
  description: string;
  type: string;
  status?: string;
  config: Record<string, any>;
  version?: string;
}

export interface UpdateCustomizationRequest {
  name?: string;
  description?: string;
  type?: string;
  status?: string;
  config?: Record<string, any>;
  version?: string;
}

class CustomizationAPI {
  // Get all customizations
  async getAllCustomizations(): Promise<Customization[]> {
    const response = await axios.get(
      `${API_BASE_URL}/admin/api/v1/customizations`
    );
    return response.data;
  }

  // Get customizations by tenant
  async getCustomizationsByTenant(tenantId: string): Promise<Customization[]> {
    const response = await axios.get(
      `${API_BASE_URL}/admin/api/v1/customizations/tenant/${tenantId}`
    );
    return response.data;
  }

  // Get single customization
  async getCustomization(customizationId: string): Promise<Customization> {
    const response = await axios.get(
      `${API_BASE_URL}/admin/api/v1/customizations/${customizationId}`
    );
    return response.data;
  }

  // Create customization
  async createCustomization(
    data: CreateCustomizationRequest
  ): Promise<Customization> {
    const response = await axios.post(
      `${API_BASE_URL}/admin/api/v1/customizations`,
      data
    );
    return response.data;
  }

  // Update customization
  async updateCustomization(
    customizationId: string,
    data: UpdateCustomizationRequest
  ): Promise<Customization> {
    const response = await axios.patch(
      `${API_BASE_URL}/admin/api/v1/customizations/${customizationId}`,
      data
    );
    return response.data;
  }

  // Delete customization
  async deleteCustomization(customizationId: string): Promise<void> {
    await axios.delete(
      `${API_BASE_URL}/admin/api/v1/customizations/${customizationId}`
    );
  }

  // Approve customization
  async approveCustomization(customizationId: string): Promise<Customization> {
    return this.updateCustomization(customizationId, { status: "Approved" });
  }

  // Reject customization
  async rejectCustomization(customizationId: string): Promise<Customization> {
    return this.updateCustomization(customizationId, { status: "Rejected" });
  }

  // Disable customization
  async disableCustomization(customizationId: string): Promise<Customization> {
    return this.updateCustomization(customizationId, { status: "Disabled" });
  }

  // Enable customization (set to Approved)
  async enableCustomization(customizationId: string): Promise<Customization> {
    return this.updateCustomization(customizationId, { status: "Approved" });
  }
}

export default new CustomizationAPI();
