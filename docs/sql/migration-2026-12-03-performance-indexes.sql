-- =============================================================================
-- OPPOSITRACK - RENDIMIENTO: índices compuestos y política única de test_goals
-- =============================================================================
-- Ejecutar en Supabase → SQL Editor.
-- Idempotente: se puede ejecutar varias veces.
--
-- Objetivo:
--   1. Cubrir los ORDER BY / filtros reales de la app con índices compuestos
--      (evita sorts y filtros sobre tablas grandes).
--   2. Unificar las dos políticas SELECT permisivas de test_goals en una sola
--      (el advisor de Supabase las marca como multiple permissive policies).
-- =============================================================================

begin;

-- Entrenamientos por cliente, ordenados por fecha (Home, calendario, historial).
create index if not exists idx_trainings_client_scheduled
  on public.trainings (client_id, scheduled_date desc);

-- Entrenamientos asignados por entrenador, ordenados por fecha.
create index if not exists idx_trainings_trainer_scheduled
  on public.trainings (trainer_id, scheduled_date desc);

-- Entrenamientos de un grupo, ordenados por fecha.
create index if not exists idx_trainings_group_scheduled
  on public.trainings (group_id, scheduled_date desc);

-- Ejercicios de un entrenamiento en orden de presentación.
create index if not exists idx_training_exercises_training_order
  on public.training_exercises (training_id, order_index);

-- Comentarios de un entrenamiento por fecha.
create index if not exists idx_comments_training_created
  on public.comments (training_id, created_at);

-- Resultados de un cliente para una prueba, por fecha descendente
-- (estadísticas e historial por prueba).
create index if not exists idx_test_results_client_test_date
  on public.test_results (client_id, physical_test_id, recorded_date desc);

-- Resultados de un cliente por fecha descendente (historial paginado).
create index if not exists idx_test_results_client_date
  on public.test_results (client_id, recorded_date desc);

-- Contador de no leídas y listado de notificaciones.
create index if not exists idx_notifications_user_read_created
  on public.notifications (user_id, read, created_at desc);
create index if not exists idx_notifications_user_created
  on public.notifications (user_id, created_at desc);

-- Membresías activas por grupo y por cliente (listados y conteos batch).
create index if not exists idx_group_memberships_group_status
  on public.group_memberships (group_id, status);
create index if not exists idx_group_memberships_client_status
  on public.group_memberships (client_id, status);

-- Una sola política SELECT permisiva: propietario o su entrenador.
-- Sustituye a test_goals_select_own + test_goals_select_trainer.
drop policy if exists test_goals_select_own on public.test_goals;
drop policy if exists test_goals_select_trainer on public.test_goals;
drop policy if exists test_goals_select on public.test_goals;

create policy test_goals_select on public.test_goals
  for select to authenticated
  using (
    client_id = (select auth.uid())
    or exists (
      select 1
      from public.profiles p
      where p.id = test_goals.client_id
        and p.trainer_id = (select auth.uid())
    )
  );

commit;

-- =============================================================================
-- VERIFICACIÓN (ejecutar aparte)
-- =============================================================================
-- select indexname from pg_indexes
--  where schemaname = 'public'
--    and indexname like 'idx_%'
--  order by indexname;
--
-- select policyname, cmd, qual
--   from pg_policies
--  where schemaname = 'public' and tablename = 'test_goals';
