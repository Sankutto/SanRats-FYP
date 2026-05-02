-- ============================================================================
-- V17: Register Payroll Extension Points, Customizations, and Bindings
-- ============================================================================
-- This migration registers the payroll-specific extension points that are
-- used by the Python Payroll Service (FastAPI) with the TABEPM Python SDK.
-- It demonstrates the language-agnostic nature of the extension point architecture.
-- ============================================================================

-- ============================================================================
-- 1. Register Payroll Extension Points
-- ============================================================================
INSERT INTO tabepm.extension_points (extension_point_key, service_name, method_name, layer, execution_mode, description, default_timeout_ms, is_active)
VALUES
    ('payroll.salary.calculation', 'payroll-service', 'calculate_salary', 'BUSINESS_LOGIC', 'REPLACE',
     'Base salary calculation with tenant-specific components (stock vesting, shift differential, piece-rate)', 5000, true),
    ('payroll.deductions.calculate', 'payroll-service', 'calculate_deductions', 'BUSINESS_LOGIC', 'BEFORE',
     'Pre-calculate tenant-specific deductions (401k, malpractice insurance, union dues)', 5000, true),
    ('payroll.bonus.calculation', 'payroll-service', 'calculate_bonus', 'BUSINESS_LOGIC', 'REPLACE',
     'Bonus calculation per tenant policy (performance, patient satisfaction, safety)', 5000, true),
    ('payroll.overtime.rules', 'payroll-service', 'calculate_overtime', 'BUSINESS_LOGIC', 'REPLACE',
     'Overtime rules per tenant/industry (exempt, tiered medical, manufacturing union)', 5000, true),
    ('payroll.payslip.generate', 'payroll-service', 'generate_payslip', 'BUSINESS_LOGIC', 'AFTER',
     'Payslip generation and formatting with tenant-specific branding', 5000, true)
ON CONFLICT (extension_point_key) DO NOTHING;

-- ============================================================================
-- 2. Register Payroll Customizations (one per tenant)
-- ============================================================================
INSERT INTO tabepm.customizations (customization_id, name, description, service_endpoint, health_check_endpoint, supported_extension_points, version, status, owner_tenant_id, timeout_ms, retry_count)
VALUES
    ('techcorp-payroll', 'TechCorp Payroll Customization',
     'Stock options, performance bonuses, exempt overtime, 401k matching',
     'http://techcorp-customizations:8091/api/customizations/payroll',
     'http://techcorp-customizations:8091/actuator/health',
     '["payroll.salary.calculation", "payroll.bonus.calculation", "payroll.overtime.rules", "payroll.deductions.calculate"]'::jsonb,
     '1.0.0', 'ACTIVE', 'tenant_001', 5000, 1),

    ('healthcare-payroll', 'HealthCare Payroll Customization',
     'Shift differentials, patient satisfaction bonuses, tiered overtime, malpractice insurance',
     'http://healthcare-customizations:8092/api/customizations/payroll',
     'http://healthcare-customizations:8092/actuator/health',
     '["payroll.salary.calculation", "payroll.bonus.calculation", "payroll.overtime.rules", "payroll.deductions.calculate"]'::jsonb,
     '1.0.0', 'ACTIVE', 'tenant_002', 5000, 1),

    ('manufacturing-payroll', 'Manufacturing Payroll Customization',
     'Piece-rate salary, safety bonuses, union overtime rules, union dues',
     'http://manufacturing-customizations:8093/api/customizations/payroll',
     'http://manufacturing-customizations:8093/actuator/health',
     '["payroll.salary.calculation", "payroll.bonus.calculation", "payroll.overtime.rules", "payroll.deductions.calculate"]'::jsonb,
     '1.0.0', 'ACTIVE', 'tenant_003', 5000, 1)
ON CONFLICT (customization_id) DO NOTHING;

-- ============================================================================
-- 3. Create Payroll Bindings (4 per tenant x 3 tenants = 12 bindings)
--    Note: payroll.payslip.generate is intentionally left unbound to
--    demonstrate default behavior when no customization exists.
-- ============================================================================

-- TechCorp bindings
INSERT INTO tabepm.extension_bindings (tenant_id, extension_point_key, customization_id, priority, is_active, fallback_policy)
VALUES
    ('tenant_001', 'payroll.salary.calculation', 'techcorp-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_001', 'payroll.bonus.calculation', 'techcorp-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_001', 'payroll.overtime.rules', 'techcorp-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_001', 'payroll.deductions.calculate', 'techcorp-payroll', 1, true, 'USE_DEFAULT')
ON CONFLICT (tenant_id, extension_point_key) DO NOTHING;

-- HealthCare bindings
INSERT INTO tabepm.extension_bindings (tenant_id, extension_point_key, customization_id, priority, is_active, fallback_policy)
VALUES
    ('tenant_002', 'payroll.salary.calculation', 'healthcare-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_002', 'payroll.bonus.calculation', 'healthcare-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_002', 'payroll.overtime.rules', 'healthcare-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_002', 'payroll.deductions.calculate', 'healthcare-payroll', 1, true, 'USE_DEFAULT')
ON CONFLICT (tenant_id, extension_point_key) DO NOTHING;

-- Manufacturing bindings
INSERT INTO tabepm.extension_bindings (tenant_id, extension_point_key, customization_id, priority, is_active, fallback_policy)
VALUES
    ('tenant_003', 'payroll.salary.calculation', 'manufacturing-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_003', 'payroll.bonus.calculation', 'manufacturing-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_003', 'payroll.overtime.rules', 'manufacturing-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_003', 'payroll.deductions.calculate', 'manufacturing-payroll', 1, true, 'USE_DEFAULT')
ON CONFLICT (tenant_id, extension_point_key) DO NOTHING;
