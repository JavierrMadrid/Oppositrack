-- =============================================================================
-- OPPOSITRACK - MIGRACIÓN: Añadir trainer_id a profiles
-- =============================================================================
-- Descripción: Script de migración para añadir la columna trainer_id que permite
--              asignar un entrenador a los clientes
-- Versión: 1.2.0
-- Fecha: 2026-02-06
-- =============================================================================

-- Este script es idempotente - se puede ejecutar múltiples veces sin errores
-- Las operaciones verifican si la columna ya existe antes de crearla

BEGIN;

-- =============================================================================
-- 1. TABLA profiles: Añadir trainer_id
-- =============================================================================
-- Los clientes pueden tener un entrenador asignado
-- El entrenador debe ser un usuario con role='TRAINER'

DO $$
BEGIN
    -- Añadir columna trainer_id si no existe
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'profiles'
        AND column_name = 'trainer_id'
    ) THEN
        ALTER TABLE profiles
        ADD COLUMN trainer_id UUID REFERENCES profiles(id) ON DELETE SET NULL;

        COMMENT ON COLUMN profiles.trainer_id IS
            'Entrenador asignado al cliente (NULL si no tiene entrenador asignado)';

        -- Crear índice para mejorar rendimiento
        CREATE INDEX idx_profiles_trainer_id ON profiles(trainer_id);

        RAISE NOTICE 'Columna trainer_id añadida a profiles';
    ELSE
        RAISE NOTICE 'Columna trainer_id ya existe en profiles';
    END IF;
END $$;

-- =============================================================================
-- 2. Crear constraint para validar que trainer_id sea un TRAINER
-- =============================================================================
-- Solo usuarios con role='TRAINER' pueden ser asignados como entrenadores

DO $$
BEGIN
    -- Eliminar constraint antiguo si existe
    IF EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_name = 'check_trainer_role'
        AND table_name = 'profiles'
    ) THEN
        ALTER TABLE profiles DROP CONSTRAINT check_trainer_role;
    END IF;

    -- Añadir constraint para validar que el trainer_id sea un TRAINER
    -- Nota: Este constraint no se puede hacer directamente con CHECK
    -- porque requiere una subquery. Se validará a nivel de aplicación.

    RAISE NOTICE 'Validación de trainer_role se implementará a nivel de aplicación';
END $$;

-- =============================================================================
-- 3. Crear función para validar asignación de entrenador
-- =============================================================================
-- Esta función valida que:
-- 1. Solo usuarios CLIENT pueden tener trainer_id
-- 2. El trainer_id debe ser un usuario con role='TRAINER'

CREATE OR REPLACE FUNCTION validate_trainer_assignment()
RETURNS TRIGGER AS $$
BEGIN
    -- Si es un CLIENT con trainer_id asignado
    IF NEW.role = 'CLIENT' AND NEW.trainer_id IS NOT NULL THEN
        -- Verificar que el trainer_id sea un TRAINER
        IF NOT EXISTS (
            SELECT 1 FROM profiles
            WHERE id = NEW.trainer_id
            AND role = 'TRAINER'
        ) THEN
            RAISE EXCEPTION 'El trainer_id debe corresponder a un usuario con role=TRAINER';
        END IF;
    END IF;

    -- Si es un TRAINER, no puede tener trainer_id
    IF NEW.role = 'TRAINER' AND NEW.trainer_id IS NOT NULL THEN
        RAISE EXCEPTION 'Los usuarios con role=TRAINER no pueden tener un entrenador asignado';
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- =============================================================================
-- 4. Aplicar trigger de validación
-- =============================================================================

DROP TRIGGER IF EXISTS validate_trainer_assignment_trigger ON profiles;
CREATE TRIGGER validate_trainer_assignment_trigger
    BEFORE INSERT OR UPDATE ON profiles
    FOR EACH ROW
    EXECUTE FUNCTION validate_trainer_assignment();

-- =============================================================================
-- 5. Actualizar políticas RLS para trainer_id
-- =============================================================================
-- Los clientes pueden ver su entrenador asignado
-- Los entrenadores pueden ver la lista de sus clientes

-- Política: Los usuarios pueden leer perfiles de sus entrenadores
DROP POLICY IF EXISTS "Users can read their trainer profile" ON profiles;
CREATE POLICY "Users can read their trainer profile"
ON profiles FOR SELECT
TO authenticated
USING (
    -- Los usuarios pueden ver su propio perfil
    auth.uid() = id
    OR
    -- Los clientes pueden ver el perfil de su entrenador
    (
        role = 'TRAINER' AND
        id IN (
            SELECT trainer_id FROM profiles
            WHERE id = auth.uid()
        )
    )
    OR
    -- Los entrenadores pueden ver los perfiles de sus clientes
    (
        role = 'CLIENT' AND
        trainer_id = auth.uid()
    )
);

-- =============================================================================
-- 6. Índices adicionales para mejorar rendimiento
-- =============================================================================

-- Índice compuesto para búsquedas de clientes por entrenador
CREATE INDEX IF NOT EXISTS idx_profiles_trainer_role ON profiles(trainer_id, role)
WHERE role = 'CLIENT';

-- =============================================================================
-- RESUMEN DE CAMBIOS
-- =============================================================================

DO $$
BEGIN
    RAISE NOTICE '============================================';
    RAISE NOTICE 'MIGRACIÓN COMPLETADA EXITOSAMENTE';
    RAISE NOTICE '============================================';
    RAISE NOTICE 'Cambios aplicados:';
    RAISE NOTICE '1. profiles.trainer_id añadido';
    RAISE NOTICE '2. Función de validación creada';
    RAISE NOTICE '3. Trigger de validación aplicado';
    RAISE NOTICE '4. Políticas RLS actualizadas';
    RAISE NOTICE '5. Índices creados para mejor rendimiento';
    RAISE NOTICE '============================================';
    RAISE NOTICE 'INSTRUCCIONES:';
    RAISE NOTICE '- Solo usuarios CLIENT pueden tener trainer_id';
    RAISE NOTICE '- El trainer_id debe ser un usuario TRAINER válido';
    RAISE NOTICE '- Los clientes pueden ver el perfil de su entrenador';
    RAISE NOTICE '- Los entrenadores pueden ver los perfiles de sus clientes';
    RAISE NOTICE '============================================';
END $$;

COMMIT;
