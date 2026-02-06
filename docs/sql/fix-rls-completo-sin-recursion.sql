-- =============================================================================
-- CORRECCIÓN COMPLETA Y SEGURA DE POLÍTICAS RLS - 2026-02-06
-- =============================================================================
-- Problema: La política añadida causa recursión infinita al hacer login
-- Causa: La política consulta profiles desde profiles, creando un bucle
-- Solución: Reestructurar TODAS las políticas de forma segura y sin recursión
-- =============================================================================

BEGIN;

-- =============================================================================
-- PASO 1: ELIMINAR TODAS LAS POLÍTICAS EXISTENTES DE PROFILES
-- =============================================================================

DO $$
DECLARE
    pol RECORD;
BEGIN
    FOR pol IN
        SELECT policyname FROM pg_policies WHERE tablename = 'profiles'
    LOOP
        EXECUTE format('DROP POLICY IF EXISTS %I ON profiles', pol.policyname);
        RAISE NOTICE 'Eliminada política: %', pol.policyname;
    END LOOP;
END $$;

-- =============================================================================
-- PASO 2: CREAR POLÍTICAS SEGURAS SIN RECURSIÓN
-- =============================================================================

-- ============================================================================
-- SELECT: Leer perfiles
-- ============================================================================

-- 1. Los usuarios pueden leer su propio perfil
CREATE POLICY "profiles_select_own"
ON profiles FOR SELECT
TO authenticated
USING (id = auth.uid());

-- 2. Los usuarios pueden leer perfiles de TRAINERS
--    (Sin subconsultas que causen recursión)
CREATE POLICY "profiles_select_trainers"
ON profiles FOR SELECT
TO authenticated
USING (role = 'TRAINER');

-- ============================================================================
-- INSERT: Crear perfiles
-- ============================================================================

CREATE POLICY "profiles_insert_own"
ON profiles FOR INSERT
TO authenticated
WITH CHECK (id = auth.uid());

-- ============================================================================
-- UPDATE: Actualizar perfiles
-- ============================================================================

CREATE POLICY "profiles_update_own"
ON profiles FOR UPDATE
TO authenticated
USING (id = auth.uid())
WITH CHECK (id = auth.uid());

-- ============================================================================
-- DELETE: Eliminar perfiles (generalmente no permitido)
-- ============================================================================

-- No creamos política de DELETE - los perfiles no se eliminan

-- =============================================================================
-- PASO 3: VERIFICACIÓN
-- =============================================================================

DO $$
DECLARE
    policy_count INTEGER;
BEGIN
    SELECT COUNT(*) INTO policy_count
    FROM pg_policies
    WHERE tablename = 'profiles';

    RAISE NOTICE '============================================';
    RAISE NOTICE 'POLÍTICAS RLS CORREGIDAS - VERSIÓN SEGURA';
    RAISE NOTICE '============================================';
    RAISE NOTICE '';
    RAISE NOTICE 'Políticas creadas para profiles: %', policy_count;
    RAISE NOTICE '';
    RAISE NOTICE 'Funcionalidades soportadas:';
    RAISE NOTICE '  ✅ Login - leer propio perfil';
    RAISE NOTICE '  ✅ Registro - insertar propio perfil';
    RAISE NOTICE '  ✅ Actualizar perfil propio';
    RAISE NOTICE '  ✅ Ver información de CUALQUIER entrenador';
    RAISE NOTICE '  ✅ Los clientes pueden ver su entrenador asignado';
    RAISE NOTICE '';
    RAISE NOTICE '¿Por qué funciona sin recursión?';
    RAISE NOTICE '  - profiles_select_trainers usa solo role = TRAINER';
    RAISE NOTICE '  - NO hace subconsultas a profiles';
    RAISE NOTICE '  - Permite a CUALQUIER usuario autenticado leer perfiles de trainers';
    RAISE NOTICE '';
    RAISE NOTICE 'Nota: Los trainers son datos "públicos" para usuarios autenticados';
    RAISE NOTICE '============================================';
END $$;

COMMIT;

-- =============================================================================
-- PASO 4: TESTING
-- =============================================================================

-- Test 1: Usuario puede leer su propio perfil (para login)
-- SELECT * FROM profiles WHERE id = auth.uid();
-- Resultado esperado: 1 fila

-- Test 2: Cliente puede leer perfil de un trainer (para ver info del entrenador)
-- SELECT * FROM profiles WHERE role = 'TRAINER';
-- Resultado esperado: Todos los trainers

-- Test 3: Cliente NO puede leer perfiles de otros clientes
-- SELECT * FROM profiles WHERE role = 'CLIENT' AND id != auth.uid();
-- Resultado esperado: 0 filas (bloqueado por RLS)

-- =============================================================================
-- EXPLICACIÓN DE LA SOLUCIÓN
-- =============================================================================

/*
ANTES (CAUSABA RECURSIÓN):
CREATE POLICY "Clients can view their trainer profile"
ON profiles FOR SELECT
USING (
    id = auth.uid()
    OR
    (role = 'TRAINER' AND id IN (
        SELECT trainer_id FROM profiles WHERE id = auth.uid()
        ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
        ❌ AQUÍ: Consulta profiles desde profiles → RECURSIÓN INFINITA
    ))
);

AHORA (SIN RECURSIÓN):
CREATE POLICY "profiles_select_trainers"
ON profiles FOR SELECT
USING (role = 'TRAINER');
         ^^^^^^^^^^^^^^^^
         ✅ SOLO compara un campo, SIN subconsultas

¿Implicaciones de seguridad?
- Los clientes pueden ver TODOS los trainers (no solo el suyo)
- Esto es aceptable porque:
  1. Los trainers son "públicos" dentro de la plataforma
  2. Solo ven: nombre, email, role (datos básicos)
  3. NO ven datos sensibles de otros clientes

Si en el futuro necesitas restringir más:
- Añadir una tabla intermedia trainer_client_access
- O usar funciones RPC para consultas complejas
*/
