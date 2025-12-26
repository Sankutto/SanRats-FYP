-- =====================================================
-- V11: Add Missing Configuration Keys for TABEPM
-- =====================================================
-- Adds missing configuration keys required by ServiceImpl
-- Must add to configuration_defaults FIRST (foreign key constraint)
-- Then add tenant-specific values to tenant_configurations
-- =====================================================

-- ============================================================================
-- 1. Add missing keys to configuration_defaults
-- ============================================================================

INSERT INTO tabepm.configuration_defaults (config_key, config_value, data_type, category, description, is_editable) VALUES
-- Leave configurations (missing from V8)
('leave.unlimited_pto', 'false', 'BOOLEAN', 'leave', 'Enable unlimited PTO policy (no balance tracking)', true),
('leave.max_consecutive_days', '30', 'INTEGER', 'leave', 'Maximum consecutive days for a single leave request', true),
('leave.require_rejection_reason', 'true', 'BOOLEAN', 'leave', 'Require reason when rejecting leave requests', true),
('leave.default_annual_days', '20', 'INTEGER', 'leave', 'Default annual leave entitlement', true),
('leave.default_sick_days', '15', 'INTEGER', 'leave', 'Default sick leave entitlement', true),
('leave.default_personal_days', '5', 'INTEGER', 'leave', 'Default personal leave entitlement', true),
('leave.default_maternity_days', '90', 'INTEGER', 'leave', 'Default maternity leave entitlement', true),

-- Employee configurations (ensure all exist)
('employee.id_length', '5', 'INTEGER', 'employee', 'Length of numeric part in employee ID', true)

ON CONFLICT (config_key) DO NOTHING;

-- ============================================================================
-- 2. TechCorp (tenant_001) - Tech Startup with Unlimited PTO
-- ============================================================================

INSERT INTO tabepm.tenant_configurations (tenant_id, config_key, config_value, updated_by) VALUES
-- Leave configs
('tenant_001', 'leave.unlimited_pto', 'true', 'V11_migration'),
('tenant_001', 'leave.max_consecutive_days', '30', 'V11_migration'),
('tenant_001', 'leave.require_rejection_reason', 'false', 'V11_migration'),
('tenant_001', 'leave.default_annual_days', '999', 'V11_migration'),
('tenant_001', 'leave.default_sick_days', '15', 'V11_migration'),
('tenant_001', 'leave.default_personal_days', '5', 'V11_migration'),

-- Employee configs
('tenant_001', 'employee.require_department', 'false', 'V11_migration'),
('tenant_001', 'employee.require_manager', 'false', 'V11_migration'),
('tenant_001', 'employee.id_length', '4', 'V11_migration')

ON CONFLICT (tenant_id, config_key) DO UPDATE 
SET config_value = EXCLUDED.config_value,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP;

-- ============================================================================
-- 3. HealthCare Inc (tenant_002) - Healthcare with Tenure-Based Leave
-- ============================================================================

INSERT INTO tabepm.tenant_configurations (tenant_id, config_key, config_value, updated_by) VALUES
-- Leave configs
('tenant_002', 'leave.unlimited_pto', 'false', 'V11_migration'),
('tenant_002', 'leave.max_consecutive_days', '14', 'V11_migration'),
('tenant_002', 'leave.require_rejection_reason', 'true', 'V11_migration'),
('tenant_002', 'leave.default_annual_days', '20', 'V11_migration'),
('tenant_002', 'leave.default_sick_days', '12', 'V11_migration'),
('tenant_002', 'leave.default_personal_days', '5', 'V11_migration'),
('tenant_002', 'leave.default_maternity_days', '84', 'V11_migration'),

-- Employee configs  
('tenant_002', 'employee.require_department', 'true', 'V11_migration'),
('tenant_002', 'employee.require_manager', 'true', 'V11_migration'),
('tenant_002', 'employee.id_length', '5', 'V11_migration')

ON CONFLICT (tenant_id, config_key) DO UPDATE 
SET config_value = EXCLUDED.config_value,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP;

-- ============================================================================
-- 4. ManufacturingCo (tenant_003) - Manufacturing with Strict Policies
-- ============================================================================

INSERT INTO tabepm.tenant_configurations (tenant_id, config_key, config_value, updated_by) VALUES
-- Leave configs
('tenant_003', 'leave.unlimited_pto', 'false', 'V11_migration'),
('tenant_003', 'leave.max_consecutive_days', '10', 'V11_migration'),
('tenant_003', 'leave.require_rejection_reason', 'true', 'V11_migration'),
('tenant_003', 'leave.default_annual_days', '15', 'V11_migration'),
('tenant_003', 'leave.default_sick_days', '10', 'V11_migration'),
('tenant_003', 'leave.default_personal_days', '3', 'V11_migration'),

-- Employee configs
('tenant_003', 'employee.require_department', 'true', 'V11_migration'),
('tenant_003', 'employee.require_manager', 'true', 'V11_migration'),
('tenant_003', 'employee.id_length', '4', 'V11_migration')

ON CONFLICT (tenant_id, config_key) DO UPDATE 
SET config_value = EXCLUDED.config_value,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP;

-- ============================================================================
-- 5. Verification Query
-- ============================================================================
-- Run this to verify new configs were added:
--
-- SELECT tc.tenant_id, t.tenant_name, tc.config_key, tc.config_value
-- FROM tabepm.tenant_configurations tc
-- JOIN tabepm.tenants t ON tc.tenant_id = t.tenant_id
-- WHERE tc.config_key LIKE 'leave.%' OR tc.config_key LIKE 'employee.%'
-- ORDER BY tc.tenant_id, tc.config_key;
--
-- Expected: ~30 configurations (10 per tenant)