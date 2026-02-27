-- =============================================================================
-- Migration: 2026-02-27 — Notes are strictly private to their creator
-- =============================================================================
--
-- Problem:
--   The current trainings_select RLS policy includes two conditions that
--   allow trainers to see client trainings (and vice-versa via trainer_id):
--
--     trainer_id = auth.uid()                      -- trainer sees what they assigned
--     client_id IN (clients of auth.uid())         -- trainer sees client self-created
--
--   These conditions do NOT filter by training_type, which means a trainer's
--   personal NOTE (stored with client_id = trainer_id, trainer_id = trainer_id)
--   could be returned when the client queries their trainings IF the Supabase
--   planner evaluates the RLS conditions before the app-level WHERE filter in
--   some query plans.
--
-- Fix:
--   Explicitly exclude training_type = 'NOTE' from the trainer-client sharing
--   conditions. Notes are always personal and should only be visible to the
--   user who created them (client_id = auth.uid()).
--
--   - Condition 1 (client_id = auth.uid()) already covers trainer's own notes
--     since trainers create notes with client_id = their own UUID.
--   - Conditions 2 and 3 are now restricted to non-NOTE trainings.
--
-- Result:
--   NOTE trainings are ONLY visible to the user who created them,
--   regardless of trainer-client relationships.
-- =============================================================================

DROP POLICY IF EXISTS "trainings_select" ON trainings;
DROP POLICY IF EXISTS "Users can read relevant trainings" ON trainings;

CREATE POLICY "trainings_select"
ON trainings FOR SELECT
TO authenticated
USING (
    -- 1. Users always see their own trainings as owner (client_id)
    --    This includes: client's own notes, trainer's own notes, any self-owned training
    client_id = auth.uid()

    OR

    -- 2. Trainer sees non-note trainings they assigned to clients
    --    Notes created by a trainer (trainer_id = auth.uid()) are NOT shared here
    (training_type != 'NOTE' AND trainer_id = auth.uid())

    OR

    -- 3. Trainer sees all non-note trainings for any of their linked clients
    --    Clients' personal notes are NOT shared with trainers
    (training_type != 'NOTE' AND client_id IN (
        SELECT id FROM profiles
        WHERE trainer_id = auth.uid()
          AND role = 'CLIENT'
    ))
);

-- Verify
DO $$
BEGIN
    RAISE NOTICE '✅ trainings_select policy updated: NOTE trainings are now strictly private to their creator';
END;
$$;
