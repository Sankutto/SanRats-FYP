-- Migration: Add policy approval workflow and rollout columns
-- Created: 2026-01-03
-- Description: Adds missing columns for policy approval workflow and gradual rollout features

-- Add approval workflow columns
ALTER TABLE policy_versions 
ADD COLUMN IF NOT EXISTS approval_status VARCHAR(20) DEFAULT 'draft',
ADD COLUMN IF NOT EXISTS approved_by VARCHAR(255),
ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP,
ADD COLUMN IF NOT EXISTS rejected_by VARCHAR(255),
ADD COLUMN IF NOT EXISTS rejected_at TIMESTAMP,
ADD COLUMN IF NOT EXISTS rejection_reason TEXT,
ADD COLUMN IF NOT EXISTS rollout_percentage INTEGER DEFAULT 0;

-- Add index for approval status queries
CREATE INDEX IF NOT EXISTS idx_policy_approval_status ON policy_versions(approval_status);

-- Add constraint for rollout percentage
ALTER TABLE policy_versions
DROP CONSTRAINT IF EXISTS chk_rollout_percentage;

ALTER TABLE policy_versions
ADD CONSTRAINT chk_rollout_percentage CHECK (rollout_percentage >= 0 AND rollout_percentage <= 100);

-- Update existing policies to have draft status
UPDATE policy_versions 
SET approval_status = 'draft'
WHERE approval_status IS NULL;

-- Add comments
COMMENT ON COLUMN policy_versions.approval_status IS 'Approval workflow status: draft, pending, approved, rejected';
COMMENT ON COLUMN policy_versions.approved_by IS 'Email of the admin who approved the policy';
COMMENT ON COLUMN policy_versions.approved_at IS 'Timestamp when the policy was approved';
COMMENT ON COLUMN policy_versions.rejected_by IS 'Email of the admin who rejected the policy';
COMMENT ON COLUMN policy_versions.rejected_at IS 'Timestamp when the policy was rejected';
COMMENT ON COLUMN policy_versions.rejection_reason IS 'Reason for policy rejection';
COMMENT ON COLUMN policy_versions.rollout_percentage IS 'Gradual rollout percentage (0-100): 0=shadow only, 100=full production';
