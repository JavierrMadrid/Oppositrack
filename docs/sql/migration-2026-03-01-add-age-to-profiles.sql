-- =============================================================================
-- MIGRATION: Añadir campo edad (age) al perfil de usuario
-- =============================================================================
-- Fecha: 2026-03-01
-- Descripción: Añade la columna 'age' a la tabla profiles para que sirva
--              como condicionante de los valores mínimos de las pruebas
--              físicas junto con el género, igual que funciona gender.
--              Los valores de passing_criteria en physical_tests pueden
--              incluir un array ageRanges dentro de male/female para
--              definir umbrales diferenciados por tramo de edad.
-- =============================================================================

BEGIN;

-- Añadir columna age (edad del usuario, entre 14 y 80 años)
ALTER TABLE profiles
    ADD COLUMN IF NOT EXISTS age INTEGER
    CHECK (age IS NULL OR (age >= 14 AND age <= 80));

CREATE INDEX IF NOT EXISTS idx_profiles_age ON profiles(age);

COMMENT ON COLUMN profiles.age IS
    'Edad del usuario en años. Usada junto con gender para determinar '
    'los criterios de aprobación de pruebas físicas. '
    'Rango válido: 14-80. NULL si no está configurada.';

-- Verificar resultado
DO $$
BEGIN
    RAISE NOTICE '====================================';
    RAISE NOTICE 'MIGRACIÓN COMPLETADA';
    RAISE NOTICE '====================================';
    RAISE NOTICE 'Columna profiles.age añadida';
    RAISE NOTICE 'Rango válido: 14-80 años';
    RAISE NOTICE '====================================';
END $$;

COMMIT;
