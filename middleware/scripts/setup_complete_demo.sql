-- ============================================================================
-- Complete Demo Setup SQL
-- Run this to prepare everything for VIVA demonstration
-- ============================================================================

-- Create entry in tenants table first (parent table)
INSERT INTO tenants (tenant_id, name, tier, status, has_customizations, enabled_extensions, created_at, updated_at)
VALUES ('demo-retail-corp', 'Demo Retail Corporation', 'enterprise', 'active', true,
'["RETAIL-001", "RETAIL-002", "RETAIL-003"]'::jsonb, NOW(), NOW())
ON CONFLICT (tenant_id) DO UPDATE 
SET name = EXCLUDED.name,
    tier = EXCLUDED.tier,
    status = EXCLUDED.status,
    has_customizations = true,
    enabled_extensions = EXCLUDED.enabled_extensions,
    updated_at = NOW();

-- Create Demo Retail Tenant Configuration
INSERT INTO tenant_configs (tenant_id, tenant_name, tier, status, allowed_routes, enabled_extensions, customization_config, created_by, updated_by)
VALUES ('demo-retail-corp', 'Demo Retail Corporation', 'enterprise', 'active', 
'["GET /api/v1/products/*", "POST /api/v1/products/*", "GET /api/v1/inventory/*", "POST /api/v1/orders/*", "GET /api/v1/orders/*"]'::jsonb, 
'["RETAIL-001", "RETAIL-002", "RETAIL-003"]'::jsonb, 
'{"rate_limit_per_minute": 800, "circuit_breaker_enabled": true, "cache_enabled": true}'::jsonb, 
'admin@sanrats.com', 'admin@sanrats.com')
ON CONFLICT (tenant_id) DO UPDATE 
SET tenant_name = EXCLUDED.tenant_name, 
    tier = EXCLUDED.tier,
    status = EXCLUDED.status,
    enabled_extensions = EXCLUDED.enabled_extensions,
    updated_at = NOW();

-- Add Customizations (3 valid, 1 invalid for rejection test)
INSERT INTO customizations (tenant_id, customization_id, name, description, enabled, approval_status, created_at, updated_at)
VALUES 
('demo-retail-corp', 'RETAIL-001', 'Inventory Sync', 'Real-time inventory synchronization', true, 'approved', NOW(), NOW()),
('demo-retail-corp', 'RETAIL-002', 'Price Calculator', 'Dynamic pricing engine', true, 'approved', NOW(), NOW()),
('demo-retail-corp', 'RETAIL-003', 'Loyalty Points', 'Calculate loyalty points', true, 'approved', NOW(), NOW()),
('demo-retail-corp', 'RETAIL-INVALID', 'Test Invalid', 'NOT in enabled_extensions - for rejection demo', true, 'approved', NOW(), NOW())
ON CONFLICT (tenant_id, customization_id) DO UPDATE 
SET name = EXCLUDED.name,
    description = EXCLUDED.description,
    enabled = EXCLUDED.enabled,
    updated_at = NOW();

-- Verification
\echo '==================================================='
\echo '  Demo Setup Complete!'
\echo '==================================================='
\echo ''

SELECT tenant_id, tenant_name, tier, status, 
       jsonb_array_length(enabled_extensions) as enabled_count
FROM tenant_configs 
WHERE tenant_id = 'demo-retail-corp';

\echo ''
\echo 'Customizations:'

SELECT customization_id, name, enabled, approval_status
FROM customizations 
WHERE tenant_id = 'demo-retail-corp'
ORDER BY customization_id;

\echo ''
\echo '==================================================='
\echo '  Test Commands:'
\echo '==================================================='
\echo ''
\echo 'Valid Request (will succeed):'
\echo 'curl -X POST http://localhost:8080/api/v1/products \'
\echo '  -H "X-Tenant-ID: demo-retail-corp" \'
\echo '  -H "X-Customization-ID: RETAIL-001" \'
\echo '  -d "{\"product\":\"Laptop\"}"'
\echo ''
\echo 'Invalid Request (will be rejected):'
\echo 'curl -X POST http://localhost:8080/api/v1/products \'
\echo '  -H "X-Tenant-ID: demo-retail-corp" \'
\echo '  -H "X-Customization-ID: RETAIL-INVALID" \'
\echo '  -d "{\"product\":\"Tablet\"}"'
\echo ''
