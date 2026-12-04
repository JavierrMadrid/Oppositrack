-- =============================================================================
-- MIGRATION: plan de entrenamiento por semanas (P-09 / P-10)
-- Fecha: 2026-12-04
-- =============================================================================
-- Anade:
--   1. public.training_plans: plan de un cliente preparado por un entrenador,
--      con fecha de examen, fecha de inicio, duracion y estado
--      DRAFT/PUBLISHED/ARCHIVED.
--   2. public.plan_weeks: semanas del plan, con bloque de periodizacion
--      BASE/BUILD/PEAK/TAPER/EXAM, foco y notas editables.
--   3. public.plan_week_templates: plantillas asignadas a una semana, en orden.
--   4. Un indice unico parcial: como maximo un plan activo (DRAFT o PUBLISHED)
--      por cliente. ARCHIVED no ocupa el hueco.
--   5. RLS: el entrenador autor lee y escribe su plan; el cliente solo lee el
--      plan cuando esta PUBLISHED (prepara P-10). Semanas y plantillas se
--      autorizan a traves del plan.
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: pendiente de aplicar en remoto (se aplica con la CLI de Supabase).
-- =============================================================================

-- 1. Tablas --------------------------------------------------------------------

create table if not exists public.training_plans (
  id uuid primary key default extensions.uuid_generate_v4(),
  client_id uuid not null references public.profiles(id) on delete cascade,
  trainer_id uuid not null references public.profiles(id) on delete cascade,
  name text not null,
  exam_date date not null,
  start_date date not null,
  total_weeks integer not null,
  status text not null default 'DRAFT',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.plan_weeks (
  id uuid primary key default extensions.uuid_generate_v4(),
  plan_id uuid not null references public.training_plans(id) on delete cascade,
  week_number integer not null,
  week_start date not null,
  block_type text not null,
  focus text,
  notes text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.plan_week_templates (
  id uuid primary key default extensions.uuid_generate_v4(),
  plan_week_id uuid not null references public.plan_weeks(id) on delete cascade,
  template_id uuid references public.training_templates(id) on delete set null,
  sort_order integer not null,
  created_at timestamptz not null default now()
);

-- Los checks se anaden aparte para que la migracion tambien sea idempotente si
-- las tablas ya existian sin ellos (create table if not exists no los aplica).
do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.training_plans'::regclass
      and conname = 'training_plans_name_length_check'
  ) then
    alter table public.training_plans
      add constraint training_plans_name_length_check
      check (char_length(name) between 1 and 120);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.training_plans'::regclass
      and conname = 'training_plans_total_weeks_check'
  ) then
    alter table public.training_plans
      add constraint training_plans_total_weeks_check
      check (total_weeks between 1 and 52);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.training_plans'::regclass
      and conname = 'training_plans_status_check'
  ) then
    alter table public.training_plans
      add constraint training_plans_status_check
      check (status in ('DRAFT', 'PUBLISHED', 'ARCHIVED'));
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.training_plans'::regclass
      and conname = 'training_plans_dates_check'
  ) then
    alter table public.training_plans
      add constraint training_plans_dates_check
      check (exam_date > start_date);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.plan_weeks'::regclass
      and conname = 'plan_weeks_week_number_check'
  ) then
    alter table public.plan_weeks
      add constraint plan_weeks_week_number_check
      check (week_number between 1 and 52);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.plan_weeks'::regclass
      and conname = 'plan_weeks_block_type_check'
  ) then
    alter table public.plan_weeks
      add constraint plan_weeks_block_type_check
      check (block_type in ('BASE', 'BUILD', 'PEAK', 'TAPER', 'EXAM'));
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.plan_weeks'::regclass
      and conname = 'plan_weeks_plan_week_key'
  ) then
    alter table public.plan_weeks
      add constraint plan_weeks_plan_week_key unique (plan_id, week_number);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.plan_week_templates'::regclass
      and conname = 'plan_week_templates_sort_order_check'
  ) then
    alter table public.plan_week_templates
      add constraint plan_week_templates_sort_order_check
      check (sort_order >= 0);
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.plan_week_templates'::regclass
      and conname = 'plan_week_templates_week_order_key'
  ) then
    alter table public.plan_week_templates
      add constraint plan_week_templates_week_order_key
      unique (plan_week_id, sort_order);
  end if;
end
$$;

comment on table public.training_plans is
  'Plan de entrenamiento por semanas de un cliente, con autor entrenador (P-09/P-10).';
comment on column public.training_plans.status is
  'DRAFT: borrador editable solo por el entrenador. PUBLISHED: visible para el cliente (P-10). ARCHIVED: historico.';
comment on column public.training_plans.exam_date is
  'Fecha de examen que orienta el plan inverso.';
comment on column public.training_plans.start_date is
  'Lunes de la primera semana del plan.';
comment on table public.plan_weeks is
  'Semana de un plan con su bloque de periodizacion (P-09).';
comment on column public.plan_weeks.block_type is
  'BASE, BUILD, PEAK, TAPER o EXAM.';
comment on table public.plan_week_templates is
  'Plantillas asignadas a una semana del plan, en orden de sesion.';

-- 2. Indices -------------------------------------------------------------------

-- Un unico plan activo por cliente. Los planes ARCHIVED no bloquean crear otro.
create unique index if not exists uq_training_plans_active_client
  on public.training_plans (client_id)
  where status in ('DRAFT', 'PUBLISHED');

create index if not exists idx_training_plans_trainer
  on public.training_plans (trainer_id);

create index if not exists idx_plan_weeks_plan
  on public.plan_weeks (plan_id, week_number);

create index if not exists idx_plan_week_templates_week
  on public.plan_week_templates (plan_week_id, sort_order);

create index if not exists idx_plan_week_templates_template
  on public.plan_week_templates (template_id);

-- 3. Triggers updated_at -------------------------------------------------------
drop trigger if exists update_training_plans_updated_at on public.training_plans;
create trigger update_training_plans_updated_at
  before update on public.training_plans
  for each row
  execute function public.update_updated_at_column();

drop trigger if exists update_plan_weeks_updated_at on public.plan_weeks;
create trigger update_plan_weeks_updated_at
  before update on public.plan_weeks
  for each row
  execute function public.update_updated_at_column();

-- 4. Funciones de autorizacion -------------------------------------------------
-- SECURITY DEFINER para que las politicas de semanas y plantillas no dependan
-- de la RLS de training_plans y puedan reutilizarse sin recursion.

create or replace function public.is_training_plan_trainer(p_plan_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.training_plans
    where id = p_plan_id
      and trainer_id = auth.uid()
  );
$$;

create or replace function public.is_training_plan_published_for_client(p_plan_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.training_plans
    where id = p_plan_id
      and client_id = auth.uid()
      and status = 'PUBLISHED'
  );
$$;

create or replace function public.is_plan_week_trainer(p_week_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.plan_weeks pw
    join public.training_plans tp on tp.id = pw.plan_id
    where pw.id = p_week_id
      and tp.trainer_id = auth.uid()
  );
$$;

create or replace function public.is_plan_week_published_for_client(p_week_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.plan_weeks pw
    join public.training_plans tp on tp.id = pw.plan_id
    where pw.id = p_week_id
      and tp.client_id = auth.uid()
      and tp.status = 'PUBLISHED'
  );
$$;

revoke all on function public.is_training_plan_trainer(uuid) from public;
revoke all on function public.is_training_plan_published_for_client(uuid) from public;
revoke all on function public.is_plan_week_trainer(uuid) from public;
revoke all on function public.is_plan_week_published_for_client(uuid) from public;

grant execute on function public.is_training_plan_trainer(uuid) to authenticated;
grant execute on function public.is_training_plan_published_for_client(uuid) to authenticated;
grant execute on function public.is_plan_week_trainer(uuid) to authenticated;
grant execute on function public.is_plan_week_published_for_client(uuid) to authenticated;

-- 5. RLS -----------------------------------------------------------------------

alter table public.training_plans enable row level security;
alter table public.plan_weeks enable row level security;
alter table public.plan_week_templates enable row level security;

-- 5.1 training_plans
drop policy if exists training_plans_select on public.training_plans;
create policy training_plans_select
  on public.training_plans
  for select to authenticated
  using (
    trainer_id = (select auth.uid())
    or (
      client_id = (select auth.uid())
      and status = 'PUBLISHED'
    )
  );

drop policy if exists training_plans_insert_trainer on public.training_plans;
create policy training_plans_insert_trainer
  on public.training_plans
  for insert to authenticated
  with check (
    trainer_id = (select auth.uid())
    and public.is_trainer_for_client(client_id, (select auth.uid()))
  );

drop policy if exists training_plans_update_trainer on public.training_plans;
create policy training_plans_update_trainer
  on public.training_plans
  for update to authenticated
  using (trainer_id = (select auth.uid()))
  with check (
    trainer_id = (select auth.uid())
    and public.is_trainer_for_client(client_id, (select auth.uid()))
  );

drop policy if exists training_plans_delete_trainer on public.training_plans;
create policy training_plans_delete_trainer
  on public.training_plans
  for delete to authenticated
  using (trainer_id = (select auth.uid()));

-- 5.2 plan_weeks: visibilidad y escritura a traves del plan.
drop policy if exists plan_weeks_select on public.plan_weeks;
create policy plan_weeks_select
  on public.plan_weeks
  for select to authenticated
  using (
    public.is_training_plan_trainer(plan_id)
    or public.is_training_plan_published_for_client(plan_id)
  );

drop policy if exists plan_weeks_insert_trainer on public.plan_weeks;
create policy plan_weeks_insert_trainer
  on public.plan_weeks
  for insert to authenticated
  with check (public.is_training_plan_trainer(plan_id));

drop policy if exists plan_weeks_update_trainer on public.plan_weeks;
create policy plan_weeks_update_trainer
  on public.plan_weeks
  for update to authenticated
  using (public.is_training_plan_trainer(plan_id))
  with check (public.is_training_plan_trainer(plan_id));

drop policy if exists plan_weeks_delete_trainer on public.plan_weeks;
create policy plan_weeks_delete_trainer
  on public.plan_weeks
  for delete to authenticated
  using (public.is_training_plan_trainer(plan_id));

-- 5.3 plan_week_templates: visibilidad y escritura a traves de la semana.
drop policy if exists plan_week_templates_select on public.plan_week_templates;
create policy plan_week_templates_select
  on public.plan_week_templates
  for select to authenticated
  using (
    public.is_plan_week_trainer(plan_week_id)
    or public.is_plan_week_published_for_client(plan_week_id)
  );

drop policy if exists plan_week_templates_insert_trainer on public.plan_week_templates;
create policy plan_week_templates_insert_trainer
  on public.plan_week_templates
  for insert to authenticated
  with check (public.is_plan_week_trainer(plan_week_id));

drop policy if exists plan_week_templates_update_trainer on public.plan_week_templates;
create policy plan_week_templates_update_trainer
  on public.plan_week_templates
  for update to authenticated
  using (public.is_plan_week_trainer(plan_week_id))
  with check (public.is_plan_week_trainer(plan_week_id));

drop policy if exists plan_week_templates_delete_trainer on public.plan_week_templates;
create policy plan_week_templates_delete_trainer
  on public.plan_week_templates
  for delete to authenticated
  using (public.is_plan_week_trainer(plan_week_id));

-- 6. Permisos ------------------------------------------------------------------
-- RLS sigue limitando cada operacion; los grants solo abren la puerta a
-- PostgREST. Se revoca el acceso anonimo a las tres tablas.
revoke all on public.training_plans from anon;
revoke all on public.plan_weeks from anon;
revoke all on public.plan_week_templates from anon;

grant select, insert, update, delete on public.training_plans to authenticated;
grant select, insert, update, delete on public.plan_weeks to authenticated;
grant select, insert, update, delete on public.plan_week_templates to authenticated;

grant all on public.training_plans to service_role;
grant all on public.plan_weeks to service_role;
grant all on public.plan_week_templates to service_role;

-- 7. Verificacion rapida -------------------------------------------------------
-- select column_name, data_type, is_nullable
-- from information_schema.columns
-- where table_schema = 'public' and table_name = 'training_plans'
-- order by ordinal_position;
--
-- select conname, pg_get_constraintdef(oid)
-- from pg_constraint
-- where conrelid = 'public.training_plans'::regclass;
--
-- select indexname, indexdef from pg_indexes
-- where schemaname = 'public' and tablename = 'training_plans';
--
-- select policyname, cmd from pg_policies
-- where schemaname = 'public' and tablename = 'training_plans';
