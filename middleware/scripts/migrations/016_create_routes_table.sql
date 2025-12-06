-- Routes and Backends for Proxy Configuration

-- Routes table: defines endpoint mappings for tenant services
CREATE TABLE IF NOT EXISTS routes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    path VARCHAR(500) NOT NULL,
    method VARCHAR(10) NOT NULL,
    description TEXT,
    
    -- Routing Strategy
    strategy VARCHAR(50) DEFAULT 'round_robin', -- round_robin, least_connections, ip_hash
    
    -- Timeouts (in seconds)
    timeout INTEGER DEFAULT 30,
    retry_attempts INTEGER DEFAULT 3,
    retry_timeout INTEGER DEFAULT 5,
    
    -- Health Checking
    health_check_enabled BOOLEAN DEFAULT true,
    health_check_path VARCHAR(255),
    health_check_interval INTEGER DEFAULT 30, -- seconds
    
    -- Circuit Breaker
    circuit_breaker_enabled BOOLEAN DEFAULT false,
    
    -- Status
    is_active BOOLEAN DEFAULT true,
    
    -- Metadata
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    -- Constraints
    CONSTRAINT unique_tenant_route UNIQUE (tenant_id, path, method)
);

-- Backends table: target services for each route
CREATE TABLE IF NOT EXISTS backends (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    route_id UUID NOT NULL REFERENCES routes(id) ON DELETE CASCADE,
    
    -- Backend Server Details
    url VARCHAR(500) NOT NULL,
    weight INTEGER DEFAULT 1, -- for weighted load balancing
    priority INTEGER DEFAULT 0, -- lower priority = higher preference
    
    -- Health Status
    is_active BOOLEAN DEFAULT true,
    is_healthy BOOLEAN DEFAULT true,
    last_health_check TIMESTAMP,
    consecutive_failures INTEGER DEFAULT 0,
    
    -- Connection Settings
    max_connections INTEGER DEFAULT 100,
    connection_timeout INTEGER DEFAULT 10, -- seconds
    
    -- Metadata
    description TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for performance
CREATE INDEX idx_routes_tenant_id ON routes(tenant_id);
CREATE INDEX idx_routes_path ON routes(path);
CREATE INDEX idx_routes_active ON routes(is_active);
CREATE INDEX idx_backends_route_id ON backends(route_id);
CREATE INDEX idx_backends_healthy ON backends(is_healthy, is_active);

-- Insert sample routes for testing

-- Demo backend service (you'll need to replace with your actual backend URLs)
-- For now, using a mock JSON API service for testing
INSERT INTO routes (
    id, tenant_id, path, method, description, strategy, is_active, created_by
) VALUES 
-- test-tenant routes
(
    gen_random_uuid(),
    'test-tenant',
    '/api/v1/proxy/users',
    'GET',
    'Get users for test tenant',
    'round_robin',
    true,
    'system'
),
(
    gen_random_uuid(),
    'test-tenant',
    '/api/v1/proxy/users',
    'POST',
    'Create user for test tenant',
    'round_robin',
    true,
    'system'
),
(
    gen_random_uuid(),
    'test-tenant',
    '/api/v1/proxy/products',
    'GET',
    'Get products for test tenant',
    'round_robin',
    true,
    'system'
);

-- Insert backends for the routes
-- Using JSONPlaceholder as a demo backend service
WITH route_ids AS (
    SELECT id, path FROM routes WHERE tenant_id = 'test-tenant'
)
INSERT INTO backends (route_id, url, is_active, is_healthy, description)
SELECT 
    ri.id,
    CASE 
        WHEN ri.path = '/api/v1/proxy/users' THEN 'https://jsonplaceholder.typicode.com/users'
        WHEN ri.path = '/api/v1/proxy/products' THEN 'https://jsonplaceholder.typicode.com/posts'
        ELSE 'https://jsonplaceholder.typicode.com'
    END,
    true,
    true,
    'JSONPlaceholder demo backend'
FROM route_ids ri;

-- Add more demo tenants
INSERT INTO routes (
    id, tenant_id, path, method, description, strategy, is_active, created_by
) VALUES 
-- tenant-pro-001 routes
(
    gen_random_uuid(),
    'tenant-pro-001',
    '/api/v1/proxy/analytics',
    'GET',
    'Analytics endpoint for pro tenant',
    'round_robin',
    true,
    'system'
),
-- tenant-enterprise-001 routes
(
    gen_random_uuid(),
    'tenant-enterprise-001',
    '/api/v1/proxy/admin',
    'GET',
    'Admin endpoint for enterprise tenant',
    'round_robin',
    true,
    'system'
);

-- Backends for additional tenants
WITH pro_route AS (
    SELECT id FROM routes WHERE tenant_id = 'tenant-pro-001' AND path = '/api/v1/proxy/analytics'
)
INSERT INTO backends (route_id, url, is_active, is_healthy, description)
SELECT id, 'https://jsonplaceholder.typicode.com/comments', true, true, 'Pro tenant backend'
FROM pro_route;

WITH enterprise_route AS (
    SELECT id FROM routes WHERE tenant_id = 'tenant-enterprise-001' AND path = '/api/v1/proxy/admin'
)
INSERT INTO backends (route_id, url, is_active, is_healthy, description)
SELECT id, 'https://jsonplaceholder.typicode.com/todos', true, true, 'Enterprise tenant backend'
FROM enterprise_route;
