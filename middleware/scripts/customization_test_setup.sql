-- Customization Validation Test Setup
-- This script creates different tenant scenarios for testing customization validation

-- Clean up existing test data
DELETE FROM tenant_configs WHERE tenant_id IN ('default-tenant', 'custom-tenant', 'invalid-tenant');
DELETE FROM tenant_customizations WHERE tenant_id IN ('default-tenant', 'custom-tenant', 'invalid-tenant');

-- Scenario 1: Default tenant (NO customizations)
-- This tenant should work WITHOUT customization ID
INSERT INTO tenant_configs (
    id,
    tenant_id,
    tenant_name,
    tier,
    status,
    allowed_routes,
    blocked_routes,
    route_patterns,
    enabled_extensions,
    customization_config,
    rate_limit_per_minute,
    rate_limit_per_hour,
    burst_limit,
    circuit_breaker_enabled,
    circuit_breaker_threshold,
    circuit_breaker_timeout,
    cache_enabled,
    cache_ttl,
    created_by,
    updated_by,
    created_at,
    updated_at
) VALUES (
    gen_random_uuid(),
    'default-tenant',
    'Default Tenant (No Customizations)',
    'basic',
    'active',
    '["*"]'::jsonb,
    '[]'::jsonb,
    '[]'::jsonb,
    '[]'::jsonb,  -- NO extensions enabled
    '{}'::jsonb,
    100,
    5000,
    20,
    true,
    5,
    30,
    true,
    300,
    'system',
    'system',
    NOW(),
    NOW()
);

-- Scenario 2: Tenant WITH customizations enabled
-- This tenant REQUIRES customization ID
INSERT INTO tenant_configs (
    id,
    tenant_id,
    tenant_name,
    tier,
    status,
    allowed_routes,
    blocked_routes,
    route_patterns,
    enabled_extensions,
    customization_config,
    rate_limit_per_minute,
    rate_limit_per_hour,
    burst_limit,
    circuit_breaker_enabled,
    circuit_breaker_threshold,
    circuit_breaker_timeout,
    cache_enabled,
    cache_ttl,
    created_by,
    updated_by,
    created_at,
    updated_at
) VALUES (
    gen_random_uuid(),
    'custom-tenant',
    'Custom Tenant (Has Customizations)',
    'pro',
    'active',
    '["*"]'::jsonb,
    '[]'::jsonb,
    '[]'::jsonb,
    '["api_extensions", "ui_customization", "workflow_automation"]'::jsonb,  -- Extensions enabled
    '{"supports_customization": true, "max_customizations": 10}'::jsonb,
    500,
    10000,
    50,
    true,
    5,
    30,
    true,
    600,
    'system',
    'system',
    NOW(),
    NOW()
);

-- Create tenant_customizations table if not exists
CREATE TABLE IF NOT EXISTS tenant_customizations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    customization_id VARCHAR(255) NOT NULL,
    customization_name VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(50) DEFAULT 'active',
    config JSONB DEFAULT '{}'::jsonb,
    created_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    UNIQUE(tenant_id, customization_id)
);

-- Add valid customizations for custom-tenant
INSERT INTO tenant_customizations (tenant_id, customization_id, customization_name, description, status, created_by)
VALUES 
    ('custom-tenant', 'CUST-001', 'Enterprise Dashboard', 'Custom enterprise dashboard layout', 'active', 'system'),
    ('custom-tenant', 'CUST-002', 'API Integration Pack', 'Extended API capabilities', 'active', 'system'),
    ('custom-tenant', 'CUST-003', 'Advanced Analytics', 'Advanced analytics module', 'active', 'system'),
    ('custom-tenant', 'CUST-999', 'Beta Features', 'Beta testing features', 'active', 'system')
ON CONFLICT (tenant_id, customization_id) DO NOTHING;

-- Update routes to point to mock backend for both tenants
UPDATE routes 
SET target_url = 'http://localhost:8081'
WHERE tenant_id IN ('default-tenant', 'custom-tenant');

-- If no routes exist, create them
INSERT INTO routes (id, tenant_id, path_pattern, target_url, methods, enabled, created_at, updated_at)
SELECT 
    gen_random_uuid(),
    tenant_id,
    '/users',
    'http://localhost:8081',
    ARRAY['GET', 'POST']::text[],
    true,
    NOW(),
    NOW()
FROM (VALUES ('default-tenant'), ('custom-tenant')) AS t(tenant_id)
ON CONFLICT DO NOTHING;

-- Summary output
SELECT 
    tenant_id,
    tenant_name,
    tier,
    status,
    enabled_extensions,
    CASE 
        WHEN jsonb_array_length(enabled_extensions) > 0 THEN 'HAS CUSTOMIZATIONS'
        ELSE 'NO CUSTOMIZATIONS'
    END as customization_status
FROM tenant_configs
WHERE tenant_id IN ('default-tenant', 'custom-tenant')
ORDER BY tenant_id;

\echo '\n✅ Test Setup Complete!'
\echo '\nTest Scenarios:'
\echo '1. default-tenant: NO customizations (should work without X-Customization-ID)'
\echo '2. custom-tenant: HAS customizations (requires valid X-Customization-ID)'
\echo '\nValid Customization IDs for custom-tenant:'
\echo '   - CUST-001, CUST-002, CUST-003, CUST-999'
