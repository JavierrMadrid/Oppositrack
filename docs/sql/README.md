# Base de datos y migraciones

Todos los scripts se ejecutan en **Supabase → SQL Editor** (o con `psql`). El esquema se construye con un setup base y una secuencia de migraciones incrementales.

## Estado actual

El proyecto `akdxazcgujwvmgbrlqzh` tiene aplicado el esquema completo a 2026-12-04: 31 tablas, incluidas `test_goals`, `messages`, `opposition_calls`, `weekly_reviews`, `adjustment_requests`, `pinned_messages`, `training_plans`, `plan_weeks`, `plan_week_templates`, `opposition_call_scores`, `simulation_reports`, `simulation_priorities`, `call_checklist_items`, `client_checklist_progress`, `group_challenges` y `group_challenge_progress`, con RLS activo en todas, bucket `profile-images`, trigger `on_auth_user_created`, 20 oposiciones y 92 pruebas físicas. La migración `migration-2026-12-02-add-exam-date-and-test-goals.sql` añade `profiles.exam_date` y `test_goals`, y **se aplicó en remoto el 2026-12-02**.

> `migration-2026-12-02-add-messages.sql` (chat entrenador-cliente, F-16) se aplicó en remoto el 2026-12-02 desde el SQL Editor.

> `migration-2026-12-02-add-opposition-calls.sql` (calendario de convocatorias, F-05) se aplicó en remoto el 2026-12-02 desde el SQL Editor.

> `migration-2026-12-03-performance-indexes.sql` (índices compuestos y política única de `test_goals`) se aplicó en remoto el 2026-12-03 desde el SQL Editor.

> `migration-2026-12-03-add-push-tokens.sql` (tabla `push_tokens` para FCM/APNs) se aplicó en remoto el 2026-12-03. El proyecto pasa a 18 tablas.

> `migration-2026-12-03-join-group-by-code.sql` (RPC `join_group_by_code`) se aplicó en remoto el 2026-12-03. Necesaria porque la RLS de `trainer_groups` impide resolver el código a un cliente que todavía no es miembro.

> `migration-2026-12-03-add-session-checkin.sql` (check-in de 3 toques: `sleep_quality`, `pain_level`, `energy_level`, P-04) se aplicó en remoto el 2026-12-03 con la CLI de Supabase.

> `migration-2026-12-03-add-weekly-reviews.sql` (estado de revisión semanal, P-05) se aplicó en remoto el 2026-12-03 con la CLI de Supabase. El proyecto pasa a 19 tablas.

> `migration-2026-12-03-anchored-comments.sql` (comentarios anclados a sesión o marca, P-06) se aplicó en remoto el 2026-12-03 con la CLI de Supabase. Mantiene 19 tablas: amplía `comments` con `test_result_id`, CHECK de ancla única y RLS para ambos anclas.

> `migration-2026-12-03-fix-test-results-trainer-select.sql` (P-06) se aplicó en remoto el 2026-12-03. Alinea `test_results_select` con `trainings_select`: el entrenador personal (`profiles.trainer_id`) o de grupo puede ver las marcas de su cliente aunque no haya creado el entrenamiento.

> `migration-2026-12-04-add-adjustment-requests.sql` (solicitudes de ajuste cliente → entrenador, P-07) se aplicó en remoto el 2026-12-04 con la CLI de Supabase. El proyecto pasa a 20 tablas. También amplía `notifications.type` con `ADJUSTMENT_REQUESTED`/`ADJUSTMENT_RESOLVED` y permite al cliente insertar notificaciones para su entrenador personal o de grupo.

> `migration-2026-12-04-add-pinned-messages.sql` (mensaje fijado por cliente o grupo, P-08) se aplicó en remoto el 2026-12-04 con la CLI de Supabase. El proyecto pasa a 21 tablas. Incluye CHECK de destino único, índices únicos parciales por destino y RLS de entrenador autor, cliente destinatario y miembros activos del grupo.

> `migration-2026-12-04-add-training-plans.sql` (plan de entrenamiento por semanas, P-09/P-10) se aplicó en remoto el 2026-12-04 con la CLI de Supabase. El proyecto pasa a 24 tablas. Incluye `training_plans`, `plan_weeks` y `plan_week_templates`, índice único parcial de un plan activo por cliente y RLS de entrenador autor y cliente solo con plan `PUBLISHED`.

> `migration-2026-12-04-add-call-scoring.sql` (baremo de convocatoria por prueba, género y banda de edad, P-13) se aplicó en remoto el 2026-12-04 con la CLI de Supabase (`supabase db query --remote --file ...`). El proyecto pasa a 25 tablas. Incluye `opposition_call_scores`, checks de género/edad/corte/coeficiente/máximo de puntos, índices por `call_id` y `physical_test_id`, trigger `updated_at` y RLS de lectura autenticada y escritura solo del entrenador creador de la convocatoria.

> `migration-2026-12-04-add-simulation-reports.sql` (informe post-simulacro y prioridades, P-15) se aplicó en remoto el 2026-12-04 con la CLI de Supabase (`supabase db query --remote --file ...`). El proyecto pasa a 27 tablas.

> `migration-2026-12-04-add-call-checklist.sql` (checklist de inscripción, P-16) se aplicó en remoto el 2026-12-04 con la CLI de Supabase (`supabase db query --remote --file ... --yes`). El proyecto pasa a 29 tablas. Incluye `call_checklist_items`, `client_checklist_progress`, RLS de creador/cliente y entrenador, y `CHECKLIST_REMINDER` en `notifications.type`.

> `migration-2026-12-04-add-session-media.sql` (media de sesión, P-17) crea el bucket privado `training-attachments` (25 MB; audio, vídeo, imagen y PDF), añade `attachments.duration_seconds`, `storage_path`, `file_type` y `test_result_id`, rellena `storage_path` desde `file_url` cuando es posible y define RLS de Storage y de `attachments` por participante del training. Mantiene 29 tablas.

> `migration-2026-12-04-add-group-challenges.sql` (reto colectivo de grupo, P-18) se aplicó en remoto el 2026-12-04 con la CLI de Supabase (`supabase db query --remote --file ... --yes`). El proyecto pasa a **30 tablas**. Verificado en remoto: RLS activo, 4 políticas (SELECT/INSERT/UPDATE/DELETE), checks de título, descripción, objetivo y fechas, e índices `(group_id, end_date)` y `(created_by)`.

> `migration-2026-12-04-add-group-pulse-rpc.sql` (agregados del pulso de grupo, P-18) se aplicó en remoto el 2026-12-04 con la CLI de Supabase. Crea `get_group_pulse(uuid)` con `SECURITY DEFINER` y `search_path = ''`, valida que `auth.uid()` sea el entrenador del grupo o un miembro ACTIVE y devuelve solo contadores (miembros, sesiones de hoy, completados y reto activo), sin nombres ni ids de otros miembros. No añade tablas: el proyecto sigue en 30. Verificado con la RPC como miembro (2 miembros en `P18GRP`) y como no miembro (error 42501).

> `migration-2026-12-04-add-challenge-progress.sql` (progreso persistente de retos, P-19) se aplicó en remoto el 2026-12-04 con la CLI de Supabase (`supabase db query --remote --file ... --yes`). Crea `group_challenge_progress` (31 tablas), su RLS de solo lectura, el trigger `on_training_completed_for_challenge` sobre `trainings`, el backfill desde trainings COMPLETED, la actualización de `get_group_pulse` para leer `current_trainings` de la tabla de progreso, `CHALLENGE_COMPLETED` en `notifications.type` y el CHECK semanal `end_date = start_date + 6` (NOT VALID para retos antiguos). Verificado en remoto con una transacción revertida: 1ª completion suma 1 sin notificar, 2ª cruza el objetivo y notifica a los 3 miembros, repetir la misma training no suma, una 3ª completion no duplica la notificación, el pulso como miembro devuelve el progreso persistido (3) y el backfill reconstruye el mismo total.

## Base de datos nueva

Ejecuta en este orden:

```text
00-setup-completo-unificado.sql
migration-2026-02-06-add-gender.sql
migration-2026-02-06-fix-test-results-rls.sql
migration-2026-02-10-add-trainer-invitations.sql
migration-2026-02-15-fix-trainer-view-clients-rls.sql
migration-2026-02-16-fix-group-memberships-rls.sql
migration-2026-02-16-training-templates.sql
migration-2026-02-17-add-trainer-assigned-type.sql
migration-2026-02-17-remove-target-value.sql
migration-2026-02-18-add-training-template-fields.sql
migration-2026-02-20-decouple-exercises-from-physical-tests.sql
migration-2026-02-20-fix-rls-training-completion.sql
migration-2026-02-25-add-note-type-and-color.sql
migration-2026-02-25-fix-trainer-view-client-own-trainings.sql
migration-2026-12-02-fix-notifications-read-column.sql
migration-notifications-and-profile-v2.sql
migration-2026-02-27-make-client-email-optional.sql
migration-2026-02-27-profile-images-storage.sql
migration-2026-02-28-auto-create-profile-trigger.sql
migration-2026-03-01-add-age-to-profiles.sql
migration-2026-03-01-add-additional-info-to-profiles.sql
migration-2026-12-02-security-hardening.sql
migration-2026-12-02-grants-public-schema.sql
migration-2026-12-02-fix-rls-recursion.sql
migration-2026-12-02-add-target-value-training-exercises.sql
migration-2026-12-02-add-exam-date-and-test-goals.sql
migration-2026-12-02-add-training-feedback.sql
migration-2026-12-02-add-session-tracking.sql
migration-2026-12-02-add-messages.sql
migration-2026-12-02-add-simulation-group.sql
migration-2026-12-02-add-opposition-calls.sql
migration-2026-12-03-performance-indexes.sql
migration-2026-12-03-add-push-tokens.sql
migration-2026-12-03-add-legal-bucket.sql
migration-2026-12-03-join-group-by-code.sql
migration-2026-12-03-add-session-checkin.sql
migration-2026-12-03-add-weekly-reviews.sql
migration-2026-12-03-anchored-comments.sql
migration-2026-12-03-fix-test-results-trainer-select.sql
migration-2026-12-04-add-adjustment-requests.sql
migration-2026-12-04-add-pinned-messages.sql
migration-2026-12-04-add-training-plans.sql
migration-2026-12-04-add-call-scoring.sql
migration-2026-12-04-add-simulation-reports.sql
migration-2026-12-04-add-call-checklist.sql
migration-2026-12-04-add-session-media.sql
migration-2026-12-04-add-group-challenges.sql
migration-2026-12-04-add-group-pulse-rpc.sql
migration-2026-12-04-add-challenge-progress.sql
seed-2026-03-01-pruebas-fisicas-oposiciones.sql
```

> El setup base actual ya crea `notifications.read`. La migración `migration-2026-12-02-fix-notifications-read-column.sql` existe para bases antiguas que aún tengan `is_read`; es idempotente y se ejecuta antes de `migration-notifications-and-profile-v2.sql`.

## Base de datos existente

Aplica solo las migraciones que aún no hayas ejecutado, respetando las dependencias. Si no sabes el estado, consulta las columnas y políticas actuales antes de aplicar nada:

```sql
SELECT table_name, column_name, data_type
FROM information_schema.columns
WHERE table_schema = 'public'
ORDER BY table_name, ordinal_position;
```

## Migraciones

| Archivo | Propósito |
|---|---|
| `00-setup-completo-unificado.sql` | Esquema base, RLS, triggers, storage y seed de 10 oposiciones. |
| `migration-2026-02-06-add-gender.sql` | `profiles.gender` para criterios de prueba. |
| `migration-2026-02-06-fix-test-results-rls.sql` | Permite al entrenador gestionar resultados de sus clientes. |
| `migration-2026-02-10-add-trainer-invitations.sql` | Tabla `trainer_invitations` y políticas. |
| `migration-2026-02-15-fix-trainer-view-clients-rls.sql` | Corrige la RLS de `profiles` sin recursión. |
| `migration-2026-02-16-fix-group-memberships-rls.sql` | Corrige RLS de grupos y membresías. |
| `migration-2026-02-16-training-templates.sql` | Plantillas, ejercicios de plantilla y `trainings.template_id`. |
| `migration-2026-02-17-add-trainer-assigned-type.sql` | Añade `TRAINER_ASSIGNED` al check de `training_type`. |
| `migration-2026-02-17-remove-target-value.sql` | Elimina `template_exercises.target_value`. |
| `migration-2026-02-18-add-training-template-fields.sql` | Añade dificultad, categoría y duración a `trainings`. |
| `migration-2026-02-20-decouple-exercises-from-physical-tests.sql` | Ejercicios con nombre libre; `physical_test_id` nullable. |
| `migration-2026-02-20-fix-rls-training-completion.sql` | Permite al cliente completar sus entrenamientos. |
| `migration-2026-02-25-add-note-type-and-color.sql` | Tipo `NOTE` y columna `color`. |
| `migration-2026-02-25-fix-trainer-view-client-own-trainings.sql` | El entrenador ve los entrenamientos libres de sus clientes. |
| `migration-2026-12-02-fix-notifications-read-column.sql` | Normaliza `is_read` → `read` e índice de no leídas. |
| `migration-notifications-and-profile-v2.sql` | Notificaciones (tipos, `read_at`, RLS, retención) y perfil extendido. |
| `migration-2026-02-27-make-client-email-optional.sql` | `trainer_invitations.client_email` nullable. |
| `migration-2026-02-27-profile-images-storage.sql` | Bucket `profile-images` y políticas. |
| `migration-2026-02-28-auto-create-profile-trigger.sql` | Trigger que crea el perfil al registrarse en Auth. |
| `migration-2026-03-01-add-age-to-profiles.sql` | `profiles.age` y criterios por tramo de edad. |
| `migration-2026-03-01-add-additional-info-to-profiles.sql` | `profiles.additional_info`. |
| `migration-2026-12-02-security-hardening.sql` | `search_path`, permisos de funciones, índices de FKs y consolidación de políticas RLS. |
| `migration-2026-12-02-grants-public-schema.sql` | `GRANT` de tablas/secuencias a `anon`, `authenticated` y `service_role`; sin ellos PostgREST devuelve 42501. |
| `migration-2026-12-02-fix-rls-recursion.sql` | Funciones `SECURITY DEFINER` y políticas sin recursión entre grupos, membresías, entrenamientos y resultados. |
| `migration-2026-12-02-add-target-value-training-exercises.sql` | Añade `training_exercises.target_value`, que la app envía al crear ejercicios. |
| `migration-2026-12-02-add-exam-date-and-test-goals.sql` | `profiles.exam_date` (F-01) y tabla `test_goals` con RLS (F-02). Aplicada en remoto el 2026-12-02. |
| `migration-2026-12-02-add-training-feedback.sql` | `trainings.rpe` (1-10) y `trainings.session_notes` (F-09). Aplicada el 2026-12-02. |
| `migration-2026-12-02-add-session-tracking.sql` | `trainings.started_at` y `training_exercises.is_completed`/`completed_at` (soporte de F-08). Aplicada el 2026-12-02. |
| `migration-2026-12-02-add-messages.sql` | Tabla `messages` (chat entrenador-cliente, F-16), índices de hilo/no leídos, RLS de participantes y grant de select/insert/update. Aplicada el 2026-12-02. |
| `migration-2026-12-02-add-simulation-group.sql` | `trainings.simulation_group_id` + índice parcial para agrupar simulacros completos (F-03/F-04). Sin cambios de RLS. Aplicada el 2026-12-02. |
| `migration-2026-12-02-add-opposition-calls.sql` | Tabla `opposition_calls` (calendario de convocatorias, F-05), índices por oposición/fecha, RLS de lectura autenticada y escritura solo del entrenador creador, y trigger `updated_at`. Aplicada el 2026-12-02. |
| `migration-2026-12-03-performance-indexes.sql` | Índices compuestos para entrenamientos, ejercicios, comentarios, resultados, notificaciones y membresías; unifica las dos políticas SELECT de `test_goals`. Aplicada el 2026-12-03. |
| `migration-2026-12-03-add-push-tokens.sql` | Tabla `push_tokens` para tokens FCM/APNs por usuario y dispositivo, con RLS de propietario. Aplicada en remoto el 2026-12-03. |
| `migration-2026-12-03-add-legal-bucket.sql` | Bucket público `legal` para las páginas de privacidad y términos. Aplicada en remoto el 2026-12-03. |
| `migration-2026-12-03-join-group-by-code.sql` | RPC `join_group_by_code(text)` para unirse a un grupo sin exponer `trainer_groups` a no miembros. Aplicada en remoto el 2026-12-03. |
| `migration-2026-12-03-add-session-checkin.sql` | `trainings.sleep_quality`, `trainings.pain_level` y `trainings.energy_level` (smallint 1-5, nullable) con checks idempotentes, para el check-in de 3 toques (P-04). Aplicada en remoto el 2026-12-03. |
| `migration-2026-12-03-add-weekly-reviews.sql` | Tabla `weekly_reviews` (una fila por cliente y semana ISO), con unicidad `(client_id, week_start)`, índices, trigger `updated_at` y RLS de cliente/entrenador para el estado de revisión semanal (P-05). Aplicada en remoto el 2026-12-03. |
| `migration-2026-12-03-anchored-comments.sql` | `comments.training_id` nullable, nueva columna `test_result_id` (FK a `test_results`, cascade), CHECK `num_nonnulls(training_id, test_result_id) = 1`, índice `(test_result_id, created_at desc)` y RLS de SELECT/INSERT para ambos anclas con `is_training_visible` / `is_test_result_visible` (P-06). Aplicada en remoto el 2026-12-03. |
| `migration-2026-12-03-fix-test-results-trainer-select.sql` | Corrige `test_results_select` para que el entrenador personal o de grupo del cliente vea sus marcas, igual que `trainings_select` (P-06). Aplicada en remoto el 2026-12-03. |
| `migration-2026-12-04-add-adjustment-requests.sql` | Tabla `adjustment_requests` (solicitud de ajuste cliente → entrenador, P-07), índices de cola/historial, trigger `updated_at`, funciones `is_trainer_for_client`/`is_my_trainer`, RLS de participantes y ampliación de `notifications` para `ADJUSTMENT_REQUESTED`/`ADJUSTMENT_RESOLVED`. Aplicada en remoto el 2026-12-04. |
| `migration-2026-12-04-add-pinned-messages.sql` | Tabla `pinned_messages` (mensaje fijado por cliente o grupo, P-08), CHECK de contenido 1..500 y destino único, índices únicos parciales por destino, trigger `updated_at`, función `is_active_group_member` y RLS de entrenador autor/cliente destinatario/miembros activos. Aplicada en remoto el 2026-12-04. |
| `migration-2026-12-04-add-training-plans.sql` | Tablas `training_plans`, `plan_weeks` y `plan_week_templates` (plan inverso desde la fecha de examen, P-09/P-10), CHECKs de estado/bloques/semanas, único parcial de un plan activo por cliente, únicos por semana y orden, triggers `updated_at` y RLS de entrenador autor/cliente solo con plan `PUBLISHED`. Aplicada en remoto el 2026-12-04. |
| `migration-2026-12-04-add-call-scoring.sql` | Tabla `opposition_call_scores` (cortes y coeficientes de una convocatoria por prueba, género y banda de edad, P-13), CHECKs de género/edad/corte/coeficiente/máximo de puntos, índices por `call_id` y `physical_test_id`, trigger `updated_at` y RLS de lectura autenticada y escritura solo del entrenador creador de la convocatoria. Aplicada en remoto el 2026-12-04. |
| `migration-2026-12-04-add-simulation-reports.sql` | Tablas `simulation_reports` y `simulation_priorities` (informe post-simulacro con dos prioridades, P-15), único por `simulation_group_id`, checks de estado/orden, índices por cliente/entrenador/prueba/entrenamiento, funciones `SECURITY DEFINER` y RLS de entrenador del cliente y cliente solo con informe `SIGNED`; amplía `profiles_select` y `trainings_select` con el entrenador de grupo. Aplicada en remoto el 2026-12-04. |
| `migration-2026-12-04-add-call-checklist.sql` | Tablas `call_checklist_items` y `client_checklist_progress` (documentos, tasas y plazos de una convocatoria con estado por cliente, P-16), checks de tipo/título/descripción/orden, índice `(call_id, sort_order)`, único `(client_id, item_id)`, triggers `updated_at`, RLS de lectura autenticada y escritura del creador de la convocatoria, progreso del cliente/entrenador y `CHECKLIST_REMINDER` en `notifications.type`. Aplicada en remoto el 2026-12-04. |
| `migration-2026-12-04-add-session-media.sql` | Bucket privado `training-attachments` (25 MB; `audio/*`, `video/*`, `image/*`, `application/pdf`), columnas `attachments.duration_seconds`, `storage_path`, `file_type` y `test_result_id`, backfill de `storage_path`/`file_type`, funciones `SECURITY DEFINER` `can_access_training_media`/`_path` e `is_training_trainer`, y RLS de Storage y `attachments` por participante del training (P-17). |
| `migration-2026-12-04-add-group-challenges.sql` | Tabla `group_challenges` (reto colectivo de grupo, P-18) con checks de título 1..120, descripción <= 500, objetivo > 0 y `end_date >= start_date`, índice `(group_id, end_date)` e índice por `created_by`, trigger `updated_at` y RLS de lectura para entrenador/miembros activos y escritura solo del entrenador del grupo. Aplicada en remoto el 2026-12-04; el proyecto pasa a 30 tablas. |
| `migration-2026-12-04-add-group-pulse-rpc.sql` | RPC `get_group_pulse(p_group_id uuid)` `SECURITY DEFINER` (P-18) que valida entrenador o miembro ACTIVE y devuelve `member_count`, `training_today_count`, `completed_today_count` y el reto activo con `current_trainings`, calculados en `Europe/Madrid`. Sin nombres ni ids de otros miembros. Aplicada en remoto el 2026-12-04. |
| `migration-2026-12-04-add-challenge-progress.sql` | Tabla `group_challenge_progress` (progreso persistente por reto y cliente, P-19) con único `(challenge_id, client_id)`, RLS de lectura para entrenador/miembros y escritura solo del trigger. Añade el trigger `on_training_completed_for_challenge` (suma 1 solo en el paso a COMPLETED y notifica `CHALLENGE_COMPLETED` al cruzar el objetivo), el backfill desde trainings, la RPC `get_group_pulse` leyendo el progreso persistido y el CHECK semanal `end_date = start_date + 6`. Aplicada en remoto el 2026-12-04; el proyecto pasa a 31 tablas. |
| `seed-2026-03-01-pruebas-fisicas-oposiciones.sql` | Oposiciones y pruebas físicas adicionales. |

## Scripts de emergencia

| Archivo | Cuándo usarlo |
|---|---|
| `fix-rls-todas-las-tablas-sin-recursion.sql` | Error de recursión infinita en políticas RLS. |
| `rollback-and-fix-rls.sql` | Recrear la política SELECT de `profiles` tras un cambio problemático. |
| `debug-check-trainer-clients.sql` | Consultas de diagnóstico de relaciones entrenador-cliente. |

No apliques los scripts de emergencia de forma preventiva: pueden sustituir políticas de las migraciones.

## Seeds

- El setup base inserta 10 oposiciones.
- El seed de 2026-03-01 añade oposiciones y pruebas físicas con `ON CONFLICT (opposition_type_id, name) DO NOTHING`, por lo que es idempotente.
- Los valores del seed corresponden al rango 18-27 años. Las convocatorias reales cambian por año y tramo de edad; revisa la fuente oficial antes de producción.
- La estructura de `passing_criteria` es `{ "male": { "min", "max", "target" }, "female": { ... } }`. `TIME` usa `max`; el resto usa `min`.
- `seed-2026-12-02-dataset-pruebas-completas.sql` es un **seed de demostración opcional**. Requiere que existan los perfiles `zanahoriaconsida@gmail.com` (CLIENT) y `oppositrack.soporte@gmail.com` (TRAINER). Crea grupo y membresía, 5 plantillas, 73 entrenamientos (todos los tipos y estados), 40 resultados de las 5 pruebas de Ejército de Tierra, comentarios, adjuntos y notificaciones. Es idempotente: usa IDs reservados con prefijo `de0000...` y solo borra y recrea esas filas.

## Reglas para nuevas migraciones

1. Crea un archivo nuevo `migration-YYYY-MM-DD-descripcion.sql`; no edites migraciones ya aplicadas.
2. Usa `IF NOT EXISTS`, `DROP ... IF EXISTS` y bloques `DO $$ ... $$` cuando haga falta para que sea idempotente.
3. Activa RLS en tablas nuevas y define políticas explícitas.
4. Añade índices para claves foráneas y consultas frecuentes.
5. Documenta el archivo en la tabla de arriba y en `docs/DATA_MODEL.md` si cambia el modelo.
6. Prueba en un proyecto Supabase de desarrollo antes de producción.

## Verificación rápida

```sql
-- Tablas existentes
SELECT table_name FROM information_schema.tables
WHERE table_schema = 'public' ORDER BY table_name;

-- RLS activo
SELECT relname, relrowsecurity FROM pg_class
WHERE relnamespace = 'public'::regnamespace AND relkind = 'r';

-- Políticas por tabla
SELECT tablename, policyname, cmd FROM pg_policies
WHERE schemaname = 'public' ORDER BY tablename, policyname;
```
