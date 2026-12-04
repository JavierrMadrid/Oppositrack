-- =============================================================================
-- MIGRATION: progreso persistente de retos de grupo (P-19)
-- Fecha: 2026-12-04
-- =============================================================================
-- Anade:
--   1. public.group_challenge_progress: avance por reto y cliente, persistido
--      en servidor para que el pulso no tenga que recalcular desde trainings.
--   2. RLS de lectura para el entrenador del grupo o un miembro ACTIVO. Nadie
--      escribe desde el cliente: solo el trigger y las funciones SECURITY
--      DEFINER pueden insertar o actualizar filas.
--   3. Trigger on_training_completed_for_challenge sobre trainings: cuando una
--      training pasa a COMPLETED y tiene group_id, suma 1 al progreso del
--      cliente en los retos activos del grupo (fecha local Europe/Madrid). Al
--      alcanzar el objetivo inserta una notificacion CHALLENGE_COMPLETED a los
--      miembros ACTIVOS, con related_entity_id = group_id.
--   4. Backfill del progreso desde los trainings COMPLETED que ya existian.
--   5. get_group_pulse lee current_trainings como la suma del progreso
--      persistido, manteniendo los contadores de miembros y de hoy.
--   6. CHECK de reto semanal (end_date = start_date + 6) para altas nuevas.
--
-- Regla semanal (P-19): un reto dura exactamente 7 dias. El CHECK se anade
-- NOT VALID para no romper retos creados con la regla antigua de P-18; las
-- filas nuevas si se validan. El no solapamiento se comprueba ademas en
-- CreateGroupChallengeUseCase antes de insertar: con ventanas arbitrarias no
-- existe un indice unico parcial que lo garantice.
--
-- Doble conteo: el trigger solo actua cuando OLD.status <> 'COMPLETED'. Una
-- segunda actualizacion de la misma training no vuelve a sumar.
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- =============================================================================

begin;

-- 1. Tabla de progreso ---------------------------------------------------------
create table if not exists public.group_challenge_progress (
  id uuid primary key default extensions.uuid_generate_v4(),
  challenge_id uuid not null references public.group_challenges(id) on delete cascade,
  client_id uuid not null references public.profiles(id) on delete cascade,
  completed_trainings integer not null default 0,
  updated_at timestamptz not null default now(),
  constraint group_challenge_progress_challenge_client_key
    unique (challenge_id, client_id)
);

-- Checks y nombres estables aunque la tabla ya existiera sin ellos.
do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.group_challenge_progress'::regclass
      and conname = 'group_challenge_progress_completed_check'
  ) then
    alter table public.group_challenge_progress
      add constraint group_challenge_progress_completed_check
      check (completed_trainings >= 0);
  end if;
end
$$;

comment on table public.group_challenge_progress is
  'Progreso persistido de un reto de grupo por cliente (P-19): entrenamientos COMPLETED contados dentro de la ventana del reto.';
comment on column public.group_challenge_progress.completed_trainings is
  'Entrenamientos completados por el cliente dentro de la ventana del reto. Solo lo modifican el trigger y funciones SECURITY DEFINER.';
comment on column public.group_challenge_progress.updated_at is
  'Ultima vez que el trigger incremento el progreso.';

-- 2. Indices -------------------------------------------------------------------
-- El unico (challenge_id, client_id) ya sirve para resolver por reto; se deja
-- tambien el indice explicito pedido por el contrato.
create index if not exists idx_group_challenge_progress_challenge
  on public.group_challenge_progress (challenge_id);

create index if not exists idx_group_challenge_progress_client
  on public.group_challenge_progress (client_id);

-- 3. Trigger updated_at --------------------------------------------------------
drop trigger if exists update_group_challenge_progress_updated_at
  on public.group_challenge_progress;
create trigger update_group_challenge_progress_updated_at
  before update on public.group_challenge_progress
  for each row
  execute function public.update_updated_at_column();

-- 4. Pertenencia al reto -------------------------------------------------------
-- SECURITY DEFINER para no depender de la RLS de group_challenges dentro de la
-- politica de group_challenge_progress.
create or replace function public.can_view_group_challenge_progress(
  p_challenge_id uuid
)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.group_challenges gc
    where gc.id = p_challenge_id
      and (
        public.is_group_trainer(gc.group_id)
        or public.is_active_group_member(gc.group_id)
      )
  );
$$;

revoke all on function public.can_view_group_challenge_progress(uuid) from public;
grant execute on function public.can_view_group_challenge_progress(uuid) to authenticated;

-- 5. RLS -----------------------------------------------------------------------
alter table public.group_challenge_progress enable row level security;

drop policy if exists group_challenge_progress_select
  on public.group_challenge_progress;
create policy group_challenge_progress_select
  on public.group_challenge_progress
  for select to authenticated
  using (public.can_view_group_challenge_progress(challenge_id));

-- No hay politicas de INSERT/UPDATE/DELETE para authenticated: la escritura
-- queda reservada al trigger SECURITY DEFINER y a service_role.

-- 6. Trigger de entrenamiento completado --------------------------------------
create or replace function public.on_training_completed_for_challenge()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_local_date date;
  v_challenge record;
  v_total integer;
  v_message text;
begin
  -- Solo cuenta el paso a COMPLETED. Si ya estaba COMPLETED, no vuelve a sumar.
  if new.status <> 'COMPLETED' or coalesce(old.status, '') = 'COMPLETED' then
    return new;
  end if;

  -- Solo trainings de grupo y que no sean notas.
  if new.group_id is null or new.training_type = 'NOTE' then
    return new;
  end if;

  v_local_date := (
    coalesce(new.completed_at, now()) at time zone 'Europe/Madrid'
  )::date;

  for v_challenge in
    select gc.id, gc.title, gc.target_trainings, gc.start_date, gc.end_date
    from public.group_challenges gc
    where gc.group_id = new.group_id
      and gc.start_date <= v_local_date
      and gc.end_date >= v_local_date
    -- Serializa las completions del mismo reto: sin este bloqueo, dos
    -- clientes que completan a la vez podrian no ver el total del otro.
    for update
  loop
    insert into public.group_challenge_progress as gcp (
      challenge_id,
      client_id,
      completed_trainings
    )
    values (v_challenge.id, new.client_id, 1)
    on conflict (challenge_id, client_id) do update
      set completed_trainings = gcp.completed_trainings + 1,
          updated_at = now();

    -- El objetivo se mide sobre el total del reto, no sobre la fila del
    -- cliente: suma todas las filas de progreso del reto.
    select coalesce(sum(gcp.completed_trainings), 0)::integer
    into v_total
    from public.group_challenge_progress gcp
    where gcp.challenge_id = v_challenge.id;

    -- Notifica solo en el cruce exacto del objetivo. El bloqueo del reto y el
    -- incremento de 1 hacen que cada reto cruce una sola vez; el NOT EXISTS es
    -- una segunda barrera de deduplicacion.
    if v_total = v_challenge.target_trainings then
      v_message := format(
        'El reto «%s» se ha completado: %s entrenamientos entre el %s y el %s.',
        v_challenge.title,
        v_challenge.target_trainings,
        to_char(v_challenge.start_date, 'DD/MM'),
        to_char(v_challenge.end_date, 'DD/MM')
      );

      insert into public.notifications (
        user_id,
        type,
        title,
        message,
        related_entity_id
      )
      select
        gm.client_id,
        'CHALLENGE_COMPLETED',
        'Reto completado',
        v_message,
        new.group_id
      from public.group_memberships gm
      where gm.group_id = new.group_id
        and gm.status = 'ACTIVE'
        and not exists (
          select 1
          from public.notifications n
          where n.user_id = gm.client_id
            and n.type = 'CHALLENGE_COMPLETED'
            and n.related_entity_id = new.group_id
            and n.message = v_message
        );
    end if;
  end loop;

  return new;
end;
$$;

comment on function public.on_training_completed_for_challenge() is
  'P-19: suma progreso de retos y notifica CHALLENGE_COMPLETED al cruzar el objetivo. Solo en el paso OLD.status <> COMPLETED.';

drop trigger if exists on_training_completed_for_challenge on public.trainings;
create trigger on_training_completed_for_challenge
  after update of status, completed_at on public.trainings
  for each row
  execute function public.on_training_completed_for_challenge();

-- 7. Backfill desde trainings ya completados ----------------------------------
insert into public.group_challenge_progress (
  challenge_id,
  client_id,
  completed_trainings
)
select
  gc.id,
  t.client_id,
  count(*)::integer
from public.group_challenges gc
join public.trainings t
  on t.group_id = gc.group_id
 and t.status = 'COMPLETED'
 and t.training_type <> 'NOTE'
 and t.completed_at is not null
 and (t.completed_at at time zone 'Europe/Madrid')::date
     between gc.start_date and gc.end_date
group by gc.id, t.client_id
on conflict (challenge_id, client_id) do update
  set completed_trainings = excluded.completed_trainings,
      updated_at = now();

-- 8. RPC get_group_pulse: progreso persistido ---------------------------------
create or replace function public.get_group_pulse(p_group_id uuid)
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_user_id uuid := auth.uid();
  v_today date := (now() at time zone 'Europe/Madrid')::date;
  v_is_trainer boolean := false;
  v_is_member boolean := false;

  v_challenge_id uuid;
  v_challenge_title text;
  v_challenge_description text;
  v_challenge_target integer;
  v_challenge_start date;
  v_challenge_end date;
begin
  if v_user_id is null then
    raise exception 'No autenticado' using errcode = '42501';
  end if;

  if p_group_id is null then
    raise exception 'Grupo no valido' using errcode = 'P0001';
  end if;

  select exists (
    select 1
    from public.trainer_groups g
    where g.id = p_group_id
      and g.trainer_id = v_user_id
  ) into v_is_trainer;

  select exists (
    select 1
    from public.group_memberships gm
    where gm.group_id = p_group_id
      and gm.client_id = v_user_id
      and gm.status = 'ACTIVE'
  ) into v_is_member;

  if not v_is_trainer and not v_is_member then
    raise exception 'No perteneces a este grupo' using errcode = '42501';
  end if;

  -- Reto vigente: si hay varios solapados, gana el creado mas recientemente.
  select
    gc.id,
    gc.title,
    gc.description,
    gc.target_trainings,
    gc.start_date,
    gc.end_date
  into
    v_challenge_id,
    v_challenge_title,
    v_challenge_description,
    v_challenge_target,
    v_challenge_start,
    v_challenge_end
  from public.group_challenges gc
  where gc.group_id = p_group_id
    and gc.start_date <= v_today
    and gc.end_date >= v_today
  order by gc.created_at desc
  limit 1;

  return jsonb_build_object(
    'member_count', (
      select count(*)
      from public.group_memberships gm
      where gm.group_id = p_group_id
        and gm.status = 'ACTIVE'
    ),
    'training_today_count', (
      select count(distinct t.client_id)
      from public.trainings t
      join public.group_memberships gm
        on gm.client_id = t.client_id
       and gm.group_id = p_group_id
       and gm.status = 'ACTIVE'
      where t.training_type <> 'NOTE'
        and t.status <> 'CANCELLED'
        and (t.scheduled_date at time zone 'Europe/Madrid')::date = v_today
    ),
    'completed_today_count', (
      select count(distinct t.client_id)
      from public.trainings t
      join public.group_memberships gm
        on gm.client_id = t.client_id
       and gm.group_id = p_group_id
       and gm.status = 'ACTIVE'
      where t.training_type <> 'NOTE'
        and t.status = 'COMPLETED'
        and t.completed_at is not null
        and (t.completed_at at time zone 'Europe/Madrid')::date = v_today
    ),
    'active_challenge', case
      when v_challenge_id is null then null
      else jsonb_build_object(
        'id', v_challenge_id,
        'title', v_challenge_title,
        'description', v_challenge_description,
        'target_trainings', v_challenge_target,
        'start_date', v_challenge_start,
        'end_date', v_challenge_end,
        -- P-19: suma del progreso persistido, no recalculado desde trainings.
        'current_trainings', coalesce((
          select sum(gcp.completed_trainings)
          from public.group_challenge_progress gcp
          where gcp.challenge_id = v_challenge_id
        ), 0)::integer
      )
    end
  );
end;
$$;

comment on function public.get_group_pulse(uuid) is
  'P-19: agregados del pulso de un grupo (miembros, sesiones de hoy, completados y reto activo) sin exponer identidades. current_trainings sale del progreso persistido. Valida entrenador o miembro ACTIVE.';

revoke all on function public.get_group_pulse(uuid) from public;
revoke all on function public.get_group_pulse(uuid) from anon;
grant execute on function public.get_group_pulse(uuid) to authenticated;

-- 9. Notificaciones: nuevo tipo ------------------------------------------------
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
    'CHECKLIST_REMINDER',
    'CHALLENGE_COMPLETED'
  ]::text[]));

-- 10. Retos semanales ----------------------------------------------------------
-- 7 dias inclusivos: end_date = start_date + 6. NOT VALID para no romper retos
-- antiguos creados con P-18; las altas y modificaciones nuevas si se validan.
do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.group_challenges'::regclass
      and conname = 'group_challenges_week_length_check'
  ) then
    alter table public.group_challenges
      add constraint group_challenges_week_length_check
      check (end_date = start_date + 6) not valid;
  end if;
end
$$;

-- 11. Permisos -----------------------------------------------------------------
revoke all on public.group_challenge_progress from anon;
revoke all on public.group_challenge_progress from authenticated;
grant select on public.group_challenge_progress to authenticated;
grant all on public.group_challenge_progress to service_role;

commit;

-- 12. Verificacion rapida ------------------------------------------------------
-- select column_name, data_type, is_nullable
-- from information_schema.columns
-- where table_schema = 'public' and table_name = 'group_challenge_progress'
-- order by ordinal_position;
--
-- select conname, pg_get_constraintdef(oid)
-- from pg_constraint
-- where conrelid = 'public.group_challenge_progress'::regclass;
--
-- select indexname, indexdef from pg_indexes
-- where schemaname = 'public' and tablename = 'group_challenge_progress';
--
-- select policyname, cmd from pg_policies
-- where schemaname = 'public' and tablename = 'group_challenge_progress';
--
-- select tgname from pg_trigger
-- where tgrelid = 'public.trainings'::regclass and not tgisinternal;
--
-- select proname, prosecdef, proconfig from pg_proc
-- where proname in ('get_group_pulse', 'on_training_completed_for_challenge',
--                   'can_view_group_challenge_progress');
