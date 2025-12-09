-- SIMPLIFIED DATABASE SCHEMA
-- This replaces all 18 complex migrations with 5 core tables

-- Drop all existing tables (clean slate)
DROP TABLE IF EXISTS policy_resolution_logs CASCADE;
DROP TABLE IF EXISTS endpoint_version_requirements CASCADE;
DROP TABLE IF EXISTS policy_generation_logs CASCADE;
DROP TABLE IF EXISTS tenant_policy_bindings CASCADE;
DROP TABLE IF EXISTS policy_templates CASCADE;
DROP TABLE IF EXISTS system_health CASCADE;
DROP TABLE IF EXISTS metrics_logs CASCADE;
DROP TABLE IF EXISTS tenant_customizations CASCADE;
DROP TABLE IF EXISTS tenant_route_policies CASCADE;
DROP TABLE IF EXISTS tenant_configs CASCADE;
DROP TABLE IF EXISTS audit_logs CASCADE;
DROP TABLE IF EXISTS policy_approval CASCADE;
DROP TABLE IF EXISTS customization_requirements CASCADE;
DROP TABLE IF EXISTS policy_violations CASCADE;
DROP TABLE IF EXISTS version_mismatches CASCADE;
DROP TABLE IF EXISTS customization_version_bindings CASCADE;
DROP TABLE IF EXISTS version_usage_stats CASCADE;
DROP TABLE IF EXISTS tenant_version_configs CASCADE;
DROP TABLE IF EXISTS rule_violations CASCADE;
DROP TABLE IF EXISTS breaking_change_rules CASCADE;
DROP TABLE IF EXISTS policy_versions CASCADE;
DROP TABLE IF EXISTS schema_versions CASCADE;
DROP TABLE IF EXISTS backends CASCADE;
DROP TABLE IF EXISTS routes CASCADE;
DROP TABLE IF EXISTS backend_versioning CASCADE;

-- ============================================================================
-- TABLE 1: TENANTS
-- Core tenant information with all features
-- ============================================================================
CREATE TABLE IF NOT EXISTS tenants (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) UNIQUE NOT NULL,
    name VARCHAR(255) NOT NULL,
    tier VARCHAR(50) NOT NULL DEFAULT 'basic', -- free, basic, pro, enterprise
    status VARCHAR(50) NOT NULL DEFAULT 'active', -- active, suspended, inactive
    
    -- Feature flags
    has_customizations BOOLEAN DEFAULT false,
    
    -- Rate limiting
    rate_limit_per_minute INTEGER DEFAULT 60,
    rate_limit_per_hour INTEGER DEFAULT 1000,
    burst_limit INTEGER DEFAULT 10,
    
    -- Circuit breaker
    circuit_breaker_enabled BOOLEAN DEFAULT false,
    circuit_breaker_threshold INTEGER DEFAULT 5,
    circuit_breaker_timeout_seconds INTEGER DEFAULT 30,
    
    -- Caching
    cache_enabled BOOLEAN DEFAULT true,
    cache_ttl_seconds INTEGER DEFAULT 300,
    
    -- Allowed/blocked routes
    allowed_routes JSONB DEFAULT '["*"]'::jsonb,
    blocked_routes JSONB DEFAULT '[]'::jsonb,
    
    -- Extensions and config
    enabled_extensions JSONB DEFAULT '[]'::jsonb,
    config JSONB DEFAULT '{}'::jsonb,
    
    -- Metadata (always UTC)
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    created_by VARCHAR(255),
    updated_by VARCHAR(255)
);

CREATE INDEX idx_tenants_tenant_id ON tenants(tenant_id);
CREATE INDEX idx_tenants_status ON tenants(status);
CREATE INDEX idx_tenants_tier ON tenants(tier);

-- ============================================================================
-- TABLE 2: BACKENDS
-- Backend service definitions with version support
-- ============================================================================
CREATE TABLE IF NOT EXISTS backends (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    base_url VARCHAR(500) NOT NULL,
    
    -- Version information
    current_version VARCHAR(50),
    supported_versions JSONB DEFAULT '[]'::jsonb,
    deprecated_versions JSONB DEFAULT '[]'::jsonb,
    
    -- Health and timeout
    health_check_path VARCHAR(255) DEFAULT '/health',
    health_check_interval_seconds INTEGER DEFAULT 30,
    timeout_ms INTEGER DEFAULT 30000,
    
    -- Circuit breaker settings
    max_retries INTEGER DEFAULT 3,
    retry_delay_ms INTEGER DEFAULT 1000,
    
    -- Status
    enabled BOOLEAN DEFAULT true,
    health_status VARCHAR(50) DEFAULT 'unknown', -- healthy, unhealthy, unknown
    last_health_check TIMESTAMP,
    
    -- Metadata (always UTC)
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX idx_backends_enabled ON backends(enabled);
CREATE INDEX idx_backends_health_status ON backends(health_status);

-- ============================================================================
-- TABLE 3: ROUTES
-- Route configuration for tenants with version and policy support
-- ============================================================================
CREATE TABLE IF NOT EXISTS routes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    
    -- Route matching
    path_pattern VARCHAR(500) NOT NULL, -- e.g., /api/users/*
    methods TEXT[] DEFAULT ARRAY['GET']::TEXT[], -- HTTP methods
    priority INTEGER DEFAULT 0, -- Higher priority routes matched first
    
    -- Backend routing
    backend_id UUID REFERENCES backends(id) ON DELETE CASCADE,
    backend_path VARCHAR(500), -- Path to forward to backend
    
    -- Version requirements
    min_version VARCHAR(50),
    max_version VARCHAR(50),
    required_version VARCHAR(50),
    
    -- Access control
    enabled BOOLEAN DEFAULT true,
    require_auth BOOLEAN DEFAULT true,
    allowed_roles JSONB DEFAULT '[]'::jsonb,
    
    -- Rate limiting (override tenant defaults)
    custom_rate_limit INTEGER,
    
    -- Transformation rules
    request_transform JSONB DEFAULT '{}'::jsonb,
    response_transform JSONB DEFAULT '{}'::jsonb,
    
    -- Policy enforcement
    policy_enabled BOOLEAN DEFAULT false,
    policy_rules JSONB DEFAULT '[]'::jsonb,
    
    -- Metadata (always UTC)
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    created_by VARCHAR(255),
    
    FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id) ON DELETE CASCADE
);

CREATE INDEX idx_routes_tenant_id ON routes(tenant_id);
CREATE INDEX idx_routes_enabled ON routes(enabled);
CREATE INDEX idx_routes_path_pattern ON routes(path_pattern);
CREATE INDEX idx_routes_priority ON routes(priority DESC);

-- ============================================================================
-- TABLE 4: CUSTOMIZATIONS
-- Customization definitions with version binding and policies
-- ============================================================================
CREATE TABLE IF NOT EXISTS customizations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    customization_id VARCHAR(255) NOT NULL,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    service_name VARCHAR(255),
    
    -- Version binding
    compatible_versions JSONB DEFAULT '[]'::jsonb,
    required_backend_version VARCHAR(50),
    
    -- Configuration
    config JSONB DEFAULT '{}'::jsonb,
    extensions JSONB DEFAULT '[]'::jsonb,
    
    -- Status and approval
    enabled BOOLEAN DEFAULT true,
    approval_status VARCHAR(50) DEFAULT 'pending', -- pending, approved, rejected
    approved_by VARCHAR(255),
    approved_at TIMESTAMP,
    
    -- Policy requirements
    policy_template_id UUID,
    policy_config JSONB DEFAULT '{}'::jsonb,
    
    -- Metadata (always UTC)
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    created_by VARCHAR(255),
    
    FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    UNIQUE(tenant_id, customization_id)
);

CREATE INDEX idx_customizations_tenant_id ON customizations(tenant_id);
CREATE INDEX idx_customizations_enabled ON customizations(enabled);
CREATE INDEX idx_customizations_approval_status ON customizations(approval_status);
CREATE INDEX idx_customizations_service_name ON customizations(service_name);

-- ============================================================================
-- TABLE 5: REQUEST_LOGS
-- Combined metrics, audit, and observability logs (always UTC)
-- ============================================================================
CREATE TABLE IF NOT EXISTS request_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    
    -- Request identification
    request_id VARCHAR(255) NOT NULL,
    tenant_id VARCHAR(255),
    customization_id VARCHAR(255),
    
    -- Request details
    method VARCHAR(10),
    path VARCHAR(500),
    status_code INTEGER,
    
    -- Performance
    latency_ms INTEGER,
    backend_latency_ms INTEGER,
    
    -- Version information
    client_version VARCHAR(50),
    backend_version VARCHAR(50),
    
    -- Tracking
    log_type VARCHAR(50) DEFAULT 'request', -- request, policy, customization, error, audit, version_mismatch
    severity VARCHAR(20) DEFAULT 'info', -- debug, info, warning, error, critical
    message TEXT,
    
    -- Client information
    client_ip VARCHAR(45),
    user_agent TEXT,
    user_id VARCHAR(255),
    
    -- Metadata
    metadata JSONB DEFAULT '{}'::jsonb,
    
    -- Timestamp (always UTC)
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX idx_request_logs_tenant_id ON request_logs(tenant_id);
CREATE INDEX idx_request_logs_request_id ON request_logs(request_id);
CREATE INDEX idx_request_logs_created_at ON request_logs(created_at DESC);
CREATE INDEX idx_request_logs_log_type ON request_logs(log_type);
CREATE INDEX idx_request_logs_severity ON request_logs(severity);
CREATE INDEX idx_request_logs_tenant_created ON request_logs(tenant_id, created_at DESC);

-- ============================================================================
-- TABLE 6: POLICY_TEMPLATES
-- OPA policy templates for dynamic policy generation
-- ============================================================================
CREATE TABLE IF NOT EXISTS policy_templates (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) UNIQUE NOT NULL,
    description TEXT,
    category VARCHAR(100), -- rate_limiting, access_control, validation, transformation
    
    -- Policy code
    policy_code TEXT NOT NULL, -- Rego policy template
    input_schema JSONB DEFAULT '{}'::jsonb,
    
    -- Variables that can be customized
    variables JSONB DEFAULT '[]'::jsonb,
    default_config JSONB DEFAULT '{}'::jsonb,
    
    -- Status
    enabled BOOLEAN DEFAULT true,
    version VARCHAR(50) DEFAULT '1.0.0',
    
    -- Metadata (UTC)
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    created_by VARCHAR(255)
);

CREATE INDEX idx_policy_templates_category ON policy_templates(category);
CREATE INDEX idx_policy_templates_enabled ON policy_templates(enabled);

-- ============================================================================
-- TABLE 7: POLICY_BINDINGS
-- Tenant-specific policy bindings
-- ============================================================================
CREATE TABLE IF NOT EXISTS policy_bindings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    policy_template_id UUID REFERENCES policy_templates(id) ON DELETE CASCADE,
    
    -- Binding configuration
    config JSONB DEFAULT '{}'::jsonb,
    priority INTEGER DEFAULT 0,
    
    -- Scope
    route_pattern VARCHAR(500),
    customization_id VARCHAR(255),
    
    -- Status
    enabled BOOLEAN DEFAULT true,
    
    -- Generated policy
    generated_policy TEXT,
    last_generated_at TIMESTAMP,
    
    -- Metadata (UTC)
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    
    FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id) ON DELETE CASCADE
);

CREATE INDEX idx_policy_bindings_tenant_id ON policy_bindings(tenant_id);
CREATE INDEX idx_policy_bindings_enabled ON policy_bindings(enabled);
CREATE INDEX idx_policy_bindings_route_pattern ON policy_bindings(route_pattern);

-- ============================================================================
-- TABLE 8: POLICY_VIOLATIONS
-- Track policy violations for monitoring and alerts
-- ============================================================================
CREATE TABLE IF NOT EXISTS policy_violations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    
    -- Request context
    request_id VARCHAR(255) NOT NULL,
    tenant_id VARCHAR(255),
    customization_id VARCHAR(255),
    
    -- Violation details
    policy_name VARCHAR(255),
    policy_template_id UUID REFERENCES policy_templates(id),
    violation_type VARCHAR(100), -- rate_limit_exceeded, unauthorized, validation_failed
    severity VARCHAR(20) DEFAULT 'warning', -- info, warning, error, critical
    
    -- Context
    path VARCHAR(500),
    method VARCHAR(10),
    client_ip VARCHAR(45),
    
    -- Details
    message TEXT,
    details JSONB DEFAULT '{}'::jsonb,
    
    -- Resolution
    resolved BOOLEAN DEFAULT false,
    resolved_by VARCHAR(255),
    resolved_at TIMESTAMP,
    
    -- Metadata (UTC)
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX idx_policy_violations_tenant_id ON policy_violations(tenant_id);
CREATE INDEX idx_policy_violations_request_id ON policy_violations(request_id);
CREATE INDEX idx_policy_violations_created_at ON policy_violations(created_at DESC);
CREATE INDEX idx_policy_violations_severity ON policy_violations(severity);
CREATE INDEX idx_policy_violations_resolved ON policy_violations(resolved);

-- ============================================================================
-- TABLE 9: BREAKING_CHANGES
-- Track API breaking changes and version compatibility
-- ============================================================================
CREATE TABLE IF NOT EXISTS breaking_changes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    
    -- Change identification
    change_type VARCHAR(100) NOT NULL, -- field_removed, field_type_changed, endpoint_removed, param_required
    severity VARCHAR(20) DEFAULT 'major', -- minor, major, critical
    
    -- Affected endpoint
    endpoint_pattern VARCHAR(500) NOT NULL,
    method VARCHAR(10),
    
    -- Version information
    introduced_in_version VARCHAR(50),
    deprecated_in_version VARCHAR(50),
    removed_in_version VARCHAR(50),
    
    -- Details
    title VARCHAR(255) NOT NULL,
    description TEXT,
    migration_guide TEXT,
    affected_fields JSONB DEFAULT '[]'::jsonb,
    
    -- Impact
    impact_level VARCHAR(50), -- low, medium, high, critical
    affected_tenants_count INTEGER DEFAULT 0,
    
    -- Status
    status VARCHAR(50) DEFAULT 'detected', -- detected, notified, resolved
    
    -- Metadata (UTC)
    detected_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX idx_breaking_changes_endpoint ON breaking_changes(endpoint_pattern);
CREATE INDEX idx_breaking_changes_severity ON breaking_changes(severity);
CREATE INDEX idx_breaking_changes_status ON breaking_changes(status);

-- ============================================================================
-- TABLE 10: VERSION_COMPATIBILITY
-- Track version compatibility between tenants/customizations and backends
-- ============================================================================
CREATE TABLE IF NOT EXISTS version_compatibility (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    
    -- Source (tenant or customization)
    tenant_id VARCHAR(255),
    customization_id VARCHAR(255),
    client_version VARCHAR(50),
    
    -- Target (backend)
    backend_id UUID REFERENCES backends(id),
    backend_version VARCHAR(50),
    
    -- Compatibility
    is_compatible BOOLEAN DEFAULT true,
    compatibility_score DECIMAL(3,2), -- 0.00 to 1.00
    
    -- Issues
    breaking_changes JSONB DEFAULT '[]'::jsonb,
    warnings JSONB DEFAULT '[]'::jsonb,
    
    -- Recommendations
    recommended_upgrade_version VARCHAR(50),
    upgrade_required BOOLEAN DEFAULT false,
    
    -- Metadata (UTC)
    last_checked_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX idx_version_compat_tenant ON version_compatibility(tenant_id);
CREATE INDEX idx_version_compat_customization ON version_compatibility(customization_id);
CREATE INDEX idx_version_compat_backend ON version_compatibility(backend_id);
CREATE INDEX idx_version_compat_is_compatible ON version_compatibility(is_compatible);

-- ============================================================================
-- SEED DATA
-- ============================================================================

-- Insert default backend
INSERT INTO backends (id, name, base_url, current_version, health_check_path, timeout_ms, enabled, health_status)
VALUES (
    gen_random_uuid(),
    'mock-backend',
    'http://localhost:8081',
    '1.0.0',
    '/health',
    5000,
    true,
    'unknown'
) ON CONFLICT DO NOTHING;

-- Insert test tenants
INSERT INTO tenants (
    tenant_id, name, tier, status, has_customizations,
    rate_limit_per_minute, rate_limit_per_hour, burst_limit,
    circuit_breaker_enabled, cache_enabled,
    allowed_routes, enabled_extensions
)
VALUES 
    (
        'default-tenant',
        'Default Tenant (No Customizations)',
        'basic',
        'active',
        false,
        60,
        1000,
        10,
        false,
        true,
        '["*"]'::jsonb,
        '[]'::jsonb
    ),
    (
        'custom-tenant',
        'Custom Tenant (With Customizations)',
        'pro',
        'active',
        true,
        500,
        10000,
        50,
        true,
        true,
        '["*"]'::jsonb,
        '["api_extensions", "ui_customization", "workflow_automation"]'::jsonb
    )
ON CONFLICT (tenant_id) DO UPDATE SET
    has_customizations = EXCLUDED.has_customizations,
    tier = EXCLUDED.tier,
    enabled_extensions = EXCLUDED.enabled_extensions;

-- Insert routes for test tenants
INSERT INTO routes (
    tenant_id, path_pattern, methods, backend_id, backend_path,
    enabled, require_auth, priority, policy_enabled
)
SELECT 
    t.tenant_id,
    '/users',
    ARRAY['GET', 'POST']::TEXT[],
    b.id,
    '/users',
    true,
    false,
    0,
    false
FROM tenants t
CROSS JOIN backends b
WHERE t.tenant_id IN ('default-tenant', 'custom-tenant')
  AND b.name = 'mock-backend'
ON CONFLICT DO NOTHING;

-- Insert customizations for custom-tenant
INSERT INTO customizations (
    tenant_id, customization_id, name, description,
    service_name, enabled, approval_status,
    compatible_versions, config
)
VALUES 
    (
        'custom-tenant', 'CUST-001', 'Enterprise Dashboard',
        'Custom enterprise dashboard layout', 'ui-service',
        true, 'approved',
        '["1.0.0", "1.1.0"]'::jsonb,
        '{"theme": "dark", "layout": "grid"}'::jsonb
    ),
    (
        'custom-tenant', 'CUST-002', 'API Integration Pack',
        'Extended API features', 'api-service',
        true, 'approved',
        '["1.0.0"]'::jsonb,
        '{"features": ["webhooks", "batch_processing"]}'::jsonb
    ),
    (
        'custom-tenant', 'CUST-003', 'Advanced Analytics',
        'Analytics module', 'analytics-service',
        true, 'approved',
        '["1.0.0", "1.1.0", "1.2.0"]'::jsonb,
        '{"dashboards": 5, "reports": 20}'::jsonb
    ),
    (
        'custom-tenant', 'CUST-999', 'Beta Features',
        'Beta testing features', 'beta-service',
        true, 'pending',
        '["2.0.0-beta"]'::jsonb,
        '{"experimental": true}'::jsonb
    )
ON CONFLICT (tenant_id, customization_id) DO NOTHING;

-- Insert sample policy templates
INSERT INTO policy_templates (
    name, description, category, policy_code,
    variables, default_config, enabled, version
)
VALUES
    (
        'rate_limit_policy',
        'Rate limiting policy template',
        'rate_limiting',
        'package rate_limit\n\ndefault allow = false\n\nallow {\n    count(input.requests) < input.limit\n}',
        '["limit", "window"]'::jsonb,
        '{"limit": 100, "window": "1m"}'::jsonb,
        true,
        '1.0.0'
    ),
    (
        'role_based_access',
        'Role-based access control',
        'access_control',
        'package rbac\n\ndefault allow = false\n\nallow {\n    input.user.role in input.allowed_roles\n}',
        '["allowed_roles"]'::jsonb,
        '{"allowed_roles": ["admin", "user"]}'::jsonb,
        true,
        '1.0.0'
    )
ON CONFLICT (name) DO NOTHING;

-- ============================================================================
-- SUMMARY
-- ============================================================================
-- Tables created: 10 (comprehensive but simplified)
--   1. tenants (core tenant data with all features)
--   2. backends (backend services with version support)
--   3. routes (routing with version requirements and policies)
--   4. customizations (tenant customizations with version binding)
--   5. request_logs (unified logging with UTC timestamps)
--   6. policy_templates (OPA policy templates)
--   7. policy_bindings (tenant-specific policy configurations)
--   8. policy_violations (policy violation tracking)
--   9. breaking_changes (API breaking change detection)
--   10. version_compatibility (version compatibility tracking)
--
-- All timestamps stored in UTC
-- Reduced from 25+ tables to 10 tables
-- All features preserved:
--   ✓ Rate limiting
--   ✓ Circuit breaker
--   ✓ Caching
--   ✓ Version negotiation
--   ✓ Policy management (OPA)
--   ✓ Breaking change detection
--   ✓ Audit logging
--   ✓ Customization validation
--   ✓ Observability
--   ✓ Access control
-- ============================================================================
