-- P-01 · Unirse a un grupo con código de invitación
--
-- Problema: la política RLS de trainer_groups solo deja leer el grupo al
-- entrenador o a un miembro. Un cliente nuevo no puede resolver el código
-- con un SELECT, así que el join fallaba antes de insertar la membresía.
--
-- Solución: función SECURITY DEFINER que valida el código, comprueba aforo y
-- duplicados, y crea/reactiva la membresía del usuario autenticado. El código
-- no se expone: la función solo devuelve la membresía creada.

CREATE OR REPLACE FUNCTION public.join_group_by_code(p_invitation_code text)
RETURNS public.group_memberships
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_user_id        uuid := auth.uid();
    v_group          public.trainer_groups%ROWTYPE;
    v_membership     public.group_memberships%ROWTYPE;
    v_has_membership boolean := false;
    v_member_count   integer;
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'No autenticado' USING ERRCODE = 'P0001';
    END IF;

    IF p_invitation_code IS NULL OR length(trim(p_invitation_code)) = 0 THEN
        RAISE EXCEPTION 'Código de invitación no válido' USING ERRCODE = 'P0001';
    END IF;

    SELECT * INTO v_group
    FROM public.trainer_groups
    WHERE upper(invitation_code) = upper(trim(p_invitation_code))
      AND is_active = true
    LIMIT 1;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Código de invitación no válido' USING ERRCODE = 'P0001';
    END IF;

    SELECT * INTO v_membership
    FROM public.group_memberships
    WHERE group_id = v_group.id
      AND client_id = v_user_id;

    v_has_membership := FOUND;

    IF v_has_membership AND v_membership.status = 'ACTIVE' THEN
        RAISE EXCEPTION 'Ya eres miembro de este grupo' USING ERRCODE = 'P0001';
    END IF;

    SELECT count(*) INTO v_member_count
    FROM public.group_memberships
    WHERE group_id = v_group.id
      AND status = 'ACTIVE';

    IF v_group.max_members IS NOT NULL AND v_member_count >= v_group.max_members THEN
        RAISE EXCEPTION 'El grupo está completo' USING ERRCODE = 'P0001';
    END IF;

    IF v_has_membership THEN
        UPDATE public.group_memberships
        SET status = 'ACTIVE',
            role = 'MEMBER',
            left_at = NULL,
            joined_at = now()
        WHERE id = v_membership.id
        RETURNING * INTO v_membership;
    ELSE
        INSERT INTO public.group_memberships (
            group_id,
            client_id,
            opposition_type_id,
            role,
            status
        ) VALUES (
            v_group.id,
            v_user_id,
            v_group.opposition_type_id,
            'MEMBER',
            'ACTIVE'
        )
        RETURNING * INTO v_membership;
    END IF;

    RETURN v_membership;
END;
$$;

REVOKE ALL ON FUNCTION public.join_group_by_code(text) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.join_group_by_code(text) FROM anon;
GRANT EXECUTE ON FUNCTION public.join_group_by_code(text) TO authenticated;

COMMENT ON FUNCTION public.join_group_by_code(text)
IS 'P-01: une al usuario autenticado a un grupo por código sin exponer la tabla trainer_groups.';
