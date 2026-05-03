import axios, { AxiosInstance, AxiosRequestConfig } from 'axios';
import type {
  AuthResponse,
  LoginCredentials,
  Employee,
  CreateEmployeeInput,
  UpdateEmployeeInput,
  LeaveRequest,
  CreateLeaveRequestInput,
  LeaveBalance,
  LeaveApprovalRequest,
  LeaveApprovalResponse,
  LeaveEligibilityResponse,
  AttendanceRecord,
  CheckInInput,
  CheckOutInput,
  PayrollRecord,
  ApiResponse,
  PaginatedResponse,
  TenantId,
} from '@sanrats/types';
import { storage } from '@sanrats/utils';
import { API_CONFIG, GATEWAY_CONFIG, USE_MOCK_API, USE_REAL_LEAVE_API, BACKEND_SERVICES, resolveBackendTenantId } from './config';
import {
  MOCK_USERS,
  MOCK_EMPLOYEES,
  MOCK_LEAVE_REQUESTS,
  MOCK_LEAVE_BALANCES,
  MOCK_ATTENDANCE,
  MOCK_PAYROLL,
  generateMockAuthResponse,
  delay,
  persistEmployees,
  persistLeaveRequests,
  persistAttendance,
  persistPayroll,
} from './mockData';
import { performanceMonitor } from '../utils/performanceMonitoring';

// Create axios instance
export const apiClient: AxiosInstance = axios.create({
  baseURL: GATEWAY_CONFIG.enabled ? GATEWAY_CONFIG.url : API_CONFIG.baseURL,
  timeout: API_CONFIG.timeout,
  headers: API_CONFIG.headers,
});

// Direct leave service client (bypasses gateway proxy which has no routes configured)
const leaveApiClient: AxiosInstance = axios.create({
  baseURL: `${BACKEND_SERVICES.leave}/api`,
  timeout: API_CONFIG.timeout,
  headers: API_CONFIG.headers,
});

// Leave client interceptor - maps FE tenant IDs to BE schema names
leaveApiClient.interceptors.request.use((config) => {
  const feTenantId = storage.get<TenantId>('currentTenantId');
  if (feTenantId) {
    config.headers['X-Tenant-ID'] = resolveBackendTenantId(feTenantId);
  }
  config.headers['X-API-Version'] = '1.0.0';
  return config;
});

// Request interceptor
apiClient.interceptors.request.use(
  (config) => {
    // Track request start time for performance monitoring
    (config as any).metadata = { startTime: performance.now() };

    // Add authentication token
    const tokens = storage.get<any>('tokens');
    if (tokens?.accessToken) {
      config.headers.Authorization = `Bearer ${tokens.accessToken}`;
    }

    // Add tenant ID
    const tenantId = storage.get<TenantId>('currentTenantId');
    if (tenantId) {
      config.headers['X-Tenant-ID'] = tenantId;
    }

    // Add customization ID (if provided in request or stored globally)
    const customizationId = config.headers['X-Customization-ID'] || storage.get<string>('currentCustomizationId');
    if (customizationId) {
      config.headers['X-Customization-ID'] = customizationId;
    }

    // Add API version (default to '1.0.0' per middleware contract)
    config.headers['X-API-Version'] = config.headers['X-API-Version'] || '1.0.0';

    return config;
  },
  (error) => Promise.reject(error)
);

// Response interceptor
apiClient.interceptors.response.use(
  (response) => {
    // Track successful API call for performance metrics
    const config = response.config as any;
    if (config.metadata?.startTime) {
      const duration = performance.now() - config.metadata.startTime;
      performanceMonitor.trackApiCall(
        config.url || '',
        config.method?.toUpperCase() || 'GET',
        duration,
        response.status,
        {
          tenantId: config.headers?.['X-Tenant-ID'],
          customizationId: config.headers?.['X-Customization-ID'],
          apiVersion: config.headers?.['X-API-Version'],
        }
      );
    }
    return response;
  },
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

    // Handle 403 - Forbidden (including CUSTOMIZATION_NOT_AUTHORIZED)
    if (error.response?.status === 403) {
      const errorCode = error.response?.data?.code;
      const errorMessage = error.response?.data?.message || 'Access denied';

      if (errorCode === 'CUSTOMIZATION_NOT_AUTHORIZED') {
        // Dispatch event to trigger upgrade modal
        window.dispatchEvent(new CustomEvent('customization-not-authorized', {
          detail: {
            customizationId: originalRequest.headers?.['X-Customization-ID'],
            tenantId: originalRequest.headers?.['X-Tenant-ID'],
            message: errorMessage,
          }
        }));
        console.warn('[API] Customization not authorized:', errorMessage);
      } else {
        console.error('[API] 403 Forbidden:', errorMessage);
      }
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
      persistEmployees();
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
      persistEmployees();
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
        persistEmployees();
      }
      return;
    }

    await apiClient.delete(`/employees/${id}`);
  },
};

// ============================================================================
// Leave Service - aligned with backend LeaveController at /api/leaves
// Uses real backend when USE_REAL_LEAVE_API is true, falls back to mock
// ============================================================================
export const leaveService = {
  // GET /api/leaves - List all leave requests
  getAll: async (): Promise<LeaveRequest[]> => {
    if (USE_REAL_LEAVE_API) {
      try {
        const response = await leaveApiClient.get<LeaveRequest[]>('/leaves');
        console.log('[Leave API] Real data from backend:', response.data.length, 'records');
        return response.data;
      } catch (error) {
        console.warn('[Leave API] Backend unavailable, falling back to mock:', error);
      }
    }

    await delay(500);
    const tenantId = storage.get<TenantId>('currentTenantId');
    return MOCK_LEAVE_REQUESTS.filter((leave) => leave.tenantId === tenantId);
  },

  // GET /api/leaves/{id}
  getById: async (id: number): Promise<LeaveRequest> => {
    if (USE_REAL_LEAVE_API) {
      try {
        const response = await leaveApiClient.get<LeaveRequest>(`/leaves/${id}`);
        return response.data;
      } catch (error) {
        console.warn('[Leave API] Backend unavailable, falling back to mock');
      }
    }

    await delay(400);
    const leave = MOCK_LEAVE_REQUESTS.find((l) => l.id === id);
    if (!leave) throw new Error('Leave request not found');
    return leave;
  },

  // GET /api/leaves/employee/{employeeId}
  getByEmployee: async (employeeId: number): Promise<LeaveRequest[]> => {
    if (USE_REAL_LEAVE_API) {
      try {
        const response = await leaveApiClient.get<LeaveRequest[]>(`/leaves/employee/${employeeId}`);
        return response.data;
      } catch (error) {
        console.warn('[Leave API] Backend unavailable, falling back to mock');
      }
    }

    await delay(500);
    return MOCK_LEAVE_REQUESTS.filter((l) => l.employeeId === employeeId);
  },

  // POST /api/leaves - Create a new leave request
  create: async (data: CreateLeaveRequestInput): Promise<LeaveRequest> => {
    if (USE_REAL_LEAVE_API) {
      try {
        const response = await leaveApiClient.post<LeaveRequest>('/leaves', data);
        console.log('[Leave API] Created leave via real backend');
        return response.data;
      } catch (error) {
        console.warn('[Leave API] Backend unavailable, falling back to mock');
      }
    }

    await delay(700);
    const tenantId = storage.get<TenantId>('currentTenantId') || 'tenant-a';
    const user = storage.get<any>('user');
    const startDate = new Date(data.startDate);
    const endDate = new Date(data.endDate);
    const daysCount = Math.ceil((endDate.getTime() - startDate.getTime()) / (1000 * 60 * 60 * 24)) + 1;
    const requiredApprovalLevels = tenantId === 'tenant-a' ? 2 : 1;

    const newLeave: LeaveRequest = {
      id: Date.now(),
      employeeId: data.employeeId,
      employeeName: user ? `${user.firstName} ${user.lastName}` : 'Current User',
      leaveType: data.leaveType,
      startDate: data.startDate,
      endDate: data.endDate,
      daysCount,
      reason: data.reason,
      status: 'PENDING',
      currentApprovalLevel: 0,
      requiredApprovalLevels,
      metadata: data.metadata,
      createdAt: new Date().toISOString(),
      tenantId,
    };
    MOCK_LEAVE_REQUESTS.push(newLeave);
    persistLeaveRequests();
    return newLeave;
  },

  // PUT /api/leaves/{id} - Update a pending leave request
  update: async (id: number, data: Partial<CreateLeaveRequestInput>): Promise<LeaveRequest> => {
    if (USE_REAL_LEAVE_API) {
      try {
        const response = await leaveApiClient.put<LeaveRequest>(`/leaves/${id}`, data);
        return response.data;
      } catch (error) {
        console.warn('[Leave API] Backend unavailable, falling back to mock');
      }
    }

    await delay(500);
    const leave = MOCK_LEAVE_REQUESTS.find((l) => l.id === id);
    if (!leave) throw new Error('Leave request not found');
    if (leave.status !== 'PENDING') throw new Error('Can only update PENDING leaves');
    Object.assign(leave, data);
    return leave;
  },

  // DELETE /api/leaves/{id}
  delete: async (id: number): Promise<void> => {
    if (USE_REAL_LEAVE_API) {
      try {
        await leaveApiClient.delete(`/leaves/${id}`);
        return;
      } catch (error) {
        console.warn('[Leave API] Backend unavailable, falling back to mock');
      }
    }

    await delay(500);
    const index = MOCK_LEAVE_REQUESTS.findIndex((l) => l.id === id);
    if (index !== -1) {
      MOCK_LEAVE_REQUESTS.splice(index, 1);
      persistLeaveRequests();
    }
  },

  // POST /api/leaves/approve - Process approval with full request body
  processApproval: async (request: LeaveApprovalRequest): Promise<LeaveApprovalResponse> => {
    if (USE_REAL_LEAVE_API) {
      try {
        const response = await leaveApiClient.post<LeaveApprovalResponse>('/leaves/approve', request);
        return response.data;
      } catch (error) {
        console.warn('[Leave API] Backend unavailable, falling back to mock');
      }
    }

    await delay(500);
    const leave = MOCK_LEAVE_REQUESTS.find((l) => l.id === request.leaveId);
    if (!leave) throw new Error('Leave request not found');

    if (request.approved) {
      leave.currentApprovalLevel = (leave.currentApprovalLevel || 0) + 1;
      const isFinal = leave.currentApprovalLevel >= leave.requiredApprovalLevels;
      if (isFinal) {
        leave.status = 'APPROVED';
        leave.approvedByName = request.approverName;
        leave.approvedAt = new Date().toISOString();
      }
      persistLeaveRequests();
      return {
        leaveId: leave.id,
        status: isFinal ? 'APPROVED' : 'PENDING_NEXT_LEVEL',
        finalApproval: isFinal,
        currentApprovalLevel: leave.currentApprovalLevel,
        requiredApprovalLevels: leave.requiredApprovalLevels,
        approverName: request.approverName,
        approvedAt: isFinal ? leave.approvedAt : undefined,
        message: isFinal ? 'Leave approved' : `Approved level ${leave.currentApprovalLevel}/${leave.requiredApprovalLevels}`,
      };
    } else {
      leave.status = 'REJECTED';
      leave.rejectionReason = request.rejectionReason;
      persistLeaveRequests();
      return {
        leaveId: leave.id,
        status: 'REJECTED',
        finalApproval: true,
        currentApprovalLevel: leave.currentApprovalLevel,
        requiredApprovalLevels: leave.requiredApprovalLevels,
        rejectionReason: request.rejectionReason,
        message: 'Leave rejected',
      };
    }
  },

  // POST /api/leaves/{id}/approve - Quick approve with query params
  approve: async (id: number, approverId?: number, approverName?: string): Promise<LeaveApprovalResponse> => {
    if (USE_REAL_LEAVE_API) {
      try {
        const params = new URLSearchParams();
        if (approverId) params.append('approverId', approverId.toString());
        if (approverName) params.append('approverName', approverName);
        const response = await leaveApiClient.post<LeaveApprovalResponse>(
          `/leaves/${id}/approve?${params.toString()}`
        );
        return response.data;
      } catch (error) {
        console.warn('[Leave API] Backend unavailable, falling back to mock');
      }
    }

    return leaveService.processApproval({
      leaveId: id,
      approved: true,
      approverId,
      approverName,
    });
  },

  // POST /api/leaves/{id}/reject - Quick reject with query params
  reject: async (id: number, reason: string, approverId?: number, approverName?: string): Promise<LeaveApprovalResponse> => {
    if (USE_REAL_LEAVE_API) {
      try {
        const params = new URLSearchParams({ reason });
        if (approverId) params.append('approverId', approverId.toString());
        if (approverName) params.append('approverName', approverName);
        const response = await leaveApiClient.post<LeaveApprovalResponse>(
          `/leaves/${id}/reject?${params.toString()}`
        );
        return response.data;
      } catch (error) {
        console.warn('[Leave API] Backend unavailable, falling back to mock');
      }
    }

    return leaveService.processApproval({
      leaveId: id,
      approved: false,
      approverId,
      approverName,
      rejectionReason: reason,
    });
  },

  // GET /api/leaves/balance/{employeeId} - Get all balances for an employee
  getBalances: async (employeeId: number, year?: number): Promise<LeaveBalance[]> => {
    if (USE_REAL_LEAVE_API) {
      try {
        const params = year ? `?year=${year}` : '';
        const response = await leaveApiClient.get<LeaveBalance[]>(
          `/leaves/balance/${employeeId}${params}`
        );
        return response.data;
      } catch (error) {
        console.warn('[Leave API] Backend unavailable, falling back to mock');
      }
    }

    await delay(400);
    const targetYear = year || new Date().getFullYear();
    return MOCK_LEAVE_BALANCES.filter(
      (b) => b.employeeId === employeeId && b.year === targetYear
    );
  },

  // GET /api/leaves/balance/{employeeId}/{leaveType}
  getBalance: async (employeeId: number, leaveType: string, year?: number): Promise<LeaveBalance> => {
    if (USE_REAL_LEAVE_API) {
      try {
        const params = year ? `?year=${year}` : '';
        const response = await leaveApiClient.get<LeaveBalance>(
          `/leaves/balance/${employeeId}/${leaveType}${params}`
        );
        return response.data;
      } catch (error) {
        console.warn('[Leave API] Backend unavailable, falling back to mock');
      }
    }

    await delay(300);
    const targetYear = year || new Date().getFullYear();
    const balance = MOCK_LEAVE_BALANCES.find(
      (b) => b.employeeId === employeeId && b.leaveType === leaveType && b.year === targetYear
    );
    if (!balance) throw new Error('Balance not found');
    return balance;
  },

  // GET /api/leaves/eligibility/{employeeId}/{leaveType}?days=X
  checkEligibility: async (employeeId: number, leaveType: string, days: number): Promise<LeaveEligibilityResponse> => {
    if (USE_REAL_LEAVE_API) {
      try {
        const response = await leaveApiClient.get<LeaveEligibilityResponse>(
          `/leaves/eligibility/${employeeId}/${leaveType}?days=${days}`
        );
        return response.data;
      } catch (error) {
        console.warn('[Leave API] Backend unavailable, falling back to mock');
      }
    }

    await delay(400);
    const balance = MOCK_LEAVE_BALANCES.find(
      (b) => b.employeeId === employeeId && b.leaveType === leaveType
    );
    const available = balance?.availableBalance ?? 0;
    const eligible = available >= days;
    const reasons: string[] = [];
    const warnings: string[] = [];
    if (!eligible) reasons.push(`Insufficient balance: ${available} days available, ${days} requested`);
    if (available > 0 && available <= 3) warnings.push('Low leave balance remaining');

    return {
      eligible,
      employeeId,
      leaveType,
      requestedDays: days,
      availableBalance: available,
      entitledDays: balance?.entitledDays ?? 0,
      usedDays: balance?.usedDays ?? 0,
      reasons,
      warnings,
    };
  },

  // POST /api/leaves/balance/initialize/{employeeId}
  initializeBalances: async (employeeId: number, year?: number): Promise<{ message: string }> => {
    if (USE_REAL_LEAVE_API) {
      try {
        const params = year ? `?year=${year}` : '';
        const response = await leaveApiClient.post<{ message: string }>(
          `/leaves/balance/initialize/${employeeId}${params}`
        );
        return response.data;
      } catch (error) {
        console.warn('[Leave API] Backend unavailable, falling back to mock');
      }
    }

    await delay(500);
    return { message: `Balances initialized for employee ${employeeId}` };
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
      persistAttendance();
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
        persistAttendance();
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
      persistPayroll();
      return record;
    }

    const response = await apiClient.post<ApiResponse<PayrollRecord>>('/payroll/process', {
      employeeId,
      period,
    });
    return response.data.data;
  },
};
