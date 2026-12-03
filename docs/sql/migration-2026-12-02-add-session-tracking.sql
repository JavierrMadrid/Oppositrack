-- =============================================================================
-- MIGRATION: seguimiento de sesión en entrenamientos (soporte para F-08)
-- Fecha: 2026-12-02
-- =============================================================================
-- Prepara el modelo para el "modo sesión" (checks por ejercicio y cronómetro):
--   1. trainings.started_at          -> hora real de inicio de la sesión, para
--                                       que el cronómetro sobreviva a salir de
--                                       la pantalla.
--   2. training_exercises.is_completed -> check por ejercicio.
--   3. training_exercises.completed_at -> momento del check.
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: aplicada al proyecto Supabase remoto el 2026-12-02 desde el SQL Editor.
--
-- RLS: no se modifica. La política training_exercises_manage
--      (migration-2026-12-02-security-hardening.sql) ya permite al cliente y al
--      entrenador insertar/actualizar/borrar ejercicios de sus entrenamientos,
--      y trainings_update permite actualizar started_at.
-- =============================================================================

-- 1. trainings.started_at ------------------------------------------------------
alter table public.trainings
  add column if not exists started_at timestamptz;

comment on column public.trainings.started_at is
  'Inicio real de la sesión (modo sesión F-08). NULL si aún no se ha iniciado.';

-- 2. training_exercises: checks ------------------------------------------------
alter table public.training_exercises
  add column if not exists is_completed boolean not null default false;

alter table public.training_exercises
  add column if not exists completed_at timestamptz;

comment on column public.training_exercises.is_completed is
  'Ejercicio marcado como hecho durante el modo sesión (F-08).';

comment on column public.training_exercises.completed_at is
  'Momento en que se marcó el ejercicio. NULL si no está completado.';

-- 3. Verificación rápida ------------------------------------------------------
-- select column_name, data_type, is_nullable, column_default
-- from information_schema.columns
-- where table_schema = 'public' and table_name in ('trainings', 'training_exercises')
--   and column_name in ('started_at', 'is_completed', 'completed_at');
