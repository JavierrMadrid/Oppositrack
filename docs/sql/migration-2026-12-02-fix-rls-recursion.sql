-- Fix infinite recursion between group_memberships and trainer_groups RLS.
-- PostgREST returned 42P17 when inserting test_results because its policy joined
-- group_memberships/trainer_groups and each table's SELECT policy queried the other.
-- Helper functions are SECURITY DEFINER so they bypass RLS internally.

create or replace function public.is_trainer_of_client(p_client_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.profiles
    where id = p_client_id
      and trainer_id = auth.uid()
      and role = 'CLIENT'
  );
$$;

create or replace function public.is_group_trainer(p_group_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.trainer_groups
    where id = p_group_id
      and trainer_id = auth.uid()
  );
$$;

create or replace function public.is_active_group_trainer(p_group_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.trainer_groups
    where id = p_group_id
      and trainer_id = auth.uid()
      and is_active
  );
$$;

create or replace function public.is_group_member(p_group_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.group_memberships
    where group_id = p_group_id
      and client_id = auth.uid()
  );
$$;

create or replace function public.is_trainer_of_group_client(p_client_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.group_memberships gm
    join public.trainer_groups tg on tg.id = gm.group_id
    where gm.client_id = p_client_id
      and tg.trainer_id = auth.uid()
  );
$$;

create or replace function public.is_trainer_of_training_client(p_client_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.trainings
    where client_id = p_client_id
      and trainer_id = auth.uid()
  );
$$;

revoke all on function public.is_trainer_of_client(uuid) from public;
revoke all on function public.is_group_trainer(uuid) from public;
revoke all on function public.is_active_group_trainer(uuid) from public;
revoke all on function public.is_group_member(uuid) from public;
revoke all on function public.is_trainer_of_group_client(uuid) from public;
revoke all on function public.is_trainer_of_training_client(uuid) from public;

grant execute on function public.is_trainer_of_client(uuid) to authenticated;
grant execute on function public.is_group_trainer(uuid) to authenticated;
grant execute on function public.is_active_group_trainer(uuid) to authenticated;
grant execute on function public.is_group_member(uuid) to authenticated;
grant execute on function public.is_trainer_of_group_client(uuid) to authenticated;
grant execute on function public.is_trainer_of_training_client(uuid) to authenticated;

-- group_memberships: never query trainer_groups through RLS again.
drop policy if exists group_memberships_select on public.group_memberships;
create policy group_memberships_select on public.group_memberships
  for select using (
    client_id = (select auth.uid())
    or public.is_group_trainer(group_id)
  );

drop policy if exists group_memberships_delete on public.group_memberships;
create policy group_memberships_delete on public.group_memberships
  for delete using (
    client_id = (select auth.uid())
    or public.is_group_trainer(group_id)
  );

drop policy if exists group_memberships_insert on public.group_memberships;
create policy group_memberships_insert on public.group_memberships
  for insert with check (
    client_id = (select auth.uid())
    or public.is_active_group_trainer(group_id)
  );

drop policy if exists group_memberships_update on public.group_memberships;
create policy group_memberships_update on public.group_memberships
  for update using (
    client_id = (select auth.uid())
    or public.is_group_trainer(group_id)
  ) with check (
    client_id = (select auth.uid())
    or public.is_group_trainer(group_id)
  );

-- trainer_groups: never query group_memberships through RLS again.
drop policy if exists trainer_groups_select on public.trainer_groups;
create policy trainer_groups_select on public.trainer_groups
  for select using (
    trainer_id = (select auth.uid())
    or public.is_group_member(id)
  );

-- test_results: replace the recursive EXISTS/JOIN checks.
drop policy if exists test_results_insert on public.test_results;
create policy test_results_insert on public.test_results
  for insert with check (
    client_id = (select auth.uid())
    or public.is_trainer_of_client(client_id)
    or public.is_trainer_of_group_client(client_id)
  );

drop policy if exists test_results_update on public.test_results;
create policy test_results_update on public.test_results
  for update using (
    client_id = (select auth.uid())
    or public.is_trainer_of_client(client_id)
    or public.is_trainer_of_group_client(client_id)
  );

drop policy if exists test_results_select on public.test_results;
create policy test_results_select on public.test_results
  for select using (
    client_id = (select auth.uid())
    or public.is_trainer_of_training_client(client_id)
  );

-- trainings SELECT also joined profiles; use the helper for consistency.
drop policy if exists trainings_select on public.trainings;
create policy trainings_select on public.trainings
  for select using (
    client_id = (select auth.uid())
    or trainer_id = (select auth.uid())
    or public.is_trainer_of_client(client_id)
  );

-- notifications INSERT joined profiles; same helper.
drop policy if exists notifications_insert on public.notifications;
create policy notifications_insert on public.notifications
  for insert with check (
    user_id = (select auth.uid())
    or public.is_trainer_of_client(user_id)
  );
