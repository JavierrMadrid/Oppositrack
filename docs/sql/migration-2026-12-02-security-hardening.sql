-- =============================================================================
-- MIGRATION: endurecimiento de seguridad y rendimiento (Supabase Advisors)
-- Fecha: 2026-12-02
-- =============================================================================
-- Corrige:
--   1. search_path mutable en funciones.
--   2. Funciones SECURITY DEFINER ejecutables por anon/authenticated.
--   3. Foreign keys sin índice.
--   4. auth.uid() reevaluado por fila en políticas RLS.
--   5. Políticas permisivas duplicadas por tabla/acción.
--
-- Es idempotente: se puede aplicar sobre una base ya migrada.
-- =============================================================================

-- 1. search_path fijo ---------------------------------------------------------
alter function public.validate_trainer_assignment() set search_path = public, pg_temp;
alter function public.update_training_template_timestamp() set search_path = public, pg_temp;
alter function public.get_template_exercises(uuid) set search_path = public, pg_temp;
alter function public.update_updated_at_column() set search_path = public, pg_temp;
alter function public.mark_expired_invitations() set search_path = public, pg_temp;
alter function public.mark_all_notifications_read(uuid) set search_path = public, pg_temp;
alter function public.handle_new_auth_user() set search_path = public, pg_temp;
alter function public.update_user_opposition(uuid, uuid) set search_path = public, pg_temp;

-- 2. Funciones SECURITY DEFINER ------------------------------------------------
revoke execute on function public.handle_new_auth_user() from public, anon, authenticated;
revoke execute on function public.mark_expired_invitations() from public, anon, authenticated;
revoke execute on function public.update_user_opposition(uuid, uuid) from public, anon, authenticated;

-- RLS ya limita las filas; no hace falta SECURITY DEFINER.
alter function public.mark_all_notifications_read(uuid) security invoker;
revoke execute on function public.mark_all_notifications_read(uuid) from public, anon;
grant execute on function public.mark_all_notifications_read(uuid) to authenticated;

-- 3. Índices para foreign keys -------------------------------------------------
create index if not exists idx_group_memberships_opposition_type_id
  on public.group_memberships(opposition_type_id);
create index if not exists idx_trainer_groups_opposition_type_id
  on public.trainer_groups(opposition_type_id);
create index if not exists idx_trainer_invitations_client_id
  on public.trainer_invitations(client_id);

-- 4. auth.uid() como InitPlan en políticas RLS --------------------------------
do $$
declare
  r record;
  stmt text;
begin
  for r in
    select schemaname, tablename, policyname, qual, with_check
    from pg_policies
    where schemaname = 'public'
      and (qual like '%auth.uid()%' or with_check like '%auth.uid()%')
  loop
    stmt := format('ALTER POLICY %I ON %I.%I', r.policyname, r.schemaname, r.tablename);

    if r.qual is not null then
      stmt := stmt || format(
        ' USING (%s)',
        case
          when r.qual like '%(select auth.uid())%' then r.qual
          else replace(r.qual, 'auth.uid()', '(select auth.uid())')
        end
      );
    end if;

    if r.with_check is not null then
      stmt := stmt || format(
        ' WITH CHECK (%s)',
        case
          when r.with_check like '%(select auth.uid())%' then r.with_check
          else replace(r.with_check, 'auth.uid()', '(select auth.uid())')
        end
      );
    end if;

    execute stmt;
  end loop;
end $$;

-- 5. Consolidación de políticas ------------------------------------------------

-- group_memberships
drop policy if exists "Clients can join groups via invitation" on public.group_memberships;
drop policy if exists "Trainers can add clients to their groups" on public.group_memberships;
drop policy if exists "Group owners can update memberships" on public.group_memberships;
drop policy if exists "Users can read relevant group memberships" on public.group_memberships;
drop policy if exists "Users can remove group memberships" on public.group_memberships;
drop policy if exists group_memberships_select on public.group_memberships;
drop policy if exists group_memberships_insert on public.group_memberships;
drop policy if exists group_memberships_update on public.group_memberships;
drop policy if exists group_memberships_delete on public.group_memberships;

create policy group_memberships_select on public.group_memberships
  for select to authenticated
  using (
    client_id = (select auth.uid())
    or group_id in (select id from public.trainer_groups where trainer_id = (select auth.uid()))
  );

create policy group_memberships_insert on public.group_memberships
  for insert to authenticated
  with check (
    client_id = (select auth.uid())
    or group_id in (select id from public.trainer_groups where trainer_id = (select auth.uid()) and is_active)
  );

create policy group_memberships_update on public.group_memberships
  for update to authenticated
  using (
    client_id = (select auth.uid())
    or group_id in (select id from public.trainer_groups where trainer_id = (select auth.uid()))
  )
  with check (
    client_id = (select auth.uid())
    or group_id in (select id from public.trainer_groups where trainer_id = (select auth.uid()))
  );

create policy group_memberships_delete on public.group_memberships
  for delete to authenticated
  using (
    client_id = (select auth.uid())
    or group_id in (select id from public.trainer_groups where trainer_id = (select auth.uid()))
  );

-- profiles
drop policy if exists profiles_select_own on public.profiles;
drop policy if exists profiles_select_trainers on public.profiles;
drop policy if exists "Users can view own profile and trainers can view their clients" on public.profiles;

create policy profiles_select on public.profiles
  for select to authenticated
  using (
    id = (select auth.uid())
    or trainer_id = (select auth.uid())
    or role = 'TRAINER'
  );

-- trainer_invitations
drop policy if exists client_view_invitations_by_email on public.trainer_invitations;
drop policy if exists client_accept_invitations on public.trainer_invitations;
drop policy if exists trainer_view_own_invitations on public.trainer_invitations;
drop policy if exists trainer_create_invitations on public.trainer_invitations;
drop policy if exists trainer_update_own_invitations on public.trainer_invitations;

create policy trainer_invitations_select on public.trainer_invitations
  for select to authenticated
  using (
    trainer_id = (select auth.uid())
    or client_id = (select auth.uid())
    or client_email is null
    or client_email = ''
    or client_email = (select email from public.profiles where id = (select auth.uid()))
  );

create policy trainer_invitations_insert on public.trainer_invitations
  for insert to authenticated
  with check (
    trainer_id = (select auth.uid())
    and exists (select 1 from public.profiles where id = (select auth.uid()) and role = 'TRAINER')
  );

create policy trainer_invitations_update on public.trainer_invitations
  for update to authenticated
  using (
    trainer_id = (select auth.uid())
    or client_id = (select auth.uid())
    or client_email is null
    or client_email = ''
    or client_email = (select email from public.profiles where id = (select auth.uid()))
  )
  with check (
    trainer_id = (select auth.uid())
    or client_id = (select auth.uid())
    or client_email is null
    or client_email = ''
    or client_email = (select email from public.profiles where id = (select auth.uid()))
  );

-- training_exercises
drop policy if exists training_exercises_select on public.training_exercises;
drop policy if exists training_exercises_manage on public.training_exercises;

create policy training_exercises_manage on public.training_exercises
  for all to authenticated
  using (
    training_id in (
      select id from public.trainings
      where client_id = (select auth.uid()) or trainer_id = (select auth.uid())
    )
  )
  with check (
    training_id in (
      select id from public.trainings
      where client_id = (select auth.uid()) or trainer_id = (select auth.uid())
    )
  );

-- trainings
drop policy if exists "Clients can update own trainings" on public.trainings;
drop policy if exists "Trainers can update assigned trainings" on public.trainings;
drop policy if exists "Users can create own trainings" on public.trainings;
drop policy if exists "Users can create trainings as trainers" on public.trainings;
drop policy if exists "Users can delete own trainings" on public.trainings;
drop policy if exists "Users can read relevant trainings" on public.trainings;
drop policy if exists client_create_selfmanaged on public.trainings;
drop policy if exists trainer_create_trainings on public.trainings;
drop policy if exists trainings_delete on public.trainings;
drop policy if exists trainings_select on public.trainings;
drop policy if exists trainings_update on public.trainings;

create policy trainings_select on public.trainings
  for select to authenticated
  using (
    client_id = (select auth.uid())
    or trainer_id = (select auth.uid())
    or client_id in (
      select id from public.profiles
      where trainer_id = (select auth.uid()) and role = 'CLIENT'
    )
  );

create policy trainings_insert on public.trainings
  for insert to authenticated
  with check (
    (client_id = (select auth.uid()) and trainer_id is null and group_id is null)
    or trainer_id = (select auth.uid())
  );

create policy trainings_update on public.trainings
  for update to authenticated
  using (
    client_id = (select auth.uid()) or trainer_id = (select auth.uid())
  )
  with check (
    client_id = (select auth.uid()) or trainer_id = (select auth.uid())
  );

create policy trainings_delete on public.trainings
  for delete to authenticated
  using (
    client_id = (select auth.uid()) or trainer_id = (select auth.uid())
  );
