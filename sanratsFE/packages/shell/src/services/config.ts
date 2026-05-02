// API Configuration
// Toggle this flag to switch between mock and real API
// Priority: localStorage > constants
export const USE_MOCK_API = localStorage.getItem('USE_MOCK_API') === 'false' ? false : true;

// Per-service mock overrides (for partial integration)
// Leave service is connected to real backend; others stay mock until BE fixes are in
export const USE_REAL_LEAVE_API = localStorage.getItem('USE_REAL_LEAVE_API') !== 'false';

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

// Direct backend service URLs (used when gateway proxy routes are not configured)
export const BACKEND_SERVICES = {
  leave: 'http://localhost:8082',
  employee: 'http://localhost:8081',
  attendance: 'http://localhost:8083',
  payroll: 'http://localhost:8084',
};

// Tenant ID mapping: FE tenant IDs -> BE schema names
export const TENANT_ID_MAP: Record<string, string> = {
  'tenant-a': 'tenant_001',
  'tenant-b': 'tenant_002',
  'tenant-c': 'tenant_003',
};

// Resolve FE tenant ID to BE tenant ID
export const resolveBackendTenantId = (feTenantId: string): string => {
  return TENANT_ID_MAP[feTenantId] || feTenantId;
};
