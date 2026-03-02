-- =============================================================================
-- OPPOSITRACK — SCRIPT DE CONFIGURACIÓN COMPLETO
-- =============================================================================
-- Ejecutar en: Supabase SQL Editor (proyecto nuevo o reset completo)
--
-- Qué hace este script:
--   1. Crea todas las extensiones necesarias
--   2. Crea todas las tablas con su estructura FINAL (ya incorpora todas
--      las migraciones históricas)
--   3. Crea índices, triggers y funciones auxiliares
--   4. Configura RLS (Row Level Security) en todas las tablas
--   5. Inserta las 10 oposiciones base
--
-- Para completar la instalación ejecuta también:
--   - 02-storage.sql         → bucket de imágenes de perfil
--   - 03-seed-pruebas.sql    → datos de pruebas físicas oficiales
--
-- NOTA: Si la base de datos ya tiene datos, NO ejecutes este script;
--       aplica únicamente los cambios incrementales que necesites.
-- =============================================================================

BEGIN;

-- =============================================================================
-- PARTE 1: EXTENSIONES
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- =============================================================================
-- PARTE 2: FUNCIÓN COMPARTIDA PARA updated_at
-- =============================================================================

CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- =============================================================================
-- PARTE 3: TABLAS (en orden de dependencias)
-- =============================================================================

-- -----------------------------------------------------------------------------
-- profiles
-- Información de usuario adicional a auth.users.
-- Campos añadidos históricamente:
--   opposition_id, trainer_id       (setup original)
--   gender                          (migración 2026-02-06)
--   location, weight, height,
--   description, social_links       (migración 2026-02-26)
--   additional_info                 (migración 2026-03-01)
--   age                             (migración 2026-03-01)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS profiles (
    id                    UUID        PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    email                 TEXT        NOT NULL UNIQUE,
    name                  TEXT        NOT NULL,
    role                  TEXT        NOT NULL CHECK (role IN ('TRAINER', 'CLIENT')),
    subscription_type     TEXT        NOT NULL CHECK (subscription_type IN ('FREE', 'TRAINER_BASIC', 'TRAINER_PRO')),
    subscription_expires_at TIMESTAMPTZ,

    -- Relaciones (FKs se añaden al final para evitar dependencias circulares)
    opposition_id         UUID,   -- → opposition_types
    trainer_id            UUID,   -- → profiles (auto-referencia)

    -- Contacto y multimedia
    profile_image_url     TEXT,
    phone_number          TEXT,

    -- Datos físicos del cliente
    gender                TEXT        CHECK (gender IN ('MALE', 'FEMALE')),
    age                   INTEGER     CHECK (age IS NULL OR (age >= 14 AND age <= 80)),
    weight                REAL,
    height                REAL,

    -- Localización y perfil extendido
    location              TEXT,
    description           TEXT,                            -- Bio del entrenador
    social_links          JSONB       NOT NULL DEFAULT '[]'::jsonb,

    -- Información libre (lesiones, objetivos, notas para el entrenador)
    additional_info       TEXT,

    -- Auditoría
    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_profiles_email        ON profiles(email);
CREATE INDEX IF NOT EXISTS idx_profiles_role         ON profiles(role);
CREATE INDEX IF NOT EXISTS idx_profiles_opposition   ON profiles(opposition_id);
CREATE INDEX IF NOT EXISTS idx_profiles_trainer      ON profiles(trainer_id);
CREATE INDEX IF NOT EXISTS idx_profiles_trainer_role ON profiles(trainer_id, role) WHERE role = 'CLIENT';
CREATE INDEX IF NOT EXISTS idx_profiles_gender       ON profiles(gender);
CREATE INDEX IF NOT EXISTS idx_profiles_age          ON profiles(age);

CREATE TRIGGER update_profiles_updated_at
    BEFORE UPDATE ON profiles
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

COMMENT ON COLUMN profiles.opposition_id    IS 'Oposición objetivo del cliente. NULL si no configurada.';
COMMENT ON COLUMN profiles.trainer_id       IS 'Entrenador asignado (NULL si autónomo).';
COMMENT ON COLUMN profiles.gender           IS 'Género para criterios de pruebas físicas (MALE/FEMALE).';
COMMENT ON COLUMN profiles.age              IS 'Edad del usuario (14-80). Junto con gender determina criterios de aprobación.';
COMMENT ON COLUMN profiles.weight           IS 'Peso del cliente en kg (solo CLIENT).';
COMMENT ON COLUMN profiles.height           IS 'Altura del cliente en cm (solo CLIENT).';
COMMENT ON COLUMN profiles.location         IS 'Localidad del usuario.';
COMMENT ON COLUMN profiles.description      IS 'Bio del entrenador (solo TRAINER).';
COMMENT ON COLUMN profiles.social_links     IS 'URLs de redes sociales del entrenador (array JSONB).';
COMMENT ON COLUMN profiles.additional_info  IS 'Texto libre del cliente (lesiones, objetivos, notas para el entrenador).';

-- -----------------------------------------------------------------------------
-- opposition_types
-- Catálogo de oposiciones españolas disponibles.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS opposition_types (
    id           UUID        PRIMARY KEY DEFAULT uuid_generate_v4(),
    name         TEXT        NOT NULL UNIQUE,
    description  TEXT,
    category     TEXT        NOT NULL CHECK (category IN (
                     'POLICE', 'FIREFIGHTERS', 'CIVIL_GUARD', 'MILITARY',
                     'PRISON_OFFICER', 'LOCAL_POLICE', 'OTHER'
                 )),
    image_url    TEXT,
    requirements TEXT,
    active       BOOLEAN     NOT NULL DEFAULT true,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_opposition_types_category ON opposition_types(category);
CREATE INDEX IF NOT EXISTS idx_opposition_types_active   ON opposition_types(active);

CREATE TRIGGER update_opposition_types_updated_at
    BEFORE UPDATE ON opposition_types
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- Ahora que opposition_types existe, añadimos la FK
ALTER TABLE profiles
    ADD CONSTRAINT fk_profiles_opposition
    FOREIGN KEY (opposition_id) REFERENCES opposition_types(id) ON DELETE SET NULL;

-- -----------------------------------------------------------------------------
-- physical_tests
-- Pruebas físicas asociadas a cada oposición.
-- El campo passing_criteria es un JSONB con estructura:
--   { "male":   { "min": X, "max": X, "target": X, "ageRanges": [...] },
--     "female": { "min": X, "max": X, "target": X, "ageRanges": [...] } }
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS physical_tests (
    id                  UUID        PRIMARY KEY DEFAULT uuid_generate_v4(),
    opposition_type_id  UUID        NOT NULL REFERENCES opposition_types(id) ON DELETE CASCADE,
    name                TEXT        NOT NULL,
    description         TEXT,
    measurement_unit    TEXT        NOT NULL CHECK (measurement_unit IN (
                            'TIME', 'REPETITIONS', 'DISTANCE', 'POINTS', 'CENTIMETERS'
                        )),
    passing_criteria    JSONB       NOT NULL,
    order_index         INTEGER     NOT NULL DEFAULT 0,
    is_eliminatory      BOOLEAN     NOT NULL DEFAULT false,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (opposition_type_id, name)
);

CREATE INDEX IF NOT EXISTS idx_physical_tests_opposition ON physical_tests(opposition_type_id);
CREATE INDEX IF NOT EXISTS idx_physical_tests_order      ON physical_tests(order_index);

CREATE TRIGGER update_physical_tests_updated_at
    BEFORE UPDATE ON physical_tests
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- -----------------------------------------------------------------------------
-- trainer_groups
-- Grupos creados por entrenadores para gestionar sus clientes.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS trainer_groups (
    id                  UUID        PRIMARY KEY DEFAULT uuid_generate_v4(),
    trainer_id          UUID        NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    name                TEXT        NOT NULL,
    description         TEXT,
    invitation_code     TEXT        NOT NULL UNIQUE,
    max_members         INTEGER,
    opposition_type_id  UUID        REFERENCES opposition_types(id) ON DELETE SET NULL,
    is_active           BOOLEAN     NOT NULL DEFAULT true,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_trainer_groups_trainer         ON trainer_groups(trainer_id);
CREATE INDEX IF NOT EXISTS idx_trainer_groups_invitation_code ON trainer_groups(invitation_code);
CREATE INDEX IF NOT EXISTS idx_trainer_groups_active          ON trainer_groups(is_active);

CREATE TRIGGER update_trainer_groups_updated_at
    BEFORE UPDATE ON trainer_groups
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- -----------------------------------------------------------------------------
-- group_memberships
-- Membresías de clientes en grupos de entrenadores.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS group_memberships (
    id                  UUID        PRIMARY KEY DEFAULT uuid_generate_v4(),
    group_id            UUID        NOT NULL REFERENCES trainer_groups(id) ON DELETE CASCADE,
    client_id           UUID        NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    opposition_type_id  UUID        REFERENCES opposition_types(id) ON DELETE SET NULL,
    role                TEXT        NOT NULL DEFAULT 'MEMBER' CHECK (role IN ('MEMBER', 'CO_TRAINER')),
    status              TEXT        NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE', 'REMOVED')),
    joined_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    left_at             TIMESTAMPTZ,
    UNIQUE (group_id, client_id)
);

CREATE INDEX IF NOT EXISTS idx_group_memberships_group  ON group_memberships(group_id);
CREATE INDEX IF NOT EXISTS idx_group_memberships_client ON group_memberships(client_id);
CREATE INDEX IF NOT EXISTS idx_group_memberships_status ON group_memberships(status);

-- -----------------------------------------------------------------------------
-- trainer_invitations
-- Invitaciones de entrenadores a clientes (por email o código genérico).
-- client_email es nullable para permitir códigos sin email específico.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS trainer_invitations (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    trainer_id      UUID        NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    client_email    VARCHAR(255),   -- NULL → código genérico compartible
    invitation_code VARCHAR(50)     NOT NULL UNIQUE,
    status          VARCHAR(20)     NOT NULL DEFAULT 'PENDING',
    message         TEXT,
    expires_at      TIMESTAMPTZ     NOT NULL,
    created_at      TIMESTAMPTZ     DEFAULT NOW(),
    accepted_at     TIMESTAMPTZ,
    client_id       UUID            REFERENCES profiles(id) ON DELETE SET NULL,

    CONSTRAINT valid_status CHECK (status IN ('PENDING', 'ACCEPTED', 'EXPIRED', 'CANCELLED')),
    -- Permite NULL, cadena vacía o formato de email válido
    CONSTRAINT valid_email  CHECK (
        client_email IS NULL
        OR client_email = ''
        OR client_email ~* '^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$'
    )
);

CREATE INDEX IF NOT EXISTS idx_trainer_invitations_trainer ON trainer_invitations(trainer_id);
CREATE INDEX IF NOT EXISTS idx_trainer_invitations_code    ON trainer_invitations(invitation_code);
CREATE INDEX IF NOT EXISTS idx_trainer_invitations_email   ON trainer_invitations(client_email);
CREATE INDEX IF NOT EXISTS idx_trainer_invitations_status  ON trainer_invitations(status);
CREATE INDEX IF NOT EXISTS idx_trainer_invitations_expired ON trainer_invitations(status, expires_at)
    WHERE status = 'PENDING';

COMMENT ON TABLE trainer_invitations                       IS 'Invitaciones de entrenadores. Expiran a los 7 días.';
COMMENT ON COLUMN trainer_invitations.invitation_code      IS 'Código de 8 caracteres (ej. AB12CD34) que el cliente introduce para aceptar.';
COMMENT ON COLUMN trainer_invitations.client_email         IS 'NULL → código genérico; valor → invitación dirigida a ese email.';

-- -----------------------------------------------------------------------------
-- training_templates
-- Plantillas de entrenamientos reutilizables creadas por entrenadores.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS training_templates (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    trainer_id          UUID        NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    name                VARCHAR(255) NOT NULL,
    description         TEXT,
    category            VARCHAR(50)  NOT NULL CHECK (category IN (
                             'CARDIO', 'STRENGTH', 'FLEXIBILITY', 'TEST_SIMULATION', 'MIXED'
                         )),
    difficulty          VARCHAR(50)  NOT NULL CHECK (difficulty IN (
                             'BEGINNER', 'INTERMEDIATE', 'ADVANCED'
                         )),
    estimated_duration  INT          NOT NULL,   -- minutos
    tags                TEXT[]       NOT NULL DEFAULT '{}',
    created_at          TIMESTAMPTZ  DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_training_templates_trainer    ON training_templates(trainer_id);
CREATE INDEX IF NOT EXISTS idx_training_templates_category   ON training_templates(category);
CREATE INDEX IF NOT EXISTS idx_training_templates_difficulty ON training_templates(difficulty);
CREATE INDEX IF NOT EXISTS idx_training_templates_tags       ON training_templates USING GIN(tags);

CREATE TRIGGER training_templates_updated_at
    BEFORE UPDATE ON training_templates
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- -----------------------------------------------------------------------------
-- template_exercises
-- Ejercicios de una plantilla. No vinculados obligatoriamente a physical_tests.
-- NOTA: target_value fue eliminado (migración 2026-02-17).
--       physical_test_id es nullable desde migración 2026-02-20.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS template_exercises (
    id               UUID    PRIMARY KEY DEFAULT gen_random_uuid(),
    template_id      UUID    NOT NULL REFERENCES training_templates(id) ON DELETE CASCADE,
    physical_test_id UUID,           -- Opcional, solo para TEST_SIMULATION
    exercise_name    TEXT    NOT NULL,
    sets             INT,
    repetitions      INT,
    rest_time        INT,    -- segundos
    notes            TEXT,
    order_index      INT     NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_template_exercises_template ON template_exercises(template_id);
CREATE INDEX IF NOT EXISTS idx_template_exercises_test     ON template_exercises(physical_test_id);
CREATE INDEX IF NOT EXISTS idx_template_exercises_order    ON template_exercises(template_id, order_index);

COMMENT ON COLUMN template_exercises.exercise_name    IS 'Nombre libre del ejercicio (no vinculado a prueba oficial).';
COMMENT ON COLUMN template_exercises.physical_test_id IS 'Referencia opcional a physical_tests (solo plantillas de tipo TEST_SIMULATION).';

-- -----------------------------------------------------------------------------
-- trainings
-- Entrenamientos programados o realizados.
-- Tipos de entrenamiento (training_type):
--   FREE            → entrenamiento libre del cliente
--   TEST_SIMULATION → simulación de prueba física (requiere physical_test_id)
--   TRAINER_ASSIGNED→ asignado por entrenador desde plantilla (requiere trainer_id)
--   NOTE            → nota de calendario con color
-- Campos añadidos históricamente:
--   training_type, physical_test_id  (setup original + migraciones 2026-02-05)
--   template_id                      (migración 2026-02-16)
--   difficulty, category,
--   estimated_duration               (migración 2026-02-18)
--   color                            (migración 2026-02-25)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS trainings (
    id                 UUID        PRIMARY KEY DEFAULT uuid_generate_v4(),
    client_id          UUID        NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    trainer_id         UUID        REFERENCES profiles(id) ON DELETE SET NULL,
    group_id           UUID        REFERENCES trainer_groups(id) ON DELETE SET NULL,
    template_id        UUID        REFERENCES training_templates(id) ON DELETE SET NULL,
    title              TEXT        NOT NULL,
    description        TEXT,
    scheduled_date     TIMESTAMPTZ NOT NULL,
    status             TEXT        NOT NULL DEFAULT 'SCHEDULED' CHECK (status IN (
                           'SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'MISSED', 'CANCELLED'
                       )),
    training_type      TEXT        NOT NULL DEFAULT 'FREE' CHECK (training_type IN (
                           'FREE', 'TEST_SIMULATION', 'TRAINER_ASSIGNED', 'NOTE'
                       )),
    physical_test_id   UUID        REFERENCES physical_tests(id) ON DELETE SET NULL,

    -- Campos de plantilla (solo para TRAINER_ASSIGNED)
    difficulty         TEXT        CHECK (difficulty IS NULL OR difficulty IN (
                           'BEGINNER', 'INTERMEDIATE', 'ADVANCED'
                       )),
    category           TEXT        CHECK (category IS NULL OR category IN (
                           'CARDIO', 'STRENGTH', 'FLEXIBILITY', 'TEST_SIMULATION', 'MIXED'
                       )),
    estimated_duration INTEGER     CHECK (estimated_duration IS NULL OR estimated_duration > 0),

    -- Color para notas de calendario (solo para NOTE)
    color              TEXT,

    -- Auditoría
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at       TIMESTAMPTZ,

    -- Reglas de consistencia por tipo
    CONSTRAINT check_training_type_consistency CHECK (
        (training_type = 'FREE') OR
        (training_type = 'TEST_SIMULATION'  AND physical_test_id IS NOT NULL) OR
        (training_type = 'TRAINER_ASSIGNED' AND trainer_id IS NOT NULL) OR
        (training_type = 'NOTE')
    )
);

CREATE INDEX IF NOT EXISTS idx_trainings_client           ON trainings(client_id);
CREATE INDEX IF NOT EXISTS idx_trainings_trainer          ON trainings(trainer_id);
CREATE INDEX IF NOT EXISTS idx_trainings_group            ON trainings(group_id);
CREATE INDEX IF NOT EXISTS idx_trainings_template         ON trainings(template_id);
CREATE INDEX IF NOT EXISTS idx_trainings_status           ON trainings(status);
CREATE INDEX IF NOT EXISTS idx_trainings_scheduled_date   ON trainings(scheduled_date);
CREATE INDEX IF NOT EXISTS idx_trainings_training_type    ON trainings(training_type);
CREATE INDEX IF NOT EXISTS idx_trainings_physical_test    ON trainings(physical_test_id);
CREATE INDEX IF NOT EXISTS idx_trainings_difficulty       ON trainings(difficulty) WHERE difficulty IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_trainings_category         ON trainings(category)   WHERE category   IS NOT NULL;

CREATE TRIGGER update_trainings_updated_at
    BEFORE UPDATE ON trainings
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

COMMENT ON COLUMN trainings.training_type      IS 'FREE: libre. TEST_SIMULATION: simulación de prueba física. TRAINER_ASSIGNED: plantilla de entrenador. NOTE: nota de calendario.';
COMMENT ON COLUMN trainings.physical_test_id   IS 'Solo para TEST_SIMULATION.';
COMMENT ON COLUMN trainings.template_id        IS 'Plantilla origen (solo TRAINER_ASSIGNED).';
COMMENT ON COLUMN trainings.difficulty         IS 'Solo para TRAINER_ASSIGNED.';
COMMENT ON COLUMN trainings.category           IS 'Solo para TRAINER_ASSIGNED.';
COMMENT ON COLUMN trainings.estimated_duration IS 'Duración estimada en minutos (solo TRAINER_ASSIGNED).';
COMMENT ON COLUMN trainings.color              IS 'Color hex (ej. #E53935). Solo para NOTE.';

-- -----------------------------------------------------------------------------
-- training_exercises
-- Ejercicios concretos dentro de un entrenamiento.
-- exercise_name añadido en migración 2026-02-20.
-- physical_test_id se hizo nullable en migración 2026-02-20.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS training_exercises (
    id               UUID        PRIMARY KEY DEFAULT uuid_generate_v4(),
    training_id      UUID        NOT NULL REFERENCES trainings(id) ON DELETE CASCADE,
    physical_test_id UUID        REFERENCES physical_tests(id) ON DELETE SET NULL,   -- Nullable
    exercise_name    TEXT        NOT NULL,
    sets             INTEGER,
    repetitions      INTEGER,
    duration_seconds INTEGER,
    distance_meters  DECIMAL(8,2),
    notes            TEXT,
    order_index      INTEGER     NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_training_exercises_training ON training_exercises(training_id);
CREATE INDEX IF NOT EXISTS idx_training_exercises_test     ON training_exercises(physical_test_id);
CREATE INDEX IF NOT EXISTS idx_training_exercises_order    ON training_exercises(order_index);

COMMENT ON COLUMN training_exercises.exercise_name    IS 'Nombre libre del ejercicio. Para TEST_SIMULATION puede derivarse del nombre en physical_tests.';
COMMENT ON COLUMN training_exercises.physical_test_id IS 'NULL para ejercicios personalizados (TRAINER_ASSIGNED); referencia a physical_tests para TEST_SIMULATION.';

-- -----------------------------------------------------------------------------
-- test_results
-- Resultados registrados de pruebas físicas.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS test_results (
    id               UUID        PRIMARY KEY DEFAULT uuid_generate_v4(),
    client_id        UUID        NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    physical_test_id UUID        NOT NULL REFERENCES physical_tests(id) ON DELETE CASCADE,
    training_id      UUID        REFERENCES trainings(id) ON DELETE SET NULL,
    value            DECIMAL(10,2) NOT NULL,
    passed           BOOLEAN     NOT NULL,
    recorded_date    TIMESTAMPTZ NOT NULL,
    notes            TEXT,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_test_results_client        ON test_results(client_id);
CREATE INDEX IF NOT EXISTS idx_test_results_physical_test ON test_results(physical_test_id);
CREATE INDEX IF NOT EXISTS idx_test_results_training      ON test_results(training_id);
CREATE INDEX IF NOT EXISTS idx_test_results_recorded_date ON test_results(recorded_date);

-- -----------------------------------------------------------------------------
-- comments
-- Comunicación entre entrenadores y clientes sobre entrenamientos.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS comments (
    id          UUID        PRIMARY KEY DEFAULT uuid_generate_v4(),
    training_id UUID        NOT NULL REFERENCES trainings(id) ON DELETE CASCADE,
    author_id   UUID        NOT NULL REFERENCES profiles(id)  ON DELETE CASCADE,
    content     TEXT        NOT NULL,
    is_private  BOOLEAN     NOT NULL DEFAULT false,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_comments_training   ON comments(training_id);
CREATE INDEX IF NOT EXISTS idx_comments_author     ON comments(author_id);
CREATE INDEX IF NOT EXISTS idx_comments_created_at ON comments(created_at);

CREATE TRIGGER update_comments_updated_at
    BEFORE UPDATE ON comments
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- -----------------------------------------------------------------------------
-- attachments
-- Archivos adjuntos a entrenamientos.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS attachments (
    id          UUID        PRIMARY KEY DEFAULT uuid_generate_v4(),
    training_id UUID        NOT NULL REFERENCES trainings(id)  ON DELETE CASCADE,
    uploaded_by UUID        NOT NULL REFERENCES profiles(id)   ON DELETE CASCADE,
    file_name   TEXT        NOT NULL,
    file_url    TEXT        NOT NULL,
    file_size   BIGINT,
    mime_type   TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_attachments_training     ON attachments(training_id);
CREATE INDEX IF NOT EXISTS idx_attachments_uploaded_by  ON attachments(uploaded_by);

-- -----------------------------------------------------------------------------
-- notifications
-- Notificaciones in-app. Se conservan 30 días (ver función de limpieza).
-- read_at añadido en migración 2026-02-26.
-- Los tipos se ampliaron en migración 2026-02-26.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS notifications (
    id                UUID        PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id           UUID        NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    type              TEXT        NOT NULL CHECK (type IN (
                          'TRAINING_ASSIGNED', 'TRAINING_UPDATED', 'TRAINING_COMPLETED',
                          'TRAINING_REMINDER', 'COMMENT_ADDED', 'GROUP_INVITATION',
                          'PROGRESS_MILESTONE', 'SUBSCRIPTION_EXPIRING',
                          'TEST_RESULT_ADDED', 'GENERAL'
                      )),
    title             TEXT        NOT NULL,
    message           TEXT        NOT NULL,
    related_entity_id UUID,
    is_read           BOOLEAN     NOT NULL DEFAULT false,
    read_at           TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_notifications_user       ON notifications(user_id);
CREATE INDEX IF NOT EXISTS idx_notifications_is_read    ON notifications(is_read);
CREATE INDEX IF NOT EXISTS idx_notifications_created_at ON notifications(created_at);
CREATE INDEX IF NOT EXISTS idx_notifications_user_unread
    ON notifications(user_id, is_read)
    WHERE is_read = false;

-- Auto-referencia de profiles: trainer_id → profiles.id
ALTER TABLE profiles
    ADD CONSTRAINT fk_profiles_trainer
    FOREIGN KEY (trainer_id) REFERENCES profiles(id) ON DELETE SET NULL;

-- =============================================================================
-- PARTE 4: FUNCIONES Y TRIGGERS DE LÓGICA DE NEGOCIO
-- =============================================================================

-- -----------------------------------------------------------------------------
-- Función: validate_trainer_assignment
-- Valida que los TRAINERs no tengan trainer_id y que los CLIENTs
-- solo puedan asignarse a usuarios con role=TRAINER.
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION validate_trainer_assignment()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.role = 'CLIENT' AND NEW.trainer_id IS NOT NULL THEN
        IF NOT EXISTS (
            SELECT 1 FROM profiles WHERE id = NEW.trainer_id AND role = 'TRAINER'
        ) THEN
            RAISE EXCEPTION 'trainer_id debe corresponder a un usuario con role=TRAINER';
        END IF;
    END IF;

    IF NEW.role = 'TRAINER' AND NEW.trainer_id IS NOT NULL THEN
        RAISE EXCEPTION 'Los usuarios con role=TRAINER no pueden tener un entrenador asignado';
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS validate_trainer_assignment_trigger ON profiles;
CREATE TRIGGER validate_trainer_assignment_trigger
    BEFORE INSERT OR UPDATE ON profiles
    FOR EACH ROW EXECUTE FUNCTION validate_trainer_assignment();

-- -----------------------------------------------------------------------------
-- Función RPC: update_user_opposition
-- Actualización segura de la oposición del usuario autenticado.
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION update_user_opposition(
    user_id         UUID,
    new_opposition_id UUID
)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF auth.uid() != user_id THEN
        RAISE EXCEPTION 'No autorizado para actualizar este perfil';
    END IF;

    UPDATE profiles
    SET opposition_id = new_opposition_id,
        updated_at    = NOW()
    WHERE id = user_id;
END;
$$;

-- -----------------------------------------------------------------------------
-- Función: handle_new_auth_user
-- Trigger que crea automáticamente el perfil cuando se registra un usuario
-- (email/password o Google OAuth2). Necesario cuando la verificación de
-- email está activa, ya que la app no tiene sesión justo después del signup.
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.handle_new_auth_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    user_name       TEXT;
    user_role       TEXT;
    sub_type        TEXT;
    user_avatar_url TEXT;
BEGIN
    -- Nombre: prioridad (1) 'name', (2) 'full_name' (Google), (3) parte local del email
    user_name := COALESCE(
        NEW.raw_user_meta_data->>'name',
        NEW.raw_user_meta_data->>'full_name',
        split_part(NEW.email, '@', 1)
    );

    -- Rol: viene en metadata; Google siempre es CLIENT
    user_role := COALESCE(NEW.raw_user_meta_data->>'role', 'CLIENT');
    IF user_role NOT IN ('CLIENT', 'TRAINER') THEN
        user_role := 'CLIENT';
    END IF;

    -- Suscripción inicial según rol
    sub_type := CASE user_role
        WHEN 'TRAINER' THEN 'TRAINER_BASIC'
        ELSE 'FREE'
    END;

    -- Avatar de Google OAuth2
    user_avatar_url := COALESCE(
        NEW.raw_user_meta_data->>'avatar_url',
        NEW.raw_user_meta_data->>'picture'
    );

    INSERT INTO public.profiles (
        id, email, name, role, subscription_type,
        profile_image_url, created_at, updated_at
    ) VALUES (
        NEW.id,
        COALESCE(NEW.email, ''),
        user_name,
        user_role,
        sub_type,
        user_avatar_url,
        NOW(),
        NOW()
    )
    ON CONFLICT (id) DO NOTHING;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
    AFTER INSERT ON auth.users
    FOR EACH ROW EXECUTE FUNCTION public.handle_new_auth_user();

-- -----------------------------------------------------------------------------
-- Función: mark_expired_invitations
-- Marca como EXPIRED las invitaciones caducadas. Puede llamarse desde un cron.
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION mark_expired_invitations()
RETURNS INTEGER AS $$
DECLARE
    expired_count INTEGER;
BEGIN
    UPDATE trainer_invitations
    SET status = 'EXPIRED'
    WHERE status = 'PENDING' AND expires_at < NOW();

    GET DIAGNOSTICS expired_count = ROW_COUNT;
    RETURN expired_count;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;

COMMENT ON FUNCTION mark_expired_invitations IS
    'Marca invitaciones caducadas como EXPIRED. Devuelve el número de invitaciones afectadas.';

-- -----------------------------------------------------------------------------
-- Función: mark_all_notifications_read
-- Marca todas las notificaciones no leídas de un usuario como leídas.
-- Más eficiente que múltiples UPDATEs individuales.
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION mark_all_notifications_read(p_user_id UUID)
RETURNS VOID AS $$
BEGIN
    UPDATE notifications
    SET is_read = true,
        read_at = NOW()
    WHERE user_id = p_user_id
      AND is_read  = false;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;

COMMENT ON FUNCTION mark_all_notifications_read IS
    'Marca todas las notificaciones no leídas de un usuario como leídas.';

-- -----------------------------------------------------------------------------
-- Función auxiliar: get_template_exercises
-- Devuelve los ejercicios de una plantilla con los detalles de la prueba física.
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION get_template_exercises(template_uuid UUID)
RETURNS TABLE (
    id               UUID,
    template_id      UUID,
    physical_test_id UUID,
    physical_test_name TEXT,
    measurement_unit TEXT,
    exercise_name    TEXT,
    sets             INT,
    repetitions      INT,
    rest_time        INT,
    notes            TEXT,
    order_index      INT
) AS $$
BEGIN
    RETURN QUERY
    SELECT
        te.id,
        te.template_id,
        te.physical_test_id,
        pt.name::TEXT AS physical_test_name,
        pt.measurement_unit::TEXT,
        te.exercise_name,
        te.sets,
        te.repetitions,
        te.rest_time,
        te.notes,
        te.order_index
    FROM template_exercises te
    LEFT JOIN physical_tests pt ON te.physical_test_id = pt.id
    WHERE te.template_id = template_uuid
    ORDER BY te.order_index;
END;
$$ LANGUAGE plpgsql;

-- =============================================================================
-- PARTE 5: ROW LEVEL SECURITY (RLS)
-- =============================================================================

ALTER TABLE profiles            ENABLE ROW LEVEL SECURITY;
ALTER TABLE opposition_types    ENABLE ROW LEVEL SECURITY;
ALTER TABLE physical_tests      ENABLE ROW LEVEL SECURITY;
ALTER TABLE trainer_groups      ENABLE ROW LEVEL SECURITY;
ALTER TABLE group_memberships   ENABLE ROW LEVEL SECURITY;
ALTER TABLE trainer_invitations ENABLE ROW LEVEL SECURITY;
ALTER TABLE training_templates  ENABLE ROW LEVEL SECURITY;
ALTER TABLE template_exercises  ENABLE ROW LEVEL SECURITY;
ALTER TABLE trainings           ENABLE ROW LEVEL SECURITY;
ALTER TABLE training_exercises  ENABLE ROW LEVEL SECURITY;
ALTER TABLE test_results        ENABLE ROW LEVEL SECURITY;
ALTER TABLE comments            ENABLE ROW LEVEL SECURITY;
ALTER TABLE attachments         ENABLE ROW LEVEL SECURITY;
ALTER TABLE notifications       ENABLE ROW LEVEL SECURITY;

-- ===== profiles =====
-- Tres políticas de SELECT para cubrir todos los casos sin recursión:
--   1. Ver propio perfil
--   2. Ver todos los perfiles TRAINER (necesario para buscar entrenadores)
--   3. Entrenadores ven perfiles de sus clientes directos
CREATE POLICY "profiles_select_own"
    ON profiles FOR SELECT TO authenticated
    USING (id = auth.uid());

CREATE POLICY "profiles_select_trainers"
    ON profiles FOR SELECT TO authenticated
    USING (role = 'TRAINER');

CREATE POLICY "profiles_select_my_clients"
    ON profiles FOR SELECT TO authenticated
    USING (trainer_id = auth.uid());

CREATE POLICY "profiles_insert_own"
    ON profiles FOR INSERT TO authenticated
    WITH CHECK (id = auth.uid());

CREATE POLICY "profiles_update_own"
    ON profiles FOR UPDATE TO authenticated
    USING (id = auth.uid());

-- ===== opposition_types y physical_tests (solo lectura, datos públicos) =====
CREATE POLICY "opposition_types_select"
    ON opposition_types FOR SELECT TO authenticated
    USING (true);

CREATE POLICY "physical_tests_select"
    ON physical_tests FOR SELECT TO authenticated
    USING (true);

-- ===== trainer_groups =====
CREATE POLICY "trainer_groups_select"
    ON trainer_groups FOR SELECT TO authenticated
    USING (
        trainer_id = auth.uid()
        OR id IN (SELECT group_id FROM group_memberships WHERE client_id = auth.uid())
    );

CREATE POLICY "trainer_groups_insert"
    ON trainer_groups FOR INSERT TO authenticated
    WITH CHECK (trainer_id = auth.uid());

CREATE POLICY "trainer_groups_update"
    ON trainer_groups FOR UPDATE TO authenticated
    USING (trainer_id = auth.uid());

CREATE POLICY "trainer_groups_delete"
    ON trainer_groups FOR DELETE TO authenticated
    USING (trainer_id = auth.uid());

-- ===== group_memberships =====
-- INSERT: entrenadores añaden clientes; clientes se unen solos
CREATE POLICY "group_memberships_insert_trainer"
    ON group_memberships FOR INSERT TO authenticated
    WITH CHECK (
        EXISTS (
            SELECT 1 FROM trainer_groups
            WHERE id = group_memberships.group_id
              AND trainer_id = auth.uid()
              AND is_active = true
        )
    );

CREATE POLICY "group_memberships_insert_client"
    ON group_memberships FOR INSERT TO authenticated
    WITH CHECK (client_id = auth.uid());

CREATE POLICY "group_memberships_select"
    ON group_memberships FOR SELECT TO authenticated
    USING (
        client_id = auth.uid()
        OR EXISTS (
            SELECT 1 FROM trainer_groups
            WHERE id = group_memberships.group_id
              AND trainer_id = auth.uid()
        )
    );

CREATE POLICY "group_memberships_update"
    ON group_memberships FOR UPDATE TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM trainer_groups
            WHERE id = group_memberships.group_id
              AND trainer_id = auth.uid()
        )
    );

CREATE POLICY "group_memberships_delete"
    ON group_memberships FOR DELETE TO authenticated
    USING (
        client_id = auth.uid()
        OR EXISTS (
            SELECT 1 FROM trainer_groups
            WHERE id = group_memberships.group_id
              AND trainer_id = auth.uid()
        )
    );

-- ===== trainer_invitations =====
CREATE POLICY "trainer_invitations_select_trainer"
    ON trainer_invitations FOR SELECT TO authenticated
    USING (auth.uid() = trainer_id);

CREATE POLICY "trainer_invitations_select_client"
    ON trainer_invitations FOR SELECT TO authenticated
    USING (
        (client_email IS NULL OR client_email = '')
        OR client_email = (SELECT email FROM profiles WHERE id = auth.uid())
    );

CREATE POLICY "trainer_invitations_insert"
    ON trainer_invitations FOR INSERT TO authenticated
    WITH CHECK (
        auth.uid() = trainer_id
        AND EXISTS (
            SELECT 1 FROM profiles WHERE id = auth.uid() AND role = 'TRAINER'
        )
    );

CREATE POLICY "trainer_invitations_update_trainer"
    ON trainer_invitations FOR UPDATE TO authenticated
    USING (auth.uid() = trainer_id)
    WITH CHECK (auth.uid() = trainer_id);

CREATE POLICY "trainer_invitations_update_client"
    ON trainer_invitations FOR UPDATE TO authenticated
    USING (
        auth.uid() = client_id
        OR (client_email IS NULL OR client_email = '')
        OR client_email = (SELECT email FROM profiles WHERE id = auth.uid())
    )
    WITH CHECK (
        auth.uid() = client_id
        OR (client_email IS NULL OR client_email = '')
        OR client_email = (SELECT email FROM profiles WHERE id = auth.uid())
    );

-- ===== training_templates =====
CREATE POLICY "training_templates_select"
    ON training_templates FOR SELECT TO authenticated
    USING (trainer_id = auth.uid());

CREATE POLICY "training_templates_insert"
    ON training_templates FOR INSERT TO authenticated
    WITH CHECK (trainer_id = auth.uid());

CREATE POLICY "training_templates_update"
    ON training_templates FOR UPDATE TO authenticated
    USING (trainer_id = auth.uid());

CREATE POLICY "training_templates_delete"
    ON training_templates FOR DELETE TO authenticated
    USING (trainer_id = auth.uid());

-- ===== template_exercises =====
CREATE POLICY "template_exercises_select"
    ON template_exercises FOR SELECT TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM training_templates
            WHERE id = template_exercises.template_id
              AND trainer_id = auth.uid()
        )
    );

CREATE POLICY "template_exercises_insert"
    ON template_exercises FOR INSERT TO authenticated
    WITH CHECK (
        EXISTS (
            SELECT 1 FROM training_templates
            WHERE id = template_exercises.template_id
              AND trainer_id = auth.uid()
        )
    );

CREATE POLICY "template_exercises_update"
    ON template_exercises FOR UPDATE TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM training_templates
            WHERE id = template_exercises.template_id
              AND trainer_id = auth.uid()
        )
    );

CREATE POLICY "template_exercises_delete"
    ON template_exercises FOR DELETE TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM training_templates
            WHERE id = template_exercises.template_id
              AND trainer_id = auth.uid()
        )
    );

-- ===== trainings =====
-- SELECT: cliente ve los suyos; entrenador ve los que asignó + todos los del cliente
CREATE POLICY "trainings_select"
    ON trainings FOR SELECT TO authenticated
    USING (
        client_id = auth.uid()
        OR trainer_id = auth.uid()
        OR client_id IN (
            SELECT id FROM profiles
            WHERE trainer_id = auth.uid() AND role = 'CLIENT'
        )
    );

-- INSERT: entrenador crea para sus clientes
CREATE POLICY "trainings_insert_trainer"
    ON trainings FOR INSERT TO authenticated
    WITH CHECK (trainer_id = auth.uid());

-- INSERT: cliente crea entrenamientos libres propios
CREATE POLICY "trainings_insert_client"
    ON trainings FOR INSERT TO authenticated
    WITH CHECK (
        client_id  = auth.uid()
        AND trainer_id IS NULL
        AND group_id   IS NULL
    );

-- UPDATE: cliente actualiza los suyos (ej. completar)
CREATE POLICY "trainings_update_client"
    ON trainings FOR UPDATE TO authenticated
    USING  (client_id  = auth.uid())
    WITH CHECK (client_id  = auth.uid());

-- UPDATE: entrenador actualiza los que asignó
CREATE POLICY "trainings_update_trainer"
    ON trainings FOR UPDATE TO authenticated
    USING  (trainer_id = auth.uid())
    WITH CHECK (trainer_id = auth.uid());

CREATE POLICY "trainings_delete"
    ON trainings FOR DELETE TO authenticated
    USING (client_id = auth.uid() OR trainer_id = auth.uid());

-- ===== training_exercises =====
CREATE POLICY "training_exercises_select"
    ON training_exercises FOR SELECT TO authenticated
    USING (
        training_id IN (
            SELECT id FROM trainings
            WHERE client_id = auth.uid() OR trainer_id = auth.uid()
        )
    );

CREATE POLICY "training_exercises_manage"
    ON training_exercises FOR ALL TO authenticated
    USING (
        training_id IN (
            SELECT id FROM trainings
            WHERE client_id = auth.uid() OR trainer_id = auth.uid()
        )
    );

-- ===== test_results =====
-- SELECT: propio cliente o entrenador con entrenamientos asignados al cliente
CREATE POLICY "test_results_select"
    ON test_results FOR SELECT TO authenticated
    USING (
        client_id = auth.uid()
        OR client_id IN (
            SELECT client_id FROM trainings WHERE trainer_id = auth.uid()
        )
    );

-- INSERT/UPDATE: propio cliente o entrenador (directo o por grupo)
CREATE POLICY "test_results_insert"
    ON test_results FOR INSERT TO authenticated
    WITH CHECK (
        client_id = auth.uid()
        OR client_id IN (
            SELECT id FROM profiles WHERE trainer_id = auth.uid()
        )
        OR client_id IN (
            SELECT gm.client_id
            FROM group_memberships gm
            JOIN trainer_groups tg ON gm.group_id = tg.id
            WHERE tg.trainer_id = auth.uid()
        )
    );

CREATE POLICY "test_results_update"
    ON test_results FOR UPDATE TO authenticated
    USING (
        client_id = auth.uid()
        OR client_id IN (
            SELECT id FROM profiles WHERE trainer_id = auth.uid()
        )
        OR client_id IN (
            SELECT gm.client_id
            FROM group_memberships gm
            JOIN trainer_groups tg ON gm.group_id = tg.id
            WHERE tg.trainer_id = auth.uid()
        )
    );

CREATE POLICY "test_results_delete"
    ON test_results FOR DELETE TO authenticated
    USING (client_id = auth.uid());

-- ===== comments =====
CREATE POLICY "comments_select"
    ON comments FOR SELECT TO authenticated
    USING (
        training_id IN (
            SELECT id FROM trainings
            WHERE client_id = auth.uid() OR trainer_id = auth.uid()
        )
    );

CREATE POLICY "comments_insert"
    ON comments FOR INSERT TO authenticated
    WITH CHECK (
        author_id = auth.uid()
        AND training_id IN (
            SELECT id FROM trainings
            WHERE client_id = auth.uid() OR trainer_id = auth.uid()
        )
    );

CREATE POLICY "comments_update"
    ON comments FOR UPDATE TO authenticated
    USING (author_id = auth.uid());

CREATE POLICY "comments_delete"
    ON comments FOR DELETE TO authenticated
    USING (author_id = auth.uid());

-- ===== attachments =====
CREATE POLICY "attachments_select"
    ON attachments FOR SELECT TO authenticated
    USING (
        training_id IN (
            SELECT id FROM trainings
            WHERE client_id = auth.uid() OR trainer_id = auth.uid()
        )
    );

CREATE POLICY "attachments_insert"
    ON attachments FOR INSERT TO authenticated
    WITH CHECK (
        uploaded_by = auth.uid()
        AND training_id IN (
            SELECT id FROM trainings
            WHERE client_id = auth.uid() OR trainer_id = auth.uid()
        )
    );

CREATE POLICY "attachments_delete"
    ON attachments FOR DELETE TO authenticated
    USING (uploaded_by = auth.uid());

-- ===== notifications =====
CREATE POLICY "notifications_select"
    ON notifications FOR SELECT TO authenticated
    USING (user_id = auth.uid());

CREATE POLICY "notifications_insert"
    ON notifications FOR INSERT TO authenticated
    WITH CHECK (
        user_id = auth.uid()
        OR user_id IN (
            SELECT id FROM profiles WHERE trainer_id = auth.uid()
        )
    );

CREATE POLICY "notifications_update"
    ON notifications FOR UPDATE TO authenticated
    USING (user_id = auth.uid());

CREATE POLICY "notifications_delete"
    ON notifications FOR DELETE TO authenticated
    USING (user_id = auth.uid());

-- ===== Permisos explícitos a authenticated =====
GRANT SELECT, INSERT, UPDATE, DELETE ON training_templates TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON template_exercises  TO authenticated;

-- =============================================================================
-- PARTE 6: DATOS INICIALES — 10 OPOSICIONES BASE
-- =============================================================================

INSERT INTO opposition_types (name, description, category, requirements, active)
VALUES
    ('Policía Nacional',
     'Cuerpo Nacional de Policía',
     'POLICE',
     'Nacionalidad española, 18-65 años, Bachillerato o equivalente',
     true),
    ('Guardia Civil',
     'Guardia Civil de España',
     'CIVIL_GUARD',
     'Nacionalidad española, 18-40 años, ESO o equivalente',
     true),
    ('Bomberos',
     'Cuerpos de Bomberos',
     'FIREFIGHTERS',
     'Varía según convocatoria, generalmente 18-40 años',
     true),
    ('Policía Local',
     'Policía Local / Municipal',
     'LOCAL_POLICE',
     'Nacionalidad española, 18-35 años, ESO o equivalente',
     true),
    ('Instituciones Penitenciarias',
     'Funcionarios de prisiones',
     'PRISON_OFFICER',
     'Nacionalidad española, 18-65 años, ESO o equivalente',
     true),
    ('Ejército de Tierra',
     'Fuerzas Armadas - Tierra',
     'MILITARY',
     'Nacionalidad española, 18-29 años, ESO o equivalente',
     true),
    ('Armada Española',
     'Fuerzas Armadas - Armada',
     'MILITARY',
     'Nacionalidad española, 18-29 años, ESO o equivalente',
     true),
    ('Ejército del Aire',
     'Fuerzas Armadas - Aire',
     'MILITARY',
     'Nacionalidad española, 18-29 años, ESO o equivalente',
     true),
    ('Policía Autonómica',
     'Cuerpos de Policía Autonómica',
     'POLICE',
     'Varía según comunidad autónoma',
     true),
    ('Bomberos Forestales',
     'Brigadas forestales y prevención',
     'FIREFIGHTERS',
     'Varía según convocatoria',
     true)
ON CONFLICT (name) DO NOTHING;

-- =============================================================================
-- RESUMEN
-- =============================================================================

DO $$
BEGIN
    RAISE NOTICE '========================================';
    RAISE NOTICE '  OPPOSITRACK — CONFIGURACIÓN COMPLETA  ';
    RAISE NOTICE '========================================';
    RAISE NOTICE '✅ Extensiones habilitadas';
    RAISE NOTICE '✅ 15 tablas creadas con estructura final';
    RAISE NOTICE '✅ Índices optimizados';
    RAISE NOTICE '✅ Triggers de validación activos';
    RAISE NOTICE '✅ Trigger auto-creación de perfil activo';
    RAISE NOTICE '✅ RLS configurado en todas las tablas';
    RAISE NOTICE '✅ 10 oposiciones base insertadas';
    RAISE NOTICE '----------------------------------------';
    RAISE NOTICE 'Siguiente paso: ejecuta 02-storage.sql';
    RAISE NOTICE 'Opcional:       ejecuta 03-seed-pruebas.sql';
    RAISE NOTICE '========================================';
END $$;

COMMIT;
