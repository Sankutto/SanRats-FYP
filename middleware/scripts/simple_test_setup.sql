-- Simple Test Data - Just create tenant and route for testing
BEGIN;

-- Create test tenant (reuse existing test-tenant)
UPDATE tenant_configs 
SET tier = 'pro',
    enabled_extensions = '["circuit_breaker", "rate_limiting", "caching", "monitoring"]'::jsonb
WHERE tenant_id = 'test-tenant';

-- Update route to use test-tenant
UPDATE routes
SET tenant_id = 'test-tenant'
WHERE id = '0e452b57-83fb-4f1b-86d9-c7f3dddaa12c';

-- Update backend URL to point to mock server  
UPDATE backends
SET url = 'http://localhost:8081'
WHERE route_id = '0e452b57-83fb-4f1b-86d9-c7f3dddaa12c';

COMMIT;

-- Verify
SELECT 'Test tenant ready' as status, tenant_id, tier FROM tenant_configs WHERE tenant_id = 'test-tenant';
SELECT 'Route configured' as status, path, method, tenant_id FROM routes WHERE id = '0e452b57-83fb-4f1b-86d9-c7f3dddaa12c';
SELECT 'Backend ready' as status, url FROM backends WHERE route_id = '0e452b57-83fb-4f1b-86d9-c7f3dddaa12c';
