-- Migration 019: Add policy_scope column to policy_templates
-- Purpose: Support differentiation between tenant-level and customization-level policies
-- Author: System
-- Date: 2025-12-30

BEGIN;

-- ============================================================
-- ADD policy_scope COLUMN TO policy_templates
-- ============================================================

-- Add policy_scope column if it doesn't exist
ALTER TABLE policy_templates 
ADD COLUMN IF NOT EXISTS policy_scope VARCHAR(50) DEFAULT 'TENANT';

-- Add comment for documentation
COMMENT ON COLUMN policy_templates.policy_scope IS 'Policy scope: TENANT (default policies), CUSTOMIZATION (customization-specific), or BOTH';

-- Add index for filtering by scope
CREATE INDEX IF NOT EXISTS idx_policy_templates_scope ON policy_templates(policy_scope);

-- Update existing records to have TENANT scope by default
UPDATE policy_templates 
SET policy_scope = 'TENANT' 
WHERE policy_scope IS NULL;

COMMIT;
