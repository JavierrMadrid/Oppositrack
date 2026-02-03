-- =============================================================================
-- OPPOSITRACK - ESQUEMA COMPLETO DE BASE DE DATOS
-- =============================================================================
-- Descripción: Script completo para crear todas las tablas, políticas RLS,
--              triggers y datos iniciales para la aplicación Oppositrack
-- Versión: 1.0.0
-- Fecha: 2026-02-03
-- =============================================================================

-- Habilitar extensiones necesarias
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- =============================================================================
-- TABLA: profiles (YA EXISTE - Actualizar si es necesario)
-- =============================================================================
-- Almacena información adicional de usuarios más allá de auth.users
-- =============================================================================

-- Si la tabla ya existe, agregar columnas faltantes (si las hay)
-- Si no existe, crearla completa

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'profiles') THEN
        CREATE TABLE profiles (
            id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
            email TEXT NOT NULL UNIQUE,
            name TEXT NOT NULL,
            role TEXT NOT NULL CHECK (role IN ('TRAINER', 'CLIENT')),
            subscription_type TEXT NOT NULL CHECK (subscription_type IN ('FREE', 'TRAINER_BASIC', 'TRAINER_PRO')),
            profile_image_url TEXT,
            phone_number TEXT,
            created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
            updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
            subscription_expires_at TIMESTAMPTZ
        );

        CREATE INDEX idx_profiles_email ON profiles(email);
        CREATE INDEX idx_profiles_role ON profiles(role);
    END IF;
END $$;

-- =============================================================================
-- TABLA: opposition_types
-- =============================================================================
-- Define los tipos de oposiciones españolas disponibles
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
    requirements TEXT, -- Requisitos generales (edad, estudios, etc.)
    active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_opposition_types_category ON opposition_types(category);
CREATE INDEX idx_opposition_types_active ON opposition_types(active);

-- =============================================================================
-- TABLA: physical_tests
-- =============================================================================
-- Define las pruebas físicas específicas de cada oposición
-- =============================================================================

CREATE TABLE IF NOT EXISTS physical_tests (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    opposition_type_id UUID NOT NULL REFERENCES opposition_types(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    description TEXT,
    measurement_unit TEXT NOT NULL CHECK (measurement_unit IN (
        'TIME', 'REPETITIONS', 'DISTANCE', 'POINTS', 'CENTIMETERS'
    )),

    -- Criterios de aprobación (JSON para flexibilidad por género)
    -- Estructura: { "male": { "min": 10, "max": null }, "female": { "min": 8, "max": null } }
    passing_criteria JSONB NOT NULL,

    -- Orden de la prueba en la secuencia
    order_index INTEGER NOT NULL DEFAULT 0,

    -- Si la prueba es eliminatoria
    is_eliminatory BOOLEAN NOT NULL DEFAULT false,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    UNIQUE(opposition_type_id, name)
);

CREATE INDEX idx_physical_tests_opposition ON physical_tests(opposition_type_id);
CREATE INDEX idx_physical_tests_order ON physical_tests(order_index);

-- =============================================================================
-- TABLA: trainer_groups
-- =============================================================================
-- Grupos creados por entrenadores para gestionar clientes
-- =============================================================================

CREATE TABLE IF NOT EXISTS trainer_groups (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    trainer_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    description TEXT,

    -- Código único para invitaciones (6 caracteres alfanuméricos)
    invitation_code TEXT NOT NULL UNIQUE,

    -- Límite de miembros (NULL = ilimitado)
    max_members INTEGER,

    -- Oposición objetivo del grupo (opcional, puede ser mixto)
    opposition_type_id UUID REFERENCES opposition_types(id) ON DELETE SET NULL,

    -- Estado del grupo
    is_active BOOLEAN NOT NULL DEFAULT true,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT check_trainer_role CHECK (
        EXISTS (
            SELECT 1 FROM profiles
            WHERE id = trainer_id AND role = 'TRAINER'
        )
    )
);

CREATE INDEX idx_trainer_groups_trainer ON trainer_groups(trainer_id);
CREATE INDEX idx_trainer_groups_invitation_code ON trainer_groups(invitation_code);
CREATE INDEX idx_trainer_groups_active ON trainer_groups(is_active);

-- =============================================================================
-- TABLA: group_memberships
-- =============================================================================
-- Relación entre clientes y grupos
-- =============================================================================

CREATE TABLE IF NOT EXISTS group_memberships (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    group_id UUID NOT NULL REFERENCES trainer_groups(id) ON DELETE CASCADE,
    client_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,

    -- Oposición objetivo del cliente (puede diferir del grupo)
    opposition_type_id UUID REFERENCES opposition_types(id) ON DELETE SET NULL,

    -- Rol dentro del grupo
    role TEXT NOT NULL DEFAULT 'MEMBER' CHECK (role IN ('MEMBER', 'CO_TRAINER')),

    -- Estado de la membresía
    status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE', 'REMOVED')),

    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    left_at TIMESTAMPTZ,

    UNIQUE(group_id, client_id),

    CONSTRAINT check_client_role CHECK (
        EXISTS (
            SELECT 1 FROM profiles
            WHERE id = client_id AND role = 'CLIENT'
        )
    )
);

CREATE INDEX idx_group_memberships_group ON group_memberships(group_id);
CREATE INDEX idx_group_memberships_client ON group_memberships(client_id);
CREATE INDEX idx_group_memberships_status ON group_memberships(status);

-- =============================================================================
-- TABLA: trainings
-- =============================================================================
-- Entrenamientos programados o realizados
-- =============================================================================

CREATE TABLE IF NOT EXISTS trainings (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),

    -- Cliente al que se asigna el entrenamiento
    client_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,

    -- Entrenador que creó el entrenamiento (NULL si auto-creado por cliente)
    trainer_id UUID REFERENCES profiles(id) ON DELETE SET NULL,

    -- Grupo al que pertenece (NULL si entrenamiento individual)
    group_id UUID REFERENCES trainer_groups(id) ON DELETE SET NULL,

    -- Información del entrenamiento
    title TEXT NOT NULL,
    description TEXT,

    -- Fecha programada
    scheduled_date TIMESTAMPTZ NOT NULL,

    -- Estado del entrenamiento
    status TEXT NOT NULL DEFAULT 'SCHEDULED' CHECK (status IN (
        'SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'MISSED', 'CANCELLED'
    )),

    -- Timestamps
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMPTZ,

    CONSTRAINT check_client_role_training CHECK (
        EXISTS (
            SELECT 1 FROM profiles
            WHERE id = client_id AND role = 'CLIENT'
        )
    ),
    CONSTRAINT check_trainer_role_training CHECK (
        trainer_id IS NULL OR EXISTS (
            SELECT 1 FROM profiles
            WHERE id = trainer_id AND role = 'TRAINER'
        )
    )
);

CREATE INDEX idx_trainings_client ON trainings(client_id);
CREATE INDEX idx_trainings_trainer ON trainings(trainer_id);
CREATE INDEX idx_trainings_group ON trainings(group_id);
CREATE INDEX idx_trainings_status ON trainings(status);
CREATE INDEX idx_trainings_scheduled_date ON trainings(scheduled_date);

-- =============================================================================
-- TABLA: training_exercises
-- =============================================================================
-- Ejercicios específicos dentro de un entrenamiento
-- =============================================================================

CREATE TABLE IF NOT EXISTS training_exercises (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    training_id UUID NOT NULL REFERENCES trainings(id) ON DELETE CASCADE,
    physical_test_id UUID NOT NULL REFERENCES physical_tests(id) ON DELETE CASCADE,

    -- Objetivo del ejercicio
    target_value DECIMAL(10,2),

    -- Series y repeticiones
    sets INTEGER,
    repetitions INTEGER,

    -- Notas del entrenador
    notes TEXT,

    -- Orden dentro del entrenamiento
    order_index INTEGER NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_training_exercises_training ON training_exercises(training_id);
CREATE INDEX idx_training_exercises_physical_test ON training_exercises(physical_test_id);

-- =============================================================================
-- TABLA: test_results
-- =============================================================================
-- Resultados de pruebas físicas registrados por clientes
-- =============================================================================

CREATE TABLE IF NOT EXISTS test_results (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    client_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    physical_test_id UUID NOT NULL REFERENCES physical_tests(id) ON DELETE CASCADE,

    -- Entrenamiento asociado (NULL si es prueba independiente)
    training_id UUID REFERENCES trainings(id) ON DELETE SET NULL,

    -- Valor logrado
    value DECIMAL(10,2) NOT NULL,

    -- ¿Aprobó la prueba según los criterios?
    passed BOOLEAN NOT NULL,

    -- Fecha del resultado
    recorded_date TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    -- Notas del cliente
    notes TEXT,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT check_client_role_test_result CHECK (
        EXISTS (
            SELECT 1 FROM profiles
            WHERE id = client_id AND role = 'CLIENT'
        )
    )
);

CREATE INDEX idx_test_results_client ON test_results(client_id);
CREATE INDEX idx_test_results_physical_test ON test_results(physical_test_id);
CREATE INDEX idx_test_results_training ON test_results(training_id);
CREATE INDEX idx_test_results_recorded_date ON test_results(recorded_date);

-- =============================================================================
-- TABLA: comments
-- =============================================================================
-- Comentarios en entrenamientos (comunicación entrenador-cliente)
-- =============================================================================

CREATE TABLE IF NOT EXISTS comments (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    training_id UUID NOT NULL REFERENCES trainings(id) ON DELETE CASCADE,
    author_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,

    content TEXT NOT NULL,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_comments_training ON comments(training_id);
CREATE INDEX idx_comments_author ON comments(author_id);
CREATE INDEX idx_comments_created_at ON comments(created_at DESC);

-- =============================================================================
-- TABLA: attachments
-- =============================================================================
-- Archivos adjuntos en entrenamientos (imágenes, videos, PDFs)
-- =============================================================================

CREATE TABLE IF NOT EXISTS attachments (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),

    -- Puede estar asociado a training o test_result
    training_id UUID REFERENCES trainings(id) ON DELETE CASCADE,
    test_result_id UUID REFERENCES test_results(id) ON DELETE CASCADE,

    uploaded_by UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,

    -- Información del archivo
    file_name TEXT NOT NULL,
    file_url TEXT NOT NULL,
    file_type TEXT NOT NULL CHECK (file_type IN ('IMAGE', 'VIDEO', 'PDF', 'OTHER')),
    file_size INTEGER, -- en bytes
    mime_type TEXT,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT check_attachment_association CHECK (
        (training_id IS NOT NULL AND test_result_id IS NULL) OR
        (training_id IS NULL AND test_result_id IS NOT NULL)
    )
);

CREATE INDEX idx_attachments_training ON attachments(training_id);
CREATE INDEX idx_attachments_test_result ON attachments(test_result_id);
CREATE INDEX idx_attachments_uploaded_by ON attachments(uploaded_by);

-- =============================================================================
-- TABLA: notifications
-- =============================================================================
-- Sistema de notificaciones para usuarios
-- =============================================================================

CREATE TABLE IF NOT EXISTS notifications (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,

    -- Tipo de notificación
    type TEXT NOT NULL CHECK (type IN (
        'TRAINING_ASSIGNED',
        'TRAINING_REMINDER',
        'COMMENT_ADDED',
        'GROUP_INVITATION',
        'PROGRESS_MILESTONE',
        'SUBSCRIPTION_EXPIRING',
        'GENERAL'
    )),

    -- Contenido
    title TEXT NOT NULL,
    message TEXT NOT NULL,

    -- Referencias opcionales
    training_id UUID REFERENCES trainings(id) ON DELETE CASCADE,
    group_id UUID REFERENCES trainer_groups(id) ON DELETE CASCADE,

    -- Estado
    read BOOLEAN NOT NULL DEFAULT false,
    read_at TIMESTAMPTZ,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_notifications_user ON notifications(user_id);
CREATE INDEX idx_notifications_type ON notifications(type);
CREATE INDEX idx_notifications_read ON notifications(read);
CREATE INDEX idx_notifications_created_at ON notifications(created_at DESC);

-- =============================================================================
-- TRIGGERS: Actualización automática de updated_at
-- =============================================================================

CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Aplicar trigger a todas las tablas con updated_at
DO $$
DECLARE
    t TEXT;
BEGIN
    FOR t IN
        SELECT table_name
        FROM information_schema.columns
        WHERE column_name = 'updated_at'
        AND table_schema = 'public'
    LOOP
        EXECUTE format('
            DROP TRIGGER IF EXISTS update_%I_updated_at ON %I;
            CREATE TRIGGER update_%I_updated_at
                BEFORE UPDATE ON %I
                FOR EACH ROW
                EXECUTE FUNCTION update_updated_at_column();
        ', t, t, t, t);
    END LOOP;
END $$;

-- =============================================================================
-- ROW LEVEL SECURITY (RLS)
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

-- =============================================================================
-- POLICIES: profiles
-- =============================================================================

-- Users can read their own profile
DROP POLICY IF EXISTS "Users can read own profile" ON profiles;
CREATE POLICY "Users can read own profile"
ON profiles FOR SELECT
USING (auth.uid() = id);

-- Users can insert their own profile
DROP POLICY IF EXISTS "Users can insert own profile" ON profiles;
CREATE POLICY "Users can insert own profile"
ON profiles FOR INSERT
WITH CHECK (auth.uid() = id);

-- Users can update their own profile
DROP POLICY IF EXISTS "Users can update own profile" ON profiles;
CREATE POLICY "Users can update own profile"
ON profiles FOR UPDATE
USING (auth.uid() = id);

-- =============================================================================
-- POLICIES: opposition_types & physical_tests
-- =============================================================================

-- Everyone can read oppositions (public data)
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

-- =============================================================================
-- POLICIES: trainer_groups
-- =============================================================================

-- Trainers can create groups
DROP POLICY IF EXISTS "Trainers can create groups" ON trainer_groups;
CREATE POLICY "Trainers can create groups"
ON trainer_groups FOR INSERT
TO authenticated
WITH CHECK (
    trainer_id = auth.uid() AND
    EXISTS (SELECT 1 FROM profiles WHERE id = auth.uid() AND role = 'TRAINER')
);

-- Trainers can read their own groups
DROP POLICY IF EXISTS "Trainers can read own groups" ON trainer_groups;
CREATE POLICY "Trainers can read own groups"
ON trainer_groups FOR SELECT
TO authenticated
USING (trainer_id = auth.uid());

-- Clients can read groups they belong to
DROP POLICY IF EXISTS "Clients can read their groups" ON trainer_groups;
CREATE POLICY "Clients can read their groups"
ON trainer_groups FOR SELECT
TO authenticated
USING (
    EXISTS (
        SELECT 1 FROM group_memberships
        WHERE group_id = trainer_groups.id
        AND client_id = auth.uid()
        AND status = 'ACTIVE'
    )
);

-- Trainers can update their own groups
DROP POLICY IF EXISTS "Trainers can update own groups" ON trainer_groups;
CREATE POLICY "Trainers can update own groups"
ON trainer_groups FOR UPDATE
TO authenticated
USING (trainer_id = auth.uid());

-- Trainers can delete their own groups
DROP POLICY IF EXISTS "Trainers can delete own groups" ON trainer_groups;
CREATE POLICY "Trainers can delete own groups"
ON trainer_groups FOR DELETE
TO authenticated
USING (trainer_id = auth.uid());

-- =============================================================================
-- POLICIES: group_memberships
-- =============================================================================

-- Clients can join groups
DROP POLICY IF EXISTS "Clients can join groups" ON group_memberships;
CREATE POLICY "Clients can join groups"
ON group_memberships FOR INSERT
TO authenticated
WITH CHECK (
    client_id = auth.uid() AND
    EXISTS (SELECT 1 FROM profiles WHERE id = auth.uid() AND role = 'CLIENT')
);

-- Users can read memberships of groups they're involved in
DROP POLICY IF EXISTS "Users can read relevant memberships" ON group_memberships;
CREATE POLICY "Users can read relevant memberships"
ON group_memberships FOR SELECT
TO authenticated
USING (
    client_id = auth.uid() OR
    EXISTS (
        SELECT 1 FROM trainer_groups
        WHERE id = group_memberships.group_id
        AND trainer_id = auth.uid()
    )
);

-- Trainers can update memberships in their groups
DROP POLICY IF EXISTS "Trainers can update memberships" ON group_memberships;
CREATE POLICY "Trainers can update memberships"
ON group_memberships FOR UPDATE
TO authenticated
USING (
    EXISTS (
        SELECT 1 FROM trainer_groups
        WHERE id = group_memberships.group_id
        AND trainer_id = auth.uid()
    )
);

-- Clients can leave groups or trainers can remove members
DROP POLICY IF EXISTS "Users can manage memberships" ON group_memberships;
CREATE POLICY "Users can manage memberships"
ON group_memberships FOR DELETE
TO authenticated
USING (
    client_id = auth.uid() OR
    EXISTS (
        SELECT 1 FROM trainer_groups
        WHERE id = group_memberships.group_id
        AND trainer_id = auth.uid()
    )
);

-- =============================================================================
-- POLICIES: trainings
-- =============================================================================

-- Trainers can create trainings for their clients
DROP POLICY IF EXISTS "Trainers can create trainings" ON trainings;
CREATE POLICY "Trainers can create trainings"
ON trainings FOR INSERT
TO authenticated
WITH CHECK (
    trainer_id = auth.uid() AND
    EXISTS (SELECT 1 FROM profiles WHERE id = auth.uid() AND role = 'TRAINER') AND
    (
        group_id IS NULL OR
        EXISTS (
            SELECT 1 FROM trainer_groups
            WHERE id = group_id AND trainer_id = auth.uid()
        )
    )
);

-- Clients can create their own trainings (self-managed)
DROP POLICY IF EXISTS "Clients can create own trainings" ON trainings;
CREATE POLICY "Clients can create own trainings"
ON trainings FOR INSERT
TO authenticated
WITH CHECK (
    client_id = auth.uid() AND
    trainer_id IS NULL AND
    EXISTS (SELECT 1 FROM profiles WHERE id = auth.uid() AND role = 'CLIENT')
);

-- Users can read trainings they're involved in
DROP POLICY IF EXISTS "Users can read relevant trainings" ON trainings;
CREATE POLICY "Users can read relevant trainings"
ON trainings FOR SELECT
TO authenticated
USING (
    client_id = auth.uid() OR
    trainer_id = auth.uid()
);

-- Trainers can update trainings they created
DROP POLICY IF EXISTS "Trainers can update own trainings" ON trainings;
CREATE POLICY "Trainers can update own trainings"
ON trainings FOR UPDATE
TO authenticated
USING (trainer_id = auth.uid());

-- Clients can update their own trainings
DROP POLICY IF EXISTS "Clients can update own trainings" ON trainings;
CREATE POLICY "Clients can update own trainings"
ON trainings FOR UPDATE
TO authenticated
USING (client_id = auth.uid());

-- Authorized users can delete trainings
DROP POLICY IF EXISTS "Authorized users can delete trainings" ON trainings;
CREATE POLICY "Authorized users can delete trainings"
ON trainings FOR DELETE
TO authenticated
USING (
    client_id = auth.uid() OR
    trainer_id = auth.uid()
);

-- =============================================================================
-- POLICIES: training_exercises
-- =============================================================================

-- Users can read exercises of trainings they have access to
DROP POLICY IF EXISTS "Users can read relevant exercises" ON training_exercises;
CREATE POLICY "Users can read relevant exercises"
ON training_exercises FOR SELECT
TO authenticated
USING (
    EXISTS (
        SELECT 1 FROM trainings
        WHERE id = training_exercises.training_id
        AND (client_id = auth.uid() OR trainer_id = auth.uid())
    )
);

-- Trainers and clients can manage exercises of their trainings
DROP POLICY IF EXISTS "Users can manage exercises" ON training_exercises;
CREATE POLICY "Users can manage exercises"
ON training_exercises FOR ALL
TO authenticated
USING (
    EXISTS (
        SELECT 1 FROM trainings
        WHERE id = training_exercises.training_id
        AND (client_id = auth.uid() OR trainer_id = auth.uid())
    )
);

-- =============================================================================
-- POLICIES: test_results
-- =============================================================================

-- Clients can insert their own results
DROP POLICY IF EXISTS "Clients can insert own results" ON test_results;
CREATE POLICY "Clients can insert own results"
ON test_results FOR INSERT
TO authenticated
WITH CHECK (
    client_id = auth.uid() AND
    EXISTS (SELECT 1 FROM profiles WHERE id = auth.uid() AND role = 'CLIENT')
);

-- Users can read results of clients they train or their own results
DROP POLICY IF EXISTS "Users can read relevant results" ON test_results;
CREATE POLICY "Users can read relevant results"
ON test_results FOR SELECT
TO authenticated
USING (
    client_id = auth.uid() OR
    EXISTS (
        SELECT 1 FROM group_memberships gm
        JOIN trainer_groups tg ON gm.group_id = tg.id
        WHERE gm.client_id = test_results.client_id
        AND tg.trainer_id = auth.uid()
    )
);

-- Clients can update their own results
DROP POLICY IF EXISTS "Clients can update own results" ON test_results;
CREATE POLICY "Clients can update own results"
ON test_results FOR UPDATE
TO authenticated
USING (client_id = auth.uid());

-- Clients can delete their own results
DROP POLICY IF EXISTS "Clients can delete own results" ON test_results;
CREATE POLICY "Clients can delete own results"
ON test_results FOR DELETE
TO authenticated
USING (client_id = auth.uid());

-- =============================================================================
-- POLICIES: comments
-- =============================================================================

-- Users can add comments to trainings they're involved in
DROP POLICY IF EXISTS "Users can add comments" ON comments;
CREATE POLICY "Users can add comments"
ON comments FOR INSERT
TO authenticated
WITH CHECK (
    author_id = auth.uid() AND
    EXISTS (
        SELECT 1 FROM trainings
        WHERE id = comments.training_id
        AND (client_id = auth.uid() OR trainer_id = auth.uid())
    )
);

-- Users can read comments on relevant trainings
DROP POLICY IF EXISTS "Users can read relevant comments" ON comments;
CREATE POLICY "Users can read relevant comments"
ON comments FOR SELECT
TO authenticated
USING (
    EXISTS (
        SELECT 1 FROM trainings
        WHERE id = comments.training_id
        AND (client_id = auth.uid() OR trainer_id = auth.uid())
    )
);

-- Authors can update their own comments
DROP POLICY IF EXISTS "Authors can update own comments" ON comments;
CREATE POLICY "Authors can update own comments"
ON comments FOR UPDATE
TO authenticated
USING (author_id = auth.uid());

-- Authors can delete their own comments
DROP POLICY IF EXISTS "Authors can delete own comments" ON comments;
CREATE POLICY "Authors can delete own comments"
ON comments FOR DELETE
TO authenticated
USING (author_id = auth.uid());

-- =============================================================================
-- POLICIES: attachments
-- =============================================================================

-- Users can upload attachments to relevant trainings/results
DROP POLICY IF EXISTS "Users can upload attachments" ON attachments;
CREATE POLICY "Users can upload attachments"
ON attachments FOR INSERT
TO authenticated
WITH CHECK (
    uploaded_by = auth.uid() AND
    (
        (training_id IS NOT NULL AND EXISTS (
            SELECT 1 FROM trainings
            WHERE id = attachments.training_id
            AND (client_id = auth.uid() OR trainer_id = auth.uid())
        )) OR
        (test_result_id IS NOT NULL AND EXISTS (
            SELECT 1 FROM test_results
            WHERE id = attachments.test_result_id
            AND client_id = auth.uid()
        ))
    )
);

-- Users can read attachments on relevant trainings/results
DROP POLICY IF EXISTS "Users can read relevant attachments" ON attachments;
CREATE POLICY "Users can read relevant attachments"
ON attachments FOR SELECT
TO authenticated
USING (
    (training_id IS NOT NULL AND EXISTS (
        SELECT 1 FROM trainings
        WHERE id = attachments.training_id
        AND (client_id = auth.uid() OR trainer_id = auth.uid())
    )) OR
    (test_result_id IS NOT NULL AND (
        EXISTS (
            SELECT 1 FROM test_results
            WHERE id = attachments.test_result_id
            AND client_id = auth.uid()
        ) OR
        EXISTS (
            SELECT 1 FROM test_results tr
            JOIN group_memberships gm ON tr.client_id = gm.client_id
            JOIN trainer_groups tg ON gm.group_id = tg.id
            WHERE tr.id = attachments.test_result_id
            AND tg.trainer_id = auth.uid()
        )
    ))
);

-- Uploaders can delete their own attachments
DROP POLICY IF EXISTS "Uploaders can delete own attachments" ON attachments;
CREATE POLICY "Uploaders can delete own attachments"
ON attachments FOR DELETE
TO authenticated
USING (uploaded_by = auth.uid());

-- =============================================================================
-- POLICIES: notifications
-- =============================================================================

-- Users can only read their own notifications
DROP POLICY IF EXISTS "Users can read own notifications" ON notifications;
CREATE POLICY "Users can read own notifications"
ON notifications FOR SELECT
TO authenticated
USING (user_id = auth.uid());

-- System can create notifications (via service role)
-- Users can update their own notifications (mark as read)
DROP POLICY IF EXISTS "Users can update own notifications" ON notifications;
CREATE POLICY "Users can update own notifications"
ON notifications FOR UPDATE
TO authenticated
USING (user_id = auth.uid());

-- Users can delete their own notifications
DROP POLICY IF EXISTS "Users can delete own notifications" ON notifications;
CREATE POLICY "Users can delete own notifications"
ON notifications FOR DELETE
TO authenticated
USING (user_id = auth.uid());

-- =============================================================================
-- FUNCIONES AUXILIARES
-- =============================================================================

-- Función para generar códigos de invitación únicos
CREATE OR REPLACE FUNCTION generate_invitation_code()
RETURNS TEXT AS $$
DECLARE
    chars TEXT := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
    result TEXT := '';
    i INT;
BEGIN
    FOR i IN 1..6 LOOP
        result := result || substr(chars, floor(random() * length(chars) + 1)::int, 1);
    END LOOP;
    RETURN result;
END;
$$ LANGUAGE plpgsql;

-- Trigger para generar código de invitación automáticamente
CREATE OR REPLACE FUNCTION set_invitation_code()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.invitation_code IS NULL OR NEW.invitation_code = '' THEN
        NEW.invitation_code := generate_invitation_code();

        -- Asegurar que sea único
        WHILE EXISTS (SELECT 1 FROM trainer_groups WHERE invitation_code = NEW.invitation_code) LOOP
            NEW.invitation_code := generate_invitation_code();
        END LOOP;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS set_invitation_code_trigger ON trainer_groups;
CREATE TRIGGER set_invitation_code_trigger
    BEFORE INSERT ON trainer_groups
    FOR EACH ROW
    EXECUTE FUNCTION set_invitation_code();

-- =============================================================================
-- GRANTS: Permisos para usuarios autenticados
-- =============================================================================

GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT ALL ON ALL TABLES IN SCHEMA public TO anon, authenticated;
GRANT ALL ON ALL SEQUENCES IN SCHEMA public TO anon, authenticated;

-- =============================================================================
-- FIN DEL ESQUEMA BASE
-- =============================================================================
-- Siguiente paso: Ejecutar script de datos iniciales
-- Ver: supabase-initial-data.sql
-- =============================================================================
