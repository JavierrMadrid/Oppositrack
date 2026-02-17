-- Migration: Remove target_value from template_exercises
-- Date: 2026-02-17
-- Description: Remove the target_value field from template exercises as it's not needed
--              The target value is defined per training instance, not in the template

-- ============================================================================
-- 1. REMOVE TARGET_VALUE COLUMN FROM TEMPLATE_EXERCISES
-- ============================================================================

-- Drop the column if it exists
ALTER TABLE template_exercises
DROP COLUMN IF EXISTS target_value;

-- ============================================================================
-- 2. FIX TAGS COLUMN TO ALLOW NULL AND DEFAULT TO EMPTY ARRAY
-- ============================================================================

-- Update the tags column to handle NULL values properly
-- Set NULL tags to empty array
UPDATE training_templates
SET tags = '{}'
WHERE tags IS NULL;

-- Alter the column to have a default value
ALTER TABLE training_templates
ALTER COLUMN tags SET DEFAULT '{}';

-- ============================================================================
-- VERIFICATION QUERIES
-- ============================================================================

-- Verify template_exercises structure
SELECT column_name, data_type, is_nullable, column_default
FROM information_schema.columns
WHERE table_name = 'template_exercises'
ORDER BY ordinal_position;

-- Verify training_templates structure
SELECT column_name, data_type, is_nullable, column_default
FROM information_schema.columns
WHERE table_name = 'training_templates'
ORDER BY ordinal_position;

-- Check for any templates with NULL tags (should be 0 after migration)
SELECT COUNT(*) as templates_with_null_tags
FROM training_templates
WHERE tags IS NULL;

