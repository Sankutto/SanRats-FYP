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

// Leave Types
export type LeaveType = 'vacation' | 'sick' | 'personal' | 'unpaid' | 'parental';
export type LeaveStatus = 'pending' | 'approved' | 'rejected' | 'cancelled';

export interface LeaveRequest {
  id: string;
  employeeId: string;
  employeeName: string;
  leaveType: LeaveType;
  startDate: string;
  endDate: string;
  days: number;
  reason: string;
  status: LeaveStatus;
  approvedBy?: string;
  approvedAt?: string;
  rejectionReason?: string;
  createdAt: string;
  tenantId: TenantId;
  // For multi-step workflow (Tenant A)
  projectApprovalRequired?: boolean;
  projectApprovalStatus?: 'pending' | 'approved' | 'rejected';
  projectApprovalNotes?: string;
}

export interface CreateLeaveRequestInput {
  leaveType: LeaveType;
  startDate: string;
  endDate: string;
  reason: string;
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
