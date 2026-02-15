-- =============================================================================
-- MIGRATION v2: Fix RLS policy - Simple version without recursion
-- =============================================================================
-- Date: 2026-02-15
-- Issue: Previous migration caused recursion issue with EXISTS subquery
--
-- Problem with v1:
--   The EXISTS clause in the policy caused a recursive RLS check, preventing
--   trainers from logging in and viewing their own profile.
--
-- Solution:
--   Simplified policy without EXISTS - just check trainer_id directly.
--   This works because:
--   - Trainers can view their own profile (auth.uid() = id)
--   - Trainers can view profiles where trainer_id = their id (their clients)
--   - Clients trying to use trainer_id = their id will find nothing (safe)
-- =============================================================================

-- Step 1: Drop the problematic policy
DROP POLICY IF EXISTS "Trainers can view their own profile and their clients profiles" ON profiles;

-- Step 2: Create simplified policy without recursion
CREATE POLICY "Users can view own profile and trainers can view their clients"
ON profiles
FOR SELECT
TO authenticated
USING (
    -- User can view their own profile
    auth.uid() = id
    OR
    -- Users can view profiles where they are listed as the trainer
    -- (Only trainers will have clients with trainer_id = their id)
    trainer_id = auth.uid()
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
AND policyname = 'Users can view own profile and trainers can view their clients';

-- =============================================================================
-- TESTING QUERIES
-- =============================================================================

-- Test 1: Verify you can see your own profile (should work for everyone)
SELECT id, email, name, role
FROM profiles
WHERE id = auth.uid();

-- Test 2: Verify trainer can see their clients
-- Run this while logged in as trainer@test.com
-- Expected: Returns client(s) with trainer_id matching your ID
SELECT
    id,
    email,
    name,
    role,
    trainer_id
FROM profiles
WHERE trainer_id = auth.uid();

-- Test 3: Verify all visible profiles (your own + your clients if trainer)
SELECT
    id,
    email,
    name,
    role,
    trainer_id
FROM profiles
ORDER BY name;

-- =============================================================================
-- EXPLANATION
-- =============================================================================
-- Why this works:
--
-- For TRAINERS:
--   - Can see their own profile: auth.uid() = id ✓
--   - Can see their clients: trainer_id = auth.uid() ✓
--
-- For CLIENTS:
--   - Can see their own profile: auth.uid() = id ✓
--   - trainer_id = auth.uid() returns nothing (clients don't have clients) ✓
--
-- This is safe because:
--   - No recursion (no subqueries on profiles table)
--   - No role checking needed (implicit from data structure)
--   - Simple and efficient
-- =============================================================================
