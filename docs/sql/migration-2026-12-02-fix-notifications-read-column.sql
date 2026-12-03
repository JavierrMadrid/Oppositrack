-- =============================================================================
-- MIGRATION: normalizar la columna de lectura de notifications
-- Fecha: 2026-12-02
-- =============================================================================
-- Contexto:
--   El setup base creó `notifications.is_read`, pero el modelo Kotlin y el
--   repositorio usan la columna `read` (igual que el SQL de la migración
--   `migration-notifications-and-profile-v2.sql`).
--
--   Esta migración deja el esquema en un estado único y es idempotente:
--   - Si existe `is_read` y no existe `read`, renombra la columna.
--   - Si ya existe `read`, no hace nada.
--   - Recrea el índice parcial usado para contar no leídas.
--
-- Ejecutar ANTES de `migration-notifications-and-profile-v2.sql` en bases
-- creadas con `00-setup-completo-unificado.sql`.
-- =============================================================================

BEGIN;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = 'public'
          AND table_name = 'notifications'
          AND column_name = 'is_read'
    ) AND NOT EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = 'public'
          AND table_name = 'notifications'
          AND column_name = 'read'
    ) THEN
        ALTER TABLE public.notifications RENAME COLUMN is_read TO read;
    END IF;
END $$;

DROP INDEX IF EXISTS public.idx_notifications_is_read;

CREATE INDEX IF NOT EXISTS idx_notifications_user_unread
    ON public.notifications(user_id, read)
    WHERE read = false;

COMMENT ON COLUMN public.notifications.read IS
    'true cuando el usuario ha leído la notificación';

COMMIT;
