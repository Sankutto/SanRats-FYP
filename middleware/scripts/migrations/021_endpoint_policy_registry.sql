-- Migration 021: Endpoint Policy Registry
-- Purpose: Link endpoints to required policies for centralized policy enforcement
-- Date: 2025-12-31

BEGIN;

-- Create endpoint_policy_mappings table
CREATE TABLE IF NOT EXISTS endpoint_policy_mappings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    
    -- Endpoint identification
    endpoint_pattern VARCHAR(500) NOT NULL,
    http_method VARCHAR(10) NOT NULL CHECK (http_method IN ('GET', 'POST', 'PUT', 'PATCH', 'DELETE', '*')),
    
    -- Policy associations
    policy_template_id UUID NOT NULL,
    is_required BOOLEAN DEFAULT TRUE, -- If false, policy is advisory
    priority INTEGER DEFAULT 100,
    
    -- Scope control
    applies_to_scope VARCHAR(50) DEFAULT 'ALL' CHECK (applies_to_scope IN ('ALL', 'TENANT', 'CUSTOMIZATION')),
    customization_id VARCHAR(255), -- NULL means applies to all
    
    -- Common API handling
    allow_without_policy BOOLEAN DEFAULT FALSE, -- For endpoints that should work without specific policies
    
    -- Metadata
    description TEXT,
    is_active BOOLEAN DEFAULT TRUE,
    
    -- Audit
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255)
);

-- Add foreign key to policy_templates
ALTER TABLE endpoint_policy_mappings 
ADD CONSTRAINT fk_endpoint_policy_template 
FOREIGN KEY (policy_template_id) 
REFERENCES policy_templates(id) 
ON DELETE CASCADE;

-- Indexes
CREATE INDEX idx_endpoint_policy_pattern ON endpoint_policy_mappings(endpoint_pattern);
CREATE INDEX idx_endpoint_policy_method ON endpoint_policy_mappings(http_method);
CREATE INDEX idx_endpoint_policy_template ON endpoint_policy_mappings(policy_template_id);
CREATE INDEX idx_endpoint_policy_customization ON endpoint_policy_mappings(customization_id);
CREATE INDEX idx_endpoint_policy_active ON endpoint_policy_mappings(is_active) WHERE is_active = true;

-- View: Endpoint Policy Coverage
CREATE OR REPLACE VIEW endpoint_policy_coverage AS
SELECT 
    epm.id,
    epm.endpoint_pattern,
    epm.http_method,
    epm.applies_to_scope,
    epm.customization_id,
    pt.name AS policy_name,
    pt.category AS policy_category,
    pt.policy_scope,
    epm.is_required,
    epm.allow_without_policy,
    epm.priority,
    COUNT(DISTINCT tpb.tenant_id) AS tenant_count
FROM endpoint_policy_mappings epm
INNER JOIN policy_templates pt ON epm.policy_template_id = pt.id
LEFT JOIN tenant_policy_bindings tpb ON tpb.policy_template_id = pt.id AND tpb.is_active = true
WHERE epm.is_active = true AND pt.is_active = true
GROUP BY epm.id, epm.endpoint_pattern, epm.http_method, epm.applies_to_scope, 
         epm.customization_id, pt.name, pt.category, pt.policy_scope, 
         epm.is_required, epm.allow_without_policy, epm.priority
ORDER BY epm.endpoint_pattern, epm.priority DESC;

-- View: Common API Endpoints (no specific policy required)
CREATE OR REPLACE VIEW common_api_endpoints AS
SELECT DISTINCT
    endpoint_pattern,
    http_method,
    description
FROM endpoint_policy_mappings
WHERE allow_without_policy = true 
  AND is_active = true
ORDER BY endpoint_pattern;

-- Function: Get applicable policies for an endpoint
CREATE OR REPLACE FUNCTION get_endpoint_policies(
    p_endpoint VARCHAR(500),
    p_method VARCHAR(10),
    p_customization_id VARCHAR(255) DEFAULT NULL
) RETURNS TABLE (
    policy_template_id UUID,
    policy_name VARCHAR(255),
    is_required BOOLEAN,
    priority INTEGER,
    applies_to_scope VARCHAR(50)
) AS $$
BEGIN
    RETURN QUERY
    SELECT 
        epm.policy_template_id,
        pt.name AS policy_name,
        epm.is_required,
        epm.priority,
        epm.applies_to_scope
    FROM endpoint_policy_mappings epm
    INNER JOIN policy_templates pt ON epm.policy_template_id = pt.id
    WHERE epm.is_active = true
      AND pt.is_active = true
      AND (epm.endpoint_pattern = p_endpoint OR epm.endpoint_pattern = '*')
      AND (epm.http_method = p_method OR epm.http_method = '*')
      AND (
          epm.applies_to_scope = 'ALL' 
          OR (epm.applies_to_scope = 'CUSTOMIZATION' AND epm.customization_id = p_customization_id)
      )
    ORDER BY 
        CASE WHEN epm.customization_id IS NOT NULL THEN 1 ELSE 2 END, -- Customization-specific first
        epm.priority DESC,
        epm.is_required DESC;
END;
$$ LANGUAGE plpgsql STABLE;

-- Function: Check if endpoint allows access without policy
CREATE OR REPLACE FUNCTION is_common_api_endpoint(
    p_endpoint VARCHAR(500),
    p_method VARCHAR(10)
) RETURNS BOOLEAN AS $$
DECLARE
    v_allow_without_policy BOOLEAN;
BEGIN
    SELECT allow_without_policy INTO v_allow_without_policy
    FROM endpoint_policy_mappings
    WHERE endpoint_pattern = p_endpoint
      AND (http_method = p_method OR http_method = '*')
      AND is_active = true
    LIMIT 1;
    
    RETURN COALESCE(v_allow_without_policy, false);
END;
$$ LANGUAGE plpgsql STABLE;

-- Sample mappings: Link common endpoints to policies
-- Note: These reference existing policy templates from migration 014

-- Access Control policies for user management
INSERT INTO endpoint_policy_mappings (endpoint_pattern, http_method, policy_template_id, applies_to_scope, is_required, priority, description) 
SELECT '/api/v1/users', 'GET', id, 'ALL', true, 100, 'User listing requires access control'
FROM policy_templates WHERE name = 'Basic Access Control' LIMIT 1;

INSERT INTO endpoint_policy_mappings (endpoint_pattern, http_method, policy_template_id, applies_to_scope, is_required, priority, description)
SELECT '/api/v1/users', 'POST', id, 'ALL', true, 100, 'User creation requires access control'
FROM policy_templates WHERE name = 'Basic Access Control' LIMIT 1;

-- Common API endpoints (allow without policy)
INSERT INTO endpoint_policy_mappings (endpoint_pattern, http_method, policy_template_id, applies_to_scope, allow_without_policy, description)
SELECT '/api/v1/health', '*', id, 'ALL', true, 'Health check endpoint'
FROM policy_templates WHERE name = 'Basic Access Control' LIMIT 1;

INSERT INTO endpoint_policy_mappings (endpoint_pattern, http_method, policy_template_id, applies_to_scope, allow_without_policy, description)
SELECT '/api/v1/version', 'GET', id, 'ALL', true, 'Version info endpoint'
FROM policy_templates WHERE name = 'Basic Access Control' LIMIT 1;

-- Customization-specific endpoints
INSERT INTO endpoint_policy_mappings (endpoint_pattern, http_method, policy_template_id, applies_to_scope, customization_id, is_required, priority, description)
SELECT '/api/v1/analytics/reports', 'GET', id, 'CUSTOMIZATION', 'analytics-v2', true, 100, 'Analytics reports require customization policy'
FROM policy_templates WHERE name = 'Customization Access Policy' LIMIT 1;

-- Comments
COMMENT ON TABLE endpoint_policy_mappings IS 
'Central registry linking API endpoints to required policy templates';

COMMENT ON COLUMN endpoint_policy_mappings.endpoint_pattern IS 
'API endpoint pattern (supports wildcards). Example: /api/v1/users, /api/v1/analytics/*';

COMMENT ON COLUMN endpoint_policy_mappings.applies_to_scope IS 
'ALL: applies to all requests, TENANT: tenant-level only, CUSTOMIZATION: customization-specific';

COMMENT ON COLUMN endpoint_policy_mappings.allow_without_policy IS 
'If true, endpoint is accessible even without policy (common APIs like health checks)';

COMMENT ON FUNCTION get_endpoint_policies IS 
'Returns all applicable policies for a given endpoint and optional customization';

COMMENT ON FUNCTION is_common_api_endpoint IS 
'Check if an endpoint is marked as a common API that allows access without specific policies';

COMMIT;

-- Verification
SELECT 
    endpoint_pattern,
    http_method,
    COUNT(*) AS policy_count,
    COUNT(*) FILTER (WHERE is_required = true) AS required_policies,
    COUNT(*) FILTER (WHERE allow_without_policy = true) AS common_api_count
FROM endpoint_policy_mappings
WHERE is_active = true
GROUP BY endpoint_pattern, http_method
ORDER BY endpoint_pattern;
