-- ============================================================================
-- SEED EXTENSION POINTS
-- ============================================================================
-- This migration seeds the extension point definitions for the POC.
-- Extension points are predefined by the SaaS provider and represent
-- places where tenant-specific logic can be injected.
-- ============================================================================

-- ============================================================================
-- EMPLOYEE SERVICE EXTENSION POINTS
-- ============================================================================

-- Employee Validation Rules
-- Called BEFORE creating an employee to validate tenant-specific rules
INSERT INTO tabepm.extension_points (
    extension_point_key,
    service_name,
    method_name,
    layer,
    execution_mode,
    description,
    input_schema,
    output_schema,
    default_timeout_ms,
    is_active
) VALUES (
    'employee.validation.rules',
    'employee-service',
    'validateEmployee',
    'BUSINESS_LOGIC',
    'BEFORE',
    'Custom validation rules for employee creation. Called before the default validation. Can add additional required fields or business rules.',
    '{
        "type": "object",
        "properties": {
            "fullName": {"type": "string"},
            "email": {"type": "string", "format": "email"},
            "department": {"type": "string"},
            "position": {"type": "string"},
            "hireDate": {"type": "string", "format": "date"},
            "metadata": {"type": "object"}
        },
        "required": ["fullName", "email"]
    }',
    '{
        "type": "object",
        "properties": {
            "valid": {"type": "boolean"},
            "errors": {"type": "array", "items": {"type": "string"}},
            "warnings": {"type": "array", "items": {"type": "string"}}
        },
        "required": ["valid"]
    }',
    3000,
    true
);

-- Employee Onboarding Workflow
-- Called AFTER creating an employee to trigger tenant-specific onboarding tasks
INSERT INTO tabepm.extension_points (
    extension_point_key,
    service_name,
    method_name,
    layer,
    execution_mode,
    description,
    input_schema,
    output_schema,
    default_timeout_ms,
    is_active
) VALUES (
    'employee.onboarding.workflow',
    'employee-service',
    'onboardEmployee',
    'BUSINESS_LOGIC',
    'AFTER',
    'Custom onboarding workflow after employee creation. Can trigger provisioning of accounts, equipment assignment, training schedules, etc.',
    '{
        "type": "object",
        "properties": {
            "employeeId": {"type": "integer"},
            "fullName": {"type": "string"},
            "email": {"type": "string"},
            "department": {"type": "string"},
            "position": {"type": "string"},
            "metadata": {"type": "object"}
        },
        "required": ["employeeId", "email"]
    }',
    '{
        "type": "object",
        "properties": {
            "success": {"type": "boolean"},
            "tasksCreated": {"type": "array", "items": {"type": "string"}},
            "message": {"type": "string"}
        },
        "required": ["success"]
    }',
    5000,
    true
);

-- ============================================================================
-- LEAVE SERVICE EXTENSION POINTS
-- ============================================================================

-- Leave Balance Calculation
-- REPLACES the default balance calculation with tenant-specific logic
INSERT INTO tabepm.extension_points (
    extension_point_key,
    service_name,
    method_name,
    layer,
    execution_mode,
    description,
    input_schema,
    output_schema,
    default_timeout_ms,
    is_active
) VALUES (
    'leave.balance.calculation',
    'leave-service',
    'calculateBalance',
    'BUSINESS_LOGIC',
    'REPLACE',
    'Custom leave balance calculation. Replaces default fixed-days calculation with tenant-specific rules like accrual, carry-over, unlimited PTO, etc.',
    '{
        "type": "object",
        "properties": {
            "employeeId": {"type": "integer"},
            "leaveType": {"type": "string"},
            "year": {"type": "integer"},
            "hireDate": {"type": "string", "format": "date"}
        },
        "required": ["employeeId", "leaveType"]
    }',
    '{
        "type": "object",
        "properties": {
            "entitledDays": {"type": "number"},
            "usedDays": {"type": "number"},
            "remainingDays": {"type": "number"},
            "carriedOverDays": {"type": "number"},
            "unlimited": {"type": "boolean"},
            "metadata": {"type": "object"}
        },
        "required": ["entitledDays", "usedDays", "remainingDays"]
    }',
    3000,
    true
);

-- Leave Approval Workflow
-- REPLACES the default single-approval with tenant-specific workflow
INSERT INTO tabepm.extension_points (
    extension_point_key,
    service_name,
    method_name,
    layer,
    execution_mode,
    description,
    input_schema,
    output_schema,
    default_timeout_ms,
    is_active
) VALUES (
    'leave.approval.workflow',
    'leave-service',
    'processApproval',
    'BUSINESS_LOGIC',
    'REPLACE',
    'Custom leave approval workflow. Replaces default single-manager approval with tenant-specific rules like multi-level approval, committee review, backup verification, etc.',
    '{
        "type": "object",
        "properties": {
            "leaveRequestId": {"type": "integer"},
            "employeeId": {"type": "integer"},
            "leaveType": {"type": "string"},
            "startDate": {"type": "string", "format": "date"},
            "endDate": {"type": "string", "format": "date"},
            "daysCount": {"type": "integer"},
            "reason": {"type": "string"},
            "approverAction": {"type": "string", "enum": ["APPROVE", "REJECT"]},
            "approverId": {"type": "integer"},
            "metadata": {"type": "object"}
        },
        "required": ["leaveRequestId", "employeeId", "approverAction", "approverId"]
    }',
    '{
        "type": "object",
        "properties": {
            "approved": {"type": "boolean"},
            "status": {"type": "string"},
            "nextApprover": {"type": "integer"},
            "message": {"type": "string"},
            "requiresAdditionalApproval": {"type": "boolean"}
        },
        "required": ["approved", "status"]
    }',
    5000,
    true
);

-- Leave Eligibility Check
-- Called BEFORE leave request to check tenant-specific eligibility rules
INSERT INTO tabepm.extension_points (
    extension_point_key,
    service_name,
    method_name,
    layer,
    execution_mode,
    description,
    input_schema,
    output_schema,
    default_timeout_ms,
    is_active
) VALUES (
    'leave.eligibility.check',
    'leave-service',
    'checkEligibility',
    'BUSINESS_LOGIC',
    'BEFORE',
    'Custom eligibility check before creating leave request. Can implement tenant-specific rules like minimum tenure, blackout periods, etc.',
    '{
        "type": "object",
        "properties": {
            "employeeId": {"type": "integer"},
            "leaveType": {"type": "string"},
            "startDate": {"type": "string", "format": "date"},
            "endDate": {"type": "string", "format": "date"},
            "daysCount": {"type": "integer"}
        },
        "required": ["employeeId", "leaveType", "startDate", "endDate"]
    }',
    '{
        "type": "object",
        "properties": {
            "eligible": {"type": "boolean"},
            "reason": {"type": "string"},
            "alternativeDates": {"type": "array", "items": {"type": "object"}}
        },
        "required": ["eligible"]
    }',
    3000,
    true
);

-- ============================================================================
-- ATTENDANCE SERVICE EXTENSION POINTS (for future use)
-- ============================================================================

-- Attendance Check-in Validation
INSERT INTO tabepm.extension_points (
    extension_point_key,
    service_name,
    method_name,
    layer,
    execution_mode,
    description,
    input_schema,
    output_schema,
    default_timeout_ms,
    is_active
) VALUES (
    'attendance.checkin.validation',
    'attendance-service',
    'validateCheckIn',
    'BUSINESS_LOGIC',
    'BEFORE',
    'Custom check-in validation. Can implement location verification, shift validation, etc.',
    '{
        "type": "object",
        "properties": {
            "employeeId": {"type": "integer"},
            "checkInTime": {"type": "string", "format": "date-time"},
            "location": {"type": "object"},
            "metadata": {"type": "object"}
        },
        "required": ["employeeId", "checkInTime"]
    }',
    '{
        "type": "object",
        "properties": {
            "valid": {"type": "boolean"},
            "reason": {"type": "string"},
            "adjustedTime": {"type": "string", "format": "date-time"}
        },
        "required": ["valid"]
    }',
    2000,
    false  -- Disabled for POC
);

-- ============================================================================
-- PAYROLL SERVICE EXTENSION POINTS (for future use)
-- ============================================================================

-- Payroll Calculation
INSERT INTO tabepm.extension_points (
    extension_point_key,
    service_name,
    method_name,
    layer,
    execution_mode,
    description,
    input_schema,
    output_schema,
    default_timeout_ms,
    is_active
) VALUES (
    'payroll.calculation',
    'payroll-service',
    'calculatePayroll',
    'BUSINESS_LOGIC',
    'REPLACE',
    'Custom payroll calculation. Can implement tenant-specific salary components, deductions, bonuses, etc.',
    '{
        "type": "object",
        "properties": {
            "employeeId": {"type": "integer"},
            "payPeriodStart": {"type": "string", "format": "date"},
            "payPeriodEnd": {"type": "string", "format": "date"},
            "baseSalary": {"type": "number"},
            "attendanceData": {"type": "object"},
            "leaveData": {"type": "object"}
        },
        "required": ["employeeId", "payPeriodStart", "payPeriodEnd", "baseSalary"]
    }',
    '{
        "type": "object",
        "properties": {
            "baseSalary": {"type": "number"},
            "deductions": {"type": "number"},
            "bonuses": {"type": "number"},
            "netPay": {"type": "number"},
            "breakdown": {"type": "object"}
        },
        "required": ["baseSalary", "netPay"]
    }',
    5000,
    false  -- Disabled for POC
);

-- ============================================================================
-- VERIFICATION
-- ============================================================================
-- Run this to verify extension points were created:
-- SELECT extension_point_key, service_name, execution_mode, is_active FROM tabepm.extension_points;
