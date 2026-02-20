-- ============================================================================
-- MIGRATION: Decouple Training Exercises from Physical Tests
-- Date: 2026-02-20
-- Description:
--   - Removes the dependency between training/template exercises and physical_tests
--   - Adds exercise_name as a free text field
--   - Makes physical_test_id nullable (only used for TEST_SIMULATION trainings)
-- ============================================================================

BEGIN;

-- ============================================================================
-- 1. ADD NEW COLUMNS
-- ============================================================================

-- Add exercise_name to training_exercises
ALTER TABLE training_exercises
    ADD COLUMN IF NOT EXISTS exercise_name TEXT;

-- Add exercise_name to template_exercises
ALTER TABLE template_exercises
    ADD COLUMN IF NOT EXISTS exercise_name TEXT;

-- ============================================================================
-- 2. MIGRATE EXISTING DATA
-- ============================================================================

-- For training_exercises: Copy physical test names to exercise_name
UPDATE training_exercises te
SET exercise_name = COALESCE(
    (SELECT pt.name FROM physical_tests pt WHERE pt.id = te.physical_test_id),
    'Ejercicio'
)
WHERE exercise_name IS NULL;

-- For template_exercises: Copy physical test names to exercise_name
UPDATE template_exercises te
SET exercise_name = COALESCE(
    (SELECT pt.name FROM physical_tests pt WHERE pt.id = te.physical_test_id),
    'Ejercicio'
)
WHERE exercise_name IS NULL;

-- ============================================================================
-- 3. MAKE PHYSICAL_TEST_ID NULLABLE
-- ============================================================================

-- For training_exercises: Make physical_test_id nullable
ALTER TABLE training_exercises
    ALTER COLUMN physical_test_id DROP NOT NULL;

-- For template_exercises: Drop the foreign key constraint and make nullable
ALTER TABLE template_exercises
    DROP CONSTRAINT IF EXISTS template_exercises_physical_test_id_fkey;

ALTER TABLE template_exercises
    ALTER COLUMN physical_test_id DROP NOT NULL;

-- ============================================================================
-- 4. SET CONSTRAINTS ON NEW COLUMNS
-- ============================================================================

-- Make exercise_name NOT NULL (required field)
ALTER TABLE training_exercises
    ALTER COLUMN exercise_name SET NOT NULL;

ALTER TABLE template_exercises
    ALTER COLUMN exercise_name SET NOT NULL;

-- ============================================================================
-- 5. ADD COMMENTS
-- ============================================================================

COMMENT ON COLUMN training_exercises.exercise_name IS
    'Free text exercise name. For TRAINER_ASSIGNED trainings, this is a custom name (e.g., "Press banca"). For TEST_SIMULATION, this can be derived from physical_tests.';

COMMENT ON COLUMN training_exercises.physical_test_id IS
    'Optional reference to physical_tests. NULL for TRAINER_ASSIGNED exercises (custom exercises). Set for TEST_SIMULATION exercises (opposition tests).';

COMMENT ON COLUMN template_exercises.exercise_name IS
    'Free text exercise name for template exercises. Not linked to opposition tests.';

COMMENT ON COLUMN template_exercises.physical_test_id IS
    'Deprecated field, kept for backwards compatibility. Should be NULL for new templates.';

-- ============================================================================
-- 6. CLEAN UP TRAINER_ASSIGNED EXERCISES
-- ============================================================================

-- For TRAINER_ASSIGNED trainings, set physical_test_id to NULL
-- (these exercises should not reference physical_tests)
UPDATE training_exercises te
SET physical_test_id = NULL
WHERE te.training_id IN (
    SELECT t.id
    FROM trainings t
    WHERE t.training_type = 'TRAINER_ASSIGNED'
);

-- ============================================================================
-- VERIFICATION QUERIES
-- ============================================================================

-- Check training_exercises structure
SELECT
    column_name,
    data_type,
    is_nullable,
    column_default
FROM information_schema.columns
WHERE table_name = 'training_exercises'
    AND column_name IN ('exercise_name', 'physical_test_id')
ORDER BY ordinal_position;

-- Check template_exercises structure
SELECT
    column_name,
    data_type,
    is_nullable,
    column_default
FROM information_schema.columns
WHERE table_name = 'template_exercises'
    AND column_name IN ('exercise_name', 'physical_test_id')
ORDER BY ordinal_position;

-- Verify data migration
SELECT
    COUNT(*) as total_exercises,
    COUNT(exercise_name) as with_exercise_name,
    COUNT(physical_test_id) as with_physical_test_id
FROM training_exercises;

SELECT
    COUNT(*) as total_exercises,
    COUNT(exercise_name) as with_exercise_name,
    COUNT(physical_test_id) as with_physical_test_id
FROM template_exercises;

-- Check TRAINER_ASSIGNED trainings (should have NULL physical_test_id)
SELECT
    t.id,
    t.title,
    t.training_type,
    te.exercise_name,
    te.physical_test_id
FROM trainings t
JOIN training_exercises te ON t.id = te.training_id
WHERE t.training_type = 'TRAINER_ASSIGNED'
LIMIT 5;

COMMIT;

-- ============================================================================
-- ROLLBACK (if needed)
-- ============================================================================

/*
BEGIN;

-- Restore physical_test_id to NOT NULL (requires all values to be non-null)
-- This will fail if any physical_test_id is NULL
ALTER TABLE training_exercises
    ALTER COLUMN physical_test_id SET NOT NULL;

ALTER TABLE template_exercises
    ALTER COLUMN physical_test_id SET NOT NULL;

-- Remove exercise_name columns
ALTER TABLE training_exercises
    DROP COLUMN IF EXISTS exercise_name;

ALTER TABLE template_exercises
    DROP COLUMN IF EXISTS exercise_name;

-- Re-add foreign key constraint for template_exercises
ALTER TABLE template_exercises
    ADD CONSTRAINT template_exercises_physical_test_id_fkey
    FOREIGN KEY (physical_test_id) REFERENCES physical_tests(id) ON DELETE CASCADE;

COMMIT;
*/

