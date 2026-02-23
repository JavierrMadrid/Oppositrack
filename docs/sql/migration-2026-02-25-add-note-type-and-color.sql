-- Migration: 2026-02-25 — Add NOTE training type and color column
-- Description:
--   1. Drops the existing training_type CHECK constraints.
--   2. Adds NOTE to the new training_type CHECK constraint.
--   3. Adds a nullable `color` TEXT column for storing hex colors (e.g. '#E53935').
--      Used by NOTE-type trainings to associate a color to a calendar day entry.
--   4. Updates the consistency CHECK to allow NOTE (no special FK requirements).
--
-- How to apply:
--   Run this script in the Supabase SQL Editor (or psql) while connected to your project.
--
-- Pattern: follows migration-2026-02-17-add-trainer-assigned-type.sql

-- ============================================================================
-- 1. DROP OLD CONSTRAINTS
-- ============================================================================

ALTER TABLE trainings
DROP CONSTRAINT IF EXISTS check_training_type_consistency;

ALTER TABLE trainings
DROP CONSTRAINT IF EXISTS trainings_training_type_check;

-- ============================================================================
-- 2. ADD NEW training_type CHECK CONSTRAINT (includes NOTE)
-- ============================================================================

ALTER TABLE trainings
ADD CONSTRAINT trainings_training_type_check
CHECK (training_type IN ('FREE', 'TEST_SIMULATION', 'TRAINER_ASSIGNED', 'NOTE'));

-- ============================================================================
-- 3. ADD NEW CONSISTENCY CHECK (NOTE has no FK requirements)
-- ============================================================================

ALTER TABLE trainings
ADD CONSTRAINT check_training_type_consistency CHECK (
    (training_type = 'FREE') OR
    (training_type = 'TEST_SIMULATION' AND physical_test_id IS NOT NULL) OR
    (training_type = 'TRAINER_ASSIGNED' AND trainer_id IS NOT NULL) OR
    (training_type = 'NOTE')
);

-- ============================================================================
-- 4. ADD color COLUMN
-- ============================================================================

ALTER TABLE trainings
    ADD COLUMN IF NOT EXISTS color TEXT DEFAULT NULL;

COMMENT ON COLUMN trainings.color IS
    'Hex color string (e.g. #E53935). Used by NOTE-type trainings to associate a color to a calendar day entry.';

COMMENT ON COLUMN trainings.training_type IS
    'FREE: entrenamiento personalizado. TEST_SIMULATION: simulación de prueba física. TRAINER_ASSIGNED: asignado por entrenador desde plantilla. NOTE: nota de texto con color.';

-- ============================================================================
-- VERIFICATION
-- ============================================================================

-- Verify the constraints
SELECT conname, pg_get_constraintdef(oid)
FROM pg_constraint
WHERE conrelid = 'trainings'::regclass
  AND (conname LIKE '%training_type%' OR conname LIKE '%check_training%');

-- Verify the color column was added
SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_name = 'trainings'
  AND column_name IN ('training_type', 'color')
ORDER BY ordinal_position;

-- ============================================================================
-- ROLLBACK (if needed)
-- ============================================================================
-- 1. Remove color column:
--    ALTER TABLE trainings DROP COLUMN IF EXISTS color;
--
-- 2. Revert constraints to pre-migration state:
--    ALTER TABLE trainings DROP CONSTRAINT IF EXISTS check_training_type_consistency;
--    ALTER TABLE trainings DROP CONSTRAINT IF EXISTS trainings_training_type_check;
--    ALTER TABLE trainings
--        ADD CONSTRAINT trainings_training_type_check
--        CHECK (training_type IN ('FREE', 'TEST_SIMULATION', 'TRAINER_ASSIGNED'));
--    ALTER TABLE trainings
--        ADD CONSTRAINT check_training_type_consistency CHECK (
--            (training_type = 'FREE') OR
--            (training_type = 'TEST_SIMULATION' AND physical_test_id IS NOT NULL) OR
--            (training_type = 'TRAINER_ASSIGNED' AND trainer_id IS NOT NULL)
--        );
--    -- First remove any NOTE rows:
--    -- UPDATE trainings SET training_type = 'FREE' WHERE training_type = 'NOTE';
