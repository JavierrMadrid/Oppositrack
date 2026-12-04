-- =============================================================================
-- Migration: 2026-12-04 — Media de sesión (P-17)
-- =============================================================================
--
-- Contrato de datos para que cliente y entrenador se intercambien notas de voz
-- y vídeos cortos anclados a una sesión:
--
--   1. Bucket privado `training-attachments` (25 MB; audio, vídeo, imagen y PDF).
--   2. Columnas `attachments.duration_seconds` y `attachments.storage_path`
--      (+ `file_type` y `test_result_id`, que el DTO ya esperaba y la tabla
--      remota no tenía).
--   3. RLS de Storage y de `attachments` limitada a cliente y entrenador del
--      training. Las rutas son `{trainingId}/{uuid}.{ext}` y la autorización se
--      resuelve con `can_access_training_media*` (SECURITY DEFINER).
--
-- Idempotente: se puede ejecutar varias veces sin duplicar bucket, columnas,
-- policies ni constraints.
--
-- Aplicar con:
--   npx supabase db query --remote --file docs/sql/migration-2026-12-04-add-session-media.sql
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Bucket privado
-- -----------------------------------------------------------------------------
-- 25 MB = 25 * 1024 * 1024. La API de Storage acepta comodines de MIME.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
    'training-attachments',
    'training-attachments',
    false,
    26214400,
    array['audio/*', 'video/*', 'image/*', 'application/pdf']
)
on conflict (id) do update
    set public             = false,
        file_size_limit    = excluded.file_size_limit,
        allowed_mime_types = excluded.allowed_mime_types;

-- -----------------------------------------------------------------------------
-- 2. Columnas de `attachments`
-- -----------------------------------------------------------------------------
alter table public.attachments
    add column if not exists file_type text;

alter table public.attachments
    add column if not exists test_result_id uuid;

alter table public.attachments
    add column if not exists duration_seconds integer;

alter table public.attachments
    add column if not exists storage_path text;

-- FK de test_result_id (reservada para anclar media a una marca en el futuro).
do $$
begin
    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.attachments'::regclass
          and conname = 'attachments_test_result_id_fkey'
    ) then
        alter table public.attachments
            add constraint attachments_test_result_id_fkey
            foreign key (test_result_id) references public.test_results(id)
            on delete cascade;
    end if;
end $$;

-- Valores de tipo de archivo que usa el cliente (AttachmentType).
do $$
begin
    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.attachments'::regclass
          and conname = 'attachments_file_type_check'
    ) then
        alter table public.attachments
            add constraint attachments_file_type_check
            check (file_type is null or file_type in ('IMAGE', 'VIDEO', 'AUDIO', 'PDF', 'OTHER'));
    end if;
end $$;

-- Una nota de voz o vídeo corto: 1..60 s. NULL = duración desconocida.
do $$
begin
    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.attachments'::regclass
          and conname = 'attachments_duration_seconds_check'
    ) then
        alter table public.attachments
            add constraint attachments_duration_seconds_check
            check (duration_seconds is null or duration_seconds between 1 and 60);
    end if;
end $$;

-- Relleno de filas existentes. El bucket no existía, así que lo normal es que
-- file_url sea una URL pública antigua o un path. `storage_path` solo se rellena
-- cuando se puede extraer una ruta del propio bucket.
update public.attachments
set storage_path = regexp_replace(
        split_part(file_url, '/training-attachments/', 2),
        '\?.*$',
        ''
    )
where storage_path is null
  and file_url like '%/training-attachments/%';

update public.attachments
set storage_path = split_part(file_url, '?', 1)
where storage_path is null
  and file_url not like '%://%'
  and file_url like training_id::text || '/%';

-- Tipo deducido del MIME para filas antiguas que no lo tengan.
update public.attachments
set file_type = case
        when mime_type like 'audio/%' then 'AUDIO'
        when mime_type like 'video/%' then 'VIDEO'
        when mime_type like 'image/%' then 'IMAGE'
        when mime_type = 'application/pdf' then 'PDF'
        else 'OTHER'
    end
where file_type is null;

-- -----------------------------------------------------------------------------
-- 3. Autorización de media por training
-- -----------------------------------------------------------------------------
-- Reutiliza la visibilidad canónica de un entrenamiento (cliente dueño,
-- entrenador asignado, entrenador personal o entrenador de grupo).
create or replace function public.can_access_training_media(p_training_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select public.is_training_visible(p_training_id);
$$;

-- Igual que la anterior, pero a partir de la ruta de Storage
-- `{trainingId}/{uuid}.{ext}`. Tolera rutas malformadas sin lanzar un cast.
create or replace function public.can_access_training_media_path(p_path text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select public.can_access_training_media(
        case
            when split_part(coalesce(p_path, ''), '/', 1)
                 ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
            then split_part(p_path, '/', 1)::uuid
            else null::uuid
        end
    );
$$;

-- Entrenador del training: el asignado en la fila, el entrenador personal del
-- cliente o el entrenador de alguno de sus grupos.
create or replace function public.is_training_trainer(p_training_id uuid)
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
              t.trainer_id = auth.uid()
              or public.is_trainer_for_client(t.client_id, auth.uid())
          )
    );
$$;

grant execute on function public.can_access_training_media(uuid) to authenticated;
grant execute on function public.can_access_training_media_path(text) to authenticated;
grant execute on function public.is_training_trainer(uuid) to authenticated;

-- -----------------------------------------------------------------------------
-- 4. Políticas de Storage para `training-attachments`
-- -----------------------------------------------------------------------------
drop policy if exists "training_attachments_select" on storage.objects;
drop policy if exists "training_attachments_insert" on storage.objects;
drop policy if exists "training_attachments_delete" on storage.objects;

create policy "training_attachments_select"
on storage.objects for select
to authenticated
using (
    bucket_id = 'training-attachments'
    and public.can_access_training_media_path(name)
);

create policy "training_attachments_insert"
on storage.objects for insert
to authenticated
with check (
    bucket_id = 'training-attachments'
    and public.can_access_training_media_path(name)
);

create policy "training_attachments_delete"
on storage.objects for delete
to authenticated
using (
    bucket_id = 'training-attachments'
    and public.can_access_training_media_path(name)
);

-- -----------------------------------------------------------------------------
-- 5. RLS de `attachments`
-- -----------------------------------------------------------------------------
drop policy if exists "attachments_select" on public.attachments;
drop policy if exists "attachments_insert" on public.attachments;
drop policy if exists "attachments_delete" on public.attachments;

create policy "attachments_select"
on public.attachments for select
to authenticated
using (public.can_access_training_media(training_id));

create policy "attachments_insert"
on public.attachments for insert
to authenticated
with check (
    uploaded_by = auth.uid()
    and public.can_access_training_media(training_id)
);

-- El uploader borra lo suyo; el entrenador del training puede moderar/borrar.
create policy "attachments_delete"
on public.attachments for delete
to authenticated
using (
    uploaded_by = auth.uid()
    or public.is_training_trainer(training_id)
);

grant select, insert, delete on public.attachments to authenticated;

-- Verificación rápida (visible en el output del SQL Editor):
--   select id, public, file_size_limit, allowed_mime_types
--   from storage.buckets where id = 'training-attachments';
--   select column_name, data_type from information_schema.columns
--   where table_schema = 'public' and table_name = 'attachments';
