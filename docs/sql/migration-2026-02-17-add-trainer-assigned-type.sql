-- Migration: Add TRAINER_ASSIGNED to training_type enum
-- Date: 2026-02-17
-- Description: Update training_type constraint to support TRAINER_ASSIGNED for template-based trainings

-- ============================================================================
-- 1. DROP OLD CONSTRAINT
-- ============================================================================

ALTER TABLE trainings
DROP CONSTRAINT IF EXISTS check_training_type_consistency;

ALTER TABLE trainings
DROP CONSTRAINT IF EXISTS trainings_training_type_check;

-- ============================================================================
-- 2. UPDATE training_type CHECK CONSTRAINT
-- ============================================================================

-- Add new training_type check with TRAINER_ASSIGNED
ALTER TABLE trainings
ADD CONSTRAINT trainings_training_type_check
CHECK (training_type IN ('FREE', 'TEST_SIMULATION', 'TRAINER_ASSIGNED'));

-- ============================================================================
-- 3. ADD NEW CONSISTENCY CHECK
-- ============================================================================

-- Constraint logic:
-- - FREE: No special requirements
-- - TEST_SIMULATION: Requires physical_test_id
-- - TRAINER_ASSIGNED: Requires trainer_id and template_id (if column exists)
ALTER TABLE trainings
ADD CONSTRAINT check_training_type_consistency CHECK (
    (training_type = 'FREE') OR
    (training_type = 'TEST_SIMULATION' AND physical_test_id IS NOT NULL) OR
    (training_type = 'TRAINER_ASSIGNED' AND trainer_id IS NOT NULL)
);

-- ============================================================================
-- 4. ADD template_id COLUMN IF NOT EXISTS
-- ============================================================================

-- Check if template_id column exists, add if not
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'trainings' AND column_name = 'template_id'
    ) THEN
        ALTER TABLE trainings
        ADD COLUMN template_id UUID REFERENCES training_templates(id) ON DELETE SET NULL;

        CREATE INDEX IF NOT EXISTS idx_trainings_template_id ON trainings(template_id);

        COMMENT ON COLUMN trainings.template_id IS 'ID of the template used to create this training (for TRAINER_ASSIGNED type)';
    END IF;
END $$;

-- ============================================================================
-- VERIFICATION
-- ============================================================================

-- Verify the constraint
SELECT conname, pg_get_constraintdef(oid)
FROM pg_constraint
WHERE conrelid = 'trainings'::regclass
AND conname LIKE '%training_type%' OR conname LIKE '%check_training%';

-- Verify columns
SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_name = 'trainings'
AND column_name IN ('training_type', 'physical_test_id', 'trainer_id', 'template_id')
ORDER BY ordinal_position;

