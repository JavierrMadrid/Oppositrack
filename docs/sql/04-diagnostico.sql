-- =============================================================================
-- OPPOSITRACK — QUERIES DE DIAGNÓSTICO
-- =============================================================================
-- Uso: Ejecutar las secciones que necesites en el SQL Editor de Supabase.
--      Son consultas de solo lectura, no modifican datos.
--      La sección 7 incluye un UPDATE de corrección (comentado por defecto).
-- =============================================================================

-- =============================================================================
-- 1. RESUMEN GENERAL DEL ESTADO DE LA BASE DE DATOS
-- =============================================================================

SELECT
    'Entrenadores'                     AS descripcion, COUNT(*) AS cantidad FROM profiles WHERE role = 'TRAINER'
UNION ALL
SELECT 'Clientes',                       COUNT(*) FROM profiles WHERE role = 'CLIENT'
UNION ALL
SELECT 'Clientes con entrenador',         COUNT(*) FROM profiles WHERE role = 'CLIENT' AND trainer_id IS NOT NULL
UNION ALL
SELECT 'Clientes sin entrenador',         COUNT(*) FROM profiles WHERE role = 'CLIENT' AND trainer_id IS NULL
UNION ALL
SELECT 'Grupos activos',                  COUNT(*) FROM trainer_groups WHERE is_active = true
UNION ALL
SELECT 'Membresías activas',              COUNT(*) FROM group_memberships WHERE status = 'ACTIVE'
UNION ALL
SELECT 'Invitaciones pendientes',         COUNT(*) FROM trainer_invitations WHERE status = 'PENDING'
UNION ALL
SELECT 'Oposiciones disponibles',         COUNT(*) FROM opposition_types WHERE active = true
UNION ALL
SELECT 'Pruebas físicas registradas',     COUNT(*) FROM physical_tests
UNION ALL
SELECT 'Entrenamientos (total)',          COUNT(*) FROM trainings
UNION ALL
SELECT 'Resultados de pruebas',           COUNT(*) FROM test_results
UNION ALL
SELECT 'Plantillas de entrenamiento',     COUNT(*) FROM training_templates;

-- =============================================================================
-- 2. ENTRENADORES EXISTENTES
-- =============================================================================

SELECT
    id,
    email,
    name,
    subscription_type,
    created_at
FROM profiles
WHERE role = 'TRAINER'
ORDER BY created_at DESC;

-- =============================================================================
-- 3. CLIENTES Y SU ENTRENADOR ASIGNADO
-- =============================================================================

SELECT
    c.id            AS client_id,
    c.email         AS client_email,
    c.name          AS client_name,
    c.gender,
    c.age,
    t.name          AS trainer_name,
    t.email         AS trainer_email
FROM profiles c
LEFT JOIN profiles t ON c.trainer_id = t.id
WHERE c.role = 'CLIENT'
ORDER BY t.name NULLS LAST, c.name;

-- =============================================================================
-- 4. CLIENTES DE UN ENTRENADOR ESPECÍFICO
-- =============================================================================
-- Sustituye 'TRAINER_ID_AQUI' por el UUID del entrenador.
-- Muestra tanto clientes directos como clientes de sus grupos.

/*
SELECT
    'DIRECTO'   AS tipo,
    c.id, c.email, c.name, c.trainer_id, c.created_at
FROM profiles c
WHERE c.trainer_id = 'TRAINER_ID_AQUI'
  AND c.role = 'CLIENT'

UNION ALL

SELECT
    'GRUPO'     AS tipo,
    c.id, c.email, c.name, c.trainer_id, gm.joined_at AS created_at
FROM group_memberships gm
JOIN trainer_groups  tg ON gm.group_id  = tg.id
JOIN profiles         c ON gm.client_id = c.id
WHERE tg.trainer_id = 'TRAINER_ID_AQUI'
  AND gm.status = 'ACTIVE'

ORDER BY tipo, name;
*/

-- =============================================================================
-- 5. GRUPOS Y SUS MIEMBROS
-- =============================================================================

SELECT
    tg.name         AS grupo,
    tg.invitation_code,
    tg.is_active,
    p.name          AS entrenador,
    COUNT(gm.id)    AS num_miembros
FROM trainer_groups tg
JOIN profiles        p  ON tg.trainer_id  = p.id
LEFT JOIN group_memberships gm ON tg.id = gm.group_id AND gm.status = 'ACTIVE'
GROUP BY tg.id, tg.name, tg.invitation_code, tg.is_active, p.name
ORDER BY p.name, tg.name;

-- =============================================================================
-- 6. POLÍTICAS RLS ACTIVAS (verificar configuración)
-- =============================================================================

SELECT
    tablename,
    policyname,
    cmd             AS operacion,
    permissive,
    roles
FROM pg_policies
WHERE schemaname = 'public'
ORDER BY tablename, cmd, policyname;

-- =============================================================================
-- 7. CORRECCIÓN MANUAL: Asignar cliente a entrenador
-- =============================================================================
-- ADVERTENCIA: Solo ejecutar si confirmas los IDs correctos.
-- Descomenta y rellena los UUIDs antes de ejecutar.

/*
UPDATE profiles
SET trainer_id = 'TRAINER_UUID_AQUI'
WHERE id       = 'CLIENT_UUID_AQUI'
  AND role     = 'CLIENT';

-- Verificar:
SELECT
    c.email AS cliente,
    t.email AS entrenador
FROM profiles c
JOIN profiles t ON c.trainer_id = t.id
WHERE c.id = 'CLIENT_UUID_AQUI';
*/

-- =============================================================================
-- 8. DIAGNÓSTICO DE INVITACIONES
-- =============================================================================

SELECT
    ti.invitation_code,
    ti.status,
    ti.client_email,
    ti.expires_at,
    ti.created_at,
    p.name AS trainer_name
FROM trainer_invitations ti
JOIN profiles p ON ti.trainer_id = p.id
ORDER BY ti.created_at DESC
LIMIT 20;
