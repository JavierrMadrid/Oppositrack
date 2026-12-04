-- =============================================================================
-- MIGRATION: retos colectivos de grupo (P-18)
-- Fecha: 2026-12-04
-- =============================================================================
-- Anade:
--   1. public.group_challenges: reto de participacion de un grupo con objetivo
--      de entrenamientos y ventana de fechas inclusiva.
--   2. CHECKs de titulo 1..120, descripcion <= 500, objetivo > 0 y
--      end_date >= start_date.
--   3. Indice (group_id, end_date) para resolver el reto vigente y un indice
--      por created_by.
--   4. Trigger updated_at.
--   5. RLS: el entrenador del grupo o un miembro ACTIVO lee; solo el entrenador
--      del grupo crea, actualiza y borra.
--
-- No hay ranking de marcas: el reto solo cuenta miembros distintos con algun
-- entrenamiento COMPLETED dentro de [start_date, end_date].
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: pendiente de aplicar en remoto (se aplica con la CLI de Supabase).
-- =============================================================================

-- 1. Tabla ---------------------------------------------------------------------
create table if not exists public.group_challenges (
  id uuid primary key default extensions.uuid_generate_v4(),
  group_id uuid not null references public.trainer_groups(id) on delete cascade,
  title text not null,
  description text,
  target_trainings integer not null,
  start_date date not null,
  end_date date not null,
  created_by uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- Los checks se anaden aparte para que la migracion tambien sea idempotente si
-- la tabla ya existia sin ellos (create table if not exists no los aplica).
do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.group_challenges'::regclass
      and conname = 'group_challenges_title_length_check'
  ) then
    alter table public.group_challenges
      add constraint group_challenges_title_length_check
      check (char_length(title) between 1 and 120);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.group_challenges'::regclass
      and conname = 'group_challenges_description_length_check'
  ) then
    alter table public.group_challenges
      add constraint group_challenges_description_length_check
      check (description is null or char_length(description) <= 500);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.group_challenges'::regclass
      and conname = 'group_challenges_target_trainings_check'
  ) then
    alter table public.group_challenges
      add constraint group_challenges_target_trainings_check
      check (target_trainings > 0);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.group_challenges'::regclass
      and conname = 'group_challenges_dates_check'
  ) then
    alter table public.group_challenges
      add constraint group_challenges_dates_check
      check (end_date >= start_date);
  end if;
end
$$;

comment on table public.group_challenges is
  'Reto colectivo de participacion de un grupo: entrenamientos completados por sus miembros en una ventana (P-18).';
comment on column public.group_challenges.target_trainings is
  'Objetivo de miembros distintos con al menos un entrenamiento COMPLETED dentro de la ventana.';
comment on column public.group_challenges.start_date is
  'Primer dia de la ventana, inclusive, en fecha local Europe/Madrid.';
comment on column public.group_challenges.end_date is
  'Ultimo dia de la ventana, inclusive; nunca anterior a start_date.';
comment on column public.group_challenges.created_by is
  'Entrenador del grupo que creo el reto.';

-- 2. Indices -------------------------------------------------------------------
-- Resolucion del reto vigente por grupo y fecha.
create index if not exists idx_group_challenges_group_end
  on public.group_challenges (group_id, end_date);

create index if not exists idx_group_challenges_created_by
  on public.group_challenges (created_by);

-- 3. Trigger updated_at --------------------------------------------------------
drop trigger if exists update_group_challenges_updated_at
  on public.group_challenges;
create trigger update_group_challenges_updated_at
  before update on public.group_challenges
  for each row
  execute function public.update_updated_at_column();

-- 4. RLS -----------------------------------------------------------------------
alter table public.group_challenges enable row level security;

-- SELECT: el entrenador del grupo o un miembro ACTIVO del grupo.
drop policy if exists group_challenges_select on public.group_challenges;
create policy group_challenges_select
  on public.group_challenges
  for select to authenticated
  using (
    public.is_group_trainer(group_id)
    or public.is_active_group_member(group_id)
  );

-- INSERT: solo el entrenador del grupo y con el autor de la sesion.
drop policy if exists group_challenges_insert_trainer on public.group_challenges;
create policy group_challenges_insert_trainer
  on public.group_challenges
  for insert to authenticated
  with check (
    created_by = (select auth.uid())
    and public.is_group_trainer(group_id)
  );

-- UPDATE: solo el entrenador del grupo; el destino sigue siendo suyo.
drop policy if exists group_challenges_update_trainer on public.group_challenges;
create policy group_challenges_update_trainer
  on public.group_challenges
  for update to authenticated
  using (public.is_group_trainer(group_id))
  with check (public.is_group_trainer(group_id));

-- DELETE: solo el entrenador del grupo.
drop policy if exists group_challenges_delete_trainer on public.group_challenges;
create policy group_challenges_delete_trainer
  on public.group_challenges
  for delete to authenticated
  using (public.is_group_trainer(group_id));

-- 5. Permisos ------------------------------------------------------------------
revoke all on public.group_challenges from anon;
grant select, insert, update, delete on public.group_challenges to authenticated;
grant all on public.group_challenges to service_role;

-- 6. Verificacion rapida -------------------------------------------------------
-- select column_name, data_type, is_nullable
-- from information_schema.columns
-- where table_schema = 'public' and table_name = 'group_challenges'
-- order by ordinal_position;
--
-- select conname, pg_get_constraintdef(oid)
-- from pg_constraint
-- where conrelid = 'public.group_challenges'::regclass;
--
-- select indexname, indexdef from pg_indexes
-- where schemaname = 'public' and tablename = 'group_challenges';
--
-- select policyname, cmd from pg_policies
-- where schemaname = 'public' and tablename = 'group_challenges';
