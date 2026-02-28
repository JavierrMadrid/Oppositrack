-- =============================================================================
-- Migration: 2026-02-27 — Storage bucket para fotos de perfil
-- =============================================================================
--
-- Crea el bucket `profile-images` (público) y sus políticas RLS para que:
--   - Cualquiera pueda leer las imágenes (bucket público, necesario para
--     mostrarlas sin autenticación en el cliente).
--   - Solo el propio usuario pueda subir/actualizar/eliminar su imagen
--     (el fichero se llama <uuid>.jpg, igual que su user id).
--
-- Ejecutar en: Supabase SQL Editor
-- =============================================================================

-- 1. Crear el bucket (idempotente: no falla si ya existe)
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
    'profile-images',
    'profile-images',
    true,           -- bucket público: las URLs no requieren token
    5242880,        -- 5 MB máximo por imagen
    ARRAY['image/jpeg', 'image/jpg', 'image/png', 'image/webp']
)
ON CONFLICT (id) DO UPDATE
    SET public           = true,
        file_size_limit  = 5242880,
        allowed_mime_types = ARRAY['image/jpeg', 'image/jpg', 'image/png', 'image/webp'];

-- 2. SELECT: cualquiera puede leer las imágenes de perfil (público)
DROP POLICY IF EXISTS "profile_images_select" ON storage.objects;
CREATE POLICY "profile_images_select"
ON storage.objects FOR SELECT
TO public
USING (bucket_id = 'profile-images');

-- 3. INSERT: solo el propio usuario puede subir su imagen
--    El fichero debe llamarse exactamente <auth.uid()>.jpg
DROP POLICY IF EXISTS "profile_images_insert" ON storage.objects;
CREATE POLICY "profile_images_insert"
ON storage.objects FOR INSERT
TO authenticated
WITH CHECK (
    bucket_id = 'profile-images'
    AND name = auth.uid()::text || '.jpg'
);

-- 4. UPDATE: solo el propio usuario puede reemplazar su imagen (upsert)
DROP POLICY IF EXISTS "profile_images_update" ON storage.objects;
CREATE POLICY "profile_images_update"
ON storage.objects FOR UPDATE
TO authenticated
USING (
    bucket_id = 'profile-images'
    AND name = auth.uid()::text || '.jpg'
);

-- 5. DELETE: solo el propio usuario puede borrar su imagen
DROP POLICY IF EXISTS "profile_images_delete" ON storage.objects;
CREATE POLICY "profile_images_delete"
ON storage.objects FOR DELETE
TO authenticated
USING (
    bucket_id = 'profile-images'
    AND name = auth.uid()::text || '.jpg'
);

-- Verificar
DO $$
BEGIN
    RAISE NOTICE '✅ Bucket profile-images creado/actualizado con políticas RLS';
END;
$$;
