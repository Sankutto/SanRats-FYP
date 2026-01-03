-- Add demo routes for validation flow demonstration

-- Get the backend ID for employee-service
DO $$
DECLARE
    backend_id_var UUID;
BEGIN
    -- Get or create employee-service backend
    SELECT id INTO backend_id_var FROM backends WHERE name = 'employee-service';
    
    IF backend_id_var IS NULL THEN
        INSERT INTO backends (name, base_url, health_check_path, created_at, updated_at)
        VALUES ('employee-service', 'http://employee-service:8081', '/actuator/health', NOW(), NOW())
        RETURNING id INTO backend_id_var;
    END IF;

    -- Add route for default-tenant (no customization required)
    DELETE FROM routes WHERE tenant_id = 'default-tenant' AND path_pattern = '/api/v1/proxy/demo/validation';
    INSERT INTO routes (
        tenant_id, 
        path_pattern, 
        backend_id, 
        backend_path, 
        methods, 
        enabled, 
        require_auth,
        created_at, 
        updated_at
    )
    VALUES (
        'default-tenant',
        '/api/v1/proxy/demo/validation',
        backend_id_var,
        '/api/demo/validation-test',
        ARRAY['GET'],
        true,
        false,
        NOW(),
        NOW()
    );

    -- Add route for custom-tenant (customization required)
    DELETE FROM routes WHERE tenant_id = 'custom-tenant' AND path_pattern = '/api/v1/proxy/demo/validation';
    INSERT INTO routes (
        tenant_id, 
        path_pattern, 
        backend_id, 
        backend_path, 
        methods, 
        enabled, 
        require_auth,
        created_at, 
        updated_at
    )
    VALUES (
        'custom-tenant',
        '/api/v1/proxy/demo/validation',
        backend_id_var,
        '/api/demo/validation-test',
        ARRAY['GET'],
        true,
        false,
        NOW(),
        NOW()
    );

    -- Add employees list route for default-tenant
    DELETE FROM routes WHERE tenant_id = 'default-tenant' AND path_pattern = '/api/v1/proxy/employees';
    INSERT INTO routes (
        tenant_id, 
        path_pattern, 
        backend_id, 
        backend_path, 
        methods, 
        enabled, 
        require_auth,
        created_at, 
        updated_at
    )
    VALUES (
        'default-tenant',
        '/api/v1/proxy/employees',
        backend_id_var,
        '/api/demo/employees/list',
        ARRAY['GET'],
        true,
        false,
        NOW(),
        NOW()
    );

    -- Add employees list route for custom-tenant
    DELETE FROM routes WHERE tenant_id = 'custom-tenant' AND path_pattern = '/api/v1/proxy/employees';
    INSERT INTO routes (
        tenant_id, 
        path_pattern, 
        backend_id, 
        backend_path, 
        methods, 
        enabled, 
        require_auth,
        created_at, 
        updated_at
    )
    VALUES (
        'custom-tenant',
        '/api/v1/proxy/employees',
        backend_id_var,
        '/api/demo/employees/list',
        ARRAY['GET'],
        true,
        false,
        NOW(),
        NOW()
    );

END $$;

-- Verify routes were created
SELECT 
    r.tenant_id,
    r.path_pattern,
    r.backend_path,
    r.methods,
    r.enabled,
    b.name as backend_name,
    b.base_url
FROM routes r
JOIN backends b ON r.backend_id = b.id
WHERE r.tenant_id IN ('default-tenant', 'custom-tenant')
ORDER BY r.tenant_id, r.path_pattern;
