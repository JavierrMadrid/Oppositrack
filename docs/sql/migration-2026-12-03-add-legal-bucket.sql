-- Bucket público para los documentos legales (privacidad y términos).
-- El contenido HTML se sube con la CLI o la API de Storage; la Edge Function
-- `legal` lo sirve con Content-Type text/html.

insert into storage.buckets (id, name, public)
values ('legal', 'legal', true)
on conflict (id) do update set public = true;
