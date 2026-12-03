-- =============================================================================
-- FIX: el entrenador vinculado por profiles.trainer_id debe ver las marcas de
-- su cliente, aunque no haya creado el entrenamiento concreto (P-06).
-- =============================================================================
-- Antes: test_results_select solo permitia client_id = auth.uid() o
-- is_trainer_of_training_client(client_id), que exige un training con
-- trainer_id = auth.uid(). Un entrenador personal o de grupo no veia marcas
-- registradas por el cliente en entrenamientos libres.
--
-- Ahora se alinea con trainings_select e is_test_result_visible:
-- cliente propietario, entrenador personal o entrenador de alguno de sus
-- grupos.
-- =============================================================================

drop policy if exists test_results_select on public.test_results;

create policy test_results_select on public.test_results
  for select to authenticated
  using (
    client_id = (select auth.uid())
    or public.is_trainer_of_client(client_id)
    or public.is_trainer_of_group_client(client_id)
  );

-- Verificacion:
-- select policyname, cmd, qual from pg_policies
-- where tablename = 'test_results' and cmd = 'SELECT';
