-- Migration 015: Add Customization-to-Policy Mapping
-- Purpose: Link customizations to their specific policy bindings
-- Date: 2025-12-06

BEGIN;

-- ============================================================
-- STEP 1: Add customization_id to tenant_policy_bindings
-- ============================================================

-- Add customization_id column to link policies to specific customizations
ALTER TABLE tenant_policy_bindings
ADD COLUMN IF NOT EXISTS customization_id VARCHAR(255),
ADD COLUMN IF NOT EXISTS is_default BOOLEAN DEFAULT FALSE;

-- Create index for fast lookups by customization
CREATE INDEX IF NOT EXISTS idx_tenant_policy_bindings_customization 
ON tenant_policy_bindings(customization_id) WHERE customization_id IS NOT NULL;

-- Create composite index for tenant + customization lookups
CREATE INDEX IF NOT EXISTS idx_tenant_policy_bindings_tenant_customization 
ON tenant_policy_bindings(tenant_id, customization_id);

-- Create index for default policies
CREATE INDEX IF NOT EXISTS idx_tenant_policy_bindings_default 
ON tenant_policy_bindings(tenant_id, is_default) WHERE is_default = TRUE;

COMMENT ON COLUMN tenant_policy_bindings.customization_id IS 'Optional customization ID - if NULL, policy applies to default tenant context';
COMMENT ON COLUMN tenant_policy_bindings.is_default IS 'Whether this is a default policy for the tenant (used when no customization_id in request)';

-- ============================================================
-- STEP 2: Add policy_scope to policy_templates
-- ============================================================

-- Add scope field to templates to indicate if they can be customization-specific
ALTER TABLE policy_templates
ADD COLUMN IF NOT EXISTS policy_scope VARCHAR(50) DEFAULT 'TENANT';

CREATE INDEX IF NOT EXISTS idx_policy_templates_scope ON policy_templates(policy_scope);

COMMENT ON COLUMN policy_templates.policy_scope IS 'Policy scope: TENANT (default policies), CUSTOMIZATION (customization-specific), BOTH';

-- ============================================================
-- STEP 3: Create policy resolution view
-- ============================================================

-- View to help resolve which policies apply to a request
CREATE OR REPLACE VIEW policy_resolution_view AS
SELECT 
    tpb.id,
    tpb.tenant_id,
    tpb.customization_id,
    tpb.is_default,
    tpb.is_active,
    tpb.priority,
    tpb.generated_policy_id,
    tpb.generation_status,
    pt.name as template_name,
    pt.category as template_category,
    pt.policy_scope,
    pv.name as policy_name,
    pv.version as policy_version,
    pv.is_active as policy_is_active,
    pv.approval_status,
    CASE 
        WHEN tpb.customization_id IS NOT NULL THEN 'CUSTOMIZATION'
        WHEN tpb.is_default = TRUE THEN 'DEFAULT'
        ELSE 'TENANT'
    END as resolution_type
FROM tenant_policy_bindings tpb
JOIN policy_templates pt ON tpb.policy_template_id = pt.id
LEFT JOIN policy_versions pv ON tpb.generated_policy_id = pv.id
WHERE tpb.is_active = TRUE
ORDER BY tpb.priority DESC;

COMMENT ON VIEW policy_resolution_view IS 'Helps resolve which policies apply to a request based on tenant and customization context';

-- ============================================================
-- STEP 4: Migration of existing bindings to default policies
-- ============================================================

-- Mark all existing bindings without customization_id as default policies
UPDATE tenant_policy_bindings
SET is_default = TRUE
WHERE customization_id IS NULL AND is_active = TRUE;

-- ============================================================
-- STEP 5: Add validation constraints
-- ============================================================

-- Ensure that either customization_id is set OR is_default is true
-- (A policy must be either default or customization-specific, not both)
ALTER TABLE tenant_policy_bindings
ADD CONSTRAINT chk_policy_binding_scope 
CHECK (
    (customization_id IS NULL AND is_default = TRUE) OR
    (customization_id IS NOT NULL AND is_default = FALSE)
);

-- ============================================================
-- STEP 6: Add helper function for policy resolution
-- ============================================================

-- Function to get applicable policy bindings for a request
CREATE OR REPLACE FUNCTION get_applicable_policies(
    p_tenant_id VARCHAR,
    p_customization_id VARCHAR DEFAULT NULL
) RETURNS TABLE (
    binding_id UUID,
    policy_name VARCHAR,
    policy_version VARCHAR,
    priority INTEGER,
    resolution_type VARCHAR
) AS $$
BEGIN
    RETURN QUERY
    SELECT 
        tpb.id,
        pv.name,
        pv.version,
        tpb.priority,
        CASE 
            WHEN tpb.customization_id IS NOT NULL THEN 'CUSTOMIZATION'
            ELSE 'DEFAULT'
        END::VARCHAR as resolution_type
    FROM tenant_policy_bindings tpb
    JOIN policy_versions pv ON tpb.generated_policy_id = pv.id
    WHERE tpb.tenant_id = p_tenant_id
    AND tpb.is_active = TRUE
    AND pv.is_active = TRUE
    AND (
        -- If customization_id provided, get customization-specific policies
        (p_customization_id IS NOT NULL AND tpb.customization_id = p_customization_id)
        OR
        -- Always include default policies
        (tpb.is_default = TRUE)
    )
    ORDER BY 
        -- Customization-specific policies have higher priority
        CASE WHEN tpb.customization_id IS NOT NULL THEN 1 ELSE 2 END,
        tpb.priority DESC;
END;
$$ LANGUAGE plpgsql;

COMMENT ON FUNCTION get_applicable_policies IS 'Returns all applicable policies for a tenant request, considering customization context';

-- ============================================================
-- STEP 7: Add audit logging for policy resolution
-- ============================================================

CREATE TABLE IF NOT EXISTS policy_resolution_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    customization_id VARCHAR(255),
    request_path VARCHAR(500),
    request_method VARCHAR(10),
    
    -- Resolved policies
    resolved_policy_ids TEXT[], -- Array of policy IDs that were applied
    resolution_type VARCHAR(50), -- 'DEFAULT', 'CUSTOMIZATION', 'MIXED'
    
    -- Policy evaluation results
    evaluation_result BOOLEAN,
    evaluation_reason TEXT,
    
    -- Performance metrics
    resolution_time_ms INTEGER,
    evaluation_time_ms INTEGER,
    
    -- Metadata
    request_headers JSONB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_policy_resolution_logs_tenant ON policy_resolution_logs(tenant_id);
CREATE INDEX idx_policy_resolution_logs_customization ON policy_resolution_logs(customization_id);
CREATE INDEX idx_policy_resolution_logs_created ON policy_resolution_logs(created_at);

COMMENT ON TABLE policy_resolution_logs IS 'Audit log of policy resolutions for debugging and analytics';

COMMIT;
