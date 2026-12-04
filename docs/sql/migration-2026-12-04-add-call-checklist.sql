-- =============================================================================
-- MIGRATION: checklist de inscripcion de una convocatoria (P-16)
-- Fecha: 2026-12-04
-- =============================================================================
-- Anade:
--   1. public.call_checklist_items: documentos, tasas y plazos definidos por el
--      entrenador creador de una convocatoria, con tipo, plazo opcional,
--      obligatoriedad y orden.
--   2. public.client_checklist_progress: estado hecho/pendiente de cada item
--      por cliente, con fecha de marcado. Unicidad (client_id, item_id) para
--      que el toggle sea un upsert.
--   3. Indices por (call_id, sort_order) y por item; la unicidad de progreso
--      crea su propio indice.
--   4. Triggers updated_at reutilizando public.update_updated_at_column().
--   5. RLS: items visibles para cualquier autenticado y escritura solo del
--      entrenador creador; progreso visible/editable por el cliente propietario
--      y su entrenador (personal o de grupo).
--   6. Nuevo tipo de notificacion CHECKLIST_REMINDER para el recordatorio
--      diario in-app; el Database Webhook existente hara el push.
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: se aplica en remoto tras crear este archivo.
-- =============================================================================

-- 1. Items del checklist -------------------------------------------------------
create table if not exists public.call_checklist_items (
  id uuid primary key default gen_random_uuid(),
  call_id uuid not null references public.opposition_calls(id) on delete cascade,
  title text not null,
  description text,
  kind text not null default 'OTHER',
  due_date date,
  is_required boolean not null default true,
  sort_order integer not null default 0,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- Los checks se anaden aparte para que la migracion tambien sea idempotente si
-- la tabla ya existia sin ellos (create table if not exists no los aplica).
do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.call_checklist_items'::regclass
      and conname = 'call_checklist_items_kind_check'
  ) then
    alter table public.call_checklist_items
      add constraint call_checklist_items_kind_check
      check (kind in ('DOCUMENT', 'FEE', 'DEADLINE', 'OTHER'));
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.call_checklist_items'::regclass
      and conname = 'call_checklist_items_title_check'
  ) then
    alter table public.call_checklist_items
      add constraint call_checklist_items_title_check
      check (char_length(trim(title)) between 1 and 120);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.call_checklist_items'::regclass
      and conname = 'call_checklist_items_description_check'
  ) then
    alter table public.call_checklist_items
      add constraint call_checklist_items_description_check
      check (description is null or char_length(description) <= 500);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.call_checklist_items'::regclass
      and conname = 'call_checklist_items_sort_order_check'
  ) then
    alter table public.call_checklist_items
      add constraint call_checklist_items_sort_order_check
      check (sort_order >= 0);
  end if;
end
$$;

comment on table public.call_checklist_items is
  'Checklist de inscripcion de una convocatoria: documentos, tasas y plazos (P-16).';
comment on column public.call_checklist_items.call_id is
  'Convocatoria a la que pertenece el item. Borrado en cascada.';
comment on column public.call_checklist_items.kind is
  'DOCUMENT, FEE, DEADLINE u OTHER.';
comment on column public.call_checklist_items.due_date is
  'Plazo opcional del item; no puede superar la fecha de la convocatoria (validado en el caso de uso).';
comment on column public.call_checklist_items.is_required is
  'Si cuenta para el recordatorio diario de pendientes.';
comment on column public.call_checklist_items.sort_order is
  'Orden de presentacion dentro de la convocatoria; 0-based.';

-- 2. Progreso por cliente ------------------------------------------------------
create table if not exists public.client_checklist_progress (
  id uuid primary key default gen_random_uuid(),
  client_id uuid not null references public.profiles(id) on delete cascade,
  item_id uuid not null references public.call_checklist_items(id) on delete cascade,
  done boolean not null default false,
  done_at timestamptz,
  updated_at timestamptz not null default now()
);

do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.client_checklist_progress'::regclass
      and conname = 'client_checklist_progress_client_item_key'
  ) then
    alter table public.client_checklist_progress
      add constraint client_checklist_progress_client_item_key
      unique (client_id, item_id);
  end if;
end
$$;

comment on table public.client_checklist_progress is
  'Estado hecho/pendiente de un cliente sobre un item del checklist (P-16).';
comment on column public.client_checklist_progress.done_at is
  'Momento en que se marco el item; null cuando esta pendiente.';

-- 3. Indices -------------------------------------------------------------------
-- Consulta principal: checklist completo de una convocatoria en orden.
create index if not exists idx_call_checklist_items_call_sort
  on public.call_checklist_items (call_id, sort_order);

-- FK item_id; la unique (client_id, item_id) ya cubre las consultas por cliente.
create index if not exists idx_client_checklist_progress_item
  on public.client_checklist_progress (item_id);

-- 4. Triggers updated_at -------------------------------------------------------
drop trigger if exists update_call_checklist_items_updated_at
  on public.call_checklist_items;
create trigger update_call_checklist_items_updated_at
  before update on public.call_checklist_items
  for each row
  execute function public.update_updated_at_column();

drop trigger if exists update_client_checklist_progress_updated_at
  on public.client_checklist_progress;
create trigger update_client_checklist_progress_updated_at
  before update on public.client_checklist_progress
  for each row
  execute function public.update_updated_at_column();

-- 5. RLS -----------------------------------------------------------------------
alter table public.call_checklist_items enable row level security;
alter table public.client_checklist_progress enable row level security;

-- Items: cualquier autenticado lee (el cliente necesita ver el checklist).
drop policy if exists call_checklist_items_select_authenticated
  on public.call_checklist_items;
create policy call_checklist_items_select_authenticated
  on public.call_checklist_items
  for select to authenticated
  using (true);

-- Items: solo el entrenador creador de la convocatoria escribe.
drop policy if exists call_checklist_items_insert_creator
  on public.call_checklist_items;
create policy call_checklist_items_insert_creator
  on public.call_checklist_items
  for insert to authenticated
  with check (
    exists (
      select 1
      from public.opposition_calls c
      where c.id = call_id
        and c.created_by = (select auth.uid())
    )
  );

drop policy if exists call_checklist_items_update_creator
  on public.call_checklist_items;
create policy call_checklist_items_update_creator
  on public.call_checklist_items
  for update to authenticated
  using (
    exists (
      select 1
      from public.opposition_calls c
      where c.id = call_id
        and c.created_by = (select auth.uid())
    )
  )
  with check (
    exists (
      select 1
      from public.opposition_calls c
      where c.id = call_id
        and c.created_by = (select auth.uid())
    )
  );

drop policy if exists call_checklist_items_delete_creator
  on public.call_checklist_items;
create policy call_checklist_items_delete_creator
  on public.call_checklist_items
  for delete to authenticated
  using (
    exists (
      select 1
      from public.opposition_calls c
      where c.id = call_id
        and c.created_by = (select auth.uid())
    )
  );

-- Progreso: el cliente propietario o su entrenador (personal o de grupo)
-- pueden leerlo y actualizarlo. El caso de uso restringe el toggle al cliente.
drop policy if exists client_checklist_progress_select_authorized
  on public.client_checklist_progress;
create policy client_checklist_progress_select_authorized
  on public.client_checklist_progress
  for select to authenticated
  using (
    client_id = (select auth.uid())
    or public.is_trainer_of_client(client_id)
    or public.is_trainer_of_group_client(client_id)
  );

drop policy if exists client_checklist_progress_insert_authorized
  on public.client_checklist_progress;
create policy client_checklist_progress_insert_authorized
  on public.client_checklist_progress
  for insert to authenticated
  with check (
    client_id = (select auth.uid())
    or public.is_trainer_of_client(client_id)
    or public.is_trainer_of_group_client(client_id)
  );

drop policy if exists client_checklist_progress_update_authorized
  on public.client_checklist_progress;
create policy client_checklist_progress_update_authorized
  on public.client_checklist_progress
  for update to authenticated
  using (
    client_id = (select auth.uid())
    or public.is_trainer_of_client(client_id)
    or public.is_trainer_of_group_client(client_id)
  )
  with check (
    client_id = (select auth.uid())
    or public.is_trainer_of_client(client_id)
    or public.is_trainer_of_group_client(client_id)
  );

-- 6. Notificaciones ------------------------------------------------------------
-- CHECKLIST_REMINDER se escribe desde el cliente para si mismo; la politica
-- notifications_insert ya permite user_id = auth.uid(). El webhook de INSERT
-- reutiliza send-push-notification sin cambios.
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
    'ADJUSTMENT_RESOLVED',
    'CHECKLIST_REMINDER'
  ]::text[]));

-- 7. Permisos ------------------------------------------------------------------
revoke all on public.call_checklist_items from anon;
revoke all on public.client_checklist_progress from anon;
grant select, insert, update, delete on public.call_checklist_items to authenticated;
grant select, insert, update on public.client_checklist_progress to authenticated;
grant all on public.call_checklist_items to service_role;
grant all on public.client_checklist_progress to service_role;

-- 8. Verificacion rapida -------------------------------------------------------
-- select table_name from information_schema.tables
-- where table_schema = 'public'
--   and table_name in ('call_checklist_items', 'client_checklist_progress');
--
-- select conname, pg_get_constraintdef(oid)
-- from pg_constraint
-- where conrelid in (
--   'public.call_checklist_items'::regclass,
--   'public.client_checklist_progress'::regclass
-- );
--
-- select indexname, indexdef from pg_indexes
-- where schemaname = 'public'
--   and tablename in ('call_checklist_items', 'client_checklist_progress');
--
-- select policyname, cmd from pg_policies
-- where schemaname = 'public'
--   and tablename in ('call_checklist_items', 'client_checklist_progress')
-- order by tablename, policyname;
