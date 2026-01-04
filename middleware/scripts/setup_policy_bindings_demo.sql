-- ============================================================================
-- POLICY BINDINGS DEMO DATA
-- ============================================================================
-- Creates policy bindings for all demo tenants to populate the Policy Bindings page
-- ============================================================================

-- Clean existing policy bindings for demo tenants
DELETE FROM tenant_policy_bindings WHERE tenant_id IN (
    'healthcare-corp', 'fintech-startup', 'ecommerce-basic', 'edu-services', 'iot-solutions'
);

-- ============================================================================
-- HEALTHCARE CORPORATION - Enterprise Security Policies
-- ============================================================================

-- 1. Role-based access for patient data
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'healthcare-corp',
    (SELECT id FROM policy_templates WHERE name = 'role_based_access'),
    '/api/v1/patients/*',
    'GET',
    '{"allowed_roles": ["doctor", "nurse", "admin"], "require_all_roles": false}'::jsonb,
    true,
    100,
    'admin@sanrats.com'
);

-- 2. Data masking for sensitive patient information
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'healthcare-corp',
    (SELECT id FROM policy_templates WHERE name = 'data_masking'),
    '/api/v1/patients/*',
    'GET',
    '{"fields_to_mask": ["ssn", "phone", "address"], "mask_pattern": "***", "excluded_roles": ["doctor", "admin"]}'::jsonb,
    true,
    90,
    'admin@sanrats.com'
);

-- 3. Authentication required for medical records
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'healthcare-corp',
    (SELECT id FROM policy_templates WHERE name = 'auth_required'),
    '/api/v1/medical-records/*',
    'GET',
    '{"token_required": true, "min_token_age": 3600}'::jsonb,
    true,
    110,
    'admin@sanrats.com'
);

-- 4. Business hours access for appointments
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'healthcare-corp',
    (SELECT id FROM policy_templates WHERE name = 'business_hours'),
    '/api/v1/appointments/*',
    'POST',
    '{"start_hour": 8, "end_hour": 18, "timezone": "America/New_York", "allowed_days": ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday"]}'::jsonb,
    true,
    80,
    'admin@sanrats.com'
);

-- 5. Rate limiting for API endpoints
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'healthcare-corp',
    (SELECT id FROM policy_templates WHERE name = 'rate_limiting'),
    '/api/v1/*',
    '*',
    '{"requests_per_minute": 1000, "burst_size": 150}'::jsonb,
    true,
    50,
    'admin@sanrats.com'
);

-- ============================================================================
-- FINTECH STARTUP - Financial Security Policies
-- ============================================================================

-- 1. Strict authentication for all transactions
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'fintech-startup',
    (SELECT id FROM policy_templates WHERE name = 'auth_required'),
    '/api/v1/transactions/*',
    '*',
    '{"token_required": true, "min_token_age": 1800, "require_mfa": true}'::jsonb,
    true,
    120,
    'admin@sanrats.com'
);

-- 2. Role-based access for transactions
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'fintech-startup',
    (SELECT id FROM policy_templates WHERE name = 'role_based_access'),
    '/api/v1/transactions/*',
    'POST',
    '{"allowed_roles": ["user", "merchant", "admin"], "require_all_roles": false}'::jsonb,
    true,
    110,
    'admin@sanrats.com'
);

-- 3. Data encryption for payment information
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'fintech-startup',
    (SELECT id FROM policy_templates WHERE name = 'data_encryption'),
    '/api/v1/payments/*',
    '*',
    '{"encryption_algorithm": "AES-256", "fields_to_encrypt": ["card_number", "cvv", "account_number"]}'::jsonb,
    true,
    100,
    'admin@sanrats.com'
);

-- 4. Rate limiting for transaction endpoints
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'fintech-startup',
    (SELECT id FROM policy_templates WHERE name = 'rate_limiting'),
    '/api/v1/transactions/*',
    'POST',
    '{"requests_per_minute": 100, "burst_size": 20}'::jsonb,
    true,
    90,
    'admin@sanrats.com'
);

-- 5. Data masking for account details
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'fintech-startup',
    (SELECT id FROM policy_templates WHERE name = 'data_masking'),
    '/api/v1/accounts/*',
    'GET',
    '{"fields_to_mask": ["account_number", "routing_number"], "mask_pattern": "****", "excluded_roles": ["admin"]}'::jsonb,
    true,
    80,
    'admin@sanrats.com'
);

-- ============================================================================
-- IOT SOLUTIONS - High-Volume IoT Policies
-- ============================================================================

-- 1. IP whitelist for device endpoints
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'iot-solutions',
    (SELECT id FROM policy_templates WHERE name = 'ip_whitelist'),
    '/api/v1/devices/*',
    '*',
    '{"allowed_ips": ["10.0.0.0/8", "192.168.0.0/16"], "allow_vpn": true}'::jsonb,
    true,
    110,
    'admin@sanrats.com'
);

-- 2. Authentication for device registration
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'iot-solutions',
    (SELECT id FROM policy_templates WHERE name = 'auth_required'),
    '/api/v1/devices/*',
    'POST',
    '{"token_required": true, "device_certificate_required": true}'::jsonb,
    true,
    100,
    'admin@sanrats.com'
);

-- 3. High rate limit for telemetry data
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'iot-solutions',
    (SELECT id FROM policy_templates WHERE name = 'rate_limiting'),
    '/api/v1/telemetry/*',
    'POST',
    '{"requests_per_minute": 2000, "burst_size": 300}'::jsonb,
    true,
    90,
    'admin@sanrats.com'
);

-- 4. Role-based access for alerts
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'iot-solutions',
    (SELECT id FROM policy_templates WHERE name = 'role_based_access'),
    '/api/v1/alerts/*',
    'GET',
    '{"allowed_roles": ["admin", "operator", "viewer"], "require_all_roles": false}'::jsonb,
    true,
    80,
    'admin@sanrats.com'
);

-- ============================================================================
-- E-COMMERCE BASIC - Basic Tier Policies
-- ============================================================================

-- 1. Basic rate limiting for products
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'ecommerce-basic',
    (SELECT id FROM policy_templates WHERE name = 'rate_limiting'),
    '/api/v1/products/*',
    '*',
    '{"requests_per_minute": 100, "burst_size": 50}'::jsonb,
    true,
    100,
    'admin@sanrats.com'
);

-- 2. Authentication for order placement
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'ecommerce-basic',
    (SELECT id FROM policy_templates WHERE name = 'auth_required'),
    '/api/v1/orders/*',
    'POST',
    '{"token_required": true}'::jsonb,
    true,
    90,
    'admin@sanrats.com'
);

-- 3. Role-based access for order management
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'ecommerce-basic',
    (SELECT id FROM policy_templates WHERE name = 'role_based_access'),
    '/api/v1/orders/*',
    'GET',
    '{"allowed_roles": ["customer", "admin"], "require_all_roles": false}'::jsonb,
    true,
    80,
    'admin@sanrats.com'
);

-- ============================================================================
-- EDUCATION SERVICES - Suspended Tenant (Policies Disabled)
-- ============================================================================

-- 1. Authentication for courses (disabled due to suspension)
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'edu-services',
    (SELECT id FROM policy_templates WHERE name = 'auth_required'),
    '/api/v1/courses/*',
    '*',
    '{"token_required": true}'::jsonb,
    false,
    100,
    'admin@sanrats.com'
);

-- 2. Role-based access for students (disabled due to suspension)
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'edu-services',
    (SELECT id FROM policy_templates WHERE name = 'role_based_access'),
    '/api/v1/students/*',
    'GET',
    '{"allowed_roles": ["teacher", "admin"], "require_all_roles": false}'::jsonb,
    false,
    90,
    'admin@sanrats.com'
);

-- 3. Business hours for grade submission (disabled due to suspension)
INSERT INTO tenant_policy_bindings (tenant_id, template_id, endpoint_pattern, method, parameters, enabled, priority, created_by)
VALUES (
    'edu-services',
    (SELECT id FROM policy_templates WHERE name = 'business_hours'),
    '/api/v1/grades/*',
    'POST',
    '{"start_hour": 6, "end_hour": 22, "timezone": "America/Los_Angeles", "allowed_days": ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"]}'::jsonb,
    false,
    80,
    'admin@sanrats.com'
);

-- ============================================================================
-- VERIFICATION QUERIES
-- ============================================================================

-- Summary by tenant
SELECT 
    t.tenant_id,
    t.tenant_name,
    t.tier,
    t.status,
    COUNT(tpb.id) as policy_count,
    COUNT(tpb.id) FILTER (WHERE tpb.enabled = true) as enabled_policies,
    COUNT(tpb.id) FILTER (WHERE tpb.enabled = false) as disabled_policies
FROM tenant_configs t
LEFT JOIN tenant_policy_bindings tpb ON t.tenant_id = tpb.tenant_id
WHERE t.tenant_id IN ('healthcare-corp', 'fintech-startup', 'ecommerce-basic', 'edu-services', 'iot-solutions')
GROUP BY t.tenant_id, t.tenant_name, t.tier, t.status
ORDER BY t.tier DESC, t.tenant_id;

-- Detailed view of policy bindings
SELECT 
    tpb.tenant_id,
    pt.name as policy_template,
    pt.category,
    tpb.endpoint_pattern,
    tpb.method,
    tpb.enabled,
    tpb.priority,
    tpb.parameters
FROM tenant_policy_bindings tpb
JOIN policy_templates pt ON tpb.template_id = pt.id
WHERE tpb.tenant_id IN ('healthcare-corp', 'fintech-startup', 'ecommerce-basic', 'edu-services', 'iot-solutions')
ORDER BY tpb.tenant_id, tpb.priority DESC;

-- Total counts
SELECT 
    COUNT(*) as total_bindings,
    COUNT(*) FILTER (WHERE enabled = true) as enabled_bindings,
    COUNT(*) FILTER (WHERE enabled = false) as disabled_bindings,
    COUNT(DISTINCT tenant_id) as tenants_with_bindings,
    COUNT(DISTINCT template_id) as unique_templates_used
FROM tenant_policy_bindings
WHERE tenant_id IN ('healthcare-corp', 'fintech-startup', 'ecommerce-basic', 'edu-services', 'iot-solutions');

-- ============================================================================
-- DEMO GUIDE
-- ============================================================================
-- 
-- Policy Bindings Created:
-- 
-- 1. HEALTHCARE CORP (5 policies):
--    ✅ Role-based access (patients)
--    ✅ Data masking (sensitive fields)
--    ✅ Authentication required (medical records)
--    ✅ Business hours (appointments)
--    ✅ Rate limiting (1000/min)
-- 
-- 2. FINTECH STARTUP (5 policies):
--    ✅ Strict authentication (MFA enabled)
--    ✅ Role-based access (transactions)
--    ✅ Data encryption (payment info)
--    ✅ Rate limiting (100/min transactions)
--    ✅ Data masking (account numbers)
-- 
-- 3. IOT SOLUTIONS (4 policies):
--    ✅ IP whitelist (device security)
--    ✅ Device authentication (certificates)
--    ✅ High rate limit (2000/min telemetry)
--    ✅ Role-based access (alerts)
-- 
-- 4. E-COMMERCE BASIC (3 policies):
--    ✅ Basic rate limiting (100/min)
--    ✅ Authentication (orders)
--    ✅ Role-based access (customer/admin)
-- 
-- 5. EDUCATION SERVICES (3 policies - ALL DISABLED):
--    ⚠️ Authentication (disabled)
--    ⚠️ Role-based access (disabled)
--    ⚠️ Business hours (disabled)
-- 
-- Total: 20 policy bindings across 5 tenants
-- ============================================================================
