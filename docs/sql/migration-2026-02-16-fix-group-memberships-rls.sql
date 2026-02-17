-- =====================================================
-- Fix Group Memberships RLS Policies
-- Date: 2026-02-16
-- Issue: RLS policy blocking trainer from adding clients to groups
-- =====================================================

-- Drop existing problematic policies for group_memberships
DROP POLICY IF EXISTS "Users can join groups" ON group_memberships;
DROP POLICY IF EXISTS "Users can read relevant memberships" ON group_memberships;
DROP POLICY IF EXISTS "Group owners can update memberships" ON group_memberships;
DROP POLICY IF EXISTS "Users can manage memberships" ON group_memberships;

-- =====================================================
-- NEW POLICIES FOR group_memberships
-- =====================================================

-- 1. INSERT: Trainers can add clients to their groups
CREATE POLICY "Trainers can add clients to their groups"
ON group_memberships FOR INSERT
WITH CHECK (
    EXISTS (
        SELECT 1 FROM trainer_groups
        WHERE trainer_groups.id = group_memberships.group_id
        AND trainer_groups.trainer_id = auth.uid()
        AND trainer_groups.is_active = true
    )
);

-- 2. INSERT: Clients can join groups (via invitation code - handled by app)
CREATE POLICY "Clients can join groups via invitation"
ON group_memberships FOR INSERT
WITH CHECK (
    client_id = auth.uid()
);

-- 3. SELECT: Users can read memberships for groups they own or are members of
CREATE POLICY "Users can read relevant group memberships"
ON group_memberships FOR SELECT
USING (
    -- Trainer viewing their group's members
    EXISTS (
        SELECT 1 FROM trainer_groups
        WHERE trainer_groups.id = group_memberships.group_id
        AND trainer_groups.trainer_id = auth.uid()
    )
    OR
    -- Client viewing their own membership
    client_id = auth.uid()
);

-- 4. UPDATE: Group owners can update memberships
CREATE POLICY "Group owners can update memberships"
ON group_memberships FOR UPDATE
USING (
    EXISTS (
        SELECT 1 FROM trainer_groups
        WHERE trainer_groups.id = group_memberships.group_id
        AND trainer_groups.trainer_id = auth.uid()
    )
)
WITH CHECK (
    EXISTS (
        SELECT 1 FROM trainer_groups
        WHERE trainer_groups.id = group_memberships.group_id
        AND trainer_groups.trainer_id = auth.uid()
    )
);

-- 5. DELETE: Trainers can remove members from their groups, or clients can leave
CREATE POLICY "Users can remove group memberships"
ON group_memberships FOR DELETE
USING (
    -- Trainer removing member from their group
    EXISTS (
        SELECT 1 FROM trainer_groups
        WHERE trainer_groups.id = group_memberships.group_id
        AND trainer_groups.trainer_id = auth.uid()
    )
    OR
    -- Client leaving group
    client_id = auth.uid()
);

-- =====================================================
-- VERIFICATION QUERIES
-- =====================================================

-- Check that RLS is enabled
SELECT schemaname, tablename, rowsecurity
FROM pg_tables
WHERE tablename = 'group_memberships';

-- List all policies for group_memberships
SELECT policyname, cmd, qual, with_check
FROM pg_policies
WHERE tablename = 'group_memberships'
ORDER BY cmd, policyname;

-- Test query: Can trainer see their groups?
-- SELECT * FROM trainer_groups WHERE trainer_id = auth.uid();

-- Test query: Can trainer see group members?
-- SELECT gm.*
-- FROM group_memberships gm
-- JOIN trainer_groups tg ON tg.id = gm.group_id
-- WHERE tg.trainer_id = auth.uid();

