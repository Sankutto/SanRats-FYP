-- Migration 014: Policy Templates and Tenant Bindings
-- Purpose: Enable policy reusability across tenants and auto-generation
-- Author: System
-- Date: 2025-12-06

BEGIN;

-- ============================================================
-- POLICY TEMPLATES TABLE
-- Reusable policy templates that can be bound to multiple tenants
-- ============================================================

CREATE TABLE IF NOT EXISTS policy_templates (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL UNIQUE,
    category VARCHAR(50) NOT NULL, -- 'SECURITY', 'ACCESS_CONTROL', 'FEATURE_MANAGEMENT', 'BREAKING_CHANGES'
    description TEXT,
    
    -- Template content with parameter placeholders
    template_content TEXT NOT NULL, -- Rego template with {{PARAM}} placeholders
    
    -- Parameter schema (JSON Schema format)
    parameter_schema JSONB NOT NULL DEFAULT '{}'::jsonb,
    
    -- Example parameters for documentation
    example_parameters JSONB DEFAULT '{}'::jsonb,
    
    -- Metadata
    version VARCHAR(50) DEFAULT 'v1.0.0',
    is_system_defined BOOLEAN DEFAULT FALSE, -- System templates cannot be deleted
    is_active BOOLEAN DEFAULT TRUE,
    tags TEXT[] DEFAULT '{}',
    
    -- Audit fields
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_policy_templates_category ON policy_templates(category);
CREATE INDEX idx_policy_templates_active ON policy_templates(is_active);
CREATE INDEX idx_policy_templates_tags ON policy_templates USING GIN(tags);

COMMENT ON TABLE policy_templates IS 'Reusable policy templates that can be customized for multiple tenants';
COMMENT ON COLUMN policy_templates.template_content IS 'Rego policy with {{PARAM_NAME}} placeholders for customization';
COMMENT ON COLUMN policy_templates.parameter_schema IS 'JSON Schema defining required and optional parameters';

-- ============================================================
-- TENANT POLICY BINDINGS TABLE
-- Links tenants to policy templates with custom parameters
-- ============================================================

CREATE TABLE IF NOT EXISTS tenant_policy_bindings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    policy_template_id UUID NOT NULL REFERENCES policy_templates(id) ON DELETE CASCADE,
    
    -- Custom parameters for this tenant (overrides template defaults)
    parameters JSONB NOT NULL DEFAULT '{}'::jsonb,
    
    -- Generated policy version reference
    generated_policy_id VARCHAR(255) REFERENCES policy_versions(id) ON DELETE SET NULL,
    
    -- Binding metadata
    binding_name VARCHAR(255), -- Optional friendly name
    priority INTEGER DEFAULT 100, -- Higher priority = evaluated first
    is_active BOOLEAN DEFAULT TRUE,
    
    -- Auto-generation settings
    auto_regenerate BOOLEAN DEFAULT TRUE, -- Regenerate when template updates
    last_generated_at TIMESTAMP,
    generation_status VARCHAR(50) DEFAULT 'PENDING', -- 'PENDING', 'GENERATED', 'FAILED', 'NEEDS_REGENERATION'
    generation_error TEXT,
    
    -- Audit fields
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    UNIQUE(tenant_id, policy_template_id)
);

CREATE INDEX idx_tenant_policy_bindings_tenant ON tenant_policy_bindings(tenant_id);
CREATE INDEX idx_tenant_policy_bindings_template ON tenant_policy_bindings(policy_template_id);
CREATE INDEX idx_tenant_policy_bindings_status ON tenant_policy_bindings(generation_status);
CREATE INDEX idx_tenant_policy_bindings_active ON tenant_policy_bindings(is_active);

COMMENT ON TABLE tenant_policy_bindings IS 'Links tenants to policy templates with customized parameters';
COMMENT ON COLUMN tenant_policy_bindings.parameters IS 'Tenant-specific parameter values for the template';
COMMENT ON COLUMN tenant_policy_bindings.auto_regenerate IS 'Automatically regenerate policy when template is updated';

-- ============================================================
-- POLICY GENERATION LOGS TABLE
-- Track auto-generation history and debugging
-- ============================================================

CREATE TABLE IF NOT EXISTS policy_generation_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    binding_id UUID NOT NULL REFERENCES tenant_policy_bindings(id) ON DELETE CASCADE,
    
    -- Generation context
    trigger_type VARCHAR(50) NOT NULL, -- 'MANUAL', 'AUTO', 'TEMPLATE_UPDATE', 'PARAMETER_CHANGE'
    triggered_by VARCHAR(255),
    
    -- Generation result
    status VARCHAR(50) NOT NULL, -- 'SUCCESS', 'FAILED', 'SKIPPED'
    generated_policy_id VARCHAR(255) REFERENCES policy_versions(id) ON DELETE SET NULL,
    
    -- Debug information
    template_version VARCHAR(50),
    parameters_used JSONB,
    generated_rego TEXT,
    error_message TEXT,
    execution_time_ms INTEGER,
    
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_policy_generation_logs_binding ON policy_generation_logs(binding_id);
CREATE INDEX idx_policy_generation_logs_status ON policy_generation_logs(status);
CREATE INDEX idx_policy_generation_logs_created ON policy_generation_logs(created_at DESC);

-- ============================================================
-- ENDPOINT VERSION REQUIREMENTS TABLE
-- Define which API versions are required for specific features
-- ============================================================

CREATE TABLE IF NOT EXISTS endpoint_version_requirements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    
    -- Feature/Extension identification
    feature_key VARCHAR(255) NOT NULL, -- e.g., 'circuit_breaker', 'advanced_caching'
    feature_type VARCHAR(50) NOT NULL, -- 'EXTENSION', 'CUSTOMIZATION', 'API_FEATURE'
    
    -- Version requirements
    minimum_api_version VARCHAR(50) NOT NULL, -- e.g., 'v2', 'v2.1.0'
    maximum_api_version VARCHAR(50), -- Optional upper bound
    supported_versions TEXT[] DEFAULT '{}', -- Explicit list if not range-based
    
    -- Route restrictions
    applies_to_routes TEXT[] DEFAULT '{}', -- Empty = all routes, or specific patterns
    
    -- Policy integration
    enforcement_policy TEXT, -- Optional Rego snippet for custom validation
    
    -- Metadata
    description TEXT,
    deprecation_notice TEXT,
    migration_guide_url VARCHAR(500),
    
    is_active BOOLEAN DEFAULT TRUE,
    created_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    UNIQUE(feature_key, feature_type)
);

CREATE INDEX idx_endpoint_version_requirements_feature ON endpoint_version_requirements(feature_key);
CREATE INDEX idx_endpoint_version_requirements_type ON endpoint_version_requirements(feature_type);
CREATE INDEX idx_endpoint_version_requirements_active ON endpoint_version_requirements(is_active);

COMMENT ON TABLE endpoint_version_requirements IS 'Defines API version requirements for features and customizations';
COMMENT ON COLUMN endpoint_version_requirements.minimum_api_version IS 'Minimum API version required to use this feature';

-- ============================================================
-- REFACTOR TENANT CONFIGS - REMOVE API GATEWAY FIELDS
-- ============================================================

-- Remove circuit breaker, rate limiting, and caching config columns
-- These should now be managed through policies, not direct configuration
ALTER TABLE tenant_configs 
    DROP COLUMN IF EXISTS circuit_breaker_enabled,
    DROP COLUMN IF EXISTS circuit_breaker_threshold,
    DROP COLUMN IF EXISTS circuit_breaker_timeout,
    DROP COLUMN IF EXISTS rate_limit_per_minute,
    DROP COLUMN IF EXISTS rate_limit_per_hour,
    DROP COLUMN IF EXISTS burst_limit,
    DROP COLUMN IF EXISTS cache_enabled,
    DROP COLUMN IF EXISTS cache_ttl;

-- Add policy management reference
ALTER TABLE tenant_configs
    ADD COLUMN IF NOT EXISTS policy_mode VARCHAR(50) DEFAULT 'POLICY_MANAGED', -- 'POLICY_MANAGED', 'DIRECT_CONFIG' (legacy)
    ADD COLUMN IF NOT EXISTS default_policy_tier VARCHAR(50), -- Auto-assign policies based on tier
    ADD COLUMN IF NOT EXISTS policy_override_enabled BOOLEAN DEFAULT FALSE; -- Allow tenant-specific policy overrides

COMMENT ON COLUMN tenant_configs.policy_mode IS 'Configuration mode: POLICY_MANAGED (new) or DIRECT_CONFIG (legacy)';
COMMENT ON COLUMN tenant_configs.default_policy_tier IS 'Automatically bind policies matching this tier';

-- ============================================================
-- INSERT SYSTEM-DEFINED POLICY TEMPLATES
-- ============================================================

-- Security Templates
INSERT INTO policy_templates (name, category, description, template_content, parameter_schema, example_parameters, is_system_defined, tags) VALUES
(
    'tier_based_extensions',
    'FEATURE_MANAGEMENT',
    'Control feature access based on tenant tier',
    '# Tier-Based Extension Policy
package tenant.extension

import future.keywords.if
import future.keywords.in

default allow := false

# Tenant tier configuration
tenant_tier := "{{TIER}}"

# Tier-based extension mappings
tier_extensions := {
    "free": {{FREE_EXTENSIONS}},
    "basic": {{BASIC_EXTENSIONS}},
    "pro": {{PRO_EXTENSIONS}},
    "enterprise": {{ENTERPRISE_EXTENSIONS}}
}

# Get allowed extensions for tier
allowed_extensions := tier_extensions[tenant_tier]

# Allow if extension is in tier allowlist
allow if {
    input.tenant_id == "{{TENANT_ID}}"
    input.resource in allowed_extensions
}',
    '{
        "type": "object",
        "required": ["TIER", "TENANT_ID"],
        "properties": {
            "TIER": {"type": "string", "enum": ["free", "basic", "pro", "enterprise"]},
            "TENANT_ID": {"type": "string"},
            "FREE_EXTENSIONS": {"type": "array", "items": {"type": "string"}, "default": ["basic_routing"]},
            "BASIC_EXTENSIONS": {"type": "array", "items": {"type": "string"}, "default": ["basic_routing", "rate_limiting"]},
            "PRO_EXTENSIONS": {"type": "array", "items": {"type": "string"}, "default": ["basic_routing", "rate_limiting", "caching", "monitoring"]},
            "ENTERPRISE_EXTENSIONS": {"type": "array", "items": {"type": "string"}, "default": ["basic_routing", "rate_limiting", "caching", "monitoring", "circuit_breaker", "load_balancing", "compression", "cors"]}
        }
    }',
    '{
        "TIER": "pro",
        "TENANT_ID": "tenant-123",
        "FREE_EXTENSIONS": ["basic_routing"],
        "BASIC_EXTENSIONS": ["basic_routing", "rate_limiting"],
        "PRO_EXTENSIONS": ["basic_routing", "rate_limiting", "caching", "monitoring"],
        "ENTERPRISE_EXTENSIONS": ["basic_routing", "rate_limiting", "caching", "monitoring", "circuit_breaker", "load_balancing", "compression", "cors"]
    }',
    TRUE,
    ARRAY['tier-based', 'extensions', 'features']
),
(
    'route_access_by_tier',
    'ACCESS_CONTROL',
    'Define route access permissions based on tenant tier',
    '# Route Access Policy
package tenant.route

import future.keywords.if
import future.keywords.in

default allow := false

# Tenant configuration
tenant_tier := "{{TIER}}"
tenant_id := "{{TENANT_ID}}"

# Route categories by tier
tier_routes := {
    "free": ["public"],
    "basic": ["public", "authenticated"],
    "pro": ["public", "authenticated", "premium"],
    "enterprise": ["public", "authenticated", "premium", "admin"]
}

# Get allowed route categories
allowed_categories := tier_routes[tenant_tier]

# Allow if route category is permitted
allow if {
    input.tenant_id == tenant_id
    input.category in allowed_categories
}

# Additional custom paths
{{#if ALLOWED_PATHS}}
allow if {
    input.tenant_id == tenant_id
    some path in {{ALLOWED_PATHS}}
    input.path == path
}
{{/if}}

# Explicit blocks
{{#if BLOCKED_PATHS}}
deny if {
    input.tenant_id == tenant_id
    some path in {{BLOCKED_PATHS}}
    input.path == path
}
{{/if}}',
    '{
        "type": "object",
        "required": ["TIER", "TENANT_ID"],
        "properties": {
            "TIER": {"type": "string", "enum": ["free", "basic", "pro", "enterprise"]},
            "TENANT_ID": {"type": "string"},
            "ALLOWED_PATHS": {"type": "array", "items": {"type": "string"}, "default": []},
            "BLOCKED_PATHS": {"type": "array", "items": {"type": "string"}, "default": []}
        }
    }',
    '{
        "TIER": "basic",
        "TENANT_ID": "tenant-456",
        "ALLOWED_PATHS": ["/api/v1/special"],
        "BLOCKED_PATHS": ["/api/v1/expensive"]
    }',
    TRUE,
    ARRAY['tier-based', 'routes', 'access-control']
),
(
    'breaking_change_protection',
    'BREAKING_CHANGES',
    'Protect against breaking API changes',
    '# Breaking Change Protection Policy
package schema.breaking_change

import future.keywords.if

default is_breaking := false

# Severity level: {{SEVERITY}}
severity := "{{SEVERITY}}"

# Protected fields
protected_fields := {{PROTECTED_FIELDS}}

# Critical endpoints
critical_endpoints := {{CRITICAL_ENDPOINTS}}

# Field removed check
is_breaking if {
    input.change_type == "field_removed"
    some field in protected_fields
    input.field == field
}

# Endpoint removed check
is_breaking if {
    input.change_type == "endpoint_removed"
    some endpoint in critical_endpoints
    input.path == endpoint
}

# Type change check
is_breaking if {
    input.change_type == "type_changed"
    severity in ["CRITICAL", "HIGH"]
}

# Required field added
is_breaking if {
    input.change_type == "field_added"
    input.required == true
    severity == "CRITICAL"
}',
    '{
        "type": "object",
        "required": ["SEVERITY"],
        "properties": {
            "SEVERITY": {"type": "string", "enum": ["CRITICAL", "HIGH", "MEDIUM", "LOW"], "default": "HIGH"},
            "PROTECTED_FIELDS": {"type": "array", "items": {"type": "string"}, "default": []},
            "CRITICAL_ENDPOINTS": {"type": "array", "items": {"type": "string"}, "default": []}
        }
    }',
    '{
        "SEVERITY": "HIGH",
        "PROTECTED_FIELDS": ["user.id", "user.email"],
        "CRITICAL_ENDPOINTS": ["/api/v1/auth", "/api/v1/payment"]
    }',
    TRUE,
    ARRAY['breaking-changes', 'protection', 'validation']
);

-- ============================================================
-- INSERT ENDPOINT VERSION REQUIREMENTS
-- ============================================================

INSERT INTO endpoint_version_requirements (feature_key, feature_type, minimum_api_version, description, is_active) VALUES
('circuit_breaker', 'EXTENSION', 'v2', 'Circuit breaker functionality requires API v2 or higher for proper failure handling', TRUE),
('advanced_caching', 'EXTENSION', 'v2.1', 'Advanced caching with TTL and invalidation requires v2.1+', TRUE),
('load_balancing', 'EXTENSION', 'v2', 'Load balancing across multiple backends requires v2+', TRUE),
('compression', 'EXTENSION', 'v1', 'Response compression available in all versions', TRUE),
('monitoring', 'EXTENSION', 'v2', 'Enhanced monitoring and metrics require v2+', TRUE),
('rate_limiting', 'EXTENSION', 'v1', 'Basic rate limiting available in all versions', TRUE),
('authentication', 'EXTENSION', 'v1', 'Authentication available in all versions', TRUE),
('cors', 'EXTENSION', 'v1', 'CORS handling available in all versions', TRUE);

-- ============================================================
-- CREATE VIEWS FOR POLICY MANAGEMENT
-- ============================================================

-- View: Active tenant policy bindings with template details
CREATE OR REPLACE VIEW active_tenant_policies AS
SELECT 
    tpb.id AS binding_id,
    tpb.tenant_id,
    tpb.binding_name,
    pt.name AS template_name,
    pt.category,
    pt.version AS template_version,
    tpb.parameters,
    tpb.priority,
    tpb.generation_status,
    tpb.last_generated_at,
    pv.id AS policy_version_id,
    pv.version AS policy_version,
    pv.is_active AS policy_is_active
FROM tenant_policy_bindings tpb
JOIN policy_templates pt ON tpb.policy_template_id = pt.id
LEFT JOIN policy_versions pv ON tpb.generated_policy_id = pv.id
WHERE tpb.is_active = TRUE
ORDER BY tpb.tenant_id, tpb.priority DESC;

COMMENT ON VIEW active_tenant_policies IS 'Shows active policy bindings with template and generated policy details';

-- View: Policy template usage statistics
CREATE OR REPLACE VIEW policy_template_usage AS
SELECT 
    pt.id AS template_id,
    pt.name AS template_name,
    pt.category,
    COUNT(tpb.id) AS total_bindings,
    COUNT(CASE WHEN tpb.is_active THEN 1 END) AS active_bindings,
    COUNT(CASE WHEN tpb.generation_status = 'GENERATED' THEN 1 END) AS successful_generations,
    COUNT(CASE WHEN tpb.generation_status = 'FAILED' THEN 1 END) AS failed_generations,
    MAX(tpb.last_generated_at) AS last_generation_time
FROM policy_templates pt
LEFT JOIN tenant_policy_bindings tpb ON pt.id = tpb.policy_template_id
GROUP BY pt.id, pt.name, pt.category;

COMMENT ON VIEW policy_template_usage IS 'Statistics on policy template usage and generation success rates';

-- ============================================================
-- CREATE FUNCTIONS
-- ============================================================

-- Function to auto-generate policies for a tenant based on tier
CREATE OR REPLACE FUNCTION auto_assign_tier_policies(
    p_tenant_id VARCHAR(255),
    p_tier VARCHAR(50)
) RETURNS TABLE(binding_id UUID, template_name VARCHAR, status VARCHAR) AS $$
DECLARE
    v_template RECORD;
    v_binding_id UUID;
    v_parameters JSONB;
BEGIN
    -- Find all tier-based templates
    FOR v_template IN 
        SELECT id, name, parameter_schema, example_parameters
        FROM policy_templates
        WHERE is_system_defined = TRUE
        AND is_active = TRUE
        AND tags && ARRAY['tier-based']
    LOOP
        -- Build parameters from example, replacing TIER and TENANT_ID
        v_parameters := v_template.example_parameters;
        v_parameters := jsonb_set(v_parameters, '{TIER}', to_jsonb(p_tier));
        v_parameters := jsonb_set(v_parameters, '{TENANT_ID}', to_jsonb(p_tenant_id));
        
        -- Insert or update binding
        INSERT INTO tenant_policy_bindings (
            tenant_id,
            policy_template_id,
            parameters,
            binding_name,
            generation_status,
            created_by
        ) VALUES (
            p_tenant_id,
            v_template.id,
            v_parameters,
            v_template.name || ' for ' || p_tenant_id,
            'PENDING',
            'auto_assign_function'
        )
        ON CONFLICT (tenant_id, policy_template_id) 
        DO UPDATE SET
            parameters = EXCLUDED.parameters,
            generation_status = 'NEEDS_REGENERATION',
            updated_at = CURRENT_TIMESTAMP
        RETURNING id INTO v_binding_id;
        
        -- Return result
        binding_id := v_binding_id;
        template_name := v_template.name;
        status := 'CREATED';
        RETURN NEXT;
    END LOOP;
END;
$$ LANGUAGE plpgsql;

COMMENT ON FUNCTION auto_assign_tier_policies IS 'Automatically creates policy bindings for a tenant based on their tier';

-- Function to check if feature requires specific API version
CREATE OR REPLACE FUNCTION validate_feature_version(
    p_feature_key VARCHAR(255),
    p_api_version VARCHAR(50)
) RETURNS TABLE(is_valid BOOLEAN, message TEXT) AS $$
DECLARE
    v_req RECORD;
    v_min_version VARCHAR(50);
    v_max_version VARCHAR(50);
BEGIN
    -- Get version requirement
    SELECT minimum_api_version, maximum_api_version
    INTO v_min_version, v_max_version
    FROM endpoint_version_requirements
    WHERE feature_key = p_feature_key
    AND is_active = TRUE
    LIMIT 1;
    
    IF NOT FOUND THEN
        -- No requirement, allow all versions
        is_valid := TRUE;
        message := 'No version requirement for feature';
        RETURN NEXT;
        RETURN;
    END IF;
    
    -- Simple version comparison (assumes vX.Y.Z format)
    -- This is a simplified check; production should use proper semver comparison
    IF p_api_version >= v_min_version THEN
        IF v_max_version IS NULL OR p_api_version <= v_max_version THEN
            is_valid := TRUE;
            message := 'Version requirement satisfied';
        ELSE
            is_valid := FALSE;
            message := 'API version too high. Maximum: ' || v_max_version;
        END IF;
    ELSE
        is_valid := FALSE;
        message := 'API version too low. Minimum required: ' || v_min_version;
    END IF;
    
    RETURN NEXT;
END;
$$ LANGUAGE plpgsql STABLE;

COMMENT ON FUNCTION validate_feature_version IS 'Validates if an API version meets feature requirements';

-- ============================================================
-- UPDATE TRIGGERS
-- ============================================================

-- Auto-update timestamp trigger
CREATE OR REPLACE FUNCTION update_timestamp()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER policy_templates_update_timestamp
    BEFORE UPDATE ON policy_templates
    FOR EACH ROW
    EXECUTE FUNCTION update_timestamp();

CREATE TRIGGER tenant_policy_bindings_update_timestamp
    BEFORE UPDATE ON tenant_policy_bindings
    FOR EACH ROW
    EXECUTE FUNCTION update_timestamp();

CREATE TRIGGER endpoint_version_requirements_update_timestamp
    BEFORE UPDATE ON endpoint_version_requirements
    FOR EACH ROW
    EXECUTE FUNCTION update_timestamp();

-- Mark bindings for regeneration when template is updated
CREATE OR REPLACE FUNCTION mark_bindings_for_regeneration()
RETURNS TRIGGER AS $$
BEGIN
    -- If template content changed and auto_regenerate is enabled
    IF NEW.template_content != OLD.template_content THEN
        UPDATE tenant_policy_bindings
        SET generation_status = 'NEEDS_REGENERATION',
            updated_at = CURRENT_TIMESTAMP
        WHERE policy_template_id = NEW.id
        AND auto_regenerate = TRUE
        AND is_active = TRUE;
    END IF;
    
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER policy_template_update_trigger
    AFTER UPDATE ON policy_templates
    FOR EACH ROW
    WHEN (NEW.template_content IS DISTINCT FROM OLD.template_content)
    EXECUTE FUNCTION mark_bindings_for_regeneration();

COMMIT;
