-- ============================================================================
-- MIDDLEWARE DASHBOARD DEMO DATA (Simplified for Actual Schema)
-- ============================================================================
-- This script creates comprehensive demo data for the dashboard
-- Adapted to match the actual database schema
-- ============================================================================

-- ============================================================================
-- SECTION 1: TENANT CONFIGURATIONS
-- ============================================================================

-- 1. Healthcare Enterprise Tenant
INSERT INTO tenant_configs (tenant_id, tenant_name, tier, status, allowed_routes, enabled_extensions, customization_config, created_by, updated_by, created_at, updated_at)
VALUES 
    ('healthcare-corp', 'HealthCare Corporation', 'enterprise', 'active',
     '["GET /api/v1/patients/*", "POST /api/v1/patients/*", "GET /api/v1/appointments/*", "GET /api/v1/medical-records/*"]'::jsonb,
     '["HEALTH-001", "HEALTH-002", "HEALTH-003"]'::jsonb,
     '{"rate_limit_per_minute": 1000, "rate_limit_per_hour": 50000, "circuit_breaker_enabled": true, "circuit_breaker_threshold": 10, "cache_enabled": true, "cache_ttl": 300}'::jsonb,
     'admin@sanrats.com', 'admin@sanrats.com', 
     NOW() - INTERVAL '90 days', NOW() - INTERVAL '1 day')
ON CONFLICT (tenant_id) DO UPDATE
SET tenant_name = 'HealthCare Corporation',
    tier = 'enterprise',
    status = 'active',
    allowed_routes = '["GET /api/v1/patients/*", "POST /api/v1/patients/*", "GET /api/v1/appointments/*", "GET /api/v1/medical-records/*"]'::jsonb,
    enabled_extensions = '["HEALTH-001", "HEALTH-002", "HEALTH-003"]'::jsonb,
    customization_config = '{"rate_limit_per_minute": 1000, "rate_limit_per_hour": 50000, "circuit_breaker_enabled": true, "circuit_breaker_threshold": 10, "cache_enabled": true, "cache_ttl": 300}'::jsonb,
    updated_at = NOW() - INTERVAL '1 day';

-- 2. FinTech Startup
INSERT INTO tenant_configs (tenant_id, tenant_name, tier, status, allowed_routes, enabled_extensions, customization_config, created_by, updated_by, created_at, updated_at)
VALUES 
    ('fintech-startup', 'FinTech Startup Inc', 'pro', 'active',
     '["POST /api/v1/transactions/*", "GET /api/v1/accounts/*", "POST /api/v1/payments/*"]'::jsonb,
     '["FIN-001", "FIN-002"]'::jsonb,
     '{"rate_limit_per_minute": 500, "rate_limit_per_hour": 25000, "circuit_breaker_enabled": true, "circuit_breaker_threshold": 5, "cache_enabled": true, "cache_ttl": 180}'::jsonb,
     'admin@sanrats.com', 'admin@sanrats.com',
     NOW() - INTERVAL '60 days', NOW() - INTERVAL '5 hours')
ON CONFLICT (tenant_id) DO UPDATE
SET tenant_name = 'FinTech Startup Inc',
    tier = 'pro',
    status = 'active',
    allowed_routes = '["POST /api/v1/transactions/*", "GET /api/v1/accounts/*", "POST /api/v1/payments/*"]'::jsonb,
    enabled_extensions = '["FIN-001", "FIN-002"]'::jsonb,
    customization_config = '{"rate_limit_per_minute": 500, "rate_limit_per_hour": 25000, "circuit_breaker_enabled": true, "circuit_breaker_threshold": 5, "cache_enabled": true, "cache_ttl": 180}'::jsonb,
    updated_at = NOW() - INTERVAL '5 hours';

-- 3. E-Commerce Platform
INSERT INTO tenant_configs (tenant_id, tenant_name, tier, status, allowed_routes, customization_config, created_by, updated_by, created_at, updated_at)
VALUES 
    ('ecommerce-basic', 'ShopEasy Platform', 'basic', 'active',
     '["GET /api/v1/products/*", "POST /api/v1/orders/*", "GET /api/v1/orders/*"]'::jsonb,
     '{"rate_limit_per_minute": 100, "rate_limit_per_hour": 5000, "circuit_breaker_enabled": false, "cache_enabled": true, "cache_ttl": 600}'::jsonb,
     'admin@sanrats.com', 'admin@sanrats.com',
     NOW() - INTERVAL '30 days', NOW() - INTERVAL '2 days')
ON CONFLICT (tenant_id) DO UPDATE
SET tenant_name = 'ShopEasy Platform',
    tier = 'basic',
    status = 'active',
    allowed_routes = '["GET /api/v1/products/*", "POST /api/v1/orders/*", "GET /api/v1/orders/*"]'::jsonb,
    customization_config = '{"rate_limit_per_minute": 100, "rate_limit_per_hour": 5000, "circuit_breaker_enabled": false, "cache_enabled": true, "cache_ttl": 600}'::jsonb,
    updated_at = NOW() - INTERVAL '2 days';

-- 4. Education Services (Suspended)
INSERT INTO tenant_configs (tenant_id, tenant_name, tier, status, allowed_routes, enabled_extensions, customization_config, created_by, updated_by, created_at, updated_at)
VALUES 
    ('edu-services', 'EduLearn Services', 'pro', 'suspended',
     '["GET /api/v1/courses/*", "GET /api/v1/students/*"]'::jsonb,
     '["EDU-001"]'::jsonb,
     '{"rate_limit_per_minute": 300, "rate_limit_per_hour": 15000, "circuit_breaker_enabled": true, "circuit_breaker_threshold": 8, "cache_enabled": true, "cache_ttl": 240}'::jsonb,
     'admin@sanrats.com', 'admin@sanrats.com',
     NOW() - INTERVAL '120 days', NOW() - INTERVAL '10 days')
ON CONFLICT (tenant_id) DO UPDATE
SET tenant_name = 'EduLearn Services',
    tier = 'pro',
    status = 'suspended',
    allowed_routes = '["GET /api/v1/courses/*", "GET /api/v1/students/*"]'::jsonb,
    enabled_extensions = '["EDU-001"]'::jsonb,
    customization_config = '{"rate_limit_per_minute": 300, "rate_limit_per_hour": 15000, "circuit_breaker_enabled": true, "circuit_breaker_threshold": 8, "cache_enabled": true, "cache_ttl": 240}'::jsonb,
    updated_at = NOW() - INTERVAL '10 days';

-- 5. IoT Solutions Provider
INSERT INTO tenant_configs (tenant_id, tenant_name, tier, status, allowed_routes, enabled_extensions, customization_config, created_by, updated_by, created_at, updated_at)
VALUES 
    ('iot-solutions', 'SmartDevices IoT', 'enterprise', 'active',
     '["GET /api/v1/devices/*", "POST /api/v1/telemetry/*", "GET /api/v1/alerts/*", "POST /api/v1/alerts/*"]'::jsonb,
     '["IOT-001", "IOT-002", "IOT-003", "IOT-004"]'::jsonb,
     '{"rate_limit_per_minute": 2000, "rate_limit_per_hour": 100000, "circuit_breaker_enabled": true, "circuit_breaker_threshold": 15, "cache_enabled": true, "cache_ttl": 120}'::jsonb,
     'admin@sanrats.com', 'admin@sanrats.com',
     NOW() - INTERVAL '45 days', NOW() - INTERVAL '3 hours')
ON CONFLICT (tenant_id) DO UPDATE
SET tenant_name = 'SmartDevices IoT',
    tier = 'enterprise',
    status = 'active',
    allowed_routes = '["GET /api/v1/devices/*", "POST /api/v1/telemetry/*", "GET /api/v1/alerts/*", "POST /api/v1/alerts/*"]'::jsonb,
    enabled_extensions = '["IOT-001", "IOT-002", "IOT-003", "IOT-004"]'::jsonb,
    customization_config = '{"rate_limit_per_minute": 2000, "rate_limit_per_hour": 100000, "circuit_breaker_enabled": true, "circuit_breaker_threshold": 15, "cache_enabled": true, "cache_ttl": 120}'::jsonb,
    updated_at = NOW() - INTERVAL '3 hours';

-- ============================================================================
-- SECTION 2: CUSTOMIZATIONS (Extension Points)
-- ============================================================================

-- Healthcare Customizations
INSERT INTO customizations (tenant_id, customization_id, name, description, enabled, approval_status, created_at, updated_at)
VALUES 
    ('healthcare-corp', 'HEALTH-001', 'HIPAA Compliance Filter', 'Filters sensitive patient data based on HIPAA regulations', true, 'approved', NOW() - INTERVAL '80 days', NOW() - INTERVAL '5 days'),
    ('healthcare-corp', 'HEALTH-002', 'Medical Record Enrichment', 'Enriches medical records with additional context from EHR systems', true, 'approved', NOW() - INTERVAL '60 days', NOW() - INTERVAL '10 days'),
    ('healthcare-corp', 'HEALTH-003', 'Appointment Priority Logic', 'Custom logic for prioritizing emergency appointments', true, 'approved', NOW() - INTERVAL '40 days', NOW() - INTERVAL '2 days')
ON CONFLICT (tenant_id, customization_id) DO UPDATE
SET enabled = true, updated_at = NOW();

-- FinTech Customizations
INSERT INTO customizations (tenant_id, customization_id, name, description, enabled, approval_status, created_at, updated_at)
VALUES 
    ('fintech-startup', 'FIN-001', 'Fraud Detection Hook', 'Real-time fraud detection for transactions', true, 'approved', NOW() - INTERVAL '50 days', NOW() - INTERVAL '1 day'),
    ('fintech-startup', 'FIN-002', 'Currency Conversion', 'Dynamic currency conversion for international payments', true, 'approved', NOW() - INTERVAL '30 days', NOW() - INTERVAL '3 days')
ON CONFLICT (tenant_id, customization_id) DO UPDATE
SET enabled = true, updated_at = NOW();

-- Education Customizations
INSERT INTO customizations (tenant_id, customization_id, name, description, enabled, approval_status, created_at, updated_at)
VALUES 
    ('edu-services', 'EDU-001', 'Grade Calculation Engine', 'Custom grading algorithms for different assessment types', false, 'approved', NOW() - INTERVAL '100 days', NOW() - INTERVAL '15 days')
ON CONFLICT (tenant_id, customization_id) DO UPDATE
SET enabled = false, updated_at = NOW();

-- IoT Customizations
INSERT INTO customizations (tenant_id, customization_id, name, description, enabled, approval_status, created_at, updated_at)
VALUES 
    ('iot-solutions', 'IOT-001', 'Device Authentication', 'Enhanced authentication for IoT devices', true, 'approved', NOW() - INTERVAL '40 days', NOW() - INTERVAL '1 day'),
    ('iot-solutions', 'IOT-002', 'Telemetry Aggregation', 'Aggregates telemetry data from multiple sensors', true, 'approved', NOW() - INTERVAL '35 days', NOW() - INTERVAL '2 days'),
    ('iot-solutions', 'IOT-003', 'Alert Routing Logic', 'Routes critical alerts based on severity and location', true, 'approved', NOW() - INTERVAL '25 days', NOW() - INTERVAL '5 hours'),
    ('iot-solutions', 'IOT-004', 'Data Compression', 'Compresses large telemetry payloads for bandwidth optimization', true, 'approved', NOW() - INTERVAL '20 days', NOW() - INTERVAL '1 day')
ON CONFLICT (tenant_id, customization_id) DO UPDATE
SET enabled = true, updated_at = NOW();

-- ============================================================================
-- SECTION 3: REQUEST LOGS (Activity Data for 24h)
-- ============================================================================

-- Healthcare Corp - High volume, mostly successful
INSERT INTO request_logs (request_id, tenant_id, customization_id, method, path, status_code, latency_ms, backend_latency_ms, client_version, backend_version, log_type, severity, message, created_at)
SELECT 
    'req-hc-' || gen_random_uuid()::text,
    'healthcare-corp',
    (ARRAY['HEALTH-001', 'HEALTH-002', 'HEALTH-003', NULL, NULL])[floor(random() * 5 + 1)],
    (ARRAY['GET', 'POST'])[floor(random() * 2 + 1)],
    (ARRAY['/api/v1/patients/', '/api/v1/appointments/', '/api/v1/medical-records/'])[floor(random() * 3 + 1)] || (random() * 1000)::int,
    CASE WHEN random() > 0.05 THEN 200 ELSE (ARRAY[400, 500, 503])[floor(random() * 3 + 1)] END,
    (random() * 100 + 50)::int,
    (random() * 80 + 40)::int,
    '1.0.0',
    '2.3.1',
    'request',
    CASE WHEN random() > 0.05 THEN 'info' ELSE 'error' END,
    'Patient service request processed',
    NOW() - (random() * INTERVAL '24 hours')
FROM generate_series(1, 800);

-- FinTech Startup - Medium volume, very low error rate
INSERT INTO request_logs (request_id, tenant_id, customization_id, method, path, status_code, latency_ms, backend_latency_ms, client_version, backend_version, log_type, severity, message, created_at)
SELECT 
    'req-fin-' || gen_random_uuid()::text,
    'fintech-startup',
    (ARRAY['FIN-001', 'FIN-002', NULL])[floor(random() * 3 + 1)],
    (ARRAY['GET', 'POST'])[floor(random() * 2 + 1)],
    (ARRAY['/api/v1/transactions/', '/api/v1/accounts/', '/api/v1/payments/'])[floor(random() * 3 + 1)] || (random() * 2000)::int,
    CASE WHEN random() > 0.01 THEN 200 ELSE (ARRAY[400, 500])[floor(random() * 2 + 1)] END,
    (random() * 120 + 80)::int,
    (random() * 100 + 60)::int,
    '1.5.2',
    '3.0.0',
    'request',
    CASE WHEN random() > 0.01 THEN 'info' ELSE 'error' END,
    'Transaction processed with fraud check',
    NOW() - (random() * INTERVAL '24 hours')
FROM generate_series(1, 450);

-- E-Commerce Basic - Lower volume, moderate errors
INSERT INTO request_logs (request_id, tenant_id, method, path, status_code, latency_ms, backend_latency_ms, client_version, backend_version, log_type, severity, message, created_at)
SELECT 
    'req-ec-' || gen_random_uuid()::text,
    'ecommerce-basic',
    (ARRAY['GET', 'POST'])[floor(random() * 2 + 1)],
    (ARRAY['/api/v1/products/', '/api/v1/orders/'])[floor(random() * 2 + 1)] || (random() * 500)::int,
    CASE WHEN random() > 0.08 THEN 200 ELSE (ARRAY[404, 500])[floor(random() * 2 + 1)] END,
    (random() * 200 + 100)::int,
    (random() * 180 + 80)::int,
    '1.0.0',
    '1.8.5',
    'request',
    CASE WHEN random() > 0.08 THEN 'info' ELSE 'error' END,
    'Product catalog access',
    NOW() - (random() * INTERVAL '24 hours')
FROM generate_series(1, 280);

-- Education Services - Suspended, old activity only
INSERT INTO request_logs (request_id, tenant_id, customization_id, method, path, status_code, latency_ms, backend_latency_ms, client_version, backend_version, log_type, severity, message, created_at)
SELECT 
    'req-edu-' || gen_random_uuid()::text,
    'edu-services',
    'EDU-001',
    'GET',
    '/api/v1/courses/' || (random() * 100)::int,
    CASE WHEN random() > 0.15 THEN 200 ELSE 500 END,
    (random() * 250 + 150)::int,
    (random() * 200 + 120)::int,
    '1.2.0',
    '2.1.0',
    'request',
    CASE WHEN random() > 0.15 THEN 'info' ELSE 'error' END,
    'Course data retrieved',
    NOW() - INTERVAL '12 days' - (random() * INTERVAL '48 hours')
FROM generate_series(1, 50);

-- IoT Solutions - Very high volume, fast responses
INSERT INTO request_logs (request_id, tenant_id, customization_id, method, path, status_code, latency_ms, backend_latency_ms, client_version, backend_version, log_type, severity, message, created_at)
SELECT 
    'req-iot-' || gen_random_uuid()::text,
    'iot-solutions',
    (ARRAY['IOT-001', 'IOT-002', 'IOT-003', 'IOT-004', NULL])[floor(random() * 5 + 1)],
    (ARRAY['GET', 'POST'])[floor(random() * 2 + 1)],
    (ARRAY['/api/v1/devices/', '/api/v1/telemetry/', '/api/v1/alerts/'])[floor(random() * 3 + 1)] || (random() * 5000)::int,
    CASE WHEN random() > 0.02 THEN 200 ELSE (ARRAY[408, 503])[floor(random() * 2 + 1)] END,
    (random() * 30 + 10)::int,
    (random() * 20 + 5)::int,
    '2.0.0',
    '4.1.2',
    'request',
    CASE WHEN random() > 0.02 THEN 'info' ELSE 'warn' END,
    'IoT device telemetry received',
    NOW() - (random() * INTERVAL '24 hours')
FROM generate_series(1, 1500);

-- ============================================================================
-- VERIFICATION QUERIES
-- ============================================================================

-- Tenant summary
SELECT 
    COUNT(*) as total_tenants,
    COUNT(*) FILTER (WHERE status = 'active') as active_tenants,
    COUNT(*) FILTER (WHERE status = 'suspended') as suspended_tenants,
    COUNT(*) FILTER (WHERE tier = 'enterprise') as enterprise_tier,
    COUNT(*) FILTER (WHERE tier = 'pro') as pro_tier,
    COUNT(*) FILTER (WHERE tier = 'basic') as basic_tier
FROM tenant_configs;

-- Request logs summary (24h)
SELECT 
    tenant_id,
    COUNT(*) as total_requests,
    COUNT(*) FILTER (WHERE status_code = 200) as success_count,
    COUNT(*) FILTER (WHERE status_code != 200) as error_count,
    ROUND(AVG(latency_ms), 2) as avg_latency_ms
FROM request_logs
WHERE created_at > NOW() - INTERVAL '24 hours'
GROUP BY tenant_id
ORDER BY total_requests DESC;

-- Customizations summary
SELECT 
    tenant_id,
    COUNT(*) as total_customizations,
    COUNT(*) FILTER (WHERE enabled = true) as enabled_customizations
FROM customizations
GROUP BY tenant_id
ORDER BY tenant_id;

-- Overall statistics
SELECT 
    COUNT(DISTINCT tenant_id) as unique_tenants_with_activity,
    COUNT(*) as total_requests_24h,
    ROUND(AVG(latency_ms), 2) as avg_latency_ms,
    ROUND(COUNT(*) FILTER (WHERE status_code = 200)::numeric / COUNT(*)::numeric * 100, 2) as success_rate_percentage
FROM request_logs
WHERE created_at > NOW() - INTERVAL '24 hours';

-- ============================================================================
-- SUCCESS!
-- ============================================================================
