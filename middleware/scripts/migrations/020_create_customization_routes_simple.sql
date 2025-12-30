-- Migration 020: Create Customization Routes Table (Simplified)
-- Purpose: Define reusable routes associated with customizations
-- Date: 2025-12-31

BEGIN;

-- Create customization_routes table
CREATE TABLE IF NOT EXISTS customization_routes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customization_id VARCHAR(255) NOT NULL,
    route_path VARCHAR(500) NOT NULL,
    route_method VARCHAR(10) NOT NULL CHECK (route_method IN ('GET', 'POST', 'PUT', 'PATCH', 'DELETE', '*')),
    
    -- Route metadata
    description TEXT,
    is_required BOOLEAN DEFAULT TRUE,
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
    
    CONSTRAINT unique_customization_route UNIQUE (customization_id, route_path, route_method)
);

-- Indexes
CREATE INDEX IF NOT EXISTS idx_customization_routes_customization_id ON customization_routes(customization_id);
CREATE INDEX IF NOT EXISTS idx_customization_routes_path ON customization_routes(route_path);
CREATE INDEX IF NOT EXISTS idx_customization_routes_active ON customization_routes(is_active) WHERE is_active = true;

-- Sample data
INSERT INTO customization_routes (customization_id, route_path, route_method, description, backend_service, backend_path, is_required) VALUES
('analytics-v2', '/api/v1/analytics/reports', 'GET', 'List analytics reports', 'analytics-service', '/reports', true),
('analytics-v2', '/api/v1/analytics/reports/:id', 'GET', 'Get specific analytics report', 'analytics-service', '/reports/:id', true),
('analytics-v2', '/api/v1/analytics/dashboards', 'GET', 'List analytics dashboards', 'analytics-service', '/dashboards', true),
('analytics-v2', '/api/v1/analytics/export', 'POST', 'Export analytics data', 'analytics-service', '/export', false),
('premium-features', '/api/v1/premium/workflows', 'GET', 'List premium workflows', 'premium-service', '/workflows', true),
('premium-features', '/api/v1/premium/workflows', 'POST', 'Create premium workflow', 'premium-service', '/workflows', true),
('premium-features', '/api/v1/premium/automation', 'GET', 'List automation rules', 'premium-service', '/automation', true),
('data-export', '/api/v1/export/csv', 'POST', 'Export data as CSV', 'export-service', '/csv', true),
('data-export', '/api/v1/export/json', 'POST', 'Export data as JSON', 'export-service', '/json', true),
('data-export', '/api/v1/export/pdf', 'POST', 'Export data as PDF', 'export-service', '/pdf', false),
('reporting-pro', '/api/v1/reports/advanced', 'GET', 'Advanced reporting', 'reporting-service', '/advanced', true),
('reporting-pro', '/api/v1/reports/scheduled', 'GET', 'List scheduled reports', 'reporting-service', '/scheduled', true),
('reporting-pro', '/api/v1/reports/scheduled', 'POST', 'Create scheduled report', 'reporting-service', '/scheduled', true)
ON CONFLICT (customization_id, route_path, route_method) DO NOTHING;

COMMENT ON TABLE customization_routes IS 
'Reusable route definitions for customizations. Routes defined here can be shared across tenants with the customization';

COMMIT;

-- Verification
SELECT 
    customization_id,
    COUNT(*) AS route_count,
    COUNT(*) FILTER (WHERE is_required = true) AS required_routes,
    COUNT(*) FILTER (WHERE is_active = true) AS active_routes
FROM customization_routes
GROUP BY customization_id
ORDER BY customization_id;
