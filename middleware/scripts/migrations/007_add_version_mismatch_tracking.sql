-- Migration 007: Add Version Mismatch Tracking Tables
-- Purpose: Track runtime version mismatches when customizations call wrong API versions

-- Table: customization_version_bindings
-- Stores which API version each customization expects to use
CREATE TABLE IF NOT EXISTS customization_version_bindings (
    id SERIAL PRIMARY KEY,
    tenant_id VARCHAR(255) NOT NULL,
    customization_id VARCHAR(255) NOT NULL,
    expected_version VARCHAR(50) NOT NULL,
    binding_source VARCHAR(50) NOT NULL, -- 'declaration', 'inference', 'manual'
    confidence DECIMAL(5,2) DEFAULT 1.0, -- 0.0-1.0 for inferred bindings
    is_active BOOLEAN DEFAULT TRUE, -- Whether customization is active
    expires_at TIMESTAMP, -- Optional expiration date
    last_verified TIMESTAMP,
    verification_data JSONB, -- Store evidence of version usage
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP,
    UNIQUE(tenant_id, customization_id)
);

-- Indexes for fast lookups
CREATE INDEX idx_tenant_customization ON customization_version_bindings(tenant_id, customization_id);
CREATE INDEX idx_tenant_expected_version ON customization_version_bindings(tenant_id, expected_version);
CREATE INDEX idx_binding_source ON customization_version_bindings(binding_source);
CREATE INDEX idx_is_active ON customization_version_bindings(is_active);
CREATE INDEX idx_expires_at ON customization_version_bindings(expires_at);
CREATE INDEX idx_deleted_at_bindings ON customization_version_bindings(deleted_at);

-- Table: version_mismatches
-- Tracks occurrences of runtime version mismatches
CREATE TABLE IF NOT EXISTS version_mismatches (
    id SERIAL PRIMARY KEY,
    tenant_id VARCHAR(255) NOT NULL,
    customization_id VARCHAR(255) NOT NULL,
    expected_version VARCHAR(50) NOT NULL,
    requested_version VARCHAR(50) NOT NULL,
    endpoint VARCHAR(500) NOT NULL,
    http_method VARCHAR(10) NOT NULL,
    first_occurrence TIMESTAMP NOT NULL,
    last_occurrence TIMESTAMP NOT NULL,
    occurrence_count BIGINT DEFAULT 1,
    severity VARCHAR(20) DEFAULT 'MEDIUM', -- CRITICAL, HIGH, MEDIUM, LOW
    impact_assessment JSONB,
    resolution_status VARCHAR(50) DEFAULT 'UNRESOLVED', -- UNRESOLVED, ACKNOWLEDGED, RESOLVED, IGNORED
    resolution_notes TEXT,
    resolved_at TIMESTAMP,
    resolved_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP,
    UNIQUE(tenant_id, customization_id, expected_version, requested_version, endpoint, http_method)
);

-- Indexes for efficient querying
CREATE INDEX idx_tenant_mismatch ON version_mismatches(tenant_id, customization_id);
CREATE INDEX idx_version_pair ON version_mismatches(expected_version, requested_version);
CREATE INDEX idx_resolution_status ON version_mismatches(resolution_status);
CREATE INDEX idx_severity ON version_mismatches(severity);
CREATE INDEX idx_last_occurrence ON version_mismatches(last_occurrence);
CREATE INDEX idx_deleted_at_mismatches ON version_mismatches(deleted_at);

-- Composite index for dashboard queries
CREATE INDEX idx_tenant_status_severity ON version_mismatches(tenant_id, resolution_status, severity);

-- Update trigger for updated_at timestamp
CREATE OR REPLACE FUNCTION update_version_mismatch_timestamp()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER update_version_mismatch_timestamp_trigger
    BEFORE UPDATE ON version_mismatches
    FOR EACH ROW
    EXECUTE FUNCTION update_version_mismatch_timestamp();

CREATE TRIGGER update_customization_binding_timestamp_trigger
    BEFORE UPDATE ON customization_version_bindings
    FOR EACH ROW
    EXECUTE FUNCTION update_version_mismatch_timestamp();

-- View: Active Mismatches Summary
-- Provides quick access to unresolved version mismatches
CREATE OR REPLACE VIEW active_mismatches_summary AS
SELECT 
    tenant_id,
    customization_id,
    expected_version,
    requested_version,
    COUNT(*) as unique_endpoints,
    SUM(occurrence_count) as total_occurrences,
    MAX(severity) as max_severity,
    MIN(first_occurrence) as first_seen,
    MAX(last_occurrence) as last_seen
FROM version_mismatches
WHERE resolution_status IN ('UNRESOLVED', 'ACKNOWLEDGED')
    AND deleted_at IS NULL
GROUP BY tenant_id, customization_id, expected_version, requested_version;

-- View: Tenant Mismatch Dashboard
-- Comprehensive view for tenant administrators
CREATE OR REPLACE VIEW tenant_mismatch_dashboard AS
SELECT 
    vm.tenant_id,
    vm.customization_id,
    cvb.binding_source,
    vm.expected_version,
    vm.requested_version,
    vm.endpoint,
    vm.http_method,
    vm.occurrence_count,
    vm.severity,
    vm.resolution_status,
    vm.first_occurrence,
    vm.last_occurrence,
    EXTRACT(EPOCH FROM (vm.last_occurrence - vm.first_occurrence)) / 3600 as duration_hours,
    vm.impact_assessment
FROM version_mismatches vm
LEFT JOIN customization_version_bindings cvb 
    ON vm.tenant_id = cvb.tenant_id 
    AND vm.customization_id = cvb.customization_id
WHERE vm.deleted_at IS NULL;

-- Insert sample customization bindings for testing
INSERT INTO customization_version_bindings (tenant_id, customization_id, expected_version, binding_source, confidence, last_verified) VALUES
('tenant-001', 'custom-auth-hook', 'v1', 'declaration', 1.0, CURRENT_TIMESTAMP),
('tenant-001', 'custom-validator', 'v1', 'declaration', 1.0, CURRENT_TIMESTAMP),
('tenant-002', 'legacy-integration', 'v1', 'inference', 0.9, CURRENT_TIMESTAMP),
('tenant-003', 'advanced-workflow', 'v2', 'declaration', 1.0, CURRENT_TIMESTAMP)
ON CONFLICT (tenant_id, customization_id) DO NOTHING;

-- Comments for documentation
COMMENT ON TABLE customization_version_bindings IS 'Tracks which API version each tenant customization expects to use';
COMMENT ON TABLE version_mismatches IS 'Records runtime version mismatches when customizations call incompatible API versions';
COMMENT ON COLUMN customization_version_bindings.binding_source IS 'How the binding was determined: declaration (explicit), inference (from usage), manual (admin set)';
COMMENT ON COLUMN customization_version_bindings.confidence IS 'Confidence level for inferred bindings (0.0-1.0)';
COMMENT ON COLUMN version_mismatches.occurrence_count IS 'Number of times this specific mismatch has occurred';
COMMENT ON COLUMN version_mismatches.severity IS 'Impact severity: CRITICAL (breaking), HIGH (data loss risk), MEDIUM (degraded), LOW (cosmetic)';
COMMENT ON VIEW active_mismatches_summary IS 'Summary of currently unresolved version mismatches grouped by tenant and customization';
COMMENT ON VIEW tenant_mismatch_dashboard IS 'Comprehensive dashboard view for monitoring version mismatches';
