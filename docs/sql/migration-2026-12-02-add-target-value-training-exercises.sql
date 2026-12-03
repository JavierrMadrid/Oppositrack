-- The app sends target_value when inserting a training exercise, but the table
-- did not have the column. PostgreSQL/PostgREST returned 400 for every insert.
alter table public.training_exercises
  add column if not exists target_value double precision;
