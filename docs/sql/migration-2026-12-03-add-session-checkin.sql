-- =============================================================================
-- MIGRATION: Check-in de 3 toques en entrenamientos (P-04)
-- Fecha: 2026-12-03
-- =============================================================================
-- Añade a public.trainings el check-in subjetivo que el cliente registra al
-- terminar una sesión, junto al RPE y las notas (F-09):
--
--   1. sleep_quality  smallint (1-5)  Sueño percibido.
--                                     1 = muy malo, 5 = muy bueno.
--   2. pain_level     smallint (1-5)  Dolor/molestias.
--                                     1 = sin dolor, 5 = mucho dolor.
--   3. energy_level   smallint (1-5)  Energía disponible.
--                                     1 = agotado, 5 = con mucha energía.
--
-- Las tres son nullable: NULL significa "no registrado" y limpia el valor
-- anterior (la app escribe nulls explícitos al guardar el feedback).
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: aplicada al proyecto Supabase remoto el 2026-12-03.
--
-- RLS: no se modifica. Las políticas existentes de public.trainings ya permiten
--      al cliente propietario y al entrenador del entrenamiento actualizar la
--      fila (trainings_update, migration-2026-12-02-security-hardening.sql).
-- =============================================================================

-- 1. Columnas -----------------------------------------------------------------
alter table public.trainings
  add column if not exists sleep_quality smallint;

alter table public.trainings
  add column if not exists pain_level smallint;

alter table public.trainings
  add column if not exists energy_level smallint;

-- 2. Checks de rango (idempotente vía pg_constraint) ---------------------------
do $$
begin
  if not exists (
    select 1
    from pg_constraint
    where conname = 'trainings_sleep_quality_range'
      and conrelid = 'public.trainings'::regclass
  ) then
    alter table public.trainings
      add constraint trainings_sleep_quality_range
      check (sleep_quality is null or (sleep_quality between 1 and 5));
  end if;

  if not exists (
    select 1
    from pg_constraint
    where conname = 'trainings_pain_level_range'
      and conrelid = 'public.trainings'::regclass
  ) then
    alter table public.trainings
      add constraint trainings_pain_level_range
      check (pain_level is null or (pain_level between 1 and 5));
  end if;

  if not exists (
    select 1
    from pg_constraint
    where conname = 'trainings_energy_level_range'
      and conrelid = 'public.trainings'::regclass
  ) then
    alter table public.trainings
      add constraint trainings_energy_level_range
      check (energy_level is null or (energy_level between 1 and 5));
  end if;
end $$;

-- 3. Comentarios --------------------------------------------------------------
comment on column public.trainings.sleep_quality is
  'Calidad del sueño percibida (1-5): 1 = muy malo, 5 = muy bueno. NULL si no se registró.';

comment on column public.trainings.pain_level is
  'Dolor/molestias percibidos (1-5): 1 = sin dolor, 5 = mucho dolor. NULL si no se registró.';

comment on column public.trainings.energy_level is
  'Energía percibida (1-5): 1 = agotado, 5 = con mucha energía. NULL si no se registró.';

-- 4. Verificación rápida ------------------------------------------------------
-- select column_name, data_type, is_nullable
-- from information_schema.columns
-- where table_schema = 'public' and table_name = 'trainings'
--   and column_name in ('sleep_quality', 'pain_level', 'energy_level');
