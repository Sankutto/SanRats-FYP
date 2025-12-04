-- ============================================================================
-- TENANT SCHEMA INITIALIZATION SCRIPT
-- ============================================================================
-- This script creates the database schemas for each tenant.
-- Run this script once during initial setup or when adding new tenants.
-- 
-- For POC, we have 3 tenants:
--   - tenant_001 (TechCorp)
--   - tenant_002 (HealthCare Inc)
--   - tenant_003 (ManufacturingCo)
-- ============================================================================

-- Create schemas for each tenant
CREATE SCHEMA IF NOT EXISTS tenant_001;
CREATE SCHEMA IF NOT EXISTS tenant_002;
CREATE SCHEMA IF NOT EXISTS tenant_003;

-- ============================================================================
-- EMPLOYEE TABLE (for each tenant schema)
-- ============================================================================

-- Tenant 001: TechCorp
CREATE TABLE IF NOT EXISTS tenant_001.employee (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    department VARCHAR(100),
    position VARCHAR(100),
    hire_date DATE,
    status VARCHAR(20) DEFAULT 'ACTIVE',
    metadata JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tenant_001_employee_email ON tenant_001.employee(email);
CREATE INDEX IF NOT EXISTS idx_tenant_001_employee_department ON tenant_001.employee(department);

-- Tenant 002: HealthCare Inc
CREATE TABLE IF NOT EXISTS tenant_002.employee (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    department VARCHAR(100),
    position VARCHAR(100),
    hire_date DATE,
    status VARCHAR(20) DEFAULT 'ACTIVE',
    metadata JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tenant_002_employee_email ON tenant_002.employee(email);
CREATE INDEX IF NOT EXISTS idx_tenant_002_employee_department ON tenant_002.employee(department);

-- Tenant 003: ManufacturingCo
CREATE TABLE IF NOT EXISTS tenant_003.employee (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    department VARCHAR(100),
    position VARCHAR(100),
    hire_date DATE,
    status VARCHAR(20) DEFAULT 'ACTIVE',
    metadata JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tenant_003_employee_email ON tenant_003.employee(email);
CREATE INDEX IF NOT EXISTS idx_tenant_003_employee_department ON tenant_003.employee(department);

-- ============================================================================
-- LEAVE TABLE (for each tenant schema)
-- ============================================================================

-- Tenant 001: TechCorp
CREATE TABLE IF NOT EXISTS tenant_001.leave (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES tenant_001.employee(id),
    leave_type VARCHAR(50) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    days_count INT NOT NULL,
    status VARCHAR(20) DEFAULT 'PENDING',
    reason TEXT,
    approved_by BIGINT,
    approved_at TIMESTAMP,
    metadata JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tenant_001_leave_employee ON tenant_001.leave(employee_id);
CREATE INDEX IF NOT EXISTS idx_tenant_001_leave_status ON tenant_001.leave(status);
CREATE INDEX IF NOT EXISTS idx_tenant_001_leave_dates ON tenant_001.leave(start_date, end_date);

-- Tenant 002: HealthCare Inc
CREATE TABLE IF NOT EXISTS tenant_002.leave (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES tenant_002.employee(id),
    leave_type VARCHAR(50) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    days_count INT NOT NULL,
    status VARCHAR(20) DEFAULT 'PENDING',
    reason TEXT,
    approved_by BIGINT,
    approved_at TIMESTAMP,
    metadata JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tenant_002_leave_employee ON tenant_002.leave(employee_id);
CREATE INDEX IF NOT EXISTS idx_tenant_002_leave_status ON tenant_002.leave(status);
CREATE INDEX IF NOT EXISTS idx_tenant_002_leave_dates ON tenant_002.leave(start_date, end_date);

-- Tenant 003: ManufacturingCo
CREATE TABLE IF NOT EXISTS tenant_003.leave (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES tenant_003.employee(id),
    leave_type VARCHAR(50) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    days_count INT NOT NULL,
    status VARCHAR(20) DEFAULT 'PENDING',
    reason TEXT,
    approved_by BIGINT,
    approved_at TIMESTAMP,
    metadata JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tenant_003_leave_employee ON tenant_003.leave(employee_id);
CREATE INDEX IF NOT EXISTS idx_tenant_003_leave_status ON tenant_003.leave(status);
CREATE INDEX IF NOT EXISTS idx_tenant_003_leave_dates ON tenant_003.leave(start_date, end_date);

-- ============================================================================
-- LEAVE_BALANCE TABLE (for each tenant schema)
-- ============================================================================

-- Tenant 001: TechCorp
CREATE TABLE IF NOT EXISTS tenant_001.leave_balance (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES tenant_001.employee(id),
    leave_type VARCHAR(50) NOT NULL,
    year INT NOT NULL,
    entitled_days INT NOT NULL DEFAULT 20,
    used_days INT DEFAULT 0,
    carried_over_days INT DEFAULT 0,
    UNIQUE(employee_id, leave_type, year)
);

CREATE INDEX IF NOT EXISTS idx_tenant_001_leave_balance_employee ON tenant_001.leave_balance(employee_id);

-- Tenant 002: HealthCare Inc
CREATE TABLE IF NOT EXISTS tenant_002.leave_balance (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES tenant_002.employee(id),
    leave_type VARCHAR(50) NOT NULL,
    year INT NOT NULL,
    entitled_days INT NOT NULL DEFAULT 20,
    used_days INT DEFAULT 0,
    carried_over_days INT DEFAULT 0,
    UNIQUE(employee_id, leave_type, year)
);

CREATE INDEX IF NOT EXISTS idx_tenant_002_leave_balance_employee ON tenant_002.leave_balance(employee_id);

-- Tenant 003: ManufacturingCo
CREATE TABLE IF NOT EXISTS tenant_003.leave_balance (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES tenant_003.employee(id),
    leave_type VARCHAR(50) NOT NULL,
    year INT NOT NULL,
    entitled_days INT NOT NULL DEFAULT 20,
    used_days INT DEFAULT 0,
    carried_over_days INT DEFAULT 0,
    UNIQUE(employee_id, leave_type, year)
);

CREATE INDEX IF NOT EXISTS idx_tenant_003_leave_balance_employee ON tenant_003.leave_balance(employee_id);

-- ============================================================================
-- ATTENDANCE TABLE (for each tenant schema)
-- ============================================================================

-- Tenant 001: TechCorp
CREATE TABLE IF NOT EXISTS tenant_001.attendance (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES tenant_001.employee(id),
    date DATE NOT NULL,
    check_in_time TIMESTAMP,
    check_out_time TIMESTAMP,
    status VARCHAR(20) DEFAULT 'PRESENT',
    notes TEXT,
    metadata JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(employee_id, date)
);

CREATE INDEX IF NOT EXISTS idx_tenant_001_attendance_employee ON tenant_001.attendance(employee_id);
CREATE INDEX IF NOT EXISTS idx_tenant_001_attendance_date ON tenant_001.attendance(date);

-- Tenant 002: HealthCare Inc
CREATE TABLE IF NOT EXISTS tenant_002.attendance (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES tenant_002.employee(id),
    date DATE NOT NULL,
    check_in_time TIMESTAMP,
    check_out_time TIMESTAMP,
    status VARCHAR(20) DEFAULT 'PRESENT',
    notes TEXT,
    metadata JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(employee_id, date)
);

CREATE INDEX IF NOT EXISTS idx_tenant_002_attendance_employee ON tenant_002.attendance(employee_id);
CREATE INDEX IF NOT EXISTS idx_tenant_002_attendance_date ON tenant_002.attendance(date);

-- Tenant 003: ManufacturingCo
CREATE TABLE IF NOT EXISTS tenant_003.attendance (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES tenant_003.employee(id),
    date DATE NOT NULL,
    check_in_time TIMESTAMP,
    check_out_time TIMESTAMP,
    status VARCHAR(20) DEFAULT 'PRESENT',
    notes TEXT,
    metadata JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(employee_id, date)
);

CREATE INDEX IF NOT EXISTS idx_tenant_003_attendance_employee ON tenant_003.attendance(employee_id);
CREATE INDEX IF NOT EXISTS idx_tenant_003_attendance_date ON tenant_003.attendance(date);

-- ============================================================================
-- PAYROLL TABLE (for each tenant schema)
-- ============================================================================

-- Tenant 001: TechCorp
CREATE TABLE IF NOT EXISTS tenant_001.payroll (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES tenant_001.employee(id),
    pay_period_start DATE NOT NULL,
    pay_period_end DATE NOT NULL,
    base_salary DECIMAL(12, 2) NOT NULL,
    deductions DECIMAL(12, 2) DEFAULT 0,
    bonuses DECIMAL(12, 2) DEFAULT 0,
    net_pay DECIMAL(12, 2) NOT NULL,
    status VARCHAR(20) DEFAULT 'PENDING',
    paid_at TIMESTAMP,
    metadata JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tenant_001_payroll_employee ON tenant_001.payroll(employee_id);
CREATE INDEX IF NOT EXISTS idx_tenant_001_payroll_period ON tenant_001.payroll(pay_period_start, pay_period_end);

-- Tenant 002: HealthCare Inc
CREATE TABLE IF NOT EXISTS tenant_002.payroll (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES tenant_002.employee(id),
    pay_period_start DATE NOT NULL,
    pay_period_end DATE NOT NULL,
    base_salary DECIMAL(12, 2) NOT NULL,
    deductions DECIMAL(12, 2) DEFAULT 0,
    bonuses DECIMAL(12, 2) DEFAULT 0,
    net_pay DECIMAL(12, 2) NOT NULL,
    status VARCHAR(20) DEFAULT 'PENDING',
    paid_at TIMESTAMP,
    metadata JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tenant_002_payroll_employee ON tenant_002.payroll(employee_id);
CREATE INDEX IF NOT EXISTS idx_tenant_002_payroll_period ON tenant_002.payroll(pay_period_start, pay_period_end);

-- Tenant 003: ManufacturingCo
CREATE TABLE IF NOT EXISTS tenant_003.payroll (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES tenant_003.employee(id),
    pay_period_start DATE NOT NULL,
    pay_period_end DATE NOT NULL,
    base_salary DECIMAL(12, 2) NOT NULL,
    deductions DECIMAL(12, 2) DEFAULT 0,
    bonuses DECIMAL(12, 2) DEFAULT 0,
    net_pay DECIMAL(12, 2) NOT NULL,
    status VARCHAR(20) DEFAULT 'PENDING',
    paid_at TIMESTAMP,
    metadata JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tenant_003_payroll_employee ON tenant_003.payroll(employee_id);
CREATE INDEX IF NOT EXISTS idx_tenant_003_payroll_period ON tenant_003.payroll(pay_period_start, pay_period_end);

-- ============================================================================
-- SEED DATA FOR TESTING
-- ============================================================================

-- Add test employees for tenant_001 (TechCorp)
INSERT INTO tenant_001.employee (full_name, email, department, position, hire_date, status)
VALUES 
    ('John Smith', 'john.smith@techcorp.com', 'Engineering', 'Software Engineer', '2023-01-15', 'ACTIVE'),
    ('Jane Doe', 'jane.doe@techcorp.com', 'Engineering', 'Tech Lead', '2022-06-01', 'ACTIVE'),
    ('Bob Wilson', 'bob.wilson@techcorp.com', 'HR', 'HR Manager', '2021-03-20', 'ACTIVE')
ON CONFLICT (email) DO NOTHING;

-- Add test employees for tenant_002 (HealthCare Inc)
INSERT INTO tenant_002.employee (full_name, email, department, position, hire_date, status)
VALUES 
    ('Alice Johnson', 'alice.johnson@healthcare.com', 'Nursing', 'Head Nurse', '2020-08-10', 'ACTIVE'),
    ('Charlie Brown', 'charlie.brown@healthcare.com', 'Radiology', 'Radiologist', '2022-11-05', 'ACTIVE'),
    ('Diana Prince', 'diana.prince@healthcare.com', 'Admin', 'Administrator', '2021-07-15', 'ACTIVE')
ON CONFLICT (email) DO NOTHING;

-- Add test employees for tenant_003 (ManufacturingCo)
INSERT INTO tenant_003.employee (full_name, email, department, position, hire_date, status)
VALUES 
    ('Mike Chen', 'mike.chen@manufacturing.com', 'Production', 'Floor Manager', '2019-04-22', 'ACTIVE'),
    ('Sarah Lee', 'sarah.lee@manufacturing.com', 'Quality', 'QA Lead', '2021-09-01', 'ACTIVE'),
    ('Tom Hardy', 'tom.hardy@manufacturing.com', 'Logistics', 'Logistics Coordinator', '2022-02-14', 'ACTIVE')
ON CONFLICT (email) DO NOTHING;

-- ============================================================================
-- VERIFICATION QUERIES (run these to verify setup)
-- ============================================================================
-- SELECT schemaname, tablename FROM pg_tables WHERE schemaname LIKE 'tenant_%';
-- SELECT * FROM tenant_001.employee;
-- SELECT * FROM tenant_002.employee;
-- SELECT * FROM tenant_003.employee;

COMMIT;
