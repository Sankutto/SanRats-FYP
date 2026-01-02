// API Configuration
// Toggle this flag to switch between mock and real API
// API Configuration
// Toggle this flag to switch between mock and real API
// Priority: localStorage > constants
export const USE_MOCK_API = localStorage.getItem('USE_MOCK_API') === 'false' ? false : true;

export const API_CONFIG = {
  baseURL: 'http://localhost:8080/api/v1',
  timeout: 10000,
  headers: {
    'Content-Type': 'application/json',
  },
};

export const GATEWAY_CONFIG = {
  enabled: true,
  url: 'http://localhost:8080/api/v1/proxy',
};
