-- =============================================================================
-- MIGRATION: agrupación de simulacros completos (F-03 / F-04)
-- Fecha: 2026-12-02
-- =============================================================================
-- Un simulacro completo es un grupo de entrenamientos de tipo TEST_SIMULATION,
-- uno por cada prueba física de la oposición, creados en la misma fecha y
-- unidos por un identificador común.
--
-- No se crea una tabla de grupos: el identificador se guarda en cada fila de
-- trainings y la agrupación se resuelve filtrando por esta columna. Así el
-- simulacro reutiliza toda la maquinaria existente de entrenamientos
-- (ejercicios, resultados, comentarios, adjuntos, notificaciones y RLS).
--
-- Idempotente: se puede aplicar sobre una base ya migrada.
-- Estado: aplicada al proyecto Supabase remoto el 2026-12-02 desde el SQL Editor.
--
-- RLS: sin cambios. Las políticas de trainings ya permiten al cliente dueño y
--      al entrenador del cliente leer y escribir la fila completa; esta columna
--      no expone información adicional ni necesita política propia.
-- =============================================================================

-- 1. trainings.simulation_group_id --------------------------------------------
alter table public.trainings
  add column if not exists simulation_group_id text;

comment on column public.trainings.simulation_group_id is
  'Identificador del simulacro completo (F-03). Agrupa los entrenamientos TEST_SIMULATION, uno por prueba física, creados juntos. NULL para entrenamientos sueltos.';

-- 2. Índice parcial -----------------------------------------------------------
-- El resumen del simulacro (F-04) filtra por cliente y por este identificador;
-- el índice parcial solo indexa las filas que pertenecen a un simulacro.
create index if not exists idx_trainings_simulation_group
  on public.trainings (simulation_group_id)
  where simulation_group_id is not null;

-- 3. Verificación rápida ------------------------------------------------------
-- select column_name, data_type, is_nullable
-- from information_schema.columns
-- where table_schema = 'public' and table_name = 'trainings'
--   and column_name = 'simulation_group_id';
--
-- select indexname, indexdef
-- from pg_indexes
-- where schemaname = 'public' and tablename = 'trainings'
--   and indexname = 'idx_trainings_simulation_group';
