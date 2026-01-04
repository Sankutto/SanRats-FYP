-- ============================================================================
-- POLICY BINDINGS DATA (policy_bindings table)
-- ============================================================================
-- This table contains generated policies from templates with specific configurations
-- ============================================================================

-- Clean existing data
DELETE FROM policy_bindings;

-- ============================================================================
-- HEALTHCARE CORPORATION - Policy Bindings
-- ============================================================================

-- 1. Rate limiting policy for all healthcare endpoints
INSERT INTO policy_bindings (tenant_id, policy_template_id, config, priority, route_pattern, enabled, generated_policy)
VALUES (
    'healthcare-corp',
    (SELECT id FROM policy_templates WHERE name = 'rate_limiting'),
    '{"requests_per_minute": 1000, "burst_size": 150, "window": "1m"}'::jsonb,
    100,
    '/api/v1/*',
    true,
    'package tenant.healthcare_corp.rate_limit
    
default allow = true

deny[msg] {
    count(input.requests_in_window) > 1000
    msg := "Rate limit exceeded: 1000 requests per minute"
}'
);

-- 2. Role-based access for patient data
INSERT INTO policy_bindings (tenant_id, policy_template_id, config, priority, route_pattern, customization_id, enabled, generated_policy)
VALUES (
    'healthcare-corp',
    (SELECT id FROM policy_templates WHERE name = 'role_based_access'),
    '{"allowed_roles": ["doctor", "nurse", "admin"], "require_auth": true}'::jsonb,
    110,
    '/api/v1/patients/*',
    'HEALTH-001',
    true,
    'package tenant.healthcare_corp.rbac_patients

import data.roles

default allow = false

allow {
    input.user.roles[_] == "doctor"
}

allow {
    input.user.roles[_] == "nurse"
}

allow {
    input.user.roles[_] == "admin"
}'
);

-- 3. Data masking for sensitive fields
INSERT INTO policy_bindings (tenant_id, policy_template_id, config, priority, route_pattern, customization_id, enabled, generated_policy)
VALUES (
    'healthcare-corp',
    (SELECT id FROM policy_templates WHERE name = 'data_masking'),
    '{"fields_to_mask": ["ssn", "phone", "address"], "mask_pattern": "***", "excluded_roles": ["doctor", "admin"]}'::jsonb,
    90,
    '/api/v1/patients/*',
    'HEALTH-002',
    true,
    'package tenant.healthcare_corp.data_mask

default mask_required = false

mask_required {
    not input.user.roles[_] == "doctor"
    not input.user.roles[_] == "admin"
}

masked_fields = ["ssn", "phone", "address"] {
    mask_required
}'
);

-- ============================================================================
-- FINTECH STARTUP - Policy Bindings
-- ============================================================================

-- 1. Strict authentication with MFA
INSERT INTO policy_bindings (tenant_id, policy_template_id, config, priority, route_pattern, customization_id, enabled, generated_policy)
VALUES (
    'fintech-startup',
    (SELECT id FROM policy_templates WHERE name = 'auth_required'),
    '{"token_required": true, "mfa_required": true, "min_token_age": 1800}'::jsonb,
    120,
    '/api/v1/transactions/*',
    'FIN-001',
    true,
    'package tenant.fintech_startup.auth

default allow = false

allow {
    input.token
    input.mfa_verified == true
    token_age_valid
}

token_age_valid {
    time.now_ns() - input.token_issued_at < 1800000000000
}'
);

-- 2. Transaction rate limiting
INSERT INTO policy_bindings (tenant_id, policy_template_id, config, priority, route_pattern, enabled, generated_policy)
VALUES (
    'fintech-startup',
    (SELECT id FROM policy_templates WHERE name = 'rate_limiting'),
    '{"requests_per_minute": 100, "burst_size": 20, "per_user": true}'::jsonb,
    100,
    '/api/v1/transactions/*',
    true,
    'package tenant.fintech_startup.txn_rate_limit

default allow = true

deny[msg] {
    count(input.user_requests_in_window) > 100
    msg := sprintf("Transaction rate limit exceeded for user %v", [input.user.id])
}'
);

-- 3. Data encryption policy
INSERT INTO policy_bindings (tenant_id, policy_template_id, config, priority, route_pattern, customization_id, enabled, generated_policy)
VALUES (
    'fintech-startup',
    (SELECT id FROM policy_templates WHERE name = 'data_encryption'),
    '{"encryption_algorithm": "AES-256", "fields_to_encrypt": ["card_number", "cvv", "account_number"]}'::jsonb,
    110,
    '/api/v1/payments/*',
    'FIN-002',
    true,
    'package tenant.fintech_startup.encryption

fields_requiring_encryption = ["card_number", "cvv", "account_number"]

default encryption_required = true'
);

-- ============================================================================
-- IOT SOLUTIONS - Policy Bindings
-- ============================================================================

-- 1. IP whitelist for device endpoints
INSERT INTO policy_bindings (tenant_id, policy_template_id, config, priority, route_pattern, customization_id, enabled, generated_policy)
VALUES (
    'iot-solutions',
    (SELECT id FROM policy_templates WHERE name = 'ip_whitelist'),
    '{"allowed_ips": ["10.0.0.0/8", "192.168.0.0/16"], "allow_vpn": true}'::jsonb,
    110,
    '/api/v1/devices/*',
    'IOT-001',
    true,
    'package tenant.iot_solutions.ip_whitelist

import input.client_ip

default allow = false

allow {
    net.cidr_contains("10.0.0.0/8", client_ip)
}

allow {
    net.cidr_contains("192.168.0.0/16", client_ip)
}

allow {
    input.via_vpn == true
}'
);

-- 2. High volume rate limiting for telemetry
INSERT INTO policy_bindings (tenant_id, policy_template_id, config, priority, route_pattern, customization_id, enabled, generated_policy)
VALUES (
    'iot-solutions',
    (SELECT id FROM policy_templates WHERE name = 'rate_limiting'),
    '{"requests_per_minute": 2000, "burst_size": 300, "per_device": true}'::jsonb,
    90,
    '/api/v1/telemetry/*',
    'IOT-002',
    true,
    'package tenant.iot_solutions.telemetry_rate_limit

default allow = true

deny[msg] {
    count(input.device_requests_in_window) > 2000
    msg := sprintf("Telemetry rate limit exceeded for device %v", [input.device_id])
}'
);

-- 3. Device authentication policy
INSERT INTO policy_bindings (tenant_id, policy_template_id, config, priority, route_pattern, enabled, generated_policy)
VALUES (
    'iot-solutions',
    (SELECT id FROM policy_templates WHERE name = 'auth_required'),
    '{"token_required": true, "device_certificate_required": true}'::jsonb,
    100,
    '/api/v1/devices/*',
    true,
    'package tenant.iot_solutions.device_auth

default allow = false

allow {
    input.token
    input.device_certificate
    certificate_valid
}

certificate_valid {
    input.device_certificate.issuer == "IoT-CA"
    input.device_certificate.not_after > time.now_ns()
}'
);

-- ============================================================================
-- E-COMMERCE BASIC - Policy Bindings
-- ============================================================================

-- 1. Basic rate limiting
INSERT INTO policy_bindings (tenant_id, policy_template_id, config, priority, route_pattern, enabled, generated_policy)
VALUES (
    'ecommerce-basic',
    (SELECT id FROM policy_templates WHERE name = 'rate_limiting'),
    '{"requests_per_minute": 100, "burst_size": 50}'::jsonb,
    100,
    '/api/v1/products/*',
    true,
    'package tenant.ecommerce_basic.rate_limit

default allow = true

deny[msg] {
    count(input.requests_in_window) > 100
    msg := "Rate limit exceeded: 100 requests per minute"
}'
);

-- 2. Authentication for orders
INSERT INTO policy_bindings (tenant_id, policy_template_id, config, priority, route_pattern, enabled, generated_policy)
VALUES (
    'ecommerce-basic',
    (SELECT id FROM policy_templates WHERE name = 'auth_required'),
    '{"token_required": true}'::jsonb,
    90,
    '/api/v1/orders/*',
    true,
    'package tenant.ecommerce_basic.order_auth

default allow = false

allow {
    input.token
    token_valid
}

token_valid {
    input.token != ""
}'
);

-- ============================================================================
-- EDUCATION SERVICES - Policy Bindings (Disabled due to suspension)
-- ============================================================================

-- 1. Authentication (disabled)
INSERT INTO policy_bindings (tenant_id, policy_template_id, config, priority, route_pattern, customization_id, enabled, generated_policy)
VALUES (
    'edu-services',
    (SELECT id FROM policy_templates WHERE name = 'auth_required'),
    '{"token_required": true}'::jsonb,
    100,
    '/api/v1/courses/*',
    'EDU-001',
    false,
    'package tenant.edu_services.auth

default allow = false

allow {
    input.token
}'
);

-- 2. Business hours (disabled)
INSERT INTO policy_bindings (tenant_id, policy_template_id, config, priority, route_pattern, enabled, generated_policy)
VALUES (
    'edu-services',
    (SELECT id FROM policy_templates WHERE name = 'business_hours'),
    '{"start_hour": 6, "end_hour": 22, "timezone": "America/Los_Angeles"}'::jsonb,
    80,
    '/api/v1/grades/*',
    false,
    'package tenant.edu_services.business_hours

import time

default allow = false

allow {
    hour := time.clock([time.now_ns(), "America/Los_Angeles"])[0]
    hour >= 6
    hour <= 22
}'
);

-- ============================================================================
-- UPDATE: Set last_generated_at timestamp
-- ============================================================================

UPDATE policy_bindings 
SET last_generated_at = NOW() 
WHERE last_generated_at IS NULL;

-- ============================================================================
-- VERIFICATION QUERIES
-- ============================================================================

-- Summary by tenant
SELECT 
    pb.tenant_id,
    tc.tenant_name,
    COUNT(pb.id) as total_bindings,
    COUNT(pb.id) FILTER (WHERE pb.enabled = true) as enabled_bindings,
    COUNT(DISTINCT pb.route_pattern) as unique_routes
FROM policy_bindings pb
JOIN tenant_configs tc ON pb.tenant_id = tc.tenant_id
GROUP BY pb.tenant_id, tc.tenant_name
ORDER BY total_bindings DESC;

-- Detailed view
SELECT 
    pb.tenant_id,
    pt.name as template_name,
    pb.route_pattern,
    pb.customization_id,
    pb.enabled,
    pb.priority,
    LENGTH(pb.generated_policy) as policy_size_chars
FROM policy_bindings pb
LEFT JOIN policy_templates pt ON pb.policy_template_id = pt.id
ORDER BY pb.tenant_id, pb.priority DESC;

-- Total count
SELECT 
    COUNT(*) as total_policy_bindings,
    COUNT(*) FILTER (WHERE enabled = true) as enabled_bindings,
    COUNT(*) FILTER (WHERE enabled = false) as disabled_bindings,
    COUNT(DISTINCT tenant_id) as tenants_with_bindings
FROM policy_bindings;

-- ============================================================================
-- DEMO NOTES
-- ============================================================================
-- 
-- Policy Bindings Created: 14 total
-- 
-- Healthcare Corp: 3 bindings (rate limit, RBAC, data masking)
-- FinTech Startup: 3 bindings (auth+MFA, rate limit, encryption)
-- IoT Solutions: 3 bindings (IP whitelist, high-volume rate limit, device auth)
-- E-Commerce Basic: 2 bindings (basic rate limit, auth)
-- Education Services: 2 bindings (both DISABLED - tenant suspended)
-- 
-- Each binding contains:
-- - Configuration from template
-- - Generated Rego policy code
-- - Route pattern it applies to
-- - Priority for evaluation order
-- - Enabled/disabled status
-- - Optional customization_id reference
-- 
-- ============================================================================
