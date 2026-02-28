-- =============================================================================
-- Migration: 2026-02-28 — Trigger auto-crea perfil + verificación de email
-- =============================================================================
--
-- PROBLEMA: con la verificación de email activada en Supabase Auth,
-- el registro ya no devuelve sesión inmediata, así que la app no puede
-- crear el perfil en 'profiles' justo después del signup.
--
-- SOLUCIÓN: trigger en auth.users que inserta automáticamente en profiles
-- cada vez que se crea un nuevo usuario de auth (email/password O Google OAuth2).
--
-- Esto también simplifica la lógica de la app:
--   - Registro email/password: el perfil se crea por el trigger al confirmar
--     la cuenta (auth.users.email_confirmed_at pasa de null a timestamp), o
--     en algunos setups, en el INSERT inicial.
--   - Google OAuth2: el perfil se crea al primer login (trigger en INSERT).
--
-- INSTRUCCIONES ADICIONALES (Supabase Dashboard — manual):
--   1. Authentication → Providers → Email → "Confirm email": activar
--   2. Authentication → Email Templates → Confirmation: personalizar si se desea
--
-- Ejecutar en: Supabase SQL Editor
-- =============================================================================

-- 1. Función que crea el perfil
CREATE OR REPLACE FUNCTION public.handle_new_auth_user()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    user_name       text;
    user_role       text;
    sub_type        text;
    user_avatar_url text;
BEGIN
    -- Nombre: prioridad (1) metadata 'name', (2) 'full_name' (Google), (3) parte local del email
    user_name := COALESCE(
        NEW.raw_user_meta_data->>'name',
        NEW.raw_user_meta_data->>'full_name',
        split_part(NEW.email, '@', 1)
    );

    -- Rol: viene como metadata en registro manual; Google siempre es CLIENT
    user_role := COALESCE(NEW.raw_user_meta_data->>'role', 'CLIENT');
    IF user_role NOT IN ('CLIENT', 'TRAINER') THEN
        user_role := 'CLIENT';
    END IF;

    -- Tipo de suscripción según rol
    sub_type := CASE user_role
        WHEN 'TRAINER' THEN 'TRAINER_BASIC'
        ELSE 'FREE'
    END;

    -- Avatar de Google (solo disponible en OAuth2)
    user_avatar_url := COALESCE(
        NEW.raw_user_meta_data->>'avatar_url',
        NEW.raw_user_meta_data->>'picture'
    );

    -- Insertar perfil (ON CONFLICT: no sobreescribir si ya existe)
    INSERT INTO public.profiles (
        id,
        email,
        name,
        role,
        subscription_type,
        profile_image_url,
        created_at,
        updated_at
    ) VALUES (
        NEW.id,
        COALESCE(NEW.email, ''),
        user_name,
        user_role,
        sub_type,
        user_avatar_url,
        NOW(),
        NOW()
    )
    ON CONFLICT (id) DO NOTHING;

    RETURN NEW;
END;
$$;

-- 2. Trigger: se dispara tras cada INSERT en auth.users
DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
    AFTER INSERT ON auth.users
    FOR EACH ROW
    EXECUTE FUNCTION public.handle_new_auth_user();

-- Verificar
DO $$
BEGIN
    RAISE NOTICE '✅ Trigger handle_new_auth_user creado en auth.users';
    RAISE NOTICE '   Recuerda activar "Confirm email" en Supabase Dashboard → Authentication → Providers → Email';
END;
$$;
