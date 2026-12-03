-- =============================================================================
-- MIGRATION: RPE y notas de sesión en entrenamientos (F-09)
-- Fecha: 2026-12-02
-- =============================================================================
-- Añade a public.trainings:
--   1. rpe            smallint (1-10), esfuerzo percibido al terminar.
--   2. session_notes  text, sensaciones/bienestar de la sesión.
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: aplicada al proyecto Supabase remoto el 2026-12-02 desde el SQL Editor.
--
-- RLS: no se modifica. Las políticas existentes de public.trainings ya permiten
--      al cliente propietario y al entrenador del entrenamiento actualizar la
--      fila (trainings_update, migration-2026-12-02-security-hardening.sql).
-- =============================================================================

-- 1. Columnas -----------------------------------------------------------------
alter table public.trainings
  add column if not exists rpe smallint;

alter table public.trainings
  add column if not exists session_notes text;

-- 2. Check de rango (idempotente vía pg_constraint) ----------------------------
do $$
begin
  if not exists (
    select 1
    from pg_constraint
    where conname = 'trainings_rpe_range'
      and conrelid = 'public.trainings'::regclass
  ) then
    alter table public.trainings
      add constraint trainings_rpe_range
      check (rpe is null or (rpe between 1 and 10));
  end if;
end $$;

-- 3. Comentarios --------------------------------------------------------------
comment on column public.trainings.rpe is
  'Esfuerzo percibido de la sesión (RPE 1-10). NULL si no se registró.';

comment on column public.trainings.session_notes is
  'Notas de bienestar/sensaciones al terminar la sesión (máx. 500 caracteres en cliente). NULL si no hay.';

-- 4. Verificación rápida ------------------------------------------------------
-- select column_name, data_type, is_nullable
-- from information_schema.columns
-- where table_schema = 'public' and table_name = 'trainings'
--   and column_name in ('rpe', 'session_notes');
