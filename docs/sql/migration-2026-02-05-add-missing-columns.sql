- =============================================================================
-- OPPOSITRACK - MIGRACIÓN: Añadir columnas faltantes
-- =============================================================================
-- Descripción: Script de migración para añadir columnas faltantes en las tablas
--              existentes para alinearlas con el modelo de dominio actual
-- Versión: 1.1.0
-- Fecha: 2026-02-05
-- =============================================================================

-- Este script es idempotente - se puede ejecutar múltiples veces sin errores
-- Las operaciones verifican si la columna/tabla ya existe antes de crearla

BEGIN;

-- =============================================================================
-- 1. TABLA profiles: Añadir opposition_id
-- =============================================================================
-- Los clientes necesitan poder seleccionar su oposición objetivo

DO $$
BEGIN
    -- Añadir columna opposition_id si no existe
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'profiles'
        AND column_name = 'opposition_id'
    ) THEN
        ALTER TABLE profiles
        ADD COLUMN opposition_id UUID REFERENCES opposition_types(id) ON DELETE SET NULL;

        COMMENT ON COLUMN profiles.opposition_id IS
            'Oposición objetivo seleccionada por el cliente (NULL si no configurada)';

        -- Crear índice para mejorar rendimiento
        CREATE INDEX idx_profiles_opposition_id ON profiles(opposition_id);

        RAISE NOTICE 'Columna opposition_id añadida a profiles';
    ELSE
        RAISE NOTICE 'Columna opposition_id ya existe en profiles';
    END IF;
END $$;

-- =============================================================================
-- 2. TABLA trainings: Añadir training_type y physical_test_id
-- =============================================================================
-- Los entrenamientos necesitan distinguir entre FREE y TEST_SIMULATION

DO $$
BEGIN
    -- Añadir columna training_type si no existe
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'trainings'
        AND column_name = 'training_type'
    ) THEN
        ALTER TABLE trainings
        ADD COLUMN training_type TEXT NOT NULL DEFAULT 'FREE'
        CHECK (training_type IN ('FREE', 'TEST_SIMULATION'));

        COMMENT ON COLUMN trainings.training_type IS
            'Tipo de entrenamiento: FREE (libre) o TEST_SIMULATION (simulación de prueba)';

        -- Crear índice para mejorar rendimiento
        CREATE INDEX idx_trainings_training_type ON trainings(training_type);

        RAISE NOTICE 'Columna training_type añadida a trainings';
    ELSE
        RAISE NOTICE 'Columna training_type ya existe en trainings';
    END IF;

    -- Añadir columna physical_test_id si no existe
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'trainings'
        AND column_name = 'physical_test_id'
    ) THEN
        ALTER TABLE trainings
        ADD COLUMN physical_test_id UUID REFERENCES physical_tests(id) ON DELETE SET NULL;

        COMMENT ON COLUMN trainings.physical_test_id IS
            'Referencia a la prueba física para entrenamientos tipo TEST_SIMULATION';

        -- Crear índice para mejorar rendimiento
        CREATE INDEX idx_trainings_physical_test_id ON trainings(physical_test_id);

        RAISE NOTICE 'Columna physical_test_id añadida a trainings';
    ELSE
        RAISE NOTICE 'Columna physical_test_id ya existe en trainings';
    END IF;
END $$;

-- =============================================================================
-- 3. Actualizar restricción CHECK de trainings
-- =============================================================================
-- Asegurar que TEST_SIMULATION tenga physical_test_id

DO $$
BEGIN
    -- Eliminar constraint antiguo si existe
    IF EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_name = 'check_training_type_consistency'
        AND table_name = 'trainings'
    ) THEN
        ALTER TABLE trainings DROP CONSTRAINT check_training_type_consistency;
    END IF;

    -- Añadir nuevo constraint
    ALTER TABLE trainings
    ADD CONSTRAINT check_training_type_consistency
    CHECK (
        (training_type = 'FREE') OR
        (training_type = 'TEST_SIMULATION' AND physical_test_id IS NOT NULL)
    );

    RAISE NOTICE 'Constraint check_training_type_consistency aplicado';
END $$;

-- =============================================================================
-- 4. Verificar y crear tabla opposition_types si no existe
-- =============================================================================

CREATE TABLE IF NOT EXISTS opposition_types (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    name TEXT NOT NULL UNIQUE,
    description TEXT,
    category TEXT NOT NULL CHECK (category IN (
        'POLICE', 'FIREFIGHTERS', 'CIVIL_GUARD', 'MILITARY',
        'PRISON_OFFICER', 'LOCAL_POLICE', 'OTHER'
    )),
    image_url TEXT,
    requirements TEXT,
    active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Crear índices si no existen
CREATE INDEX IF NOT EXISTS idx_opposition_types_category ON opposition_types(category);
CREATE INDEX IF NOT EXISTS idx_opposition_types_active ON opposition_types(active);

-- Habilitar RLS
ALTER TABLE opposition_types ENABLE ROW LEVEL SECURITY;

-- Política para lectura pública
DROP POLICY IF EXISTS "Everyone can read oppositions" ON opposition_types;
CREATE POLICY "Everyone can read oppositions"
ON opposition_types FOR SELECT
TO authenticated
USING (true);

-- =============================================================================
-- 5. Verificar y crear tabla physical_tests si no existe
-- =============================================================================

CREATE TABLE IF NOT EXISTS physical_tests (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    opposition_type_id UUID NOT NULL REFERENCES opposition_types(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    description TEXT,
    measurement_unit TEXT NOT NULL CHECK (measurement_unit IN (
        'TIME', 'REPETITIONS', 'DISTANCE', 'POINTS', 'CENTIMETERS'
    )),
    passing_criteria JSONB NOT NULL,
    order_index INTEGER NOT NULL DEFAULT 0,
    is_eliminatory BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(opposition_type_id, name)
);

-- Crear índices si no existen
CREATE INDEX IF NOT EXISTS idx_physical_tests_opposition ON physical_tests(opposition_type_id);
CREATE INDEX IF NOT EXISTS idx_physical_tests_order ON physical_tests(order_index);

-- Habilitar RLS
ALTER TABLE physical_tests ENABLE ROW LEVEL SECURITY;

-- Política para lectura pública
DROP POLICY IF EXISTS "Everyone can read physical tests" ON physical_tests;
CREATE POLICY "Everyone can read physical tests"
ON physical_tests FOR SELECT
TO authenticated
USING (true);

-- =============================================================================
-- 6. Actualizar trigger de updated_at para nuevas tablas
-- =============================================================================

-- Función para actualizar updated_at
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Aplicar a opposition_types
DROP TRIGGER IF EXISTS update_opposition_types_updated_at ON opposition_types;
CREATE TRIGGER update_opposition_types_updated_at
    BEFORE UPDATE ON opposition_types
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- Aplicar a physical_tests
DROP TRIGGER IF EXISTS update_physical_tests_updated_at ON physical_tests;
CREATE TRIGGER update_physical_tests_updated_at
    BEFORE UPDATE ON physical_tests
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- =============================================================================
-- 7. Verificar integridad de datos existentes
-- =============================================================================

-- Actualizar entrenamientos existentes sin training_type
DO $$
BEGIN
    -- Si hay entrenamientos sin training_type, establecerlo como FREE
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'trainings'
        AND column_name = 'training_type'
    ) THEN
        UPDATE trainings
        SET training_type = 'FREE'
        WHERE training_type IS NULL;

        RAISE NOTICE 'Entrenamientos existentes actualizados con training_type = FREE';
    END IF;
END $$;

-- =============================================================================
-- 8. Añadir comentarios a las columnas para documentación
-- =============================================================================

COMMENT ON COLUMN profiles.opposition_id IS
    'Oposición objetivo del cliente. NULL si no está configurada.';

COMMENT ON COLUMN trainings.training_type IS
    'FREE: entrenamiento personalizado. TEST_SIMULATION: simulación de prueba física.';

COMMENT ON COLUMN trainings.physical_test_id IS
    'ID de la prueba física simulada (solo para training_type = TEST_SIMULATION).';

-- =============================================================================
-- RESUMEN DE CAMBIOS
-- =============================================================================

DO $$
BEGIN
    RAISE NOTICE '============================================';
    RAISE NOTICE 'MIGRACIÓN COMPLETADA EXITOSAMENTE';
    RAISE NOTICE '============================================';
    RAISE NOTICE 'Cambios aplicados:';
    RAISE NOTICE '1. profiles.opposition_id añadido';
    RAISE NOTICE '2. trainings.training_type añadido';
    RAISE NOTICE '3. trainings.physical_test_id añadido';
    RAISE NOTICE '4. Constraint de validación añadido';
    RAISE NOTICE '5. Tablas opposition_types y physical_tests verificadas';
    RAISE NOTICE '6. Índices creados para mejor rendimiento';
    RAISE NOTICE '7. Políticas RLS aplicadas';
    RAISE NOTICE '============================================';
END $$;

COMMIT;
