-- =============================================================================
-- MIGRATION: chat entrenador-cliente (F-16)
-- Fecha: 2026-12-02
-- =============================================================================
-- Añade:
--   1. public.messages: mensajes directos entre un entrenador y su cliente.
--   2. Índices para el hilo cronológico y los no leídos.
--   3. RLS: solo los dos participantes leen; solo el emisor inserta y solo en
--      una relación entrenador-cliente real; solo el destinatario marca
--      read_at (nunca el emisor).
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: aplicada al proyecto Supabase remoto el 2026-12-02 desde el SQL Editor.
-- =============================================================================

-- 1. Tabla ---------------------------------------------------------------------
create table if not exists public.messages (
  id uuid primary key default gen_random_uuid(),
  trainer_id uuid not null references public.profiles(id) on delete cascade,
  client_id uuid not null references public.profiles(id) on delete cascade,
  sender_id uuid not null references public.profiles(id) on delete cascade,
  content text not null,
  created_at timestamptz not null default now(),
  read_at timestamptz
);

-- La constraint se añade aparte para que la migración también sea idempotente
-- si la tabla ya existía sin ella (create table if not exists no la aplica).
do $$
begin
  if not exists (
    select 1
    from pg_constraint
    where conrelid = 'public.messages'::regclass
      and conname = 'messages_content_length_check'
  ) then
    alter table public.messages
      add constraint messages_content_length_check
      check (char_length(content) between 1 and 2000);
  end if;
end
$$;

comment on table public.messages is
  'Mensajes directos entre un entrenador y su cliente (F-16).';
comment on column public.messages.sender_id is
  'Autor del mensaje; debe ser trainer_id o client_id.';
comment on column public.messages.read_at is
  'Lo escribe el destinatario al leer el hilo. NULL = no leído.';

-- 2. Índices -------------------------------------------------------------------
-- Hilo completo de una conversación, en orden cronológico.
create index if not exists idx_messages_conversation
  on public.messages (trainer_id, client_id, created_at desc);

-- No leídos por cliente (destinatario = cliente).
create index if not exists idx_messages_client_unread
  on public.messages (client_id, read_at)
  where read_at is null;

-- No leídos por entrenador (destinatario = entrenador).
create index if not exists idx_messages_trainer_unread
  on public.messages (trainer_id, read_at)
  where read_at is null;

-- FK sender_id (borrado en cascada de perfiles).
create index if not exists idx_messages_sender_id
  on public.messages (sender_id);

-- 3. RLS -----------------------------------------------------------------------
alter table public.messages enable row level security;

-- SELECT: los dos participantes de la conversación.
drop policy if exists messages_select_participants on public.messages;
create policy messages_select_participants on public.messages
  for select to authenticated
  using (
    trainer_id = (select auth.uid())
    or client_id = (select auth.uid())
  );

-- INSERT: el emisor es quien escribe y el par debe ser una relación real.
--   - Entrenador -> cliente: el cliente debe tener trainer_id = auth.uid().
--   - Cliente -> entrenador: el entrenador debe ser el trainer_id del cliente.
drop policy if exists messages_insert_participants on public.messages;
create policy messages_insert_participants on public.messages
  for insert to authenticated
  with check (
    sender_id = (select auth.uid())
    and (
      (
        trainer_id = (select auth.uid())
        and exists (
          select 1
          from public.profiles p
          where p.id = messages.client_id
            and p.trainer_id = (select auth.uid())
        )
      )
      or (
        client_id = (select auth.uid())
        and trainer_id = (
          select p.trainer_id
          from public.profiles p
          where p.id = (select auth.uid())
        )
      )
    )
  );

-- UPDATE: solo el destinatario (nunca el emisor) puede marcar read_at.
drop policy if exists messages_update_read_by_recipient on public.messages;
create policy messages_update_read_by_recipient on public.messages
  for update to authenticated
  using (
    (trainer_id = (select auth.uid()) or client_id = (select auth.uid()))
    and sender_id <> (select auth.uid())
  )
  with check (
    (trainer_id = (select auth.uid()) or client_id = (select auth.uid()))
    and sender_id <> (select auth.uid())
  );

-- DELETE: sin política a propósito. Los mensajes no se borran desde la app;
-- solo desaparecen por el borrado en cascada del perfil.

-- 3.b El UPDATE de PostgREST puede enviar cualquier columna: este trigger
-- impide que el destinatario reescriba el contenido o reasigne la conversación.
-- Sin él, la política de UPDATE permitiría alterar content además de read_at.
create or replace function public.messages_only_read_at_update()
returns trigger
language plpgsql
security invoker
set search_path = ''
as $$
begin
  if new.id <> old.id
     or new.trainer_id <> old.trainer_id
     or new.client_id <> old.client_id
     or new.sender_id <> old.sender_id
     or new.content <> old.content
     or new.created_at <> old.created_at
  then
    raise exception 'Solo se puede actualizar read_at en public.messages'
      using errcode = '42501';
  end if;
  return new;
end;
$$;

revoke all on function public.messages_only_read_at_update() from public;
grant execute on function public.messages_only_read_at_update() to authenticated;

drop trigger if exists messages_only_read_at_update on public.messages;
create trigger messages_only_read_at_update
  before update on public.messages
  for each row
  execute function public.messages_only_read_at_update();

-- 4. Permisos -------------------------------------------------------------------
grant select, insert, update on public.messages to authenticated;

-- La migración de grants concede delete por defecto a authenticated en todas
-- las tablas; aquí no queremos borrado desde el cliente.
revoke delete on public.messages from anon, authenticated;

-- service_role mantiene control total (mantenimiento y pruebas).
grant all on public.messages to service_role;
