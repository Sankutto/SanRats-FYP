-- =====================================================
-- V14: Fix Users Table Schema Alignment
-- =====================================================
-- Aligns the users table with the User entity requirements
-- Adds missing columns: full_name, status, preferences
-- =====================================================

-- ============================================================================
-- 1. Add missing columns to users table
-- ============================================================================

-- Add full_name column
ALTER TABLE tabepm.users
ADD COLUMN IF NOT EXISTS full_name VARCHAR(200);

-- Add status column (entity uses 'status', DB had 'is_active')
ALTER TABLE tabepm.users
ADD COLUMN IF NOT EXISTS status VARCHAR(20) DEFAULT 'ACTIVE';

-- Add preferences column (JSONB for user preferences)
ALTER TABLE tabepm.users
ADD COLUMN IF NOT EXISTS preferences JSONB DEFAULT '{}';

-- ============================================================================
-- 2. Migrate data from is_active to status
-- ============================================================================

UPDATE tabepm.users
SET status = CASE
    WHEN is_active = true THEN 'ACTIVE'
    WHEN is_active = false THEN 'INACTIVE'
    ELSE 'ACTIVE'
END
WHERE status IS NULL OR status = 'ACTIVE';

-- ============================================================================
-- 3. Set full_name from username where null
-- ============================================================================

UPDATE tabepm.users
SET full_name = COALESCE(full_name, username);

-- ============================================================================
-- 4. Add check constraint for status
-- ============================================================================

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'chk_user_status'
    ) THEN
        ALTER TABLE tabepm.users
        ADD CONSTRAINT chk_user_status
        CHECK (status IN ('ACTIVE', 'INACTIVE', 'SUSPENDED', 'PENDING'));
    END IF;
END $$;

-- ============================================================================
-- 5. Verification
-- ============================================================================
-- SELECT id, username, full_name, status, preferences FROM tabepm.users;
