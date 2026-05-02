// Tenant Types
export type TenantId = 'tenant-a' | 'tenant-b' | 'tenant-c';

export interface Tenant {
  id: TenantId;
  name: string;
  industry: string;
  features: string[];
  logo?: string;
  primaryColor: string;
}

// Authentication Types
export interface User {
  id: string;
  email: string;
  firstName: string;
  lastName: string;
  role: 'admin' | 'manager' | 'employee';
  tenantId: TenantId;
  avatar?: string;
}

export interface AuthTokens {
  accessToken: string;
  refreshToken: string;
  expiresIn: number;
}

export interface LoginCredentials {
  email: string;
  password: string;
  tenantId?: TenantId;
}

export interface AuthResponse {
  user: User;
  tokens: AuthTokens;
}

// Employee Types
export interface Employee {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  department: string;
  position: string;
  employeeId: string;
  hireDate: string;
  status: 'active' | 'inactive' | 'on-leave';
  salary?: number;
  tenantId: TenantId;
  avatar?: string;
  address?: {
    street: string;
    city: string;
    state: string;
    zipCode: string;
    country: string;
  };
}

export interface CreateEmployeeInput {
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  department: string;
  position: string;
  hireDate: string;
  salary?: number;
  address?: {
    street: string;
    city: string;
    state: string;
    zipCode: string;
    country: string;
  };
}

export type UpdateEmployeeInput = Partial<CreateEmployeeInput>;

// Leave Types - aligned with backend enum values
export type LeaveType = 'ANNUAL' | 'SICK' | 'PERSONAL' | 'MATERNITY';
export type LeaveStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'PENDING_NEXT_LEVEL';

// Display labels for leave types (backend uses uppercase identifiers)
export const LEAVE_TYPE_LABELS: Record<LeaveType, string> = {
  ANNUAL: 'Annual Leave',
  SICK: 'Sick Leave',
  PERSONAL: 'Personal',
  MATERNITY: 'Maternity',
};

export const LEAVE_STATUS_LABELS: Record<LeaveStatus, string> = {
  PENDING: 'Pending',
  APPROVED: 'Approved',
  REJECTED: 'Rejected',
  PENDING_NEXT_LEVEL: 'Awaiting Next Approval',
};

// Maps to backend LeaveDTO
export interface LeaveRequest {
  id: number;
  employeeId: number;
  leaveType: LeaveType;
  startDate: string;
  endDate: string;
  daysCount: number;
  status: LeaveStatus;
  reason: string;
  approvedBy?: number;
  approvedByName?: string;
  approvedAt?: string;
  rejectionReason?: string;
  currentApprovalLevel: number;
  requiredApprovalLevels: number;
  metadata?: Record<string, any>;
  createdAt: string;
  updatedAt?: string;
  // Frontend-enriched fields (not from backend, joined locally)
  employeeName?: string;
  tenantId?: TenantId;
}

// Maps to backend CreateLeaveRequest
export interface CreateLeaveRequestInput {
  employeeId: number;
  leaveType: LeaveType;
  startDate: string;
  endDate: string;
  reason: string;
  metadata?: Record<string, any>;
}

// Maps to backend UpdateLeaveRequest
export interface UpdateLeaveRequestInput {
  leaveType?: LeaveType;
  startDate?: string;
  endDate?: string;
  status?: LeaveStatus;
  reason?: string;
  metadata?: Record<string, any>;
}

// Maps to backend LeaveBalanceDTO
export interface LeaveBalance {
  id: number;
  employeeId: number;
  leaveType: string;
  year: number;
  entitledDays: number;
  usedDays: number;
  carriedOverDays: number;
  pendingDays: number;
  availableBalance: number;
  totalEntitlement: number;
}

// Maps to backend LeaveApprovalRequest
export interface LeaveApprovalRequest {
  leaveId: number;
  approved: boolean;
  approverId?: number;
  approverName?: string;
  rejectionReason?: string;
  comments?: string;
}

// Maps to backend LeaveApprovalResponse
export interface LeaveApprovalResponse {
  leaveId: number;
  status: LeaveStatus;
  finalApproval: boolean;
  currentApprovalLevel: number;
  requiredApprovalLevels: number;
  approverName?: string;
  approvedAt?: string;
  rejectionReason?: string;
  message: string;
  metadata?: Record<string, any>;
}

// Maps to backend LeaveEligibilityResponse
export interface LeaveEligibilityResponse {
  eligible: boolean;
  employeeId: number;
  leaveType: string;
  requestedDays: number;
  availableBalance: number;
  entitledDays: number;
  usedDays: number;
  reasons: string[];
  warnings: string[];
  metadata?: Record<string, any>;
}

// Attendance Types
export type AttendanceStatus = 'present' | 'absent' | 'late' | 'half-day' | 'wfh';

export interface AttendanceRecord {
  id: string;
  employeeId: string;
  employeeName: string;
  date: string;
  checkIn?: string;
  checkOut?: string;
  status: AttendanceStatus;
  hoursWorked?: number;
  notes?: string;
  tenantId: TenantId;
  location?: string;
}

export interface CheckInInput {
  location?: string;
  notes?: string;
}

export interface CheckOutInput {
  notes?: string;
}

// Payroll Types
export interface PayrollRecord {
  id: string;
  employeeId: string;
  employeeName: string;
  period: string; // Format: "YYYY-MM"
  basicSalary: number;
  allowances: {
    name: string;
    amount: number;
  }[];
  deductions: {
    name: string;
    amount: number;
  }[];
  commission?: number; // Only for Tenant A (Tech)
  grossPay: number;
  netPay: number;
  status: 'draft' | 'processed' | 'paid';
  payDate?: string;
  tenantId: TenantId;
}

export interface CommissionCalculation {
  employeeId: string;
  period: string;
  deals: {
    id: string;
    dealValue: number;
    commissionRate: number;
    dealDate: string;
  }[];
  totalCommission: number;
}

// Onboarding Types (Tenant A - Tech)
export interface OnboardingTask {
  id: string;
  title: string;
  description: string;
  completed: boolean;
  completedAt?: string;
  completedBy?: string;
}

export interface TechOnboardingData {
  employeeId: string;
  equipmentProvisioning: {
    laptop: boolean;
    monitor: boolean;
    keyboard: boolean;
    mouse: boolean;
    headphones: boolean;
  };
  githubAccount: {
    username?: string;
    created: boolean;
    reposAccess: string[];
  };
  slackInvited: boolean;
  emailSetup: boolean;
  tasks: OnboardingTask[];
}

// License Verification Types (Tenant B - Healthcare)
export interface LicenseVerification {
  employeeId: string;
  licenseType: 'medical' | 'nursing' | 'pharmaceutical' | 'other';
  licenseNumber: string;
  issuingAuthority: string;
  issueDate: string;
  expiryDate: string;
  status: 'pending' | 'verified' | 'expired' | 'rejected';
  verifiedBy?: string;
  verifiedAt?: string;
  backgroundCheckStatus: 'not-started' | 'in-progress' | 'completed' | 'failed';
  backgroundCheckNotes?: string;
}

// Leave Eligibility Types (Tenant C - Manufacturing)
export interface LeaveEligibility {
  employeeId: string;
  unionRules: {
    eligible: boolean;
    seniorityYears: number;
    maxConsecutiveDays: number;
    blackoutDates: string[];
  };
  productionSchedule: {
    currentShift: 'morning' | 'evening' | 'night';
    isHighProductionPeriod: boolean;
    minimumStaffRequired: number;
    currentStaffCount: number;
    canTakeLeave: boolean;
  };
  remainingLeave: {
    vacation: number;
    sick: number;
    personal: number;
  };
}

// Project Approval Types (Tenant A - Tech)
export interface ProjectApprovalData {
  leaveRequestId: string;
  employeeId: string;
  projects: {
    id: string;
    name: string;
    role: string;
    workload: number; // percentage
    hasPendingTasks: boolean;
    pendingTasksCount: number;
  }[];
  reassignmentPlan: {
    projectId: string;
    tasksToReassign: string[];
    assignedTo: string;
    notes: string;
  }[];
  managerApproval: {
    approved: boolean;
    approvedBy?: string;
    approvedAt?: string;
    notes?: string;
  };
}

// API Response Types
export interface ApiResponse<T> {
  success: boolean;
  data: T;
  message?: string;
}

export interface PaginatedResponse<T> {
  success: boolean;
  data: T[];
  pagination: {
    page: number;
    pageSize: number;
    totalItems: number;
    totalPages: number;
  };
}

export interface ApiError {
  success: false;
  error: {
    code: string;
    message: string;
    details?: Record<string, any>;
  };
}

// Remote Component Props
export interface RemoteComponentProps {
  tenantId: TenantId;
  employeeId?: string;
  onComplete?: () => void;
  onError?: (error: Error) => void;
}

// Re-export manifest types
export * from './manifest';
