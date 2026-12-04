-- =============================================================================
-- MIGRATION: agregados del pulso de grupo (P-18)
-- Fecha: 2026-12-04
-- =============================================================================
-- Anade la RPC public.get_group_pulse(uuid) que calcula en servidor:
--   - member_count: miembros ACTIVE del grupo;
--   - training_today_count: miembros distintos con algun entrenamiento no
--     NOTE/CANCELLED programado hoy en Europe/Madrid;
--   - completed_today_count: miembros distintos con algun COMPLETED cuyo
--     completed_at cae hoy en Europe/Madrid;
--   - active_challenge: reto vigente con su avance (miembros distintos con
--     COMPLETED dentro de [start_date, end_date]).
--
-- Por que una RPC: la RLS de group_memberships, profiles y trainings oculta a
-- un miembro los datos de los demas. Contar en cliente da "1 de 1" aunque el
-- grupo tenga mas miembros. La funcion corre con SECURITY DEFINER, valida que
-- auth.uid() sea el entrenador del grupo o un miembro ACTIVE, y no devuelve
-- nombres ni ids de otros miembros.
--
-- Idempotente: create or replace + revoke/grant.
-- Estado: pendiente de aplicar en remoto (se aplica con la CLI de Supabase).
-- =============================================================================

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
        'current_trainings', (
          select count(distinct t.client_id)
          from public.trainings t
          join public.group_memberships gm
            on gm.client_id = t.client_id
           and gm.group_id = p_group_id
           and gm.status = 'ACTIVE'
          where t.training_type <> 'NOTE'
            and t.status = 'COMPLETED'
            and t.completed_at is not null
            and (t.completed_at at time zone 'Europe/Madrid')::date
                between v_challenge_start and v_challenge_end
        )
      )
    end
  );
end;
$$;

comment on function public.get_group_pulse(uuid) is
  'P-18: agregados del pulso de un grupo (miembros, sesiones de hoy, completados y reto activo) sin exponer identidades. Valida entrenador o miembro ACTIVE.';

revoke all on function public.get_group_pulse(uuid) from public;
revoke all on function public.get_group_pulse(uuid) from anon;
grant execute on function public.get_group_pulse(uuid) to authenticated;

-- Verificacion rapida:
-- select proname, prosecdef, proconfig
-- from pg_proc where proname = 'get_group_pulse';
--
-- select grantee, privilege_type
-- from information_schema.routine_privileges
-- where routine_schema = 'public' and routine_name = 'get_group_pulse';
