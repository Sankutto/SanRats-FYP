INSERT INTO tenant_configs (
    id, tenant_id, tenant_name, tier, status,
    enabled_extensions, rate_limit_per_minute, rate_limit_per_hour,
    circuit_breaker_enabled, cache_enabled,
    created_by, updated_by
) VALUES 
(
    gen_random_uuid(),
    'test-tenant',
    'Test Tenant',
    'pro',
    'active',
    '["circuit_breaker", "rate_limiting", "caching"]'::jsonb,
    100,
    5000,
    true,
    true,
    'system',
    'system'
)
ON CONFLICT (tenant_id) DO NOTHING;
