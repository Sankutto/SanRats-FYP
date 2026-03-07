import axios from "axios";

const RATS_AUTH_BASE_URL =
  import.meta.env.VITE_RATS_AUTH_BASE_URL || "http://localhost:8085";

export const authService = {
  async login(username, password) {
    const response = await axios.post(`${RATS_AUTH_BASE_URL}/api/v1/auth/login`, {
      username,
      password,
    });
    const data = response.data?.data;
    const token = data?.accessToken;
    const tenantId = data?.tenant?.tenantId;
    const role = data?.user?.role;
    const email = data?.user?.email;
    const permissions = data?.user?.permissions || [];
    const tenantName = data?.tenant?.tenantName;
    const customizationKey = data?.customizationKey || data?.tenant?.customizationKey;

    // Store auth data
    localStorage.setItem("token", token);
    localStorage.setItem("username", data?.user?.username || username);
    localStorage.setItem("tenantId", tenantId);
    localStorage.setItem("role", role);
    if (email) localStorage.setItem("email", email);
    if (tenantName) localStorage.setItem("tenantName", tenantName);
    if (customizationKey) localStorage.setItem("customizationKey", customizationKey);
    localStorage.setItem("permissions", JSON.stringify(permissions));

    return {
      token,
      username: data?.user?.username || username,
      tenantId,
      role,
      email,
      permissions,
      tenantName,
      customizationKey,
      raw: response.data,
    };
  },

  logout() {
    localStorage.removeItem("token");
    localStorage.removeItem("username");
    localStorage.removeItem("tenantId");
    localStorage.removeItem("role");
    localStorage.removeItem("email");
    localStorage.removeItem("tenantName");
    localStorage.removeItem("customizationKey");
    localStorage.removeItem("permissions");
  },

  isAuthenticated() {
    return !!localStorage.getItem("token");
  },

  getUser() {
    return {
      username: localStorage.getItem("username"),
      tenantId: localStorage.getItem("tenantId"),
      role: localStorage.getItem("role"),
      email: localStorage.getItem("email"),
      tenantName: localStorage.getItem("tenantName"),
      customizationKey: localStorage.getItem("customizationKey"),
      permissions: JSON.parse(localStorage.getItem("permissions") || "[]"),
    };
  },

  hasRole(requiredRole) {
    const role = localStorage.getItem("role");
    return role === requiredRole;
  },
};
