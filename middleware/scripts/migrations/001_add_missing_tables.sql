-- Add missing tables for policy versions, violations, and bindings
-- Run: docker compose exec postgres psql -U postgres -d sanratsdb -f /path/to/this/file

BEGIN;

-- ============================================================================
-- POLICY VERSIONS TABLE
-- For versioned OPA policies with approval workflow
-- ============================================================================
CREATE TABLE IF NOT EXISTS policy_versions (
    id VARCHAR(255) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    version VARCHAR(255) NOT NULL,
    rego_content TEXT NOT NULL,
    author VARCHAR(255) NOT NULL,
    changelog TEXT,
    approval_status VARCHAR(20) DEFAULT 'draft',
    approved_by VARCHAR(255),
    approved_at TIMESTAMP,
    rejected_by VARCHAR(255),
    rejected_at TIMESTAMP,
    rejection_reason TEXT,
    is_active BOOLEAN DEFAULT false,
    is_shadow BOOLEAN DEFAULT false,
    rollout_percentage INTEGER DEFAULT 0,
    evaluation_count BIGINT DEFAULT 0,
    decision_divergence DOUBLE PRECISION DEFAULT 0,
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    activated_at TIMESTAMP,
    deactivated_at TIMESTAMP,
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX IF NOT EXISTS idx_policy_version_name ON policy_versions(name, version);
CREATE INDEX IF NOT EXISTS idx_policy_version_approval_status ON policy_versions(approval_status);
CREATE INDEX IF NOT EXISTS idx_policy_version_is_active ON policy_versions(is_active);

-- ============================================================================
-- POLICY VIOLATIONS TABLE (if not exists)
-- For tracking policy violations
-- ============================================================================
CREATE TABLE IF NOT EXISTS policy_violations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    policy_name VARCHAR(255) NOT NULL,
    endpoint VARCHAR(500) NOT NULL,
    method VARCHAR(10) NOT NULL,
    user_id VARCHAR(255),
    violation_reason TEXT,
    request_payload JSONB,
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX IF NOT EXISTS idx_policy_violations_tenant_id ON policy_violations(tenant_id);
CREATE INDEX IF NOT EXISTS idx_policy_violations_policy_name ON policy_violations(policy_name);

-- ============================================================================
-- POLICY BINDINGS TABLE (if not exists)
-- For binding policies to endpoints
-- ============================================================================
CREATE TABLE IF NOT EXISTS policy_bindings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    endpoint_pattern VARCHAR(500) NOT NULL,
    method VARCHAR(10) NOT NULL,
    policy_name VARCHAR(255) NOT NULL,
    enabled BOOLEAN DEFAULT true,
    priority INTEGER DEFAULT 100,
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX IF NOT EXISTS idx_policy_bindings_endpoint ON policy_bindings(endpoint_pattern);
CREATE INDEX IF NOT EXISTS idx_policy_bindings_policy_name ON policy_bindings(policy_name);

COMMIT;
