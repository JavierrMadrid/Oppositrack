-- =============================================================================
-- OPPOSITRACK — STORAGE: BUCKET DE IMÁGENES DE PERFIL
-- =============================================================================
-- Ejecutar en: Supabase SQL Editor
-- Depende de: 01-setup-completo.sql (tabla profiles debe existir)
--
-- Qué hace:
--   - Crea (o actualiza) el bucket 'profile-images' como público
--   - Configura las políticas RLS del storage:
--       · Lectura pública (sin autenticación)
--       · Escritura solo del propio usuario (fichero = <uuid>.jpg)
--
-- Convención de nombres: el fichero DEBE llamarse exactamente <auth.uid()>.jpg
-- =============================================================================

-- 1. Crear bucket (idempotente: actualiza si ya existe)
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
    'profile-images',
    'profile-images',
    true,           -- Público: las URLs no requieren token
    5242880,        -- Límite: 5 MB por imagen
    ARRAY['image/jpeg', 'image/jpg', 'image/png', 'image/webp']
)
ON CONFLICT (id) DO UPDATE
    SET public             = true,
        file_size_limit    = 5242880,
        allowed_mime_types = ARRAY['image/jpeg', 'image/jpg', 'image/png', 'image/webp'];

-- 2. SELECT: cualquiera puede ver imágenes de perfil (bucket público)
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
        AND name  = auth.uid()::text || '.jpg'
    );

-- 4. UPDATE: solo el propio usuario puede reemplazar su imagen (upsert)
DROP POLICY IF EXISTS "profile_images_update" ON storage.objects;
CREATE POLICY "profile_images_update"
    ON storage.objects FOR UPDATE
    TO authenticated
    USING (
        bucket_id = 'profile-images'
        AND name  = auth.uid()::text || '.jpg'
    );

-- 5. DELETE: solo el propio usuario puede borrar su imagen
DROP POLICY IF EXISTS "profile_images_delete" ON storage.objects;
CREATE POLICY "profile_images_delete"
    ON storage.objects FOR DELETE
    TO authenticated
    USING (
        bucket_id = 'profile-images'
        AND name  = auth.uid()::text || '.jpg'
    );

-- Verificación
DO $$
BEGIN
    RAISE NOTICE '✅ Bucket profile-images creado/actualizado con políticas RLS';
    RAISE NOTICE '   Tamaño máximo: 5 MB | Formatos: jpeg, jpg, png, webp';
    RAISE NOTICE '   Convención: el fichero debe llamarse <user_uuid>.jpg';
END;
$$;
