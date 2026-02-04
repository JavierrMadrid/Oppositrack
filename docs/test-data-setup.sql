-- =============================================================================
-- DATOS DE PRUEBA PARA TESTS - Oppositrack
-- =============================================================================
-- Ejecutar en Supabase Dashboard → SQL Editor
-- Este script crea datos mínimos para validar todos los repositorios
-- =============================================================================

-- 1. USUARIOS
INSERT INTO profiles (id, email, full_name, role, subscription_type, created_at, updated_at) VALUES
('00000000-0000-0000-0000-000000000001', 'test-client@oppositrack.com', 'Test Client', 'CLIENT', 'FREE', NOW(), NOW()),
('00000000-0000-0000-0000-000000000002', 'test-trainer@oppositrack.com', 'Test Trainer', 'TRAINER', 'TRAINER_PRO', NOW(), NOW()),
('00000000-0000-0000-0000-000000000003', 'test-client2@oppositrack.com', 'Test Client 2', 'CLIENT', 'FREE', NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 2. OPOSICIÓN
INSERT INTO opposition_types (id, name, category, description, active, created_at, updated_at) VALUES
('00000000-0000-0000-0000-000000000010', 'Test - Policía Nacional', 'POLICE', 'Oposición de prueba', true, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 3. PRUEBA FÍSICA
INSERT INTO physical_tests (id, opposition_type_id, name, test_type, description, measurement_unit, passing_criteria, order_index, is_eliminatory, created_at, updated_at) VALUES
('00000000-0000-0000-0000-000000000011', '00000000-0000-0000-0000-000000000010', 'Test - 1000m', 'ENDURANCE', 'Carrera 1000m', 'TIME', '{"male": {"max": 240}, "female": {"max": 270}}', 1, true, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 4. TRAINING
INSERT INTO trainings (id, client_id, trainer_id, title, description, scheduled_date, status, created_at, updated_at) VALUES
('00000000-0000-0000-0000-000000000020', '00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000002', 'Test Training', 'Training de prueba', NOW() + INTERVAL '1 day', 'SCHEDULED', NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 5. EJERCICIO
INSERT INTO training_exercises (id, training_id, physical_test_id, target_value, sets, repetitions, notes, order_index, created_at) VALUES
('00000000-0000-0000-0000-000000000021', '00000000-0000-0000-0000-000000000020', '00000000-0000-0000-0000-000000000011', 220.00, 3, 1, 'Objetivo: mejorar tiempo', 1, NOW())
ON CONFLICT (id) DO NOTHING;

-- 6. RESULTADOS (3 para ver progreso)
INSERT INTO test_results (id, client_id, physical_test_id, training_id, value, passed, recorded_date, notes, created_at) VALUES
('00000000-0000-0000-0000-000000000030', '00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000011', '00000000-0000-0000-0000-000000000020', 250.50, false, NOW() - INTERVAL '30 days', 'Primer intento', NOW() - INTERVAL '30 days'),
('00000000-0000-0000-0000-000000000031', '00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000011', NULL, 235.00, true, NOW() - INTERVAL '15 days', 'Mejoría', NOW() - INTERVAL '15 days'),
('00000000-0000-0000-0000-000000000032', '00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000011', NULL, 220.00, true, NOW() - INTERVAL '5 days', 'Excelente progreso', NOW() - INTERVAL '5 days')
ON CONFLICT (id) DO NOTHING;

-- 7. GRUPO
INSERT INTO trainer_groups (id, trainer_id, name, description, invitation_code, max_members, opposition_type_id, is_active, created_at, updated_at) VALUES
('00000000-0000-0000-0000-000000000040', '00000000-0000-0000-0000-000000000002', 'Test Group', 'Grupo de prueba', 'TEST01', 10, '00000000-0000-0000-0000-000000000010', true, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 8. MEMBRESÍA
INSERT INTO group_memberships (id, group_id, client_id, opposition_type_id, role, status, joined_at) VALUES
('00000000-0000-0000-0000-000000000041', '00000000-0000-0000-0000-000000000040', '00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000010', 'MEMBER', 'ACTIVE', NOW())
ON CONFLICT (id) DO NOTHING;

-- 9. COMENTARIO
INSERT INTO comments (id, training_id, author_id, content, created_at, updated_at) VALUES
('00000000-0000-0000-0000-000000000050', '00000000-0000-0000-0000-000000000020', '00000000-0000-0000-0000-000000000002', 'Comentario de prueba', NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- =============================================================================
-- VERIFICAR
-- =============================================================================
SELECT 'Perfiles' AS tabla, COUNT(*) FROM profiles WHERE email LIKE 'test%'
UNION ALL SELECT 'Oposiciones', COUNT(*) FROM opposition_types WHERE name LIKE 'Test%'
UNION ALL SELECT 'Pruebas', COUNT(*) FROM physical_tests WHERE name LIKE 'Test%'
UNION ALL SELECT 'Trainings', COUNT(*) FROM trainings WHERE title LIKE 'Test%'
UNION ALL SELECT 'Resultados', COUNT(*) FROM test_results WHERE client_id = '00000000-0000-0000-0000-000000000001'
UNION ALL SELECT 'Grupos', COUNT(*) FROM trainer_groups WHERE name LIKE 'Test%'
UNION ALL SELECT 'Membresías', COUNT(*) FROM group_memberships WHERE client_id = '00000000-0000-0000-0000-000000000001'
UNION ALL SELECT 'Comentarios', COUNT(*) FROM comments WHERE training_id = '00000000-0000-0000-0000-000000000020';

-- Deberías ver:
-- Perfiles: 3
-- Oposiciones: 1
-- Pruebas: 1
-- Trainings: 1
-- Resultados: 3
-- Grupos: 1
-- Membresías: 1
-- Comentarios: 1
