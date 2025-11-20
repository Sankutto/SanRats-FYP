-- Migration: 004_create_policy_versions
-- Description: Create policy_versions table for versioned OPA policies
-- Date: 2025-11-20

-- Create policy_versions table
CREATE TABLE IF NOT EXISTS policy_versions (
    id VARCHAR(255) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    version VARCHAR(50) NOT NULL,
    rego_content TEXT NOT NULL,
    author VARCHAR(255) NOT NULL,
    changelog TEXT,
    is_active BOOLEAN NOT NULL DEFAULT FALSE,
    is_shadow BOOLEAN NOT NULL DEFAULT FALSE,
    evaluation_count BIGINT NOT NULL DEFAULT 0,
    decision_divergence DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    activated_at TIMESTAMP,
    deactivated_at TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_policy_name_version UNIQUE (name, version)
);

-- Create indexes for efficient lookups
CREATE INDEX IF NOT EXISTS idx_policy_version_name ON policy_versions(name, version);
CREATE INDEX IF NOT EXISTS idx_policy_is_active ON policy_versions(is_active);
CREATE INDEX IF NOT EXISTS idx_policy_is_shadow ON policy_versions(is_shadow);
CREATE INDEX IF NOT EXISTS idx_policy_name_active ON policy_versions(name) WHERE is_active = TRUE;

-- Create partial index for active policies (only one active per name)
CREATE UNIQUE INDEX IF NOT EXISTS idx_policy_unique_active 
ON policy_versions(name) 
WHERE is_active = TRUE;

-- Add check constraint for decision divergence
ALTER TABLE policy_versions 
ADD CONSTRAINT chk_decision_divergence 
CHECK (decision_divergence >= 0.0 AND decision_divergence <= 100.0);

-- Add check constraint: cannot be both active and shadow
ALTER TABLE policy_versions 
ADD CONSTRAINT chk_not_active_and_shadow 
CHECK (NOT (is_active = TRUE AND is_shadow = TRUE));

-- Add comments for documentation
COMMENT ON TABLE policy_versions IS 'Stores versioned OPA policies with shadow mode support';
COMMENT ON COLUMN policy_versions.id IS 'UUID primary key';
COMMENT ON COLUMN policy_versions.name IS 'Policy name (e.g., tenant_route)';
COMMENT ON COLUMN policy_versions.version IS 'Semantic version (e.g., v3.0.0)';
COMMENT ON COLUMN policy_versions.rego_content IS 'Full Rego policy code';
COMMENT ON COLUMN policy_versions.author IS 'User or system that created the policy';
COMMENT ON COLUMN policy_versions.changelog IS 'Description of changes from previous version';
COMMENT ON COLUMN policy_versions.is_active IS 'Whether this is the currently active policy (only one per name)';
COMMENT ON COLUMN policy_versions.is_shadow IS 'Whether this policy is in shadow mode (testing alongside active)';
COMMENT ON COLUMN policy_versions.evaluation_count IS 'Number of times this policy has been evaluated';
COMMENT ON COLUMN policy_versions.decision_divergence IS 'Percentage divergence from active policy (shadow mode metric)';
COMMENT ON COLUMN policy_versions.activated_at IS 'Timestamp when policy was activated';
COMMENT ON COLUMN policy_versions.deactivated_at IS 'Timestamp when policy was deactivated';
