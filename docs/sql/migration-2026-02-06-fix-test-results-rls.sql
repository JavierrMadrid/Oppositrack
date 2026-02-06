-- =============================================================================
-- MIGRATION: Fix test_results RLS policies to allow trainers to insert
-- =============================================================================
-- Date: 2026-02-06
-- Description: Updates RLS policies for test_results table to allow trainers
--              to insert and update results for their clients
-- =============================================================================

BEGIN;

-- Drop existing policies
DROP POLICY IF EXISTS "test_results_insert" ON test_results;
DROP POLICY IF EXISTS "test_results_update" ON test_results;

-- CREATE: Allow clients to insert their own results AND trainers to insert for their clients
CREATE POLICY "test_results_insert"
ON test_results FOR INSERT
TO authenticated
WITH CHECK (
    -- Client inserting their own result
    client_id = auth.uid()
    OR
    -- Trainer inserting result for a direct client (trainer_id relationship)
    client_id IN (
        SELECT id FROM profiles WHERE trainer_id = auth.uid()
    )
    OR
    -- Trainer inserting result for a client in their group
    client_id IN (
        SELECT gm.client_id
        FROM group_memberships gm
        INNER JOIN trainer_groups tg ON gm.group_id = tg.id
        WHERE tg.trainer_id = auth.uid()
    )
);

-- UPDATE: Allow clients to update their own results AND trainers to update their clients' results
CREATE POLICY "test_results_update"
ON test_results FOR UPDATE
TO authenticated
USING (
    -- Client updating their own result
    client_id = auth.uid()
    OR
    -- Trainer updating result for a direct client (trainer_id relationship)
    client_id IN (
        SELECT id FROM profiles WHERE trainer_id = auth.uid()
    )
    OR
    -- Trainer updating result for a client in their group
    client_id IN (
        SELECT gm.client_id
        FROM group_memberships gm
        INNER JOIN trainer_groups tg ON gm.group_id = tg.id
        WHERE tg.trainer_id = auth.uid()
    )
);

-- Add comment for documentation
COMMENT ON POLICY "test_results_insert" ON test_results IS
'Allows clients to insert their own results and trainers to insert results for their clients';

COMMENT ON POLICY "test_results_update" ON test_results IS
'Allows clients to update their own results and trainers to update results for their clients';

COMMIT;
