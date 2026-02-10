-- Migration: Add trainer_invitations table
-- Date: 2026-02-10
-- Description: Create table for managing trainer-to-client invitations
-- Author: Claude AI

-- =====================================================
-- CREATE TABLE: trainer_invitations
-- =====================================================

CREATE TABLE IF NOT EXISTS trainer_invitations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Trainer sending the invitation
    trainer_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,

    -- Client email (not FK as client may not exist yet)
    client_email VARCHAR(255) NOT NULL,

    -- Unique 8-character invitation code (e.g., "AB12CD34")
    invitation_code VARCHAR(50) UNIQUE NOT NULL,

    -- Status: PENDING, ACCEPTED, EXPIRED, CANCELLED
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

    -- Optional personalized message from trainer
    message TEXT,

    -- Expiration date (7 days from creation)
    expires_at TIMESTAMPTZ NOT NULL,

    -- Timestamps
    created_at TIMESTAMPTZ DEFAULT NOW(),
    accepted_at TIMESTAMPTZ,

    -- Client ID (set when invitation is accepted)
    client_id UUID REFERENCES profiles(id) ON DELETE SET NULL,

    -- Constraints
    CONSTRAINT valid_status CHECK (status IN ('PENDING', 'ACCEPTED', 'EXPIRED', 'CANCELLED')),
    CONSTRAINT valid_email CHECK (client_email ~* '^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$')
);

-- =====================================================
-- INDEXES
-- =====================================================

-- Index for trainer lookups
CREATE INDEX idx_trainer_invitations_trainer
ON trainer_invitations(trainer_id);

-- Index for code lookups (used when client accepts)
CREATE INDEX idx_trainer_invitations_code
ON trainer_invitations(invitation_code);

-- Index for email lookups (check if client has pending invitations)
CREATE INDEX idx_trainer_invitations_email
ON trainer_invitations(client_email);

-- Index for status filtering
CREATE INDEX idx_trainer_invitations_status
ON trainer_invitations(status);

-- Composite index for finding expired pending invitations
CREATE INDEX idx_trainer_invitations_expired
ON trainer_invitations(status, expires_at)
WHERE status = 'PENDING';

-- =====================================================
-- ROW LEVEL SECURITY (RLS)
-- =====================================================

-- Enable RLS
ALTER TABLE trainer_invitations ENABLE ROW LEVEL SECURITY;

-- Policy 1: Trainers can view their own invitations
CREATE POLICY trainer_view_own_invitations
ON trainer_invitations FOR SELECT
USING (auth.uid() = trainer_id);

-- Policy 2: Trainers can create invitations
CREATE POLICY trainer_create_invitations
ON trainer_invitations FOR INSERT
WITH CHECK (
    auth.uid() = trainer_id AND
    EXISTS (
        SELECT 1 FROM profiles
        WHERE id = auth.uid()
        AND role = 'TRAINER'
    )
);

-- Policy 3: Trainers can update their own invitations (cancel)
CREATE POLICY trainer_update_own_invitations
ON trainer_invitations FOR UPDATE
USING (auth.uid() = trainer_id)
WITH CHECK (auth.uid() = trainer_id);

-- Policy 4: Clients can view invitations sent to their email
CREATE POLICY client_view_invitations_by_email
ON trainer_invitations FOR SELECT
USING (
    client_email = (
        SELECT email FROM profiles WHERE id = auth.uid()
    )
);

-- Policy 5: Clients can accept invitations (update to set client_id)
CREATE POLICY client_accept_invitations
ON trainer_invitations FOR UPDATE
USING (
    auth.uid() = client_id OR
    client_email = (
        SELECT email FROM profiles WHERE id = auth.uid()
    )
)
WITH CHECK (
    auth.uid() = client_id OR
    client_email = (
        SELECT email FROM profiles WHERE id = auth.uid()
    )
);

-- =====================================================
-- COMMENTS
-- =====================================================

COMMENT ON TABLE trainer_invitations IS
'Stores invitations from trainers to clients. Invitations expire after 7 days.';

COMMENT ON COLUMN trainer_invitations.invitation_code IS
'Unique 8-character code (e.g., AB12CD34) used by client to accept invitation';

COMMENT ON COLUMN trainer_invitations.status IS
'PENDING: waiting for client | ACCEPTED: client accepted | EXPIRED: 7 days passed | CANCELLED: trainer cancelled';

COMMENT ON COLUMN trainer_invitations.expires_at IS
'Invitation expires 7 days after creation. Background job marks as EXPIRED.';

-- =====================================================
-- FUNCTION: Auto-expire invitations
-- =====================================================

-- Function to mark expired invitations (can be called by cron job)
CREATE OR REPLACE FUNCTION mark_expired_invitations()
RETURNS INTEGER AS $$
DECLARE
    expired_count INTEGER;
BEGIN
    UPDATE trainer_invitations
    SET status = 'EXPIRED'
    WHERE status = 'PENDING'
    AND expires_at < NOW();

    GET DIAGNOSTICS expired_count = ROW_COUNT;
    RETURN expired_count;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;

COMMENT ON FUNCTION mark_expired_invitations IS
'Background job function to mark expired invitations. Returns count of expired invitations.';

-- =====================================================
-- SAMPLE DATA (Optional - for testing)
-- =====================================================

-- Uncomment to insert sample invitation for testing
/*
INSERT INTO trainer_invitations (
    trainer_id,
    client_email,
    invitation_code,
    status,
    message,
    expires_at
) VALUES (
    (SELECT id FROM profiles WHERE role = 'TRAINER' LIMIT 1),
    'test.client@example.com',
    'TEST1234',
    'PENDING',
    'Bienvenido a mi grupo de entrenamiento!',
    NOW() + INTERVAL '7 days'
);
*/

-- =====================================================
-- VERIFICATION QUERIES
-- =====================================================

-- Verify table creation
SELECT
    table_name,
    table_type
FROM information_schema.tables
WHERE table_schema = 'public'
AND table_name = 'trainer_invitations';

-- Verify indexes
SELECT
    indexname,
    indexdef
FROM pg_indexes
WHERE tablename = 'trainer_invitations';

-- Verify RLS policies
SELECT
    policyname,
    cmd,
    qual
FROM pg_policies
WHERE tablename = 'trainer_invitations';
