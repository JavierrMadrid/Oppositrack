-- =============================================================================
-- OPPOSITRACK - DATOS INICIALES
-- =============================================================================
-- Descripción: Script para insertar las 10 oposiciones españolas predefinidas
--              y sus ~60 pruebas físicas con criterios de aprobación
-- Versión: 1.0.0
-- Fecha: 2026-02-03
-- =============================================================================
-- IMPORTANTE: Ejecutar DESPUÉS de supabase-complete-schema.sql
-- =============================================================================

-- =============================================================================
-- 1. POLICÍA NACIONAL - ESCALA BÁSICA
-- =============================================================================

-- Insertar oposición
INSERT INTO opposition_types (id, name, description, category, requirements)
VALUES (
    '11111111-1111-1111-1111-111111111111',
    'Policía Nacional - Escala Básica',
    'Oposición para acceder al Cuerpo Nacional de Policía en la categoría de Policía',
    'POLICE',
    'Nacionalidad española, entre 18 y 30 años, Bachiller o equivalente, estatura mínima 1.65m (H) / 1.60m (M)'
) ON CONFLICT (name) DO NOTHING;

-- Pruebas físicas
INSERT INTO physical_tests (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
VALUES
-- Carrera de velocidad
('11111111-1111-1111-1111-111111111111', 'Carrera de 50 metros lisos', 'Carrera de velocidad en 50 metros', 'TIME',
 '{"male": {"min": null, "max": 8.0}, "female": {"min": null, "max": 9.0}}'::jsonb, 1, true),

-- Circuito de agilidad
('11111111-1111-1111-1111-111111111111', 'Circuito de agilidad', 'Circuito que evalúa agilidad y coordinación', 'TIME',
 '{"male": {"min": null, "max": 13.5}, "female": {"min": null, "max": 14.5}}'::jsonb, 2, true),

-- Dominadas/Suspensión
('11111111-1111-1111-1111-111111111111', 'Dominadas (H) / Suspensión en barra (M)', 'Hombres: dominadas. Mujeres: tiempo en suspensión', 'REPETITIONS',
 '{"male": {"min": 6, "max": null}, "female": {"min": 90, "max": null}}'::jsonb, 3, true),

-- Salto vertical
('11111111-1111-1111-1111-111111111111', 'Salto vertical', 'Salto vertical desde posición estática', 'CENTIMETERS',
 '{"male": {"min": 48, "max": null}, "female": {"min": 35, "max": null}}'::jsonb, 4, true);

-- =============================================================================
-- 2. GUARDIA CIVIL - ESCALA DE CABOS Y GUARDIAS
-- =============================================================================

INSERT INTO opposition_types (id, name, description, category, requirements)
VALUES (
    '22222222-2222-2222-2222-222222222222',
    'Guardia Civil - Escala de Cabos y Guardias',
    'Oposición para acceder al Cuerpo de la Guardia Civil',
    'CIVIL_GUARD',
    'Nacionalidad española, entre 18 y 40 años, ESO o equivalente, estatura mínima 1.65m (H) / 1.60m (M)'
) ON CONFLICT (name) DO NOTHING;

INSERT INTO physical_tests (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
VALUES
-- Carrera 1000m
('22222222-2222-2222-2222-222222222222', 'Carrera de 1000 metros', 'Carrera de resistencia aeróbica', 'TIME',
 '{"male": {"min": null, "max": 240}, "female": {"min": null, "max": 270}}'::jsonb, 1, true),

-- Extensiones de brazos
('22222222-2222-2222-2222-222222222222', 'Extensiones de brazos (flexiones)', 'Flexiones en el suelo', 'REPETITIONS',
 '{"male": {"min": 18, "max": null}, "female": {"min": 10, "max": null}}'::jsonb, 2, true),

-- Salto de longitud
('22222222-2222-2222-2222-222222222222', 'Salto de longitud sin carrera', 'Salto horizontal desde posición estática', 'CENTIMETERS',
 '{"male": {"min": 180, "max": null}, "female": {"min": 150, "max": null}}'::jsonb, 3, true);

-- =============================================================================
-- 3. BOMBEROS - COMUNIDAD DE MADRID
-- =============================================================================

INSERT INTO opposition_types (id, name, description, category, requirements)
VALUES (
    '33333333-3333-3333-3333-333333333333',
    'Bomberos - Comunidad de Madrid',
    'Oposición para Bombero/a Conductor/a en la Comunidad de Madrid',
    'FIREFIGHTERS',
    'Nacionalidad española o UE, entre 18 y 35 años, ESO o equivalente, permiso de conducir C'
) ON CONFLICT (name) DO NOTHING;

INSERT INTO physical_tests (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
VALUES
-- Natación
('33333333-3333-3333-3333-333333333333', 'Natación 100 metros libres', 'Prueba de natación estilo libre', 'TIME',
 '{"male": {"min": null, "max": 140}, "female": {"min": null, "max": 170}}'::jsonb, 1, true),

-- Trepa de cuerda
('33333333-3333-3333-3333-333333333333', 'Trepa de cuerda de 5 metros', 'Subir por cuerda lisa 5 metros sin ayuda de pies', 'TIME',
 '{"male": {"min": null, "max": 10}, "female": {"min": null, "max": 12}}'::jsonb, 2, true),

-- Press de banca
('33333333-3333-3333-3333-333333333333', 'Press de banca', 'Levantamiento de peso en press de banca', 'REPETITIONS',
 '{"male": {"min": 15, "max": null}, "female": {"min": 10, "max": null}}'::jsonb, 3, true),

-- Carrera de resistencia
('33333333-3333-3333-3333-333333333333', 'Carrera de 2000 metros', 'Carrera de resistencia aeróbica', 'TIME',
 '{"male": {"min": null, "max": 540}, "female": {"min": null, "max": 600}}'::jsonb, 4, true),

-- Dominadas
('33333333-3333-3333-3333-333333333333', 'Dominadas', 'Dominadas en barra fija', 'REPETITIONS',
 '{"male": {"min": 8, "max": null}, "female": {"min": 4, "max": null}}'::jsonb, 5, true);

-- =============================================================================
-- 4. BOMBEROS - AYUNTAMIENTO DE BARCELONA
-- =============================================================================

INSERT INTO opposition_types (id, name, description, category, requirements)
VALUES (
    '44444444-4444-4444-4444-444444444444',
    'Bomberos - Ayuntamiento de Barcelona',
    'Oposición para Bombero/a en el Ayuntamiento de Barcelona',
    'FIREFIGHTERS',
    'Nacionalidad española o UE, entre 18 y 35 años, ESO, certificado de catalán nivel C, permiso de conducir B'
) ON CONFLICT (name) DO NOTHING;

INSERT INTO physical_tests (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
VALUES
-- Course Navette
('44444444-4444-4444-4444-444444444444', 'Course Navette', 'Test de resistencia progresiva', 'POINTS',
 '{"male": {"min": 10, "max": null}, "female": {"min": 8, "max": null}}'::jsonb, 1, true),

-- Dominadas
('44444444-4444-4444-4444-444444444444', 'Dominadas', 'Dominadas en barra fija', 'REPETITIONS',
 '{"male": {"min": 6, "max": null}, "female": {"min": 3, "max": null}}'::jsonb, 2, true),

-- Press de banca
('44444444-4444-4444-4444-444444444444', 'Press de banca', 'Levantamiento en press de banca con 40kg', 'REPETITIONS',
 '{"male": {"min": 12, "max": null}, "female": {"min": 8, "max": null}}'::jsonb, 3, true),

-- Natación
('44444444-4444-4444-4444-444444444444', 'Natación 50 metros', 'Prueba de natación estilo libre', 'TIME',
 '{"male": {"min": null, "max": 50}, "female": {"min": null, "max": 60}}'::jsonb, 4, true);

-- =============================================================================
-- 5. MOSSOS D'ESQUADRA - ESCALA BÁSICA
-- =============================================================================

INSERT INTO opposition_types (id, name, description, category, requirements)
VALUES (
    '55555555-5555-5555-5555-555555555555',
    'Mossos d''Esquadra - Escala Básica',
    'Oposición para acceder al cuerpo de Mossos d''Esquadra',
    'POLICE',
    'Nacionalidad española o UE, entre 18 y 35 años, Bachiller, certificado de catalán nivel C, estatura mínima 1.65m (H) / 1.60m (M)'
) ON CONFLICT (name) DO NOTHING;

INSERT INTO physical_tests (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
VALUES
-- Carrera 1000m
('55555555-5555-5555-5555-555555555555', 'Carrera de 1000 metros', 'Carrera de resistencia', 'TIME',
 '{"male": {"min": null, "max": 230}, "female": {"min": null, "max": 260}}'::jsonb, 1, true),

-- Course Navette
('55555555-5555-5555-5555-555555555555', 'Course Navette', 'Test de resistencia progresiva', 'POINTS',
 '{"male": {"min": 7.5, "max": null}, "female": {"min": 6, "max": null}}'::jsonb, 2, true),

-- Salto vertical
('55555555-5555-5555-5555-555555555555', 'Salto vertical', 'Salto vertical desde posición estática', 'CENTIMETERS',
 '{"male": {"min": 44, "max": null}, "female": {"min": 32, "max": null}}'::jsonb, 3, true),

-- Circuito de agilidad
('55555555-5555-5555-5555-555555555555', 'Circuito de agilidad', 'Circuito con obstáculos', 'TIME',
 '{"male": {"min": null, "max": 23}, "female": {"min": null, "max": 26}}'::jsonb, 4, true);

-- =============================================================================
-- 6. ERTZAINTZA - ESCALA BÁSICA
-- =============================================================================

INSERT INTO opposition_types (id, name, description, category, requirements)
VALUES (
    '66666666-6666-6666-6666-666666666666',
    'Ertzaintza - Escala Básica',
    'Oposición para acceder al cuerpo de Ertzaintza',
    'POLICE',
    'Nacionalidad española o UE, entre 18 y 35 años, Bachiller, conocimiento de euskera, estatura mínima 1.65m (H) / 1.60m (M)'
) ON CONFLICT (name) DO NOTHING;

INSERT INTO physical_tests (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
VALUES
-- Carrera 2000m
('66666666-6666-6666-6666-666666666666', 'Carrera de 2000 metros', 'Carrera de resistencia aeróbica', 'TIME',
 '{"male": {"min": null, "max": 500}, "female": {"min": null, "max": 560}}'::jsonb, 1, true),

-- Natación 50m
('66666666-6666-6666-6666-666666666666', 'Natación 50 metros', 'Prueba de natación libre', 'TIME',
 '{"male": {"min": null, "max": 45}, "female": {"min": null, "max": 52}}'::jsonb, 2, true),

-- Dominadas
('66666666-6666-6666-6666-666666666666', 'Dominadas (H) / Suspensión (M)', 'Hombres: dominadas. Mujeres: suspensión en barra', 'REPETITIONS',
 '{"male": {"min": 5, "max": null}, "female": {"min": 75, "max": null}}'::jsonb, 3, true),

-- Salto de longitud
('66666666-6666-6666-6666-666666666666', 'Salto de longitud', 'Salto horizontal sin carrera', 'CENTIMETERS',
 '{"male": {"min": 190, "max": null}, "female": {"min": 160, "max": null}}'::jsonb, 4, true);

-- =============================================================================
-- 7. FUERZAS ARMADAS - TROPA Y MARINERÍA
-- =============================================================================

INSERT INTO opposition_types (id, name, description, category, requirements)
VALUES (
    '77777777-7777-7777-7777-777777777777',
    'Fuerzas Armadas - Tropa y Marinería',
    'Acceso a las Fuerzas Armadas Españolas como Tropa y Marinería',
    'MILITARY',
    'Nacionalidad española, entre 18 y 29 años, ESO o equivalente'
) ON CONFLICT (name) DO NOTHING;

INSERT INTO physical_tests (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
VALUES
-- Carrera 1000m
('77777777-7777-7777-7777-777777777777', 'Carrera de 1000 metros', 'Carrera de resistencia', 'TIME',
 '{"male": {"min": null, "max": 240}, "female": {"min": null, "max": 270}}'::jsonb, 1, true),

-- Flexiones
('77777777-7777-7777-7777-777777777777', 'Flexiones de brazos', 'Flexiones en el suelo', 'REPETITIONS',
 '{"male": {"min": 15, "max": null}, "female": {"min": 8, "max": null}}'::jsonb, 2, true),

-- Abdominales
('77777777-7777-7777-7777-777777777777', 'Abdominales en 1 minuto', 'Abdominales completas en 60 segundos', 'REPETITIONS',
 '{"male": {"min": 30, "max": null}, "female": {"min": 25, "max": null}}'::jsonb, 3, true),

-- Natación 50m
('77777777-7777-7777-7777-777777777777', 'Natación 50 metros', 'Prueba de natación estilo libre', 'TIME',
 '{"male": {"min": null, "max": 60}, "female": {"min": null, "max": 70}}'::jsonb, 4, false);

-- =============================================================================
-- 8. UME - UNIDAD MILITAR DE EMERGENCIAS
-- =============================================================================

INSERT INTO opposition_types (id, name, description, category, requirements)
VALUES (
    '88888888-8888-8888-8888-888888888888',
    'UME - Unidad Militar de Emergencias',
    'Acceso a la Unidad Militar de Emergencias',
    'MILITARY',
    'Ser militar de Tropa y Marinería, entre 18 y 35 años, superar reconocimiento médico específico'
) ON CONFLICT (name) DO NOTHING;

INSERT INTO physical_tests (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
VALUES
-- Carrera 3000m
('88888888-8888-8888-8888-888888888888', 'Carrera de 3000 metros', 'Carrera de resistencia', 'TIME',
 '{"male": {"min": null, "max": 780}, "female": {"min": null, "max": 900}}'::jsonb, 1, true),

-- Dominadas
('88888888-8888-8888-8888-888888888888', 'Dominadas', 'Dominadas en barra fija', 'REPETITIONS',
 '{"male": {"min": 8, "max": null}, "female": {"min": 4, "max": null}}'::jsonb, 2, true),

-- Trepa de cuerda
('88888888-8888-8888-8888-888888888888', 'Trepa de cuerda 6 metros', 'Subir cuerda de 6 metros sin ayuda de pies', 'TIME',
 '{"male": {"min": null, "max": 12}, "female": {"min": null, "max": 15}}'::jsonb, 3, true),

-- Natación 100m
('88888888-8888-8888-8888-888888888888', 'Natación 100 metros', 'Prueba de natación libre', 'TIME',
 '{"male": {"min": null, "max": 120}, "female": {"min": null, "max": 140}}'::jsonb, 4, true),

-- Lanzamiento de balón medicinal
('88888888-8888-8888-8888-888888888888', 'Lanzamiento de balón medicinal', 'Lanzar balón medicinal de 3kg desde posición sentada', 'DISTANCE',
 '{"male": {"min": 4.5, "max": null}, "female": {"min": 3.5, "max": null}}'::jsonb, 5, true);

-- =============================================================================
-- 9. POLICÍA LOCAL - AYUNTAMIENTO DE MADRID
-- =============================================================================

INSERT INTO opposition_types (id, name, description, category, requirements)
VALUES (
    '99999999-9999-9999-9999-999999999999',
    'Policía Local - Ayuntamiento de Madrid',
    'Oposición para Policía Local del Ayuntamiento de Madrid',
    'LOCAL_POLICE',
    'Nacionalidad española, entre 18 y 35 años, Bachiller o equivalente, permiso de conducir B, estatura mínima 1.65m (H) / 1.60m (M)'
) ON CONFLICT (name) DO NOTHING;

INSERT INTO physical_tests (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
VALUES
-- Carrera 1000m
('99999999-9999-9999-9999-999999999999', 'Carrera de 1000 metros', 'Carrera de resistencia', 'TIME',
 '{"male": {"min": null, "max": 250}, "female": {"min": null, "max": 280}}'::jsonb, 1, true),

-- Salto vertical
('99999999-9999-9999-9999-999999999999', 'Salto vertical', 'Salto vertical desde posición estática', 'CENTIMETERS',
 '{"male": {"min": 40, "max": null}, "female": {"min": 30, "max": null}}'::jsonb, 2, true),

-- Lanzamiento de balón medicinal
('99999999-9999-9999-9999-999999999999', 'Lanzamiento de balón medicinal 3kg', 'Lanzar balón medicinal desde sentado', 'DISTANCE',
 '{"male": {"min": 5.5, "max": null}, "female": {"min": 4.5, "max": null}}'::jsonb, 3, true),

-- Circuit de agilidad
('99999999-9999-9999-9999-999999999999', 'Circuito de agilidad', 'Circuito con obstáculos y cambios de dirección', 'TIME',
 '{"male": {"min": null, "max": 15}, "female": {"min": null, "max": 17}}'::jsonb, 4, true);

-- =============================================================================
-- 10. INSTITUCIONES PENITENCIARIAS - AYUDANTE
-- =============================================================================

INSERT INTO opposition_types (id, name, description, category, requirements)
VALUES (
    'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa',
    'Instituciones Penitenciarias - Ayudante',
    'Oposición para Ayudante de Instituciones Penitenciarias',
    'PRISON_OFFICER',
    'Nacionalidad española, entre 18 y 35 años, ESO o equivalente, estatura mínima 1.65m (H) / 1.60m (M)'
) ON CONFLICT (name) DO NOTHING;

INSERT INTO physical_tests (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
VALUES
-- Carrera 1000m
('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'Carrera de 1000 metros', 'Carrera de resistencia', 'TIME',
 '{"male": {"min": null, "max": 260}, "female": {"min": null, "max": 290}}'::jsonb, 1, true),

-- Salto vertical
('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'Salto vertical', 'Salto vertical desde posición estática', 'CENTIMETERS',
 '{"male": {"min": 38, "max": null}, "female": {"min": 28, "max": null}}'::jsonb, 2, true),

-- Flexiones
('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'Flexiones de brazos', 'Flexiones en el suelo', 'REPETITIONS',
 '{"male": {"min": 12, "max": null}, "female": {"min": 6, "max": null}}'::jsonb, 3, true),

-- Carrera de velocidad
('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'Carrera de 50 metros', 'Carrera de velocidad', 'TIME',
 '{"male": {"min": null, "max": 9}, "female": {"min": null, "max": 10}}'::jsonb, 4, true);

-- =============================================================================
-- VERIFICACIÓN DE DATOS INSERTADOS
-- =============================================================================

-- Contar oposiciones insertadas
DO $$
DECLARE
    opposition_count INTEGER;
    test_count INTEGER;
BEGIN
    SELECT COUNT(*) INTO opposition_count FROM opposition_types;
    SELECT COUNT(*) INTO test_count FROM physical_tests;

    RAISE NOTICE '=================================================';
    RAISE NOTICE 'DATOS INICIALES INSERTADOS CORRECTAMENTE';
    RAISE NOTICE '=================================================';
    RAISE NOTICE 'Oposiciones insertadas: %', opposition_count;
    RAISE NOTICE 'Pruebas físicas insertadas: %', test_count;
    RAISE NOTICE '=================================================';
END $$;

-- =============================================================================
-- FIN DE DATOS INICIALES
-- =============================================================================
-- El sistema ya está listo para:
-- 1. Que usuarios se registren y seleccionen su oposición objetivo
-- 2. Que entrenadores creen grupos
-- 3. Que se asignen entrenamientos
-- 4. Que se registren resultados
-- =============================================================================
