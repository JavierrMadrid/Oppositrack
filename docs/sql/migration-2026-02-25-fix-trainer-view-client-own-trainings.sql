-- =============================================================================
-- Migration: 2026-02-25 — Fix trainer access to client self-created trainings
-- =============================================================================
--
-- Problem:
--   The current `trainings_select` RLS policy only allows:
--     - client_id = auth.uid()  (client sees own trainings)
--     - trainer_id = auth.uid() (trainer sees trainings they assigned)
--
--   This means trainers CANNOT see FREE or TEST_SIMULATION trainings created
--   by the client themselves (trainerId = NULL), even for their own clients.
--   These trainings appear empty in ClientDetailScreen > TrainingHistory.
--
-- Fix:
--   Extend the SELECT policy so trainers can also read ALL trainings of any
--   client whose profile has trainer_id = auth.uid().
--
-- Impact:
--   Trainers can now view their clients' full training history including
--   FREE and TEST_SIMULATION entries created directly by the client.
-- =============================================================================

-- Drop old restrictive policy
DROP POLICY IF EXISTS "trainings_select" ON trainings;

-- Recreate with trainer-client link support
CREATE POLICY "trainings_select"
ON trainings FOR SELECT
TO authenticated
USING (
    -- User can see own trainings (CLIENT)
    client_id = auth.uid()
    OR
    -- Trainer can see trainings they assigned
    trainer_id = auth.uid()
    OR
    -- Trainer can see ALL trainings for any of their clients
    -- (includes client self-created FREE and TEST_SIMULATION)
    client_id IN (
        SELECT id FROM profiles
        WHERE trainer_id = auth.uid()
          AND role = 'CLIENT'
    )
);

-- Verify
DO $$
BEGIN
    RAISE NOTICE '✅ trainings_select policy updated: trainers can now view all trainings of their clients';
END;
$$;
