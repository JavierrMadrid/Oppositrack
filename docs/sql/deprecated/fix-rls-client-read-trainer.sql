-- =============================================================================
-- SOLUCIÓN: Permitir que clientes lean el perfil de su entrenador
-- =============================================================================
-- Fecha: 2026-02-06
-- Problema: "List is empty" al cargar entrenador
-- Causa: Las políticas RLS no permiten al cliente leer el perfil del trainer
-- Solución: Añadir política que permita leer el perfil del trainer asignado
-- =============================================================================

BEGIN;

-- =============================================================================
-- PASO 1: Ver las políticas actuales de SELECT en profiles
-- =============================================================================

SELECT
    policyname,
    qual as using_condition
FROM pg_policies
WHERE tablename = 'profiles'
AND cmd = 'SELECT'
ORDER BY policyname;

-- =============================================================================
-- PASO 2: Añadir política para que clientes puedan leer su entrenador
-- =============================================================================

-- Eliminar política antigua si existe
DROP POLICY IF EXISTS "Clients can view their trainer profile" ON profiles;

-- Crear nueva política
CREATE POLICY "Clients can view their trainer profile"
ON profiles FOR SELECT
TO authenticated
USING (
    -- Pueden leer su propio perfil
    id = auth.uid()
    OR
    -- O pueden leer el perfil de su entrenador asignado
    (
        role = 'TRAINER'
        AND id IN (
            SELECT trainer_id
            FROM profiles
            WHERE id = auth.uid()
            AND trainer_id IS NOT NULL
        )
    )
);

-- =============================================================================
-- PASO 3: Verificación
-- =============================================================================

-- Ver todas las políticas de SELECT después de añadir la nueva
SELECT
    policyname,
    qual as using_condition
FROM pg_policies
WHERE tablename = 'profiles'
AND cmd = 'SELECT'
ORDER BY policyname;

COMMIT;

-- =============================================================================
-- PASO 4: Testing
-- =============================================================================

-- Probar que el cliente puede leer su entrenador
-- (Ejecutar esto como el cliente: client@test.com)
/*
-- Esto debería devolver el perfil del entrenador
SELECT id, email, name, role
FROM profiles
WHERE id = '18a1bbc9-cfb8-4aed-b0dc-c32212eb5572';

-- Esto debería devolver 1 fila
*/

-- =============================================================================
-- PASO 5: Mensaje de confirmación
-- =============================================================================

DO $$
BEGIN
    RAISE NOTICE '============================================';
    RAISE NOTICE 'POLÍTICA RLS AÑADIDA EXITOSAMENTE';
    RAISE NOTICE '============================================';
    RAISE NOTICE '';
    RAISE NOTICE 'Los clientes ahora pueden:';
    RAISE NOTICE '  ✅ Leer su propio perfil';
    RAISE NOTICE '  ✅ Leer el perfil de su entrenador asignado';
    RAISE NOTICE '';
    RAISE NOTICE 'Próximo paso:';
    RAISE NOTICE '  1. Reiniciar la aplicación';
    RAISE NOTICE '  2. Login como cliente';
    RAISE NOTICE '  3. Ir a Perfil → Mi Entrenador';
    RAISE NOTICE '  4. Verificar que aparece el nombre del entrenador';
    RAISE NOTICE '';
    RAISE NOTICE '============================================';
END $$;
