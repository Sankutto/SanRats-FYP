-- Validation Flow Demo Test Data Setup
-- This script ensures all test data is properly configured for the VIVA demo

-- ============================================================================
-- TENANTS SETUP
-- ============================================================================

-- Ensure default-tenant exists without customizations
INSERT INTO tenants (tenant_id, name, tier, status, has_customizations, enabled_extensions, created_at, updated_at)
VALUES ('default-tenant', 'Default Tenant', 'free', 'active', false, '[]'::jsonb, NOW(), NOW())
ON CONFLICT (tenant_id) DO UPDATE
SET name = 'Default Tenant',
    tier = 'free',
    status = 'active',
    has_customizations = false,
    enabled_extensions = '[]'::jsonb,
    updated_at = NOW();

-- Ensure custom-tenant exists with customizations
INSERT INTO tenants (tenant_id, name, tier, status, has_customizations, enabled_extensions, created_at, updated_at)
VALUES ('custom-tenant', 'Custom Tenant', 'enterprise', 'active', true, '["CUST-001", "CUST-002", "CUST-003"]'::jsonb, NOW(), NOW())
ON CONFLICT (tenant_id) DO UPDATE
SET name = 'Custom Tenant',
    tier = 'enterprise',
    status = 'active',
    has_customizations = true,
    enabled_extensions = '["CUST-001", "CUST-002", "CUST-003"]'::jsonb,
    updated_at = NOW();

-- ============================================================================
-- CUSTOMIZATIONS SETUP
-- ============================================================================

-- Remove any existing customizations for custom-tenant to avoid conflicts
DELETE FROM customizations WHERE tenant_id = 'custom-tenant';

-- Add valid customizations for custom-tenant
INSERT INTO customizations (tenant_id, customization_id, name, description, enabled, approval_status, created_at, updated_at)
VALUES 
    ('custom-tenant', 'CUST-001', 'Analytics Module', 'Advanced analytics and reporting customization', true, 'approved', NOW(), NOW()),
    ('custom-tenant', 'CUST-002', 'API Integration', 'External API integration customization', true, 'approved', NOW(), NOW()),
    ('custom-tenant', 'CUST-003', 'Workflow Automation', 'Custom workflow automation rules', true, 'approved', NOW(), NOW());

-- ============================================================================
-- VERIFICATION QUERIES
-- ============================================================================

-- Verify tenants
SELECT 
    tenant_id,
    has_customizations,
    enabled_extensions,
    created_at
FROM tenants
WHERE tenant_id IN ('default-tenant', 'custom-tenant')
ORDER BY tenant_id;

-- Verify customizations
SELECT 
    tenant_id,
    customization_id,
    enabled,
    created_at
FROM customizations
WHERE tenant_id = 'custom-tenant'
ORDER BY customization_id;

-- ============================================================================
-- VALIDATION SUMMARY
-- ============================================================================

-- Expected Configuration:
-- 1. default-tenant: has_customizations = false, no customizations
-- 2. custom-tenant: has_customizations = true, CUST-001, CUST-002, CUST-003

-- Test Scenarios Supported:
-- ✅ Default tenant without customization → PASS (route validation)
-- ✅ Default tenant WITH customization → REJECT (CUSTOMIZATION_NOT_SUPPORTED)
-- ✅ Custom tenant with valid CUST-001/002/003 → PASS (route validation)
-- ✅ Custom tenant WITHOUT customization → REJECT (CUSTOMIZATION_ID_REQUIRED)
-- ✅ Custom tenant with invalid customization → REJECT (INVALID_CUSTOMIZATION_ID)

-- This setup ensures all validation flows work correctly for the VIVA demo!
