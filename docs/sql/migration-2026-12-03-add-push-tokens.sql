-- Push tokens por dispositivo (Android/iOS).
--
-- Se guardan en una tabla aparte de profiles para que los entrenadores no
-- puedan leer el token de sus clientes al consultar el perfil. El propietario
-- gestiona su token; la Edge Function de push lo lee con service_role.

create table if not exists public.push_tokens (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    token text not null,
    platform text not null check (platform in ('android', 'ios')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint push_tokens_user_token_key unique (user_id, token)
);

alter table public.push_tokens enable row level security;

drop policy if exists "push_tokens_select_own" on public.push_tokens;
create policy "push_tokens_select_own"
    on public.push_tokens for select
    to authenticated
    using (auth.uid() = user_id);

drop policy if exists "push_tokens_insert_own" on public.push_tokens;
create policy "push_tokens_insert_own"
    on public.push_tokens for insert
    to authenticated
    with check (auth.uid() = user_id);

drop policy if exists "push_tokens_update_own" on public.push_tokens;
create policy "push_tokens_update_own"
    on public.push_tokens for update
    to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

drop policy if exists "push_tokens_delete_own" on public.push_tokens;
create policy "push_tokens_delete_own"
    on public.push_tokens for delete
    to authenticated
    using (auth.uid() = user_id);

drop trigger if exists update_push_tokens_updated_at on public.push_tokens;
create trigger update_push_tokens_updated_at
    before update on public.push_tokens
    for each row execute function public.update_updated_at_column();

grant select, insert, update, delete on public.push_tokens to authenticated;
grant all on public.push_tokens to service_role;

comment on table public.push_tokens is
    'Tokens FCM/APNs por usuario y dispositivo. RLS solo permite al propietario; la Edge Function usa service_role.';
