-- Setup Complete Test Data for Policy Enforcement Testing
-- Creates tenant, policies, bindings, and routes

BEGIN;

-- ============================================================
-- 1. CREATE TEST TENANT
-- ============================================================

INSERT INTO tenant_configs (
    id, tenant_id, tenant_name, tier, status,
    enabled_extensions, 
    policy_mode, default_policy_tier,
    created_by, updated_by
) VALUES 
(
    gen_random_uuid(),
    'test-tenant-premium',
    'Premium Test Tenant',
    'pro',
    'active',
    '["circuit_breaker", "rate_limiting", "caching", "monitoring"]'::jsonb,
    'POLICY_MANAGED',
    'pro',
    'test_script',
    'test_script'
)
ON CONFLICT (tenant_id) DO UPDATE SET
    tenant_name = EXCLUDED.tenant_name,
    tier = EXCLUDED.tier,
    enabled_extensions = EXCLUDED.enabled_extensions;

-- ============================================================
-- 2. CREATE POLICY VERSIONS (Generated Policies)
-- ============================================================

-- Create a policy version for tier-based extensions
INSERT INTO policy_versions (
    id, name, version, rego_content,
    author, is_active
) VALUES
(
    'policy-test-tenant-premium-extensions',
    'test_tenant_premium_tier_extensions',
    'v1.0.0',
    '# Tier-Based Extension Policy for test-tenant-premium
package tenant.extension

import future.keywords.if
import future.keywords.in

default allow := false

# Tenant tier configuration
tenant_tier := "pro"
tenant_id := "test-tenant-premium"

# Pro tier allowed extensions
allowed_extensions := [
    "basic_routing",
    "rate_limiting",
    "caching",
    "monitoring",
    "circuit_breaker",
    "load_balancing"
]

# Allow if extension is in tier allowlist
allow if {
    input.tenant_id == tenant_id
    input.extension in allowed_extensions
}

# Evaluation metadata
metadata := {
    "tier": tenant_tier,
    "tenant_id": tenant_id,
    "policy_version": "v1.0.0"
}',
    'test_script',
    true
),
(
    'policy-test-tenant-premium-routes',
    'test_tenant_premium_route_access',
    'v1.0.0',
    '# Route Access Policy for test-tenant-premium
package tenant.route

import future.keywords.if
import future.keywords.in

default allow := true  # Pro tier gets broad access

tenant_tier := "pro"
tenant_id := "test-tenant-premium"

# Pro tier gets access to most routes
allowed_route_prefixes := [
    "/api/v1/",
    "/api/v2/"
]

# Block only admin routes
blocked_paths := [
    "/api/v1/admin",
    "/api/v2/admin"
]

# Allow if route matches allowed prefix and not blocked
allow if {
    input.tenant_id == tenant_id
    some prefix in allowed_route_prefixes
    startswith(input.path, prefix)
    not is_blocked
}

is_blocked if {
    some blocked in blocked_paths
    startswith(input.path, blocked)
}

metadata := {
    "tier": tenant_tier,
    "policy_type": "route_access"
}',
    'test_script',
    true
)
ON CONFLICT (id) DO UPDATE SET
    rego_content = EXCLUDED.rego_content,
    version = EXCLUDED.version;

-- ============================================================
-- 3. CREATE POLICY BINDINGS FOR TENANT
-- ============================================================

-- Get the tier-based extension template ID
DO $$
DECLARE
    v_template_id UUID;
BEGIN
    SELECT id INTO v_template_id 
    FROM policy_templates 
    WHERE name = 'tier_based_extensions' 
    LIMIT 1;

    IF v_template_id IS NOT NULL THEN
        -- Create binding for default customization
        INSERT INTO tenant_policy_bindings (
            id,
            tenant_id,
            policy_template_id,
            parameters,
            generated_policy_id,
            binding_name,
            priority,
            is_active,
            is_default,
            customization_id,
            generation_status,
            last_generated_at,
            created_by
        ) VALUES (
            gen_random_uuid(),
            'test-tenant-premium',
            v_template_id,
            '{
                "TIER": "pro",
                "TENANT_ID": "test-tenant-premium",
                "PRO_EXTENSIONS": ["basic_routing", "rate_limiting", "caching", "monitoring", "circuit_breaker", "load_balancing"]
            }'::jsonb,
            'policy-test-tenant-premium-extensions',
            'Pro Tier Extensions - Default',
            100,
            true,
            true,
            NULL,
            'GENERATED',
            CURRENT_TIMESTAMP,
            'test_script'
        )
        ON CONFLICT (tenant_id, policy_template_id, COALESCE(customization_id, ''))
        DO UPDATE SET
            parameters = EXCLUDED.parameters,
            generated_policy_id = EXCLUDED.generated_policy_id,
            generation_status = 'GENERATED',
            last_generated_at = CURRENT_TIMESTAMP;

        -- Create binding for customization C999
        INSERT INTO tenant_policy_bindings (
            id,
            tenant_id,
            policy_template_id,
            parameters,
            generated_policy_id,
            binding_name,
            priority,
            is_active,
            is_default,
            customization_id,
            generation_status,
            last_generated_at,
            created_by
        ) VALUES (
            gen_random_uuid(),
            'test-tenant-premium',
            v_template_id,
            '{
                "TIER": "pro",
                "TENANT_ID": "test-tenant-premium",
                "PRO_EXTENSIONS": ["basic_routing", "rate_limiting", "caching", "monitoring", "circuit_breaker"]
            }'::jsonb,
            'policy-test-tenant-premium-extensions',
            'Pro Tier Extensions - C999 Custom',
            200,
            true,
            false,
            'C999',
            'GENERATED',
            CURRENT_TIMESTAMP,
            'test_script'
        )
        ON CONFLICT (tenant_id, policy_template_id, COALESCE(customization_id, ''))
        DO UPDATE SET
            parameters = EXCLUDED.parameters,
            priority = EXCLUDED.priority,
            generation_status = 'GENERATED';
    END IF;
END $$;

-- ============================================================
-- 4. CREATE TEST ROUTES AND BACKENDS
-- ============================================================

-- Ensure route exists and points to mock backend
INSERT INTO routes (
    id, tenant_id, path, method, 
    is_active, description, created_by
) VALUES (
    '0e452b57-83fb-4f1b-86d9-c7f3dddaa12c',
    'test-tenant-premium',
    '/api/v1/proxy/users',
    'GET',
    true,
    'Test route for users endpoint',
    'test_script'
)
ON CONFLICT (id) DO UPDATE SET
    tenant_id = EXCLUDED.tenant_id,
    is_active = true;

-- Ensure backend points to mock server
INSERT INTO backends (
    id, route_id, name, url,
    is_active, is_healthy, priority, weight,
    created_by
) VALUES (
    gen_random_uuid(),
    '0e452b57-83fb-4f1b-86d9-c7f3dddaa12c',
    'Mock Backend Server',
    'http://localhost:8081',
    true,
    true,
    1,
    100,
    'test_script'
)
ON CONFLICT (route_id, name) DO UPDATE SET
    url = EXCLUDED.url,
    is_active = true,
    is_healthy = true;

COMMIT;

-- ============================================================
-- 5. VERIFY SETUP
-- ============================================================

SELECT '=== TENANT CONFIGURATION ===' as section;
SELECT tenant_id, tenant_name, tier, policy_mode, enabled_extensions
FROM tenant_configs
WHERE tenant_id = 'test-tenant-premium';

SELECT '=== POLICY BINDINGS ===' as section;
SELECT 
    binding_name,
    customization_id,
    is_default,
    priority,
    generation_status,
    generated_policy_id
FROM tenant_policy_bindings
WHERE tenant_id = 'test-tenant-premium'
ORDER BY priority DESC;

SELECT '=== ROUTES AND BACKENDS ===' as section;
SELECT 
    r.path,
    r.method,
    b.name as backend_name,
    b.url as backend_url,
    b.is_healthy
FROM routes r
JOIN backends b ON r.id = b.route_id
WHERE r.tenant_id = 'test-tenant-premium';
