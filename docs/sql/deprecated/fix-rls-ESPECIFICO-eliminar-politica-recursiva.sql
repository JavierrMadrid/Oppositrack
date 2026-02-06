-- =============================================================================
-- FIX ESPECÍFICO: Eliminar política problemática de profiles
-- =============================================================================
-- Fecha: 2026-02-06
-- Problema identificado: "Users can read their trainer profile" causa recursión
-- Esta política consulta profiles dentro de profiles → bucle infinito
-- =============================================================================

BEGIN;

-- =============================================================================
-- 1. ELIMINAR LA POLÍTICA PROBLEMÁTICA
-- =============================================================================

DROP POLICY IF EXISTS "Users can read their trainer profile" ON profiles;

-- =============================================================================
-- 2. VERIFICAR QUE SE ELIMINÓ
-- =============================================================================

DO $$
DECLARE
    count_bad_policies INTEGER;
BEGIN
    SELECT COUNT(*) INTO count_bad_policies
    FROM pg_policies
    WHERE tablename = 'profiles'
    AND policyname = 'Users can read their trainer profile';

    IF count_bad_policies > 0 THEN
        RAISE EXCEPTION 'ERROR: La política problemática aún existe';
    END IF;

    RAISE NOTICE '✅ Política problemática eliminada correctamente';
END $$;

-- =============================================================================
-- 3. VERIFICAR POLÍTICAS RESTANTES DE PROFILES
-- =============================================================================

DO $$
DECLARE
    policy_record RECORD;
BEGIN
    RAISE NOTICE '';
    RAISE NOTICE '============================================';
    RAISE NOTICE 'POLÍTICAS RESTANTES EN PROFILES';
    RAISE NOTICE '============================================';

    FOR policy_record IN
        SELECT policyname, cmd
        FROM pg_policies
        WHERE tablename = 'profiles'
        ORDER BY policyname
    LOOP
        RAISE NOTICE '  ✅ %: %', policy_record.cmd, policy_record.policyname;
    END LOOP;

    RAISE NOTICE '============================================';
    RAISE NOTICE '';
    RAISE NOTICE 'IMPORTANTE:';
    RAISE NOTICE '  La funcionalidad de "leer perfil del entrenador" ahora';
    RAISE NOTICE '  debe implementarse en la capa de aplicación.';
    RAISE NOTICE '';
    RAISE NOTICE 'Si un CLIENT necesita ver el perfil de su TRAINER:';
    RAISE NOTICE '  1. La app obtiene user.trainer_id';
    RAISE NOTICE '  2. La app hace una query separada para ese perfil';
    RAISE NOTICE '  3. El TRAINER puede leer su propio perfil (auth.uid = id)';
    RAISE NOTICE '';
    RAISE NOTICE '✅ PROBLEMA DE RECURSIÓN INFINITA RESUELTO';
    RAISE NOTICE '============================================';
END $$;

COMMIT;

-- =============================================================================
-- 4. TEST (Opcional - Descomenta para probar)
-- =============================================================================

/*
-- Verificar que puedes leer tu propio perfil
SELECT id, email, name, role FROM profiles WHERE id = auth.uid();

-- Esto debe funcionar sin errores de recursión
*/
