-- =============================================================================
-- OPPOSITRACK - SCRIPT DE CONFIGURACIÓN COMPLETO Y UNIFICADO
-- =============================================================================
-- Descripción: Script único que configura toda la base de datos desde cero
-- Versión: 2.0.0 (Unificado)
-- Fecha: 2026-02-06
-- =============================================================================
--
-- IMPORTANTE: Este script reemplaza la ejecución individual de:
--   1. supabase-complete-schema.sql
--   2. supabase-initial-data.sql
--   3. migration-2026-02-05-add-missing-columns.sql
--   4. migration-2026-02-06-add-trainer-id.sql
--   5. fix-rls-completo-sin-recursion.sql
--   6. fix-update-opposition-rpc.sql
--
-- EJECUCIÓN:
--   - Si es una base de datos NUEVA: Ejecuta este script completo
--   - Si ya tienes datos: Usa los scripts individuales según necesites
--
-- =============================================================================

BEGIN;

-- =============================================================================
-- PARTE 1: EXTENSIONES Y CONFIGURACIÓN BÁSICA
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- =============================================================================
-- PARTE 2: FUNCIÓN AUXILIAR PARA updated_at
-- =============================================================================

CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- =============================================================================
-- PARTE 3: TABLAS PRINCIPALES
-- =============================================================================

-- -----------------------------------------------------------------------------
-- TABLA: profiles
-- -----------------------------------------------------------------------------
-- Almacena información adicional de usuarios más allá de auth.users
-- Incluye: opposition_id (migración 02-05) y trainer_id (migración 02-06)

CREATE TABLE IF NOT EXISTS profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    email TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL,
    role TEXT NOT NULL CHECK (role IN ('TRAINER', 'CLIENT')),
    subscription_type TEXT NOT NULL CHECK (subscription_type IN ('FREE', 'TRAINER_BASIC', 'TRAINER_PRO')),

    -- Columna añadida en migración 2026-02-05
    opposition_id UUID,  -- FK se añade después de crear opposition_types

    -- Columna añadida en migración 2026-02-06
    trainer_id UUID,  -- FK se añade después (self-reference)

    profile_image_url TEXT,
    phone_number TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    subscription_expires_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_profiles_email ON profiles(email);
CREATE INDEX IF NOT EXISTS idx_profiles_role ON profiles(role);
CREATE INDEX IF NOT EXISTS idx_profiles_opposition_id ON profiles(opposition_id);
CREATE INDEX IF NOT EXISTS idx_profiles_trainer_id ON profiles(trainer_id);
CREATE INDEX IF NOT EXISTS idx_profiles_trainer_role ON profiles(trainer_id, role) WHERE role = 'CLIENT';

CREATE TRIGGER update_profiles_updated_at
    BEFORE UPDATE ON profiles
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

COMMENT ON COLUMN profiles.opposition_id IS 'Oposición objetivo del cliente. NULL si no está configurada.';
COMMENT ON COLUMN profiles.trainer_id IS 'Entrenador asignado al cliente (NULL si no tiene entrenador asignado)';

-- -----------------------------------------------------------------------------
-- TABLA: opposition_types
-- -----------------------------------------------------------------------------
-- Define los tipos de oposiciones españolas disponibles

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

CREATE INDEX IF NOT EXISTS idx_opposition_types_category ON opposition_types(category);
CREATE INDEX IF NOT EXISTS idx_opposition_types_active ON opposition_types(active);

CREATE TRIGGER update_opposition_types_updated_at
    BEFORE UPDATE ON opposition_types
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- Ahora añadimos la FK de profiles.opposition_id
ALTER TABLE profiles
    ADD CONSTRAINT fk_profiles_opposition
    FOREIGN KEY (opposition_id) REFERENCES opposition_types(id) ON DELETE SET NULL;

-- -----------------------------------------------------------------------------
-- TABLA: physical_tests
-- -----------------------------------------------------------------------------
-- Define las pruebas físicas específicas de cada oposición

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

CREATE INDEX IF NOT EXISTS idx_physical_tests_opposition ON physical_tests(opposition_type_id);
CREATE INDEX IF NOT EXISTS idx_physical_tests_order ON physical_tests(order_index);

CREATE TRIGGER update_physical_tests_updated_at
    BEFORE UPDATE ON physical_tests
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- -----------------------------------------------------------------------------
-- TABLA: trainer_groups
-- -----------------------------------------------------------------------------
-- Grupos creados por entrenadores para gestionar clientes

CREATE TABLE IF NOT EXISTS trainer_groups (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    trainer_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    description TEXT,
    invitation_code TEXT NOT NULL UNIQUE,
    max_members INTEGER,
    opposition_type_id UUID REFERENCES opposition_types(id) ON DELETE SET NULL,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_trainer_groups_trainer ON trainer_groups(trainer_id);
CREATE INDEX IF NOT EXISTS idx_trainer_groups_invitation_code ON trainer_groups(invitation_code);
CREATE INDEX IF NOT EXISTS idx_trainer_groups_active ON trainer_groups(is_active);

CREATE TRIGGER update_trainer_groups_updated_at
    BEFORE UPDATE ON trainer_groups
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- -----------------------------------------------------------------------------
-- TABLA: group_memberships
-- -----------------------------------------------------------------------------
-- Relación entre clientes y grupos

CREATE TABLE IF NOT EXISTS group_memberships (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    group_id UUID NOT NULL REFERENCES trainer_groups(id) ON DELETE CASCADE,
    client_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    opposition_type_id UUID REFERENCES opposition_types(id) ON DELETE SET NULL,
    role TEXT NOT NULL DEFAULT 'MEMBER' CHECK (role IN ('MEMBER', 'CO_TRAINER')),
    status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE', 'REMOVED')),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    left_at TIMESTAMPTZ,
    UNIQUE(group_id, client_id)
);

CREATE INDEX IF NOT EXISTS idx_group_memberships_group ON group_memberships(group_id);
CREATE INDEX IF NOT EXISTS idx_group_memberships_client ON group_memberships(client_id);
CREATE INDEX IF NOT EXISTS idx_group_memberships_status ON group_memberships(status);

-- -----------------------------------------------------------------------------
-- TABLA: trainings
-- -----------------------------------------------------------------------------
-- Entrenamientos programados o realizados
-- Incluye: training_type y physical_test_id (migración 02-05)

CREATE TABLE IF NOT EXISTS trainings (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    client_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    trainer_id UUID REFERENCES profiles(id) ON DELETE SET NULL,
    group_id UUID REFERENCES trainer_groups(id) ON DELETE SET NULL,
    title TEXT NOT NULL,
    description TEXT,
    scheduled_date TIMESTAMPTZ NOT NULL,
    status TEXT NOT NULL DEFAULT 'SCHEDULED' CHECK (status IN (
        'SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'MISSED', 'CANCELLED'
    )),

    -- Columnas añadidas en migración 2026-02-05
    training_type TEXT NOT NULL DEFAULT 'FREE' CHECK (training_type IN ('FREE', 'TEST_SIMULATION')),
    physical_test_id UUID REFERENCES physical_tests(id) ON DELETE SET NULL,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMPTZ,

    -- Constraint: TEST_SIMULATION requiere physical_test_id
    CONSTRAINT check_training_type_consistency CHECK (
        (training_type = 'FREE') OR
        (training_type = 'TEST_SIMULATION' AND physical_test_id IS NOT NULL)
    )
);

CREATE INDEX IF NOT EXISTS idx_trainings_client ON trainings(client_id);
CREATE INDEX IF NOT EXISTS idx_trainings_trainer ON trainings(trainer_id);
CREATE INDEX IF NOT EXISTS idx_trainings_group ON trainings(group_id);
CREATE INDEX IF NOT EXISTS idx_trainings_status ON trainings(status);
CREATE INDEX IF NOT EXISTS idx_trainings_scheduled_date ON trainings(scheduled_date);
CREATE INDEX IF NOT EXISTS idx_trainings_training_type ON trainings(training_type);
CREATE INDEX IF NOT EXISTS idx_trainings_physical_test_id ON trainings(physical_test_id);

CREATE TRIGGER update_trainings_updated_at
    BEFORE UPDATE ON trainings
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

COMMENT ON COLUMN trainings.training_type IS 'FREE: entrenamiento personalizado. TEST_SIMULATION: simulación de prueba física.';
COMMENT ON COLUMN trainings.physical_test_id IS 'ID de la prueba física simulada (solo para training_type = TEST_SIMULATION).';

-- -----------------------------------------------------------------------------
-- TABLA: training_exercises
-- -----------------------------------------------------------------------------
-- Ejercicios específicos dentro de un entrenamiento

CREATE TABLE IF NOT EXISTS training_exercises (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    training_id UUID NOT NULL REFERENCES trainings(id) ON DELETE CASCADE,
    physical_test_id UUID NOT NULL REFERENCES physical_tests(id) ON DELETE CASCADE,
    sets INTEGER,
    repetitions INTEGER,
    duration_seconds INTEGER,
    distance_meters DECIMAL(8,2),
    notes TEXT,
    order_index INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_training_exercises_training ON training_exercises(training_id);
CREATE INDEX IF NOT EXISTS idx_training_exercises_physical_test ON training_exercises(physical_test_id);
CREATE INDEX IF NOT EXISTS idx_training_exercises_order ON training_exercises(order_index);

-- -----------------------------------------------------------------------------
-- TABLA: test_results
-- -----------------------------------------------------------------------------
-- Resultados de pruebas físicas realizadas

CREATE TABLE IF NOT EXISTS test_results (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    client_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    physical_test_id UUID NOT NULL REFERENCES physical_tests(id) ON DELETE CASCADE,
    training_id UUID REFERENCES trainings(id) ON DELETE SET NULL,
    value DECIMAL(10,2) NOT NULL,
    passed BOOLEAN NOT NULL,
    recorded_date TIMESTAMPTZ NOT NULL,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_test_results_client ON test_results(client_id);
CREATE INDEX IF NOT EXISTS idx_test_results_physical_test ON test_results(physical_test_id);
CREATE INDEX IF NOT EXISTS idx_test_results_training ON test_results(training_id);
CREATE INDEX IF NOT EXISTS idx_test_results_recorded_date ON test_results(recorded_date);

-- -----------------------------------------------------------------------------
-- TABLA: comments
-- -----------------------------------------------------------------------------
-- Comunicación entre entrenadores y clientes

CREATE TABLE IF NOT EXISTS comments (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    training_id UUID NOT NULL REFERENCES trainings(id) ON DELETE CASCADE,
    author_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    content TEXT NOT NULL,
    is_private BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_comments_training ON comments(training_id);
CREATE INDEX IF NOT EXISTS idx_comments_author ON comments(author_id);
CREATE INDEX IF NOT EXISTS idx_comments_created_at ON comments(created_at);

CREATE TRIGGER update_comments_updated_at
    BEFORE UPDATE ON comments
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- -----------------------------------------------------------------------------
-- TABLA: attachments
-- -----------------------------------------------------------------------------
-- Archivos adjuntos a entrenamientos

CREATE TABLE IF NOT EXISTS attachments (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    training_id UUID NOT NULL REFERENCES trainings(id) ON DELETE CASCADE,
    uploaded_by UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    file_name TEXT NOT NULL,
    file_url TEXT NOT NULL,
    file_size BIGINT,
    mime_type TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_attachments_training ON attachments(training_id);
CREATE INDEX IF NOT EXISTS idx_attachments_uploaded_by ON attachments(uploaded_by);

-- -----------------------------------------------------------------------------
-- TABLA: notifications
-- -----------------------------------------------------------------------------
-- Sistema de notificaciones

CREATE TABLE IF NOT EXISTS notifications (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    type TEXT NOT NULL CHECK (type IN (
        'TRAINING_ASSIGNED', 'TRAINING_UPDATED', 'TRAINING_COMPLETED',
        'COMMENT_ADDED', 'GROUP_INVITATION', 'TEST_RESULT_ADDED'
    )),
    title TEXT NOT NULL,
    message TEXT NOT NULL,
    related_entity_id UUID,
    read BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_notifications_user ON notifications(user_id);
CREATE INDEX IF NOT EXISTS idx_notifications_user_unread ON notifications(user_id, read) WHERE read = false;
CREATE INDEX IF NOT EXISTS idx_notifications_created_at ON notifications(created_at);

-- Ahora añadimos la FK self-reference de profiles.trainer_id
ALTER TABLE profiles
    ADD CONSTRAINT fk_profiles_trainer
    FOREIGN KEY (trainer_id) REFERENCES profiles(id) ON DELETE SET NULL;

-- =============================================================================
-- PARTE 4: TRIGGERS Y FUNCIONES DE VALIDACIÓN
-- =============================================================================

-- -----------------------------------------------------------------------------
-- Función: validate_trainer_assignment (migración 2026-02-06)
-- -----------------------------------------------------------------------------
-- Valida que solo CLIENTs puedan tener trainer_id y que sea un TRAINER válido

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

DROP TRIGGER IF EXISTS validate_trainer_assignment_trigger ON profiles;
CREATE TRIGGER validate_trainer_assignment_trigger
    BEFORE INSERT OR UPDATE ON profiles
    FOR EACH ROW
    EXECUTE FUNCTION validate_trainer_assignment();

-- -----------------------------------------------------------------------------
-- Función RPC: update_user_opposition
-- -----------------------------------------------------------------------------
-- Función segura para actualizar la oposición de un usuario

CREATE OR REPLACE FUNCTION update_user_opposition(
    user_id UUID,
    new_opposition_id UUID
)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    -- Verificar que el usuario está autenticado y es el propietario
    IF auth.uid() != user_id THEN
        RAISE EXCEPTION 'No autorizado para actualizar este perfil';
    END IF;

    -- Actualizar la oposición
    UPDATE profiles
    SET opposition_id = new_opposition_id,
        updated_at = NOW()
    WHERE id = user_id;
END;
$$;

-- =============================================================================
-- PARTE 5: ROW LEVEL SECURITY (RLS) - VERSIÓN SIN RECURSIÓN
-- =============================================================================

-- Habilitar RLS en todas las tablas
ALTER TABLE profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE opposition_types ENABLE ROW LEVEL SECURITY;
ALTER TABLE physical_tests ENABLE ROW LEVEL SECURITY;
ALTER TABLE trainer_groups ENABLE ROW LEVEL SECURITY;
ALTER TABLE group_memberships ENABLE ROW LEVEL SECURITY;
ALTER TABLE trainings ENABLE ROW LEVEL SECURITY;
ALTER TABLE training_exercises ENABLE ROW LEVEL SECURITY;
ALTER TABLE test_results ENABLE ROW LEVEL SECURITY;
ALTER TABLE comments ENABLE ROW LEVEL SECURITY;
ALTER TABLE attachments ENABLE ROW LEVEL SECURITY;
ALTER TABLE notifications ENABLE ROW LEVEL SECURITY;

-- Eliminar todas las políticas existentes de profiles para evitar recursión
DROP POLICY IF EXISTS "Users can read own profile" ON profiles;
DROP POLICY IF EXISTS "Users can insert own profile" ON profiles;
DROP POLICY IF EXISTS "Users can update own profile" ON profiles;
DROP POLICY IF EXISTS "Users can read their trainer profile" ON profiles;
DROP POLICY IF EXISTS "profiles_select_own" ON profiles;
DROP POLICY IF EXISTS "profiles_select_trainers" ON profiles;
DROP POLICY IF EXISTS "profiles_insert_own" ON profiles;
DROP POLICY IF EXISTS "profiles_update_own" ON profiles;

-- -----------------------------------------------------------------------------
-- Políticas de profiles (SIN RECURSIÓN)
-- -----------------------------------------------------------------------------

-- SELECT: Usuario puede leer su propio perfil
CREATE POLICY "profiles_select_own"
ON profiles FOR SELECT
TO authenticated
USING (id = auth.uid());

-- SELECT: Usuarios autenticados pueden leer perfiles de TRAINERs (datos "públicos")
CREATE POLICY "profiles_select_trainers"
ON profiles FOR SELECT
TO authenticated
USING (role = 'TRAINER');

-- INSERT: Usuario puede crear su propio perfil
CREATE POLICY "profiles_insert_own"
ON profiles FOR INSERT
TO authenticated
WITH CHECK (id = auth.uid());

-- UPDATE: Usuario puede actualizar su propio perfil
CREATE POLICY "profiles_update_own"
ON profiles FOR UPDATE
TO authenticated
USING (id = auth.uid());

-- -----------------------------------------------------------------------------
-- Políticas de opposition_types y physical_tests (lectura pública)
-- -----------------------------------------------------------------------------

DROP POLICY IF EXISTS "Everyone can read oppositions" ON opposition_types;
CREATE POLICY "Everyone can read oppositions"
ON opposition_types FOR SELECT
TO authenticated
USING (true);

DROP POLICY IF EXISTS "Everyone can read physical tests" ON physical_tests;
CREATE POLICY "Everyone can read physical tests"
ON physical_tests FOR SELECT
TO authenticated
USING (true);

-- -----------------------------------------------------------------------------
-- Políticas de trainings (simplificadas sin recursión)
-- -----------------------------------------------------------------------------

DROP POLICY IF EXISTS "trainer_create_for_group" ON trainings;
DROP POLICY IF EXISTS "trainer_create_individual" ON trainings;
DROP POLICY IF EXISTS "client_create_selfmanaged" ON trainings;
DROP POLICY IF EXISTS "trainings_select" ON trainings;
DROP POLICY IF EXISTS "trainings_update" ON trainings;
DROP POLICY IF EXISTS "trainings_delete" ON trainings;

-- CREATE: Trainers pueden crear entrenamientos si son el trainer_id
CREATE POLICY "trainer_create_trainings"
ON trainings FOR INSERT
TO authenticated
WITH CHECK (trainer_id = auth.uid());

-- CREATE: Clients pueden crear entrenamientos self-managed
CREATE POLICY "client_create_selfmanaged"
ON trainings FOR INSERT
TO authenticated
WITH CHECK (
    client_id = auth.uid() AND
    trainer_id IS NULL AND
    group_id IS NULL
);

-- SELECT: Ver entrenamientos propios (como client o trainer)
CREATE POLICY "trainings_select"
ON trainings FOR SELECT
TO authenticated
USING (
    client_id = auth.uid() OR
    trainer_id = auth.uid()
);

-- UPDATE: Solo el creador puede modificar
CREATE POLICY "trainings_update"
ON trainings FOR UPDATE
TO authenticated
USING (
    client_id = auth.uid() OR
    trainer_id = auth.uid()
);

-- DELETE: Solo el creador puede eliminar
CREATE POLICY "trainings_delete"
ON trainings FOR DELETE
TO authenticated
USING (
    client_id = auth.uid() OR
    trainer_id = auth.uid()
);

-- -----------------------------------------------------------------------------
-- Políticas de training_exercises
-- -----------------------------------------------------------------------------

DROP POLICY IF EXISTS "training_exercises_select" ON training_exercises;
DROP POLICY IF EXISTS "training_exercises_manage" ON training_exercises;

CREATE POLICY "training_exercises_select"
ON training_exercises FOR SELECT
TO authenticated
USING (
    training_id IN (
        SELECT id FROM trainings
        WHERE client_id = auth.uid() OR trainer_id = auth.uid()
    )
);

CREATE POLICY "training_exercises_manage"
ON training_exercises FOR ALL
TO authenticated
USING (
    training_id IN (
        SELECT id FROM trainings
        WHERE client_id = auth.uid() OR trainer_id = auth.uid()
    )
);

-- -----------------------------------------------------------------------------
-- Políticas de test_results
-- -----------------------------------------------------------------------------

DROP POLICY IF EXISTS "test_results_select" ON test_results;
DROP POLICY IF EXISTS "test_results_insert" ON test_results;
DROP POLICY IF EXISTS "test_results_update" ON test_results;
DROP POLICY IF EXISTS "test_results_delete" ON test_results;

CREATE POLICY "test_results_select"
ON test_results FOR SELECT
TO authenticated
USING (
    client_id = auth.uid() OR
    client_id IN (
        SELECT client_id FROM trainings WHERE trainer_id = auth.uid()
    )
);

CREATE POLICY "test_results_insert"
ON test_results FOR INSERT
TO authenticated
WITH CHECK (client_id = auth.uid());

CREATE POLICY "test_results_update"
ON test_results FOR UPDATE
TO authenticated
USING (client_id = auth.uid());

CREATE POLICY "test_results_delete"
ON test_results FOR DELETE
TO authenticated
USING (client_id = auth.uid());

-- -----------------------------------------------------------------------------
-- Políticas de trainer_groups
-- -----------------------------------------------------------------------------

DROP POLICY IF EXISTS "trainer_groups_select" ON trainer_groups;
DROP POLICY IF EXISTS "trainer_groups_insert" ON trainer_groups;
DROP POLICY IF EXISTS "trainer_groups_update" ON trainer_groups;
DROP POLICY IF EXISTS "trainer_groups_delete" ON trainer_groups;

CREATE POLICY "trainer_groups_select"
ON trainer_groups FOR SELECT
TO authenticated
USING (
    trainer_id = auth.uid() OR
    id IN (SELECT group_id FROM group_memberships WHERE client_id = auth.uid())
);

CREATE POLICY "trainer_groups_insert"
ON trainer_groups FOR INSERT
TO authenticated
WITH CHECK (trainer_id = auth.uid());

CREATE POLICY "trainer_groups_update"
ON trainer_groups FOR UPDATE
TO authenticated
USING (trainer_id = auth.uid());

CREATE POLICY "trainer_groups_delete"
ON trainer_groups FOR DELETE
TO authenticated
USING (trainer_id = auth.uid());

-- -----------------------------------------------------------------------------
-- Políticas de group_memberships
-- -----------------------------------------------------------------------------

DROP POLICY IF EXISTS "group_memberships_select" ON group_memberships;
DROP POLICY IF EXISTS "group_memberships_insert" ON group_memberships;
DROP POLICY IF EXISTS "group_memberships_update" ON group_memberships;
DROP POLICY IF EXISTS "group_memberships_delete" ON group_memberships;

CREATE POLICY "group_memberships_select"
ON group_memberships FOR SELECT
TO authenticated
USING (
    client_id = auth.uid() OR
    group_id IN (SELECT id FROM trainer_groups WHERE trainer_id = auth.uid())
);

CREATE POLICY "group_memberships_insert"
ON group_memberships FOR INSERT
TO authenticated
WITH CHECK (
    client_id = auth.uid() OR
    group_id IN (SELECT id FROM trainer_groups WHERE trainer_id = auth.uid())
);

CREATE POLICY "group_memberships_update"
ON group_memberships FOR UPDATE
TO authenticated
USING (
    group_id IN (SELECT id FROM trainer_groups WHERE trainer_id = auth.uid())
);

CREATE POLICY "group_memberships_delete"
ON group_memberships FOR DELETE
TO authenticated
USING (
    group_id IN (SELECT id FROM trainer_groups WHERE trainer_id = auth.uid())
);

-- -----------------------------------------------------------------------------
-- Políticas de comments
-- -----------------------------------------------------------------------------

DROP POLICY IF EXISTS "comments_select" ON comments;
DROP POLICY IF EXISTS "comments_insert" ON comments;
DROP POLICY IF EXISTS "comments_update" ON comments;
DROP POLICY IF EXISTS "comments_delete" ON comments;

CREATE POLICY "comments_select"
ON comments FOR SELECT
TO authenticated
USING (
    training_id IN (
        SELECT id FROM trainings
        WHERE client_id = auth.uid() OR trainer_id = auth.uid()
    )
);

CREATE POLICY "comments_insert"
ON comments FOR INSERT
TO authenticated
WITH CHECK (
    author_id = auth.uid() AND
    training_id IN (
        SELECT id FROM trainings
        WHERE client_id = auth.uid() OR trainer_id = auth.uid()
    )
);

CREATE POLICY "comments_update"
ON comments FOR UPDATE
TO authenticated
USING (author_id = auth.uid());

CREATE POLICY "comments_delete"
ON comments FOR DELETE
TO authenticated
USING (author_id = auth.uid());

-- -----------------------------------------------------------------------------
-- Políticas de attachments
-- -----------------------------------------------------------------------------

DROP POLICY IF EXISTS "attachments_select" ON attachments;
DROP POLICY IF EXISTS "attachments_insert" ON attachments;
DROP POLICY IF EXISTS "attachments_delete" ON attachments;

CREATE POLICY "attachments_select"
ON attachments FOR SELECT
TO authenticated
USING (
    training_id IN (
        SELECT id FROM trainings
        WHERE client_id = auth.uid() OR trainer_id = auth.uid()
    )
);

CREATE POLICY "attachments_insert"
ON attachments FOR INSERT
TO authenticated
WITH CHECK (
    uploaded_by = auth.uid() AND
    training_id IN (
        SELECT id FROM trainings
        WHERE client_id = auth.uid() OR trainer_id = auth.uid()
    )
);

CREATE POLICY "attachments_delete"
ON attachments FOR DELETE
TO authenticated
USING (uploaded_by = auth.uid());

-- -----------------------------------------------------------------------------
-- Políticas de notifications
-- -----------------------------------------------------------------------------

DROP POLICY IF EXISTS "notifications_select" ON notifications;
DROP POLICY IF EXISTS "notifications_update" ON notifications;
DROP POLICY IF EXISTS "notifications_delete" ON notifications;

CREATE POLICY "notifications_select"
ON notifications FOR SELECT
TO authenticated
USING (user_id = auth.uid());

CREATE POLICY "notifications_update"
ON notifications FOR UPDATE
TO authenticated
USING (user_id = auth.uid());

CREATE POLICY "notifications_delete"
ON notifications FOR DELETE
TO authenticated
USING (user_id = auth.uid());

-- =============================================================================
-- PARTE 6: DATOS INICIALES - OPOSICIONES ESPAÑOLAS
-- =============================================================================

-- Insertar oposiciones solo si no existen
INSERT INTO opposition_types (name, description, category, requirements, active)
VALUES
    ('Policía Nacional', 'Cuerpo Nacional de Policía', 'POLICE', 'Nacionalidad española, 18-65 años, Bachillerato o equivalente', true),
    ('Guardia Civil', 'Guardia Civil de España', 'CIVIL_GUARD', 'Nacionalidad española, 18-40 años, ESO o equivalente', true),
    ('Bomberos', 'Cuerpos de Bomberos', 'FIREFIGHTERS', 'Varía según convocatoria, generalmente 18-40 años', true),
    ('Policía Local', 'Policía Local / Municipal', 'LOCAL_POLICE', 'Nacionalidad española, 18-35 años, ESO o equivalente', true),
    ('Instituciones Penitenciarias', 'Funcionarios de prisiones', 'PRISON_OFFICER', 'Nacionalidad española, 18-65 años, ESO o equivalente', true),
    ('Ejército de Tierra', 'Fuerzas Armadas - Tierra', 'MILITARY', 'Nacionalidad española, 18-29 años, ESO o equivalente', true),
    ('Armada Española', 'Fuerzas Armadas - Armada', 'MILITARY', 'Nacionalidad española, 18-29 años, ESO o equivalente', true),
    ('Ejército del Aire', 'Fuerzas Armadas - Aire', 'MILITARY', 'Nacionalidad española, 18-29 años, ESO o equivalente', true),
    ('Policía Autonómica', 'Cuerpos de Policía Autonómica', 'POLICE', 'Varía según comunidad autónoma', true),
    ('Bomberos Forestales', 'Brigadas forestales y prevención', 'FIREFIGHTERS', 'Varía según convocatoria', true)
ON CONFLICT (name) DO NOTHING;

-- =============================================================================
-- RESUMEN FINAL
-- =============================================================================

DO $$
BEGIN
    RAISE NOTICE '============================================';
    RAISE NOTICE 'CONFIGURACIÓN COMPLETADA EXITOSAMENTE';
    RAISE NOTICE '============================================';
    RAISE NOTICE 'Base de datos Oppositrack configurada:';
    RAISE NOTICE '✅ Extensiones habilitadas';
    RAISE NOTICE '✅ Todas las tablas creadas';
    RAISE NOTICE '✅ Índices optimizados';
    RAISE NOTICE '✅ Triggers de validación activos';
    RAISE NOTICE '✅ RLS configurado sin recursión';
    RAISE NOTICE '✅ 10 oposiciones iniciales cargadas';
    RAISE NOTICE '============================================';
    RAISE NOTICE 'Versión: 2.0.0 (Unificado - 2026-02-06)';
    RAISE NOTICE '============================================';
END $$;

COMMIT;
