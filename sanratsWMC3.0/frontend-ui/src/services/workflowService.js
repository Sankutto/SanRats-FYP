import api from "./api";

export const workflowService = {
  async deployProcess(tenantId, deploymentData) {
    const response = await api.post(
      `/api/tenants/${tenantId}/deploy`,
      deploymentData
    );
    return response.data;
  },

  // Upload BPMN file to custom engine
  async uploadBpmnFile(file, tenantId, deployedBy) {
    const formData = new FormData();
    formData.append("file", file);

    const response = await api.post(
      `/api/bpmn/deploy?tenantId=${tenantId || "*"}&deployedBy=${
        deployedBy || "user"
      }`,
      formData,
      {
        headers: {
          "Content-Type": "multipart/form-data",
        },
      }
    );
    return response.data;
  },

  // Upload BPMN XML string to custom engine
  async uploadBpmnXml(bpmnXml, tenantId, deployedBy) {
    const response = await api.post(
      `/api/bpmn/deploy/xml?tenantId=${tenantId || "*"}&deployedBy=${
        deployedBy || "user"
      }`,
      bpmnXml,
      {
        headers: {
          "Content-Type": "application/xml",
        },
      }
    );
    return response.data;
  },

  async listProcesses(tenantId) {
    const response = await api.get(`/api/tenants/${tenantId}/processes`);
    return response.data;
  },

  async startProcess(tenantId, startData) {
    const response = await api.post(
      `/api/tenants/${tenantId}/process/start`,
      startData
    );
    return response.data;
  },

  async getTasks(tenantId) {
    const response = await api.get(`/api/tenants/${tenantId}/tasks`);
    return response.data;
  },

  async completeTask(tenantId, taskId, variables = {}) {
    const response = await api.post(
      `/api/tenants/${tenantId}/tasks/${taskId}/complete`,
      variables
    );
    return response.data;
  },

  async getProcessInstances(tenantId, status = null) {
    const url = status
      ? `/api/tenants/${tenantId}/instances?status=${status}`
      : `/api/tenants/${tenantId}/instances`;
    const response = await api.get(url);
    return response.data;
  },

  async getProcessInstanceDetails(tenantId, instanceId) {
    const response = await api.get(
      `/api/tenants/${tenantId}/instances/${instanceId}`
    );
    return response.data;
  },
};
