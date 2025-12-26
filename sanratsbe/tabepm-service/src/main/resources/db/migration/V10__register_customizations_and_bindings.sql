-- =====================================================
-- V10: Register Customizations and Create Bindings (FIXED)
-- =====================================================
-- Registers customization services for each tenant
-- Creates bindings between extension points and customizations
-- 
-- FIXED: Updated to match V1 schema structure
-- =====================================================

-- =====================================================
-- 1. Register TechCorp Customizations (tenant_001)
-- =====================================================

-- TechCorp Employee Validation
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config
) VALUES (
    'techcorp-employee-validation',
    'TechCorp Employee Validation',
    'TechCorp validation - requires GitHub username, @techcorp.com email',
    'http://localhost:8091/api/customizations/employee/validation/execute',
    'http://localhost:8091/actuator/health',
    ARRAY['employee.validation.rules'],
    '1.0.0',
    'ACTIVE',
    'tenant_001',
    5000,
    3,
    '{"requiresGithub": true, "emailDomain": "@techcorp.com"}'::jsonb
) ON CONFLICT (customization_id) DO UPDATE 
SET service_endpoint = EXCLUDED.service_endpoint, 
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- TechCorp Employee Onboarding
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config
) VALUES (
    'techcorp-employee-onboarding',
    'TechCorp Employee Onboarding',
    'TechCorp onboarding - GitHub, Slack, JIRA account creation',
    'http://localhost:8091/api/customizations/employee/onboarding/execute',
    'http://localhost:8091/actuator/health',
    ARRAY['employee.onboarding.workflow'],
    '1.0.0',
    'ACTIVE',
    'tenant_001',
    10000,
    2,
    '{"createGithub": true, "createSlack": true, "createJira": true}'::jsonb
) ON CONFLICT (customization_id) DO UPDATE 
SET service_endpoint = EXCLUDED.service_endpoint, 
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- TechCorp Leave Balance (Unlimited PTO)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config
) VALUES (
    'techcorp-leave-balance',
    'TechCorp Unlimited PTO',
    'TechCorp unlimited PTO tracking',
    'http://localhost:8091/api/customizations/leave/balance/execute',
    'http://localhost:8091/actuator/health',
    ARRAY['leave.balance.calculation'],
    '1.0.0',
    'ACTIVE',
    'tenant_001',
    5000,
    3,
    '{"policyType": "UNLIMITED_PTO", "trackingOnly": true}'::jsonb
) ON CONFLICT (customization_id) DO UPDATE 
SET service_endpoint = EXCLUDED.service_endpoint, 
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- TechCorp Leave Approval (Project-Based)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config
) VALUES (
    'techcorp-leave-approval',
    'TechCorp Project-Based Approval',
    'TechCorp project-based approval with auto-approve for short leaves',
    'http://localhost:8091/api/customizations/leave/approval/execute',
    'http://localhost:8091/actuator/health',
    ARRAY['leave.approval.workflow'],
    '1.0.0',
    'ACTIVE',
    'tenant_001',
    5000,
    3,
    '{"approvalLevels": 1, "autoApproveUnder": 3}'::jsonb
) ON CONFLICT (customization_id) DO UPDATE 
SET service_endpoint = EXCLUDED.service_endpoint, 
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- =====================================================
-- 2. Register HealthCare Inc Customizations (tenant_002)
-- =====================================================

-- HealthCare Employee Validation (HIPAA)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config
) VALUES (
    'healthcare-employee-validation',
    'HealthCare HIPAA Validation',
    'HealthCare HIPAA-compliant employee validation',
    'http://localhost:8092/api/customizations/employee/validation/execute',
    'http://localhost:8092/actuator/health',
    ARRAY['employee.validation.rules'],
    '1.0.0',
    'ACTIVE',
    'tenant_002',
    5000,
    3,
    '{"requiresHIPAA": true, "requiresMedicalLicense": true}'::jsonb
) ON CONFLICT (customization_id) DO UPDATE 
SET service_endpoint = EXCLUDED.service_endpoint, 
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- HealthCare Leave Balance (Tenure-Based)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config
) VALUES (
    'healthcare-leave-balance',
    'HealthCare Tenure-Based Accrual',
    'HealthCare tenure-based leave accrual system',
    'http://localhost:8092/api/customizations/leave/balance/execute',
    'http://localhost:8092/actuator/health',
    ARRAY['leave.balance.calculation'],
    '1.0.0',
    'ACTIVE',
    'tenant_002',
    5000,
    3,
    '{"accrualType": "TENURE_BASED", "baseEntitlement": 20, "maxEntitlement": 35}'::jsonb
) ON CONFLICT (customization_id) DO UPDATE 
SET service_endpoint = EXCLUDED.service_endpoint, 
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- HealthCare Leave Approval (Multi-Level Committee)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config
) VALUES (
    'healthcare-leave-approval',
    'HealthCare Committee Approval',
    'HealthCare 3-level committee approval workflow',
    'http://localhost:8092/api/customizations/leave/approval/execute',
    'http://localhost:8092/actuator/health',
    ARRAY['leave.approval.workflow'],
    '1.0.0',
    'ACTIVE',
    'tenant_002',
    8000,
    2,
    '{"approvalLevels": 3, "requiresCommittee": true}'::jsonb
) ON CONFLICT (customization_id) DO UPDATE 
SET service_endpoint = EXCLUDED.service_endpoint, 
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- =====================================================
-- 3. Register ManufacturingCo Customizations (tenant_003)
-- =====================================================

-- Manufacturing Employee Validation (Shift/Safety)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config
) VALUES (
    'manufacturing-employee-validation',
    'Manufacturing Safety Validation',
    'Manufacturing shift and safety certification validation',
    'http://localhost:8093/api/customizations/employee/validation/execute',
    'http://localhost:8093/actuator/health',
    ARRAY['employee.validation.rules'],
    '1.0.0',
    'ACTIVE',
    'tenant_003',
    5000,
    3,
    '{"requiresSafetyCert": true, "requiresShiftAssignment": true}'::jsonb
) ON CONFLICT (customization_id) DO UPDATE 
SET service_endpoint = EXCLUDED.service_endpoint, 
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- Manufacturing Leave Eligibility (Production Calendar)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config
) VALUES (
    'manufacturing-leave-eligibility',
    'Manufacturing Production-Aware Eligibility',
    'Manufacturing production calendar-aware leave eligibility',
    'http://localhost:8093/api/customizations/leave/eligibility/execute',
    'http://localhost:8093/actuator/health',
    ARRAY['leave.eligibility.check'],
    '1.0.0',
    'ACTIVE',
    'tenant_003',
    5000,
    3,
    '{"checkBlackouts": true, "checkMinStaffing": true}'::jsonb
) ON CONFLICT (customization_id) DO UPDATE 
SET service_endpoint = EXCLUDED.service_endpoint, 
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- =====================================================
-- 4. Create Extension Bindings
-- =====================================================
-- Note: Using tabepm.extension_bindings (correct table name from V1)
-- The table uses VARCHAR keys, not integer IDs

-- TechCorp Bindings
INSERT INTO tabepm.extension_bindings (
    tenant_id,
    extension_point_key,
    customization_id,
    priority,
    is_active,
    fallback_policy
) VALUES 
    ('tenant_001', 'employee.validation.rules', 'techcorp-employee-validation', 10, true, 'USE_DEFAULT'),
    ('tenant_001', 'employee.onboarding.workflow', 'techcorp-employee-onboarding', 10, true, 'USE_DEFAULT'),
    ('tenant_001', 'leave.balance.calculation', 'techcorp-leave-balance', 10, true, 'USE_DEFAULT'),
    ('tenant_001', 'leave.approval.workflow', 'techcorp-leave-approval', 10, true, 'USE_DEFAULT')
ON CONFLICT (tenant_id, extension_point_key) DO UPDATE 
SET customization_id = EXCLUDED.customization_id,
    is_active = EXCLUDED.is_active,
    updated_at = CURRENT_TIMESTAMP;

-- HealthCare Inc Bindings
INSERT INTO tabepm.extension_bindings (
    tenant_id,
    extension_point_key,
    customization_id,
    priority,
    is_active,
    fallback_policy
) VALUES 
    ('tenant_002', 'employee.validation.rules', 'healthcare-employee-validation', 10, true, 'USE_DEFAULT'),
    ('tenant_002', 'leave.balance.calculation', 'healthcare-leave-balance', 10, true, 'USE_DEFAULT'),
    ('tenant_002', 'leave.approval.workflow', 'healthcare-leave-approval', 10, true, 'USE_DEFAULT')
ON CONFLICT (tenant_id, extension_point_key) DO UPDATE 
SET customization_id = EXCLUDED.customization_id,
    is_active = EXCLUDED.is_active,
    updated_at = CURRENT_TIMESTAMP;

-- ManufacturingCo Bindings
INSERT INTO tabepm.extension_bindings (
    tenant_id,
    extension_point_key,
    customization_id,
    priority,
    is_active,
    fallback_policy
) VALUES 
    ('tenant_003', 'employee.validation.rules', 'manufacturing-employee-validation', 10, true, 'USE_DEFAULT'),
    ('tenant_003', 'leave.eligibility.check', 'manufacturing-leave-eligibility', 10, true, 'USE_DEFAULT')
ON CONFLICT (tenant_id, extension_point_key) DO UPDATE 
SET customization_id = EXCLUDED.customization_id,
    is_active = EXCLUDED.is_active,
    updated_at = CURRENT_TIMESTAMP;

-- =====================================================
-- 5. Verification Queries
-- =====================================================
-- Run these after migration to verify:

-- List all customizations:
-- SELECT customization_id, name, status, owner_tenant_id, supported_extension_points 
-- FROM tabepm.customizations ORDER BY owner_tenant_id;

-- List all bindings with details:
-- SELECT 
--     b.tenant_id,
--     t.tenant_name,
--     b.extension_point_key,
--     b.customization_id,
--     c.service_endpoint,
--     b.is_active
-- FROM tabepm.extension_bindings b
-- JOIN tabepm.tenants t ON b.tenant_id = t.tenant_id
-- JOIN tabepm.customizations c ON b.customization_id = c.customization_id
-- ORDER BY b.tenant_id, b.extension_point_key;