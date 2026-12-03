-- =============================================================================
-- MIGRATION: comentarios anclados a sesion o marca (P-06)
-- Fecha: 2026-12-03
-- =============================================================================
-- Un comentario deja de estar atado solo a un entrenamiento y puede anclarse
-- tambien a un resultado de prueba fisica. Reglas:
--   1. comments.training_id pasa a nullable.
--   2. Nueva columna comments.test_result_id (FK a test_results, cascade).
--   3. CHECK: exactamente un ancla por comentario (training_id XOR test_result_id).
--   4. Indice (test_result_id, created_at desc) para el detalle de la marca.
--   5. RLS de SELECT e INSERT cubre ambos anclas; UPDATE y DELETE siguen
--      reservados al autor.
--
-- Idempotente: se puede aplicar sobre una base ya migrada. Los datos actuales
-- tienen training_id, asi que el CHECK es valido al crearse.
-- Estado: aplicada al proyecto Supabase remoto el 2026-12-03 con la CLI.
-- =============================================================================

-- 1. Columnas ---------------------------------------------------------------
alter table public.comments alter column training_id drop not null;

alter table public.comments
  add column if not exists test_result_id uuid;

do $$
begin
  if not exists (
    select 1
    from pg_constraint
    where conrelid = 'public.comments'::regclass
      and conname = 'comments_test_result_id_fkey'
  ) then
    alter table public.comments
      add constraint comments_test_result_id_fkey
      foreign key (test_result_id) references public.test_results(id)
      on delete cascade;
  end if;
end
$$;

-- 2. Exactamente un ancla -----------------------------------------------
do $$
begin
  if not exists (
    select 1
    from pg_constraint
    where conrelid = 'public.comments'::regclass
      and conname = 'comments_exactly_one_anchor'
  ) then
    alter table public.comments
      add constraint comments_exactly_one_anchor
      check (num_nonnulls(training_id, test_result_id) = 1);
  end if;
end
$$;

comment on column public.comments.training_id is
  'Ancla del comentario a una sesion. Null si el comentario esta anclado a una marca.';
comment on column public.comments.test_result_id is
  'Ancla del comentario a una marca (test_results). Null si esta anclado a una sesion.';

-- 3. Indices ---------------------------------------------------------------
create index if not exists idx_comments_test_result_created_at
  on public.comments (test_result_id, created_at desc);

-- 4. Visibilidad compartida -------------------------------------------------
-- Funciones SECURITY DEFINER para que la RLS de comments pueda resolver el
-- cliente dueno del ancla sin depender de la RLS de trainings/test_results y
-- sin recursion. Reutilizan las funciones ya existentes de pertenencia.
create or replace function public.is_training_visible(p_training_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.trainings t
    where t.id = p_training_id
      and (
        t.client_id = auth.uid()
        or t.trainer_id = auth.uid()
        or public.is_trainer_of_client(t.client_id)
        or public.is_trainer_of_group_client(t.client_id)
        or public.is_trainer_of_training_client(t.client_id)
      )
  );
$$;

create or replace function public.is_test_result_visible(p_test_result_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.test_results r
    where r.id = p_test_result_id
      and (
        r.client_id = auth.uid()
        or public.is_trainer_of_client(r.client_id)
        or public.is_trainer_of_group_client(r.client_id)
      )
  );
$$;

revoke all on function public.is_training_visible(uuid) from public;
revoke all on function public.is_test_result_visible(uuid) from public;
grant execute on function public.is_training_visible(uuid) to authenticated;
grant execute on function public.is_test_result_visible(uuid) to authenticated;
grant execute on function public.is_training_visible(uuid) to service_role;
grant execute on function public.is_test_result_visible(uuid) to service_role;

-- 5. RLS -------------------------------------------------------------------
alter table public.comments enable row level security;

-- SELECT: el comentario es visible si su ancla lo es. El cliente ve lo suyo y
-- el entrenador personal o de grupo del cliente ve las sesiones y marcas de
-- sus clientes.
drop policy if exists comments_select on public.comments;
create policy comments_select on public.comments
  for select to authenticated
  using (
    (training_id is not null and public.is_training_visible(training_id))
    or (test_result_id is not null and public.is_test_result_visible(test_result_id))
  );

-- INSERT: solo el autor autenticado y solo sobre un ancla visible para el.
-- El cliente puede comentar su propia sesion/marca; el entrenador puede
-- comentar a sus clientes (personal o de grupo).
drop policy if exists comments_insert on public.comments;
create policy comments_insert on public.comments
  for insert to authenticated
  with check (
    author_id = (select auth.uid())
    and (
      (training_id is not null and public.is_training_visible(training_id))
      or (test_result_id is not null and public.is_test_result_visible(test_result_id))
    )
  );

-- UPDATE/DELETE: ya existen y se mantienen (autor del comentario).
-- comments_update y comments_delete no se tocan.

-- 6. Permisos --------------------------------------------------------------
grant select, insert, update, delete on public.comments to authenticated;
grant all on public.comments to service_role;

-- 7. Verificacion rapida ----------------------------------------------------
-- select column_name, is_nullable from information_schema.columns
-- where table_schema = 'public' and table_name = 'comments'
-- order by ordinal_position;
--
-- select policyname, cmd, qual, with_check from pg_policies
-- where schemaname = 'public' and tablename = 'comments'
-- order by policyname;
