import type {
  User,
  AuthResponse,
  Employee,
  LeaveRequest,
  LeaveBalance,
  AttendanceRecord,
  PayrollRecord,
  TenantId,
} from '@sanrats/types';
import { generateId } from '@sanrats/utils';

// ============================================================================
// Persistence Layer - Sync mock data to localStorage so it survives reload
// In production this would be the binding table / PostgreSQL backend.
// ============================================================================
const STORAGE_KEYS = {
  employees: 'sanrats_db_employees',
  leaveRequests: 'sanrats_db_leave_requests',
  attendance: 'sanrats_db_attendance',
  payroll: 'sanrats_db_payroll',
} as const;

function loadFromStorage<T>(key: string, defaults: T[]): T[] {
  try {
    const stored = localStorage.getItem(key);
    if (stored) return JSON.parse(stored);
  } catch (e) {
    console.warn(`[DB] Failed to load ${key}, using seed data`);
  }
  return [...defaults];
}

function saveToStorage<T>(key: string, data: T[]): void {
  try {
    localStorage.setItem(key, JSON.stringify(data));
  } catch (e) {
    console.warn(`[DB] Failed to persist ${key}`);
  }
}

/** Call this to wipe persisted data and reset to seed defaults */
export function resetMockData(): void {
  Object.values(STORAGE_KEYS).forEach((key) => localStorage.removeItem(key));
  // Reload arrays from defaults
  MOCK_EMPLOYEES.length = 0;
  MOCK_EMPLOYEES.push(...DEFAULT_EMPLOYEES);
  MOCK_LEAVE_REQUESTS.length = 0;
  MOCK_LEAVE_REQUESTS.push(...DEFAULT_LEAVE_REQUESTS);
  MOCK_ATTENDANCE.length = 0;
  MOCK_ATTENDANCE.push(...DEFAULT_ATTENDANCE);
  MOCK_PAYROLL.length = 0;
  MOCK_PAYROLL.push(...DEFAULT_PAYROLL);
}

// Mock Users
export const MOCK_USERS: Record<TenantId, User> = {
  'tenant-a': {
    id: '1',
    email: 'admin@techcompany.com',
    firstName: 'John',
    lastName: 'Doe',
    role: 'admin',
    tenantId: 'tenant-a',
    avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=John',
  },
  'tenant-b': {
    id: '2',
    email: 'admin@healthcare.com',
    firstName: 'Sarah',
    lastName: 'Smith',
    role: 'admin',
    tenantId: 'tenant-b',
    avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Sarah',
  },
  'tenant-c': {
    id: '3',
    email: 'admin@manufacturing.com',
    firstName: 'Michael',
    lastName: 'Johnson',
    role: 'admin',
    tenantId: 'tenant-c',
    avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Michael',
  },
};

// ============================================================================
// Seed Data (defaults)
// ============================================================================
const DEFAULT_EMPLOYEES: Employee[] = [
  // Tenant A - Tech Company
  {
    id: 'emp-1', firstName: 'Alice', lastName: 'Williams', email: 'alice@techcompany.com',
    phone: '+1-555-0101', department: 'Engineering', position: 'Senior Software Engineer',
    employeeId: 'EMP001', hireDate: '2021-01-15', status: 'active', salary: 120000,
    tenantId: 'tenant-a', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Alice',
  },
  {
    id: 'emp-2', firstName: 'Bob', lastName: 'Brown', email: 'bob@techcompany.com',
    phone: '+1-555-0102', department: 'Product', position: 'Product Manager',
    employeeId: 'EMP002', hireDate: '2021-03-20', status: 'active', salary: 110000,
    tenantId: 'tenant-a', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Bob',
  },
  {
    id: 'emp-3', firstName: 'Carol', lastName: 'Davis', email: 'carol@techcompany.com',
    phone: '+1-555-0103', department: 'Engineering', position: 'Frontend Developer',
    employeeId: 'EMP003', hireDate: '2022-06-10', status: 'active', salary: 95000,
    tenantId: 'tenant-a', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Carol',
  },
  // Tenant B - Healthcare
  {
    id: 'emp-4', firstName: 'Dr. Emily', lastName: 'Wilson', email: 'emily@healthcare.com',
    phone: '+1-555-0201', department: 'Cardiology', position: 'Cardiologist',
    employeeId: 'DOC001', hireDate: '2019-04-01', status: 'active', salary: 250000,
    tenantId: 'tenant-b', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Emily',
  },
  {
    id: 'emp-5', firstName: 'David', lastName: 'Martinez', email: 'david@healthcare.com',
    phone: '+1-555-0202', department: 'Nursing', position: 'Registered Nurse',
    employeeId: 'NUR001', hireDate: '2020-02-15', status: 'active', salary: 75000,
    tenantId: 'tenant-b', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=David',
  },
  // Tenant C - Manufacturing
  {
    id: 'emp-6', firstName: 'Frank', lastName: 'Garcia', email: 'frank@manufacturing.com',
    phone: '+1-555-0301', department: 'Production', position: 'Production Supervisor',
    employeeId: 'PRO001', hireDate: '2018-08-20', status: 'active', salary: 65000,
    tenantId: 'tenant-c', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Frank',
  },
  {
    id: 'emp-7', firstName: 'Grace', lastName: 'Lee', email: 'grace@manufacturing.com',
    phone: '+1-555-0302', department: 'Quality Control', position: 'QC Inspector',
    employeeId: 'QC001', hireDate: '2020-11-05', status: 'active', salary: 55000,
    tenantId: 'tenant-c', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Grace',
  },
];

const DEFAULT_LEAVE_REQUESTS: LeaveRequest[] = [
  { id: 1, employeeId: 1, employeeName: 'Alice Williams', leaveType: 'ANNUAL', startDate: '2024-12-20', endDate: '2024-12-27', daysCount: 8, reason: 'Year-end vacation', status: 'APPROVED', approvedBy: 100, approvedByName: 'John Doe', approvedAt: '2024-11-02T09:00:00', currentApprovalLevel: 2, requiredApprovalLevels: 2, createdAt: '2024-11-01T10:00:00', updatedAt: '2024-11-02T09:00:00', tenantId: 'tenant-a' },
  { id: 2, employeeId: 2, employeeName: 'Bob Brown', leaveType: 'SICK', startDate: '2024-11-15', endDate: '2024-11-16', daysCount: 2, reason: 'Medical appointment', status: 'PENDING', currentApprovalLevel: 0, requiredApprovalLevels: 2, createdAt: '2024-11-10T14:30:00', tenantId: 'tenant-a' },
  { id: 3, employeeId: 4, employeeName: 'Dr. Emily Wilson', leaveType: 'ANNUAL', startDate: '2024-12-01', endDate: '2024-12-05', daysCount: 5, reason: 'Medical conference', status: 'APPROVED', approvedBy: 200, approvedByName: 'Sarah Smith', approvedAt: '2024-10-16T10:00:00', currentApprovalLevel: 1, requiredApprovalLevels: 1, createdAt: '2024-10-15T09:00:00', updatedAt: '2024-10-16T10:00:00', tenantId: 'tenant-b' },
  { id: 4, employeeId: 6, employeeName: 'Frank Garcia', leaveType: 'PERSONAL', startDate: '2024-11-20', endDate: '2024-11-20', daysCount: 1, reason: 'Personal matters', status: 'PENDING', currentApprovalLevel: 0, requiredApprovalLevels: 1, createdAt: '2024-11-05T11:00:00', tenantId: 'tenant-c' },
];

const DEFAULT_ATTENDANCE: AttendanceRecord[] = [
  { id: 'att-1', employeeId: 'emp-1', employeeName: 'Alice Williams', date: '2024-11-01', checkIn: '09:00', checkOut: '18:00', status: 'present', hoursWorked: 9, tenantId: 'tenant-a', location: 'Office' },
  { id: 'att-2', employeeId: 'emp-1', employeeName: 'Alice Williams', date: '2024-11-02', checkIn: '09:30', checkOut: '17:45', status: 'late', hoursWorked: 8.25, tenantId: 'tenant-a', location: 'Office' },
  { id: 'att-3', employeeId: 'emp-2', employeeName: 'Bob Brown', date: '2024-11-01', checkIn: '10:00', checkOut: '19:00', status: 'wfh', hoursWorked: 9, tenantId: 'tenant-a', location: 'Home' },
  { id: 'att-4', employeeId: 'emp-4', employeeName: 'Dr. Emily Wilson', date: '2024-11-01', checkIn: '08:00', checkOut: '16:00', status: 'present', hoursWorked: 8, tenantId: 'tenant-b', location: 'Hospital' },
  { id: 'att-5', employeeId: 'emp-6', employeeName: 'Frank Garcia', date: '2024-11-01', checkIn: '06:00', checkOut: '14:00', status: 'present', hoursWorked: 8, tenantId: 'tenant-c', location: 'Factory Floor A' },
];

const DEFAULT_PAYROLL: PayrollRecord[] = [
  { id: 'pay-1', employeeId: 'emp-1', employeeName: 'Alice Williams', period: '2024-10', basicSalary: 10000, allowances: [{ name: 'Housing', amount: 2000 }, { name: 'Transport', amount: 500 }], deductions: [{ name: 'Tax', amount: 2000 }, { name: 'Insurance', amount: 300 }], commission: 1500, grossPay: 14000, netPay: 11700, status: 'paid', payDate: '2024-10-31', tenantId: 'tenant-a' },
  { id: 'pay-2', employeeId: 'emp-2', employeeName: 'Bob Brown', period: '2024-10', basicSalary: 9167, allowances: [{ name: 'Housing', amount: 1500 }, { name: 'Transport', amount: 500 }], deductions: [{ name: 'Tax', amount: 1833 }, { name: 'Insurance', amount: 300 }], commission: 2000, grossPay: 13167, netPay: 11034, status: 'paid', payDate: '2024-10-31', tenantId: 'tenant-a' },
  { id: 'pay-3', employeeId: 'emp-4', employeeName: 'Dr. Emily Wilson', period: '2024-10', basicSalary: 20833, allowances: [{ name: 'Medical Allowance', amount: 3000 }, { name: 'Professional Development', amount: 1000 }], deductions: [{ name: 'Tax', amount: 5000 }, { name: 'Insurance', amount: 800 }], grossPay: 24833, netPay: 19033, status: 'paid', payDate: '2024-10-31', tenantId: 'tenant-b' },
  { id: 'pay-4', employeeId: 'emp-6', employeeName: 'Frank Garcia', period: '2024-10', basicSalary: 5417, allowances: [{ name: 'Shift Allowance', amount: 800 }, { name: 'Safety Equipment', amount: 200 }], deductions: [{ name: 'Tax', amount: 1083 }, { name: 'Union Dues', amount: 100 }, { name: 'Insurance', amount: 250 }], grossPay: 6417, netPay: 4984, status: 'paid', payDate: '2024-10-31', tenantId: 'tenant-c' },
];

// ============================================================================
// Live Arrays - Loaded from localStorage (persisted) or seed data (first run)
// ============================================================================
export const MOCK_EMPLOYEES: Employee[] = loadFromStorage(STORAGE_KEYS.employees, DEFAULT_EMPLOYEES);
export const MOCK_LEAVE_REQUESTS: LeaveRequest[] = loadFromStorage(STORAGE_KEYS.leaveRequests, DEFAULT_LEAVE_REQUESTS);
export const MOCK_LEAVE_BALANCES: LeaveBalance[] = [
  { id: 1, employeeId: 1, leaveType: 'ANNUAL', year: 2024, entitledDays: 20, usedDays: 8, carriedOverDays: 2, pendingDays: 0, availableBalance: 14, totalEntitlement: 22 },
  { id: 2, employeeId: 1, leaveType: 'SICK', year: 2024, entitledDays: 15, usedDays: 2, carriedOverDays: 0, pendingDays: 0, availableBalance: 13, totalEntitlement: 15 },
  { id: 3, employeeId: 1, leaveType: 'PERSONAL', year: 2024, entitledDays: 5, usedDays: 1, carriedOverDays: 0, pendingDays: 0, availableBalance: 4, totalEntitlement: 5 },
  { id: 4, employeeId: 2, leaveType: 'ANNUAL', year: 2024, entitledDays: 20, usedDays: 5, carriedOverDays: 0, pendingDays: 2, availableBalance: 13, totalEntitlement: 20 },
  { id: 5, employeeId: 2, leaveType: 'SICK', year: 2024, entitledDays: 15, usedDays: 0, carriedOverDays: 0, pendingDays: 0, availableBalance: 15, totalEntitlement: 15 },
  { id: 6, employeeId: 4, leaveType: 'ANNUAL', year: 2024, entitledDays: 25, usedDays: 5, carriedOverDays: 3, pendingDays: 0, availableBalance: 23, totalEntitlement: 28 },
  { id: 7, employeeId: 4, leaveType: 'SICK', year: 2024, entitledDays: 15, usedDays: 0, carriedOverDays: 0, pendingDays: 0, availableBalance: 15, totalEntitlement: 15 },
  { id: 8, employeeId: 6, leaveType: 'ANNUAL', year: 2024, entitledDays: 15, usedDays: 3, carriedOverDays: 0, pendingDays: 1, availableBalance: 11, totalEntitlement: 15 },
  { id: 9, employeeId: 6, leaveType: 'SICK', year: 2024, entitledDays: 10, usedDays: 2, carriedOverDays: 0, pendingDays: 0, availableBalance: 8, totalEntitlement: 10 },
  { id: 10, employeeId: 6, leaveType: 'PERSONAL', year: 2024, entitledDays: 5, usedDays: 0, carriedOverDays: 0, pendingDays: 0, availableBalance: 5, totalEntitlement: 5 },
];
export const MOCK_ATTENDANCE: AttendanceRecord[] = loadFromStorage(STORAGE_KEYS.attendance, DEFAULT_ATTENDANCE);
export const MOCK_PAYROLL: PayrollRecord[] = loadFromStorage(STORAGE_KEYS.payroll, DEFAULT_PAYROLL);

// ============================================================================
// Persistence hooks - call after any mutation to sync to localStorage
// ============================================================================
export function persistEmployees(): void { saveToStorage(STORAGE_KEYS.employees, MOCK_EMPLOYEES); }
export function persistLeaveRequests(): void { saveToStorage(STORAGE_KEYS.leaveRequests, MOCK_LEAVE_REQUESTS); }
export function persistAttendance(): void { saveToStorage(STORAGE_KEYS.attendance, MOCK_ATTENDANCE); }
export function persistPayroll(): void { saveToStorage(STORAGE_KEYS.payroll, MOCK_PAYROLL); }

// Mock API delay simulation
export const delay = (ms: number = 500): Promise<void> => {
  return new Promise((resolve) => setTimeout(resolve, ms));
};

// Mock auth response generator
export const generateMockAuthResponse = (tenantId: TenantId): AuthResponse => {
  const user = MOCK_USERS[tenantId];
  return {
    user,
    tokens: {
      accessToken: `mock-access-token-${tenantId}`,
      refreshToken: `mock-refresh-token-${tenantId}`,
      expiresIn: Date.now() / 1000 + 3600,
    },
  };
};
