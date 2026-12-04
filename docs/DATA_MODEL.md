# Modelo de datos

La persistencia está en **Supabase Postgres**. El cliente accede con el SDK Kotlin (Postgrest) usando la `anon key`; la autorización real la impone **Row Level Security (RLS)**.

## Relaciones principales

```
auth.users 1─1 profiles
profiles (TRAINER) 1─N trainer_groups
profiles (TRAINER) 1─N trainer_invitations
profiles (CLIENT)  N─1 profiles (trainer_id)
profiles (CLIENT)  N─1 opposition_types (opposition_id)

profiles (TRAINER) 1─N weekly_reviews (trainer_id)
profiles (CLIENT)  1─N weekly_reviews (client_id)

trainer_groups 1─N group_memberships N─1 profiles (client_id)
trainer_groups 1─N trainings (group_id)
profiles (TRAINER) 1─N trainings (trainer_id)
profiles (CLIENT)  1─N trainings (client_id)

trainings 1─N training_exercises
trainings 1─N test_results
trainings 1─N comments (ancla sesion)
test_results 1─N comments (ancla marca)
trainings 1─N attachments
trainings N─1 training_templates (template_id)

opposition_types 1─N physical_tests
opposition_types 1─N opposition_calls
physical_tests 1─N test_results
opposition_calls 1─N opposition_call_scores
physical_tests    1─N opposition_call_scores
opposition_calls 1─N call_checklist_items
call_checklist_items 1─N client_checklist_progress
profiles (CLIENT) 1─N client_checklist_progress (client_id)
physical_tests 1─N training_exercises (solo TEST_SIMULATION)

profiles (CLIENT)  1─N test_goals
physical_tests     1─N test_goals

training_templates 1─N template_exercises
profiles 1─N notifications
profiles 1─N push_tokens
profiles (TRAINER) 1─N opposition_calls (created_by)
profiles (TRAINER) 1─N messages (trainer_id)
profiles (CLIENT)  1─N messages (client_id)

profiles (CLIENT)  1─N adjustment_requests (client_id)
profiles (TRAINER) 1─N adjustment_requests (trainer_id)
trainings          1─N adjustment_requests (training_id, nullable)

profiles (TRAINER) 1─N pinned_messages (trainer_id)
profiles (CLIENT)  1─N pinned_messages (client_id, nullable)
trainer_groups     1─N pinned_messages (group_id, nullable)

trainer_groups     1─N group_challenges
profiles (TRAINER) 1─N group_challenges (created_by)
group_challenges   1─N group_challenge_progress
profiles (CLIENT)  1─N group_challenge_progress (client_id)

profiles (CLIENT)  1─N training_plans (client_id)
profiles (TRAINER) 1─N training_plans (trainer_id)
training_plans     1─N plan_weeks
plan_weeks         1─N plan_week_templates
training_templates 1─N plan_week_templates (template_id, nullable)

profiles (CLIENT)  1─N simulation_reports (client_id)
profiles (TRAINER) 1─N simulation_reports (trainer_id)
opposition_calls   1─N simulation_reports (call_id, nullable)
simulation_reports 1─N simulation_priorities
physical_tests     1─N simulation_priorities
trainings          1─N simulation_priorities (converted_training_id, nullable)
```

## Tablas

### `profiles`

Perfil público y de negocio del usuario. `id` coincide con `auth.users.id`.

| Grupo | Columnas |
|---|---|
| Identidad | `id`, `email`, `name`, `role` (`TRAINER`/`CLIENT`) |
| Suscripción | `subscription_type` (`FREE`/`TRAINER_BASIC`/`TRAINER_PRO`), `subscription_expires_at` |
| Relaciones | `opposition_id`, `trainer_id` (self-FK) |
| Datos físicos | `gender` (`MALE`/`FEMALE`), `age`, `weight`, `height` |
| Convocatoria | `exam_date` (`date`, nullable) — fecha del examen/cuenta atrás (F-01) |
| Perfil | `profile_image_url`, `phone_number`, `location`, `description` (entrenador), `additional_info`, `social_links` (JSONB array) |
| Auditoría | `created_at`, `updated_at` |

El consentimiento legal del registro (`terms_accepted_at` y `privacy_accepted_at`) se guarda en `auth.users.user_metadata`, no en `profiles`, y se incluye en la exportación de datos.

### `opposition_types`

Catálogo de oposiciones: `id`, `name` (único), `description`, `category`, `image_url`, `requirements`, `active`, timestamps. Categorías: `POLICE`, `FIREFIGHTERS`, `CIVIL_GUARD`, `MILITARY`, `PRISON_OFFICER`, `LOCAL_POLICE`, `OTHER`.

### `opposition_calls`

Calendario de convocatorias de una oposición (F-05). Cada fila la crea un
entrenador y cualquier usuario autenticado puede leerla.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `gen_random_uuid()`. |
| `opposition_id` | `uuid` | FK a `opposition_types(id)`, `on delete cascade`. |
| `title` | `text` | Título visible (p. ej. "Convocatoria 2027"). Check `char_length` 1..120. |
| `call_date` | `date` | Fecha de la convocatoria/examen. |
| `registration_start` | `date` | Inicio del plazo de inscripción; nullable. |
| `registration_end` | `date` | Fin del plazo; nullable. Check `registration_end >= registration_start` si ambos no son null. |
| `source_url` | `text` | Enlace a la fuente oficial (BOE, boletín autonómico, web de la oposición). |
| `notes` | `text` | Notas libres. |
| `created_by` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Entrenador autor. |
| `created_at`, `updated_at` | `timestamptz` | `updated_at` lo refresca el trigger `update_opposition_calls_updated_at`. |

Índices: `(opposition_id, call_date)`, `(call_date)` y `(created_by)`.
La migración `migration-2026-12-02-add-opposition-calls.sql` crea la tabla y
**aún no está aplicada en remoto**. Las validaciones de título, fechas y URL
viven en `CreateOppositionCallUseCase`; los checks de la tabla son la última
barrera.

### `opposition_call_scores`

Baremo de una convocatoria (P-13): cortes y coeficientes por prueba, género y
banda de edad, con fuente y fecha. P-14 lo usa para la nota estimada. Cada fila
pertenece a una convocatoria y a una prueba física de la oposición de esa
convocatoria; esa pertenencia se valida en `SaveCallScoringUseCase` (la tabla no
puede comprobarla con una FK simple).

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `gen_random_uuid()`. |
| `call_id` | `uuid` | FK a `opposition_calls(id)`, `on delete cascade`. |
| `physical_test_id` | `uuid` | FK a `physical_tests(id)`. |
| `gender` | `text` | `MALE`, `FEMALE` o `ALL` (por defecto `ALL`); check `opposition_call_scores_gender_check`. |
| `age_min` | `integer` nullable | Edad mínima inclusiva. `NULL` = sin límite inferior. |
| `age_max` | `integer` nullable | Edad máxima inclusiva. `NULL` = sin límite superior. |
| `cut_value` | `numeric` | Marca de corte en la unidad base de la prueba. Check `>= 0`. |
| `coefficient` | `numeric` | Coeficiente para convertir la marca en puntos. Check `>= 0`. |
| `max_points` | `numeric` nullable | Tope de puntos. Check `> 0` cuando no es null. |
| `source` | `text` nullable | Fuente del baremo (BOE, boletín, web oficial). |
| `source_date` | `date` nullable | Fecha de la fuente. |
| `created_at`, `updated_at` | `timestamptz` | `updated_at` lo refresca el trigger `update_opposition_call_scores_updated_at`. |

Checks: `age_min <= age_max` cuando ambos están informados, género válido,
corte y coeficiente no negativos y `max_points > 0` si existe
(`opposition_call_scores_age_range_check`, `_gender_check`,
`_non_negative_check` y `_max_points_check`). Índices por `call_id` (consulta
principal del baremo) y por `physical_test_id` (FK).

**RLS:** `SELECT` para cualquier usuario autenticado (el cliente lo necesita
para la nota estimada); `INSERT`/`UPDATE`/`DELETE` solo si la convocatoria de la
fila existe con `created_by = auth.uid()`. El reemplazo se hace desde la app
borrando y volviendo a insertar en lote.

La migración `migration-2026-12-04-add-call-scoring.sql` crea la tabla y se
aplicó en remoto el 2026-12-04. El proyecto pasa a **25 tablas**.

### `call_checklist_items` y `client_checklist_progress`

Checklist de inscripción de una convocatoria (P-16): documentos, tasas y
plazos que define el entrenador creador, y el estado hecho/pendiente de cada
cliente. La migración
`migration-2026-12-04-add-call-checklist.sql` crea ambas tablas y se aplicó en
remoto el 2026-12-04. El proyecto pasa a **29 tablas**.

**`call_checklist_items`** (definición)

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `gen_random_uuid()`. |
| `call_id` | `uuid` | FK a `opposition_calls(id)`, `on delete cascade`. |
| `title` | `text` | Check `char_length(trim(title))` 1..120. |
| `description` | `text` nullable | Check de longitud máxima 500. |
| `kind` | `text` | `DOCUMENT`, `FEE`, `DEADLINE` u `OTHER`; check `call_checklist_items_kind_check`. |
| `due_date` | `date` nullable | Plazo opcional. El caso de uso no permite que supere `opposition_calls.call_date`. |
| `is_required` | `boolean` | Por defecto `true`; solo los requeridos cuentan para el recordatorio. |
| `sort_order` | `integer` | Orden 0-based; check `>= 0`. |
| `created_at`, `updated_at` | `timestamptz` | `updated_at` lo refresca el trigger `update_call_checklist_items_updated_at`. |

Índice `(call_id, sort_order)` para la consulta principal. La sincronización
es un diff por id: los items existentes se actualizan conservando su id y su
progreso, los nuevos se insertan y solo se borran los que ya no aparecen. El
progreso de un item eliminado desaparece por el cascade.

**`client_checklist_progress`** (estado por cliente)

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `gen_random_uuid()`. |
| `client_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Cliente propietario. |
| `item_id` | `uuid` | FK a `call_checklist_items(id)`, `on delete cascade`. |
| `done` | `boolean` | Por defecto `false`. |
| `done_at` | `timestamptz` nullable | Momento del marcado; `null` al desmarcar. |
| `updated_at` | `timestamptz` | Trigger `update_client_checklist_progress_updated_at`. |

Clave única `(client_id, item_id)`: el toggle es un upsert y no duplica filas.
Índice adicional por `item_id`.

**RLS:**
- **Items SELECT**: cualquier usuario autenticado. **INSERT/UPDATE/DELETE**: solo
  el entrenador creador de la convocatoria (`created_by = auth.uid()`).
- **Progreso SELECT/INSERT/UPDATE**: el cliente propietario o su entrenador
  personal o de grupo (`is_trainer_of_client` / `is_trainer_of_group_client`).
  El caso de uso limita el toggle al cliente; no hay política de DELETE.

### `physical_tests`

Pruebas físicas de una oposición. `measurement_unit`: `TIME`, `REPETITIONS`, `DISTANCE`, `POINTS`, `CENTIMETERS`. `passing_criteria` es JSONB:

```json
{
  "male":   { "min": null, "max": 220.0, "target": null },
  "female": { "min": null, "max": 260.0, "target": null }
}
```

La app mapea `male`/`female` a `PassingCriteria` y puede contener `ageRanges` para tramos de edad. `is_eliminatory` marca pruebas eliminatorias. Restricción única `(opposition_type_id, name)`, lo que hace idempotente el seed.

### `trainer_groups` y `group_memberships`

- Grupo: `trainer_id`, `name`, `description`, `invitation_code` (único, 6 caracteres), `max_members`, `opposition_type_id`, `is_active`.
- Membresía: `group_id`, `client_id`, `opposition_type_id`, `role` (`MEMBER`/`CO_TRAINER`), `status` (`ACTIVE`/`INACTIVE`/`REMOVED`), `joined_at`, `left_at`. Única por `(group_id, client_id)`.
- Unirse por código usa la RPC `join_group_by_code(text)` (SECURITY DEFINER): busca el grupo activo por código, valida aforo y duplicados y crea o reactiva la membresía del usuario autenticado. No se expone `trainer_groups` a no miembros.

### `trainings`

Entidad central. `training_type`: `FREE`, `TEST_SIMULATION`, `TRAINER_ASSIGNED`, `NOTE`. `status`: `SCHEDULED`, `IN_PROGRESS`, `COMPLETED`, `MISSED`, `CANCELLED`.

Columnas relevantes: `client_id`, `trainer_id`, `group_id`, `title`, `description`, `scheduled_date`, `started_at` (inicio real de la sesión), `completed_at`, `physical_test_id` (simulación), `template_id`, `difficulty`, `category`, `estimated_duration`, `color` (notas), `rpe` (1-10) y `session_notes` (bienestar al terminar).

Check-in de 3 toques (P-04): tres `smallint` nullable, cada uno con check
`null` o 1-5 y `NULL` = no registrado (al guardar el feedback se escriben nulls
explícitos para poder limpiarlos).

| Columna | Tipo | Semántica |
|---|---|---|
| `sleep_quality` | `smallint` nullable, check `trainings_sleep_quality_range` | Sueño percibido: 1 = muy malo, 5 = muy bueno. |
| `pain_level` | `smallint` nullable, check `trainings_pain_level_range` | Dolor/molestias: 1 = sin dolor, 5 = mucho dolor. |
| `energy_level` | `smallint` nullable, check `trainings_energy_level_range` | Energía: 1 = agotado, 5 = con mucha energía. |

Las tres columnas las añade `migration-2026-12-03-add-session-checkin.sql`,
aplicada en remoto el 2026-12-03. Los valores se validan además en
`UpdateTrainingFeedbackUseCase` (mensajes "El sueño debe estar entre 1 y 5",
etc.) y se escriben desde `TrainingRepository.updateTrainingFeedback`.

`rpe` y `session_notes` las añade `migration-2026-12-02-add-training-feedback.sql` (F-09); `started_at` la añade `migration-2026-12-02-add-session-tracking.sql` (soporte de F-08). `rpe` está limitado por el check `trainings_rpe_range` (`null` o 1-10) y las notas se recortan y limitan a 500 caracteres en el caso de uso.

`simulation_group_id` la añade `migration-2026-12-02-add-simulation-group.sql`
(F-03/F-04, **pendiente de aplicar en remoto**). Es un `text` nullable generado en
el caso de uso (`Uuid.random().toString()`) que agrupa los `TEST_SIMULATION` de
un mismo **simulacro completo**: uno por cada prueba física de la oposición,
creados juntos y con la misma `scheduled_date`. **No existe tabla de grupos**:
la agrupación se resuelve filtrando entrenamientos por `simulation_group_id`.
Cuenta con el índice parcial `idx_trainings_simulation_group`
(`where simulation_group_id is not null`) y no necesita políticas RLS propias,
porque las de `trainings` ya cubren la fila completa. Un simulacro puede quedar
parcial si falla la creación de alguna de sus pruebas (no hay transacción ni
rollback desde el cliente).

Reglas de integridad:
- `TEST_SIMULATION` requiere `physical_test_id`.
- `TRAINER_ASSIGNED` requiere `trainer_id`.
- `NOTE` no requiere claves especiales.
- `FREE` no debe tener `physical_test_id` ni `trainer_id` (se valida también en el caso de uso).

P-12 usa `group_id` para agrupar los entrenamientos asignados desde un grupo:
la asignación conserva el grupo de cada miembro y el duplicado de semana lee
por `group_id` + rango de fechas. No hay tabla ni migración nueva.

### `training_exercises`

Ejercicios de un entrenamiento. `exercise_name` es texto libre; `physical_test_id` es nullable y solo se usa en simulaciones. También `target_value`, `sets`, `repetitions`, `duration_seconds`, `distance_meters`, `notes`, `order_index`.

Modo sesión (F-08): `is_completed` (booleano, por defecto `false`) y `completed_at` marcan los checks de cada ejercicio. Se añaden con `migration-2026-12-02-add-session-tracking.sql`.

### `test_results`

Resultado de una prueba: `client_id`, `physical_test_id`, `training_id` (nullable), `value`, `passed`, `recorded_date`, `notes`. El valor siempre se guarda en la unidad base (segundos para `TIME`, repeticiones, metros, puntos o centímetros).

### `test_goals`

Objetivo personal de un cliente para una prueba física (F-02). Una sola marca
por par `(client_id, physical_test_id)`; las variantes "mínima" y "soñada" no
están modeladas.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `gen_random_uuid()`. |
| `client_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. |
| `physical_test_id` | `uuid` | FK a `physical_tests(id)`, `on delete cascade`. |
| `target_value` | `double precision` | `check (target_value > 0)`. Unidad base de la prueba. |
| `created_at`, `updated_at` | `timestamptz` | `updated_at` también lo refresca el trigger `update_test_goals_updated_at`. |

Restricción única `(client_id, physical_test_id)` y índice por
`physical_test_id`.

### `comments` y `attachments`

Un comentario (P-06) se ancla **exactamente a una** sesión o a una marca. El
cliente y su entrenador pueden comentar; el autor solo edita y borra lo suyo.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK. |
| `training_id` | `uuid` nullable | FK a `trainings(id)`, `on delete cascade`. Ancla de sesión. |
| `test_result_id` | `uuid` nullable | FK a `test_results(id)`, `on delete cascade`. Ancla de marca. |
| `author_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Autor del comentario. |
| `content` | `text` | Texto visible. La app valida 1..1000 caracteres. |
| `is_private` | `boolean` | Reservado; hoy la app no lo usa. |
| `created_at`, `updated_at` | `timestamptz` | `updated_at` lo refresca el trigger. |

Restricción `comments_exactly_one_anchor`:
`num_nonnulls(training_id, test_result_id) = 1`. Índices por
`training_id`, `author_id`, `created_at` y
`(test_result_id, created_at desc)`.

RLS de `comments`:
- **SELECT**: el ancla debe ser visible. Sesión visible si el usuario es el
  cliente dueño, el entrenador asignado, el entrenador personal del cliente o
  el entrenador de alguno de sus grupos. Marca visible si el usuario es el
  cliente dueño, su entrenador personal o el entrenador de alguno de sus
  grupos. Se resuelve con las funciones `SECURITY DEFINER`
  `is_training_visible(uuid)` e `is_test_result_visible(uuid)`, que
  reutilizan `is_trainer_of_client`, `is_trainer_of_group_client` e
  `is_trainer_of_training_client`.
- **INSERT**: `author_id = auth.uid()` y el ancla visible para el autor. El
  cliente puede comentar su propia sesión o marca; el entrenador puede
  comentar a sus clientes.
- **UPDATE/DELETE**: solo el autor (`author_id = auth.uid()`).

#### Adjuntos de sesión (P-17)

Un adjunto se ancla hoy solo a una sesión (`training_id` obligatorio). El
bucket `training-attachments` es privado; la app nunca guarda URLs públicas.
La ruta del objeto es `{trainingId}/{uuid}.{ext}` y se persiste en
`storage_path`.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK. |
| `training_id` | `uuid` | FK a `trainings(id)`, `on delete cascade`. Ancla de sesión. |
| `test_result_id` | `uuid` nullable | FK a `test_results(id)`, `on delete cascade`. Reservada para media anclada a una marca. |
| `uploaded_by` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Autor de la subida. |
| `file_name` | `text` | Nombre original visible (p. ej. `nota de voz.m4a`). |
| `file_url` | `text` | Ruta de Storage en filas nuevas; URL antigua en filas heredadas. |
| `storage_path` | `text` nullable | Ruta privada `{trainingId}/{uuid}.{ext}`. Fuente de la URL firmada. |
| `file_type` | `text` nullable | `IMAGE`, `VIDEO`, `AUDIO`, `PDF` u `OTHER` (check). |
| `file_size` | `bigint` | Bytes. La app limita a 25 MB. |
| `mime_type` | `text` | `audio/*`, `video/*`, `image/*` o `application/pdf`. |
| `duration_seconds` | `integer` nullable | 1..60 para audio/vídeo; null si se desconoce (check). |
| `created_at` | `timestamptz` | Fecha de subida. |

RLS de `attachments`:
- **SELECT**: cliente o entrenador del training, resuelto con la función
  `SECURITY DEFINER` `can_access_training_media(training_id)` (delega en
  `is_training_visible`).
- **INSERT**: `uploaded_by = auth.uid()` y acceso al training.
- **DELETE**: el uploader o el entrenador del training
  (`is_training_trainer(training_id)`).

La capa de datos pide a Storage una **URL firmada de 1 hora**
(`createSignedUrls`) al leer los adjuntos y la devuelve en
`Attachment.fileUrl`. El borrado elimina primero la fila y después el objeto
(best-effort).

### `notifications`

`user_id`, `type`, `title`, `message`, `related_entity_id`, `read` (booleano), `read_at`, `created_at`. Tipos: `TRAINING_ASSIGNED`, `TRAINING_UPDATED`, `TRAINING_COMPLETED`, `TRAINING_REMINDER`, `COMMENT_ADDED`, `GROUP_INVITATION`, `PROGRESS_MILESTONE`, `SUBSCRIPTION_EXPIRING`, `TEST_RESULT_ADDED`, `ADJUSTMENT_REQUESTED`, `ADJUSTMENT_RESOLVED`, `CHECKLIST_REMINDER`, `CHALLENGE_COMPLETED`, `GENERAL`.

La app filtra las de los últimos 30 días. El setup base actual usa `read`; la migración `migration-2026-12-02-fix-notifications-read-column.sql` normaliza bases antiguas que aún tengan `is_read`.

### `messages`

Chat directo entrenador-cliente (F-16). Cada fila es un mensaje de una
conversación identificada por el par `(trainer_id, client_id)`.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `gen_random_uuid()`. |
| `trainer_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Entrenador de la conversación. |
| `client_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Cliente de la conversación. |
| `sender_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Autor; debe ser `trainer_id` o `client_id`. |
| `content` | `text` | Check `char_length(content) between 1 and 2000` (`messages_content_length_check`). |
| `created_at` | `timestamptz` | `now()` por defecto. Orden del hilo. |
| `read_at` | `timestamptz` | `null` = no leído. Lo escribe el destinatario. |

Índices: `(trainer_id, client_id, created_at desc)` para el hilo,
`(client_id, read_at)` y `(trainer_id, read_at)` parciales (`where read_at is
null`) para los no leídos, y `sender_id` para la FK. La migración
`migration-2026-12-02-add-messages.sql` crea la tabla; **aún no está aplicada en
remoto**.

La app recorta el contenido y valida el máximo de 2000 caracteres en
`SendChatMessageUseCase`; el check de la tabla es la última barrera. El
destinatario marca `read_at` con un `update` filtrado por par, `sender_id !=
reader` y `read_at is null`; un trigger (`messages_only_read_at_update`) impide
que ese `update` cambie cualquier otra columna.

### `weekly_reviews`

Estado de revisión semanal del entrenador sobre un cliente (P-05). Una fila por
cliente y **semana ISO** (lunes como inicio, fecha local Europe/Madrid).

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `extensions.uuid_generate_v4()`. |
| `client_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Cliente revisado. |
| `trainer_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Entrenador autor. |
| `week_start` | `date` | Lunes de la semana revisada. |
| `reviewed_at` | `timestamptz` | Momento del marcado; se refresca en cada upsert. |
| `notes` | `text` | Notas opcionales del entrenador. |
| `created_at`, `updated_at` | `timestamptz` | `updated_at` lo refresca el trigger `update_weekly_reviews_updated_at`. |

Clave única `(client_id, week_start)`: `markReviewed` hace upsert y marcar dos
veces la misma semana actualiza `reviewed_at`/`notes` en vez de duplicar. El
índice único cubre las consultas por cliente y semana; hay además un índice
`(trainer_id, week_start)`. La migración
`migration-2026-12-03-add-weekly-reviews.sql` crea la tabla y se aplicó en
remoto el 2026-12-03.

**RLS:** `select` si `client_id = auth.uid()` o `trainer_id = auth.uid()`;
`insert`/`update` solo si `trainer_id = auth.uid()` y el entrenador es el
entrenador personal del cliente (`is_trainer_of_client`, equivalente a
`profiles.trainer_id = auth.uid()`) o entrenador de alguno de sus grupos
(`is_trainer_of_group_client`); `delete` solo si `trainer_id = auth.uid()`.

### `adjustment_requests`

Solicitud de ajuste del cliente a su entrenador (P-07). El cliente la crea con
un motivo; el entrenador la ve en una cola, la resuelve o la descarta, y el
cliente consulta el estado.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `extensions.uuid_generate_v4()`. |
| `client_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Cliente autor. |
| `trainer_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Entrenador destinatario. |
| `training_id` | `uuid` nullable | FK a `trainings(id)`, `on delete set null`. Sesión concreta si aplica. |
| `reason` | `text` | `CANT_TODAY`, `PAIN`, `TOO_HARD`, `INCREASE_LOAD` o `DATE_CHANGE`. |
| `message` | `text` nullable | Detalle libre; máximo 500 caracteres (check y caso de uso). |
| `status` | `text` | `PENDING` (por defecto), `RESOLVED`, `DISMISSED` o `CANCELLED`. |
| `resolution_note` | `text` nullable | Respuesta del entrenador; máximo 500 caracteres. |
| `created_at`, `updated_at` | `timestamptz` | `updated_at` lo refresca el trigger `update_adjustment_requests_updated_at`. |
| `resolved_at` | `timestamptz` nullable | Momento en que deja de estar `PENDING`. |

Índices: `(trainer_id, status, created_at desc)` para la cola,
`(client_id, created_at desc)` para el historial y `(training_id)` para la FK.
La migración `migration-2026-12-04-add-adjustment-requests.sql` crea la tabla y
se aplicó en remoto el 2026-12-04.

**RLS:** `select` si `client_id = auth.uid()` o `trainer_id = auth.uid()`;
`insert` solo con `client_id = auth.uid()` y si `trainer_id` es su entrenador
personal o de grupo (función `is_trainer_for_client(client_id, trainer_id)`);
`update` para el entrenador destinatario (solo a `RESOLVED`/`DISMISSED`) o para
el cliente dueño de una `PENDING` (solo a `CANCELLED`). No hay política de
`delete`: las filas desaparecen con el perfil por `cascade`.

### `pinned_messages`

Mensaje fijado por un entrenador para un cliente o para uno de sus grupos
(P-08). El cliente lo ve destacado en Inicio; los miembros del grupo ven el
fijado colectivo. Solo puede haber **un fijado vigente por destino**:
reemplazarlo es actualizar la misma fila, no acumular mensajes.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `extensions.uuid_generate_v4()`. |
| `trainer_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Entrenador autor. |
| `client_id` | `uuid` nullable | FK a `profiles(id)`, `on delete cascade`. Destino directo. Excluyente con `group_id`. |
| `group_id` | `uuid` nullable | FK a `trainer_groups(id)`, `on delete cascade`. Destino colectivo. Excluyente con `client_id`. |
| `content` | `text` | Check `char_length(content) between 1 and 500` (`pinned_messages_content_length_check`). |
| `created_at`, `updated_at` | `timestamptz` | `updated_at` lo refresca el trigger `update_pinned_messages_updated_at`. |

Restricción `pinned_messages_exactly_one_target_check`:
`num_nonnulls(client_id, group_id) = 1`. Los índices únicos parciales
`uq_pinned_messages_client` (sobre `client_id where client_id is not null`) y
`uq_pinned_messages_group` (sobre `group_id where group_id is not null`)
garantizan un único fijado por destino. La migración
`migration-2026-12-04-add-pinned-messages.sql` crea la tabla y se aplicó en
remoto el 2026-12-04.

**RLS:**
- **SELECT**: el entrenador autor (`trainer_id = auth.uid()`), el cliente
  destinatario (`client_id = auth.uid()`) o un miembro **ACTIVE** del grupo
  destinatario (función `SECURITY DEFINER` `is_active_group_member(group_id)`).
- **INSERT/UPDATE**: solo `trainer_id = auth.uid()` y con un destino válido:
  un cliente suyo (personal o de alguno de sus grupos, vía
  `is_trainer_for_client(client_id, auth.uid())`) o un grupo suyo (vía
  `is_group_trainer(group_id)`).
- **DELETE**: solo `trainer_id = auth.uid()`.

La app valida contenido no vacío y máximo 500 caracteres en
`PinClientMessageUseCase` / `PinGroupMessageUseCase`; recorta el texto antes
de enviarlo y los checks de la tabla son la última barrera. El reemplazo se
resuelve en `PinnedMessageRepositoryImp` con un UPDATE por destino y, solo si
no existía fila, un INSERT; ante una carrera el índice único parcial lo impide
y se reintenta el UPDATE.

### `group_challenges`

Reto colectivo **semanal** de un grupo (P-18/P-19): un objetivo de
entrenamientos completados por los miembros dentro de una ventana de 7 días.
**No hay ranking de marcas**; solo cuenta participación. El progreso se
persiste en `group_challenge_progress` y lo actualiza el trigger
`on_training_completed_for_challenge`; el pulso no recalcula desde
`trainings`. El pulso diario lo consume el cliente y su entrenador.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `extensions.uuid_generate_v4()`. |
| `group_id` | `uuid` | FK a `trainer_groups(id)`, `on delete cascade`. Grupo del reto. |
| `title` | `text` | Título visible; check `char_length(title) between 1 and 120`. |
| `description` | `text` nullable | Descripción opcional; check `<= 500` caracteres. |
| `target_trainings` | `integer` | Objetivo de entrenamientos completados (suma del progreso); check `> 0`. |
| `start_date` | `date` | Primer día de la ventana, inclusive (Europe/Madrid). |
| `end_date` | `date` | Último día de la ventana, inclusive. Reto semanal: `end_date = start_date + 6` (7 días) para altas nuevas. El CHECK se añadió `NOT VALID` para no romper retos antiguos. |
| `created_by` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Entrenador autor. |
| `created_at`, `updated_at` | `timestamptz` | `updated_at` lo refresca el trigger `update_group_challenges_updated_at`. |

Índices: `(group_id, end_date)` para resolver el reto vigente y `(created_by)`.
La migración `migration-2026-12-04-add-group-challenges.sql` crea la tabla (el
proyecto pasa a 30 tablas).

**RLS:**
- **SELECT**: el entrenador del grupo (`is_group_trainer(group_id)`) o un
  miembro **ACTIVE** (`is_active_group_member(group_id)`).
- **INSERT**: solo `created_by = auth.uid()` y `is_group_trainer(group_id)`.
- **UPDATE/DELETE**: solo `is_group_trainer(group_id)`; la autorización real
  queda en `trainer_groups.trainer_id = auth.uid()`.

#### `group_challenge_progress`

Progreso persistido del reto (P-19). Una fila por reto y cliente; la crea y
actualiza el trigger al completar una training. **No se escribe desde el
cliente.**

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `extensions.uuid_generate_v4()`. |
| `challenge_id` | `uuid` | FK a `group_challenges(id)`, `on delete cascade`. |
| `client_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. |
| `completed_trainings` | `integer` | Entrenamientos COMPLETED del cliente en la ventana; `not null default 0`, check `>= 0`. |
| `updated_at` | `timestamptz` | Lo refresca `update_group_challenge_progress_updated_at`. |

Restricción única `(challenge_id, client_id)`, índice `(challenge_id)` e
índice `(client_id)`.

**RLS:**
- **SELECT**: el entrenador del grupo o un miembro **ACTIVE**, vía
  `can_view_group_challenge_progress(challenge_id)` (`SECURITY DEFINER`).
- **INSERT/UPDATE/DELETE**: sin políticas ni grants para `authenticated`; solo
  el trigger `SECURITY DEFINER` y `service_role`.

**Trigger `on_training_completed_for_challenge`:** `AFTER UPDATE OF status,
completed_at ON trainings`. Solo actúa cuando `NEW.status = 'COMPLETED'` y
`OLD.status <> 'COMPLETED'` (evita dobles conteos si la misma training se
actualiza dos veces), `NEW.group_id` no es null y el tipo no es `NOTE`.
Calcula la fecha local Europe/Madrid de `completed_at`, bloquea el reto
vigente (`FOR UPDATE`), hace upsert `+1` del progreso del cliente y, cuando
la **suma total** del reto cruza exactamente `target_trainings`, inserta una
notificación `CHALLENGE_COMPLETED` a los miembros ACTIVE del grupo con
`related_entity_id = group_id`. El cruce exacto y el bloqueo del reto
garantizan una sola notificación por reto; además hay un `NOT EXISTS` de
deduplicación por mensaje. El backfill de la migración reconstruye el
progreso desde trainings ya COMPLETED.

El pulso diario se calcula en **servidor** con la RPC
`get_group_pulse(p_group_id uuid)` (migración
`migration-2026-12-04-add-group-pulse-rpc.sql`), no contando en cliente: la
RLS de `group_memberships`, `profiles` y `trainings` oculta a un miembro los
datos de los demás y haría que un grupo de varios miembros pareciera de uno.

`get_group_pulse` es `SECURITY DEFINER`, usa `search_path = ''` y valida que
`auth.uid()` sea el entrenador del grupo o un miembro **ACTIVE**; en caso
contrario lanza `42501`. Devuelve solo un `jsonb` agregado:
- `member_count`: miembros ACTIVE del grupo.
- `training_today_count`: miembros distintos con algún entrenamiento no NOTE y
  no CANCELLED programado hoy en Europe/Madrid.
- `completed_today_count`: miembros distintos con algún COMPLETED cuyo
  `completed_at` cae hoy en Europe/Madrid.
- `active_challenge`: reto vigente (id, título, descripción, objetivo, fechas
  y `current_trainings` = suma de `group_challenge_progress.completed_trainings`
  del reto). El progreso se persiste al completar cada training; no se
  recalcula al abrir el pulso. Un miembro puede sumar varios entrenamientos.

La RPC no devuelve nombres ni ids de otros miembros. `GetGroupPulseUseCase`
resuelve aparte el nombre del grupo, el nombre del entrenador (best-effort) y el
mensaje fijado.

### `training_plans`, `plan_weeks` y `plan_week_templates`

Plan de entrenamiento por semanas que un entrenador prepara para un cliente
(P-09/P-10). El plan nace en `DRAFT`, se puede editar y **no se publica solo**.
El entrenador lo publica cuando quiere que el cliente lo vea: `PUBLISHED` es
la única vista visible para el cliente. P-10 no añade tablas ni columnas; usa
el estado ya modelado y las políticas existentes.

**`training_plans`** (cabecera)

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `extensions.uuid_generate_v4()`. |
| `client_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Cliente del plan. |
| `trainer_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Entrenador autor. |
| `name` | `text` | Nombre visible; check 1..120 caracteres. |
| `exam_date` | `date` | Fecha de examen que orienta el plan inverso. |
| `start_date` | `date` | Lunes de la primera semana; check `exam_date > start_date`. |
| `total_weeks` | `integer` | Duración; check 1..52 (el caso de uso limita a 4..24). |
| `status` | `text` | `DRAFT` (por defecto), `PUBLISHED` o `ARCHIVED`. |
| `created_at`, `updated_at` | `timestamptz` | `updated_at` lo refresca el trigger `update_training_plans_updated_at`. |

El índice único parcial `uq_training_plans_active_client (client_id) where
status in ('DRAFT','PUBLISHED')` garantiza **un solo plan activo por cliente**;
los `ARCHIVED` no ocupan el hueco. Índice adicional por `trainer_id`.

**`plan_weeks`** (semanas)

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `extensions.uuid_generate_v4()`. |
| `plan_id` | `uuid` | FK a `training_plans(id)`, `on delete cascade`. |
| `week_number` | `integer` | 1..52; único por plan. |
| `week_start` | `date` | Lunes de la semana ISO. |
| `block_type` | `text` | `BASE`, `BUILD`, `PEAK`, `TAPER` o `EXAM`. |
| `focus` | `text` nullable | Foco editable de la semana. |
| `notes` | `text` nullable | Notas del entrenador. |
| `created_at`, `updated_at` | `timestamptz` | `updated_at` lo refresca el trigger `update_plan_weeks_updated_at`. |

Clave única `(plan_id, week_number)` e índice `(plan_id, week_number)`.

**`plan_week_templates`** (plantillas de sesión)

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `extensions.uuid_generate_v4()`. |
| `plan_week_id` | `uuid` | FK a `plan_weeks(id)`, `on delete cascade`. |
| `template_id` | `uuid` nullable | FK a `training_templates(id)`, `on delete set null`. Si la plantilla se borra, la fila conserva el orden. |
| `sort_order` | `integer` | Orden de sesión; check `>= 0` y único por semana. |
| `created_at` | `timestamptz` | `now()` por defecto. |

Clave única `(plan_week_id, sort_order)` e índices por semana y por
`template_id`.

La migración `migration-2026-12-04-add-training-plans.sql` crea las tres
tablas y se aplicó en remoto el 2026-12-04. El proyecto pasa a **24 tablas**.

**RLS:**
- **`training_plans` SELECT**: el entrenador autor (`trainer_id =
  auth.uid()`) o el cliente cuando `client_id = auth.uid()` **y** el plan está
  `PUBLISHED` (prepara P-10; un borrador no se filtra al cliente).
- **`training_plans` INSERT/UPDATE**: solo `trainer_id = auth.uid()` y un
  cliente suyo, validado con `is_trainer_for_client(client_id, auth.uid())`
  (entrenador personal o de grupo). **DELETE**: solo el entrenador autor; el
  repositorio, además, solo borra `DRAFT`.
- **`plan_weeks` y `plan_week_templates`**: la visibilidad y la escritura se
  resuelven a través del plan con las funciones `SECURITY DEFINER`
  `is_training_plan_trainer`, `is_training_plan_published_for_client`,
  `is_plan_week_trainer` e `is_plan_week_published_for_client`. El
  entrenador autor lee y escribe; el cliente solo lee semanas y plantillas de
  un plan `PUBLISHED`.

**Publicación (P-10):** el entrenador autor mueve el plan entre `DRAFT` y
`PUBLISHED`; despublicar vuelve a `DRAFT` para editar. El update filtra por
el estado de origen, así que publicar solo acepta `DRAFT` y despublicar solo
`PUBLISHED`; cualquier otro estado devuelve error sin tocar la fila. El
trigger `update_training_plans_updated_at` refresca `updated_at` en cada
transición. El cliente lee su plan `PUBLISHED` con semanas y plantillas; un
`DRAFT` no se filtra ni siquiera por PostgREST. La capa de datos resuelve
`trainerName` contra `profiles` al leer el plan (no es una columna de
`training_plans`), con una sola consulta y `null` si el nombre no está
disponible. No hay migración nueva para P-10.

### `simulation_reports` y `simulation_priorities`

Informe post-simulacro que firma el entrenador (P-15). Un informe resume un
simulacro completo (`simulation_group_id`) y guarda hasta dos prioridades para
las próximas dos semanas; el entrenador las firma y puede convertirlas en
entrenamientos con un toque. La migración
`migration-2026-12-04-add-simulation-reports.sql` crea ambas tablas y se aplicó
en remoto el 2026-12-04. El proyecto pasa a **27 tablas**.

**`simulation_reports`** (cabecera)

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `gen_random_uuid()`. |
| `simulation_group_id` | `text` | Identificador del simulacro (`trainings.simulation_group_id`); check no vacío. |
| `client_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Cliente del simulacro. |
| `trainer_id` | `uuid` | FK a `profiles(id)`, `on delete cascade`. Entrenador autor. |
| `call_id` | `uuid` nullable | FK a `opposition_calls(id)`, `on delete set null`. Convocatoria cuyo baremo se usó. |
| `status` | `text` | `DRAFT` (por defecto) o `SIGNED`; check de estado. |
| `created_at` | `timestamptz` | `now()` por defecto. |
| `signed_at` | `timestamptz` nullable | Momento de la firma. |
| `signed_by` | `uuid` nullable | FK a `profiles(id)`, `on delete set null`. Entrenador que firmó. |

El índice único `simulation_reports_group_key (simulation_group_id)` garantiza
**un solo informe por simulacro**: generar dos veces devuelve el existente y no
duplica prioridades. Índices adicionales por `client_id`, `trainer_id` y
`call_id`.

**`simulation_priorities`** (prioridades)

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `gen_random_uuid()`. |
| `report_id` | `uuid` | FK a `simulation_reports(id)`, `on delete cascade`. |
| `physical_test_id` | `uuid` | FK a `physical_tests(id)`. Prueba a mejorar. |
| `title` | `text` | Texto visible («Mejorar …»). |
| `reason` | `text` | Motivo con la distancia/puntos reales del simulacro. |
| `suggested_action` | `text` | Acción concreta («Trabajo específico de …»). |
| `target_value` | `numeric` nullable | Objetivo real (normalmente el corte); null si no hay baremo. |
| `sort_order` | `integer` | Orden dentro del informe; check `>= 0` y único por informe. |
| `converted_training_id` | `uuid` nullable | FK a `trainings(id)`, `on delete set null`. Entrenamiento creado al convertir la prioridad. |
| `created_at` | `timestamptz` | `now()` por defecto. |

Clave única `(report_id, sort_order)` e índices por `physical_test_id` y
`converted_training_id`.

**RLS:**
- **`simulation_reports` SELECT**: el entrenador autor (`trainer_id =
  auth.uid()`), el entrenador personal o de grupo del cliente
  (`is_trainer_of_client` / `is_trainer_of_group_client`) y el propio cliente
  **solo si** el informe está `SIGNED`.
- **INSERT/UPDATE/DELETE**: solo el entrenador del cliente (personal o de
  grupo). El INSERT exige además `trainer_id = auth.uid()`; un borrador nunca
  se filtra al cliente.
- **`simulation_priorities`**: las funciones `SECURITY DEFINER`
  `is_simulation_report_trainer(report_id)` e
  `is_simulation_report_client(report_id)` heredan la autorización del
  informe. El entrenador lee y escribe; el cliente solo lee prioridades de un
  informe `SIGNED`.

### `push_tokens`

Tokens de notificaciones push por usuario y dispositivo. Se guardan fuera de
`profiles` para que un entrenador no pueda leer el token de sus clientes.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `uuid` | PK, `gen_random_uuid()`. |
| `user_id` | `uuid` | FK a `auth.users(id)`, `on delete cascade`. |
| `token` | `text` | Token FCM (Android) o APNs (iOS). |
| `platform` | `text` | `android` o `ios`. |
| `created_at`, `updated_at` | `timestamptz` | `updated_at` lo refresca el trigger `update_push_tokens_updated_at`. |

Clave única `(user_id, token)` para hacer upsert sin duplicados y permitir
varios dispositivos por usuario. La migración
`migration-2026-12-03-add-push-tokens.sql` crea la tabla y se aplicó en remoto
el 2026-12-03.

### `trainer_invitations`

Invitación de entrenador a cliente: `trainer_id`, `client_email` (nullable), `invitation_code` (único, 8 caracteres), `status` (`PENDING`/`ACCEPTED`/`EXPIRED`/`CANCELLED`), `message`, `expires_at`, `accepted_at`, `client_id`. Caduca a los 7 días y es de un solo uso.

### `training_templates` y `template_exercises`

- Plantilla: `trainer_id`, `name`, `description`, `category` (`CARDIO`, `STRENGTH`, `FLEXIBILITY`, `TEST_SIMULATION`, `MIXED`), `difficulty` (`BEGINNER`, `INTERMEDIATE`, `ADVANCED`), `estimated_duration`, `tags` (array), timestamps.
- Ejercicio: `template_id`, `exercise_name`, `sets`, `repetitions`, `rest_time`, `notes`, `order_index`. Ya no tiene `target_value` (se define en la instancia del entrenamiento).

## RLS (resumen)

La autorización se basa en `auth.uid()`:

- `profiles`: cada usuario ve su perfil; los perfiles de entrenador son visibles para autenticados; el entrenador personal (`trainer_id`) y, desde P-15, el entrenador de grupo (`is_trainer_of_group_client`) ven a sus clientes.
- `trainings`: visibles/modificables si eres el cliente o el entrenador. La migración de 2026-02-25 permite al entrenador personal ver los entrenamientos libres/simulaciones de sus clientes; P-15 añade al entrenador de grupo al `SELECT`.
- `test_results`: el cliente ve los suyos; el entrenador personal (`profiles.trainer_id`) o de grupo ve los de sus clientes. La migración de 2026-02-06 permite al entrenador insertar/actualizar resultados; la de 2026-12-03 alinea el SELECT con esa visibilidad.
- `trainer_groups` / `group_memberships`: el entrenador administra sus grupos; el cliente ve los grupos a los que pertenece.
- `training_templates` / `template_exercises`: el entrenador gestiona sus plantillas.
- `test_goals`: el cliente propietario gestiona sus objetivos; el entrenador del cliente (`profiles.trainer_id`) puede leerlos.
- `notifications`: solo el propietario; el entrenador puede insertar para sus clientes y el cliente para su entrenador personal o de grupo (`is_my_trainer`).
- `push_tokens`: solo el propietario puede leer, insertar, actualizar y borrar sus tokens; la Edge Function de push usa `service_role`. Los entrenadores no tienen acceso.
- `messages`: `select` para los dos participantes (`trainer_id = auth.uid() or client_id = auth.uid()`); `insert` solo con `sender_id = auth.uid()` y un par entrenador-cliente real (relación viva en `profiles`); `update` solo para el destinatario (`sender_id != auth.uid()`) y únicamente sobre `read_at`; sin política de `delete`.
- `opposition_types` / `physical_tests`: lectura para autenticados.
- `opposition_calls`: lectura para autenticados; alta solo de entrenadores y con `created_by = auth.uid()`; modificación y borrado solo del entrenador creador.
- `opposition_call_scores`: lectura para autenticados; escritura solo del entrenador creador de la convocatoria (`created_by = auth.uid()`).
- `call_checklist_items`: lectura para autenticados; escritura solo del entrenador creador de la convocatoria. `client_checklist_progress`: lo lee y actualiza el cliente propietario o su entrenador personal o de grupo; el toggle de la app queda reservado al cliente.
- `weekly_reviews`: el cliente lee sus revisiones y el entrenador las que ha marcado; solo el entrenador del cliente (directo o de grupo) puede marcar, actualizar y borrar.
- `adjustment_requests`: el cliente crea y cancela lo suyo; el entrenador destinatario lee la cola y resuelve o descarta. La relación cliente-entrenador se valida con `is_trainer_for_client` (personal o de grupo).
- `training_plans`: el entrenador autor lee y escribe su plan; el cliente solo lee el plan `PUBLISHED` (P-10). `plan_weeks` y `plan_week_templates` heredan la autorización del plan con funciones `SECURITY DEFINER`; el cliente no puede escribir en un plan ni siquiera publicado. Un cliente tiene como máximo un plan activo (`DRAFT`/`PUBLISHED`).
- `simulation_reports` / `simulation_priorities`: el entrenador del cliente (personal o de grupo) lee y escribe; el cliente solo lee el informe y sus prioridades cuando el informe está `SIGNED`. Las prioridades se autorizan a través del informe con funciones `SECURITY DEFINER`. La migración alinea además `profiles_select` y `trainings_select` para que el entrenador de grupo pueda resolver el perfil y el simulacro del cliente.
- `group_challenges`: el entrenador del grupo y sus miembros activos leen; solo el entrenador del grupo crea, actualiza y borra. El pulso no expone marcas ni ranking, solo participación agregada.

Las políticas evolucionaron con migraciones; la fuente de verdad son los archivos de `docs/sql/`, no este resumen. La migración `migration-2026-12-02-security-hardening.sql` consolida las políticas duplicadas por tabla/acción y usa `(select auth.uid())` como InitPlan para evitar reevaluaciones por fila.

## Storage

| Bucket | Acceso | Contenido |
|---|---|---|
| `profile-images` | Lectura pública; escritura solo del propietario | Foto `<userId>.jpg`, máximo 5 MB |
| `legal` | Lectura pública | Páginas estáticas de privacidad y términos, servidas por la Edge Function `legal` |
| `training-attachments` | Privado; SELECT/INSERT/DELETE solo del cliente o entrenador del training | Audio, vídeo, imagen y PDF; 25 MB; ruta `{trainingId}/{uuid}.{ext}`; acceso con URL firmada de 1 h |

Políticas de `storage.objects` para `training-attachments`: se autorizan con
`can_access_training_media_path(name)`, que extrae el `trainingId` de la
primera carpeta de la ruta y tolera rutas malformadas.

## Migraciones y seeds

- Setup base: `docs/sql/00-setup-completo-unificado.sql`.
- Migraciones incrementales: `docs/sql/migration-*.sql`.
- Seed de pruebas físicas: `docs/sql/seed-2026-03-01-pruebas-fisicas-oposiciones.sql`.
- Dataset de demostración: `docs/sql/seed-2026-12-02-dataset-pruebas-completas.sql` (requiere los perfiles de Javier Madrid y Daniel Madrid; idempotente).
- Índices compuestos de rendimiento y política única de `test_goals`: `docs/sql/migration-2026-12-03-performance-indexes.sql` (aplicada en remoto el 2026-12-03).
- Check-in de 3 toques en `trainings`: `docs/sql/migration-2026-12-03-add-session-checkin.sql` (aplicada en remoto el 2026-12-03).
- Revisión semanal: `docs/sql/migration-2026-12-03-add-weekly-reviews.sql` (aplicada en remoto el 2026-12-03).
- Solicitudes de ajuste: `docs/sql/migration-2026-12-04-add-adjustment-requests.sql` (aplicada en remoto el 2026-12-04; también amplía los tipos de `notifications` y su política de INSERT).
- Plan de entrenamiento por semanas: `docs/sql/migration-2026-12-04-add-training-plans.sql` (aplicada en remoto el 2026-12-04; crea `training_plans`, `plan_weeks` y `plan_week_templates`).
- Baremo de convocatoria: `docs/sql/migration-2026-12-04-add-call-scoring.sql` (aplicada en remoto el 2026-12-04; crea `opposition_call_scores`, P-13).
- Informe post-simulacro: `docs/sql/migration-2026-12-04-add-simulation-reports.sql` (aplicada en remoto el 2026-12-04; crea `simulation_reports` y `simulation_priorities`, P-15).
- Checklist de inscripción: `docs/sql/migration-2026-12-04-add-call-checklist.sql` (aplicada en remoto el 2026-12-04; crea `call_checklist_items` y `client_checklist_progress` y añade `CHECKLIST_REMINDER` a `notifications`, P-16).
- Retos colectivos de grupo: `docs/sql/migration-2026-12-04-add-group-challenges.sql` (crea `group_challenges`, P-18).
- Agregados del pulso de grupo: `docs/sql/migration-2026-12-04-add-group-pulse-rpc.sql` (RPC `get_group_pulse`, P-18).
- Progreso persistente de retos: `docs/sql/migration-2026-12-04-add-challenge-progress.sql` (aplicada en remoto el 2026-12-04; crea `group_challenge_progress`, trigger de trainings, backfill, RPC actualizada y `CHALLENGE_COMPLETED`, P-19; el proyecto pasa a 31 tablas).
- Orden completo y utilidades: `docs/sql/README.md`.

## Deuda y avisos

- Push Android conectado y probado: `push_tokens` + Edge Function `send-push-notification` + Database Webhook. iOS sigue pendiente de APNs y de la cuenta Apple.
- El seed de pruebas físicas usa valores del rango 18-27 años; hay que revisar convocatorias y tramos de edad antes de producción.
- No hay entorno de Supabase local ni tests contra Postgres real. Los tests usan fakes.
- Las políticas RLS se probaron manualmente; no hay tests automatizados de RLS.
- La migración `migration-2026-12-04-add-session-media.sql` alinea `attachments` con el DTO (`file_type`, `test_result_id`, `duration_seconds`, `storage_path`) y crea el bucket privado `training-attachments`. La grabación in-app de audio/vídeo sigue siendo una decisión abierta: para v1 la UI usa selector de archivos.
