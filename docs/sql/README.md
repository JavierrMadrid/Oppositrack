# Migraciones de Base de Datos - Oppositrack

Este directorio contiene todas las migraciones SQL para la base de datos de Supabase.

## 🚀 Inicio Rápido

### Para Bases de Datos Nuevas (Recomendado)

Ejecuta el script unificado que contiene todo lo necesario:

```bash
docs/sql/00-setup-completo-unificado.sql
```

Este script incluye:
- ✅ Esquema completo de todas las tablas
- ✅ Todas las migraciones aplicadas (2026-02-05 y 2026-02-06)
- ✅ Políticas RLS sin recursión infinita
- ✅ Datos iniciales (10 oposiciones españolas)
- ✅ Triggers y funciones de validación

### Para Bases de Datos Existentes

Si ya tienes una base de datos configurada, ejecuta solo las migraciones necesarias en orden:

1. `migration-2026-02-05-add-missing-columns.sql`
2. `migration-2026-02-06-add-trainer-id.sql`
3. `fix-rls-completo-sin-recursion.sql` (si experimentas errores de recursión)

```

Este error ocurre cuando las políticas RLS consultan la misma tabla, creando un bucle infinito.

---

## Estructura de Archivos

### Scripts Activos

- `00-setup-completo-unificado.sql` - **[RECOMENDADO]** Setup completo para bases de datos nuevas
- `migration-2026-02-05-add-missing-columns.sql` - Añade opposition_id, training_type, physical_test_id
- `migration-2026-02-06-add-trainer-id.sql` - Añade trainer_id y relación entrenador-cliente
- `fix-rls-completo-sin-recursion.sql` - Corrige políticas RLS problemáticas
- `fix-update-opposition-rpc.sql` - Función RPC para actualizar oposición del usuario

### Scripts Legacy (deprecated/)

Estos scripts han sido consolidados en `00-setup-completo-unificado.sql`:
- `supabase-schema.sql` - Esquema inicial básico (obsoleto)
- `fix-rls-recursion-2026-02-05.sql` - Primera versión del fix RLS (obsoleto)
- `fix-rls-ESPECIFICO-eliminar-politica-recursiva.sql` - Fix parcial (obsoleto)
- `fix-rls-client-read-trainer.sql` - Causa recursión, no usar (obsoleto)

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

### 4. migration-2026-02-10-add-trainer-invitations.sql
**Estado**: ⏳ Pendiente de aplicar
**Módulo**: Entrenador MVP (Fase 1)

Añade:
- Tabla `trainer_invitations` para gestionar invitaciones de entrenador a cliente
- Campos:
  - `trainer_id` - Entrenador que envía la invitación
  - `client_email` - Email del cliente a invitar
  - `invitation_code` - Código único de 8 caracteres (ej: "AB12CD34")
  - `status` - Estado: PENDING, ACCEPTED, EXPIRED, CANCELLED
  - `expires_at` - Expira 7 días después de creación
  - `message` - Mensaje personalizado opcional
- Índices optimizados para búsquedas por trainer, código, email, estado
- Políticas RLS para trainers y clients
- Función `mark_expired_invitations()` para job automático de expiración

**Casos de uso:**
- Entrenador invita cliente por email → genera código único
- Cliente acepta invitación con el código → actualiza `profiles.trainer_id`
- Sistema marca invitaciones expiradas (job automático)
- Entrenador cancela invitación pendiente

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
## Estado Actual de la Base de Datos

### Tabla `profiles`

| Columna | Tipo | Descripción | Estado |
|---------|------|-------------|--------|
| id | UUID | Primary Key | ✅ |
| email | TEXT | Email único | ✅ |
| name | TEXT | Nombre completo | ✅ |
| role | TEXT | TRAINER/CLIENT | ✅ |
| subscription_type | TEXT | Tipo de suscripción | ✅ |
| opposition_id | UUID | Oposición objetivo (CLIENT) | ✅ |
| trainer_id | UUID | Entrenador asignado (CLIENT) | ✅ |
| profile_image_url | TEXT | URL imagen perfil | ✅ |
| phone_number | TEXT | Teléfono | ✅ |
| created_at | TIMESTAMPTZ | Fecha creación | ✅ |
| updated_at | TIMESTAMPTZ | Última actualización | ✅ |
| subscription_expires_at | TIMESTAMPTZ | Expiración suscripción | ✅ |

## Esquema Completo de Tablas

### `opposition_types`
Tipos de oposiciones (Policía Nacional, Bomberos, etc.)

### `physical_tests`
Pruebas físicas asociadas a cada oposición con:
- `measurement_unit`: TIME, REPETITIONS, DISTANCE, POINTS, CENTIMETERS
- `passing_criteria`: JSONB con criterios mínimos/máximos por sexo

### `trainings`
Entrenamientos con dos tipos:
- `FREE`: Entrenamiento personalizado libre
- `TEST_SIMULATION`: Simulación de prueba física (requiere `physical_test_id`)

### `test_results`
Resultados de las simulaciones de pruebas físicas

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
INSERT INTO profiles (id, email, name, role, subscription_type)
VALUES (
    '00000000-0000-0000-0000-000000000001',
    'trainer@test.com',
    'Test Trainer',
    'TRAINER',
    'TRAINER_BASIC'
);

-- 2. Crear un usuario CLIENT con trainer asignado
INSERT INTO profiles (id, email, name, role, subscription_type, trainer_id)
VALUES (
    '00000000-0000-0000-0000-000000000002',
    'client@test.com',
    'Test Client',
    'CLIENT',
    'FREE',
    '00000000-0000-0000-0000-000000000001'  -- ID del trainer
);

-- 3. Intentar asignar un CLIENT como trainer (debe fallar)
INSERT INTO profiles (id, email, name, role, subscription_type, trainer_id)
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
