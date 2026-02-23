-- Migration: 2026-02-25 — Add NOTE training type and color column
-- Description:
--   1. Adds 'NOTE' to the training_type enum in the trainings table.
--   2. Adds a nullable `color` TEXT column for storing hex colors (e.g. '#E53935').
--      Used by NOTE-type trainings to associate a color to a calendar day entry.
--
-- How to apply:
--   Run this script in the Supabase SQL Editor (or psql) while connected to your project.
--
-- Rollback:
--   See rollback section at the bottom of this file.

-- ============================================================
-- STEP 1: Add 'NOTE' value to the training_type enum
-- ============================================================
-- PostgreSQL does not support removing enum values, but adding one is safe.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_enum
        WHERE enumlabel = 'NOTE'
          AND enumtypid = (
              SELECT oid FROM pg_type WHERE typname = 'training_type'
          )
    ) THEN
        ALTER TYPE training_type ADD VALUE 'NOTE';
    END IF;
END$$;


-- ============================================================
-- STEP 2: Add `color` column to trainings table
-- ============================================================
ALTER TABLE trainings
    ADD COLUMN IF NOT EXISTS color TEXT DEFAULT NULL;

COMMENT ON COLUMN trainings.color IS
    'Hex color string (e.g. #E53935) used by NOTE-type trainings to associate a color to a calendar day entry.';


-- ============================================================
-- STEP 3: Verify
-- ============================================================
-- Run this SELECT to confirm the migration was applied:
--
-- SELECT column_name, data_type, is_nullable
-- FROM information_schema.columns
-- WHERE table_name = 'trainings'
--   AND column_name = 'color';
--
-- SELECT enumlabel FROM pg_enum
-- WHERE enumtypid = (SELECT oid FROM pg_type WHERE typname = 'training_type')
-- ORDER BY enumsortorder;


-- ============================================================
-- ROLLBACK (if needed)
-- ============================================================
-- WARNING: PostgreSQL does not support DROP VALUE for enums.
-- To roll back NOTE enum value you must recreate the type, which
-- requires a full migration. Only roll back the column if needed:
--
-- ALTER TABLE trainings DROP COLUMN IF EXISTS color;
--
-- Removing 'NOTE' from the enum requires:
--   1. UPDATE trainings SET training_type = 'FREE' WHERE training_type = 'NOTE';
--   2. Recreate the enum without 'NOTE' and re-apply to the column.
--   (Complex — avoid unless necessary.)
