-- Tenant Customization Tracking
CREATE TABLE IF NOT EXISTS tenant_customizations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    customization_id VARCHAR(255) NOT NULL,
    customization_name VARCHAR(255) NOT NULL,
    service_name VARCHAR(255) NOT NULL,
    extension_point VARCHAR(255) NOT NULL,
    customization_type VARCHAR(50) NOT NULL,
    
    -- Configuration
    configuration JSONB DEFAULT '{}'::jsonb,
    is_active BOOLEAN DEFAULT true,
    priority INTEGER DEFAULT 0,
    
    -- Performance Tracking
    execution_count BIGINT DEFAULT 0,
    average_latency_ms DECIMAL(10, 2) DEFAULT 0,
    error_count BIGINT DEFAULT 0,
    last_executed_at TIMESTAMP,
    
    -- Metadata
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    UNIQUE(tenant_id, customization_id)
);

-- Metrics and Observability Logs
CREATE TABLE IF NOT EXISTS metrics_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    metric_type VARCHAR(50) NOT NULL,
    service_name VARCHAR(255),
    endpoint VARCHAR(500),
    
    -- Metric Values
    value DECIMAL(15, 4) NOT NULL,
    unit VARCHAR(20),
    status VARCHAR(20),
    
    -- Context
    customization_id VARCHAR(255),
    error_message TEXT,
    request_id VARCHAR(255),
    user_id VARCHAR(255),
    
    -- Metadata
    additional_data JSONB DEFAULT '{}'::jsonb,
    timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- System Health Status
CREATE TABLE IF NOT EXISTS system_health (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    component_name VARCHAR(100) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL,
    response_time_ms DECIMAL(10, 2),
    error_rate DECIMAL(5, 2),
    cpu DECIMAL(5, 2),
    memory DECIMAL(5, 2),
    
    message TEXT,
    last_health_check TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for performance
CREATE INDEX idx_tenant_customizations_tenant_id ON tenant_customizations(tenant_id);
CREATE INDEX idx_tenant_customizations_customization_id ON tenant_customizations(customization_id);
CREATE INDEX idx_tenant_customizations_service ON tenant_customizations(service_name);
CREATE INDEX idx_tenant_customizations_active ON tenant_customizations(is_active);

CREATE INDEX idx_metrics_logs_tenant_id ON metrics_logs(tenant_id);
CREATE INDEX idx_metrics_logs_type ON metrics_logs(metric_type);
CREATE INDEX idx_metrics_logs_service ON metrics_logs(service_name);
CREATE INDEX idx_metrics_logs_timestamp ON metrics_logs(timestamp);
CREATE INDEX idx_metrics_logs_customization ON metrics_logs(customization_id);

CREATE INDEX idx_system_health_component ON system_health(component_name);
CREATE INDEX idx_system_health_status ON system_health(status);

-- Views for analytics
CREATE OR REPLACE VIEW v_tenant_metrics_summary AS
SELECT 
    tenant_id,
    metric_type,
    COUNT(*) as total_count,
    AVG(value) as avg_value,
    MAX(value) as max_value,
    MIN(value) as min_value,
    COUNT(CASE WHEN status = 'error' THEN 1 END) as error_count,
    DATE_TRUNC('hour', timestamp) as hour
FROM metrics_logs
WHERE timestamp > NOW() - INTERVAL '24 hours'
GROUP BY tenant_id, metric_type, DATE_TRUNC('hour', timestamp);

CREATE OR REPLACE VIEW v_customization_performance AS
SELECT 
    tc.tenant_id,
    tc.customization_id,
    tc.customization_name,
    tc.service_name,
    tc.execution_count,
    tc.average_latency_ms,
    tc.error_count,
    CASE 
        WHEN tc.execution_count > 0 THEN (tc.error_count::DECIMAL / tc.execution_count * 100)
        ELSE 0
    END as error_rate_percentage,
    tc.last_executed_at,
    tc.is_active
FROM tenant_customizations tc;

-- Insert sample system health data
INSERT INTO system_health (component_name, status, response_time_ms, error_rate, cpu, memory, message) VALUES
('gateway', 'healthy', 12.5, 0.1, 25.3, 45.2, 'All systems operational'),
('database', 'healthy', 8.2, 0.0, 18.7, 52.1, 'Connection pool optimal'),
('redis', 'healthy', 1.5, 0.0, 12.4, 38.9, 'Cache performing well'),
('opa', 'degraded', 45.3, 2.5, 35.8, 48.3, 'Elevated response times detected')
ON CONFLICT (component_name) DO UPDATE SET
    status = EXCLUDED.status,
    response_time_ms = EXCLUDED.response_time_ms,
    error_rate = EXCLUDED.error_rate,
    cpu = EXCLUDED.cpu,
    memory = EXCLUDED.memory,
    message = EXCLUDED.message,
    updated_at = CURRENT_TIMESTAMP;

-- Sample customizations
INSERT INTO tenant_customizations (
    tenant_id, customization_id, customization_name, service_name,
    extension_point, customization_type, configuration, execution_count,
    average_latency_ms, error_count, is_active, created_by
) VALUES
(
    'tenant-pro-001',
    'custom-auth-validator',
    'Custom Authentication Validator',
    'auth-service',
    'pre-auth',
    'webhook',
    '{"url": "https://tenant-pro.example.com/validate", "timeout": 5000}'::jsonb,
    15234,
    45.3,
    12,
    true,
    'system'
),
(
    'tenant-enterprise-001',
    'data-transform-pipeline',
    'Custom Data Transformation',
    'data-service',
    'post-processing',
    'script',
    '{"script": "transform.js", "memory_limit": "256MB"}'::jsonb,
    8945,
    123.7,
    5,
    true,
    'system'
),
(
    'tenant-enterprise-001',
    'audit-logger',
    'Enhanced Audit Logging',
    'audit-service',
    'post-request',
    'webhook',
    '{"url": "https://tenant-ent.example.com/audit", "async": true}'::jsonb,
    45672,
    12.4,
    8,
    true,
    'system'
);

-- Sample metrics logs (last 1 hour)
INSERT INTO metrics_logs (tenant_id, metric_type, service_name, endpoint, value, unit, status, timestamp)
SELECT 
    tenant_id,
    metric_type,
    'api-gateway',
    '/api/v1/users',
    (random() * 500)::DECIMAL(15,4),
    'ms',
    CASE WHEN random() > 0.95 THEN 'error' ELSE 'success' END,
    NOW() - (random() * INTERVAL '1 hour')
FROM (
    SELECT unnest(ARRAY['tenant-free-001', 'tenant-pro-001', 'tenant-enterprise-001']) as tenant_id,
           unnest(ARRAY['request', 'latency', 'rate_limit']) as metric_type
) t
CROSS JOIN generate_series(1, 20);
