-- =============================================================================
-- MIGRATION: Add gender field to profiles
-- =============================================================================
-- Date: 2026-02-06
-- Description: Adds gender column to profiles table for physical test criteria
-- =============================================================================

BEGIN;

-- Add gender column to profiles table
ALTER TABLE profiles
ADD COLUMN IF NOT EXISTS gender TEXT CHECK (gender IN ('MALE', 'FEMALE'));

-- Add index for faster filtering
CREATE INDEX IF NOT EXISTS idx_profiles_gender ON profiles(gender);

-- Add comment
COMMENT ON COLUMN profiles.gender IS 'Gender for determining physical test passing criteria (MALE/FEMALE)';

COMMIT;
