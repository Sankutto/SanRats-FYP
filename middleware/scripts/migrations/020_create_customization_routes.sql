-- Migration 020: Create Customization Routes Table
-- Purpose: Define reusable routes associated with customizations
-- Routes are defined at customization level and automatically available to all tenants with that customization
-- Author: System
-- Date: 2025-12-31

BEGIN;

-- Create customization_routes table for reusable route definitions
CREATE TABLE IF NOT EXISTS customization_routes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customization_id VARCHAR(255) NOT NULL,
    route_path VARCHAR(500) NOT NULL,
    route_method VARCHAR(10) NOT NULL CHECK (route_method IN ('GET', 'POST', 'PUT', 'PATCH', 'DELETE', '*')),
    
    -- Route metadata
    description TEXT,
    is_required BOOLEAN DEFAULT TRUE, -- If false, route is optional for this customization
    requires_authentication BOOLEAN DEFAULT TRUE,
    
    -- Backend routing
    backend_service VARCHAR(255),
    backend_path VARCHAR(500),
    timeout_ms INTEGER DEFAULT 5000,
    
    -- Status
    is_active BOOLEAN DEFAULT TRUE,
    
    -- Audit fields
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    
    -- Ensure unique route per customization
    CONSTRAINT unique_customization_route UNIQUE (customization_id, route_path, route_method)
);

-- Indexes for efficient lookups
CREATE INDEX idx_customization_routes_customization_id ON customization_routes(customization_id);
CREATE INDEX idx_customization_routes_path ON customization_routes(route_path);
CREATE INDEX idx_customization_routes_active ON customization_routes(is_active) WHERE is_active = true;

-- Function to automatically create tenant routes when customization is bound
CREATE OR REPLACE FUNCTION auto_provision_customization_routes()
RETURNS TRIGGER AS $$
BEGIN
    -- When a customization is bound to a tenant (is_active = true), 
    -- automatically create route entries for that tenant
    IF NEW.is_active = true AND (TG_OP = 'INSERT' OR (TG_OP = 'UPDATE' AND OLD.is_active = false)) THEN
        INSERT INTO routes (
            id,
            tenant_id,
            path,
            method,
            required_customization_ids,
            allow_without_customization,
            backend_service,
            backend_path,
            timeout_ms,
            is_active,
            created_at
        )
        SELECT 
            gen_random_uuid(),
            NEW.tenant_id,
            cr.route_path,
            cr.route_method,
            ARRAY[NEW.customization_id],
            NOT cr.is_required,
            cr.backend_service,
            cr.backend_path,
            cr.timeout_ms,
            cr.is_active,
            NOW()
        FROM customization_routes cr
        WHERE cr.customization_id = NEW.customization_id
          AND cr.is_active = true
        ON CONFLICT (tenant_id, path, method) DO UPDATE SET
            required_customization_ids = ARRAY_APPEND(
                CASE 
                    WHEN routes.required_customization_ids @> ARRAY[NEW.customization_id] 
                    THEN routes.required_customization_ids
                    ELSE ARRAY_APPEND(routes.required_customization_ids, NEW.customization_id)
                END,
                NULL -- This is removed by ARRAY_AGG
            ),
            updated_at = NOW();
    END IF;
    
    -- When a customization is deactivated, optionally remove or flag the routes
    IF NEW.is_active = false AND OLD.is_active = true THEN
        -- Option 1: Remove customization from required list
        UPDATE routes
        SET required_customization_ids = ARRAY_REMOVE(required_customization_ids, NEW.customization_id),
            updated_at = NOW()
        WHERE tenant_id = NEW.tenant_id
          AND NEW.customization_id = ANY(required_customization_ids);
        
        -- Option 2: Deactivate routes that ONLY belong to this customization
        UPDATE routes
        SET is_active = false,
            updated_at = NOW()
        WHERE tenant_id = NEW.tenant_id
          AND required_customization_ids = ARRAY[NEW.customization_id];
    END IF;
    
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Create trigger on customization_version_bindings
CREATE TRIGGER trigger_auto_provision_customization_routes
    AFTER INSERT OR UPDATE ON customization_version_bindings
    FOR EACH ROW
    EXECUTE FUNCTION auto_provision_customization_routes();

-- View to show all routes available for a customization
CREATE OR REPLACE VIEW customization_route_catalog AS
SELECT 
    cr.id,
    cr.customization_id,
    cr.route_path,
    cr.route_method,
    cr.description,
    cr.is_required,
    cr.requires_authentication,
    cr.backend_service,
    cr.backend_path,
    cr.is_active,
    COUNT(DISTINCT cvb.tenant_id) FILTER (WHERE cvb.is_active = true) AS active_tenant_count,
    ARRAY_AGG(DISTINCT cvb.tenant_id) FILTER (WHERE cvb.is_active = true) AS active_tenants
FROM customization_routes cr
LEFT JOIN customization_version_bindings cvb ON cr.customization_id = cvb.customization_id
GROUP BY cr.id, cr.customization_id, cr.route_path, cr.route_method, 
         cr.description, cr.is_required, cr.requires_authentication,
         cr.backend_service, cr.backend_path, cr.is_active;

-- View to show tenant's available routes from their customizations
CREATE OR REPLACE VIEW tenant_customization_routes AS
SELECT DISTINCT
    cvb.tenant_id,
    cvb.customization_id,
    cr.route_path,
    cr.route_method,
    cr.description,
    cr.is_required,
    cr.requires_authentication,
    cr.backend_service,
    cr.backend_path,
    cvb.is_active AS customization_active,
    cvb.expires_at,
    CASE 
        WHEN cvb.is_active = false THEN 'INACTIVE'
        WHEN cvb.expires_at IS NOT NULL AND cvb.expires_at <= NOW() THEN 'EXPIRED'
        ELSE 'ACTIVE'
    END AS access_status
FROM customization_version_bindings cvb
INNER JOIN customization_routes cr ON cvb.customization_id = cr.customization_id
WHERE cr.is_active = true
ORDER BY cvb.tenant_id, cr.route_path;

-- Sample customization routes for common customizations
INSERT INTO customization_routes (customization_id, route_path, route_method, description, backend_service, backend_path, is_required) VALUES
-- Analytics customization routes
('analytics-v2', '/api/v1/analytics/reports', 'GET', 'List analytics reports', 'analytics-service', '/reports', true),
('analytics-v2', '/api/v1/analytics/reports/:id', 'GET', 'Get specific analytics report', 'analytics-service', '/reports/:id', true),
('analytics-v2', '/api/v1/analytics/dashboards', 'GET', 'List analytics dashboards', 'analytics-service', '/dashboards', true),
('analytics-v2', '/api/v1/analytics/export', 'POST', 'Export analytics data', 'analytics-service', '/export', false),

-- Premium features routes
('premium-features', '/api/v1/premium/workflows', 'GET', 'List premium workflows', 'premium-service', '/workflows', true),
('premium-features', '/api/v1/premium/workflows', 'POST', 'Create premium workflow', 'premium-service', '/workflows', true),
('premium-features', '/api/v1/premium/automation', 'GET', 'List automation rules', 'premium-service', '/automation', true),

-- Data export routes
('data-export', '/api/v1/export/csv', 'POST', 'Export data as CSV', 'export-service', '/csv', true),
('data-export', '/api/v1/export/json', 'POST', 'Export data as JSON', 'export-service', '/json', true),
('data-export', '/api/v1/export/pdf', 'POST', 'Export data as PDF', 'export-service', '/pdf', false),

-- Reporting pro routes
('reporting-pro', '/api/v1/reports/advanced', 'GET', 'Advanced reporting', 'reporting-service', '/advanced', true),
('reporting-pro', '/api/v1/reports/scheduled', 'GET', 'List scheduled reports', 'reporting-service', '/scheduled', true),
('reporting-pro', '/api/v1/reports/scheduled', 'POST', 'Create scheduled report', 'reporting-service', '/scheduled', true)
ON CONFLICT (customization_id, route_path, route_method) DO NOTHING;

-- Add comments
COMMENT ON TABLE customization_routes IS 
'Reusable route definitions for customizations. Routes defined here are automatically provisioned to tenants when they enable the customization';

COMMENT ON COLUMN customization_routes.is_required IS 
'If true, this route is essential for the customization to function. If false, it is optional/enhanced functionality';

COMMENT ON COLUMN customization_routes.requires_authentication IS 
'Whether this route requires user authentication';

COMMIT;

-- Verification query
SELECT 
    customization_id,
    COUNT(*) AS route_count,
    ARRAY_AGG(route_path || ' [' || route_method || ']') AS routes
FROM customization_routes
WHERE is_active = true
GROUP BY customization_id
ORDER BY customization_id;
