-- =============================================================================
-- SEED: DATASET DE PRUEBAS COMPLETAS (DEMO)
-- =============================================================================
-- Fecha: 2026-12-02
-- Usuarios objetivo (ya existentes en Supabase):
--   CLIENT  -> zanahoriaconsida@gmail.com (Javier Madrid)
--   TRAINER -> oppositrack.soporte@gmail.com (Daniel Madrid)
--
-- Objetivo:
--   - Vincular cliente y entrenador mediante grupo.
--   - Crear plantillas del entrenador.
--   - Crear entrenamientos COMPLETADOS de todos los tipos:
--       FREE, TEST_SIMULATION, TRAINER_ASSIGNED y NOTE.
--   - Crear series históricas de resultados para las 5 pruebas físicas de
--     "Ejército de Tierra" (gráficas, tendencias y listados).
--   - Crear entrenamientos programados, perdidos y cancelados para probar
--     las pestañas de la lista.
--   - Añadir comentarios, adjuntos y notificaciones.
--
-- Idempotente:
--   Todas las filas de la semilla usan IDs reservados con prefijo de000000-...,
--   de000001-..., etc. Al ejecutar de nuevo se borran solo esas filas y se
--   recrean. No toca datos reales del usuario.
--
-- Ejecutar en Supabase -> SQL Editor (o psql) con un usuario con permisos.
-- =============================================================================

BEGIN;

-- -----------------------------------------------------------------------------
-- 0. Contexto: perfiles actuales
-- -----------------------------------------------------------------------------
CREATE TEMP TABLE demo_profiles ON COMMIT DROP AS
SELECT
    (SELECT id FROM public.profiles
      WHERE email = 'zanahoriaconsida@gmail.com' AND role = 'CLIENT' LIMIT 1) AS client_id,
    (SELECT id FROM public.profiles
      WHERE email = 'oppositrack.soporte@gmail.com' AND role = 'TRAINER' LIMIT 1) AS trainer_id;

DO $$
BEGIN
    IF (SELECT client_id FROM demo_profiles) IS NULL THEN
        RAISE EXCEPTION 'No existe el perfil CLIENT zanahoriaconsida@gmail.com';
    END IF;
    IF (SELECT trainer_id FROM demo_profiles) IS NULL THEN
        RAISE EXCEPTION 'No existe el perfil TRAINER oppositrack.soporte@gmail.com';
    END IF;
END $$;

-- -----------------------------------------------------------------------------
-- 1. Limpieza de la semilla anterior (solo IDs reservados)
-- -----------------------------------------------------------------------------
DELETE FROM public.notifications        WHERE id::text LIKE 'de000008-%';
DELETE FROM public.attachments          WHERE id::text LIKE 'de000007-%';
DELETE FROM public.comments             WHERE id::text LIKE 'de000006-%';
DELETE FROM public.test_results         WHERE id::text LIKE 'de000001-%';
DELETE FROM public.training_exercises   WHERE id::text LIKE 'de00000a-%'
                                           OR id::text LIKE 'de00000b-%'
                                           OR id::text LIKE 'de00000c-%';
DELETE FROM public.trainings            WHERE id::text LIKE 'de000000-%';
DELETE FROM public.template_exercises   WHERE id::text LIKE 'de000003-%';
DELETE FROM public.training_templates   WHERE id::text LIKE 'de000002-%';
DELETE FROM public.group_memberships    WHERE id::text LIKE 'de000005-%';
DELETE FROM public.trainer_groups       WHERE id::text LIKE 'de000004-%';

-- -----------------------------------------------------------------------------
-- 2. Perfiles: completar datos y garantizar la vinculación cliente-entrenador
-- -----------------------------------------------------------------------------
UPDATE public.profiles AS p
SET
    trainer_id = dp.trainer_id,
    weight = 74.5,
    height = 178,
    location = 'Madrid',
    additional_info = 'Opositor a Ejército de Tierra. Compagina el entrenamiento con turnos de trabajo; suele entrenar por la tarde.',
    updated_at = now()
FROM demo_profiles dp
WHERE p.id = dp.client_id AND p.role = 'CLIENT';

UPDATE public.profiles AS p
SET
    description = 'Entrenador personal especializado en preparación física para oposiciones. Trabajo fuerza, resistencia y técnica de pruebas oficiales.',
    location = 'Madrid',
    social_links = '["https://instagram.com/danielmadrid_entrenador","https://www.youtube.com/@danielmadridentrena"]'::jsonb,
    subscription_expires_at = '2027-12-31 23:59:59+00',
    updated_at = now()
FROM demo_profiles dp
WHERE p.id = dp.trainer_id AND p.role = 'TRAINER';

-- -----------------------------------------------------------------------------
-- 3. Grupos del entrenador y membresía del cliente
-- -----------------------------------------------------------------------------
INSERT INTO public.trainer_groups
    (id, trainer_id, name, description, invitation_code, max_members,
     opposition_type_id, is_active, created_at, updated_at)
SELECT
    g.id,
    dp.trainer_id,
    g.name,
    g.description,
    g.invitation_code,
    g.max_members,
    (SELECT id FROM public.opposition_types WHERE name = 'Ejército de Tierra'),
    g.is_active,
    now() - make_interval(days => g.days_ago),
    now() - interval '2 days'
FROM demo_profiles dp
CROSS JOIN (VALUES
    ('de000004-0000-4000-8000-000000000001'::uuid,
     'Preparación Oposición Ejército de Tierra',
     'Grupo principal de preparación física para la convocatoria de Ejército de Tierra.',
     'EJER26', 20, true, 200),
    ('de000004-0000-4000-8000-000000000002'::uuid,
     'Refuerzo de fuerza',
     'Grupo abierto para trabajar fuerza y prevención de lesiones. Únete con el código FUER26.',
     'FUER26', 15, true, 90),
    ('de000004-0000-4000-8000-000000000003'::uuid,
     'Grupo antiguo 2025',
     'Grupo de la preparación anterior, conservado como histórico inactivo.',
     'ANTE25', 10, false, 420)
) AS g(id, name, description, invitation_code, max_members, is_active, days_ago);

INSERT INTO public.group_memberships
    (id, group_id, client_id, opposition_type_id, role, status, joined_at)
SELECT
    'de000005-0000-4000-8000-000000000001'::uuid,
    'de000004-0000-4000-8000-000000000001'::uuid,
    dp.client_id,
    (SELECT id FROM public.opposition_types WHERE name = 'Ejército de Tierra'),
    'MEMBER', 'ACTIVE', now() - interval '190 days'
FROM demo_profiles dp;

-- -----------------------------------------------------------------------------
-- 4. Plantillas del entrenador
-- -----------------------------------------------------------------------------
INSERT INTO public.training_templates
    (id, trainer_id, name, description, category, difficulty,
     estimated_duration, tags, created_at, updated_at)
SELECT
    t.id, dp.trainer_id, t.name, t.description, t.category, t.difficulty,
    t.estimated_duration, t.tags, now() - make_interval(days => t.days_ago), now() - interval '5 days'
FROM demo_profiles dp
CROSS JOIN (VALUES
    ('de000002-0000-4000-8000-000000000001'::uuid,
     'Fuerza de base: cuerpo completo',
     'Sesión de fuerza con ejercicios básicos y progresión de cargas.',
     'STRENGTH', 'INTERMEDIATE', 60,
     ARRAY['fuerza', 'full-body', 'progresión'], 180),
    ('de000002-0000-4000-8000-000000000002'::uuid,
     'Cardio y resistencia 5K',
     'Trabajo aeróbico con series y rodaje suave para mejorar el 3.000 m.',
     'CARDIO', 'BEGINNER', 45,
     ARRAY['cardio', 'resistencia', '3k'], 170),
    ('de000002-0000-4000-8000-000000000003'::uuid,
     'Movilidad y prevención',
     'Rutina de movilidad articular y estiramientos para recuperar entre sesiones.',
     'FLEXIBILITY', 'BEGINNER', 30,
     ARRAY['movilidad', 'prevención', 'recuperación'], 160),
    ('de000002-0000-4000-8000-000000000004'::uuid,
     'Simulación completa Ejército de Tierra',
     'Circuito que reproduce las cinco pruebas físicas de la convocatoria.',
     'TEST_SIMULATION', 'ADVANCED', 75,
     ARRAY['simulación', 'ejército', 'pruebas'], 150),
    ('de000002-0000-4000-8000-000000000005'::uuid,
     'Circuito mixto de alta intensidad',
     'Combinación de fuerza y cardio en formato circuito con poco descanso.',
     'MIXED', 'ADVANCED', 50,
     ARRAY['hiit', 'circuito', 'mixto'], 140)
) AS t(id, name, description, category, difficulty, estimated_duration, tags, days_ago);

INSERT INTO public.template_exercises
    (id, template_id, physical_test_id, exercise_name, sets, repetitions,
     rest_time, notes, order_index, created_at)
VALUES
    -- Plantilla 1: fuerza
    ('de000003-0000-4000-8000-000000000001'::uuid,
     'de000002-0000-4000-8000-000000000001'::uuid, NULL,
     'Sentadilla con barra', 4, 8, 90, 'Bajar controlando hasta paralelo.', 0, now() - interval '180 days'),
    ('de000003-0000-4000-8000-000000000002'::uuid,
     'de000002-0000-4000-8000-000000000001'::uuid, NULL,
     'Press banca', 4, 8, 90, 'Agarre medio; no rebotar en el pecho.', 1, now() - interval '180 days'),
    ('de000003-0000-4000-8000-000000000003'::uuid,
     'de000002-0000-4000-8000-000000000001'::uuid, NULL,
     'Remo con mancuerna', 3, 10, 60, 'Una mano apoyada en banco.', 2, now() - interval '180 days'),
    ('de000003-0000-4000-8000-000000000004'::uuid,
     'de000002-0000-4000-8000-000000000001'::uuid, NULL,
     'Plancha abdominal', 3, NULL, 45, 'Mantener 45 segundos por serie.', 3, now() - interval '180 days'),

    -- Plantilla 2: cardio
    ('de000003-0000-4000-8000-000000000005'::uuid,
     'de000002-0000-4000-8000-000000000002'::uuid, NULL,
     'Rodaje continuo', 1, NULL, 0, '30 minutos a ritmo suave (65-75% FC).', 0, now() - interval '170 days'),
    ('de000003-0000-4000-8000-000000000006'::uuid,
     'de000002-0000-4000-8000-000000000002'::uuid, NULL,
     'Series de 400 m', 6, NULL, 90, '6 series de 400 m a ritmo de 3.000 m.', 1, now() - interval '170 days'),
    ('de000003-0000-4000-8000-000000000007'::uuid,
     'de000002-0000-4000-8000-000000000002'::uuid, NULL,
     'Enfriamiento', 1, NULL, 0, '10 minutos de trote muy suave y estiramientos.', 2, now() - interval '170 days'),

    -- Plantilla 3: movilidad
    ('de000003-0000-4000-8000-000000000008'::uuid,
     'de000002-0000-4000-8000-000000000003'::uuid, NULL,
     'Movilidad de cadera', 3, 10, 30, 'Círculos controlados en ambos sentidos.', 0, now() - interval '160 days'),
    ('de000003-0000-4000-8000-000000000009'::uuid,
     'de000002-0000-4000-8000-000000000003'::uuid, NULL,
     'Estiramiento isquiotibiales', 3, NULL, 30, 'Mantener 30 segundos por pierna.', 1, now() - interval '160 days'),
    ('de000003-0000-4000-8000-000000000010'::uuid,
     'de000002-0000-4000-8000-000000000003'::uuid, NULL,
     'Movilidad torácica', 2, 10, 30, 'Rotaciones lentas con apoyo.', 2, now() - interval '160 days'),

    -- Plantilla 4: simulación completa
    ('de000003-0000-4000-8000-000000000011'::uuid,
     'de000002-0000-4000-8000-000000000004'::uuid,
     (SELECT id FROM public.physical_tests WHERE name = 'Carrera de resistencia: 3.000 metros' AND opposition_type_id = (SELECT id FROM public.opposition_types WHERE name = 'Ejército de Tierra') LIMIT 1),
     'Carrera de resistencia: 3.000 metros', 1, NULL, 300, 'Calentar 15 minutos antes de la prueba.', 0, now() - interval '150 days'),
    ('de000003-0000-4000-8000-000000000012'::uuid,
     'de000002-0000-4000-8000-000000000004'::uuid,
     (SELECT id FROM public.physical_tests WHERE name = 'Flexiones de brazos (fondos)' AND opposition_type_id = (SELECT id FROM public.opposition_types WHERE name = 'Ejército de Tierra') LIMIT 1),
     'Flexiones de brazos (fondos)', 1, NULL, 300, 'Codos a 90 grados; cuerpo alineado.', 1, now() - interval '150 days'),
    ('de000003-0000-4000-8000-000000000013'::uuid,
     'de000002-0000-4000-8000-000000000004'::uuid,
     (SELECT id FROM public.physical_tests WHERE name = 'Abdominales' AND opposition_type_id = (SELECT id FROM public.opposition_types WHERE name = 'Ejército de Tierra') LIMIT 1),
     'Abdominales', 1, NULL, 300, 'Manos en la nuca, codos a rodillas.', 2, now() - interval '150 days'),
    ('de000003-0000-4000-8000-000000000014'::uuid,
     'de000002-0000-4000-8000-000000000004'::uuid,
     (SELECT id FROM public.physical_tests WHERE name = 'Carrera de velocidad: 50 metros' AND opposition_type_id = (SELECT id FROM public.opposition_types WHERE name = 'Ejército de Tierra') LIMIT 1),
     'Carrera de velocidad: 50 metros', 1, NULL, 300, 'Salida explosiva; dos intentos.', 3, now() - interval '150 days'),
    ('de000003-0000-4000-8000-000000000015'::uuid,
     'de000002-0000-4000-8000-000000000004'::uuid,
     (SELECT id FROM public.physical_tests WHERE name = 'Natación: 25 metros' AND opposition_type_id = (SELECT id FROM public.opposition_types WHERE name = 'Ejército de Tierra') LIMIT 1),
     'Natación: 25 metros', 1, NULL, 300, 'Salida desde dentro del agua.', 4, now() - interval '150 days'),

    -- Plantilla 5: circuito mixto
    ('de000003-0000-4000-8000-000000000016'::uuid,
     'de000002-0000-4000-8000-000000000005'::uuid, NULL,
     'Thruster con mancuernas', 4, 10, 60, 'Sentadilla y press en un solo movimiento.', 0, now() - interval '140 days'),
    ('de000003-0000-4000-8000-000000000017'::uuid,
     'de000002-0000-4000-8000-000000000005'::uuid, NULL,
     'Burpees', 4, 12, 60, 'Ritmo constante, sin parar.', 1, now() - interval '140 days'),
    ('de000003-0000-4000-8000-000000000018'::uuid,
     'de000002-0000-4000-8000-000000000005'::uuid, NULL,
     'Remo en máquina', 3, 12, 60, 'Espalda recta y tirón al abdomen.', 2, now() - interval '140 days'),
    ('de000003-0000-4000-8000-000000000019'::uuid,
     'de000002-0000-4000-8000-000000000005'::uuid, NULL,
     'Carrera final', 1, NULL, 0, '15 minutos a ritmo medio para cerrar.', 3, now() - interval '140 days');

-- -----------------------------------------------------------------------------
-- 5. Entrenamientos FREE completados (autogestionados por el cliente)
-- -----------------------------------------------------------------------------
CREATE TEMP TABLE demo_free_trainings
    (seq int, title text, description text, days_ago int, hour int,
     category text, difficulty text, duration int)
ON COMMIT DROP;

INSERT INTO demo_free_trainings VALUES
    (1, 'Circuito de fuerza total',
     'Circuito de 4 vueltas: sentadilla goblet, zancadas, flexiones y plancha. Descanso de 60 segundos entre estaciones.',
     170, 18, 'STRENGTH', 'INTERMEDIATE', 60),
    (2, 'Series en cuesta',
     'Calentamiento de 15 minutos y 8 series de 60 metros en cuesta al 90% de intensidad. Bajar caminando.',
     140, 18, 'CARDIO', 'ADVANCED', 45),
    (3, 'Cardio continuo 8K',
     'Rodaje continuo de 8 kilómetros a ritmo cómodo, con las últimas 4 vueltas algo más rápidas.',
     112, 17, 'CARDIO', 'INTERMEDIATE', 55),
    (4, 'Core y estabilidad',
     'Trabajo de plancha frontal, plancha lateral, hollow hold y puente de glúteo. Prioriza la técnica.',
     84, 19, 'STRENGTH', 'BEGINNER', 35),
    (5, 'Natación técnica',
     '400 metros de técnica, 8 series de 50 metros y 200 metros de enfriamiento. Foco en la respiración.',
     56, 20, 'CARDIO', 'INTERMEDIATE', 40),
    (6, 'Circuito full body',
     'Cinco estaciones: jumpings, sentadillas, flexiones, mountain climbers y remo con goma. 4 vueltas.',
     28, 18, 'MIXED', 'INTERMEDIATE', 50),
    (7, 'Movilidad y estiramientos',
     'Sesión suave de movilidad de cadera, tobillo y hombro. Estiramientos de cadena posterior al final.',
     14, 20, 'FLEXIBILITY', 'BEGINNER', 30),
    (8, 'Tirada larga 6K',
     'Tirada aeróbica de 6 kilómetros a ritmo conversacional. Último kilómetro progresivo.',
     6, 9, 'CARDIO', 'INTERMEDIATE', 45),
    (9, 'Fuerza: empuje y tracción',
     'Flexiones, dominadas asistidas, press militar con mancuernas y remo invertido. 4 series de cada uno.',
     2, 18, 'STRENGTH', 'INTERMEDIATE', 50),
    (10, 'Recuperación activa',
     'Paseo de 20 minutos y estiramientos suaves. Sesión de descanso activo tras la simulación.',
     0, 8, 'FLEXIBILITY', 'BEGINNER', 25);

INSERT INTO public.trainings
    (id, client_id, trainer_id, group_id, title, description, scheduled_date,
     status, training_type, physical_test_id, completed_at, created_at, updated_at,
     template_id, difficulty, category, estimated_duration, color)
SELECT
    ('de000000-0000-4000-8000-' || lpad(d.seq::text, 12, '0'))::uuid,
    dp.client_id,
    NULL,
    NULL,
    d.title,
    d.description,
    date_trunc('day', now()) - make_interval(days => d.days_ago) + make_interval(hours => d.hour),
    'COMPLETED',
    'FREE',
    NULL,
    date_trunc('day', now()) - make_interval(days => d.days_ago) + make_interval(hours => d.hour) + make_interval(mins => d.duration),
    date_trunc('day', now()) - make_interval(days => d.days_ago) - interval '2 days',
    date_trunc('day', now()) - make_interval(days => d.days_ago) + make_interval(hours => d.hour) + make_interval(mins => d.duration),
    NULL,
    d.difficulty,
    d.category,
    d.duration,
    NULL
FROM demo_free_trainings d
CROSS JOIN demo_profiles dp
ORDER BY d.seq;

CREATE TEMP TABLE demo_free_exercises
    (training_seq int, order_index int, exercise_name text, sets int, repetitions int,
     duration_seconds int, distance_meters numeric, notes text)
ON COMMIT DROP;

INSERT INTO demo_free_exercises VALUES
    (1, 0, 'Sentadilla goblet', 4, 12, NULL, NULL, 'Peso moderado, bajar controlado.'),
    (1, 1, 'Zancadas alternas', 3, 12, NULL, NULL, '12 por pierna.'),
    (1, 2, 'Plancha frontal', 3, NULL, 45, NULL, '45 segundos por serie.'),
    (2, 0, 'Sprint 60 m', 8, 1, NULL, 60, 'Recuperación caminando la bajada.'),
    (2, 1, 'Trote suave', 1, NULL, 900, NULL, 'Calentamiento y enfriamiento.'),
    (3, 0, 'Carrera continua', 1, NULL, 3000, 8000, 'Ritmo cómodo, último kilómetro progresivo.'),
    (4, 0, 'Plancha lateral', 3, NULL, 30, NULL, '30 segundos por lado.'),
    (4, 1, 'Hollow hold', 3, NULL, 20, NULL, 'Lumbar pegada al suelo.'),
    (4, 2, 'Puente de glúteo', 3, 15, NULL, NULL, 'Apretar glúteo arriba.'),
    (5, 0, 'Natación técnica', 1, NULL, 600, 400, 'Foco en respiración bilateral.'),
    (5, 1, 'Series 50 m', 8, 1, NULL, 50, 'Descanso de 20 segundos.'),
    (6, 0, 'Jumping jacks', 3, NULL, 30, NULL, '30 segundos por vuelta.'),
    (6, 1, 'Mountain climbers', 3, 20, NULL, NULL, 'Rodillas al pecho a ritmo alto.'),
    (7, 0, 'Estiramiento cadena posterior', 3, NULL, 30, NULL, 'Isquiotibiales y gemelos.'),
    (7, 1, 'Movilidad de hombro', 3, 10, NULL, NULL, 'Círculos y rotaciones externas.'),
    (8, 0, 'Tirada larga', 1, NULL, 2400, 6000, 'Ritmo conversacional.'),
    (9, 0, 'Flexiones', 4, 15, NULL, NULL, 'Codos a 45 grados.'),
    (9, 1, 'Dominadas asistidas', 4, 8, NULL, NULL, 'Usar goma si hace falta.'),
    (9, 2, 'Press militar', 4, 10, NULL, NULL, 'Mancuernas a la altura de los hombros.'),
    (10, 0, 'Paseo suave', 1, NULL, 1200, NULL, 'Ritmo cómodo.'),
    (10, 1, 'Estiramientos suaves', 1, NULL, 600, NULL, 'Sin rebotes.');

INSERT INTO public.training_exercises
    (id, training_id, physical_test_id, exercise_name, sets, repetitions,
     duration_seconds, distance_meters, notes, order_index, created_at, target_value)
SELECT
    ('de00000b-0000-4000-8000-' || lpad((e.training_seq * 100 + e.order_index)::text, 12, '0'))::uuid,
    ('de000000-0000-4000-8000-' || lpad(e.training_seq::text, 12, '0'))::uuid,
    NULL, e.exercise_name, e.sets, e.repetitions, e.duration_seconds, e.distance_meters,
    e.notes, e.order_index,
    date_trunc('day', now()) - make_interval(days => d.days_ago) - interval '2 days',
    NULL
FROM demo_free_exercises e
JOIN demo_free_trainings d ON d.seq = e.training_seq;

-- -----------------------------------------------------------------------------
-- 6. Entrenamientos TRAINER_ASSIGNED completados (asignados por el entrenador)
-- -----------------------------------------------------------------------------
CREATE TEMP TABLE demo_trainer_trainings
    (seq int, title text, description text, days_ago int, category text,
     difficulty text, duration int, template_seq int, in_group boolean)
ON COMMIT DROP;

INSERT INTO demo_trainer_trainings VALUES
    (11, 'Fuerza asignada: tren superior',
     'Sesión de fuerza asignada por el entrenador. Incide en press banca, remo y plancha.',
     150, 'STRENGTH', 'INTERMEDIATE', 60, 1, true),
    (12, 'Circuito cardio asignado',
     'Trabajo aeróbico con rodaje y series de 400 metros. Controla las pulsaciones.',
     120, 'CARDIO', 'BEGINNER', 45, 2, false),
    (13, 'Movilidad asignada',
     'Rutina de movilidad para recuperar después de las series. No fuerces el rango de movimiento.',
     90, 'FLEXIBILITY', 'BEGINNER', 30, 3, true),
    (14, 'Simulación de pruebas asignada',
     'Repaso completo de las cinco pruebas con el entrenador. Se registran marcas parciales.',
     60, 'TEST_SIMULATION', 'ADVANCED', 75, 4, true),
    (15, 'Fuerza asignada: tren inferior',
     'Sentadilla y peso muerto con cargas moderadas. Prioriza la técnica sobre el peso.',
     35, 'STRENGTH', 'INTERMEDIATE', 60, 1, true),
    (16, 'Circuito mixto asignado',
     'Circuito de alta intensidad con thrusters, burpees y remo. Descanso de 60 segundos.',
     21, 'MIXED', 'ADVANCED', 50, 5, false),
    (17, 'Cardio asignado: series',
     'Series de 400 metros a ritmo de 3.000 m con recuperación completa.',
     9, 'CARDIO', 'INTERMEDIATE', 45, 2, true),
    (18, 'Movilidad asignada: cadera',
     'Sesión corta de movilidad de cadera y estiramientos. Ideal para el día después de fuerza.',
     3, 'FLEXIBILITY', 'BEGINNER', 30, 3, true);

INSERT INTO public.trainings
    (id, client_id, trainer_id, group_id, title, description, scheduled_date,
     status, training_type, physical_test_id, completed_at, created_at, updated_at,
     template_id, difficulty, category, estimated_duration, color)
SELECT
    ('de000000-0000-4000-8000-' || lpad(d.seq::text, 12, '0'))::uuid,
    dp.client_id,
    dp.trainer_id,
    CASE WHEN d.in_group THEN 'de000004-0000-4000-8000-000000000001'::uuid ELSE NULL END,
    d.title,
    d.description,
    date_trunc('day', now()) - make_interval(days => d.days_ago) + interval '18 hours',
    'COMPLETED',
    'TRAINER_ASSIGNED',
    NULL,
    date_trunc('day', now()) - make_interval(days => d.days_ago) + interval '18 hours' + make_interval(mins => d.duration),
    date_trunc('day', now()) - make_interval(days => d.days_ago) - interval '3 days',
    date_trunc('day', now()) - make_interval(days => d.days_ago) + interval '18 hours' + make_interval(mins => d.duration),
    ('de000002-0000-4000-8000-' || lpad(d.template_seq::text, 12, '0'))::uuid,
    d.difficulty,
    d.category,
    d.duration,
    NULL
FROM demo_trainer_trainings d
CROSS JOIN demo_profiles dp
ORDER BY d.seq;

-- Copia los ejercicios de la plantilla asignada a cada entrenamiento
INSERT INTO public.training_exercises
    (id, training_id, physical_test_id, exercise_name, sets, repetitions,
     duration_seconds, distance_meters, notes, order_index, created_at, target_value)
SELECT
    ('de00000a-0000-4000-8000-' || lpad((d.seq * 100 + te.order_index)::text, 12, '0'))::uuid,
    t.id,
    te.physical_test_id,
    te.exercise_name,
    te.sets,
    te.repetitions,
    NULL,
    NULL,
    te.notes,
    te.order_index,
    t.created_at,
    NULL
FROM demo_trainer_trainings d
JOIN public.trainings t
  ON t.id = ('de000000-0000-4000-8000-' || lpad(d.seq::text, 12, '0'))::uuid
JOIN public.template_exercises te
  ON te.template_id = ('de000002-0000-4000-8000-' || lpad(d.template_seq::text, 12, '0'))::uuid;

-- -----------------------------------------------------------------------------
-- 7. Simulaciones TEST_SIMULATION completadas y resultados de las 5 pruebas
-- -----------------------------------------------------------------------------
-- Serie de 8 intentos por prueba, desde hace 165 días hasta hoy.
-- El último valor de cada serie supera el criterio masculino de la oposición.
CREATE TEMP TABLE demo_test_series
    (test_idx int, test_name text, days_ago int[], results numeric[])
ON COMMIT DROP;

INSERT INTO demo_test_series VALUES
    (1, 'Carrera de resistencia: 3.000 metros',
     ARRAY[165, 135, 105, 75, 45, 21, 1, 0],
     ARRAY[995, 968, 945, 918, 890, 868, 848, 838]),
    (2, 'Flexiones de brazos (fondos)',
     ARRAY[165, 135, 105, 75, 45, 21, 1, 0],
     ARRAY[10, 11, 13, 14, 16, 18, 21, 23]),
    (3, 'Abdominales',
     ARRAY[165, 135, 105, 75, 45, 21, 1, 0],
     ARRAY[14, 16, 18, 20, 22, 25, 28, 31]),
    (4, 'Carrera de velocidad: 50 metros',
     ARRAY[165, 135, 105, 75, 45, 21, 1, 0],
     ARRAY[10.1, 9.8, 9.6, 9.4, 9.2, 9.0, 8.8, 8.4]),
    (5, 'Natación: 25 metros',
     ARRAY[165, 135, 105, 75, 45, 21, 1, 0],
     ARRAY[62, 59, 56, 53, 50, 48, 46, 44]);

INSERT INTO public.trainings
    (id, client_id, trainer_id, group_id, title, description, scheduled_date,
     status, training_type, physical_test_id, completed_at, created_at, updated_at,
     template_id, difficulty, category, estimated_duration, color)
SELECT
    ('de000000-0000-4000-8000-' || lpad((s.test_idx * 100 + u.ord)::text, 12, '0'))::uuid,
    dp.client_id,
    NULL,
    NULL,
    s.test_name,
    'Simulación de prueba física: ' || s.test_name || '. Calentamiento específico, ejecución de la prueba y registro del resultado.',
    CASE
        WHEN u.days = 0 THEN now()
        ELSE date_trunc('day', now()) - make_interval(days => u.days) + interval '18 hours'
    END,
    'COMPLETED',
    'TEST_SIMULATION',
    pt.id,
    CASE
        WHEN u.days = 0 THEN now()
        ELSE date_trunc('day', now()) - make_interval(days => u.days) + interval '18 hours' + interval '30 minutes'
    END,
    CASE
        WHEN u.days = 0 THEN now() - interval '1 day'
        ELSE date_trunc('day', now()) - make_interval(days => u.days) - interval '1 day'
    END,
    CASE
        WHEN u.days = 0 THEN now()
        ELSE date_trunc('day', now()) - make_interval(days => u.days) + interval '18 hours' + interval '30 minutes'
    END,
    NULL,
    'INTERMEDIATE',
    'TEST_SIMULATION',
    45,
    NULL
FROM demo_test_series s
CROSS JOIN LATERAL unnest(s.days_ago, s.results) WITH ORDINALITY AS u(days, result, ord)
JOIN public.physical_tests pt
  ON pt.name = s.test_name
 AND pt.opposition_type_id = (SELECT id FROM public.opposition_types WHERE name = 'Ejército de Tierra')
CROSS JOIN demo_profiles dp;

INSERT INTO public.test_results
    (id, client_id, physical_test_id, training_id, value, passed,
     recorded_date, notes, created_at)
SELECT
    ('de000001-0000-4000-8000-' || lpad((s.test_idx * 100 + u.ord)::text, 12, '0'))::uuid,
    dp.client_id,
    t.physical_test_id,
    t.id,
    u.result,
    CASE
        WHEN pt.measurement_unit = 'TIME'
            THEN u.result <= (pt.passing_criteria -> 'male' ->> 'max')::numeric
        ELSE
            u.result >= (pt.passing_criteria -> 'male' ->> 'min')::numeric
    END,
    t.completed_at,
    CASE
        WHEN u.ord = 1 THEN 'Primera medición de referencia.'
        WHEN u.ord = cardinality(s.results) THEN 'Mejor marca hasta la fecha.'
        ELSE NULL
    END,
    t.completed_at
FROM demo_test_series s
CROSS JOIN LATERAL unnest(s.days_ago, s.results) WITH ORDINALITY AS u(days, result, ord)
JOIN public.trainings t
  ON t.id = ('de000000-0000-4000-8000-' || lpad((s.test_idx * 100 + u.ord)::text, 12, '0'))::uuid
JOIN public.physical_tests pt ON pt.id = t.physical_test_id
CROSS JOIN demo_profiles dp;

-- -----------------------------------------------------------------------------
-- 8. NOTAS (training_type = NOTE): anotaciones del calendario
-- -----------------------------------------------------------------------------
CREATE TEMP TABLE demo_notes
    (seq int, title text, description text, day_offset int, color text)
ON COMMIT DROP;

INSERT INTO demo_notes VALUES
    (71, 'Nota: molestias lumbares',
     'Molestia leve en la zona lumbar tras el circuito. Bajar carga en peso muerto y avisar al entrenador.',
     -60, '#FF9800'),
    (72, 'Nota: revisar técnica de salida',
     'Grabar la salida de 50 m para corregir el apoyo del pie delantero.',
     -20, '#00897B'),
    (73, 'Nota: comprar zapatillas',
     'Las zapatillas actuales han perdido amortiguación. Buscar unas para entrenamiento mixto.',
     -2, '#1E88E5'),
    (74, 'Nota: convocatoria abierta',
     'Consultar el BOE y revisar requisitos y fechas de inscripción de la convocatoria.',
     3, '#43A047'),
    (75, 'Nota: revisión médica',
     'Pedir cita para el reconocimiento médico previo a la inscripción.',
     10, '#E53935');

INSERT INTO public.trainings
    (id, client_id, trainer_id, group_id, title, description, scheduled_date,
     status, training_type, physical_test_id, completed_at, created_at, updated_at,
     template_id, difficulty, category, estimated_duration, color)
SELECT
    ('de000000-0000-4000-8000-' || lpad(n.seq::text, 12, '0'))::uuid,
    dp.client_id,
    NULL,
    NULL,
    n.title,
    n.description,
    date_trunc('day', now()) + make_interval(days => n.day_offset) + interval '9 hours',
    'SCHEDULED',
    'NOTE',
    NULL,
    NULL,
    now() - interval '1 day',
    now() - interval '1 day',
    NULL,
    NULL,
    NULL,
    NULL,
    n.color
FROM demo_notes n
CROSS JOIN demo_profiles dp
ORDER BY n.seq;

-- -----------------------------------------------------------------------------
-- 9. Entrenamientos programados (SCHEDULED) para listados y calendario
-- -----------------------------------------------------------------------------
CREATE TEMP TABLE demo_upcoming
    (seq int, title text, description text, days_ahead int, hour int,
     training_type text, category text, difficulty text, duration int,
     template_seq int, test_name text, in_group boolean)
ON COMMIT DROP;

INSERT INTO demo_upcoming VALUES
    (61, 'Carrera de resistencia: 3.000 metros',
     'Simulación programada del 3.000 m. Calienta 15 minutos y controla el ritmo por vueltas.',
     1, 18, 'TEST_SIMULATION', 'TEST_SIMULATION', 'INTERMEDIATE', 45,
     NULL, 'Carrera de resistencia: 3.000 metros', false),
    (62, 'Fuerza asignada: tren completo',
     'Sesión de fuerza asignada por el entrenador. Revisa la técnica de sentadilla y press banca.',
     2, 19, 'TRAINER_ASSIGNED', 'STRENGTH', 'INTERMEDIATE', 60,
     1, NULL, true),
    (63, 'Tirada larga 8K',
     'Rodaje largo a ritmo suave. Hidrátate y no busques ritmo de competición.',
     4, 9, 'FREE', 'CARDIO', 'INTERMEDIATE', 55,
     NULL, NULL, false),
    (64, 'Flexiones de brazos (fondos)',
     'Simulación de flexiones. Serie única hasta el fallo técnico; anota las repeticiones válidas.',
     6, 18, 'TEST_SIMULATION', 'TEST_SIMULATION', 'INTERMEDIATE', 30,
     NULL, 'Flexiones de brazos (fondos)', false),
    (65, 'Circuito cardio asignado',
     'Rodaje y series de 400 m asignados por el entrenador.',
     8, 18, 'TRAINER_ASSIGNED', 'CARDIO', 'BEGINNER', 45,
     2, NULL, true),
    (66, 'Cardio',
     'Sesión libre de cardio: 20 minutos de trote suave y 10 minutos de movilidad.',
     0, 19, 'FREE', 'CARDIO', 'BEGINNER', 30,
     NULL, NULL, false);

INSERT INTO public.trainings
    (id, client_id, trainer_id, group_id, title, description, scheduled_date,
     status, training_type, physical_test_id, completed_at, created_at, updated_at,
     template_id, difficulty, category, estimated_duration, color)
SELECT
    ('de000000-0000-4000-8000-' || lpad(u.seq::text, 12, '0'))::uuid,
    dp.client_id,
    CASE WHEN u.training_type = 'TRAINER_ASSIGNED' THEN dp.trainer_id ELSE NULL END,
    CASE WHEN u.in_group THEN 'de000004-0000-4000-8000-000000000001'::uuid ELSE NULL END,
    u.title,
    u.description,
    date_trunc('day', now()) + make_interval(days => u.days_ahead) + make_interval(hours => u.hour),
    'SCHEDULED',
    u.training_type,
    CASE WHEN u.test_name IS NOT NULL
         THEN (SELECT id FROM public.physical_tests WHERE name = u.test_name AND opposition_type_id = (SELECT id FROM public.opposition_types WHERE name = 'Ejército de Tierra') LIMIT 1)
         ELSE NULL END,
    NULL,
    now() - interval '2 days',
    now() - interval '2 days',
    CASE WHEN u.template_seq IS NOT NULL
         THEN ('de000002-0000-4000-8000-' || lpad(u.template_seq::text, 12, '0'))::uuid
         ELSE NULL END,
    u.difficulty,
    u.category,
    u.duration,
    NULL
FROM demo_upcoming u
CROSS JOIN demo_profiles dp
ORDER BY u.seq;

-- Ejercicios de los entrenamientos programados que usan plantilla
INSERT INTO public.training_exercises
    (id, training_id, physical_test_id, exercise_name, sets, repetitions,
     duration_seconds, distance_meters, notes, order_index, created_at, target_value)
SELECT
    ('de00000c-0000-4000-8000-' || lpad((u.seq * 100 + te.order_index)::text, 12, '0'))::uuid,
    t.id,
    te.physical_test_id,
    te.exercise_name,
    te.sets,
    te.repetitions,
    NULL,
    NULL,
    te.notes,
    te.order_index,
    t.created_at,
    NULL
FROM demo_upcoming u
JOIN public.trainings t
  ON t.id = ('de000000-0000-4000-8000-' || lpad(u.seq::text, 12, '0'))::uuid
JOIN public.template_exercises te
  ON te.template_id = ('de000002-0000-4000-8000-' || lpad(u.template_seq::text, 12, '0'))::uuid
WHERE u.template_seq IS NOT NULL;

-- -----------------------------------------------------------------------------
-- 10. Entrenamientos perdidos y cancelados (pestaña "Perdidos")
-- -----------------------------------------------------------------------------
CREATE TEMP TABLE demo_missed
    (seq int, title text, description text, days_ago int, status text,
     training_type text, category text, difficulty text, duration int,
     template_seq int, test_name text, in_group boolean)
ON COMMIT DROP;

INSERT INTO demo_missed VALUES
    (76, 'Series de velocidad',
     'Sesión de series cortas que no se pudo completar por falta de tiempo.',
     4, 'MISSED', 'FREE', 'CARDIO', 'INTERMEDIATE', 40,
     NULL, NULL, false),
    (77, 'Fuerza asignada: core',
     'Entrenamiento asignado que se perdió por trabajo. Pendiente de recuperar.',
     12, 'MISSED', 'TRAINER_ASSIGNED', 'STRENGTH', 'INTERMEDIATE', 40,
     1, NULL, true),
    (78, 'Natación: técnica',
     'Sesión libre cancelada por cierre de la piscina.',
     18, 'CANCELLED', 'FREE', 'CARDIO', 'BEGINNER', 40,
     NULL, NULL, false),
    (79, 'Simulación: abdominales',
     'Simulación de abdominales que no se realizó. Queda como registro para repetirla.',
     25, 'MISSED', 'TEST_SIMULATION', 'TEST_SIMULATION', 'INTERMEDIATE', 30,
     NULL, 'Abdominales', false);

INSERT INTO public.trainings
    (id, client_id, trainer_id, group_id, title, description, scheduled_date,
     status, training_type, physical_test_id, completed_at, created_at, updated_at,
     template_id, difficulty, category, estimated_duration, color)
SELECT
    ('de000000-0000-4000-8000-' || lpad(m.seq::text, 12, '0'))::uuid,
    dp.client_id,
    CASE WHEN m.training_type = 'TRAINER_ASSIGNED' THEN dp.trainer_id ELSE NULL END,
    CASE WHEN m.in_group THEN 'de000004-0000-4000-8000-000000000001'::uuid ELSE NULL END,
    m.title,
    m.description,
    date_trunc('day', now()) - make_interval(days => m.days_ago) + interval '18 hours',
    m.status,
    m.training_type,
    CASE WHEN m.test_name IS NOT NULL
         THEN (SELECT id FROM public.physical_tests WHERE name = m.test_name AND opposition_type_id = (SELECT id FROM public.opposition_types WHERE name = 'Ejército de Tierra') LIMIT 1)
         ELSE NULL END,
    NULL,
    date_trunc('day', now()) - make_interval(days => m.days_ago) - interval '4 days',
    date_trunc('day', now()) - make_interval(days => m.days_ago) - interval '4 days',
    CASE WHEN m.template_seq IS NOT NULL
         THEN ('de000002-0000-4000-8000-' || lpad(m.template_seq::text, 12, '0'))::uuid
         ELSE NULL END,
    m.difficulty,
    m.category,
    m.duration,
    NULL
FROM demo_missed m
CROSS JOIN demo_profiles dp
ORDER BY m.seq;

-- -----------------------------------------------------------------------------
-- 11. Comentarios entre cliente y entrenador
-- -----------------------------------------------------------------------------
INSERT INTO public.comments
    (id, training_id, author_id, content, is_private, created_at, updated_at)
SELECT c.id, c.training_id, c.author_id, c.content, c.is_private, c.created_at, c.created_at
FROM demo_profiles dp
CROSS JOIN (VALUES
    ('de000006-0000-4000-8000-000000000001'::uuid,
     'de000000-0000-4000-8000-000000000011'::uuid,
     (SELECT trainer_id FROM demo_profiles),
     'Buen trabajo con la técnica de sentadilla. La próxima semana subimos un poco la carga.',
     false, now() - interval '149 days'),
    ('de000006-0000-4000-8000-000000000002'::uuid,
     'de000000-0000-4000-8000-000000000011'::uuid,
     (SELECT client_id FROM demo_profiles),
     'He notado bastante las piernas al día siguiente, pero sin dolor. Repetimos.',
     false, now() - interval '148 days'),
    ('de000006-0000-4000-8000-000000000003'::uuid,
     'de000000-0000-4000-8000-000000000011'::uuid,
     (SELECT trainer_id FROM demo_profiles),
     'Vigilar las molestias lumbares: reducir el peso muerto si aparecen de nuevo.',
     true, now() - interval '148 days'),
    ('de000006-0000-4000-8000-000000000004'::uuid,
     'de000000-0000-4000-8000-000000000013'::uuid,
     (SELECT trainer_id FROM demo_profiles),
     'Movilidad completada. Insiste en la cadera derecha, que está más rígida.',
     false, now() - interval '89 days'),
    ('de000006-0000-4000-8000-000000000005'::uuid,
     'de000000-0000-4000-8000-000000000018'::uuid,
     (SELECT trainer_id FROM demo_profiles),
     'Sesión de recuperación perfecta para después de la simulación. Mañana descanso.',
     false, now() - interval '2 days'),
    ('de000006-0000-4000-8000-000000000006'::uuid,
     'de000000-0000-4000-8000-000000000010'::uuid,
     (SELECT client_id FROM demo_profiles),
     'Paseo corto y estiramientos. Las piernas responden bien después del esfuerzo de ayer.',
     false, now() - interval '7 hours'),
    ('de000006-0000-4000-8000-000000000007'::uuid,
     'de000000-0000-4000-8000-000000000308'::uuid,
     (SELECT trainer_id FROM demo_profiles),
     'Muy buena progresión en abdominales. Mantén el ritmo y no descuides el core.',
     false, now() - interval '1 day'),
    ('de000006-0000-4000-8000-000000000008'::uuid,
     'de000000-0000-4000-8000-000000000062'::uuid,
     (SELECT trainer_id FROM demo_profiles),
     'Nos vemos el miércoles. Trae la hoja de cargas para revisar la progresión.',
     false, now() - interval '1 day')
) AS c(id, training_id, author_id, content, is_private, created_at);

-- -----------------------------------------------------------------------------
-- 12. Adjuntos de ejemplo
-- -----------------------------------------------------------------------------
INSERT INTO public.attachments
    (id, training_id, uploaded_by, file_name, file_url, file_size, mime_type, created_at)
SELECT a.id, a.training_id, dp.trainer_id, a.file_name, a.file_url, a.file_size, a.mime_type, a.created_at
FROM demo_profiles dp
CROSS JOIN (VALUES
    ('de000007-0000-4000-8000-000000000001'::uuid,
     'de000000-0000-4000-8000-000000000011'::uuid,
     'Plan_fuerza_tren_superior.pdf',
     'https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf',
     13264, 'application/pdf', now() - interval '149 days'),
    ('de000007-0000-4000-8000-000000000002'::uuid,
     'de000000-0000-4000-8000-000000000013'::uuid,
     'Rutina_movilidad_cadera.pdf',
     'https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf',
     13264, 'application/pdf', now() - interval '89 days')
) AS a(id, training_id, file_name, file_url, file_size, mime_type, created_at);

-- -----------------------------------------------------------------------------
-- 13. Notificaciones (cliente y entrenador)
-- -----------------------------------------------------------------------------
INSERT INTO public.notifications
    (id, user_id, type, title, message, related_entity_id, read, read_at, created_at)
SELECT n.id, n.user_id, n.type, n.title, n.message, n.related_entity_id, n.read,
       CASE WHEN n.read THEN n.created_at + interval '1 hour' ELSE NULL END,
       n.created_at
FROM (
    -- Cliente
    SELECT 'de000008-0000-4000-8000-000000000001'::uuid AS id,
           dp.client_id AS user_id,
           'TRAINING_ASSIGNED'::text AS type,
           'Nuevo entrenamiento asignado'::text AS title,
           'Daniel Madrid te ha asignado "Fuerza asignada: tren inferior".'::text AS message,
           'de000000-0000-4000-8000-000000000015'::uuid AS related_entity_id,
           false AS read,
           now() - interval '2 hours' AS created_at
    FROM demo_profiles dp
    UNION ALL
    SELECT 'de000008-0000-4000-8000-000000000002'::uuid, dp.client_id,
           'TEST_RESULT_ADDED', 'Resultado registrado',
           'Tu marca en Abdominales se ha guardado: 31 repeticiones.',
           'de000000-0000-4000-8000-000000000308'::uuid, false, now() - interval '1 day'
    FROM demo_profiles dp
    UNION ALL
    SELECT 'de000008-0000-4000-8000-000000000003'::uuid, dp.client_id,
           'COMMENT_ADDED', 'Nuevo comentario de tu entrenador',
           'Daniel Madrid ha comentado tu entrenamiento de fuerza del tren superior.',
           'de000000-0000-4000-8000-000000000011'::uuid, true, now() - interval '3 days'
    FROM demo_profiles dp
    UNION ALL
    SELECT 'de000008-0000-4000-8000-000000000004'::uuid, dp.client_id,
           'PROGRESS_MILESTONE', '¡Nuevo récord personal!',
           'Has mejorado tu marca en Carrera de resistencia: 3.000 metros.',
           'de000000-0000-4000-8000-000000000108'::uuid, true, now() - interval '5 days'
    FROM demo_profiles dp
    UNION ALL
    SELECT 'de000008-0000-4000-8000-000000000005'::uuid, dp.client_id,
           'TRAINING_REMINDER', 'Entrenamiento mañana',
           'Tienes una simulación de 3.000 metros programada para mañana.',
           'de000000-0000-4000-8000-000000000061'::uuid, false, now() - interval '6 hours'
    FROM demo_profiles dp
    UNION ALL
    SELECT 'de000008-0000-4000-8000-000000000006'::uuid, dp.client_id,
           'GROUP_INVITATION', 'Bienvenido al grupo',
           'Te has unido a "Preparación Oposición Ejército de Tierra".',
           'de000004-0000-4000-8000-000000000001'::uuid, true, now() - interval '15 days'
    FROM demo_profiles dp
    UNION ALL
    -- Entrenador
    SELECT 'de000008-0000-4000-8000-000000000007'::uuid, dp.trainer_id,
           'TRAINING_COMPLETED', 'Entrenamiento completado',
           'Javier Madrid ha completado "Fuerza asignada: tren superior".',
           'de000000-0000-4000-8000-000000000011'::uuid, false, now() - interval '1 hour'
    FROM demo_profiles dp
    UNION ALL
    SELECT 'de000008-0000-4000-8000-000000000008'::uuid, dp.trainer_id,
           'TEST_RESULT_ADDED', 'Nuevo resultado de cliente',
           'Javier Madrid ha registrado 8,4 s en Carrera de velocidad: 50 metros.',
           'de000000-0000-4000-8000-000000000408'::uuid, false, now() - interval '3 hours'
    FROM demo_profiles dp
    UNION ALL
    SELECT 'de000008-0000-4000-8000-000000000009'::uuid, dp.trainer_id,
           'COMMENT_ADDED', 'Comentario de cliente',
           'Javier Madrid ha respondido en el entrenamiento de fuerza del tren superior.',
           'de000000-0000-4000-8000-000000000011'::uuid, true, now() - interval '2 days'
    FROM demo_profiles dp
    UNION ALL
    SELECT 'de000008-0000-4000-8000-000000000010'::uuid, dp.trainer_id,
           'SUBSCRIPTION_EXPIRING', 'Suscripción próxima a caducar',
           'Tu plan TRAINER_BASIC caduca el 31 de diciembre de 2027.',
           NULL, false, now() - interval '2 days'
    FROM demo_profiles dp
    UNION ALL
    SELECT 'de000008-0000-4000-8000-000000000011'::uuid, dp.trainer_id,
           'TRAINING_COMPLETED', 'Entrenamiento completado',
           'Javier Madrid ha completado "Movilidad asignada: cadera".',
           'de000000-0000-4000-8000-000000000018'::uuid, true, now() - interval '3 days'
    FROM demo_profiles dp
    UNION ALL
    SELECT 'de000008-0000-4000-8000-000000000012'::uuid, dp.trainer_id,
           'GENERAL', 'Resumen semanal disponible',
           'Revisa la evolución de tus clientes en la sección de estadísticas.',
           NULL, true, now() - interval '7 days'
    FROM demo_profiles dp
) AS n;

COMMIT;

-- =============================================================================
-- Verificación rápida (ejecutar aparte si se quiere comprobar el resultado)
-- =============================================================================
-- SELECT training_type, status, count(*) FROM public.trainings
-- WHERE id::text LIKE 'de000000-%' GROUP BY 1,2 ORDER BY 1,2;
-- SELECT count(*) AS resultados_demo FROM public.test_results
-- WHERE id::text LIKE 'de000001-%';
-- SELECT count(*) AS grupos_demo FROM public.trainer_groups
-- WHERE id::text LIKE 'de000004-%';
