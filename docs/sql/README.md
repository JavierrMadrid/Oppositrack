# Migraciones de Base de Datos - Oppositrack

Este directorio contiene todas las migraciones SQL para la base de datos de Supabase.

## ⚠️ IMPORTANTE: Problema de Recursión Infinita en RLS

Si al registrar o iniciar sesión con un nuevo usuario recibes el error:
```
infinite recursion detected in policy for relation "profiles"
```

**Solución inmediata:** Ejecuta el script:
```bash
docs/sql/fix-rls-ESPECIFICO-eliminar-politica-recursiva.sql
```

Este error ocurre cuando las políticas RLS de una tabla consultan la misma tabla, creando un bucle infinito.

---

## Estructura de Archivos

- `supabase-schema.sql` - Esquema inicial básico
- `supabase-complete-schema.sql` - Esquema completo con todas las tablas
- `supabase-initial-data.sql` - Datos iniciales (oposiciones, pruebas físicas)
- `migration-*.sql` - Migraciones incrementales
- `fix-*.sql` - Scripts de corrección de bugs

## Migraciones Disponibles

### 1. migration-2026-02-05-add-missing-columns.sql
**Estado**: ✅ Aplicada

Añade:
- `profiles.opposition_id` - Oposición objetivo del cliente
- `trainings.training_type` - Tipo de entrenamiento (FREE/TEST_SIMULATION)
- `trainings.physical_test_id` - Referencia a prueba física
- Tablas `opposition_types` y `physical_tests`

### 2. migration-2026-02-06-add-trainer-id.sql
**Estado**: ⏳ Pendiente de aplicar

Añade:
- `profiles.trainer_id` - Entrenador asignado al cliente
- Función de validación para asignación de entrenador
- Trigger para validar que solo CLIENTs tengan entrenador
- Políticas RLS actualizadas para acceso a datos de entrenador/cliente

### 3. fix-rls-infinite-recursion-2026-02-06.sql ⚠️
**Estado**: 🔥 **CRÍTICO - Aplicar si hay error de recursión infinita**

Corrige:
- Políticas RLS en `profiles` que causaban recursión infinita
- Políticas RLS en `trainer_groups` simplificadas
- Políticas RLS en `trainings` optimizadas
- Elimina verificaciones de `role` que causaban consultas circulares

**Síntomas del problema:**
- Error al registrar nuevos usuarios
- Error al hacer login: "infinite recursion detected"
- Error al consultar perfil de usuario

**Causa raíz:**
Las políticas de `trainer_groups` verificaban `profiles.role`, lo que creaba una consulta circular cuando se intentaba leer un perfil.

**Solución:**
Eliminar verificaciones de `role` en las políticas RLS. La validación de roles ahora se hace en la capa de aplicación.

---

## Cómo Ejecutar una Migración

### Opción 1: Desde Supabase Dashboard (Recomendado)

1. Ve a tu proyecto en [Supabase Dashboard](https://app.supabase.com)
2. Navega a **SQL Editor** en el menú lateral
3. Crea una nueva query
4. Copia y pega el contenido completo del archivo de migración
5. Haz clic en **Run** para ejecutar
6. Verifica los mensajes NOTICE que confirman las operaciones

### Opción 2: Desde CLI de Supabase

```bash
# Instalar Supabase CLI si no lo tienes
npm install -g supabase

# Login
supabase login

# Ejecutar migración
supabase db push --db-url "postgresql://postgres:[password]@[host]:5432/postgres"

# O conectarte directamente
psql "postgresql://postgres:[password]@[host]:5432/postgres" < migration-2026-02-06-add-trainer-id.sql
```

### Opción 3: Usando psql directamente

```bash
psql "postgresql://postgres:[password]@db.[project-ref].supabase.co:5432/postgres" \
  -f migration-2026-02-06-add-trainer-id.sql
```

## Estado Actual de la Base de Datos

### Tabla `profiles`

| Columna | Tipo | Descripción | Estado |
|---------|------|-------------|--------|
| id | UUID | Primary Key | ✅ |
| email | TEXT | Email único | ✅ |
| full_name | TEXT | Nombre completo | ✅ |
| role | TEXT | TRAINER/CLIENT | ✅ |
| subscription_type | TEXT | Tipo de suscripción | ✅ |
| opposition_id | UUID | Oposición objetivo (CLIENT) | ✅ |
| **trainer_id** | **UUID** | **Entrenador asignado (CLIENT)** | ⏳ **Pendiente** |
| profile_image_url | TEXT | URL imagen perfil | ✅ |
| phone_number | TEXT | Teléfono | ✅ |
| created_at | TIMESTAMPTZ | Fecha creación | ✅ |
| updated_at | TIMESTAMPTZ | Última actualización | ✅ |
| subscription_expires_at | TIMESTAMPTZ | Expiración suscripción | ✅ |

## Próxima Migración Requerida

```bash
# Ejecutar en Supabase
docs/sql/migration-2026-02-06-add-trainer-id.sql
```

## Verificación Post-Migración

Después de ejecutar `migration-2026-02-06-add-trainer-id.sql`, verifica:

```sql
-- 1. Verificar que la columna existe
SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_name = 'profiles' AND column_name = 'trainer_id';

-- 2. Verificar el índice
SELECT indexname, indexdef
FROM pg_indexes
WHERE tablename = 'profiles' AND indexname LIKE '%trainer%';

-- 3. Verificar el trigger
SELECT trigger_name, event_manipulation, event_object_table
FROM information_schema.triggers
WHERE trigger_name = 'validate_trainer_assignment_trigger';

-- 4. Verificar las políticas RLS
SELECT policyname, cmd, qual
FROM pg_policies
WHERE tablename = 'profiles' AND policyname LIKE '%trainer%';
```

## Testing Manual

Después de la migración, puedes probar:

```sql
-- 1. Crear un usuario TRAINER
INSERT INTO profiles (id, email, full_name, role, subscription_type)
VALUES (
    '00000000-0000-0000-0000-000000000001',
    'trainer@test.com',
    'Test Trainer',
    'TRAINER',
    'TRAINER_BASIC'
);

-- 2. Crear un usuario CLIENT con trainer asignado
INSERT INTO profiles (id, email, full_name, role, subscription_type, trainer_id)
VALUES (
    '00000000-0000-0000-0000-000000000002',
    'client@test.com',
    'Test Client',
    'CLIENT',
    'FREE',
    '00000000-0000-0000-0000-000000000001'  -- ID del trainer
);

-- 3. Intentar asignar un CLIENT como trainer (debe fallar)
INSERT INTO profiles (id, email, full_name, role, subscription_type, trainer_id)
VALUES (
    '00000000-0000-0000-0000-000000000003',
    'client2@test.com',
    'Test Client 2',
    'CLIENT',
    'FREE',
    '00000000-0000-0000-0000-000000000002'  -- CLIENT ID - debe fallar
);
-- ERROR esperado: El trainer_id debe corresponder a un usuario con role=TRAINER

-- 4. Intentar que un TRAINER tenga trainer (debe fallar)
UPDATE profiles
SET trainer_id = '00000000-0000-0000-0000-000000000001'
WHERE id = '00000000-0000-0000-0000-000000000001';
-- ERROR esperado: Los usuarios con role=TRAINER no pueden tener un entrenador asignado

-- 5. Limpiar datos de prueba
DELETE FROM profiles WHERE id IN (
    '00000000-0000-0000-0000-000000000001',
    '00000000-0000-0000-0000-000000000002'
);
```

## Rollback

Si necesitas revertir la migración `trainer_id`:

```sql
BEGIN;

-- Eliminar políticas
DROP POLICY IF EXISTS "Users can read their trainer profile" ON profiles;

-- Eliminar trigger
DROP TRIGGER IF EXISTS validate_trainer_assignment_trigger ON profiles;

-- Eliminar función
DROP FUNCTION IF EXISTS validate_trainer_assignment();

-- Eliminar índices
DROP INDEX IF EXISTS idx_profiles_trainer_id;
DROP INDEX IF EXISTS idx_profiles_trainer_role;

-- Eliminar columna
ALTER TABLE profiles DROP COLUMN IF EXISTS trainer_id;

COMMIT;
```

## Contacto

Para problemas con las migraciones, contacta al equipo de desarrollo.
