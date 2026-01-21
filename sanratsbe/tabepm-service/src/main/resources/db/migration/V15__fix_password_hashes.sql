-- =====================================================
-- V15: Fix Password Hashes
-- =====================================================
-- The previous migration V4 contained an incorrect BCrypt hash.
-- This migration updates all user passwords to the correct hash
-- for 'password123' using BCrypt strength 10.
-- =====================================================

-- Update all users with the correct BCrypt hash for 'password123'
-- The old hash was a placeholder that didn't match any password
UPDATE tabepm.users
SET password_hash = '$2a$10$XfTV8jyLgCwp4D3veJpKLu4V1WBxdmN74hXg1E3hvueWoTfWb734G'
WHERE password_hash = '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZRGdjGj/n3.NY8iLRHLrJ.xrIm0Mu';

-- =====================================================
-- VERIFICATION
-- =====================================================
-- Run this to verify password hashes were updated:
-- SELECT username, LEFT(password_hash, 30) as hash_prefix FROM tabepm.users;

-- =====================================================
-- TEST CREDENTIALS (for development only)
-- =====================================================
-- All users have password: password123
-- BCrypt hash generated with strength 10 (matches SecurityConfig.java)
