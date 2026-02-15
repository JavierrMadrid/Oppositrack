-- =============================================================================
-- MIGRATION: Fix RLS policy to allow trainers to view their clients
-- =============================================================================
-- Date: 2026-02-15
-- Issue: Trainers cannot see their clients' profiles due to missing RLS policy
--
-- Problem:
--   When a trainer queries profiles with trainer_id = their_id, Supabase returns
--   0 results even though the data exists in the database. This is because RLS
--   policies are blocking the query.
--
-- Solution:
--   Add a SELECT policy that allows trainers to view profiles where:
--   - The profile has trainer_id = auth.uid() (their clients)
--   - The profile belongs to auth.uid() (their own profile)
-- =============================================================================

-- Drop existing policy if it exists (to avoid conflicts)
DROP POLICY IF EXISTS "Trainers can view their own profile and their clients profiles" ON profiles;

-- Create new comprehensive policy for trainers
CREATE POLICY "Trainers can view their own profile and their clients profiles"
ON profiles
FOR SELECT
TO authenticated
USING (
    -- User can view their own profile
    auth.uid() = id
    OR
    -- Trainers can view their clients' profiles
    (
        EXISTS (
            SELECT 1 FROM profiles trainer_profile
            WHERE trainer_profile.id = auth.uid()
            AND trainer_profile.role = 'TRAINER'
        )
        AND trainer_id = auth.uid()
    )
);

-- Verify the policy was created
SELECT
    schemaname,
    tablename,
    policyname,
    permissive,
    roles,
    cmd,
    qual
FROM pg_policies
WHERE tablename = 'profiles'
AND policyname = 'Trainers can view their own profile and their clients profiles';

-- =============================================================================
-- TESTING QUERIES
-- =============================================================================

-- Test 1: Verify trainer can see their own profile
-- Replace 'trainer@test.com' with actual trainer email
-- Expected: 1 row
SELECT id, email, name, role
FROM profiles
WHERE email = 'trainer@test.com';

-- Test 2: Verify trainer can see their clients
-- Run this query while logged in as trainer@test.com
-- Expected: Should return client(s) with trainer_id matching trainer's ID
SELECT
    id,
    email,
    name,
    role,
    trainer_id
FROM profiles
WHERE trainer_id = (SELECT id FROM profiles WHERE email = 'trainer@test.com');

-- Test 3: Full test - View all clients as trainer
-- This simulates what the app does
-- Expected: Returns clients with trainer_id = current user's id
SELECT
    c.id as client_id,
    c.email as client_email,
    c.name as client_name,
    c.trainer_id,
    t.name as trainer_name
FROM profiles c
JOIN profiles t ON c.trainer_id = t.id
WHERE c.trainer_id = auth.uid()
ORDER BY c.name;

-- =============================================================================
-- ROLLBACK (if needed)
-- =============================================================================
-- To rollback this migration, uncomment and run:

/*
DROP POLICY IF EXISTS "Trainers can view their own profile and their clients profiles" ON profiles;

-- Re-create original policy (if you had one)
CREATE POLICY "Users can view their own profile"
ON profiles
FOR SELECT
TO authenticated
USING (auth.uid() = id);
*/
