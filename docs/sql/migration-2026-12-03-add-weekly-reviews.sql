-- =============================================================================
-- MIGRATION: estado de revision semanal (P-05)
-- Fecha: 2026-12-03
-- =============================================================================
-- Anade:
--   1. public.weekly_reviews: una fila por cliente y semana ISO. El entrenador
--      marca la semana como revisada y el cliente la lee en Inicio.
--   2. Unicidad (client_id, week_start) e indices por entrenador y semana.
--   3. RLS: el cliente lee sus revisiones; el entrenador del cliente (directo o
--      via grupo) lee, marca y desmarca.
--   4. Trigger updated_at reutilizando public.update_updated_at_column().
--
-- Semana ISO: lunes como primer dia. week_start siempre es un lunes; el
-- cliente lo calcula en dominio (weekStartOf) y la base solo lo guarda.
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: aplicada al proyecto Supabase remoto el 2026-12-03 con la CLI.
-- =============================================================================

-- 1. Tabla ---------------------------------------------------------------------
create table if not exists public.weekly_reviews (
  id uuid primary key default extensions.uuid_generate_v4(),
  client_id uuid not null references public.profiles(id) on delete cascade,
  trainer_id uuid not null references public.profiles(id) on delete cascade,
  week_start date not null,
  reviewed_at timestamptz not null default now(),
  notes text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- La unicidad se anade aparte para que la migracion tambien sea idempotente si
-- la tabla ya existia sin la constraint (create table if not exists no la aplica).
do $$
begin
  if not exists (
    select 1
    from pg_constraint
    where conrelid = 'public.weekly_reviews'::regclass
      and conname = 'weekly_reviews_client_week_key'
  ) then
    alter table public.weekly_reviews
      add constraint weekly_reviews_client_week_key unique (client_id, week_start);
  end if;
end
$$;

comment on table public.weekly_reviews is
  'Revision semanal del entrenador sobre un cliente (P-05). Una fila por cliente y semana ISO.';
comment on column public.weekly_reviews.week_start is
  'Lunes de la semana ISO revisada (fecha local Europe/Madrid).';
comment on column public.weekly_reviews.reviewed_at is
  'Momento en que el entrenador marco la semana como revisada.';
comment on column public.weekly_reviews.notes is
  'Notas opcionales del entrenador para esa semana.';

-- 2. Indices -------------------------------------------------------------------
-- La constraint unique ya crea el indice (client_id, week_start), que cubre la
-- consulta principal del cliente y el upsert. Falta el acceso por entrenador.
create index if not exists idx_weekly_reviews_trainer_week
  on public.weekly_reviews (trainer_id, week_start);

-- 3. Trigger updated_at --------------------------------------------------------
drop trigger if exists update_weekly_reviews_updated_at on public.weekly_reviews;
create trigger update_weekly_reviews_updated_at
  before update on public.weekly_reviews
  for each row
  execute function public.update_updated_at_column();

-- 4. RLS -----------------------------------------------------------------------
alter table public.weekly_reviews enable row level security;

-- SELECT: el cliente ve sus semanas; el entrenador ve las que ha marcado.
drop policy if exists weekly_reviews_select_participants on public.weekly_reviews;
create policy weekly_reviews_select_participants on public.weekly_reviews
  for select to authenticated
  using (
    client_id = (select auth.uid())
    or trainer_id = (select auth.uid())
  );

-- INSERT: solo el propio entrenador y solo si es el entrenador personal del
-- cliente (profiles.trainer_id via is_trainer_of_client) o entrenador de alguno
-- de sus grupos (is_trainer_of_group_client). Ambas funciones son SECURITY
-- DEFINER y ya existen desde migration-2026-12-02-fix-rls-recursion.sql.
drop policy if exists weekly_reviews_insert_trainer on public.weekly_reviews;
create policy weekly_reviews_insert_trainer on public.weekly_reviews
  for insert to authenticated
  with check (
    trainer_id = (select auth.uid())
    and (
      public.is_trainer_of_client(client_id)
      or public.is_trainer_of_group_client(client_id)
    )
  );

-- UPDATE: mismo criterio que el insert, aplicado a la fila anterior y a la
-- nueva. Permite el upsert que refresca reviewed_at y notes.
drop policy if exists weekly_reviews_update_trainer on public.weekly_reviews;
create policy weekly_reviews_update_trainer on public.weekly_reviews
  for update to authenticated
  using (
    trainer_id = (select auth.uid())
    and (
      public.is_trainer_of_client(client_id)
      or public.is_trainer_of_group_client(client_id)
    )
  )
  with check (
    trainer_id = (select auth.uid())
    and (
      public.is_trainer_of_client(client_id)
      or public.is_trainer_of_group_client(client_id)
    )
  );

-- DELETE: solo el entrenador autor de la revision.
drop policy if exists weekly_reviews_delete_trainer on public.weekly_reviews;
create policy weekly_reviews_delete_trainer on public.weekly_reviews
  for delete to authenticated
  using (
    trainer_id = (select auth.uid())
  );

-- 5. Permisos ------------------------------------------------------------------
-- RLS sigue limitando cada operacion; los grants solo abren la puerta a
-- PostgREST. Se revoca el acceso anonimo a esta tabla.
revoke all on public.weekly_reviews from anon;
grant select, insert, update, delete on public.weekly_reviews to authenticated;
grant all on public.weekly_reviews to service_role;

-- 6. Verificacion rapida -------------------------------------------------------
-- select column_name, data_type, is_nullable
-- from information_schema.columns
-- where table_schema = 'public' and table_name = 'weekly_reviews'
-- order by ordinal_position;
--
-- select policyname, cmd from pg_policies
-- where schemaname = 'public' and tablename = 'weekly_reviews';
