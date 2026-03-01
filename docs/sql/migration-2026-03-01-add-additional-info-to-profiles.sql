-- =============================================================================
-- MIGRATION: Añadir campo información adicional (additional_info) al perfil
-- =============================================================================
-- Fecha: 2026-03-01
-- Descripción: Añade la columna 'additional_info' a la tabla profiles para
--              que clientes puedan añadir información libre (lesiones, objetivos,
--              notas para el entrenador, etc.). Visible para el entrenador en la
--              pantalla de detalle del cliente.
-- =============================================================================

BEGIN;

-- Añadir columna additional_info (texto libre, sin restricciones de longitud rígida)
ALTER TABLE profiles
    ADD COLUMN IF NOT EXISTS additional_info TEXT;

COMMENT ON COLUMN profiles.additional_info IS
    'Información adicional libre del usuario. Puede incluir lesiones, objetivos, '
    'notas para el entrenador, etc. Visible para el entrenador asignado.';

-- Verificar resultado
DO $$
BEGIN
    RAISE NOTICE '====================================';
    RAISE NOTICE 'MIGRACIÓN COMPLETADA';
    RAISE NOTICE '====================================';
    RAISE NOTICE 'Columna profiles.additional_info añadida';
    RAISE NOTICE '====================================';
END $$;

COMMIT;
