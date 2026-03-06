import api from "./api";

export const authService = {
  async login(username, password) {
    const response = await api.post("/api/auth/login", {
      username,
      password,
    });
    const { token, tenantId, role } = response.data;

    // Store auth data
    localStorage.setItem("token", token);
    localStorage.setItem("username", username);
    localStorage.setItem("tenantId", tenantId);
    localStorage.setItem("role", role);

    return response.data;
  },

  logout() {
    localStorage.removeItem("token");
    localStorage.removeItem("username");
    localStorage.removeItem("tenantId");
    localStorage.removeItem("role");
  },

  isAuthenticated() {
    return !!localStorage.getItem("token");
  },

  getUser() {
    return {
      username: localStorage.getItem("username"),
      tenantId: localStorage.getItem("tenantId"),
      role: localStorage.getItem("role"),
    };
  },

  hasRole(requiredRole) {
    const role = localStorage.getItem("role");
    return role === requiredRole;
  },
};
