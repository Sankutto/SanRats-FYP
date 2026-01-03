-- =====================================================
-- V12: Add User Authentication Support
-- =====================================================
-- Adds password hashes and authentication fields to users table
-- Default password for all users: "password123" (BCrypt hashed)
-- =====================================================

-- ============================================================================
-- 1. Add authentication columns to users table (if not exists)
-- ============================================================================

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_schema = 'tabepm' AND table_name = 'users' AND column_name = 'password_hash'
    ) THEN
        ALTER TABLE tabepm.users ADD COLUMN password_hash VARCHAR(255);
    END IF;
    
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_schema = 'tabepm' AND table_name = 'users' AND column_name = 'last_login'
    ) THEN
        ALTER TABLE tabepm.users ADD COLUMN last_login TIMESTAMP;
    END IF;
    
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_schema = 'tabepm' AND table_name = 'users' AND column_name = 'failed_login_attempts'
    ) THEN
        ALTER TABLE tabepm.users ADD COLUMN failed_login_attempts INTEGER DEFAULT 0;
    END IF;
    
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_schema = 'tabepm' AND table_name = 'users' AND column_name = 'account_locked'
    ) THEN
        ALTER TABLE tabepm.users ADD COLUMN account_locked BOOLEAN DEFAULT FALSE;
    END IF;
    
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_schema = 'tabepm' AND table_name = 'users' AND column_name = 'lock_expires_at'
    ) THEN
        ALTER TABLE tabepm.users ADD COLUMN lock_expires_at TIMESTAMP;
    END IF;
END $$;

-- ============================================================================
-- 2. Set default password for all existing users
-- ============================================================================
-- Password: "password123" - BCrypt hash with strength 10
-- IMPORTANT: Force password change in production!

UPDATE tabepm.users 
SET password_hash = '$2a$12$eRZbWpaFZgeVr6uro3AKYuEHvLUY0YywHPS7xnZs0UXqc1cyiSlbu'
WHERE password_hash IS NULL;

-- ============================================================================
-- 3. Create refresh_tokens table
-- ============================================================================

CREATE TABLE IF NOT EXISTS tabepm.refresh_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id INTEGER NOT NULL REFERENCES tabepm.users(id) ON DELETE CASCADE,
    token_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    revoked BOOLEAN DEFAULT FALSE,
    revoked_at TIMESTAMP,
    device_info VARCHAR(255),
    ip_address VARCHAR(50)
);

CREATE INDEX IF NOT EXISTS idx_refresh_tokens_user_id ON tabepm.refresh_tokens(user_id);
CREATE INDEX IF NOT EXISTS idx_refresh_tokens_token_hash ON tabepm.refresh_tokens(token_hash);

-- ============================================================================
-- 4. Verification
-- ============================================================================
-- SELECT username, email, role, 
--        CASE WHEN password_hash IS NOT NULL THEN 'SET' ELSE 'NOT SET' END as password_status
-- FROM tabepm.users;
