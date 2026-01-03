-- ============================================================================
-- V13: Convert supported_extension_points from TEXT[] to JSONB
-- ============================================================================
-- The Java entity expects this field as JSONB, not a PostgreSQL array.
-- This migration converts the column type and transforms existing data.

-- Step 1: Add a temporary JSONB column
ALTER TABLE tabepm.customizations
ADD COLUMN supported_extension_points_jsonb JSONB;

-- Step 2: Copy data from TEXT[] to JSONB, converting array to JSON array
UPDATE tabepm.customizations
SET supported_extension_points_jsonb = to_jsonb(supported_extension_points);

-- Step 3: Drop the old TEXT[] column
ALTER TABLE tabepm.customizations
DROP COLUMN supported_extension_points;

-- Step 4: Rename the new JSONB column to the original name
ALTER TABLE tabepm.customizations
RENAME COLUMN supported_extension_points_jsonb TO supported_extension_points;

-- Step 5: Add NOT NULL constraint
ALTER TABLE tabepm.customizations
ALTER COLUMN supported_extension_points SET NOT NULL;

-- Update comment
COMMENT ON COLUMN tabepm.customizations.supported_extension_points IS 'JSON array of extension point keys this customization supports';
