-- Update the backend URL to point to mock backend
UPDATE backends 
SET url = 'http://localhost:8081'
WHERE url LIKE 'https://jsonplaceholder%';

-- If no backend exists, insert one
INSERT INTO backends (id, route_id, url, is_active, is_healthy, weight, created_at, updated_at)
SELECT 
    gen_random_uuid(),
    r.id,
    'http://localhost:8081',
    true,
    true,
    100,
    NOW(),
    NOW()
FROM routes r
WHERE r.tenant_id = 'test-tenant'
AND NOT EXISTS (
    SELECT 1 FROM backends b WHERE b.route_id = r.id
);
