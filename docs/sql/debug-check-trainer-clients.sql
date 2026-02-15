-- =============================================================================
-- QUERIES DE DIAGNÓSTICO: Verificar relación Entrenador-Cliente
-- =============================================================================
-- Propósito: Diagnosticar por qué no aparecen clientes en la app del entrenador
-- Fecha: 2026-02-15
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. VERIFICAR ENTRENADORES EXISTENTES
-- -----------------------------------------------------------------------------
-- Esta query muestra todos los usuarios con rol TRAINER
SELECT
    id,
    email,
    name,
    role,
    subscription_type,
    created_at
FROM profiles
WHERE role = 'TRAINER'
ORDER BY created_at DESC;

-- RESULTADO ESPERADO: Debe aparecer al menos 1 entrenador


-- -----------------------------------------------------------------------------
-- 2. VERIFICAR CLIENTES EXISTENTES
-- -----------------------------------------------------------------------------
-- Esta query muestra todos los usuarios con rol CLIENT
SELECT
    id,
    email,
    name,
    role,
    trainer_id,
    opposition_id,
    created_at
FROM profiles
WHERE role = 'CLIENT'
ORDER BY created_at DESC;

-- RESULTADO ESPERADO: Debe aparecer al menos 1 cliente
-- IMPORTANTE: Verificar si trainer_id está asignado (no NULL)


-- -----------------------------------------------------------------------------
-- 3. VERIFICAR CLIENTES ASIGNADOS A ENTRENADORES
-- -----------------------------------------------------------------------------
-- Esta query muestra la relación directa entrenador-cliente
SELECT
    c.id as client_id,
    c.email as client_email,
    c.name as client_name,
    c.trainer_id,
    t.email as trainer_email,
    t.name as trainer_name
FROM profiles c
LEFT JOIN profiles t ON c.trainer_id = t.id
WHERE c.role = 'CLIENT'
  AND c.trainer_id IS NOT NULL
ORDER BY t.name, c.name;

-- RESULTADO ESPERADO: Debe mostrar clientes con su entrenador asignado
-- Si aparece vacío, significa que NO HAY clientes asignados a entrenadores


-- -----------------------------------------------------------------------------
-- 4. VERIFICAR GRUPOS CREADOS POR ENTRENADORES
-- -----------------------------------------------------------------------------
-- Esta query muestra los grupos existentes
SELECT
    tg.id as group_id,
    tg.name as group_name,
    tg.trainer_id,
    p.name as trainer_name,
    p.email as trainer_email,
    tg.invitation_code,
    tg.is_active,
    tg.created_at
FROM trainer_groups tg
JOIN profiles p ON tg.trainer_id = p.id
ORDER BY tg.created_at DESC;

-- RESULTADO ESPERADO: Puede estar vacío si no se han creado grupos


-- -----------------------------------------------------------------------------
-- 5. VERIFICAR MEMBRESÍAS EN GRUPOS
-- -----------------------------------------------------------------------------
-- Esta query muestra qué clientes están en qué grupos
SELECT
    gm.id as membership_id,
    tg.name as group_name,
    c.name as client_name,
    c.email as client_email,
    t.name as trainer_name,
    t.email as trainer_email,
    gm.status,
    gm.joined_at
FROM group_memberships gm
JOIN trainer_groups tg ON gm.group_id = tg.id
JOIN profiles c ON gm.client_id = c.id
JOIN profiles t ON tg.trainer_id = t.id
WHERE gm.status = 'ACTIVE'
ORDER BY tg.name, c.name;

-- RESULTADO ESPERADO: Puede estar vacío si no hay clientes en grupos


-- -----------------------------------------------------------------------------
-- 6. VISTA COMPLETA: Todos los clientes de un entrenador específico
-- -----------------------------------------------------------------------------
-- IMPORTANTE: Reemplaza 'TRAINER_EMAIL_AQUI' con el email del entrenador
-- Esta query replica la lógica de GetTrainerClientsUseCase

-- Primero, obtén el ID del entrenador
SELECT id, email, name
FROM profiles
WHERE role = 'TRAINER';

-- Luego usa este ID en las siguientes queries:
-- REEMPLAZA 'TRAINER_ID_AQUI' con el UUID del entrenador

-- 6a. Clientes directos (asignados directamente al entrenador)
SELECT
    'DIRECTO' as tipo,
    c.id,
    c.email,
    c.name,
    c.trainer_id,
    c.created_at
FROM profiles c
WHERE c.trainer_id = 'TRAINER_ID_AQUI'
  AND c.role = 'CLIENT'

UNION ALL

-- 6b. Clientes de grupos (miembros de grupos del entrenador)
SELECT
    'GRUPO' as tipo,
    c.id,
    c.email,
    c.name,
    c.trainer_id,
    gm.joined_at as created_at
FROM group_memberships gm
JOIN trainer_groups tg ON gm.group_id = tg.id
JOIN profiles c ON gm.client_id = c.id
WHERE tg.trainer_id = 'TRAINER_ID_AQUI'
  AND gm.status = 'ACTIVE'

ORDER BY tipo, name;

-- RESULTADO ESPERADO: Lista combinada de todos los clientes del entrenador


-- -----------------------------------------------------------------------------
-- 7. DIAGNÓSTICO RÁPIDO: Resumen de datos
-- -----------------------------------------------------------------------------
-- Esta query da un resumen de todo
SELECT
    'Entrenadores totales' as descripcion,
    COUNT(*) as cantidad
FROM profiles
WHERE role = 'TRAINER'

UNION ALL

SELECT
    'Clientes totales' as descripcion,
    COUNT(*) as cantidad
FROM profiles
WHERE role = 'CLIENT'

UNION ALL

SELECT
    'Clientes con entrenador asignado' as descripcion,
    COUNT(*) as cantidad
FROM profiles
WHERE role = 'CLIENT' AND trainer_id IS NOT NULL

UNION ALL

SELECT
    'Clientes SIN entrenador asignado' as descripcion,
    COUNT(*) as cantidad
FROM profiles
WHERE role = 'CLIENT' AND trainer_id IS NULL

UNION ALL

SELECT
    'Grupos creados' as descripcion,
    COUNT(*) as cantidad
FROM trainer_groups

UNION ALL

SELECT
    'Membresías activas' as descripcion,
    COUNT(*) as cantidad
FROM group_memberships
WHERE status = 'ACTIVE';


-- -----------------------------------------------------------------------------
-- 8. SCRIPT DE CORRECCIÓN: Asignar un cliente a un entrenador (si es necesario)
-- -----------------------------------------------------------------------------
-- ADVERTENCIA: Solo ejecutar si se confirma que no hay clientes asignados
-- y deseas asignar manualmente un cliente existente a un entrenador

/*
-- Primero obtén los IDs:
SELECT id, email, name FROM profiles WHERE role = 'TRAINER';
SELECT id, email, name FROM profiles WHERE role = 'CLIENT';

-- Luego ejecuta este UPDATE (descomenta y reemplaza los IDs):
UPDATE profiles
SET trainer_id = 'TRAINER_ID_AQUI'
WHERE id = 'CLIENT_ID_AQUI'
  AND role = 'CLIENT';

-- Verificar el cambio:
SELECT
    c.email as client_email,
    c.name as client_name,
    t.email as trainer_email,
    t.name as trainer_name
FROM profiles c
JOIN profiles t ON c.trainer_id = t.id
WHERE c.id = 'CLIENT_ID_AQUI';
*/
