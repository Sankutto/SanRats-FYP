-- Migration 011: Add Policy Approval Workflow
-- Purpose: Add approval workflow and staged rollout to policy versions

-- Add approval workflow columns to policy_versions
ALTER TABLE policy_versions ADD COLUMN IF NOT EXISTS approval_status VARCHAR(20) DEFAULT 'draft';
ALTER TABLE policy_versions ADD COLUMN IF NOT EXISTS approved_by VARCHAR(255);
ALTER TABLE policy_versions ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP;
ALTER TABLE policy_versions ADD COLUMN IF NOT EXISTS rejected_by VARCHAR(255);
ALTER TABLE policy_versions ADD COLUMN IF NOT EXISTS rejected_at TIMESTAMP;
ALTER TABLE policy_versions ADD COLUMN IF NOT EXISTS rejection_reason TEXT;
ALTER TABLE policy_versions ADD COLUMN IF NOT EXISTS rollout_percentage INTEGER DEFAULT 0;

-- Add indexes for approval status queries
CREATE INDEX IF NOT EXISTS idx_policy_approval_status ON policy_versions(approval_status);
CREATE INDEX IF NOT EXISTS idx_policy_rollout ON policy_versions(rollout_percentage) WHERE is_active = true;

-- Add constraint for rollout percentage
ALTER TABLE policy_versions ADD CONSTRAINT chk_rollout_percentage 
    CHECK (rollout_percentage >= 0 AND rollout_percentage <= 100);

-- View: Policies pending approval
CREATE OR REPLACE VIEW policies_pending_approval AS
SELECT 
    id,
    name,
    version,
    author,
    changelog,
    created_at,
    EXTRACT(EPOCH FROM (CURRENT_TIMESTAMP - created_at))/3600 as hours_pending
FROM policy_versions
WHERE approval_status = 'pending'
ORDER BY created_at ASC;

-- View: Policy approval history
CREATE OR REPLACE VIEW policy_approval_history AS
SELECT 
    id,
    name,
    version,
    author,
    approval_status,
    approved_by,
    approved_at,
    rejected_by,
    rejected_at,
    rejection_reason,
    CASE 
        WHEN approval_status = 'approved' THEN EXTRACT(EPOCH FROM (approved_at - created_at))/3600
        WHEN approval_status = 'rejected' THEN EXTRACT(EPOCH FROM (rejected_at - created_at))/3600
        ELSE NULL
    END as approval_time_hours,
    created_at
FROM policy_versions
WHERE approval_status IN ('approved', 'rejected')
ORDER BY 
    CASE 
        WHEN approval_status = 'approved' THEN approved_at
        WHEN approval_status = 'rejected' THEN rejected_at
    END DESC;

-- View: Active policies with rollout status
CREATE OR REPLACE VIEW active_policy_rollout_status AS
SELECT 
    id,
    name,
    version,
    rollout_percentage,
    is_shadow,
    evaluation_count,
    decision_divergence,
    activated_at,
    EXTRACT(EPOCH FROM (CURRENT_TIMESTAMP - activated_at))/3600 as hours_active
FROM policy_versions
WHERE is_active = true
ORDER BY name, activated_at DESC;

-- Comments for documentation
COMMENT ON COLUMN policy_versions.approval_status IS 'Policy approval state: draft, pending, approved, rejected';
COMMENT ON COLUMN policy_versions.approved_by IS 'Email of admin who approved the policy';
COMMENT ON COLUMN policy_versions.approved_at IS 'Timestamp when policy was approved';
COMMENT ON COLUMN policy_versions.rejected_by IS 'Email of admin who rejected the policy';
COMMENT ON COLUMN policy_versions.rejected_at IS 'Timestamp when policy was rejected';
COMMENT ON COLUMN policy_versions.rejection_reason IS 'Explanation for policy rejection';
COMMENT ON COLUMN policy_versions.rollout_percentage IS 'Staged deployment percentage: 0 (shadow), 10, 50, 100 (full)';

COMMENT ON VIEW policies_pending_approval IS 'Shows all policies awaiting approval with time pending';
COMMENT ON VIEW policy_approval_history IS 'Historical record of all policy approvals and rejections';
COMMENT ON VIEW active_policy_rollout_status IS 'Current status of active policies including rollout progress';
