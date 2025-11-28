-- Migration 008: Add Policy Violations Tracking
-- Purpose: Track policy violations and configuration validation errors

-- Table: policy_violations
-- Stores all policy violation events for auditing and monitoring
CREATE TABLE IF NOT EXISTS policy_violations (
    id SERIAL PRIMARY KEY,
    tenant_id VARCHAR(255) NOT NULL,
    request_id VARCHAR(255),
    violation_type VARCHAR(50) NOT NULL,
    policy_name VARCHAR(255),
    endpoint VARCHAR(500) NOT NULL,
    http_method VARCHAR(10) NOT NULL,
    violation_reason TEXT NOT NULL,
    policy_decision JSONB,
    client_ip VARCHAR(50),
    user_agent VARCHAR(500),
    request_headers JSONB,
    http_status_code INTEGER NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP
);

-- Indexes for efficient querying
CREATE INDEX idx_policy_violations_tenant ON policy_violations(tenant_id);
CREATE INDEX idx_policy_violations_type ON policy_violations(violation_type);
CREATE INDEX idx_policy_violations_endpoint ON policy_violations(endpoint);
CREATE INDEX idx_policy_violations_created_at ON policy_violations(created_at);
CREATE INDEX idx_policy_violations_request_id ON policy_violations(request_id);
CREATE INDEX idx_policy_violations_deleted_at ON policy_violations(deleted_at);

-- Composite index for common queries
CREATE INDEX idx_tenant_type_created ON policy_violations(tenant_id, violation_type, created_at DESC);

-- Update trigger for updated_at timestamp
CREATE OR REPLACE FUNCTION update_policy_violation_timestamp()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER update_policy_violation_timestamp_trigger
    BEFORE UPDATE ON policy_violations
    FOR EACH ROW
    EXECUTE FUNCTION update_policy_violation_timestamp();

-- View: Recent Policy Violations Summary
-- Provides quick access to recent violations per tenant
CREATE OR REPLACE VIEW recent_policy_violations AS
SELECT 
    tenant_id,
    violation_type,
    COUNT(*) as violation_count,
    MAX(created_at) as last_violation,
    array_agg(DISTINCT endpoint) as affected_endpoints
FROM policy_violations
WHERE created_at >= NOW() - INTERVAL '24 hours'
    AND deleted_at IS NULL
GROUP BY tenant_id, violation_type
ORDER BY violation_count DESC;

-- View: Violation Statistics by Type
-- Aggregates violations by type for monitoring
CREATE OR REPLACE VIEW violation_statistics AS
SELECT 
    violation_type,
    COUNT(*) as total_violations,
    COUNT(DISTINCT tenant_id) as affected_tenants,
    COUNT(DISTINCT endpoint) as affected_endpoints,
    AVG(http_status_code) as avg_status_code,
    MIN(created_at) as first_seen,
    MAX(created_at) as last_seen
FROM policy_violations
WHERE deleted_at IS NULL
GROUP BY violation_type
ORDER BY total_violations DESC;

-- View: Tenant Violation Dashboard
-- Comprehensive view for tenant administrators
CREATE OR REPLACE VIEW tenant_violation_dashboard AS
SELECT 
    pv.tenant_id,
    pv.violation_type,
    pv.endpoint,
    pv.http_method,
    pv.violation_reason,
    pv.http_status_code,
    pv.client_ip,
    pv.created_at,
    COUNT(*) OVER (PARTITION BY pv.tenant_id, pv.violation_type) as type_count,
    COUNT(*) OVER (PARTITION BY pv.tenant_id, pv.endpoint) as endpoint_count
FROM policy_violations pv
WHERE pv.deleted_at IS NULL
ORDER BY pv.created_at DESC;

-- Comments for documentation
COMMENT ON TABLE policy_violations IS 'Tracks all policy violation and configuration validation events';
COMMENT ON COLUMN policy_violations.violation_type IS 'Type of violation: ACCESS_DENIED, RATE_LIMIT_EXCEEDED, QUOTA_EXCEEDED, INVALID_INPUT, BREAKING_CHANGE, VERSION_MISMATCH, CUSTOM_POLICY';
COMMENT ON COLUMN policy_violations.policy_decision IS 'Full OPA policy decision output in JSON format';
COMMENT ON COLUMN policy_violations.request_headers IS 'Relevant request headers for debugging';
COMMENT ON VIEW recent_policy_violations IS 'Summary of policy violations in the last 24 hours by tenant';
COMMENT ON VIEW violation_statistics IS 'Aggregated statistics of policy violations by type';
COMMENT ON VIEW tenant_violation_dashboard IS 'Detailed violation view for tenant monitoring';
