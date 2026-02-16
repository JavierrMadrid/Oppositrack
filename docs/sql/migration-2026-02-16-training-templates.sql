-- Migration: Training Templates System
-- Date: 2026-02-16
-- Description: Create tables for training templates, exercises, and assignments

-- ============================================================================
-- 1. TRAINING_TEMPLATES TABLE
-- ============================================================================
CREATE TABLE IF NOT EXISTS training_templates (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trainer_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(50) NOT NULL CHECK (category IN ('CARDIO', 'STRENGTH', 'FLEXIBILITY', 'TEST_SIMULATION', 'MIXED')),
    difficulty VARCHAR(50) NOT NULL CHECK (difficulty IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    estimated_duration INT NOT NULL, -- in minutes
    tags TEXT[], -- Array of tags for filtering
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

-- Indexes for better query performance
CREATE INDEX IF NOT EXISTS idx_training_templates_trainer ON training_templates(trainer_id);
CREATE INDEX IF NOT EXISTS idx_training_templates_category ON training_templates(category);
CREATE INDEX IF NOT EXISTS idx_training_templates_difficulty ON training_templates(difficulty);
CREATE INDEX IF NOT EXISTS idx_training_templates_tags ON training_templates USING GIN(tags);

-- ============================================================================
-- 2. TEMPLATE_EXERCISES TABLE
-- ============================================================================
CREATE TABLE IF NOT EXISTS template_exercises (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    template_id UUID NOT NULL REFERENCES training_templates(id) ON DELETE CASCADE,
    physical_test_id UUID NOT NULL REFERENCES physical_tests(id) ON DELETE RESTRICT,
    target_value DOUBLE PRECISION, -- Target value for the exercise (e.g., 5.0 km, 20 reps)
    sets INT, -- Number of sets
    repetitions INT, -- Repetitions per set
    rest_time INT, -- Rest time in seconds
    notes TEXT, -- Additional notes for the exercise
    order_index INT NOT NULL DEFAULT 0, -- Order of exercise in template
    created_at TIMESTAMPTZ DEFAULT NOW()
);

-- Indexes
CREATE INDEX IF NOT EXISTS idx_template_exercises_template ON template_exercises(template_id);
CREATE INDEX IF NOT EXISTS idx_template_exercises_test ON template_exercises(physical_test_id);
CREATE INDEX IF NOT EXISTS idx_template_exercises_order ON template_exercises(template_id, order_index);

-- ============================================================================
-- 3. TEMPLATE_ASSIGNMENTS TABLE
-- ============================================================================
CREATE TABLE IF NOT EXISTS template_assignments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    template_id UUID NOT NULL REFERENCES training_templates(id) ON DELETE CASCADE,
    trainer_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    client_id UUID REFERENCES profiles(id) ON DELETE CASCADE,
    group_id UUID REFERENCES trainer_groups(id) ON DELETE CASCADE,
    scheduled_date TIMESTAMPTZ NOT NULL,
    notes TEXT,
    created_at TIMESTAMPTZ DEFAULT NOW(),

    -- Ensure at least one of client_id or group_id is set
    CONSTRAINT check_assignment_target CHECK (
        (client_id IS NOT NULL AND group_id IS NULL) OR
        (client_id IS NULL AND group_id IS NOT NULL)
    )
);

-- Indexes
CREATE INDEX IF NOT EXISTS idx_template_assignments_template ON template_assignments(template_id);
CREATE INDEX IF NOT EXISTS idx_template_assignments_trainer ON template_assignments(trainer_id);
CREATE INDEX IF NOT EXISTS idx_template_assignments_client ON template_assignments(client_id);
CREATE INDEX IF NOT EXISTS idx_template_assignments_group ON template_assignments(group_id);
CREATE INDEX IF NOT EXISTS idx_template_assignments_date ON template_assignments(scheduled_date);

-- ============================================================================
-- 4. ROW LEVEL SECURITY (RLS) POLICIES
-- ============================================================================

-- Enable RLS
ALTER TABLE training_templates ENABLE ROW LEVEL SECURITY;
ALTER TABLE template_exercises ENABLE ROW LEVEL SECURITY;
ALTER TABLE template_assignments ENABLE ROW LEVEL SECURITY;

-- ============================================================================
-- RLS POLICIES FOR TRAINING_TEMPLATES
-- ============================================================================

-- Trainers can view their own templates
CREATE POLICY "Trainers can view own templates"
    ON training_templates
    FOR SELECT
    USING (trainer_id = auth.uid());

-- Trainers can create their own templates
CREATE POLICY "Trainers can create own templates"
    ON training_templates
    FOR INSERT
    WITH CHECK (trainer_id = auth.uid());

-- Trainers can update their own templates
CREATE POLICY "Trainers can update own templates"
    ON training_templates
    FOR UPDATE
    USING (trainer_id = auth.uid());

-- Trainers can delete their own templates
CREATE POLICY "Trainers can delete own templates"
    ON training_templates
    FOR DELETE
    USING (trainer_id = auth.uid());

-- ============================================================================
-- RLS POLICIES FOR TEMPLATE_EXERCISES
-- ============================================================================

-- Trainers can view exercises of their templates
CREATE POLICY "Trainers can view exercises of their templates"
    ON template_exercises
    FOR SELECT
    USING (
        EXISTS (
            SELECT 1 FROM training_templates
            WHERE training_templates.id = template_exercises.template_id
            AND training_templates.trainer_id = auth.uid()
        )
    );

-- Trainers can create exercises for their templates
CREATE POLICY "Trainers can create exercises for their templates"
    ON template_exercises
    FOR INSERT
    WITH CHECK (
        EXISTS (
            SELECT 1 FROM training_templates
            WHERE training_templates.id = template_exercises.template_id
            AND training_templates.trainer_id = auth.uid()
        )
    );

-- Trainers can update exercises of their templates
CREATE POLICY "Trainers can update exercises of their templates"
    ON template_exercises
    FOR UPDATE
    USING (
        EXISTS (
            SELECT 1 FROM training_templates
            WHERE training_templates.id = template_exercises.template_id
            AND training_templates.trainer_id = auth.uid()
        )
    );

-- Trainers can delete exercises of their templates
CREATE POLICY "Trainers can delete exercises of their templates"
    ON template_exercises
    FOR DELETE
    USING (
        EXISTS (
            SELECT 1 FROM training_templates
            WHERE training_templates.id = template_exercises.template_id
            AND training_templates.trainer_id = auth.uid()
        )
    );

-- ============================================================================
-- RLS POLICIES FOR TEMPLATE_ASSIGNMENTS
-- ============================================================================

-- Trainers can view their own assignments
CREATE POLICY "Trainers can view own assignments"
    ON template_assignments
    FOR SELECT
    USING (trainer_id = auth.uid());

-- Clients can view assignments made to them
CREATE POLICY "Clients can view assignments to them"
    ON template_assignments
    FOR SELECT
    USING (client_id = auth.uid());

-- Clients can view assignments to their groups
CREATE POLICY "Clients can view assignments to their groups"
    ON template_assignments
    FOR SELECT
    USING (
        EXISTS (
            SELECT 1 FROM group_memberships
            WHERE group_memberships.group_id = template_assignments.group_id
            AND group_memberships.client_id = auth.uid()
            AND group_memberships.status = 'ACTIVE'
        )
    );

-- Trainers can create assignments
CREATE POLICY "Trainers can create assignments"
    ON template_assignments
    FOR INSERT
    WITH CHECK (trainer_id = auth.uid());

-- Trainers can update their own assignments
CREATE POLICY "Trainers can update own assignments"
    ON template_assignments
    FOR UPDATE
    USING (trainer_id = auth.uid());

-- Trainers can delete their own assignments
CREATE POLICY "Trainers can delete own assignments"
    ON template_assignments
    FOR DELETE
    USING (trainer_id = auth.uid());

-- ============================================================================
-- 5. TRIGGERS FOR UPDATED_AT
-- ============================================================================

-- Update updated_at timestamp for training_templates
CREATE OR REPLACE FUNCTION update_training_template_timestamp()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER training_templates_updated_at
    BEFORE UPDATE ON training_templates
    FOR EACH ROW
    EXECUTE FUNCTION update_training_template_timestamp();

-- ============================================================================
-- 6. HELPER FUNCTIONS (Optional)
-- ============================================================================

-- Function to get all exercises for a template (with physical test details)
CREATE OR REPLACE FUNCTION get_template_exercises(template_uuid UUID)
RETURNS TABLE (
    id UUID,
    template_id UUID,
    physical_test_id UUID,
    physical_test_name VARCHAR,
    measurement_unit VARCHAR,
    target_value DOUBLE PRECISION,
    sets INT,
    repetitions INT,
    rest_time INT,
    notes TEXT,
    order_index INT
) AS $$
BEGIN
    RETURN QUERY
    SELECT
        te.id,
        te.template_id,
        te.physical_test_id,
        pt.name as physical_test_name,
        pt.measurement_unit,
        te.target_value,
        te.sets,
        te.repetitions,
        te.rest_time,
        te.notes,
        te.order_index
    FROM template_exercises te
    JOIN physical_tests pt ON te.physical_test_id = pt.id
    WHERE te.template_id = template_uuid
    ORDER BY te.order_index;
END;
$$ LANGUAGE plpgsql;

-- ============================================================================
-- 7. GRANT PERMISSIONS
-- ============================================================================

-- Grant permissions to authenticated users
GRANT SELECT, INSERT, UPDATE, DELETE ON training_templates TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON template_exercises TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON template_assignments TO authenticated;

GRANT USAGE ON SEQUENCE training_templates_id_seq TO authenticated;
GRANT USAGE ON SEQUENCE template_exercises_id_seq TO authenticated;
GRANT USAGE ON SEQUENCE template_assignments_id_seq TO authenticated;

-- ============================================================================
-- MIGRATION COMPLETE
-- ============================================================================
