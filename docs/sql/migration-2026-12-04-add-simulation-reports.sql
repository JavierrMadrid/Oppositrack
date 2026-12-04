-- =============================================================================
-- MIGRATION: informe post-simulacro y prioridades (P-15)
-- Fecha: 2026-12-04
-- =============================================================================
-- Anade:
--   1. public.simulation_reports: un informe por simulacro completo, con el
--      cliente, el entrenador autor, la convocatoria usada, estado DRAFT/SIGNED
--      y datos de la firma.
--   2. public.simulation_priorities: hasta dos prioridades ordenadas por
--      informe, con prueba fisica, textos, objetivo y el entrenamiento creado
--      al convertirla.
--   3. Indices y un informe unico por simulation_group_id (idempotencia de la
--      generacion).
--   4. Funciones SECURITY DEFINER is_simulation_report_trainer y
--      is_simulation_report_client para autorizar las prioridades a traves del
--      informe sin recursion.
--   5. RLS: el entrenador del cliente (personal o de grupo) lee y escribe; el
--      cliente solo lee el informe y sus prioridades cuando esta SIGNED.
--      Se amplian profiles_select y trainings_select con el entrenador de
--      grupo, necesario para resolver el perfil y el simulacro del cliente.
--   6. Grants para authenticated y service_role; anon sin acceso.
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: se aplica en remoto tras crear este archivo.
-- =============================================================================

-- 1. Informe -------------------------------------------------------------------
create table if not exists public.simulation_reports (
  id uuid primary key default gen_random_uuid(),
  simulation_group_id text not null,
  client_id uuid not null references public.profiles(id) on delete cascade,
  trainer_id uuid not null references public.profiles(id) on delete cascade,
  call_id uuid references public.opposition_calls(id) on delete set null,
  status text not null default 'DRAFT',
  created_at timestamptz not null default now(),
  signed_at timestamptz,
  signed_by uuid references public.profiles(id) on delete set null
);

do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.simulation_reports'::regclass
      and conname = 'simulation_reports_status_check'
  ) then
    alter table public.simulation_reports
      add constraint simulation_reports_status_check
      check (status in ('DRAFT', 'SIGNED'));
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.simulation_reports'::regclass
      and conname = 'simulation_reports_group_not_blank_check'
  ) then
    alter table public.simulation_reports
      add constraint simulation_reports_group_not_blank_check
      check (length(trim(simulation_group_id)) > 0);
  end if;
end
$$;

comment on table public.simulation_reports is
  'Informe post-simulacro firmado por el entrenador (P-15).';
comment on column public.simulation_reports.simulation_group_id is
  'Identificador del simulacro completo (trainings.simulation_group_id).';
comment on column public.simulation_reports.call_id is
  'Convocatoria cuyo baremo se uso para las prioridades; nullable.';
comment on column public.simulation_reports.status is
  'DRAFT (solo entrenador) o SIGNED (visible para el cliente).';
comment on column public.simulation_reports.signed_by is
  'Entrenador que firmo el informe; normalmente coincide con trainer_id.';

-- 2. Prioridades ---------------------------------------------------------------
create table if not exists public.simulation_priorities (
  id uuid primary key default gen_random_uuid(),
  report_id uuid not null references public.simulation_reports(id) on delete cascade,
  physical_test_id uuid not null references public.physical_tests(id),
  title text not null,
  reason text not null,
  suggested_action text not null,
  target_value numeric,
  sort_order integer not null default 0,
  converted_training_id uuid references public.trainings(id) on delete set null,
  created_at timestamptz not null default now()
);

do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.simulation_priorities'::regclass
      and conname = 'simulation_priorities_sort_order_check'
  ) then
    alter table public.simulation_priorities
      add constraint simulation_priorities_sort_order_check
      check (sort_order >= 0);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.simulation_priorities'::regclass
      and conname = 'simulation_priorities_report_sort_key'
  ) then
    alter table public.simulation_priorities
      add constraint simulation_priorities_report_sort_key
      unique (report_id, sort_order);
  end if;
end
$$;

comment on table public.simulation_priorities is
  'Prioridades del informe post-simulacro, ordenadas y convertibles en entrenamientos (P-15).';
comment on column public.simulation_priorities.target_value is
  'Objetivo real de la prioridad (normalmente el corte); null si no hay baremo.';
comment on column public.simulation_priorities.converted_training_id is
  'Entrenamiento creado al convertir la prioridad; null mientras siga pendiente.';

-- 3. Indices -------------------------------------------------------------------
-- Un solo informe por simulacro: generation idempotente ante reintentos.
create unique index if not exists simulation_reports_group_key
  on public.simulation_reports (simulation_group_id);

create index if not exists idx_simulation_reports_client
  on public.simulation_reports (client_id);

create index if not exists idx_simulation_reports_trainer
  on public.simulation_reports (trainer_id);

create index if not exists idx_simulation_reports_call
  on public.simulation_reports (call_id);

-- La unique (report_id, sort_order) ya crea el indice principal del informe.
create index if not exists idx_simulation_priorities_test
  on public.simulation_priorities (physical_test_id);

create index if not exists idx_simulation_priorities_training
  on public.simulation_priorities (converted_training_id);

-- 4. Funciones de autorizacion -------------------------------------------------
-- La relacion entrenador-cliente se reutiliza de la migracion de RLS sin
-- recursion. Ambas funciones son SECURITY DEFINER para que las prioridades
-- puedan consultar el informe sin quedar atrapadas por su propia RLS.
create or replace function public.is_simulation_report_trainer(p_report_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.simulation_reports r
    where r.id = p_report_id
      and (
        public.is_trainer_of_client(r.client_id)
        or public.is_trainer_of_group_client(r.client_id)
      )
  );
$$;

create or replace function public.is_simulation_report_client(p_report_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.simulation_reports r
    where r.id = p_report_id
      and r.status = 'SIGNED'
      and r.client_id = auth.uid()
  );
$$;

revoke all on function public.is_simulation_report_trainer(uuid) from public;
revoke all on function public.is_simulation_report_client(uuid) from public;
grant execute on function public.is_simulation_report_trainer(uuid) to authenticated;
grant execute on function public.is_simulation_report_client(uuid) to authenticated;

-- 5. RLS -----------------------------------------------------------------------
alter table public.simulation_reports enable row level security;
alter table public.simulation_priorities enable row level security;

-- SELECT informe: el entrenador autor, el entrenador del cliente (personal o de
-- grupo) y el cliente cuando el informe esta SIGNED.
drop policy if exists simulation_reports_select on public.simulation_reports;
create policy simulation_reports_select on public.simulation_reports
  for select to authenticated
  using (
    trainer_id = (select auth.uid())
    or (status = 'SIGNED' and client_id = (select auth.uid()))
    or public.is_trainer_of_client(client_id)
    or public.is_trainer_of_group_client(client_id)
  );

-- INSERT: solo un entrenador del cliente y siempre como autor de la fila.
drop policy if exists simulation_reports_insert_trainer on public.simulation_reports;
create policy simulation_reports_insert_trainer on public.simulation_reports
  for insert to authenticated
  with check (
    trainer_id = (select auth.uid())
    and (
      public.is_trainer_of_client(client_id)
      or public.is_trainer_of_group_client(client_id)
    )
  );

-- UPDATE/DELETE: solo el entrenador del cliente.
drop policy if exists simulation_reports_update_trainer on public.simulation_reports;
create policy simulation_reports_update_trainer on public.simulation_reports
  for update to authenticated
  using (public.is_simulation_report_trainer(id))
  with check (public.is_simulation_report_trainer(id));

drop policy if exists simulation_reports_delete_trainer on public.simulation_reports;
create policy simulation_reports_delete_trainer on public.simulation_reports
  for delete to authenticated
  using (public.is_simulation_report_trainer(id));

-- SELECT prioridades: entrenador del cliente o cliente con informe SIGNED.
drop policy if exists simulation_priorities_select on public.simulation_priorities;
create policy simulation_priorities_select on public.simulation_priorities
  for select to authenticated
  using (
    public.is_simulation_report_trainer(report_id)
    or public.is_simulation_report_client(report_id)
  );

-- INSERT/UPDATE/DELETE: solo el entrenador del cliente.
drop policy if exists simulation_priorities_insert_trainer on public.simulation_priorities;
create policy simulation_priorities_insert_trainer on public.simulation_priorities
  for insert to authenticated
  with check (public.is_simulation_report_trainer(report_id));

drop policy if exists simulation_priorities_update_trainer on public.simulation_priorities;
create policy simulation_priorities_update_trainer on public.simulation_priorities
  for update to authenticated
  using (public.is_simulation_report_trainer(report_id))
  with check (public.is_simulation_report_trainer(report_id));

drop policy if exists simulation_priorities_delete_trainer on public.simulation_priorities;
create policy simulation_priorities_delete_trainer on public.simulation_priorities
  for delete to authenticated
  using (public.is_simulation_report_trainer(report_id));

-- 5.b Lectura del cliente para el entrenador de grupo ------------------------
-- P-15 necesita resolver genero, edad y oposicion del cliente, y localizar sus
-- entrenamientos de simulacro. La politica anterior de profiles solo permitia
-- al entrenador personal; se alinea con test_results y el resto de politicas de
-- grupo para que "entrenador del cliente (personal o grupo)" sea real.
drop policy if exists profiles_select on public.profiles;
create policy profiles_select on public.profiles
  for select to authenticated
  using (
    id = (select auth.uid())
    or trainer_id = (select auth.uid())
    or role = 'TRAINER'
    or public.is_trainer_of_group_client(id)
  );

drop policy if exists trainings_select on public.trainings;
create policy trainings_select on public.trainings
  for select to authenticated
  using (
    client_id = (select auth.uid())
    or trainer_id = (select auth.uid())
    or public.is_trainer_of_client(client_id)
    or public.is_trainer_of_group_client(client_id)
  );

-- 6. Permisos ------------------------------------------------------------------
revoke all on public.simulation_reports from anon;
revoke all on public.simulation_priorities from anon;
grant select, insert, update, delete on public.simulation_reports to authenticated;
grant select, insert, update, delete on public.simulation_priorities to authenticated;
grant all on public.simulation_reports to service_role;
grant all on public.simulation_priorities to service_role;

-- 7. Verificacion rapida -------------------------------------------------------
-- select table_name from information_schema.tables
-- where table_schema = 'public' and table_name like 'simulation_%'
-- order by table_name;
--
-- select conname, pg_get_constraintdef(oid)
-- from pg_constraint
-- where conrelid in (
--   'public.simulation_reports'::regclass,
--   'public.simulation_priorities'::regclass
-- );
--
-- select policyname, cmd from pg_policies
-- where schemaname = 'public' and tablename like 'simulation_%'
-- order by tablename, policyname;
