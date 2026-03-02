-- =============================================================================
-- SEED: PRUEBAS FÍSICAS DE OPOSICIONES ESPAÑOLAS
-- =============================================================================
-- Fecha: 2026-03-01
-- Fuente: BOE y convocatorias oficiales hasta 2024-2025
--
-- ADVERTENCIA: Los valores corresponden al rango de edad estándar (18-27 años).
-- Las tablas oficiales contemplan criterios diferentes por tramo de edad.
-- Verifica siempre contra la convocatoria en vigor antes de publicar.
--
-- Estructura del JSONB passing_criteria:
--   { "male":   { "min": null, "max": 220.0, "target": null },
--     "female": { "min": null, "max": 260.0, "target": null } }
--
--  - TIME (segundos)        → usar "max"  (cuanto menos, mejor)
--  - REPETITIONS            → usar "min"  (cuanto más, mejor)
--  - CENTIMETERS            → usar "min"  (cuanto más, mejor)
--  - DISTANCE (metros)      → usar "min"  (cuanto más, mejor)
--  - POINTS                 → usar "min"  (cuanto más, mejor)
-- =============================================================================

BEGIN;

-- =============================================================================
-- PARTE 1: NUEVAS OPOSICIONES (las 10 base ya existen del setup)
-- =============================================================================

INSERT INTO opposition_types (name, description, category, requirements, active)
VALUES
    ('Mossos d''Esquadra',
     'Cos de Mossos d''Esquadra - Policía autonómica de Cataluña',
     'POLICE',
     'Nacionalidad española o de la UE, 18-34 años, ESO o equivalente',
     true),

    ('Ertzaintza',
     'Policía del País Vasco',
     'POLICE',
     'Nacionalidad española, 18-35 años, ESO o equivalente, euskera B2',
     true),

    ('Policía Foral de Navarra',
     'Policía Foral de la Comunidad Foral de Navarra',
     'POLICE',
     'Nacionalidad española, 18-35 años, ESO o equivalente',
     true),

    ('Policía Nacional - Escala Ejecutiva',
     'Cuerpo Nacional de Policía - Escala Ejecutiva (Inspector)',
     'POLICE',
     'Nacionalidad española, 18-35 años, titulación universitaria (Grado o equivalente)',
     true),

    ('Guardia Civil - Escala de Suboficiales',
     'Guardia Civil - Ascenso o acceso directo a Escala de Suboficiales',
     'CIVIL_GUARD',
     'Estar en activo en la Guardia Civil o acceso directo con titulación universitaria',
     true),

    ('Bomberos Municipales',
     'Bomberos de ayuntamientos y mancomunidades',
     'FIREFIGHTERS',
     'Varía por municipio. Generalmente: 18-40 años, permiso de conducir B y C',
     true),

    ('Policía de la Generalitat Valenciana (SPEIS)',
     'Servicio de Prevención, Extinción de Incendios y Salvamento',
     'FIREFIGHTERS',
     'Nacionalidad española o UE, 18-40 años, titulación FP o equivalente',
     true),

    ('Fuerzas Armadas - Suboficial',
     'Acceso a la Escala de Suboficiales de las Fuerzas Armadas',
     'MILITARY',
     'Nacionalidad española, 18-29 años, Bachillerato o FP Grado Medio',
     true),

    ('Policía Local de Madrid',
     'Cuerpo de Policía Municipal de Madrid',
     'LOCAL_POLICE',
     'Nacionalidad española, 18-35 años, Bachillerato o equivalente',
     true),

    ('Policía Local de Barcelona (Guardia Urbana)',
     'Guardia Urbana de Barcelona',
     'LOCAL_POLICE',
     'Nacionalidad española o UE, 18-35 años, ESO o equivalente, catalán B2',
     true)
ON CONFLICT (name) DO NOTHING;


-- =============================================================================
-- PARTE 2: PRUEBAS FÍSICAS
-- =============================================================================
-- Usamos subconsultas por nombre para no depender de UUIDs concretos.
-- ON CONFLICT (opposition_type_id, name) DO NOTHING → idempotente.
-- =============================================================================


-- ─────────────────────────────────────────────────────────────────────────────
-- POLICÍA NACIONAL - Escala Básica
-- Fuente: Resolución DGP / BOE convocatorias 2022-2024
-- Nota: valores para rango 18-27 años; >27 años tienen tiempos más flexibles
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de velocidad: 50 metros',
        'Sprint de 50 metros en pista. Es eliminatoria: no superar el tiempo máximo excluye de la oposición.',
        'TIME',
        '{"male": {"min": null, "max": 7.5, "target": null}, "female": {"min": null, "max": 8.7, "target": null}}',
        1, true
    ),
    (
        'Salto de longitud sin carrera',
        'Salto de longitud desde parado (sin carrera previa). La medición se toma desde la línea de salto hasta la huella más próxima.',
        'CENTIMETERS',
        '{"male": {"min": 175.0, "max": null, "target": null}, "female": {"min": 150.0, "max": null, "target": null}}',
        2, true
    ),
    (
        'Natación: 50 metros',
        'Natación de 50 metros en piscina cubierta. Se permite cualquier estilo excepto espalda. Es eliminatoria.',
        'TIME',
        '{"male": {"min": null, "max": 70.0, "target": null}, "female": {"min": null, "max": 85.0, "target": null}}',
        3, true
    ),
    (
        'Barra fija / Flexión de brazos',
        'Hombres: elevaciones en barra fija con agarre en pronación. Mujeres: el tipo de prueba puede variar según convocatoria (barra o flexiones adaptadas).',
        'REPETITIONS',
        '{"male": {"min": 6.0, "max": null, "target": null}, "female": {"min": 4.0, "max": null, "target": null}}',
        4, true
    ),
    (
        'Carrera de resistencia: 1.000 metros',
        'Carrera continua de 1.000 metros en pista de atletismo. Se mide el tiempo total. Es eliminatoria.',
        'TIME',
        '{"male": {"min": null, "max": 220.0, "target": null}, "female": {"min": null, "max": 260.0, "target": null}}',
        5, true
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Policía Nacional'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- POLICÍA NACIONAL - Escala Ejecutiva (Inspector)
-- Fuente: BOE convocatorias Escala Ejecutiva CNP
-- Pruebas más exigentes que la Escala Básica
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de velocidad: 50 metros',
        'Sprint de 50 metros en pista atletismo.',
        'TIME',
        '{"male": {"min": null, "max": 7.3, "target": null}, "female": {"min": null, "max": 8.5, "target": null}}',
        1, true
    ),
    (
        'Salto de longitud sin carrera',
        'Salto de longitud desde posición estática.',
        'CENTIMETERS',
        '{"male": {"min": 180.0, "max": null, "target": null}, "female": {"min": 155.0, "max": null, "target": null}}',
        2, true
    ),
    (
        'Natación: 50 metros',
        'Natación de 50 metros libre.',
        'TIME',
        '{"male": {"min": null, "max": 65.0, "target": null}, "female": {"min": null, "max": 80.0, "target": null}}',
        3, true
    ),
    (
        'Barra fija / Flexión de brazos',
        'Elevaciones en barra fija con agarre en pronación.',
        'REPETITIONS',
        '{"male": {"min": 7.0, "max": null, "target": null}, "female": {"min": 5.0, "max": null, "target": null}}',
        4, true
    ),
    (
        'Carrera de resistencia: 1.000 metros',
        'Carrera continua de 1.000 metros cronometrada.',
        'TIME',
        '{"male": {"min": null, "max": 210.0, "target": null}, "female": {"min": null, "max": 250.0, "target": null}}',
        5, true
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Policía Nacional - Escala Ejecutiva'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- GUARDIA CIVIL - Escala de Cabos y Guardias (ingreso directo)
-- Fuente: BOE convocatorias Guardia Civil
-- Nota: valores para rango 18-27 años
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de velocidad: 50 metros',
        'Sprint de 50 metros en pista de atletismo.',
        'TIME',
        '{"male": {"min": null, "max": 7.5, "target": null}, "female": {"min": null, "max": 8.8, "target": null}}',
        1, true
    ),
    (
        'Salto de longitud sin carrera',
        'Salto de longitud desde posición estática, sin carrera previa.',
        'CENTIMETERS',
        '{"male": {"min": 170.0, "max": null, "target": null}, "female": {"min": 140.0, "max": null, "target": null}}',
        2, true
    ),
    (
        'Natación: 25 metros',
        'Natación de 25 metros libres en piscina. Prueba eliminatoria.',
        'TIME',
        '{"male": {"min": null, "max": 40.0, "target": null}, "female": {"min": null, "max": 50.0, "target": null}}',
        3, true
    ),
    (
        'Barra fija',
        'Elevaciones en barra fija con agarre en pronación. El ejercicio parte de colgarse con brazos extendidos y se completa cuando la barbilla supera la barra.',
        'REPETITIONS',
        '{"male": {"min": 6.0, "max": null, "target": null}, "female": {"min": 3.0, "max": null, "target": null}}',
        4, true
    ),
    (
        'Carrera de resistencia: 1.000 metros',
        'Carrera continua de 1.000 metros. Se mide el tiempo total desde la señal de salida.',
        'TIME',
        '{"male": {"min": null, "max": 220.0, "target": null}, "female": {"min": null, "max": 260.0, "target": null}}',
        5, true
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Guardia Civil'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- GUARDIA CIVIL - Escala de Suboficiales
-- Fuente: BOE convocatorias Guardia Civil Suboficiales
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de velocidad: 50 metros',
        'Sprint de 50 metros.',
        'TIME',
        '{"male": {"min": null, "max": 7.3, "target": null}, "female": {"min": null, "max": 8.6, "target": null}}',
        1, true
    ),
    (
        'Barra fija',
        'Elevaciones en barra fija pronación. Más exigente que la escala básica.',
        'REPETITIONS',
        '{"male": {"min": 8.0, "max": null, "target": null}, "female": {"min": 4.0, "max": null, "target": null}}',
        2, true
    ),
    (
        'Carrera de resistencia: 1.000 metros',
        'Carrera continua cronometrada.',
        'TIME',
        '{"male": {"min": null, "max": 210.0, "target": null}, "female": {"min": null, "max": 250.0, "target": null}}',
        3, true
    ),
    (
        'Natación: 25 metros',
        'Natación libre de 25 metros.',
        'TIME',
        '{"male": {"min": null, "max": 38.0, "target": null}, "female": {"min": null, "max": 48.0, "target": null}}',
        4, true
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Guardia Civil - Escala de Suboficiales'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- INSTITUCIONES PENITENCIARIAS (Ayudante)
-- Fuente: BOE convocatorias IIPP
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Flexiones de brazos',
        'Flexiones de brazos en el suelo (push-ups). El cuerpo debe formar una línea recta. El ejercicio no es válido si el pecho no toca el suelo o los brazos no se extienden completamente.',
        'REPETITIONS',
        '{"male": {"min": 12.0, "max": null, "target": null}, "female": {"min": 7.0, "max": null, "target": null}}',
        1, true
    ),
    (
        'Abdominales',
        'Abdominales con manos detrás de la cabeza. El ejercicio se completa cuando los codos tocan las rodillas. Tiempo limitado (normalmente 1 minuto).',
        'REPETITIONS',
        '{"male": {"min": 20.0, "max": null, "target": null}, "female": {"min": 14.0, "max": null, "target": null}}',
        2, true
    ),
    (
        'Carrera de resistencia: 1.000 metros',
        'Carrera continua de 1.000 metros cronometrada. Prueba eliminatoria.',
        'TIME',
        '{"male": {"min": null, "max": 250.0, "target": null}, "female": {"min": null, "max": 300.0, "target": null}}',
        3, true
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Instituciones Penitenciarias'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- BOMBEROS (Cuerpo genérico)
-- Fuente: Convocatorias de referencia (Madrid, Sevilla, Valencia, Zaragoza)
-- Nota: Las pruebas varían MUCHO entre municipios. Estas son las más comunes.
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de resistencia: 1.500 metros',
        'Carrera continua de 1.500 metros en pista de atletismo. Algunas convocatorias usan Course Navette o test de 3.000 metros en su lugar.',
        'TIME',
        '{"male": {"min": null, "max": 360.0, "target": null}, "female": {"min": null, "max": 450.0, "target": null}}',
        1, true
    ),
    (
        'Trepa de cuerda: 8 metros',
        'Trepa de una cuerda lisa de 8 metros sin ayuda de las piernas. Prueba de fuerza específica de bomberos. Algunas convocatorias permiten ayuda de piernas.',
        'TIME',
        '{"male": {"min": null, "max": 18.0, "target": null}, "female": {"min": null, "max": 25.0, "target": null}}',
        2, true
    ),
    (
        'Flexiones de brazos',
        'Flexiones de brazos en suelo (push-ups). Algunas convocatorias usan fondos en paralelas.',
        'REPETITIONS',
        '{"male": {"min": 20.0, "max": null, "target": null}, "female": {"min": 12.0, "max": null, "target": null}}',
        3, true
    ),
    (
        'Circuito de agilidad',
        'Circuito cronometrado con elementos de escalera, conos, saltos y rastreo. Los elementos exactos varían por convocatoria.',
        'TIME',
        '{"male": {"min": null, "max": 60.0, "target": null}, "female": {"min": null, "max": 75.0, "target": null}}',
        4, true
    ),
    (
        'Salto vertical (Sargent test)',
        'Salto vertical desde parado. Se mide la diferencia entre la marca de pie y la marca en el salto.',
        'CENTIMETERS',
        '{"male": {"min": 40.0, "max": null, "target": null}, "female": {"min": 30.0, "max": null, "target": null}}',
        5, false
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Bomberos'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- BOMBEROS MUNICIPALES (convocatorias municipales)
-- Similar a la categoría genérica de Bomberos pero diferenciada
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de resistencia: 1.500 metros',
        'Carrera continua de 1.500 metros. Muy extendida en convocatorias municipales.',
        'TIME',
        '{"male": {"min": null, "max": 360.0, "target": null}, "female": {"min": null, "max": 450.0, "target": null}}',
        1, true
    ),
    (
        'Trepa de cuerda: 6-8 metros',
        'Trepa de cuerda lisa. La altura varía (6m o 8m) según convocatoria.',
        'TIME',
        '{"male": {"min": null, "max": 20.0, "target": null}, "female": {"min": null, "max": 28.0, "target": null}}',
        2, true
    ),
    (
        'Flexiones de brazos',
        'Flexiones de brazos (push-ups) en suelo o fondos en paralelas.',
        'REPETITIONS',
        '{"male": {"min": 18.0, "max": null, "target": null}, "female": {"min": 10.0, "max": null, "target": null}}',
        3, true
    ),
    (
        'Abdominales',
        'Ejercicios abdominales cronometrados (1 minuto o 2 minutos).',
        'REPETITIONS',
        '{"male": {"min": 25.0, "max": null, "target": null}, "female": {"min": 18.0, "max": null, "target": null}}',
        4, false
    ),
    (
        'Carrera de velocidad: 50 metros',
        'Sprint de 50 metros.',
        'TIME',
        '{"male": {"min": null, "max": 7.8, "target": null}, "female": {"min": null, "max": 9.0, "target": null}}',
        5, false
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Bomberos Municipales'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- BOMBEROS FORESTALES
-- Fuente: Convocatorias de brigadas forestales (BRIF, IBANAT, ADF, etc.)
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de resistencia: 3.000 metros',
        'Carrera de 3.000 metros. Mide la resistencia aeróbica necesaria para el trabajo forestal de larga duración.',
        'TIME',
        '{"male": {"min": null, "max": 900.0, "target": null}, "female": {"min": null, "max": 1100.0, "target": null}}',
        1, true
    ),
    (
        'Trepa de cuerda',
        'Trepa de cuerda lisa de 6 metros. Prueba habitual en brigadas forestales.',
        'TIME',
        '{"male": {"min": null, "max": 20.0, "target": null}, "female": {"min": null, "max": 30.0, "target": null}}',
        2, true
    ),
    (
        'Flexiones de brazos',
        'Flexiones de brazos en suelo. Mide la resistencia muscular del tren superior.',
        'REPETITIONS',
        '{"male": {"min": 15.0, "max": null, "target": null}, "female": {"min": 8.0, "max": null, "target": null}}',
        3, true
    ),
    (
        'Course Navette (nivel mínimo)',
        'Test de Course Navette (Léger). Se representa como el nivel (palier) mínimo alcanzado. Usado en muchas brigadas forestales estatales.',
        'POINTS',
        '{"male": {"min": 8.0, "max": null, "target": null}, "female": {"min": 6.0, "max": null, "target": null}}',
        4, true
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Bomberos Forestales'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- POLICÍA LOCAL (genérica)
-- Nota: altamente variable por municipio y comunidad autónoma.
-- Valores representativos de convocatorias medianas (no Madrid ni Barcelona).
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de velocidad: 50 metros',
        'Sprint de 50 metros en pista. Los valores mínimos son algo más flexibles que en CNP.',
        'TIME',
        '{"male": {"min": null, "max": 7.8, "target": null}, "female": {"min": null, "max": 9.0, "target": null}}',
        1, true
    ),
    (
        'Carrera de resistencia: 1.000 metros',
        'Carrera continua de 1.000 metros. Es la prueba de resistencia más común en Policía Local.',
        'TIME',
        '{"male": {"min": null, "max": 230.0, "target": null}, "female": {"min": null, "max": 270.0, "target": null}}',
        2, true
    ),
    (
        'Salto de longitud sin carrera',
        'Salto de longitud desde parado. Los mínimos son algo más bajos que en CNP.',
        'CENTIMETERS',
        '{"male": {"min": 165.0, "max": null, "target": null}, "female": {"min": 140.0, "max": null, "target": null}}',
        3, true
    ),
    (
        'Flexiones de brazos / Barra fija',
        'Flexiones en suelo o elevaciones en barra fija, dependiendo de la convocatoria.',
        'REPETITIONS',
        '{"male": {"min": 10.0, "max": null, "target": null}, "female": {"min": 6.0, "max": null, "target": null}}',
        4, true
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Policía Local'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- POLICÍA LOCAL DE MADRID
-- Fuente: Convocatorias Policía Municipal de Madrid (Ayuntamiento de Madrid)
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de velocidad: 50 metros',
        'Sprint de 50 metros. Prueba eliminatoria.',
        'TIME',
        '{"male": {"min": null, "max": 7.5, "target": null}, "female": {"min": null, "max": 8.7, "target": null}}',
        1, true
    ),
    (
        'Barra fija',
        'Elevaciones en barra fija con agarre en pronación. Prueba eliminatoria.',
        'REPETITIONS',
        '{"male": {"min": 6.0, "max": null, "target": null}, "female": {"min": 3.0, "max": null, "target": null}}',
        2, true
    ),
    (
        'Natación: 50 metros',
        'Natación libre de 50 metros en piscina cubierta.',
        'TIME',
        '{"male": {"min": null, "max": 70.0, "target": null}, "female": {"min": null, "max": 85.0, "target": null}}',
        3, true
    ),
    (
        'Salto de longitud sin carrera',
        'Salto desde parado, sin carrera previa.',
        'CENTIMETERS',
        '{"male": {"min": 175.0, "max": null, "target": null}, "female": {"min": 150.0, "max": null, "target": null}}',
        4, true
    ),
    (
        'Carrera de resistencia: 1.000 metros',
        'Carrera continua de 1.000 metros cronometrada. Prueba eliminatoria.',
        'TIME',
        '{"male": {"min": null, "max": 220.0, "target": null}, "female": {"min": null, "max": 260.0, "target": null}}',
        5, true
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Policía Local de Madrid'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- GUARDIA URBANA DE BARCELONA (Policía Local de Barcelona)
-- Fuente: Convocatories Ajuntament de Barcelona
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de velocitat: 50 metres',
        'Sprint de 50 metres en pista d''atletisme.',
        'TIME',
        '{"male": {"min": null, "max": 7.6, "target": null}, "female": {"min": null, "max": 8.9, "target": null}}',
        1, true
    ),
    (
        'Tracció en barra fixa',
        'Elevaciones en barra fija (agarre en pronación). Test eliminatorio.',
        'REPETITIONS',
        '{"male": {"min": 5.0, "max": null, "target": null}, "female": {"min": 3.0, "max": null, "target": null}}',
        2, true
    ),
    (
        'Natació: 50 metres',
        'Natación de 50 metros libres en piscina.',
        'TIME',
        '{"male": {"min": null, "max": 72.0, "target": null}, "female": {"min": null, "max": 87.0, "target": null}}',
        3, true
    ),
    (
        'Salt de llargada sense carrera',
        'Salto de longitud desde posición estática.',
        'CENTIMETERS',
        '{"male": {"min": 170.0, "max": null, "target": null}, "female": {"min": 145.0, "max": null, "target": null}}',
        4, true
    ),
    (
        'Carrera de resistència: 1.000 metres',
        'Carrera continua de 1.000 metros cronometrada.',
        'TIME',
        '{"male": {"min": null, "max": 225.0, "target": null}, "female": {"min": null, "max": 265.0, "target": null}}',
        5, true
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Policía Local de Barcelona (Guardia Urbana)'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- POLICÍA AUTONÓMICA (genérica - catch-all para autonómicas no desglosadas)
-- Valores intermedios entre CNP y Policía Local
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de velocidad: 50 metros',
        'Sprint de 50 metros. Tiempos orientativos para policías autonómicas no especificadas.',
        'TIME',
        '{"male": {"min": null, "max": 7.6, "target": null}, "female": {"min": null, "max": 8.8, "target": null}}',
        1, true
    ),
    (
        'Carrera de resistencia: 1.000 metros',
        'Carrera continua de 1.000 metros. Tiempos orientativos.',
        'TIME',
        '{"male": {"min": null, "max": 225.0, "target": null}, "female": {"min": null, "max": 265.0, "target": null}}',
        2, true
    ),
    (
        'Barra fija / Flexiones',
        'Test de fuerza de tren superior. Varía según la comunidad autónoma.',
        'REPETITIONS',
        '{"male": {"min": 5.0, "max": null, "target": null}, "female": {"min": 3.0, "max": null, "target": null}}',
        3, true
    ),
    (
        'Salto de longitud sin carrera',
        'Salto de longitud desde parado.',
        'CENTIMETERS',
        '{"male": {"min": 170.0, "max": null, "target": null}, "female": {"min": 145.0, "max": null, "target": null}}',
        4, false
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Policía Autonómica'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- MOSSOS D'ESQUADRA (Cataluña)
-- Fuente: Convocatories de la Generalitat de Catalunya (ISPC)
-- Nota: los Mossos realizan el test de Cooper (12 min) en algunas convocatorias
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de velocitat: 50 metres',
        'Sprint de 50 metres en pista d''atletisme. Prova eliminatòria.',
        'TIME',
        '{"male": {"min": null, "max": 7.6, "target": null}, "female": {"min": null, "max": 8.9, "target": null}}',
        1, true
    ),
    (
        'Salt de llargada sense cursa',
        'Salt de llargada des de posició estàtica, sense carrera prèvia.',
        'CENTIMETERS',
        '{"male": {"min": 170.0, "max": null, "target": null}, "female": {"min": 145.0, "max": null, "target": null}}',
        2, true
    ),
    (
        'Natació: 50 metres',
        'Natació de 50 metres lliures en piscina coberta. Prova eliminatòria.',
        'TIME',
        '{"male": {"min": null, "max": 75.0, "target": null}, "female": {"min": null, "max": 90.0, "target": null}}',
        3, true
    ),
    (
        'Tracció en barra fixa',
        'Elevacions en barra fixa amb agafada en pronació. Prova de força del tren superior.',
        'REPETITIONS',
        '{"male": {"min": 5.0, "max": null, "target": null}, "female": {"min": 3.0, "max": null, "target": null}}',
        4, true
    ),
    (
        'Carrera de resistència: 1.000 metres',
        'Carrera contínua de 1.000 metres. Alguns anys s''ha fet el test de Cooper (12 min) com a alternativa.',
        'TIME',
        '{"male": {"min": null, "max": 240.0, "target": null}, "female": {"min": null, "max": 280.0, "target": null}}',
        5, true
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Mossos d''Esquadra'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- ERTZAINTZA (País Vasco)
-- Fuente: Convocatorias del Gobierno Vasco (IVAP - OGASUN)
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de velocidad: 50 metros',
        'Sprint de 50 metros en pista de atletismo. Prueba eliminatoria.',
        'TIME',
        '{"male": {"min": null, "max": 7.5, "target": null}, "female": {"min": null, "max": 8.8, "target": null}}',
        1, true
    ),
    (
        'Salto de longitud sin carrera',
        'Salto de longitud desde posición estática.',
        'CENTIMETERS',
        '{"male": {"min": 165.0, "max": null, "target": null}, "female": {"min": 140.0, "max": null, "target": null}}',
        2, true
    ),
    (
        'Natación: 25 metros',
        'Natación de 25 metros libres. Prueba eliminatoria.',
        'TIME',
        '{"male": {"min": null, "max": 45.0, "target": null}, "female": {"min": null, "max": 55.0, "target": null}}',
        3, true
    ),
    (
        'Barra fija',
        'Elevaciones en barra fija con agarre en pronación.',
        'REPETITIONS',
        '{"male": {"min": 6.0, "max": null, "target": null}, "female": {"min": 3.0, "max": null, "target": null}}',
        4, true
    ),
    (
        'Carrera de resistencia: 1.000 metros',
        'Carrera continua de 1.000 metros cronometrada.',
        'TIME',
        '{"male": {"min": null, "max": 230.0, "target": null}, "female": {"min": null, "max": 270.0, "target": null}}',
        5, true
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Ertzaintza'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- POLICÍA FORAL DE NAVARRA
-- Fuente: Convocatorias del Gobierno de Navarra
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de velocidad: 50 metros',
        'Sprint de 50 metros en pista de atletismo.',
        'TIME',
        '{"male": {"min": null, "max": 7.5, "target": null}, "female": {"min": null, "max": 8.8, "target": null}}',
        1, true
    ),
    (
        'Salto de longitud sin carrera',
        'Salto de longitud desde parado.',
        'CENTIMETERS',
        '{"male": {"min": 170.0, "max": null, "target": null}, "female": {"min": 145.0, "max": null, "target": null}}',
        2, true
    ),
    (
        'Barra fija',
        'Elevaciones en barra fija con agarre en pronación.',
        'REPETITIONS',
        '{"male": {"min": 6.0, "max": null, "target": null}, "female": {"min": 3.0, "max": null, "target": null}}',
        3, true
    ),
    (
        'Carrera de resistencia: 1.000 metros',
        'Carrera continua de 1.000 metros cronometrada.',
        'TIME',
        '{"male": {"min": null, "max": 220.0, "target": null}, "female": {"min": null, "max": 260.0, "target": null}}',
        4, true
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Policía Foral de Navarra'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- EJÉRCITO DE TIERRA (Tropa y Marinería - Soldado)
-- Fuente: Instrucción del JEME / Resoluciones Ministerio de Defensa
-- Nota: Las FFAA usan en algunas convocatorias Course Navette en lugar de 3000m
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de resistencia: 3.000 metros',
        'Carrera continua de 3.000 metros en pista de atletismo. En algunas convocatorias se sustituye por Course Navette o test de Cooper.',
        'TIME',
        '{"male": {"min": null, "max": 840.0, "target": null}, "female": {"min": null, "max": 1080.0, "target": null}}',
        1, true
    ),
    (
        'Flexiones de brazos (fondos)',
        'Flexiones de brazos en suelo (fondos). Brazos paralelos, pecho al suelo, extensión completa. Sin pausa en la parte baja.',
        'REPETITIONS',
        '{"male": {"min": 18.0, "max": null, "target": null}, "female": {"min": 10.0, "max": null, "target": null}}',
        2, true
    ),
    (
        'Abdominales',
        'Abdominales con manos en la nuca. El ejercicio completa cuando los codos tocan las rodillas. Normalmente se hacen en 2 minutos.',
        'REPETITIONS',
        '{"male": {"min": 22.0, "max": null, "target": null}, "female": {"min": 15.0, "max": null, "target": null}}',
        3, true
    ),
    (
        'Carrera de velocidad: 50 metros',
        'Sprint de 50 metros. Prueba de velocidad.',
        'TIME',
        '{"male": {"min": null, "max": 8.5, "target": null}, "female": {"min": null, "max": 10.0, "target": null}}',
        4, true
    ),
    (
        'Natación: 25 metros',
        'Natación de 25 metros libres. Prueba eliminatoria básica de aptitud acuática.',
        'TIME',
        '{"male": {"min": null, "max": 45.0, "target": null}, "female": {"min": null, "max": 55.0, "target": null}}',
        5, true
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Ejército de Tierra'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- ARMADA ESPAÑOLA (Marinería y Tropa)
-- Fuente: Resoluciones del Ministerio de Defensa / AJEMA
-- Nota: Mayor énfasis en natación que el Ejército de Tierra
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de resistencia: 3.000 metros',
        'Carrera continua de 3.000 metros en pista. Prueba aeróbica principal.',
        'TIME',
        '{"male": {"min": null, "max": 900.0, "target": null}, "female": {"min": null, "max": 1140.0, "target": null}}',
        1, true
    ),
    (
        'Natación: 100 metros',
        'Natación de 100 metros libres en piscina. Mayor exigencia acuática por la naturaleza naval del cuerpo.',
        'TIME',
        '{"male": {"min": null, "max": 120.0, "target": null}, "female": {"min": null, "max": 150.0, "target": null}}',
        2, true
    ),
    (
        'Flexiones de brazos (fondos)',
        'Flexiones de brazos en suelo.',
        'REPETITIONS',
        '{"male": {"min": 15.0, "max": null, "target": null}, "female": {"min": 8.0, "max": null, "target": null}}',
        3, true
    ),
    (
        'Abdominales',
        'Abdominales en 2 minutos con manos en la nuca.',
        'REPETITIONS',
        '{"male": {"min": 20.0, "max": null, "target": null}, "female": {"min": 14.0, "max": null, "target": null}}',
        4, true
    ),
    (
        'Salto pies juntos (desde el sitio)',
        'Salto vertical desde parado. Mide potencia del tren inferior.',
        'CENTIMETERS',
        '{"male": {"min": 45.0, "max": null, "target": null}, "female": {"min": 35.0, "max": null, "target": null}}',
        5, false
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Armada Española'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- EJÉRCITO DEL AIRE (Tropa)
-- Fuente: Resoluciones del Ministerio de Defensa / JEMA
-- Similar al Ejército de Tierra, con ligeras variaciones
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de resistencia: 3.000 metros',
        'Carrera continua de 3.000 metros en pista de atletismo.',
        'TIME',
        '{"male": {"min": null, "max": 840.0, "target": null}, "female": {"min": null, "max": 1080.0, "target": null}}',
        1, true
    ),
    (
        'Flexiones de brazos (fondos)',
        'Flexiones de brazos en suelo. Mismo estándar que el Ejército de Tierra.',
        'REPETITIONS',
        '{"male": {"min": 18.0, "max": null, "target": null}, "female": {"min": 10.0, "max": null, "target": null}}',
        2, true
    ),
    (
        'Abdominales',
        'Abdominales en 2 minutos.',
        'REPETITIONS',
        '{"male": {"min": 22.0, "max": null, "target": null}, "female": {"min": 15.0, "max": null, "target": null}}',
        3, true
    ),
    (
        'Carrera de velocidad: 50 metros',
        'Sprint de 50 metros.',
        'TIME',
        '{"male": {"min": null, "max": 8.5, "target": null}, "female": {"min": null, "max": 10.0, "target": null}}',
        4, false
    ),
    (
        'Natación: 25 metros',
        'Natación de 25 metros libres. Prueba básica de aptitud acuática.',
        'TIME',
        '{"male": {"min": null, "max": 40.0, "target": null}, "female": {"min": null, "max": 50.0, "target": null}}',
        5, true
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Ejército del Aire'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- FUERZAS ARMADAS - SUBOFICIAL
-- Fuente: BOE convocatorias Escala de Suboficiales FFAA
-- Más exigente que tropa/marinería
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de resistencia: 3.000 metros',
        'Carrera continua de 3.000 metros. Más exigente que para tropa.',
        'TIME',
        '{"male": {"min": null, "max": 780.0, "target": null}, "female": {"min": null, "max": 1020.0, "target": null}}',
        1, true
    ),
    (
        'Flexiones de brazos (fondos)',
        'Flexiones de brazos en suelo. Mayor mínimo que para tropa.',
        'REPETITIONS',
        '{"male": {"min": 25.0, "max": null, "target": null}, "female": {"min": 14.0, "max": null, "target": null}}',
        2, true
    ),
    (
        'Abdominales',
        'Abdominales en 2 minutos. Mayor mínimo que para tropa.',
        'REPETITIONS',
        '{"male": {"min": 30.0, "max": null, "target": null}, "female": {"min": 20.0, "max": null, "target": null}}',
        3, true
    ),
    (
        'Natación: 25 metros',
        'Natación libre de 25 metros.',
        'TIME',
        '{"male": {"min": null, "max": 40.0, "target": null}, "female": {"min": null, "max": 50.0, "target": null}}',
        4, true
    ),
    (
        'Carrera de velocidad: 50 metros',
        'Sprint de 50 metros.',
        'TIME',
        '{"male": {"min": null, "max": 8.0, "target": null}, "female": {"min": null, "max": 9.5, "target": null}}',
        5, false
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Fuerzas Armadas - Suboficial'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────────────
-- POLICÍA DE LA GENERALITAT VALENCIANA (SPEIS)
-- Fuente: Convocatorias de la Generalitat Valenciana
-- ─────────────────────────────────────────────────────────────────────────────

INSERT INTO physical_tests
    (opposition_type_id, name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
SELECT opposition_types.id, t.name, t.description, t.measurement_unit, t.passing_criteria::jsonb, t.order_index, t.is_eliminatory
FROM opposition_types, (VALUES
    (
        'Carrera de resistencia: 1.500 metros',
        'Carrera continua de 1.500 metros. Prueba aeróbica principal del SPEIS.',
        'TIME',
        '{"male": {"min": null, "max": 390.0, "target": null}, "female": {"min": null, "max": 480.0, "target": null}}',
        1, true
    ),
    (
        'Trepa de cuerda: 6 metros',
        'Trepa de cuerda lisa de 6 metros sin ayuda de piernas.',
        'TIME',
        '{"male": {"min": null, "max": 16.0, "target": null}, "female": {"min": null, "max": 22.0, "target": null}}',
        2, true
    ),
    (
        'Flexiones de brazos',
        'Flexiones de brazos en suelo.',
        'REPETITIONS',
        '{"male": {"min": 18.0, "max": null, "target": null}, "female": {"min": 10.0, "max": null, "target": null}}',
        3, true
    ),
    (
        'Salto de longitud sin carrera',
        'Salto de longitud desde parado.',
        'CENTIMETERS',
        '{"male": {"min": 175.0, "max": null, "target": null}, "female": {"min": 148.0, "max": null, "target": null}}',
        4, false
    )
) AS t(name, description, measurement_unit, passing_criteria, order_index, is_eliminatory)
WHERE opposition_types.name = 'Policía de la Generalitat Valenciana (SPEIS)'
ON CONFLICT (opposition_type_id, name) DO NOTHING;


-- =============================================================================
-- RESUMEN
-- =============================================================================

DO $$
DECLARE
    v_oppositions INTEGER;
    v_tests INTEGER;
BEGIN
    SELECT COUNT(*) INTO v_oppositions FROM opposition_types WHERE active = true;
    SELECT COUNT(*) INTO v_tests FROM physical_tests;

    RAISE NOTICE '============================================';
    RAISE NOTICE 'SEED DE PRUEBAS FÍSICAS COMPLETADO';
    RAISE NOTICE '============================================';
    RAISE NOTICE 'Total oposiciones activas: %', v_oppositions;
    RAISE NOTICE 'Total pruebas físicas cargadas: %', v_tests;
    RAISE NOTICE '============================================';
    RAISE NOTICE 'IMPORTANTE: Verificar los valores mínimos';
    RAISE NOTICE 'contra el BOE de la convocatoria vigente.';
    RAISE NOTICE 'Los datos aplican al rango de edad 18-27 años.';
    RAISE NOTICE '============================================';
END $$;

COMMIT;
