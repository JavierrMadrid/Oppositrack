# 🧪 Guía de Validación del Backend - Oppositrack

## 📋 Índice
1. [Requisitos Previos](#requisitos-previos)
2. [Configuración de Datos de Prueba](#configuración-de-datos-de-prueba)
3. [Actualizar Constantes de Tests](#actualizar-constantes-de-tests)
4. [Ejecutar Tests](#ejecutar-tests)
5. [Troubleshooting](#troubleshooting)

---

## 1. Requisitos Previos

### ✅ Verificar Configuración de Supabase

1. **Abrir el archivo de configuración**:
   ```
   composeApp/src/commonMain/kotlin/com/oppositrack/core/data/SupabaseClient.kt
   ```

2. **Verificar credenciales**:
   ```kotlin
   object SupabaseClientProvider {
       val client = createSupabaseClient(
           supabaseUrl = "https://tu-proyecto.supabase.co",
           supabaseKey = "tu-anon-key"
       ) {
           install(Postgrest)
           install(Auth)
           install(Storage)
       }
   }
   ```

3. **Obtener credenciales**:
   - Ve a tu proyecto en [Supabase Dashboard](https://app.supabase.com)
   - Settings → API
   - Copia: `Project URL` y `anon public` key

---

## 2. Configuración de Datos de Prueba

### 📊 Paso 1: Verificar Esquema de BD

Ve a Supabase Dashboard → SQL Editor y ejecuta:

```sql
-- Verificar que todas las tablas existen
SELECT table_name
FROM information_schema.tables
WHERE table_schema = 'public'
ORDER BY table_name;
```

**Deberías ver**:
- profiles
- opposition_types
- physical_tests
- trainer_groups
- group_memberships
- trainings
- training_exercises
- test_results
- comments
- attachments

### 📊 Paso 2: Crear Datos de Prueba

Ejecuta este script SQL completo en SQL Editor:

```sql
-- =============================================================================
-- SCRIPT DE DATOS DE PRUEBA - Oppositrack
-- =============================================================================
-- Este script crea datos de prueba para validar todos los repositorios
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. USUARIOS DE PRUEBA
-- -----------------------------------------------------------------------------

-- Cliente de prueba
INSERT INTO profiles (
    id,
    email,
    full_name,
    role,
    gender,
    date_of_birth,
    subscription_type,
    created_at,
    updated_at
) VALUES (
    '00000000-0000-0000-0000-000000000001',
    'test-client@oppositrack.com',
    'Test Client User',
    'CLIENT',
    'MALE',
    '1990-01-01',
    'FREE',
    NOW(),
    NOW()
) ON CONFLICT (id) DO NOTHING;

-- Entrenador de prueba
INSERT INTO profiles (
    id,
    email,
    full_name,
    role,
    subscription_type,
    created_at,
    updated_at
) VALUES (
    '00000000-0000-0000-0000-000000000002',
    'test-trainer@oppositrack.com',
    'Test Trainer User',
    'TRAINER',
    'TRAINER_PRO',
    NOW(),
    NOW()
) ON CONFLICT (id) DO NOTHING;

-- Cliente adicional para tests de grupos
INSERT INTO profiles (
    id,
    email,
    full_name,
    role,
    subscription_type,
    created_at,
    updated_at
) VALUES (
    '00000000-0000-0000-0000-000000000003',
    'test-client2@oppositrack.com',
    'Test Client 2',
    'CLIENT',
    'FREE',
    NOW(),
    NOW()
) ON CONFLICT (id) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 2. OPOSICIÓN Y PRUEBA FÍSICA DE PRUEBA
-- -----------------------------------------------------------------------------

-- Verificar si ya existe una oposición activa
DO $$
DECLARE
    v_opposition_id UUID;
    v_physical_test_id UUID;
BEGIN
    -- Intentar obtener una oposición existente
    SELECT id INTO v_opposition_id
    FROM opposition_types
    WHERE active = true
    LIMIT 1;

    -- Si no existe, crear una de prueba
    IF v_opposition_id IS NULL THEN
        INSERT INTO opposition_types (
            id,
            name,
            category,
            description,
            active,
            created_at,
            updated_at
        ) VALUES (
            '00000000-0000-0000-0000-000000000010',
            'Test Opposition - Policía Nacional',
            'POLICE',
            'Oposición de prueba para tests',
            true,
            NOW(),
            NOW()
        ) ON CONFLICT (id) DO NOTHING;

        v_opposition_id := '00000000-0000-0000-0000-000000000010';
    END IF;

    -- Verificar si existe una prueba física
    SELECT id INTO v_physical_test_id
    FROM physical_tests
    WHERE opposition_type_id = v_opposition_id
    LIMIT 1;

    -- Si no existe, crear una de prueba
    IF v_physical_test_id IS NULL THEN
        INSERT INTO physical_tests (
            id,
            opposition_type_id,
            name,
            test_type,
            description,
            measurement_unit,
            passing_criteria,
            order_index,
            is_eliminatory,
            created_at,
            updated_at
        ) VALUES (
            '00000000-0000-0000-0000-000000000011',
            v_opposition_id,
            'Test - 1000 metros lisos',
            'ENDURANCE',
            'Carrera de resistencia de 1000 metros',
            'TIME',
            '{"male": {"max": 240}, "female": {"max": 270}}',
            1,
            true,
            NOW(),
            NOW()
        ) ON CONFLICT (id) DO NOTHING;
    END IF;
END $$;

-- -----------------------------------------------------------------------------
-- 3. TRAINING DE PRUEBA
-- -----------------------------------------------------------------------------

INSERT INTO trainings (
    id,
    client_id,
    trainer_id,
    title,
    description,
    scheduled_date,
    status,
    created_at,
    updated_at
) VALUES (
    '00000000-0000-0000-0000-000000000020',
    '00000000-0000-0000-0000-000000000001', -- test-client
    '00000000-0000-0000-0000-000000000002', -- test-trainer
    'Test Training Session',
    'Training de prueba para tests',
    NOW() + INTERVAL '1 day',
    'SCHEDULED',
    NOW(),
    NOW()
) ON CONFLICT (id) DO NOTHING;

-- Ejercicio del training
INSERT INTO training_exercises (
    id,
    training_id,
    physical_test_id,
    target_value,
    sets,
    repetitions,
    notes,
    order_index,
    created_at
) VALUES (
    '00000000-0000-0000-0000-000000000021',
    '00000000-0000-0000-0000-000000000020',
    '00000000-0000-0000-0000-000000000011',
    220.00,
    3,
    1,
    'Objetivo: mejorar tiempo',
    1,
    NOW()
) ON CONFLICT (id) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 4. TEST RESULTS DE PRUEBA
-- -----------------------------------------------------------------------------

-- Resultado 1 (más antiguo)
INSERT INTO test_results (
    id,
    client_id,
    physical_test_id,
    training_id,
    value,
    passed,
    recorded_date,
    notes,
    created_at
) VALUES (
    '00000000-0000-0000-0000-000000000030',
    '00000000-0000-0000-0000-000000000001',
    '00000000-0000-0000-0000-000000000011',
    '00000000-0000-0000-0000-000000000020',
    250.50,
    false,
    NOW() - INTERVAL '30 days',
    'Primer intento',
    NOW() - INTERVAL '30 days'
) ON CONFLICT (id) DO NOTHING;

-- Resultado 2 (mejoría)
INSERT INTO test_results (
    id,
    client_id,
    physical_test_id,
    training_id,
    value,
    passed,
    recorded_date,
    notes,
    created_at
) VALUES (
    '00000000-0000-0000-0000-000000000031',
    '00000000-0000-0000-0000-000000000001',
    '00000000-0000-0000-0000-000000000011',
    NULL,
    235.00,
    true,
    NOW() - INTERVAL '15 days',
    'Segunda prueba - mejor tiempo',
    NOW() - INTERVAL '15 days'
) ON CONFLICT (id) DO NOTHING;

-- Resultado 3 (más reciente)
INSERT INTO test_results (
    id,
    client_id,
    physical_test_id,
    training_id,
    value,
    passed,
    recorded_date,
    notes,
    created_at
) VALUES (
    '00000000-0000-0000-0000-000000000032',
    '00000000-0000-0000-0000-000000000001',
    '00000000-0000-0000-0000-000000000011',
    NULL,
    220.00,
    true,
    NOW() - INTERVAL '5 days',
    'Tercera prueba - excelente progreso',
    NOW() - INTERVAL '5 days'
) ON CONFLICT (id) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 5. GRUPO DE PRUEBA
-- -----------------------------------------------------------------------------

INSERT INTO trainer_groups (
    id,
    trainer_id,
    name,
    description,
    invitation_code,
    max_members,
    opposition_type_id,
    is_active,
    created_at,
    updated_at
) VALUES (
    '00000000-0000-0000-0000-000000000040',
    '00000000-0000-0000-0000-000000000002',
    'Test Training Group',
    'Grupo de prueba para tests',
    'TEST01',
    10,
    '00000000-0000-0000-0000-000000000010',
    true,
    NOW(),
    NOW()
) ON CONFLICT (id) DO NOTHING;

-- Membresía del cliente en el grupo
INSERT INTO group_memberships (
    id,
    group_id,
    client_id,
    opposition_type_id,
    role,
    status,
    joined_at
) VALUES (
    '00000000-0000-0000-0000-000000000041',
    '00000000-0000-0000-0000-000000000040',
    '00000000-0000-0000-0000-000000000001',
    '00000000-0000-0000-0000-000000000010',
    'MEMBER',
    'ACTIVE',
    NOW()
) ON CONFLICT (id) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 6. COMENTARIOS Y ADJUNTOS (OPCIONAL)
-- -----------------------------------------------------------------------------

INSERT INTO comments (
    id,
    training_id,
    author_id,
    content,
    created_at,
    updated_at
) VALUES (
    '00000000-0000-0000-0000-000000000050',
    '00000000-0000-0000-0000-000000000020',
    '00000000-0000-0000-0000-000000000002',
    'Comentario de prueba del entrenador',
    NOW(),
    NOW()
) ON CONFLICT (id) DO NOTHING;

-- =============================================================================
-- VERIFICACIÓN
-- =============================================================================

SELECT 'Datos de prueba creados exitosamente!' AS status;

-- Verificar conteo
SELECT
    'Profiles' AS table_name, COUNT(*) AS count FROM profiles WHERE email LIKE 'test%'
UNION ALL
SELECT 'Opposition Types', COUNT(*) FROM opposition_types WHERE name LIKE 'Test%'
UNION ALL
SELECT 'Physical Tests', COUNT(*) FROM physical_tests WHERE name LIKE 'Test%'
UNION ALL
SELECT 'Trainings', COUNT(*) FROM trainings WHERE title LIKE 'Test%'
UNION ALL
SELECT 'Test Results', COUNT(*) FROM test_results WHERE client_id = '00000000-0000-0000-0000-000000000001'
UNION ALL
SELECT 'Groups', COUNT(*) FROM trainer_groups WHERE name LIKE 'Test%'
UNION ALL
SELECT 'Memberships', COUNT(*) FROM group_memberships WHERE client_id = '00000000-0000-0000-0000-000000000001';
```

### ✅ Verificar Creación

Deberías ver algo como:
```
Profiles: 3
Opposition Types: 1
Physical Tests: 1
Trainings: 1
Test Results: 3
Groups: 1
Memberships: 1
```

---

## 3. Actualizar Constantes de Tests

### 📝 IDs de Prueba a Usar

Copia estos IDs para usar en los tests:

```kotlin
// Usuarios
TEST_CLIENT_ID = "00000000-0000-0000-0000-000000000001"
TEST_TRAINER_ID = "00000000-0000-0000-0000-000000000002"
TEST_CLIENT_2_ID = "00000000-0000-0000-0000-000000000003"

// Opposition y Physical Test
TEST_OPPOSITION_ID = "00000000-0000-0000-0000-000000000010"
TEST_PHYSICAL_TEST_ID = "00000000-0000-0000-0000-000000000011"

// Training
TEST_TRAINING_ID = "00000000-0000-0000-0000-000000000020"

// Group
TEST_GROUP_ID = "00000000-0000-0000-0000-000000000040"
TEST_INVITATION_CODE = "TEST01"
```

### 📂 Archivos a Actualizar

Ve a cada archivo de test y actualiza las constantes:

1. **TestResultRepositoryTest.kt**
2. **TrainingRepositoryTest.kt** (si lo creamos)
3. **UserRepositoryTest.kt**
4. **GroupRepositoryTest.kt**

---

## 4. Ejecutar Tests

### 🚀 Opción 1: Todos los Tests

```bash
./gradlew test
```

### 🎯 Opción 2: Test Específico

```bash
# Solo TestResultRepository
./gradlew test --tests "com.oppositrack.data.repository.TestResultRepositoryTest"

# Solo UserRepository
./gradlew test --tests "com.oppositrack.data.repository.UserRepositoryTest"

# Solo GroupRepository
./gradlew test --tests "com.oppositrack.data.repository.GroupRepositoryTest"
```

### 📱 Opción 3: Android Tests

```bash
./gradlew testDebugUnitTest
```

---

## 5. Troubleshooting

### ❌ Error: "Connection refused"

**Causa**: Supabase no está configurado o URL incorrecta

**Solución**:
1. Verifica URL en `SupabaseClient.kt`
2. Verifica que incluye `https://`
3. Prueba acceder a la URL en el navegador

### ❌ Error: "404 Not Found"

**Causa**: Los IDs de prueba no existen en tu BD

**Solución**:
1. Re-ejecuta el script SQL de datos de prueba
2. Verifica que los IDs coincidan
3. Consulta directamente en Supabase:
   ```sql
   SELECT id, email FROM profiles WHERE email LIKE 'test%';
   ```

### ❌ Error: "Unauthorized" o "403"

**Causa**: Problemas con RLS policies

**Solución**:
1. Verifica que usas la `anon` key (no la `service_role`)
2. Temporalmente desactiva RLS para tests:
   ```sql
   ALTER TABLE profiles DISABLE ROW LEVEL SECURITY;
   -- (desactiva para cada tabla que necesites)
   ```
3. Recuerda reactivar RLS después:
   ```sql
   ALTER TABLE profiles ENABLE ROW LEVEL SECURITY;
   ```

### ❌ Tests comentados

**Causa**: Los tests vienen comentados por defecto

**Solución**:
1. Abre el archivo de test
2. Encuentra el test que quieres ejecutar
3. Descomenta el bloque `runBlocking { ... }`
4. Guarda y ejecuta

---

## 📊 Checklist de Validación

Marca cada item cuando lo completes:

- [ ] ✅ Supabase configurado en `SupabaseClient.kt`
- [ ] ✅ Script SQL ejecutado sin errores
- [ ] ✅ Datos de prueba verificados (query de conteo)
- [ ] ✅ Constantes actualizadas en tests
- [ ] ✅ TestResultRepository - tests descomentados
- [ ] ✅ TestResultRepository - tests pasan
- [ ] ✅ UserRepository - tests descomentados
- [ ] ✅ UserRepository - tests pasan
- [ ] ✅ GroupRepository - tests descomentados
- [ ] ✅ GroupRepository - tests pasan
- [ ] ✅ TrainingRepository - tests descomentados (si aplica)
- [ ] ✅ TrainingRepository - tests pasan (si aplica)

---

## 🎯 Siguiente Paso

Una vez que todos los tests pasen:

✅ **Backend 100% validado**
✅ **Listo para implementar UI**

Puedes proceder con confianza a implementar las pantallas sabiendo que toda la lógica de datos funciona correctamente.

---

## 📞 Soporte

Si encuentras errores:
1. Lee el mensaje de error completo
2. Verifica el Troubleshooting arriba
3. Consulta logs de Supabase (Dashboard → Logs)
4. Verifica que los datos existen en las tablas

---

**¡Buena suerte con la validación! 🚀**
