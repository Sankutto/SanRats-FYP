import axios, { AxiosInstance, AxiosRequestConfig } from 'axios';
import type {
  AuthResponse,
  LoginCredentials,
  Employee,
  CreateEmployeeInput,
  UpdateEmployeeInput,
  LeaveRequest,
  CreateLeaveRequestInput,
  AttendanceRecord,
  CheckInInput,
  CheckOutInput,
  PayrollRecord,
  ApiResponse,
  PaginatedResponse,
  TenantId,
} from '@sanrats/types';
import { storage } from '@sanrats/utils';
import { API_CONFIG, GATEWAY_CONFIG, USE_MOCK_API } from './config';
import {
  MOCK_USERS,
  MOCK_EMPLOYEES,
  MOCK_LEAVE_REQUESTS,
  MOCK_ATTENDANCE,
  MOCK_PAYROLL,
  generateMockAuthResponse,
  delay,
} from './mockData';

// Create axios instance
const apiClient: AxiosInstance = axios.create({
  baseURL: GATEWAY_CONFIG.enabled ? GATEWAY_CONFIG.url : API_CONFIG.baseURL,
  timeout: API_CONFIG.timeout,
  headers: API_CONFIG.headers,
});

// Current widget context for API calls (set by WidgetSlot when rendering)
let currentWidgetContext: { customizationId?: string; apiVersion?: string } = {};

// Function to set widget context (called by WidgetSlot before widget renders)
export const setWidgetContext = (context: { customizationId?: string; apiVersion?: string }) => {
  currentWidgetContext = context;
};

// Function to clear widget context (called after widget API calls complete)
export const clearWidgetContext = () => {
  currentWidgetContext = {};
};

// Request interceptor
apiClient.interceptors.request.use(
  (config) => {
    // Add authentication token
    const tokens = storage.get<any>('tokens');
    if (tokens?.accessToken) {
      config.headers.Authorization = `Bearer ${tokens.accessToken}`;
    }

    // Add tenant ID (PEERISI CONTRACT: Required header)
    const tenantId = storage.get<TenantId>('currentTenantId');
    if (tenantId) {
      config.headers['X-Tenant-ID'] = tenantId;
    }

    // Add customization ID from widget context (PEERISI CONTRACT: Widget-specific header)
    if (currentWidgetContext.customizationId) {
      config.headers['X-Customization-ID'] = currentWidgetContext.customizationId;
    }

    // Add API version (PEERISI CONTRACT: Defaults to '1.0.0')
    config.headers['X-API-Version'] = currentWidgetContext.apiVersion || '1.0.0';

    return config;
  },
  (error) => Promise.reject(error)
);

// Response interceptor
apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;

    // Handle 401 - Token expired
    if (error.response?.status === 401 && !originalRequest._retry) {
      originalRequest._retry = true;

      try {
        const tokens = storage.get<any>('tokens');
        if (tokens?.refreshToken) {
          const response = await authService.refreshToken(tokens.refreshToken);
          storage.set('tokens', response.tokens);
          originalRequest.headers.Authorization = `Bearer ${response.tokens.accessToken}`;
          return apiClient(originalRequest);
        }
      } catch (refreshError) {
        // Refresh failed, logout user
        storage.remove('user');
        storage.remove('tokens');
        window.location.href = '/login';
        return Promise.reject(refreshError);
      }
    }

    // PEERISI CONTRACT: Handle 403 - Customization Not Authorized
    if (error.response?.status === 403) {
      const errorData = error.response?.data;
      const errorCode = errorData?.error?.code || errorData?.code;

      if (errorCode === 'CUSTOMIZATION_NOT_AUTHORIZED') {
        console.warn('[API] Customization not authorized:', errorData);

        // Dispatch custom event for UI to show upgrade modal
        const event = new CustomEvent('customization-unauthorized', {
          detail: {
            customizationId: originalRequest.headers['X-Customization-ID'],
            tenantId: originalRequest.headers['X-Tenant-ID'],
            message: errorData?.error?.message || 'This customization is not available for your plan.',
            requiredPlan: errorData?.error?.details?.requiredPlan,
          },
        });
        window.dispatchEvent(event);

        // Return a structured error for component handling
        return Promise.reject({
          isCustomizationError: true,
          code: 'CUSTOMIZATION_NOT_AUTHORIZED',
          message: errorData?.error?.message || 'Customization not authorized',
          details: errorData?.error?.details,
        });
      }

      // Generic 403 - Forbidden
      console.warn('[API] Access forbidden:', errorData);
    }

    return Promise.reject(error);
  }
);

// ============================================================================
// Authentication Service
// ============================================================================
export const authService = {
  login: async (credentials: LoginCredentials): Promise<AuthResponse> => {
    if (USE_MOCK_API) {
      await delay(800);
      const tenantId = credentials.tenantId || 'tenant-a';
      return generateMockAuthResponse(tenantId);
    }

    const response = await apiClient.post<ApiResponse<AuthResponse>>('/auth/login', credentials);
    return response.data.data;
  },

  refreshToken: async (refreshToken: string): Promise<AuthResponse> => {
    if (USE_MOCK_API) {
      await delay(300);
      const tenantId = storage.get<TenantId>('currentTenantId') || 'tenant-a';
      return generateMockAuthResponse(tenantId);
    }

    const response = await apiClient.post<ApiResponse<AuthResponse>>('/auth/refresh', {
      refreshToken,
    });
    return response.data.data;
  },

  logout: async (): Promise<void> => {
    if (USE_MOCK_API) {
      await delay(200);
      return;
    }

    await apiClient.post('/auth/logout');
  },
};

// ============================================================================
// Employee Service
// ============================================================================
export const employeeService = {
  getAll: async (): Promise<Employee[]> => {
    if (USE_MOCK_API) {
      await delay(600);
      const tenantId = storage.get<TenantId>('currentTenantId');
      return MOCK_EMPLOYEES.filter((emp) => emp.tenantId === tenantId);
    }

    const response = await apiClient.get<ApiResponse<Employee[]>>('/employees');
    return response.data.data;
  },

  getById: async (id: string): Promise<Employee> => {
    if (USE_MOCK_API) {
      await delay(400);
      const employee = MOCK_EMPLOYEES.find((emp) => emp.id === id);
      if (!employee) {
        throw new Error('Employee not found');
      }
      return employee;
    }

    const response = await apiClient.get<ApiResponse<Employee>>(`/employees/${id}`);
    return response.data.data;
  },

  create: async (data: CreateEmployeeInput): Promise<Employee> => {
    if (USE_MOCK_API) {
      await delay(800);
      const tenantId = storage.get<TenantId>('currentTenantId') || 'tenant-a';
      const newEmployee: Employee = {
        id: `emp-${Date.now()}`,
        ...data,
        employeeId: `EMP${Math.floor(Math.random() * 1000)
          .toString()
          .padStart(3, '0')}`,
        status: 'active',
        tenantId,
        avatar: `https://api.dicebear.com/7.x/avataaars/svg?seed=${data.firstName}`,
      };
      MOCK_EMPLOYEES.push(newEmployee);
      return newEmployee;
    }

    const response = await apiClient.post<ApiResponse<Employee>>('/employees', data);
    return response.data.data;
  },

  update: async (id: string, data: UpdateEmployeeInput): Promise<Employee> => {
    if (USE_MOCK_API) {
      await delay(600);
      const index = MOCK_EMPLOYEES.findIndex((emp) => emp.id === id);
      if (index === -1) {
        throw new Error('Employee not found');
      }
      MOCK_EMPLOYEES[index] = { ...MOCK_EMPLOYEES[index], ...data };
      return MOCK_EMPLOYEES[index];
    }

    const response = await apiClient.put<ApiResponse<Employee>>(`/employees/${id}`, data);
    return response.data.data;
  },

  delete: async (id: string): Promise<void> => {
    if (USE_MOCK_API) {
      await delay(500);
      const index = MOCK_EMPLOYEES.findIndex((emp) => emp.id === id);
      if (index !== -1) {
        MOCK_EMPLOYEES.splice(index, 1);
      }
      return;
    }

    await apiClient.delete(`/employees/${id}`);
  },
};

// ============================================================================
// Leave Service
// ============================================================================
export const leaveService = {
  getAll: async (): Promise<LeaveRequest[]> => {
    if (USE_MOCK_API) {
      await delay(500);
      const tenantId = storage.get<TenantId>('currentTenantId');
      return MOCK_LEAVE_REQUESTS.filter((leave) => leave.tenantId === tenantId);
    }

    const response = await apiClient.get<ApiResponse<LeaveRequest[]>>('/leave');
    return response.data.data;
  },

  getById: async (id: string): Promise<LeaveRequest> => {
    if (USE_MOCK_API) {
      await delay(400);
      const leave = MOCK_LEAVE_REQUESTS.find((l) => l.id === id);
      if (!leave) {
        throw new Error('Leave request not found');
      }
      return leave;
    }

    const response = await apiClient.get<ApiResponse<LeaveRequest>>(`/leave/${id}`);
    return response.data.data;
  },

  create: async (data: CreateLeaveRequestInput): Promise<LeaveRequest> => {
    if (USE_MOCK_API) {
      await delay(700);
      const tenantId = storage.get<TenantId>('currentTenantId') || 'tenant-a';
      const user = storage.get<any>('user');

      const startDate = new Date(data.startDate);
      const endDate = new Date(data.endDate);
      const days = Math.ceil((endDate.getTime() - startDate.getTime()) / (1000 * 60 * 60 * 24)) + 1;

      const newLeave: LeaveRequest = {
        id: `leave-${Date.now()}`,
        employeeId: user?.id || 'emp-1',
        employeeName: user ? `${user.firstName} ${user.lastName}` : 'Current User',
        ...data,
        days,
        status: 'pending',
        createdAt: new Date().toISOString(),
        tenantId,
        projectApprovalRequired: tenantId === 'tenant-a',
      };
      MOCK_LEAVE_REQUESTS.push(newLeave);
      return newLeave;
    }

    const response = await apiClient.post<ApiResponse<LeaveRequest>>('/leave', data);
    return response.data.data;
  },

  approve: async (id: string): Promise<LeaveRequest> => {
    if (USE_MOCK_API) {
      await delay(500);
      const leave = MOCK_LEAVE_REQUESTS.find((l) => l.id === id);
      if (leave) {
        leave.status = 'approved';
        leave.approvedAt = new Date().toISOString();
        return leave;
      }
      throw new Error('Leave request not found');
    }

    const response = await apiClient.post<ApiResponse<LeaveRequest>>(`/leave/${id}/approve`);
    return response.data.data;
  },

  reject: async (id: string, reason: string): Promise<LeaveRequest> => {
    if (USE_MOCK_API) {
      await delay(500);
      const leave = MOCK_LEAVE_REQUESTS.find((l) => l.id === id);
      if (leave) {
        leave.status = 'rejected';
        leave.rejectionReason = reason;
        return leave;
      }
      throw new Error('Leave request not found');
    }

    const response = await apiClient.post<ApiResponse<LeaveRequest>>(`/leave/${id}/reject`, {
      reason,
    });
    return response.data.data;
  },
};

// ============================================================================
// Attendance Service
// ============================================================================
export const attendanceService = {
  getAll: async (startDate?: string, endDate?: string): Promise<AttendanceRecord[]> => {
    if (USE_MOCK_API) {
      await delay(500);
      const tenantId = storage.get<TenantId>('currentTenantId');
      return MOCK_ATTENDANCE.filter((att) => att.tenantId === tenantId);
    }

    const params = new URLSearchParams();
    if (startDate) params.append('startDate', startDate);
    if (endDate) params.append('endDate', endDate);

    const response = await apiClient.get<ApiResponse<AttendanceRecord[]>>(
      `/attendance?${params.toString()}`
    );
    return response.data.data;
  },

  checkIn: async (data: CheckInInput): Promise<AttendanceRecord> => {
    if (USE_MOCK_API) {
      await delay(600);
      const tenantId = storage.get<TenantId>('currentTenantId') || 'tenant-a';
      const user = storage.get<any>('user');

      const now = new Date();
      const checkInTime = now.toTimeString().slice(0, 5);

      const record: AttendanceRecord = {
        id: `att-${Date.now()}`,
        employeeId: user?.id || 'emp-1',
        employeeName: user ? `${user.firstName} ${user.lastName}` : 'Current User',
        date: now.toISOString().split('T')[0],
        checkIn: checkInTime,
        status: 'present',
        tenantId,
        location: data.location,
        notes: data.notes,
      };
      MOCK_ATTENDANCE.push(record);
      return record;
    }

    const response = await apiClient.post<ApiResponse<AttendanceRecord>>('/attendance/check-in', data);
    return response.data.data;
  },

  checkOut: async (id: string, data: CheckOutInput): Promise<AttendanceRecord> => {
    if (USE_MOCK_API) {
      await delay(600);
      const record = MOCK_ATTENDANCE.find((att) => att.id === id);
      if (record) {
        const now = new Date();
        record.checkOut = now.toTimeString().slice(0, 5);

        if (record.checkIn) {
          const [inHours, inMinutes] = record.checkIn.split(':').map(Number);
          const [outHours, outMinutes] = record.checkOut.split(':').map(Number);
          record.hoursWorked = (outHours * 60 + outMinutes - (inHours * 60 + inMinutes)) / 60;
        }

        record.notes = data.notes;
        return record;
      }
      throw new Error('Attendance record not found');
    }

    const response = await apiClient.post<ApiResponse<AttendanceRecord>>(
      `/attendance/${id}/check-out`,
      data
    );
    return response.data.data;
  },
};

// ============================================================================
// Payroll Service
// ============================================================================
export const payrollService = {
  getAll: async (period?: string): Promise<PayrollRecord[]> => {
    if (USE_MOCK_API) {
      await delay(600);
      const tenantId = storage.get<TenantId>('currentTenantId');
      let records = MOCK_PAYROLL.filter((pay) => pay.tenantId === tenantId);

      if (period) {
        records = records.filter((pay) => pay.period === period);
      }

      return records;
    }

    const params = period ? `?period=${period}` : '';
    const response = await apiClient.get<ApiResponse<PayrollRecord[]>>(`/payroll${params}`);
    return response.data.data;
  },

  getById: async (id: string): Promise<PayrollRecord> => {
    if (USE_MOCK_API) {
      await delay(400);
      const payroll = MOCK_PAYROLL.find((pay) => pay.id === id);
      if (!payroll) {
        throw new Error('Payroll record not found');
      }
      return payroll;
    }

    const response = await apiClient.get<ApiResponse<PayrollRecord>>(`/payroll/${id}`);
    return response.data.data;
  },

  process: async (employeeId: string, period: string): Promise<PayrollRecord> => {
    if (USE_MOCK_API) {
      await delay(1000);
      const employee = MOCK_EMPLOYEES.find((emp) => emp.id === employeeId);
      if (!employee || !employee.salary) {
        throw new Error('Employee not found or salary not set');
      }

      const monthlySalary = employee.salary / 12;
      const record: PayrollRecord = {
        id: `pay-${Date.now()}`,
        employeeId,
        employeeName: `${employee.firstName} ${employee.lastName}`,
        period,
        basicSalary: monthlySalary,
        allowances: [],
        deductions: [
          { name: 'Tax', amount: monthlySalary * 0.2 },
          { name: 'Insurance', amount: 300 },
        ],
        grossPay: monthlySalary,
        netPay: monthlySalary * 0.8 - 300,
        status: 'draft',
        tenantId: employee.tenantId,
      };

      MOCK_PAYROLL.push(record);
      return record;
    }

    const response = await apiClient.post<ApiResponse<PayrollRecord>>('/payroll/process', {
      employeeId,
      period,
    });
    return response.data.data;
  },
};
