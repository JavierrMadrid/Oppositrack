# Documentos legales públicos

Páginas estáticas para la política de privacidad y los términos y condiciones.

## URLs públicas actuales

La Edge Function `legal` sirve estas páginas con `Content-Type: text/html`
desde el bucket público `legal` de Supabase:

- `https://akdxazcgujwvmgbrlqzh.supabase.co/functions/v1/legal?doc=index`
- `https://akdxazcgujwvmgbrlqzh.supabase.co/functions/v1/legal?doc=privacy`
- `https://akdxazcgujwvmgbrlqzh.supabase.co/functions/v1/legal?doc=terms`

## Alternativa GitHub Pages

La carpeta `/docs` está preparada para GitHub Pages, pero requiere que estos
archivos estén publicados en `master`. GitHub Pages ya está activado en el
repositorio; cuando se haga push, las URLs serán:

- `https://javierrmadrid.github.io/Oppositrack/legal/`
- `https://javierrmadrid.github.io/Oppositrack/legal/privacy.html`
- `https://javierrmadrid.github.io/Oppositrack/legal/terms.html`

## Mantener el contenido

Las páginas fuente están en `docs/legal/*.html`. Después de editarlas, vuelve a
subirlas al bucket `legal` (Storage → `legal`) con `x-upsert: true`. La
función `legal` las sirve sin necesidad de redesplegar.

## Mantenimiento

El contenido de `privacy.html` y `terms.html` debe coincidir con las
pantallas `PrivacyScreen.kt` y `TermsScreen.kt`. Si cambias una sección,
actualiza la fecha de "Última actualización" en ambos sitios.
