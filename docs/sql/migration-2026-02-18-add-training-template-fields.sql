-- Migration: Add template fields to trainings table
-- Date: 2026-02-18
-- Description: Add difficulty, category, estimated_duration to trainings (for TRAINER_ASSIGNED type)

-- ============================================================================
-- 1. ADD COLUMNS
-- ============================================================================

ALTER TABLE trainings
ADD COLUMN IF NOT EXISTS difficulty TEXT,
ADD COLUMN IF NOT EXISTS category TEXT,
ADD COLUMN IF NOT EXISTS estimated_duration INTEGER;

-- ============================================================================
-- 2. ADD CHECK CONSTRAINTS
-- ============================================================================

-- Add CHECK constraints (optional fields, only meaningful for TRAINER_ASSIGNED)
-- Note: These are not strict requirements since the fields are optional
ALTER TABLE trainings
ADD CONSTRAINT check_difficulty_values CHECK (
    difficulty IS NULL OR
    difficulty IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')
);

ALTER TABLE trainings
ADD CONSTRAINT check_category_values CHECK (
    category IS NULL OR
    category IN ('CARDIO', 'STRENGTH', 'FLEXIBILITY', 'TEST_SIMULATION', 'MIXED')
);

ALTER TABLE trainings
ADD CONSTRAINT check_estimated_duration CHECK (
    estimated_duration IS NULL OR
    estimated_duration > 0
);

-- ============================================================================
-- 3. CREATE INDEXES
-- ============================================================================

-- Create indexes for filtering (useful for queries by category/difficulty)
CREATE INDEX IF NOT EXISTS idx_trainings_difficulty ON trainings(difficulty) WHERE difficulty IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_trainings_category ON trainings(category) WHERE category IS NOT NULL;

-- ============================================================================
-- 4. COMMENTS
-- ============================================================================

COMMENT ON COLUMN trainings.difficulty IS 'Difficulty level (BEGINNER, INTERMEDIATE, ADVANCED) - only for TRAINER_ASSIGNED trainings';
COMMENT ON COLUMN trainings.category IS 'Category (CARDIO, STRENGTH, FLEXIBILITY, TEST_SIMULATION, MIXED) - only for TRAINER_ASSIGNED trainings';
COMMENT ON COLUMN trainings.estimated_duration IS 'Estimated duration in minutes - only for TRAINER_ASSIGNED trainings';

-- ============================================================================
-- VERIFICATION
-- ============================================================================

-- Verify the columns were added
SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_name = 'trainings'
AND column_name IN ('difficulty', 'category', 'estimated_duration')
ORDER BY ordinal_position;

-- Verify the constraints
SELECT conname, pg_get_constraintdef(oid)
FROM pg_constraint
WHERE conrelid = 'trainings'::regclass
AND conname LIKE '%difficulty%' OR conname LIKE '%category%' OR conname LIKE '%duration%';
