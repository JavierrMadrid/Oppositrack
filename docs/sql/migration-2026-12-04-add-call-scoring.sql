-- =============================================================================
-- MIGRATION: baremo de una convocatoria (P-13)
-- Fecha: 2026-12-04
-- =============================================================================
-- Anade:
--   1. public.opposition_call_scores: cortes y coeficientes por prueba fisica,
--      genero (MALE/FEMALE/ALL) y banda de edad opcional, con fuente y fecha
--      de la fuente. P-14 los usara para la nota estimada.
--   2. CHECKs de genero, rango de edad, corte/coeficiente no negativos y
--      max_points > 0 cuando existe.
--   3. Indice por call_id (consulta principal) y por physical_test_id (FK).
--   4. RLS: cualquier autenticado lee; solo el entrenador creador de la
--      convocatoria inserta, actualiza y borra.
--   5. Trigger updated_at reutilizando public.update_updated_at_column().
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: se aplica en remoto tras crear este archivo.
-- =============================================================================

-- 1. Tabla ---------------------------------------------------------------------
create table if not exists public.opposition_call_scores (
  id uuid primary key default gen_random_uuid(),
  call_id uuid not null references public.opposition_calls(id) on delete cascade,
  physical_test_id uuid not null references public.physical_tests(id),
  gender text not null default 'ALL',
  age_min integer,
  age_max integer,
  cut_value numeric not null,
  coefficient numeric not null,
  max_points numeric,
  source text,
  source_date date,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- Los checks se anaden aparte para que la migracion tambien sea idempotente si
-- la tabla ya existia sin ellos (create table if not exists no los aplica).
do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.opposition_call_scores'::regclass
      and conname = 'opposition_call_scores_gender_check'
  ) then
    alter table public.opposition_call_scores
      add constraint opposition_call_scores_gender_check
      check (gender in ('MALE', 'FEMALE', 'ALL'));
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.opposition_call_scores'::regclass
      and conname = 'opposition_call_scores_age_range_check'
  ) then
    alter table public.opposition_call_scores
      add constraint opposition_call_scores_age_range_check
      check (
        age_min is null
        or age_max is null
        or age_min <= age_max
      );
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.opposition_call_scores'::regclass
      and conname = 'opposition_call_scores_non_negative_check'
  ) then
    alter table public.opposition_call_scores
      add constraint opposition_call_scores_non_negative_check
      check (cut_value >= 0 and coefficient >= 0);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.opposition_call_scores'::regclass
      and conname = 'opposition_call_scores_max_points_check'
  ) then
    alter table public.opposition_call_scores
      add constraint opposition_call_scores_max_points_check
      check (max_points is null or max_points > 0);
  end if;
end
$$;

comment on table public.opposition_call_scores is
  'Cortes y coeficientes de una convocatoria por prueba, genero y banda de edad (P-13).';
comment on column public.opposition_call_scores.call_id is
  'Convocatoria a la que pertenece el baremo. Borrado en cascada.';
comment on column public.opposition_call_scores.physical_test_id is
  'Prueba fisica de la oposicion de la convocatoria.';
comment on column public.opposition_call_scores.gender is
  'MALE, FEMALE o ALL (se aplica cuando no hay fila exacta).';
comment on column public.opposition_call_scores.age_min is
  'Edad minima inclusiva de la banda. NULL = sin limite inferior.';
comment on column public.opposition_call_scores.age_max is
  'Edad maxima inclusiva de la banda. NULL = sin limite superior.';
comment on column public.opposition_call_scores.cut_value is
  'Marca de corte de la prueba en su unidad base.';
comment on column public.opposition_call_scores.coefficient is
  'Coeficiente para convertir la marca en puntos.';
comment on column public.opposition_call_scores.max_points is
  'Tope de puntos de la prueba, si existe.';
comment on column public.opposition_call_scores.source is
  'Fuente del baremo (BOE, boletin, web oficial).';

-- 2. Indices -------------------------------------------------------------------
-- Consulta principal: baremo completo de una convocatoria.
create index if not exists idx_opposition_call_scores_call
  on public.opposition_call_scores (call_id);

-- FK physical_test_id y futuras consultas por prueba.
create index if not exists idx_opposition_call_scores_test
  on public.opposition_call_scores (physical_test_id);

-- 3. Trigger updated_at --------------------------------------------------------
drop trigger if exists update_opposition_call_scores_updated_at
  on public.opposition_call_scores;
create trigger update_opposition_call_scores_updated_at
  before update on public.opposition_call_scores
  for each row
  execute function public.update_updated_at_column();

-- 4. RLS -----------------------------------------------------------------------
alter table public.opposition_call_scores enable row level security;

-- SELECT: cualquier usuario autenticado lee el baremo (el cliente lo necesita
-- para la nota estimada de P-14).
drop policy if exists opposition_call_scores_select_authenticated
  on public.opposition_call_scores;
create policy opposition_call_scores_select_authenticated
  on public.opposition_call_scores
  for select to authenticated
  using (true);

-- INSERT: solo el entrenador creador de la convocatoria.
drop policy if exists opposition_call_scores_insert_creator
  on public.opposition_call_scores;
create policy opposition_call_scores_insert_creator
  on public.opposition_call_scores
  for insert to authenticated
  with check (
    exists (
      select 1
      from public.opposition_calls c
      where c.id = call_id
        and c.created_by = (select auth.uid())
    )
  );

-- UPDATE: solo el entrenador creador; la convocatoria no puede cambiar a otra
-- que no le pertenezca.
drop policy if exists opposition_call_scores_update_creator
  on public.opposition_call_scores;
create policy opposition_call_scores_update_creator
  on public.opposition_call_scores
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

-- DELETE: solo el entrenador creador.
drop policy if exists opposition_call_scores_delete_creator
  on public.opposition_call_scores;
create policy opposition_call_scores_delete_creator
  on public.opposition_call_scores
  for delete to authenticated
  using (
    exists (
      select 1
      from public.opposition_calls c
      where c.id = call_id
        and c.created_by = (select auth.uid())
    )
  );

-- 5. Permisos ------------------------------------------------------------------
revoke all on public.opposition_call_scores from anon;
grant select, insert, update, delete on public.opposition_call_scores to authenticated;
grant all on public.opposition_call_scores to service_role;

-- 6. Verificacion rapida -------------------------------------------------------
-- select column_name, data_type, is_nullable
-- from information_schema.columns
-- where table_schema = 'public' and table_name = 'opposition_call_scores'
-- order by ordinal_position;
--
-- select conname, pg_get_constraintdef(oid)
-- from pg_constraint
-- where conrelid = 'public.opposition_call_scores'::regclass;
--
-- select indexname, indexdef from pg_indexes
-- where schemaname = 'public' and tablename = 'opposition_call_scores';
--
-- select policyname, cmd from pg_policies
-- where schemaname = 'public' and tablename = 'opposition_call_scores';
