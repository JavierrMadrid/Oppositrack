-- =============================================================================
-- OPPOSITRACK - MIGRACIÓN: Notificaciones + Perfil extendido
-- =============================================================================
-- Descripción: Añade soporte completo para:
--   1. Sistema de notificaciones (in-app + push): ajusta tabla notifications,
--      añade FCM token en profiles y retención automática a 30 días.
--   2. Campos adicionales de perfil: weight, height, location, description,
--      social_links (por rol).
-- Versión: 2026-02-25
-- Ejecutar en: Supabase SQL Editor
-- =============================================================================

BEGIN;

-- =============================================================================
-- PARTE 1: TABLA notifications - alineación con modelo Kotlin
-- =============================================================================

-- 1.1 Añadir columna read_at (cuándo se leyó la notificación)
ALTER TABLE notifications
    ADD COLUMN IF NOT EXISTS read_at TIMESTAMPTZ;

-- 1.2 Ampliar el CHECK constraint de type para cubrir todos los NotificationType
--     Primero eliminamos el existente, luego creamos el nuevo.
ALTER TABLE notifications
    DROP CONSTRAINT IF EXISTS notifications_type_check;

ALTER TABLE notifications
    ADD CONSTRAINT notifications_type_check CHECK (type IN (
        'TRAINING_ASSIGNED',
        'TRAINING_UPDATED',
        'TRAINING_COMPLETED',
        'TRAINING_REMINDER',
        'COMMENT_ADDED',
        'GROUP_INVITATION',
        'PROGRESS_MILESTONE',
        'SUBSCRIPTION_EXPIRING',
        'TEST_RESULT_ADDED',
        'GENERAL'
    ));

-- 1.3 Índice adicional para consultas de unread count
CREATE INDEX IF NOT EXISTS idx_notifications_user_unread
    ON notifications(user_id, is_read)
    WHERE is_read = false;

-- =============================================================================
-- PARTE 2: PERFILES - FCM token para push notifications
-- =============================================================================

ALTER TABLE profiles
    ADD COLUMN IF NOT EXISTS fcm_token TEXT;

-- =============================================================================
-- PARTE 3: PERFILES - Campos extendidos por rol
-- =============================================================================

-- Comunes a ambos roles
ALTER TABLE profiles ADD COLUMN IF NOT EXISTS location TEXT;

-- Solo cliente
ALTER TABLE profiles ADD COLUMN IF NOT EXISTS weight REAL;
ALTER TABLE profiles ADD COLUMN IF NOT EXISTS height REAL;

-- Solo entrenador
ALTER TABLE profiles ADD COLUMN IF NOT EXISTS description TEXT;
ALTER TABLE profiles ADD COLUMN IF NOT EXISTS social_links JSONB NOT NULL DEFAULT '[]'::jsonb;

COMMENT ON COLUMN profiles.weight     IS 'Peso del cliente en kg (solo CLIENT)';
COMMENT ON COLUMN profiles.height     IS 'Altura del cliente en cm (solo CLIENT)';
COMMENT ON COLUMN profiles.location   IS 'Localidad del usuario (CLIENT y TRAINER)';
COMMENT ON COLUMN profiles.description IS 'Descripción o bio del entrenador (solo TRAINER)';
COMMENT ON COLUMN profiles.social_links IS 'Lista de URLs de redes sociales del entrenador (JSONB array)';
COMMENT ON COLUMN profiles.fcm_token  IS 'Token FCM / APNs para push notifications del dispositivo activo';

-- =============================================================================
-- PARTE 4: RLS - Políticas para notifications
-- =============================================================================

-- Asegurarnos de que RLS está activado
ALTER TABLE notifications ENABLE ROW LEVEL SECURITY;

-- Política SELECT: cada usuario solo ve sus propias notificaciones
DROP POLICY IF EXISTS "notifications_select" ON notifications;
CREATE POLICY "notifications_select" ON notifications
    FOR SELECT TO authenticated
    USING (user_id = auth.uid());

-- Política INSERT: un entrenador puede crear notificaciones para sus clientes
--                 o el propio sistema (para el usuario actual)
DROP POLICY IF EXISTS "notifications_insert" ON notifications;
CREATE POLICY "notifications_insert" ON notifications
    FOR INSERT TO authenticated
    WITH CHECK (
        -- El usuario crea su propia notificación (test/sistema)
        user_id = auth.uid()
        OR
        -- El entrenador crea notificaciones para clientes que tiene asignados
        user_id IN (
            SELECT id FROM profiles
            WHERE trainer_id = auth.uid()
        )
    );

-- Política UPDATE: solo el propietario puede marcar como leída
DROP POLICY IF EXISTS "notifications_update" ON notifications;
CREATE POLICY "notifications_update" ON notifications
    FOR UPDATE TO authenticated
    USING (user_id = auth.uid());

-- Política DELETE: solo el propietario puede borrar sus notificaciones
DROP POLICY IF EXISTS "notifications_delete" ON notifications;
CREATE POLICY "notifications_delete" ON notifications
    FOR DELETE TO authenticated
    USING (user_id = auth.uid());

-- =============================================================================
-- PARTE 5: RETENCIÓN AUTOMÁTICA - Borrar notificaciones > 30 días
-- =============================================================================
-- Opción A (recomendada): Usar pg_cron si está habilitado en Supabase
-- Ejecutar este bloque solo si pg_cron está disponible en tu proyecto:
--
--   SELECT cron.schedule(
--       'delete-old-notifications',
--       '0 3 * * *',  -- cada día a las 3:00 AM UTC
--       $$DELETE FROM public.notifications WHERE created_at < NOW() - INTERVAL '30 days'$$
--   );
--
-- Opción B: Crear una Supabase Edge Function y llamarla con un cron schedule
--           desde el panel de Supabase (Database → Functions → Scheduled):
--
--   CREATE OR REPLACE FUNCTION delete_old_notifications()
--   RETURNS void AS $$
--   BEGIN
--       DELETE FROM notifications WHERE created_at < NOW() - INTERVAL '30 days';
--   END;
--   $$ LANGUAGE plpgsql SECURITY DEFINER;
--
-- Descomenta y ejecuta según el método disponible en tu proyecto.

-- Para verificar retención manualmente:
-- SELECT COUNT(*) FROM notifications WHERE created_at < NOW() - INTERVAL '30 days';

-- =============================================================================
-- PARTE 6: FUNCIÓN RPC para marcar todas las notificaciones como leídas
-- =============================================================================
-- Más eficiente que múltiples updates individuales.

CREATE OR REPLACE FUNCTION mark_all_notifications_read(p_user_id UUID)
RETURNS void AS $$
BEGIN
    UPDATE notifications
    SET is_read = true,
        read_at = NOW()
    WHERE user_id = p_user_id
      AND is_read = false;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;

COMMENT ON FUNCTION mark_all_notifications_read IS 'Marca todas las notificaciones no leídas de un usuario como leídas';

COMMIT;

-- =============================================================================
-- VERIFICACIÓN (ejecutar por separado si quieres comprobar el estado)
-- =============================================================================
-- SELECT column_name, data_type FROM information_schema.columns
--   WHERE table_name = 'notifications' ORDER BY ordinal_position;
--
-- SELECT column_name, data_type FROM information_schema.columns
--   WHERE table_name = 'profiles' ORDER BY ordinal_position;
