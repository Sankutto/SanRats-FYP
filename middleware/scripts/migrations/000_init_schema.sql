-- ============================================================================
-- Initial Schema Migration
-- Creates all core tables with correct schema matching Go models
-- ============================================================================

BEGIN;

-- Drop existing tables if they exist (clean slate for proper schema)
DROP TABLE IF EXISTS tenant_route_policies CASCADE;
DROP TABLE IF EXISTS tenant_policy_bindings CASCADE;
DROP TABLE IF EXISTS policy_templates CASCADE;
DROP TABLE IF EXISTS tenant_configs CASCADE;
DROP TABLE IF EXISTS policy_generation_logs CASCADE;
DROP TABLE IF EXISTS endpoint_version_requirements CASCADE;

-- ============================================================================
-- TENANT CONFIGS TABLE
-- Core tenant configuration with all features
-- ============================================================================
CREATE TABLE IF NOT EXISTS tenant_configs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) UNIQUE NOT NULL,
    tenant_name VARCHAR(255) NOT NULL,
    tier VARCHAR(50) NOT NULL DEFAULT 'basic', -- free, basic, pro, enterprise
    status VARCHAR(50) NOT NULL DEFAULT 'active', -- active, suspended, inactive
    
    -- Route Configuration (JSON arrays)
    allowed_routes JSONB DEFAULT '[]'::jsonb,
    blocked_routes JSONB DEFAULT '[]'::jsonb,
    route_patterns JSONB DEFAULT '[]'::jsonb,
    
    -- Service Customization
    enabled_extensions JSONB DEFAULT '[]'::jsonb,
    customization_config JSONB DEFAULT '{}'::jsonb,
    
    -- Metadata
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX idx_tenant_configs_tenant_id ON tenant_configs(tenant_id);
CREATE INDEX idx_tenant_configs_status ON tenant_configs(status);
CREATE INDEX idx_tenant_configs_tier ON tenant_configs(tier);

-- ============================================================================
-- POLICY TEMPLATES TABLE
-- Reusable policy templates
-- ============================================================================
CREATE TABLE IF NOT EXISTS policy_templates (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) UNIQUE NOT NULL,
    category VARCHAR(100) NOT NULL,
    description TEXT,
    template_content TEXT NOT NULL,
    policy_scope VARCHAR(50) DEFAULT 'TENANT',
    parameter_schema JSONB DEFAULT '{}'::jsonb,
    example_parameters JSONB DEFAULT '{}'::jsonb,
    version VARCHAR(50) DEFAULT 'v1.0.0',
    is_system_defined BOOLEAN DEFAULT false,
    is_active BOOLEAN DEFAULT true,
    tags TEXT[],
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX idx_policy_templates_category ON policy_templates(category);
CREATE INDEX idx_policy_templates_is_active ON policy_templates(is_active);
CREATE INDEX idx_policy_templates_name ON policy_templates(name);

-- ============================================================================
-- TENANT POLICY BINDINGS TABLE
-- Links tenants to policy templates
-- ============================================================================
CREATE TABLE IF NOT EXISTS tenant_policy_bindings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    template_id UUID NOT NULL REFERENCES policy_templates(id) ON DELETE CASCADE,
    endpoint_pattern VARCHAR(500) NOT NULL,
    method VARCHAR(10) NOT NULL,
    parameters JSONB DEFAULT '{}'::jsonb,
    enabled BOOLEAN DEFAULT true,
    priority INTEGER DEFAULT 100,
    effective_from TIMESTAMP,
    effective_to TIMESTAMP,
    rollout_percentage INTEGER DEFAULT 100,
    created_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX idx_tenant_policy_bindings_tenant_id ON tenant_policy_bindings(tenant_id);
CREATE INDEX idx_tenant_policy_bindings_template_id ON tenant_policy_bindings(template_id);
CREATE INDEX idx_tenant_policy_bindings_enabled ON tenant_policy_bindings(enabled);

-- ============================================================================
-- POLICY GENERATION LOGS TABLE
-- Track policy generation history
-- ============================================================================
CREATE TABLE IF NOT EXISTS policy_generation_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    binding_id UUID REFERENCES tenant_policy_bindings(id) ON DELETE CASCADE,
    tenant_id VARCHAR(255) NOT NULL,
    template_id UUID REFERENCES policy_templates(id) ON DELETE SET NULL,
    template_name VARCHAR(255),
    status VARCHAR(50) NOT NULL, -- PENDING, SUCCESS, FAILED
    generated_policy TEXT,
    parameters_used JSONB,
    error_message TEXT,
    generation_time_ms INTEGER,
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX idx_policy_generation_logs_binding_id ON policy_generation_logs(binding_id);
CREATE INDEX idx_policy_generation_logs_tenant_id ON policy_generation_logs(tenant_id);
CREATE INDEX idx_policy_generation_logs_status ON policy_generation_logs(status);
CREATE INDEX idx_policy_generation_logs_created_at ON policy_generation_logs(created_at);

-- ============================================================================
-- ENDPOINT VERSION REQUIREMENTS TABLE
-- Track version requirements for endpoints
-- ============================================================================
CREATE TABLE IF NOT EXISTS endpoint_version_requirements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    endpoint_pattern VARCHAR(500) NOT NULL,
    method VARCHAR(10) NOT NULL,
    min_backend_version VARCHAR(50),
    max_backend_version VARCHAR(50),
    recommended_version VARCHAR(50),
    deprecation_date TIMESTAMP,
    is_deprecated BOOLEAN DEFAULT false,
    breaking_changes JSONB DEFAULT '[]'::jsonb,
    migration_guide TEXT,
    created_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    UNIQUE(endpoint_pattern, method)
);

CREATE INDEX idx_endpoint_version_requirements_pattern ON endpoint_version_requirements(endpoint_pattern);
CREATE INDEX idx_endpoint_version_requirements_deprecated ON endpoint_version_requirements(is_deprecated);

-- ============================================================================
-- TENANT ROUTE POLICIES TABLE
-- Route-specific policies for tenants
-- ============================================================================
CREATE TABLE IF NOT EXISTS tenant_route_policies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    route_pattern VARCHAR(500) NOT NULL,
    method VARCHAR(10) NOT NULL,
    allowed BOOLEAN DEFAULT true,
    require_auth BOOLEAN DEFAULT true,
    allowed_roles JSONB DEFAULT '[]'::jsonb,
    custom_rate_limit INTEGER,
    description TEXT,
    created_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX idx_tenant_route_policies_tenant_id ON tenant_route_policies(tenant_id);
CREATE INDEX idx_tenant_route_policies_pattern ON tenant_route_policies(route_pattern);

-- ============================================================================
-- Insert Sample Data
-- ============================================================================

-- Insert sample tenant configs
INSERT INTO tenant_configs (tenant_id, tenant_name, tier, status, created_by, updated_by)
VALUES 
    ('techcorp', 'TechCorp', 'enterprise', 'active', 'system', 'system'),
    ('healthco', 'HealthCo', 'basic', 'active', 'system', 'system')
ON CONFLICT (tenant_id) DO NOTHING;

-- Insert sample policy templates
INSERT INTO policy_templates (name, category, description, template_content, is_system_defined, is_active, tags, created_by, updated_by)
VALUES 
    (
        'rate_limiting',
        'SECURITY',
        'Rate limiting policy for API endpoints',
        'package policy.rate_limiting

default allow = true

# Rate limit check
rate_limit_exceeded {
    input.request_count > {{MAX_REQUESTS_PER_MINUTE}}
}

deny["Rate limit exceeded"] {
    rate_limit_exceeded
}',
        true,
        true,
        ARRAY['security', 'rate-limit']::TEXT[],
        'system',
        'system'
    ),
    (
        'auth_required',
        'SECURITY',
        'Authentication required policy',
        'package policy.auth_required

default allow = false

# Allow authenticated requests
allow {
    input.user.authenticated == true
}

# Deny message
deny["Authentication required"] {
    not input.user.authenticated
}',
        true,
        true,
        ARRAY['security', 'auth']::TEXT[],
        'system',
        'system'
    ),
    (
        'role_based_access',
        'ACCESS_CONTROL',
        'Role-based access control policy',
        'package policy.rbac

default allow = false

# Check if user has required role
has_required_role {
    some role
    input.user.roles[_] == "{{REQUIRED_ROLE}}"
}

allow {
    has_required_role
}

deny["Insufficient permissions"] {
    not has_required_role
}',
        true,
        true,
        ARRAY['security', 'rbac', 'authorization']::TEXT[],
        'system',
        'system'
    )
ON CONFLICT (name) DO NOTHING;

COMMIT;
