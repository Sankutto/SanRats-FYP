-- Migration 009: Add customization requirements to routes
-- Purpose: Enable route-level customization authorization
-- Author: System
-- Date: 2025-11-28

BEGIN;

-- Add customization requirement fields to routes table
ALTER TABLE routes 
ADD COLUMN IF NOT EXISTS required_customization_ids TEXT[] DEFAULT '{}',
ADD COLUMN IF NOT EXISTS allow_without_customization BOOLEAN DEFAULT FALSE;

-- Create index for efficient customization requirement lookups
CREATE INDEX IF NOT EXISTS idx_routes_required_customizations 
ON routes USING GIN (required_customization_ids);

-- Create view for routes with customization requirements
CREATE OR REPLACE VIEW routes_with_customization_requirements AS
SELECT 
    r.id,
    r.path,
    r.method,
    r.tenant_id,
    r.required_customization_ids,
    r.allow_without_customization,
    ARRAY_LENGTH(r.required_customization_ids, 1) AS required_customization_count,
    r.is_active,
    r.created_at,
    r.updated_at
FROM routes r
WHERE ARRAY_LENGTH(r.required_customization_ids, 1) > 0
ORDER BY r.tenant_id, r.path;

COMMENT ON VIEW routes_with_customization_requirements IS 
'Routes that require specific customizations for access';

-- Create view for tenant customization coverage
-- Shows which routes a tenant can access based on their customizations
CREATE OR REPLACE VIEW tenant_customization_route_coverage AS
SELECT 
    r.tenant_id,
    r.id AS route_id,
    r.path,
    r.method,
    r.required_customization_ids,
    ARRAY_AGG(DISTINCT cvb.customization_id) AS tenant_customizations,
    ARRAY_LENGTH(r.required_customization_ids, 1) AS required_count,
    COUNT(DISTINCT cvb.customization_id) AS fulfilled_count,
    CASE 
        WHEN r.allow_without_customization THEN true
        WHEN ARRAY_LENGTH(r.required_customization_ids, 1) = 0 THEN true
        WHEN COUNT(DISTINCT cvb.customization_id) >= ARRAY_LENGTH(r.required_customization_ids, 1) THEN true
        ELSE false
    END AS has_access,
    CASE
        WHEN COUNT(DISTINCT cvb.customization_id) = 0 THEN 'NO_CUSTOMIZATIONS'
        WHEN COUNT(DISTINCT cvb.customization_id) < ARRAY_LENGTH(r.required_customization_ids, 1) THEN 'PARTIAL_ACCESS'
        ELSE 'FULL_ACCESS'
    END AS access_status
FROM routes r
LEFT JOIN customization_version_bindings cvb ON 
    r.tenant_id = cvb.tenant_id AND 
    cvb.customization_id = ANY(r.required_customization_ids) AND
    cvb.is_active = true AND
    (cvb.expires_at IS NULL OR cvb.expires_at > NOW())
WHERE r.is_active = true
GROUP BY r.tenant_id, r.id, r.path, r.method, r.required_customization_ids, r.allow_without_customization
ORDER BY r.tenant_id, has_access DESC, r.path;

COMMENT ON VIEW tenant_customization_route_coverage IS 
'Shows route access status for each tenant based on their active customizations';

-- Create function to check if tenant can access route
CREATE OR REPLACE FUNCTION can_tenant_access_route(
    p_tenant_id TEXT,
    p_route_id TEXT
) RETURNS TABLE (
    can_access BOOLEAN,
    missing_customizations TEXT[],
    expired_customizations TEXT[],
    reason TEXT
) AS $$
DECLARE
    v_route RECORD;
    v_active_customizations TEXT[];
    v_expired_customizations TEXT[];
    v_missing TEXT[];
BEGIN
    -- Get route details
    SELECT 
        required_customization_ids,
        allow_without_customization,
        is_active
    INTO v_route
    FROM routes
    WHERE id = p_route_id;

    -- Route not found or inactive
    IF NOT FOUND OR NOT v_route.is_active THEN
        RETURN QUERY SELECT false, '{}'::TEXT[], '{}'::TEXT[], 'Route not found or inactive';
        RETURN;
    END IF;

    -- No customization required
    IF ARRAY_LENGTH(v_route.required_customization_ids, 1) = 0 OR v_route.allow_without_customization THEN
        RETURN QUERY SELECT true, '{}'::TEXT[], '{}'::TEXT[], 'No customization required';
        RETURN;
    END IF;

    -- Get tenant's active customizations
    SELECT ARRAY_AGG(customization_id)
    INTO v_active_customizations
    FROM customization_version_bindings
    WHERE tenant_id = p_tenant_id
      AND customization_id = ANY(v_route.required_customization_ids)
      AND is_active = true
      AND (expires_at IS NULL OR expires_at > NOW());

    -- Get tenant's expired customizations
    SELECT ARRAY_AGG(customization_id)
    INTO v_expired_customizations
    FROM customization_version_bindings
    WHERE tenant_id = p_tenant_id
      AND customization_id = ANY(v_route.required_customization_ids)
      AND is_active = true
      AND expires_at IS NOT NULL
      AND expires_at <= NOW();

    -- Find missing customizations
    SELECT ARRAY_AGG(unnest)
    INTO v_missing
    FROM UNNEST(v_route.required_customization_ids)
    WHERE unnest NOT IN (
        SELECT COALESCE(UNNEST(v_active_customizations), NULL)
        UNION
        SELECT COALESCE(UNNEST(v_expired_customizations), NULL)
    );

    -- Determine access
    IF ARRAY_LENGTH(v_expired_customizations, 1) > 0 THEN
        RETURN QUERY SELECT 
            false, 
            COALESCE(v_missing, '{}'::TEXT[]), 
            v_expired_customizations, 
            'Required customizations have expired';
    ELSIF ARRAY_LENGTH(v_missing, 1) > 0 THEN
        RETURN QUERY SELECT 
            false, 
            v_missing, 
            '{}'::TEXT[], 
            'Missing required customizations';
    ELSE
        RETURN QUERY SELECT 
            true, 
            '{}'::TEXT[], 
            '{}'::TEXT[], 
            'All customizations valid';
    END IF;
END;
$$ LANGUAGE plpgsql STABLE;

COMMENT ON FUNCTION can_tenant_access_route IS 
'Check if a tenant has the required customizations to access a route';

-- Sample data: Add customization requirements to some routes
-- Example: Advanced analytics endpoint requires analytics customization
UPDATE routes
SET 
    required_customization_ids = ARRAY['analytics-v2', 'reporting-pro'],
    allow_without_customization = false
WHERE path LIKE '%/analytics/%' OR path LIKE '%/reports/advanced%';

-- Example: Premium features require premium customization
UPDATE routes
SET 
    required_customization_ids = ARRAY['premium-features'],
    allow_without_customization = false
WHERE path LIKE '%/premium/%';

-- Example: Export features require export customization
UPDATE routes
SET 
    required_customization_ids = ARRAY['data-export'],
    allow_without_customization = true  -- Allow with warnings
WHERE path LIKE '%/export/%';

-- Add comments
COMMENT ON COLUMN routes.required_customization_ids IS 
'Array of customization IDs required to access this route';

COMMENT ON COLUMN routes.allow_without_customization IS 
'If true, allow access even without required customizations (useful for graceful degradation)';

COMMIT;

-- Verify changes
SELECT 
    path,
    method,
    required_customization_ids,
    allow_without_customization
FROM routes
WHERE ARRAY_LENGTH(required_customization_ids, 1) > 0
LIMIT 10;
