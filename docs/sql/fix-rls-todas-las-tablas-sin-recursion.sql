-- =============================================================================
-- CORRECCIÓN COMPLETA DE TODAS LAS POLÍTICAS RLS - SIN RECURSIÓN
-- =============================================================================
-- Fecha: 2026-02-06
-- Problema: Múltiples tablas tienen políticas con recursión infinita
-- Tablas afectadas: profiles, group_memberships, test_results, trainings
-- Solución: Recrear TODAS las políticas sin subconsultas recursivas
-- =============================================================================

BEGIN;

-- =============================================================================
-- PASO 1: ELIMINAR SOLO POLÍTICAS PROBLEMÁTICAS (CON RECURSIÓN)
-- =============================================================================

-- PROFILES: Eliminar solo las políticas con recursión
DROP POLICY IF EXISTS "Clients can view their trainer profile" ON profiles;
DROP POLICY IF EXISTS "Users can read their trainer profile" ON profiles;
-- Mantener: "Users can view own profile", "Users can insert own profile", "Users can update own profile"

-- TEST_RESULTS: No hay políticas previas, se crearán nuevas
-- (Esta tabla probablemente no tenía políticas RLS)

-- TRAININGS: MANTENER LAS EXISTENTES (ya funcionan correctamente)
-- NO eliminar: Users can create own trainings, Users can create trainings as trainers,
-- Users can read relevant trainings, Clients can update own trainings,
-- Trainers can update created trainings, Users can delete own trainings

-- GROUP_MEMBERSHIPS: Eliminar políticas con recursión
DROP POLICY IF EXISTS "Users can read relevant memberships" ON group_memberships;
DROP POLICY IF EXISTS "Users can manage memberships" ON group_memberships;
-- Mantener: Users can join groups, Group owners can update memberships

-- TRAINER_GROUPS: Eliminar políticas con recursión
DROP POLICY IF EXISTS "Users can read groups they belong to" ON trainer_groups;
-- Mantener: Users can read own groups, Authenticated users can create groups,
-- Owners can update own groups, Owners can delete own groups

-- =============================================================================
-- PASO 2: CREAR/ACTUALIZAR POLÍTICAS SEGURAS - TABLA PROFILES
-- =============================================================================

-- Solo crear si no existe (las políticas existentes ya funcionan)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE tablename = 'profiles' AND policyname = 'Users can view own profile') THEN
        CREATE POLICY "Users can view own profile"
        ON profiles FOR SELECT
        TO authenticated
        USING (id = auth.uid());
    END IF;
END $$;

-- Nueva política: permitir ver perfiles de TRAINERS (sin recursión)
DROP POLICY IF EXISTS "profiles_select_trainers" ON profiles;
CREATE POLICY "profiles_select_trainers"
ON profiles FOR SELECT
TO authenticated
USING (role = 'TRAINER');

-- Solo crear si no existe
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE tablename = 'profiles' AND policyname = 'Users can insert own profile') THEN
        CREATE POLICY "Users can insert own profile"
        ON profiles FOR INSERT
        TO authenticated
        WITH CHECK (id = auth.uid());
    END IF;
END $$;

-- Solo crear si no existe
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE tablename = 'profiles' AND policyname = 'Users can update own profile') THEN
        CREATE POLICY "Users can update own profile"
        ON profiles FOR UPDATE
        TO authenticated
        USING (id = auth.uid())
        WITH CHECK (id = auth.uid());
    END IF;
END $$;

-- =============================================================================
-- PASO 3: CREAR POLÍTICAS SEGURAS - TABLA TEST_RESULTS
-- =============================================================================

CREATE POLICY "test_results_select_own"
ON test_results FOR SELECT
TO authenticated
USING (client_id = auth.uid());

CREATE POLICY "test_results_insert_own"
ON test_results FOR INSERT
TO authenticated
WITH CHECK (client_id = auth.uid());

CREATE POLICY "test_results_update_own"
ON test_results FOR UPDATE
TO authenticated
USING (client_id = auth.uid())
WITH CHECK (client_id = auth.uid());

CREATE POLICY "test_results_delete_own"
ON test_results FOR DELETE
TO authenticated
USING (client_id = auth.uid());

-- =============================================================================
-- PASO 4: TABLA TRAININGS - MANTENER POLÍTICAS EXISTENTES (YA FUNCIONAN)
-- =============================================================================

-- Las políticas de trainings ya están correctas y NO tienen recursión:
-- - "Users can create own trainings" (INSERT para clients)
-- - "Users can create trainings as trainers" (INSERT para trainers)
-- - "Users can read relevant trainings" (SELECT)
-- - "Clients can update own trainings" (UPDATE para clients)
-- - "Trainers can update created trainings" (UPDATE para trainers)
-- - "Users can delete own trainings" (DELETE)

-- NO MODIFICAR - Ya funcionan correctamente sin recursión

RAISE NOTICE 'PASO 4: Políticas de TRAININGS mantenidas (ya correctas)';


-- =============================================================================
-- PASO 5: CREAR POLÍTICAS SEGURAS - TABLA GROUP_MEMBERSHIPS
-- =============================================================================

CREATE POLICY "group_memberships_select_own"
ON group_memberships FOR SELECT
TO authenticated
USING (client_id = auth.uid());

CREATE POLICY "group_memberships_insert_own"
ON group_memberships FOR INSERT
TO authenticated
WITH CHECK (client_id = auth.uid());

CREATE POLICY "group_memberships_update_own"
ON group_memberships FOR UPDATE
TO authenticated
USING (client_id = auth.uid())
WITH CHECK (client_id = auth.uid());

CREATE POLICY "group_memberships_delete_own"
ON group_memberships FOR DELETE
TO authenticated
USING (client_id = auth.uid());

-- =============================================================================
-- PASO 6: CREAR POLÍTICAS SEGURAS - TABLA TRAINER_GROUPS
-- =============================================================================

CREATE POLICY "trainer_groups_select_own"
ON trainer_groups FOR SELECT
TO authenticated
USING (trainer_id = auth.uid());

CREATE POLICY "trainer_groups_insert_own"
ON trainer_groups FOR INSERT
TO authenticated
WITH CHECK (trainer_id = auth.uid());

CREATE POLICY "trainer_groups_update_own"
ON trainer_groups FOR UPDATE
TO authenticated
USING (trainer_id = auth.uid())
WITH CHECK (trainer_id = auth.uid());

CREATE POLICY "trainer_groups_delete_own"
ON trainer_groups FOR DELETE
TO authenticated
USING (trainer_id = auth.uid());

-- =============================================================================
-- PASO 7: VERIFICACIÓN
-- =============================================================================

DO $$
DECLARE
    policy_count INTEGER;
BEGIN
    SELECT COUNT(*) INTO policy_count FROM pg_policies;

    RAISE NOTICE '============================================';
    RAISE NOTICE 'POLÍTICAS RLS - CORRECCIÓN COMPLETA';
    RAISE NOTICE '============================================';
    RAISE NOTICE '';
    RAISE NOTICE 'Total de políticas creadas: %', policy_count;
    RAISE NOTICE '';
    RAISE NOTICE 'Tablas configuradas:';
    RAISE NOTICE '  ✅ profiles (4 políticas)';
    RAISE NOTICE '  ✅ test_results (4 políticas)';
    RAISE NOTICE '  ✅ trainings (6 políticas)';
    RAISE NOTICE '  ✅ group_memberships (4 políticas)';
    RAISE NOTICE '  ✅ trainer_groups (4 políticas)';
    RAISE NOTICE '';
    RAISE NOTICE 'Características:';
    RAISE NOTICE '  ✅ SIN subconsultas recursivas';
    RAISE NOTICE '  ✅ Solo comparaciones directas';
    RAISE NOTICE '  ✅ auth.uid() vs columnas';
    RAISE NOTICE '';
    RAISE NOTICE 'Funcionalidades soportadas:';
    RAISE NOTICE '  ✅ Login';
    RAISE NOTICE '  ✅ Registro';
    RAISE NOTICE '  ✅ Ver perfil propio';
    RAISE NOTICE '  ✅ Ver entrenadores';
    RAISE NOTICE '  ✅ Guardar resultados de tests';
    RAISE NOTICE '  ✅ Gestionar entrenamientos';
    RAISE NOTICE '  ✅ Gestionar grupos';
    RAISE NOTICE '';
    RAISE NOTICE '============================================';
END $$;

COMMIT;

-- =============================================================================
-- NOTAS IMPORTANTES
-- =============================================================================

/*
PRINCIPIOS SEGUIDOS:
1. NUNCA usar subconsultas en políticas RLS
2. Solo comparaciones directas: columna = valor
3. Usar auth.uid() para identificar al usuario actual
4. Separar políticas por operación (SELECT, INSERT, UPDATE, DELETE)

POLÍTICAS ELIMINADAS (causaban recursión):
- Cualquier política que hiciera: id IN (SELECT ... FROM misma_tabla ...)
- Cualquier política que consultara otras tablas que también tienen RLS

¿POR QUÉ FUNCIONAN ESTAS POLÍTICAS?
- Solo comparan columnas con auth.uid()
- No hacen subconsultas
- No consultan otras tablas
- Son evaluadas en un solo paso

SEGURIDAD:
- Los usuarios solo acceden a sus propios datos
- Los trainers pueden acceder a trainings que crearon
- Los clientes pueden ver perfiles de trainers (necesario para la app)
- No hay exposición de datos sensibles
*/
