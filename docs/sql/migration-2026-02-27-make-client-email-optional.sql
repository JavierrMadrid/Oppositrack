-- Migration: Make client_email optional in trainer_invitations
-- Date: 2026-02-27
-- Description: client_email should be nullable to support generic shareable invitation
--              codes that don't target a specific client. Trainers generate a code
--              and share it by any channel (WhatsApp, etc.) without requiring an email.

-- =====================================================
-- 1. Make client_email nullable
-- =====================================================

ALTER TABLE trainer_invitations
    ALTER COLUMN client_email DROP NOT NULL;

-- =====================================================
-- 2. Update valid_email check constraint to allow NULL
-- =====================================================

ALTER TABLE trainer_invitations DROP CONSTRAINT IF EXISTS valid_email;

ALTER TABLE trainer_invitations
    ADD CONSTRAINT valid_email CHECK (
        client_email IS NULL
        OR client_email = ''
        OR client_email ~* '^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$'
    );

-- =====================================================
-- 3. Update RLS policies that use client_email
-- =====================================================

-- Policy: Clients can view invitations (generic codes OR addressed to their email)
DROP POLICY IF EXISTS client_view_invitations_by_email ON trainer_invitations;

CREATE POLICY client_view_invitations_by_email
ON trainer_invitations FOR SELECT
USING (
    -- Generic invitation (no specific email) — any authenticated user can view it
    (client_email IS NULL OR client_email = '')
    OR
    -- Invitation addressed specifically to this client's email
    client_email = (
        SELECT email FROM profiles WHERE id = auth.uid()
    )
);

-- Policy: Clients can accept invitations (generic codes OR addressed to their email)
DROP POLICY IF EXISTS client_accept_invitations ON trainer_invitations;

CREATE POLICY client_accept_invitations
ON trainer_invitations FOR UPDATE
USING (
    auth.uid() = client_id
    OR (client_email IS NULL OR client_email = '')
    OR client_email = (
        SELECT email FROM profiles WHERE id = auth.uid()
    )
)
WITH CHECK (
    auth.uid() = client_id
    OR (client_email IS NULL OR client_email = '')
    OR client_email = (
        SELECT email FROM profiles WHERE id = auth.uid()
    )
);

-- =====================================================
-- VERIFICATION
-- =====================================================

-- Verify column is now nullable
SELECT column_name, is_nullable, data_type
FROM information_schema.columns
WHERE table_name = 'trainer_invitations'
AND column_name = 'client_email';

-- Verify constraints
SELECT conname, pg_get_constraintdef(oid) AS definition
FROM pg_constraint
WHERE conrelid = 'trainer_invitations'::regclass
AND contype = 'c';

-- Verify policies
SELECT policyname, cmd, qual
FROM pg_policies
WHERE tablename = 'trainer_invitations';
