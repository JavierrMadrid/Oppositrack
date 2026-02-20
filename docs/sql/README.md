# Migraciones de Base de Datos — Oppositrack

Este directorio contiene todos los scripts SQL para Supabase.

---

## Inicio Rápido

### Base de datos nueva
Ejecuta el script unificado (incluye todo hasta 2026-02-06):

```
docs/sql/00-setup-completo-unificado.sql
```

Después aplica las migraciones incrementales **en orden** (ver tabla de estado abajo).

### Base de datos existente
Aplica solo las migraciones que aún no hayas ejecutado, en orden cronológico.

---

## Estado de Migraciones

| Archivo | Fecha | Descripción | Incluido en setup unificado |
|---------|-------|-------------|---------------------------|
| `00-setup-completo-unificado.sql` | 2026-02-06 | Esquema base + RLS + 10 oposiciones seed | ✅ Es el setup base |
| `migration-2026-02-06-add-gender.sql` | 2026-02-06 | Añade `profiles.gender` TEXT CHECK (MALE/FEMALE) | ⬜ Aplicar si no está en el setup |
| `migration-2026-02-10-add-trainer-invitations.sql` | 2026-02-10 | Crea tabla `trainer_invitations` | ⬜ Aplicar |
| `migration-2026-02-15-fix-trainer-view-clients-rls.sql` | 2026-02-15 | Simplifica RLS SELECT de profiles (elimina EXISTS recursivo) | ⬜ Aplicar |
| `migration-2026-02-16-fix-group-memberships-rls.sql` | 2026-02-16 | Corrige RLS de `group_memberships` para entrenadores | ⬜ Aplicar |
| `migration-2026-02-16-training-templates.sql` | 2026-02-16 | Crea tablas `training_templates` y `template_exercises` | ⬜ Aplicar |
| `migration-2026-02-17-add-trainer-assigned-type.sql` | 2026-02-17 | Añade `TRAINER_ASSIGNED` al CHECK de `training_type` | ⬜ Aplicar |
| `migration-2026-02-17-remove-target-value.sql` | 2026-02-17 | Elimina `target_value` de `template_exercises`, fix `tags` default | ⬜ Aplicar |
| `migration-2026-02-18-add-training-template-fields.sql` | 2026-02-18 | Añade `difficulty`, `category`, `estimated_duration` a `trainings` | ⬜ Aplicar |
| `migration-2026-02-20-decouple-exercises-from-physical-tests.sql` | 2026-02-20 | Añade `exercise_name` TEXT a `training_exercises` y `template_exercises`; hace `physical_test_id` nullable | ⬜ Aplicar |
| `migration-2026-02-20-fix-rls-training-completion.sql` | 2026-02-20 | Corrige políticas UPDATE en `trainings` para completar entrenamientos | ⬜ Aplicar |

### Scripts de emergencia / utilidad

| Archivo | Uso |
|---------|-----|
| `fix-rls-todas-las-tablas-sin-recursion.sql` | Corrige RLS recursivo en todas las tablas (aplicar si hay error "infinite recursion") |
| `rollback-and-fix-rls.sql` | Rollback de emergencia: elimina y recrea la política SELECT de profiles |
| `debug-check-trainer-clients.sql` | Consultas diagnóstico para verificar relaciones entrenador-cliente |

---

## Cómo ejecutar una migración

### Opción A — Supabase Dashboard (recomendado)

1. Ve a tu proyecto en [Supabase Dashboard](https://app.supabase.com)
2. Navega a **SQL Editor**
3. Crea una nueva query y pega el contenido del archivo
4. Haz clic en **Run**

### Opción B — psql CLI

```bash
psql "postgresql://postgres:[password]@[host]:5432/postgres" < nombre-del-archivo.sql
```

---

## Esquema actual de tablas

### `profiles`

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | UUID PK | ID del usuario (= auth.users.id) |
| email | TEXT UNIQUE | Email del usuario |
| name | TEXT | Nombre completo |
| role | TEXT | `TRAINER` / `CLIENT` |
| subscription_type | TEXT | `FREE` / `TRAINER_BASIC` / `TRAINER_PRO` |
| subscription_expires_at | TIMESTAMPTZ | Expiración de suscripción |
| opposition_id | UUID FK | Oposición objetivo (CLIENT) |
| gender | TEXT | `MALE` / `FEMALE` — añadido en 2026-02-06 |
| trainer_id | UUID FK | Entrenador asignado (CLIENT) |
| profile_image_url | TEXT | URL imagen de perfil |
| phone_number | TEXT | Teléfono |
| created_at | TIMESTAMPTZ | Fecha de creación |
| updated_at | TIMESTAMPTZ | Última actualización |

### `opposition_types`

Tipos de oposiciones (Policía Nacional, Bomberos, etc.).

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | UUID PK | |
| name | TEXT | Nombre de la oposición |
| description | TEXT | |
| category | TEXT | Categoría (POLICE, FIRE, MILITARY, …) |
| image_url | TEXT | |
| requirements | TEXT | |
| active | BOOLEAN | Solo se muestran las activas |

### `physical_tests`

Pruebas físicas de cada oposición.

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | UUID PK | |
| opposition_type_id | UUID FK | |
| name | TEXT | Nombre de la prueba |
| description | TEXT | |
| measurement_unit | TEXT | `TIME` / `REPETITIONS` / `DISTANCE` / `POINTS` / `CENTIMETERS` |
| passing_criteria | JSONB | `{ male: { min, max }, female: { min, max } }` |
| order_index | INTEGER | Orden dentro de la oposición |

### `trainings`

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | UUID PK | |
| client_id | UUID FK | Cliente |
| trainer_id | UUID FK | Entrenador asignado (nullable) |
| training_type | TEXT | `FREE` / `TEST_SIMULATION` / `TRAINER_ASSIGNED` |
| physical_test_id | UUID FK | Solo para TEST_SIMULATION |
| template_id | UUID FK | Plantilla origen (nullable) |
| title | TEXT | |
| description | TEXT | |
| difficulty | TEXT | añadido 2026-02-18 |
| category | TEXT | añadido 2026-02-18 |
| estimated_duration | INTEGER | Minutos — añadido 2026-02-18 |
| scheduled_date | TIMESTAMPTZ | |
| completed_at | TIMESTAMPTZ | |
| is_completed | BOOLEAN | |
| created_at | TIMESTAMPTZ | |
| updated_at | TIMESTAMPTZ | |

### `training_exercises`

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | UUID PK | |
| training_id | UUID FK | |
| physical_test_id | UUID FK | **nullable** desde 2026-02-20 |
| exercise_name | TEXT | Nombre libre — añadido 2026-02-20 |
| sets | INTEGER | |
| repetitions | INTEGER | |
| notes | TEXT | |
| order_index | INTEGER | |

### `test_results`

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | UUID PK | |
| training_id | UUID FK | |
| client_id | UUID FK | |
| physical_test_id | UUID FK | |
| value | DECIMAL | Resultado numérico |
| unit | TEXT | Unidad de medida |
| passed | BOOLEAN | ¿Superó el criterio? |
| notes | TEXT | |
| recorded_at | TIMESTAMPTZ | |

### `trainer_groups`

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | UUID PK | |
| trainer_id | UUID FK | |
| name | TEXT | |
| description | TEXT | |
| invitation_code | TEXT UNIQUE | Código de 8 caracteres |
| max_members | INTEGER | |
| created_at | TIMESTAMPTZ | |
| updated_at | TIMESTAMPTZ | |

### `group_memberships`

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | UUID PK | |
| group_id | UUID FK | |
| client_id | UUID FK | |
| joined_at | TIMESTAMPTZ | |

### `trainer_invitations`

Creada en `migration-2026-02-10-add-trainer-invitations.sql`.

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | UUID PK | |
| trainer_id | UUID FK | |
| client_email | TEXT | Email del cliente invitado |
| invitation_code | TEXT UNIQUE | Código de 8 caracteres |
| status | TEXT | `PENDING` / `ACCEPTED` / `EXPIRED` / `CANCELLED` |
| expires_at | TIMESTAMPTZ | 7 días tras la creación |
| message | TEXT | Mensaje personalizado (opcional) |
| created_at | TIMESTAMPTZ | |
| updated_at | TIMESTAMPTZ | |

### `training_templates`

Creada en `migration-2026-02-16-training-templates.sql`.

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | UUID PK | |
| trainer_id | UUID FK | |
| title | TEXT | |
| description | TEXT | |
| training_type | TEXT | `FREE` / `TEST_SIMULATION` |
| physical_test_id | UUID FK | Solo TEST_SIMULATION |
| difficulty | TEXT | |
| category | TEXT | |
| estimated_duration | INTEGER | |
| tags | TEXT[] | |
| is_public | BOOLEAN | |
| created_at | TIMESTAMPTZ | |
| updated_at | TIMESTAMPTZ | |

### `template_exercises`

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | UUID PK | |
| template_id | UUID FK | |
| physical_test_id | UUID FK | nullable desde 2026-02-20 |
| exercise_name | TEXT | Nombre libre — añadido 2026-02-20 |
| sets | INTEGER | |
| repetitions | INTEGER | |
| notes | TEXT | |
| order_index | INTEGER | |

---

## Índices importantes

Los siguientes índices existen (o deben existir) para las consultas más frecuentes:

```sql
-- profiles
CREATE INDEX idx_profiles_trainer_id ON profiles(trainer_id);
CREATE INDEX idx_profiles_opposition_id ON profiles(opposition_id);
CREATE INDEX idx_profiles_role ON profiles(role);

-- trainings
CREATE INDEX idx_trainings_client_id ON trainings(client_id);
CREATE INDEX idx_trainings_trainer_id ON trainings(trainer_id);
CREATE INDEX idx_trainings_scheduled_date ON trainings(scheduled_date);

-- test_results
CREATE INDEX idx_test_results_client_id ON test_results(client_id);
CREATE INDEX idx_test_results_physical_test_id ON test_results(physical_test_id);

-- trainer_invitations
CREATE INDEX idx_invitations_trainer_id ON trainer_invitations(trainer_id);
CREATE INDEX idx_invitations_code ON trainer_invitations(invitation_code);
CREATE INDEX idx_invitations_email ON trainer_invitations(client_email);
```

---

## Políticas RLS vigentes

Las políticas activas siguen el patrón sin recursión (ver `fix-rls-todas-las-tablas-sin-recursion.sql`):

- `profiles`: SELECT por `auth.uid() = id OR trainer_id = auth.uid()`
- `trainings`: SELECT/INSERT/UPDATE/DELETE según `client_id` o `trainer_id`
- `test_results`: solo el propio cliente o su entrenador
- `training_templates`: trainers gestionan sus plantillas; todos pueden leer las públicas
- `trainer_invitations`: trainers gestionan las suyas; clientes leen las dirigidas a su email
- `trainer_groups` / `group_memberships`: trainers administran, clientes leen los suyos

---

## Historial de cambios

| Fecha | Cambio |
|-------|--------|
| 2026-02-05 | Setup inicial — tablas base, RLS, 10 oposiciones seed |
| 2026-02-06 | `profiles.gender`, fix recursión RLS, trainer_id |
| 2026-02-10 | Tabla `trainer_invitations` |
| 2026-02-15 | Simplificación RLS profiles SELECT |
| 2026-02-16 | Tablas `training_templates` / `template_exercises`; fix RLS group_memberships |
| 2026-02-17 | `TRAINER_ASSIGNED` training type; eliminado `target_value` |
| 2026-02-18 | Campos `difficulty`, `category`, `estimated_duration` en trainings |
| 2026-02-20 | Desacoplar ejercicios de physical_tests; fix RLS completar entrenamientos |
