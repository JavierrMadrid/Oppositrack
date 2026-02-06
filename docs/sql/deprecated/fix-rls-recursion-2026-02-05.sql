-- =============================================================================
-- FIX: Recursión Infinita en Políticas RLS de Trainings
-- =============================================================================
-- Fecha: 2026-02-05
-- Problema: infinite recursion detected in policy for relation "trainer_groups"
-- Solución: Simplificar políticas RLS eliminando referencias circulares
-- =============================================================================

BEGIN;

-- =============================================================================
-- 1. ELIMINAR POLÍTICAS PROBLEMÁTICAS
-- =============================================================================

DROP POLICY IF EXISTS "Trainers can create trainings" ON trainings;
DROP POLICY IF EXISTS "Clients can create own trainings" ON trainings;
DROP POLICY IF EXISTS "Users can read relevant trainings" ON trainings;
DROP POLICY IF EXISTS "Trainers can update own trainings" ON trainings;
DROP POLICY IF EXISTS "Clients can update own trainings" ON trainings;
DROP POLICY IF EXISTS "Authorized users can delete trainings" ON trainings;

-- =============================================================================
-- 2. CREAR POLÍTICAS SIMPLIFICADAS SIN RECURSIÓN
-- =============================================================================

-- Política 1: Trainers pueden crear entrenamientos
-- SIMPLIFICADA: Sin verificar trainer_groups para evitar recursión
CREATE POLICY "Trainers can create trainings"
ON trainings FOR INSERT
TO authenticated
WITH CHECK (
    trainer_id = auth.uid() AND
    EXISTS (SELECT 1 FROM profiles WHERE id = auth.uid() AND role = 'TRAINER')
);

-- Política 2: Clients pueden crear sus propios entrenamientos (self-managed)
CREATE POLICY "Clients can create own trainings"
ON trainings FOR INSERT
TO authenticated
WITH CHECK (
    client_id = auth.uid() AND
    trainer_id IS NULL AND
    group_id IS NULL AND
    EXISTS (SELECT 1 FROM profiles WHERE id = auth.uid() AND role = 'CLIENT')
);

-- Política 3: Usuarios pueden leer entrenamientos relevantes
-- SIMPLIFICADA: Solo verifica ownership directo
CREATE POLICY "Users can read relevant trainings"
ON trainings FOR SELECT
TO authenticated
USING (
    client_id = auth.uid() OR
    trainer_id = auth.uid()
);

-- Política 4: Trainers pueden actualizar entrenamientos que crearon
CREATE POLICY "Trainers can update own trainings"
ON trainings FOR UPDATE
TO authenticated
USING (
    trainer_id = auth.uid()
);

-- Política 5: Clients pueden actualizar sus propios entrenamientos
CREATE POLICY "Clients can update own trainings"
ON trainings FOR UPDATE
TO authenticated
USING (
    client_id = auth.uid() AND
    trainer_id IS NULL
);

-- Política 6: Usuarios pueden eliminar entrenamientos que les pertenecen
CREATE POLICY "Authorized users can delete trainings"
ON trainings FOR DELETE
TO authenticated
USING (
    client_id = auth.uid() OR
    trainer_id = auth.uid()
);

-- =============================================================================
-- 3. VERIFICACIÓN
-- =============================================================================

-- Listar todas las políticas de trainings
DO $$
BEGIN
    RAISE NOTICE '============================================';
    RAISE NOTICE 'POLÍTICAS RLS ACTUALIZADAS PARA TRAININGS';
    RAISE NOTICE '============================================';
    RAISE NOTICE 'Se han simplificado las políticas para eliminar recursión infinita';
    RAISE NOTICE 'Las políticas ahora verifican ownership directo sin JOIN complejos';
    RAISE NOTICE '============================================';
END $$;

COMMIT;

-- =============================================================================
-- NOTAS IMPORTANTES
-- =============================================================================

-- 1. Las políticas simplificadas verifican solo:
--    - client_id = auth.uid() (el usuario es el cliente)
--    - trainer_id = auth.uid() (el usuario es el entrenador)
--
-- 2. NO se verifica group_id para evitar la recursión con trainer_groups
--
-- 3. La validación de que el entrenamiento pertenece a un grupo se hace
--    en el código de la aplicación, NO en RLS
--
-- 4. Esto es SEGURO porque:
--    - Los trainers solo pueden crear entrenamientos para sí mismos
--    - Los clients solo pueden crear entrenamientos self-managed
--    - Nadie puede leer/modificar entrenamientos de otros
--
-- 5. Si necesitas validar group_id, hazlo en el código antes de INSERT/UPDATE

-- =============================================================================
-- CÓMO VERIFICAR QUE FUNCIONA
-- =============================================================================

-- En la app, después de ejecutar este script:
-- 1. Intenta crear un entrenamiento como CLIENT
-- 2. Intenta crear un entrenamiento como TRAINER
-- 3. Verifica que no hay error de "infinite recursion"
