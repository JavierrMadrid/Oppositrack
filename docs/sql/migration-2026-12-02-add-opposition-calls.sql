-- =============================================================================
-- MIGRATION: calendario de convocatorias (F-05)
-- Fecha: 2026-12-02
-- =============================================================================
-- Añade:
--   1. public.opposition_calls: convocatorias de una oposición con fecha,
--      plazo de inscripción, enlace a la fuente oficial y notas.
--   2. Índices por oposición/fecha y por fecha.
--   3. RLS: lectura para cualquier autenticado; alta solo para entrenadores y
--      con created_by = auth.uid(); modificación y borrado solo para el
--      entrenador creador.
--   4. Trigger updated_at reutilizando public.update_updated_at_column().
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: aplicada al proyecto Supabase remoto el 2026-12-02 desde el SQL Editor.
-- =============================================================================

-- 1. Tabla ---------------------------------------------------------------------
create table if not exists public.opposition_calls (
  id uuid primary key default gen_random_uuid(),
  opposition_id uuid not null references public.opposition_types(id) on delete cascade,
  title text not null,
  call_date date not null,
  registration_start date,
  registration_end date,
  source_url text,
  notes text,
  created_by uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- Las constraints se añaden aparte para que la migración también sea
-- idempotente si la tabla ya existía sin ellas (create table if not exists no
-- las aplica).
do $$
begin
  if not exists (
    select 1
    from pg_constraint
    where conrelid = 'public.opposition_calls'::regclass
      and conname = 'opposition_calls_title_length_check'
  ) then
    alter table public.opposition_calls
      add constraint opposition_calls_title_length_check
      check (char_length(title) between 1 and 120);
  end if;

  if not exists (
    select 1
    from pg_constraint
    where conrelid = 'public.opposition_calls'::regclass
      and conname = 'opposition_calls_registration_range_check'
  ) then
    alter table public.opposition_calls
      add constraint opposition_calls_registration_range_check
      check (
        registration_start is null
        or registration_end is null
        or registration_end >= registration_start
      );
  end if;
end
$$;

comment on table public.opposition_calls is
  'Convocatorias oficiales de una oposición (F-05).';
comment on column public.opposition_calls.title is
  'Título visible de la convocatoria, p. ej. "Convocatoria 2027". 1..120 caracteres.';
comment on column public.opposition_calls.call_date is
  'Fecha de la convocatoria/examen.';
comment on column public.opposition_calls.registration_start is
  'Inicio del plazo de inscripción. NULL si se desconoce.';
comment on column public.opposition_calls.registration_end is
  'Fin del plazo de inscripción. NULL si se desconoce.';
comment on column public.opposition_calls.source_url is
  'Enlace a la fuente oficial (BOE, boletín autonómico, web de la oposición).';
comment on column public.opposition_calls.created_by is
  'Entrenador que creó la convocatoria.';

-- 2. Índices -------------------------------------------------------------------
-- Consulta principal: próximas convocatorias de una oposición.
create index if not exists idx_opposition_calls_opposition_date
  on public.opposition_calls (opposition_id, call_date);

-- Calendario global ordenado por fecha.
create index if not exists idx_opposition_calls_call_date
  on public.opposition_calls (call_date);

-- FK created_by (borrado en cascada de perfiles).
create index if not exists idx_opposition_calls_created_by
  on public.opposition_calls (created_by);

-- 3. Trigger updated_at --------------------------------------------------------
drop trigger if exists update_opposition_calls_updated_at on public.opposition_calls;
create trigger update_opposition_calls_updated_at
  before update on public.opposition_calls
  for each row
  execute function public.update_updated_at_column();

-- 4. RLS -----------------------------------------------------------------------
alter table public.opposition_calls enable row level security;

-- SELECT: cualquier usuario autenticado ve todas las convocatorias.
drop policy if exists opposition_calls_select_authenticated on public.opposition_calls;
create policy opposition_calls_select_authenticated on public.opposition_calls
  for select to authenticated
  using (true);

-- INSERT: solo entrenadores y siempre como autor de la fila.
drop policy if exists opposition_calls_insert_trainer on public.opposition_calls;
create policy opposition_calls_insert_trainer on public.opposition_calls
  for insert to authenticated
  with check (
    created_by = (select auth.uid())
    and exists (
      select 1
      from public.profiles p
      where p.id = (select auth.uid())
        and p.role = 'TRAINER'
    )
  );

-- UPDATE: solo el entrenador creador. El with check impide reasignar la
-- autoría a otro usuario.
drop policy if exists opposition_calls_update_creator on public.opposition_calls;
create policy opposition_calls_update_creator on public.opposition_calls
  for update to authenticated
  using (
    created_by = (select auth.uid())
    and exists (
      select 1
      from public.profiles p
      where p.id = (select auth.uid())
        and p.role = 'TRAINER'
    )
  )
  with check (
    created_by = (select auth.uid())
    and exists (
      select 1
      from public.profiles p
      where p.id = (select auth.uid())
        and p.role = 'TRAINER'
    )
  );

-- DELETE: solo el entrenador creador.
drop policy if exists opposition_calls_delete_creator on public.opposition_calls;
create policy opposition_calls_delete_creator on public.opposition_calls
  for delete to authenticated
  using (
    created_by = (select auth.uid())
    and exists (
      select 1
      from public.profiles p
      where p.id = (select auth.uid())
        and p.role = 'TRAINER'
    )
  );

-- 5. Permisos ------------------------------------------------------------------
-- RLS sigue limitando cada operación; los grants solo abren la puerta a
-- PostgREST. La migración general de grants usa default privileges, así que se
-- revoca explícitamente el acceso anónimo a esta tabla.
revoke all on public.opposition_calls from anon;
grant select, insert, update, delete on public.opposition_calls to authenticated;
grant all on public.opposition_calls to service_role;

-- 6. Verificación rápida -------------------------------------------------------
-- select column_name, data_type, is_nullable
-- from information_schema.columns
-- where table_schema = 'public' and table_name = 'opposition_calls'
-- order by ordinal_position;
--
-- select policyname, cmd from pg_policies
-- where schemaname = 'public' and tablename = 'opposition_calls';
