-- Simple Customization Test Setup

-- Delete existing test tenants
DELETE FROM tenant_configs WHERE tenant_id IN ('default-tenant', 'custom-tenant');

-- Tenant 1: Default tenant (NO customizations) - should work WITHOUT customization ID
INSERT INTO tenant_configs (
    id, tenant_id, tenant_name, tier, status,
    allowed_routes, enabled_extensions,
    created_by, updated_by, created_at, updated_at
) VALUES (
    gen_random_uuid(),
    'default-tenant',
    'Default Tenant (No Customizations)',
    'basic',
    'active',
    '["*"]'::jsonb,
    '[]'::jsonb,
    'system',
    'system',
    NOW(),
    NOW()
);

-- Tenant 2: Custom tenant (HAS customizations) - REQUIRES customization ID
INSERT INTO tenant_configs (
    id, tenant_id, tenant_name, tier, status,
    allowed_routes, enabled_extensions, customization_config,
    created_by, updated_by, created_at, updated_at
) VALUES (
    gen_random_uuid(),
    'custom-tenant',
    'Custom Tenant (Has Customizations)',
    'pro',
    'active',
    '["*"]'::jsonb,
    '["api_extensions", "ui_customization"]'::jsonb,
    '{"supports_customization": true}'::jsonb,
    'system',
    'system',
    NOW(),
    NOW()
);

-- For now, skip tenant_customizations inserts - validation will accept any ID if tenant has enabled_extensions
-- (In production, you'd populate this table properly)

