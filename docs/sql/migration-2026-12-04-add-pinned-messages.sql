-- =============================================================================
-- MIGRATION: mensaje fijado por cliente o grupo (P-08)
-- Fecha: 2026-12-04
-- =============================================================================
-- Anade:
--   1. public.pinned_messages: un mensaje fijado por destino. El destino es
--      exactamente un cliente o exactamente un grupo.
--   2. CHECK de contenido 1..500 y CHECK de destino unico
--      (num_nonnulls(client_id, group_id) = 1).
--   3. Indices unicos parciales por cliente y por grupo: como maximo un fijado
--      vigente por destino. Reemplazar es un UPDATE de esa fila.
--   4. RLS: el entrenador autor lee, fija, reemplaza y quita; el cliente
--      destinatario o un miembro ACTIVO del grupo destinatario lee.
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: aplicada al proyecto Supabase remoto el 2026-12-04 con la CLI.
-- =============================================================================

-- 1. Tabla ---------------------------------------------------------------------
create table if not exists public.pinned_messages (
  id uuid primary key default extensions.uuid_generate_v4(),
  trainer_id uuid not null references public.profiles(id) on delete cascade,
  client_id uuid references public.profiles(id) on delete cascade,
  group_id uuid references public.trainer_groups(id) on delete cascade,
  content text not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- Los checks se anaden aparte para que la migracion tambien sea idempotente si
-- la tabla ya existia sin ellos (create table if not exists no los aplica).
do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.pinned_messages'::regclass
      and conname = 'pinned_messages_content_length_check'
  ) then
    alter table public.pinned_messages
      add constraint pinned_messages_content_length_check
      check (char_length(content) between 1 and 500);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.pinned_messages'::regclass
      and conname = 'pinned_messages_exactly_one_target_check'
  ) then
    alter table public.pinned_messages
      add constraint pinned_messages_exactly_one_target_check
      check (num_nonnulls(client_id, group_id) = 1);
  end if;
end
$$;

comment on table public.pinned_messages is
  'Mensaje fijado por un entrenador para un cliente o para uno de sus grupos (P-08).';
comment on column public.pinned_messages.client_id is
  'Destino directo: ficha/mensaje del cliente. Excluyente con group_id.';
comment on column public.pinned_messages.group_id is
  'Destino colectivo: grupo del entrenador. Excluyente con client_id.';
comment on column public.pinned_messages.content is
  'Texto visible del fijado. La app y el CHECK lo limitan a 1..500 caracteres.';

-- 2. Un unico fijado por destino ----------------------------------------------
create unique index if not exists uq_pinned_messages_client
  on public.pinned_messages (client_id)
  where client_id is not null;

create unique index if not exists uq_pinned_messages_group
  on public.pinned_messages (group_id)
  where group_id is not null;

-- 3. Trigger updated_at --------------------------------------------------------
drop trigger if exists update_pinned_messages_updated_at
  on public.pinned_messages;
create trigger update_pinned_messages_updated_at
  before update on public.pinned_messages
  for each row
  execute function public.update_updated_at_column();

-- 4. Funcion de pertenencia activa --------------------------------------------
-- is_group_member (migracion de recursion) no filtra por estado. Para leer el
-- fijado del grupo solo cuentan los miembros ACTIVE.
create or replace function public.is_active_group_member(p_group_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.group_memberships
    where group_id = p_group_id
      and client_id = auth.uid()
      and status = 'ACTIVE'
  );
$$;

revoke all on function public.is_active_group_member(uuid) from public;
grant execute on function public.is_active_group_member(uuid) to authenticated;

-- 5. RLS -----------------------------------------------------------------------
alter table public.pinned_messages enable row level security;

-- SELECT: el entrenador autor, el cliente destinatario o un miembro activo del
-- grupo destinatario.
drop policy if exists pinned_messages_select on public.pinned_messages;
create policy pinned_messages_select
  on public.pinned_messages
  for select to authenticated
  using (
    trainer_id = (select auth.uid())
    or client_id = (select auth.uid())
    or (group_id is not null and public.is_active_group_member(group_id))
  );

-- INSERT: solo el entrenador autor y solo sobre un destino que le pertenece:
-- un cliente suyo (personal o de alguno de sus grupos) o uno de sus grupos.
drop policy if exists pinned_messages_insert on public.pinned_messages;
create policy pinned_messages_insert
  on public.pinned_messages
  for insert to authenticated
  with check (
    trainer_id = (select auth.uid())
    and (
      (
        client_id is not null
        and public.is_trainer_for_client(client_id, (select auth.uid()))
      )
      or (group_id is not null and public.is_group_trainer(group_id))
    )
  );

-- UPDATE: el entrenador autor reemplaza el contenido; el destino sigue siendo
-- valido despues del cambio.
drop policy if exists pinned_messages_update on public.pinned_messages;
create policy pinned_messages_update
  on public.pinned_messages
  for update to authenticated
  using (trainer_id = (select auth.uid()))
  with check (
    trainer_id = (select auth.uid())
    and (
      (
        client_id is not null
        and public.is_trainer_for_client(client_id, (select auth.uid()))
      )
      or (group_id is not null and public.is_group_trainer(group_id))
    )
  );

-- DELETE: solo el entrenador autor quita su fijado.
drop policy if exists pinned_messages_delete on public.pinned_messages;
create policy pinned_messages_delete
  on public.pinned_messages
  for delete to authenticated
  using (trainer_id = (select auth.uid()));

-- 6. Permisos ------------------------------------------------------------------
revoke all on public.pinned_messages from anon;
grant select, insert, update, delete on public.pinned_messages to authenticated;
grant all on public.pinned_messages to service_role;

-- 7. Verificacion rapida -------------------------------------------------------
-- select column_name, data_type, is_nullable
-- from information_schema.columns
-- where table_schema = 'public' and table_name = 'pinned_messages'
-- order by ordinal_position;
--
-- select conname, pg_get_constraintdef(oid)
-- from pg_constraint
-- where conrelid = 'public.pinned_messages'::regclass;
--
-- select indexname, indexdef from pg_indexes
-- where schemaname = 'public' and tablename = 'pinned_messages';
--
-- select policyname, cmd from pg_policies
-- where schemaname = 'public' and tablename = 'pinned_messages';
