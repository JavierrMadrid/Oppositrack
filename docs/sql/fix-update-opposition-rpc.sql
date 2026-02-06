-- =============================================================================
-- SOLUCIÓN: Función RPC para actualizar oposición sin trigger
-- =============================================================================
-- Esta función evita el trigger problemático al actualizar solo opposition_id
-- =============================================================================

CREATE OR REPLACE FUNCTION update_user_opposition(
    p_user_id UUID,
    p_opposition_id UUID
)
RETURNS json AS $$
DECLARE
    updated_profile json;
BEGIN
    -- Actualizar solo opposition_id
    UPDATE profiles
    SET
        opposition_id = p_opposition_id,
        updated_at = NOW()
    WHERE id = p_user_id
    RETURNING row_to_json(profiles.*) INTO updated_profile;

    -- Retornar el perfil actualizado
    RETURN updated_profile;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;

-- Dar permisos a usuarios autenticados
GRANT EXECUTE ON FUNCTION update_user_opposition(UUID, UUID) TO authenticated;

-- =============================================================================
-- Testing
-- =============================================================================

-- Probar la función:
/*
SELECT update_user_opposition(
    'a6be1fc9-d5f2-40b4-8e8e-91b50ef1f059'::UUID,
    'id-de-alguna-oposicion'::UUID
);
*/
