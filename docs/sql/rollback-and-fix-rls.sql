-- =============================================================================
-- URGENT ROLLBACK AND FIX: Remove broken policy and apply correct one
-- =============================================================================
-- Execute this immediately to restore login functionality
-- =============================================================================

-- Step 1: Drop ALL existing policies on profiles table
-- This ensures we start with a clean slate
DROP POLICY IF EXISTS "Trainers can view their own profile and their clients profiles" ON profiles;
DROP POLICY IF EXISTS "Users can view their own profile" ON profiles;
DROP POLICY IF EXISTS "Users can view own profile and trainers can view their clients" ON profiles;

-- Step 2: Create the CORRECT simplified policy
CREATE POLICY "Users can view own profile and trainers can view their clients"
ON profiles
FOR SELECT
TO authenticated
USING (
    auth.uid() = id
    OR
    trainer_id = auth.uid()
);

-- Step 3: Verify it was created correctly
SELECT
    policyname,
    cmd,
    qual::text as condition
FROM pg_policies
WHERE tablename = 'profiles';

-- Step 4: Test login immediately
-- This should return YOUR profile
SELECT id, email, name, role
FROM profiles
WHERE id = auth.uid();
