-- Migration 010: Add Admin Audit Logs
-- Purpose: Track all administrative actions for security and compliance

-- Table: audit_logs
-- Stores all admin actions with full context for security auditing
CREATE TABLE IF NOT EXISTS audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL,
    action VARCHAR(50) NOT NULL,
    resource VARCHAR(500) NOT NULL,
    ip_address VARCHAR(50),
    user_agent VARCHAR(500),
    request_body TEXT,
    response_code INTEGER NOT NULL,
    duration BIGINT NOT NULL,
    success BOOLEAN DEFAULT false,
    timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for efficient querying
CREATE INDEX idx_audit_user ON audit_logs(user_id);
CREATE INDEX idx_audit_action ON audit_logs(action);
CREATE INDEX idx_audit_success ON audit_logs(success);
CREATE INDEX idx_audit_timestamp ON audit_logs(timestamp DESC);
CREATE INDEX idx_audit_user_timestamp ON audit_logs(user_id, timestamp DESC);
CREATE INDEX idx_audit_resource ON audit_logs(resource);

-- View: Recent admin actions (last 24 hours)
CREATE OR REPLACE VIEW recent_admin_actions AS
SELECT 
    user_id,
    email,
    role,
    action,
    resource,
    response_code,
    success,
    timestamp,
    duration
FROM audit_logs
WHERE timestamp >= CURRENT_TIMESTAMP - INTERVAL '24 hours'
ORDER BY timestamp DESC;

-- View: Failed admin actions (potential security issues)
CREATE OR REPLACE VIEW failed_admin_actions AS
SELECT 
    user_id,
    email,
    role,
    action,
    resource,
    ip_address,
    response_code,
    timestamp,
    COUNT(*) OVER (PARTITION BY user_id, DATE(timestamp)) as daily_failures
FROM audit_logs
WHERE success = false
ORDER BY timestamp DESC;

-- View: Admin activity summary by user
CREATE OR REPLACE VIEW admin_activity_summary AS
SELECT 
    user_id,
    email,
    role,
    COUNT(*) as total_actions,
    COUNT(CASE WHEN success = true THEN 1 END) as successful_actions,
    COUNT(CASE WHEN success = false THEN 1 END) as failed_actions,
    AVG(duration) as avg_duration_ns,
    MIN(timestamp) as first_action,
    MAX(timestamp) as last_action
FROM audit_logs
GROUP BY user_id, email, role
ORDER BY total_actions DESC;

-- Comments for documentation
COMMENT ON TABLE audit_logs IS 'Comprehensive audit trail of all administrative actions for security and compliance';
COMMENT ON COLUMN audit_logs.user_id IS 'Unique identifier of the admin user who performed the action';
COMMENT ON COLUMN audit_logs.action IS 'HTTP method: GET, POST, PUT, DELETE, PATCH';
COMMENT ON COLUMN audit_logs.resource IS 'Full URL path of the resource accessed';
COMMENT ON COLUMN audit_logs.request_body IS 'Request payload for POST/PUT/DELETE operations (sensitive)';
COMMENT ON COLUMN audit_logs.duration IS 'Request processing duration in nanoseconds';
COMMENT ON COLUMN audit_logs.success IS 'Whether the action completed successfully (status < 400)';

COMMENT ON VIEW recent_admin_actions IS 'Shows all admin actions in the last 24 hours for quick monitoring';
COMMENT ON VIEW failed_admin_actions IS 'Highlights failed admin actions with daily failure count for security monitoring';
COMMENT ON VIEW admin_activity_summary IS 'Aggregated statistics of admin user activity';
