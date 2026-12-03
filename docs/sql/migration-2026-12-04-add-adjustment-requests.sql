-- =============================================================================
-- MIGRATION: solicitudes de ajuste cliente -> entrenador (P-07)
-- Fecha: 2026-12-04
-- =============================================================================
-- Anade:
--   1. public.adjustment_requests: cola de solicitudes del cliente al
--      entrenador con motivo, estado y resolucion.
--   2. Indices para la cola del entrenador y el historial del cliente.
--   3. RLS: el cliente crea y cancela lo suyo; su entrenador (personal o de
--      grupo) lee la cola y resuelve/descarta.
--   4. Funciones SECURITY DEFINER para validar la relacion cliente-entrenador
--      sin recursión entre policies.
--   5. Notificaciones: nuevos tipos ADJUSTMENT_REQUESTED / ADJUSTMENT_RESOLVED
--      y permiso para que el cliente notifique a su propio entrenador.
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: aplicada al proyecto Supabase remoto el 2026-12-04 con la CLI.
-- =============================================================================

-- 1. Tabla ---------------------------------------------------------------------
create table if not exists public.adjustment_requests (
  id uuid primary key default extensions.uuid_generate_v4(),
  client_id uuid not null references public.profiles(id) on delete cascade,
  trainer_id uuid not null references public.profiles(id) on delete cascade,
  training_id uuid references public.trainings(id) on delete set null,
  reason text not null,
  message text,
  status text not null default 'PENDING',
  resolution_note text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  resolved_at timestamptz
);

-- Los checks se anaden aparte para que la migracion tambien sea idempotente si
-- la tabla ya existia sin ellos (create table if not exists no los aplica).
do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.adjustment_requests'::regclass
      and conname = 'adjustment_requests_reason_check'
  ) then
    alter table public.adjustment_requests
      add constraint adjustment_requests_reason_check
      check (reason in ('CANT_TODAY', 'PAIN', 'TOO_HARD', 'INCREASE_LOAD', 'DATE_CHANGE'));
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.adjustment_requests'::regclass
      and conname = 'adjustment_requests_status_check'
  ) then
    alter table public.adjustment_requests
      add constraint adjustment_requests_status_check
      check (status in ('PENDING', 'RESOLVED', 'DISMISSED', 'CANCELLED'));
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.adjustment_requests'::regclass
      and conname = 'adjustment_requests_message_length_check'
  ) then
    alter table public.adjustment_requests
      add constraint adjustment_requests_message_length_check
      check (message is null or char_length(message) <= 500);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.adjustment_requests'::regclass
      and conname = 'adjustment_requests_resolution_note_length_check'
  ) then
    alter table public.adjustment_requests
      add constraint adjustment_requests_resolution_note_length_check
      check (resolution_note is null or char_length(resolution_note) <= 500);
  end if;
end
$$;

comment on table public.adjustment_requests is
  'Solicitudes de ajuste del cliente a su entrenador (P-07).';
comment on column public.adjustment_requests.reason is
  'Motivo: CANT_TODAY, PAIN, TOO_HARD, INCREASE_LOAD o DATE_CHANGE.';
comment on column public.adjustment_requests.status is
  'Estado: PENDING, RESOLVED, DISMISSED o CANCELLED.';
comment on column public.adjustment_requests.resolution_note is
  'Respuesta opcional del entrenador al resolver o descartar.';
comment on column public.adjustment_requests.resolved_at is
  'Momento en que la solicitud dejo de estar PENDING.';

-- 2. Indices -------------------------------------------------------------------
create index if not exists idx_adjustment_requests_trainer_status_created
  on public.adjustment_requests (trainer_id, status, created_at desc);

create index if not exists idx_adjustment_requests_client_created
  on public.adjustment_requests (client_id, created_at desc);

create index if not exists idx_adjustment_requests_training
  on public.adjustment_requests (training_id);

-- 3. Trigger updated_at --------------------------------------------------------
drop trigger if exists update_adjustment_requests_updated_at
  on public.adjustment_requests;
create trigger update_adjustment_requests_updated_at
  before update on public.adjustment_requests
  for each row
  execute function public.update_updated_at_column();

-- 4. Funciones de relacion -----------------------------------------------------
-- is_trainer_for_client: comprueba una pareja explicita (cliente, entrenador)
-- sin depender de auth.uid(). La usa el INSERT del cliente para validar que
-- trainer_id es su entrenador personal o el entrenador de uno de sus grupos.
create or replace function public.is_trainer_for_client(
  p_client_id uuid,
  p_trainer_id uuid
)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.profiles
    where id = p_client_id
      and trainer_id = p_trainer_id
      and role = 'CLIENT'
  )
  or exists (
    select 1
    from public.group_memberships gm
    join public.trainer_groups tg on tg.id = gm.group_id
    where gm.client_id = p_client_id
      and tg.trainer_id = p_trainer_id
  );
$$;

-- is_my_trainer: el usuario autenticado puede notificar a su entrenador
-- personal o al entrenador de uno de sus grupos.
create or replace function public.is_my_trainer(p_trainer_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.profiles
    where id = auth.uid()
      and trainer_id = p_trainer_id
  )
  or exists (
    select 1
    from public.group_memberships gm
    join public.trainer_groups tg on tg.id = gm.group_id
    where gm.client_id = auth.uid()
      and tg.trainer_id = p_trainer_id
  );
$$;

revoke all on function public.is_trainer_for_client(uuid, uuid) from public;
revoke all on function public.is_my_trainer(uuid) from public;

grant execute on function public.is_trainer_for_client(uuid, uuid) to authenticated;
grant execute on function public.is_my_trainer(uuid) to authenticated;

-- 5. RLS -----------------------------------------------------------------------
alter table public.adjustment_requests enable row level security;

-- SELECT: el cliente propietario o el entrenador destinatario.
drop policy if exists adjustment_requests_select_participants
  on public.adjustment_requests;
create policy adjustment_requests_select_participants
  on public.adjustment_requests
  for select to authenticated
  using (
    client_id = (select auth.uid())
    or trainer_id = (select auth.uid())
  );

-- INSERT: solo el propio cliente y solo hacia un entrenador real suyo.
drop policy if exists adjustment_requests_insert_client
  on public.adjustment_requests;
create policy adjustment_requests_insert_client
  on public.adjustment_requests
  for insert to authenticated
  with check (
    client_id = (select auth.uid())
    and public.is_trainer_for_client(client_id, trainer_id)
    and status = 'PENDING'
  );

-- UPDATE: el entrenador destinatario resuelve o descarta; el cliente solo
-- puede cancelar su propia solicitud mientras siga PENDING.
drop policy if exists adjustment_requests_update_participants
  on public.adjustment_requests;
create policy adjustment_requests_update_participants
  on public.adjustment_requests
  for update to authenticated
  using (
    trainer_id = (select auth.uid())
    or (client_id = (select auth.uid()) and status = 'PENDING')
  )
  with check (
    (trainer_id = (select auth.uid()) and status in ('RESOLVED', 'DISMISSED'))
    or (client_id = (select auth.uid()) and status = 'CANCELLED')
  );

-- DELETE: no necesario; las filas desaparecen al borrar el perfil (cascade).

-- 6. Notificaciones ------------------------------------------------------------
-- Nuevos tipos permitidos por el CHECK de notifications.type.
alter table public.notifications drop constraint if exists notifications_type_check;
alter table public.notifications
  add constraint notifications_type_check
  check (type = any (array[
    'TRAINING_ASSIGNED',
    'TRAINING_UPDATED',
    'TRAINING_COMPLETED',
    'TRAINING_REMINDER',
    'COMMENT_ADDED',
    'GROUP_INVITATION',
    'PROGRESS_MILESTONE',
    'SUBSCRIPTION_EXPIRING',
    'TEST_RESULT_ADDED',
    'GENERAL',
    'ADJUSTMENT_REQUESTED',
    'ADJUSTMENT_RESOLVED'
  ]::text[]));

-- El cliente puede crear la notificacion para su entrenador; el entrenador
-- sigue pudiendo crear para sus clientes. RLS del resto de la tabla no cambia.
drop policy if exists notifications_insert on public.notifications;
create policy notifications_insert on public.notifications
  for insert to authenticated
  with check (
    user_id = (select auth.uid())
    or public.is_trainer_of_client(user_id)
    or public.is_my_trainer(user_id)
  );

-- 7. Permisos ------------------------------------------------------------------
revoke all on public.adjustment_requests from anon;
grant select, insert, update on public.adjustment_requests to authenticated;
grant all on public.adjustment_requests to service_role;

-- 8. Verificacion rapida -------------------------------------------------------
-- select column_name, data_type, is_nullable
-- from information_schema.columns
-- where table_schema = 'public' and table_name = 'adjustment_requests'
-- order by ordinal_position;
--
-- select policyname, cmd from pg_policies
-- where schemaname = 'public' and tablename = 'adjustment_requests';
