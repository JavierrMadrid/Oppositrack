-- ============================================================================
-- MIGRATION: Fix RLS Policies for Training Completion
-- Date: 2026-02-20
-- Description:
--   - Permite a los clientes actualizar el status de sus propios entrenamientos
--   - Soluciona el error "Error al actualizar entrenamiento" al completar
-- ============================================================================

BEGIN;

-- ============================================================================
-- 1. VERIFICAR POLÍTICAS ACTUALES
-- ============================================================================

-- Ver todas las políticas de la tabla trainings
SELECT
    schemaname,
    tablename,
    policyname,
    permissive,
    roles,
    cmd,
    qual,
    with_check
FROM pg_policies
WHERE tablename = 'trainings'
ORDER BY cmd, policyname;

-- ============================================================================
-- 2. ELIMINAR POLÍTICAS EXISTENTES (SI EXISTEN)
-- ============================================================================

-- Eliminar políticas antiguas o existentes para poder recrearlas
DROP POLICY IF EXISTS "Trainers can update created trainings" ON trainings;
DROP POLICY IF EXISTS "Clients can update own trainings" ON trainings;
DROP POLICY IF EXISTS "Trainers can update assigned trainings" ON trainings;

-- ============================================================================
-- 3. CREAR NUEVAS POLÍTICAS DE UPDATE
-- ============================================================================

-- Política 1: Los clientes pueden actualizar sus propios entrenamientos
-- (Para poder completar entrenamientos, cambiar status, etc.)
CREATE POLICY "Clients can update own trainings"
ON trainings FOR UPDATE
USING (client_id = auth.uid())
WITH CHECK (client_id = auth.uid());

COMMENT ON POLICY "Clients can update own trainings" ON trainings IS
'Permite a los clientes actualizar sus propios entrenamientos (cambiar status, completar, etc.)';

-- Política 2: Los entrenadores pueden actualizar entrenamientos que crearon
-- (Solo si trainer_id = auth.uid())
CREATE POLICY "Trainers can update assigned trainings"
ON trainings FOR UPDATE
USING (trainer_id = auth.uid())
WITH CHECK (trainer_id = auth.uid());

COMMENT ON POLICY "Trainers can update assigned trainings" ON trainings IS
'Permite a los entrenadores actualizar entrenamientos que asignaron a sus clientes';

-- ============================================================================
-- 4. VERIFICAR POLÍTICA DE SELECT (debe existir)
-- ============================================================================

-- Verificar que existe la política de lectura
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'trainings'
        AND policyname = 'Users can read relevant trainings'
    ) THEN
        -- Si no existe, la creamos
        EXECUTE 'CREATE POLICY "Users can read relevant trainings"
                 ON trainings FOR SELECT
                 USING (client_id = auth.uid() OR trainer_id = auth.uid())';

        RAISE NOTICE 'Política de SELECT creada';
    ELSE
        RAISE NOTICE 'Política de SELECT ya existe';
    END IF;
END $$;

-- ============================================================================
-- 5. VERIFICAR POLÍTICAS DE INSERT (deben existir)
-- ============================================================================

-- Los clientes pueden crear sus propios entrenamientos FREE
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'trainings'
        AND policyname = 'Users can create own trainings'
    ) THEN
        EXECUTE 'CREATE POLICY "Users can create own trainings"
                 ON trainings FOR INSERT
                 WITH CHECK (client_id = auth.uid() AND trainer_id IS NULL)';

        RAISE NOTICE 'Política INSERT para clientes creada';
    ELSE
        RAISE NOTICE 'Política INSERT para clientes ya existe';
    END IF;
END $$;

-- Los entrenadores pueden crear entrenamientos para sus clientes
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'trainings'
        AND policyname = 'Users can create trainings as trainers'
    ) THEN
        EXECUTE 'CREATE POLICY "Users can create trainings as trainers"
                 ON trainings FOR INSERT
                 WITH CHECK (trainer_id = auth.uid())';

        RAISE NOTICE 'Política INSERT para entrenadores creada';
    ELSE
        RAISE NOTICE 'Política INSERT para entrenadores ya existe';
    END IF;
END $$;

-- ============================================================================
-- 6. VERIFICAR POLÍTICA DE DELETE (debe existir)
-- ============================================================================

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'trainings'
        AND policyname = 'Users can delete own trainings'
    ) THEN
        EXECUTE 'CREATE POLICY "Users can delete own trainings"
                 ON trainings FOR DELETE
                 USING (client_id = auth.uid() OR trainer_id = auth.uid())';

        RAISE NOTICE 'Política DELETE creada';
    ELSE
        RAISE NOTICE 'Política DELETE ya existe';
    END IF;
END $$;

-- ============================================================================
-- 7. VERIFICACIÓN FINAL
-- ============================================================================

-- Mostrar todas las políticas de trainings después de los cambios
SELECT
    policyname,
    cmd,
    CASE
        WHEN cmd = 'SELECT' THEN 'Lectura'
        WHEN cmd = 'INSERT' THEN 'Creación'
        WHEN cmd = 'UPDATE' THEN 'Actualización'
        WHEN cmd = 'DELETE' THEN 'Eliminación'
    END as operacion,
    CASE
        WHEN policyname LIKE '%Client%' OR policyname LIKE '%own%' THEN 'Cliente'
        WHEN policyname LIKE '%Trainer%' THEN 'Entrenador'
        ELSE 'Ambos'
    END as quien_puede
FROM pg_policies
WHERE tablename = 'trainings'
ORDER BY cmd, policyname;

-- Contar políticas por operación
SELECT
    cmd as operacion,
    COUNT(*) as num_politicas
FROM pg_policies
WHERE tablename = 'trainings'
GROUP BY cmd
ORDER BY cmd;

COMMIT;

-- ============================================================================
-- PRUEBAS RECOMENDADAS (Ejecutar después del COMMIT)
-- ============================================================================

/*
-- Como CLIENTE (reemplaza 'client-uuid' con un UUID real de cliente):

-- 1. Verificar que puede leer sus entrenamientos
SELECT * FROM trainings WHERE client_id = auth.uid() LIMIT 5;

-- 2. Verificar que puede completar su entrenamiento
UPDATE trainings
SET status = 'COMPLETED',
    completed_at = NOW(),
    updated_at = NOW()
WHERE id = 'training-uuid-del-cliente'
AND client_id = auth.uid();

-- Como ENTRENADOR (reemplaza 'trainer-uuid' con un UUID real de entrenador):

-- 1. Verificar que puede leer entrenamientos que asignó
SELECT * FROM trainings WHERE trainer_id = auth.uid() LIMIT 5;

-- 2. Verificar que puede actualizar entrenamientos que asignó
UPDATE trainings
SET title = 'Título actualizado',
    updated_at = NOW()
WHERE id = 'training-uuid-del-entrenador'
AND trainer_id = auth.uid();
*/

-- ============================================================================
-- ROLLBACK (Si algo sale mal)
-- ============================================================================

/*
BEGIN;

-- Eliminar las nuevas políticas
DROP POLICY IF EXISTS "Clients can update own trainings" ON trainings;
DROP POLICY IF EXISTS "Trainers can update assigned trainings" ON trainings;

-- Restaurar política anterior (si la guardaste)
-- CREATE POLICY "Trainers can update created trainings" ...

COMMIT;
*/

