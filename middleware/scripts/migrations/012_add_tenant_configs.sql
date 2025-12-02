-- Tenant Configuration Tables

-- Main tenant configuration table
CREATE TABLE IF NOT EXISTS tenant_configs (
    id UUID PRIMARY KEY,
    tenant_id VARCHAR(255) UNIQUE NOT NULL,
    tenant_name VARCHAR(255) NOT NULL,
    tier VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'active',
    
    -- Route Configuration
    allowed_routes JSONB DEFAULT '[]'::jsonb,
    blocked_routes JSONB DEFAULT '[]'::jsonb,
    route_patterns JSONB DEFAULT '[]'::jsonb,
    
    -- Service Customization
    enabled_extensions JSONB DEFAULT '[]'::jsonb,
    customization_config JSONB DEFAULT '{}'::jsonb,
    
    -- Rate Limiting
    rate_limit_per_minute INTEGER DEFAULT 60,
    rate_limit_per_hour INTEGER DEFAULT 1000,
    burst_limit INTEGER DEFAULT 10,
    
    -- Circuit Breaker Settings
    circuit_breaker_enabled BOOLEAN DEFAULT false,
    circuit_breaker_threshold INTEGER DEFAULT 5,
    circuit_breaker_timeout INTEGER DEFAULT 30,
    
    -- Caching Settings
    cache_enabled BOOLEAN DEFAULT true,
    cache_ttl INTEGER DEFAULT 300,
    
    -- Metadata
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Route-specific policies for tenants
CREATE TABLE IF NOT EXISTS tenant_route_policies (
    id UUID PRIMARY KEY,
    tenant_id VARCHAR(255) NOT NULL REFERENCES tenant_configs(tenant_id) ON DELETE CASCADE,
    route_pattern VARCHAR(500) NOT NULL,
    method VARCHAR(10) NOT NULL,
    allowed BOOLEAN DEFAULT true,
    
    -- Access Control
    require_auth BOOLEAN DEFAULT true,
    allowed_roles JSONB DEFAULT '[]'::jsonb,
    
    -- Rate Limiting Override
    custom_rate_limit INTEGER,
    
    -- Metadata
    description TEXT,
    created_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for performance
CREATE INDEX idx_tenant_configs_tenant_id ON tenant_configs(tenant_id);
CREATE INDEX idx_tenant_configs_tier ON tenant_configs(tier);
CREATE INDEX idx_tenant_configs_status ON tenant_configs(status);
CREATE INDEX idx_tenant_route_policies_tenant_id ON tenant_route_policies(tenant_id);
CREATE INDEX idx_tenant_route_policies_pattern ON tenant_route_policies(route_pattern);

-- Insert sample tenant configurations
INSERT INTO tenant_configs (
    id, tenant_id, tenant_name, tier, status,
    enabled_extensions, rate_limit_per_minute, rate_limit_per_hour,
    circuit_breaker_enabled, cache_enabled,
    created_by, updated_by
) VALUES 
(
    gen_random_uuid(),
    'tenant-free-001',
    'Free Tier Demo Tenant',
    'free',
    'active',
    '["basic_routing"]'::jsonb,
    30,
    500,
    false,
    true,
    'system',
    'system'
),
(
    gen_random_uuid(),
    'tenant-pro-001',
    'Pro Tier Demo Tenant',
    'pro',
    'active',
    '["circuit_breaker", "rate_limiting", "caching", "load_balancing"]'::jsonb,
    100,
    5000,
    true,
    true,
    'system',
    'system'
),
(
    gen_random_uuid(),
    'tenant-enterprise-001',
    'Enterprise Tier Demo Tenant',
    'enterprise',
    'active',
    '["circuit_breaker", "rate_limiting", "caching", "load_balancing", "authentication", "cors", "monitoring", "compression"]'::jsonb,
    1000,
    50000,
    true,
    true,
    'system',
    'system'
);

-- Insert sample route policies
INSERT INTO tenant_route_policies (
    id, tenant_id, route_pattern, method, allowed,
    require_auth, allowed_roles, description, created_by
) VALUES
-- Free tier can only access public routes
(
    gen_random_uuid(),
    'tenant-free-001',
    '/api/public/*',
    '*',
    true,
    false,
    '[]'::jsonb,
    'Public API access for free tier',
    'system'
),
(
    gen_random_uuid(),
    'tenant-free-001',
    '/api/premium/*',
    '*',
    false,
    true,
    '[]'::jsonb,
    'Premium features blocked for free tier',
    'system'
),
-- Pro tier can access premium routes
(
    gen_random_uuid(),
    'tenant-pro-001',
    '/api/premium/*',
    '*',
    true,
    true,
    '["user", "manager"]'::jsonb,
    'Premium API access for pro tier',
    'system'
),
-- Enterprise tier has full access
(
    gen_random_uuid(),
    'tenant-enterprise-001',
    '/api/*',
    '*',
    true,
    true,
    '["user", "manager", "admin"]'::jsonb,
    'Full API access for enterprise tier',
    'system'
);
