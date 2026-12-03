-- =============================================================================
-- MIGRATION: fecha de examen y objetivos personales por prueba (F-01, F-02)
-- Fecha: 2026-12-02
-- =============================================================================
-- Añade:
--   1. profiles.exam_date (F-01): fecha de la convocatoria/examen del cliente.
--   2. public.test_goals (F-02): una marca personal por cliente y prueba.
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: aplicada al proyecto Supabase remoto el 2026-12-02.
-- =============================================================================

-- 1. profiles.exam_date -------------------------------------------------------
alter table public.profiles
  add column if not exists exam_date date;

comment on column public.profiles.exam_date is
  'Fecha de examen/convocatoria del cliente. NULL si no está configurada.';

-- 2. test_goals ---------------------------------------------------------------
-- Una sola marca personal por (cliente, prueba). Las marcas mínima y soñada
-- quedan fuera del alcance de esta migración.
create table if not exists public.test_goals (
  id uuid primary key default gen_random_uuid(),
  client_id uuid not null references public.profiles(id) on delete cascade,
  physical_test_id uuid not null references public.physical_tests(id) on delete cascade,
  target_value double precision not null check (target_value > 0),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint test_goals_client_id_physical_test_id_key
    unique (client_id, physical_test_id)
);

-- El único (client_id, physical_test_id) ya cubre las búsquedas por cliente.
create index if not exists idx_test_goals_physical_test_id
  on public.test_goals(physical_test_id);

comment on table public.test_goals is
  'Objetivo personal (marca única) de un cliente para una prueba física.';

-- Trigger de updated_at reutilizando la función existente del setup.
drop trigger if exists update_test_goals_updated_at on public.test_goals;
create trigger update_test_goals_updated_at
  before update on public.test_goals
  for each row
  execute function public.update_updated_at_column();

-- 3. RLS ----------------------------------------------------------------------
alter table public.test_goals enable row level security;

-- Cliente propietario ---------------------------------------------------------
drop policy if exists test_goals_select_own on public.test_goals;
create policy test_goals_select_own on public.test_goals
  for select to authenticated
  using (client_id = (select auth.uid()));

drop policy if exists test_goals_insert_own on public.test_goals;
create policy test_goals_insert_own on public.test_goals
  for insert to authenticated
  with check (client_id = (select auth.uid()));

drop policy if exists test_goals_update_own on public.test_goals;
create policy test_goals_update_own on public.test_goals
  for update to authenticated
  using (client_id = (select auth.uid()))
  with check (client_id = (select auth.uid()));

drop policy if exists test_goals_delete_own on public.test_goals;
create policy test_goals_delete_own on public.test_goals
  for delete to authenticated
  using (client_id = (select auth.uid()));

-- Entrenador del cliente (solo lectura) ---------------------------------------
drop policy if exists test_goals_select_trainer on public.test_goals;
create policy test_goals_select_trainer on public.test_goals
  for select to authenticated
  using (
    exists (
      select 1
      from public.profiles p
      where p.id = test_goals.client_id
        and p.trainer_id = (select auth.uid())
    )
  );

-- 4. Permisos -----------------------------------------------------------------
grant select, insert, update, delete on public.test_goals to authenticated;
