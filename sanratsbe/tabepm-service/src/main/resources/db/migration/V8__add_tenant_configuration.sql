-- V8__add_tenant_configuration.sql
-- Phase 2.5: Tenant Configuration System
-- Adds database-driven tenant-specific configurations

-- ============================================================================
-- Table: configuration_defaults
-- Purpose: System-wide default configurations (same for all tenants unless overridden)
-- ============================================================================
CREATE TABLE tabepm.configuration_defaults (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    config_key VARCHAR(100) UNIQUE NOT NULL,
    config_value TEXT NOT NULL,
    data_type VARCHAR(20) NOT NULL,  -- STRING, INTEGER, BOOLEAN, JSON, DECIMAL
    category VARCHAR(50) NOT NULL,    -- leave, employee, notification, system, etc.
    description TEXT,
    is_editable BOOLEAN DEFAULT TRUE, -- Can tenants override this?
    validation_rule VARCHAR(255),     -- Optional: regex or range validation
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

-- ============================================================================
-- Table: tenant_configurations
-- Purpose: Tenant-specific configuration overrides
-- ============================================================================
CREATE TABLE tabepm.tenant_configurations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(50) NOT NULL REFERENCES tabepm.tenants(tenant_id) ON DELETE CASCADE,
    config_key VARCHAR(100) NOT NULL REFERENCES tabepm.configuration_defaults(config_key) ON DELETE CASCADE,
    config_value TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    updated_by VARCHAR(100),
    
    UNIQUE(tenant_id, config_key)
);

-- ============================================================================
-- Indexes for performance
-- ============================================================================
CREATE INDEX idx_config_defaults_key ON tabepm.configuration_defaults(config_key);
CREATE INDEX idx_config_defaults_category ON tabepm.configuration_defaults(category);
CREATE INDEX idx_config_defaults_editable ON tabepm.configuration_defaults(is_editable);
CREATE INDEX idx_tenant_configs_tenant ON tabepm.tenant_configurations(tenant_id);
CREATE INDEX idx_tenant_configs_key ON tabepm.tenant_configurations(config_key);
CREATE INDEX idx_tenant_configs_tenant_key ON tabepm.tenant_configurations(tenant_id, config_key);

-- ============================================================================
-- Seed default configurations
-- ============================================================================

-- Leave configurations
INSERT INTO tabepm.configuration_defaults (config_key, config_value, data_type, category, description, is_editable) VALUES
('leave.max_annual_days', '20', 'INTEGER', 'leave', 'Maximum annual leave days per year', true),
('leave.max_sick_days', '10', 'INTEGER', 'leave', 'Maximum sick leave days per year', true),
('leave.max_casual_days', '5', 'INTEGER', 'leave', 'Maximum casual leave days per year', true),
('leave.approval_levels', '1', 'INTEGER', 'leave', 'Number of approval levels required for leave requests', true),
('leave.carryover_enabled', 'false', 'BOOLEAN', 'leave', 'Allow carrying over unused leave to next year', true),
('leave.carryover_max_days', '5', 'INTEGER', 'leave', 'Maximum days that can be carried over', true),
('leave.min_notice_days', '3', 'INTEGER', 'leave', 'Minimum days notice required for leave request', true),
('leave.allow_negative_balance', 'false', 'BOOLEAN', 'leave', 'Allow employees to take leave with negative balance', true),
('leave.accrual_frequency', 'MONTHLY', 'STRING', 'leave', 'Leave accrual frequency: MONTHLY, QUARTERLY, YEARLY', true),
('leave.accrual_rate', '1.67', 'DECIMAL', 'leave', 'Monthly leave accrual rate (days)', true);

-- Employee configurations
INSERT INTO tabepm.configuration_defaults (config_key, config_value, data_type, category, description, is_editable) VALUES
('employee.probation_days', '90', 'INTEGER', 'employee', 'Probation period in days for new employees', true),
('employee.require_manager', 'true', 'BOOLEAN', 'employee', 'Require manager assignment for new employees', true),
('employee.auto_generate_id', 'true', 'BOOLEAN', 'employee', 'Auto-generate employee ID', true),
('employee.id_prefix', 'EMP', 'STRING', 'employee', 'Prefix for auto-generated employee IDs', true),
('employee.id_length', '6', 'INTEGER', 'employee', 'Length of numeric part in employee ID', true),
('employee.require_department', 'true', 'BOOLEAN', 'employee', 'Require department assignment', true),
('employee.allow_remote_work', 'false', 'BOOLEAN', 'employee', 'Enable remote work option', true),
('employee.default_work_hours', '8', 'INTEGER', 'employee', 'Default work hours per day', true);

-- Notification configurations
INSERT INTO tabepm.configuration_defaults (config_key, config_value, data_type, category, description, is_editable) VALUES
('notification.email_enabled', 'true', 'BOOLEAN', 'notification', 'Enable email notifications', true),
('notification.sms_enabled', 'false', 'BOOLEAN', 'notification', 'Enable SMS notifications', true),
('notification.push_enabled', 'false', 'BOOLEAN', 'notification', 'Enable push notifications', true),
('notification.leave_request_notify', 'true', 'BOOLEAN', 'notification', 'Send notification on leave request', true),
('notification.leave_approval_notify', 'true', 'BOOLEAN', 'notification', 'Send notification on leave approval/rejection', true),
('notification.employee_onboard_notify', 'true', 'BOOLEAN', 'notification', 'Send notification on employee onboarding', true);

-- Attendance configurations
INSERT INTO tabepm.configuration_defaults (config_key, config_value, data_type, category, description, is_editable) VALUES
('attendance.work_start_time', '09:00', 'STRING', 'attendance', 'Standard work start time (HH:mm)', true),
('attendance.work_end_time', '17:00', 'STRING', 'attendance', 'Standard work end time (HH:mm)', true),
('attendance.grace_period_minutes', '15', 'INTEGER', 'attendance', 'Grace period for late arrival (minutes)', true),
('attendance.overtime_enabled', 'true', 'BOOLEAN', 'attendance', 'Allow overtime tracking', true),
('attendance.overtime_rate', '1.5', 'DECIMAL', 'attendance', 'Overtime pay rate multiplier', true),
('attendance.weekend_days', '["SATURDAY","SUNDAY"]', 'JSON', 'attendance', 'Weekend days (JSON array)', true);

-- Payroll configurations
INSERT INTO tabepm.configuration_defaults (config_key, config_value, data_type, category, description, is_editable) VALUES
('payroll.pay_frequency', 'MONTHLY', 'STRING', 'payroll', 'Pay frequency: WEEKLY, BIWEEKLY, MONTHLY', true),
('payroll.pay_day', '25', 'INTEGER', 'payroll', 'Day of month for salary payment', true),
('payroll.currency', 'USD', 'STRING', 'payroll', 'Default currency for payroll', true),
('payroll.tax_enabled', 'true', 'BOOLEAN', 'payroll', 'Enable tax calculations', true),
('payroll.benefits_enabled', 'true', 'BOOLEAN', 'payroll', 'Enable benefits deductions', true);

-- System configurations (non-editable by tenants)
INSERT INTO tabepm.configuration_defaults (config_key, config_value, data_type, category, description, is_editable) VALUES
('system.date_format', 'yyyy-MM-dd', 'STRING', 'system', 'Date format for display', false),
('system.datetime_format', 'yyyy-MM-dd HH:mm:ss', 'STRING', 'system', 'DateTime format for display', false),
('system.timezone', 'UTC', 'STRING', 'system', 'Default timezone', true),
('system.locale', 'en_US', 'STRING', 'system', 'Default locale', true),
('system.page_size', '20', 'INTEGER', 'system', 'Default page size for pagination', true),
('system.max_upload_size_mb', '10', 'INTEGER', 'system', 'Maximum file upload size in MB', false);

-- ============================================================================
-- Seed tenant-specific configurations
-- ============================================================================

-- TechCorp (tenant_001): Tech startup with unlimited PTO
INSERT INTO tabepm.tenant_configurations (tenant_id, config_key, config_value, updated_by) VALUES
('tenant_001', 'leave.max_annual_days', '999', 'system'),
('tenant_001', 'leave.carryover_enabled', 'false', 'system'),
('tenant_001', 'leave.approval_levels', '1', 'system'),
('tenant_001', 'employee.id_prefix', 'TECH', 'system'),
('tenant_001', 'employee.allow_remote_work', 'true', 'system'),
('tenant_001', 'notification.push_enabled', 'true', 'system'),
('tenant_001', 'system.timezone', 'America/Los_Angeles', 'system');

-- HealthCare Inc (tenant_002): Healthcare with more leave and approvals
INSERT INTO tabepm.tenant_configurations (tenant_id, config_key, config_value, updated_by) VALUES
('tenant_002', 'leave.max_annual_days', '25', 'system'),
('tenant_002', 'leave.max_sick_days', '15', 'system'),
('tenant_002', 'leave.approval_levels', '3', 'system'),
('tenant_002', 'leave.carryover_enabled', 'true', 'system'),
('tenant_002', 'leave.carryover_max_days', '10', 'system'),
('tenant_002', 'employee.id_prefix', 'HC', 'system'),
('tenant_002', 'employee.probation_days', '60', 'system'),
('tenant_002', 'attendance.grace_period_minutes', '10', 'system'),
('tenant_002', 'system.timezone', 'America/New_York', 'system');

-- ManufacturingCo (tenant_003): Manufacturing with longer probation, strict attendance
INSERT INTO tabepm.tenant_configurations (tenant_id, config_key, config_value, updated_by) VALUES
('tenant_003', 'employee.probation_days', '180', 'system'),
('tenant_003', 'leave.min_notice_days', '7', 'system'),
('tenant_003', 'leave.approval_levels', '2', 'system'),
('tenant_003', 'employee.id_prefix', 'MFG', 'system'),
('tenant_003', 'attendance.grace_period_minutes', '5', 'system'),
('tenant_003', 'attendance.overtime_rate', '2.0', 'system'),
('tenant_003', 'payroll.pay_frequency', 'BIWEEKLY', 'system'),
('tenant_003', 'system.timezone', 'America/Chicago', 'system');

-- ============================================================================
-- Comments
-- ============================================================================
COMMENT ON TABLE tabepm.configuration_defaults IS 'System-wide default configuration values';
COMMENT ON TABLE tabepm.tenant_configurations IS 'Tenant-specific configuration overrides';
COMMENT ON COLUMN tabepm.configuration_defaults.is_editable IS 'If false, tenants cannot override this configuration';
COMMENT ON COLUMN tabepm.configuration_defaults.validation_rule IS 'Optional validation rule (regex or range like "1-100")';