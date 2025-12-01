-- ============================================================================
-- SEED USERS
-- ============================================================================
-- This migration seeds the test users for the POC.
-- Passwords are hashed using BCrypt (the actual hash for 'password123')
-- 
-- In production, use proper password generation and secure storage.
-- ============================================================================

-- ============================================================================
-- SUPER ADMIN (Platform Administrator)
-- ============================================================================
-- Has access to all tenants and all operations

INSERT INTO tabepm.users (
    username,
    email,
    password_hash,
    tenant_id,
    role,
    is_active
) VALUES (
    'superadmin',
    'admin@sanrats.com',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZRGdjGj/n3.NY8iLRHLrJ.xrIm0Mu', -- password123
    NULL,  -- Super admin is not tied to any tenant
    'SUPER_ADMIN',
    true
);

-- ============================================================================
-- TENANT 001 (TechCorp) USERS
-- ============================================================================

-- TechCorp Admin
INSERT INTO tabepm.users (
    username,
    email,
    password_hash,
    tenant_id,
    role,
    is_active
) VALUES (
    'techcorp_admin',
    'admin@techcorp.com',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZRGdjGj/n3.NY8iLRHLrJ.xrIm0Mu', -- password123
    'tenant_001',
    'TENANT_ADMIN',
    true
);

-- TechCorp Regular User
INSERT INTO tabepm.users (
    username,
    email,
    password_hash,
    tenant_id,
    role,
    is_active
) VALUES (
    'techcorp_user',
    'user@techcorp.com',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZRGdjGj/n3.NY8iLRHLrJ.xrIm0Mu', -- password123
    'tenant_001',
    'USER',
    true
);

-- ============================================================================
-- TENANT 002 (HealthCare Inc) USERS
-- ============================================================================

-- HealthCare Admin
INSERT INTO tabepm.users (
    username,
    email,
    password_hash,
    tenant_id,
    role,
    is_active
) VALUES (
    'healthcare_admin',
    'admin@healthcare.com',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZRGdjGj/n3.NY8iLRHLrJ.xrIm0Mu', -- password123
    'tenant_002',
    'TENANT_ADMIN',
    true
);

-- HealthCare Regular User
INSERT INTO tabepm.users (
    username,
    email,
    password_hash,
    tenant_id,
    role,
    is_active
) VALUES (
    'healthcare_user',
    'user@healthcare.com',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZRGdjGj/n3.NY8iLRHLrJ.xrIm0Mu', -- password123
    'tenant_002',
    'USER',
    true
);

-- ============================================================================
-- TENANT 003 (ManufacturingCo) USERS
-- ============================================================================

-- ManufacturingCo Admin
INSERT INTO tabepm.users (
    username,
    email,
    password_hash,
    tenant_id,
    role,
    is_active
) VALUES (
    'manufacturing_admin',
    'admin@manufacturing.com',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZRGdjGj/n3.NY8iLRHLrJ.xrIm0Mu', -- password123
    'tenant_003',
    'TENANT_ADMIN',
    true
);

-- ManufacturingCo Regular User
INSERT INTO tabepm.users (
    username,
    email,
    password_hash,
    tenant_id,
    role,
    is_active
) VALUES (
    'manufacturing_user',
    'user@manufacturing.com',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZRGdjGj/n3.NY8iLRHLrJ.xrIm0Mu', -- password123
    'tenant_003',
    'USER',
    true
);

-- ============================================================================
-- VERIFICATION
-- ============================================================================
-- Run this to verify users were created:
-- SELECT username, email, tenant_id, role, is_active FROM tabepm.users;

-- ============================================================================
-- TEST CREDENTIALS (for development only)
-- ============================================================================
-- All users have password: password123
-- 
-- | Username            | Role         | Tenant      |
-- |---------------------|--------------|-------------|
-- | superadmin          | SUPER_ADMIN  | (none)      |
-- | techcorp_admin      | TENANT_ADMIN | tenant_001  |
-- | techcorp_user       | USER         | tenant_001  |
-- | healthcare_admin    | TENANT_ADMIN | tenant_002  |
-- | healthcare_user     | USER         | tenant_002  |
-- | manufacturing_admin | TENANT_ADMIN | tenant_003  |
-- | manufacturing_user  | USER         | tenant_003  |
