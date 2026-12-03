# Credenciales y tokens

Mapa único de dónde se configura cada credencial. **Ningún secreto va al repositorio.**

## Regla de oro

| Secreto | Dónde va | Nunca va |
|---|---|---|
| URL/key de Supabase de la app | `local.properties` (gitignored) | `local.properties.example`, código, docs |
| Token de GitHub para OpenCode | `~/.config/opencode/github-token` (chmod 600) | `.bashrc`, repo |
| Token de Supabase para MCP/CLI | `~/.config/opencode/supabase-*.token` (chmod 600) o OAuth | `opencode.json` con el valor literal, repo |
| Web Client ID de Google | `local.properties` | repo |
| Client Secret de Google | Supabase Dashboard / Google Cloud | repo |
| `google-services.json` de Firebase | `androidApp/` (gitignored) | repo |
| Service account de FCM | `~/.config/oppositrack/*firebase-adminsdk*.json` (chmod 600) + secretos de Supabase | repo, chat |
| Secreto del webhook de push | `~/.config/oppositrack/webhook-secret` (chmod 600) + cabecera del Database Webhook | repo |

## Git

### Push/pull por SSH (configuración actual, recomendada)

- Clave: `~/.ssh/id_ed25519_github`
- Config: `~/.ssh/config` con `Host github.com` e `IdentityFile`
- Remoto: `git@github.com:JavierrMadrid/oppositrack.git`
- Verificación:

```bash
ssh -T git@github.com
git ls-remote --heads origin
```

Si responde `Hi JavierrMadrid! You've successfully authenticated`, Git ya funciona y **no necesitas token** para este repo.

### GitHub CLI / HTTPS

`gh` está autenticado en el keyring y configurado como credential helper:

```bash
gh auth status
gh auth setup-git
```

### Identidad de los commits

Configurada en local para este repo:

```bash
git config user.name
git config user.email
```

Valores actuales: `Javier Madrid Alba` / `javierr.ma93@gmail.com`. Para cambiarla:

```bash
git config user.name "Nombre"
git config user.email "correo@ejemplo.com"
```

## GitHub MCP de OpenCode

- Archivo: `~/.config/opencode/github-token`
- Lo usa `~/.config/opencode/opencode.json`:

```json
"headers": {
  "Authorization": "Bearer {file:~/.config/opencode/github-token}"
}
```

Para renovarlo:

1. Crea un PAT en <https://github.com/settings/tokens> (fine-grained, acceso al repo y `read:org`; añade `workflow` si tocas Actions).
2. Guarda el token en el archivo y ajusta permisos:

```bash
printf '%s' 'TU_TOKEN' > ~/.config/opencode/github-token
chmod 600 ~/.config/opencode/github-token
```

3. Comprueba: `opencode mcp list` debe mostrar `github connected`.

## Supabase: app Android/iOS

Archivo **local**, en la raíz del proyecto:

```properties
supabase.url=https://TU_PROJECT_REF.supabase.co
supabase.key=TU_ANON_O_PUBLISHABLE_KEY
google.web.client.id=TU_WEB_CLIENT_ID.apps.googleusercontent.com
```

- `local.properties` está en `.gitignore`.
- Android e iOS generan su `SupabaseConfig` en build desde este archivo.
- Los valores están en **Supabase Dashboard → Project Settings → API**:
  <https://supabase.com/dashboard/project/akdxazcgujwvmgbrlqzh/settings/api>
- El proyecto configurado actualmente en OpenCode es `akdxazcgujwvmgbrlqzh`. Si tu proyecto es otro, cambia también la URL y el `project_ref` del MCP.

Después de rellenarlo:

```bash
./gradlew :androidApp:assembleDebug
```

## Supabase MCP de OpenCode

La configuración está en `~/.config/opencode/opencode.json`:

```json
"supabase": {
  "type": "remote",
  "url": "https://mcp.supabase.com/mcp?project_ref=akdxazcgujwvmgbrlqzh&read_only=true"
}
```

### Opción recomendada: OAuth

1. En OpenCode ejecuta `/mcps`.
2. Selecciona `supabase` → **Authenticate**.
3. Inicia sesión y elige la organización/proyecto.
4. Verifica con `opencode mcp list`: debe aparecer `supabase connected`.

No requiere PAT.

### Opción CI/headless: PAT con scope de proyecto

No hay ningún PAT de Supabase guardado para Oppositrack. Para usar PAT en CI/headless:

1. Crea un token en <https://supabase.com/dashboard/account/tokens>, scope al proyecto `akdxazcgujwvmgbrlqzh` y permisos de solo lectura de base de datos.
2. Guárdalo en un archivo propio:

```bash
printf '%s' 'sbp_...' > ~/.config/opencode/supabase-oppositrack-token
chmod 600 ~/.config/opencode/supabase-oppositrack-token
```

3. Añade el header al MCP:

```json
"headers": {
  "Authorization": "Bearer {file:~/.config/opencode/supabase-oppositrack-token}"
}
```

4. `opencode mcp list`.

## Firebase / FCM

- Proyecto Firebase: `oppositrack-f95ba`.
- Configuración Android: `androidApp/google-services.json` (en `.gitignore`).
- Service account: `~/.config/oppositrack/*firebase-adminsdk*.json` con permisos
  `600`. Su contenido se sube a Supabase como `FCM_SERVICE_ACCOUNT_JSON`.
- Secretos de la Edge Function (Supabase → Edge Functions → Secrets):
  `FCM_PROJECT_ID`, `FCM_SERVICE_ACCOUNT_JSON` y `WEBHOOK_SECRET`.
- Archivo local listo para desplegar: `~/.config/oppositrack/push.env` (chmod 600).
- Secreto del Database Webhook: `~/.config/oppositrack/webhook-secret` (chmod
  600). Se usa en la cabecera `x-webhook-secret` del webhook
  `push-on-notification`.

Para rotar el service account: genera una clave nueva en Firebase, actualiza
`FCM_SERVICE_ACCOUNT_JSON` con `supabase secrets set` y vuelve a desplegar la
función si hace falta. Para rotar el secreto del webhook, cámbialo en Supabase y
en la cabecera del Database Webhook a la vez.

## Supabase: esquema y migraciones

- Scripts: `docs/sql/`, en el orden de `docs/sql/README.md`.
- Aplicación recomendada: **Supabase Dashboard → SQL Editor** del proyecto.
- CLI opcional: `npx supabase login --token ...`, `npx supabase link --project-ref ...`. Los scripts actuales son SQL manual, no un directorio `supabase/migrations`; no uses `db push` sin reorganizarlos.

## Google OAuth

- `google.web.client.id` en `local.properties`.
- El mismo Web Client ID en **Supabase → Authentication → Providers → Google**.
- Android Client ID + SHA-1 en Google Cloud Console.
- Client Secret solo en Supabase/Google Cloud, nunca en el repo.

## Verificación rápida

```bash
# Git
ssh -T git@github.com
env -u GITHUB_TOKEN gh auth status
git config user.name && git config user.email

# OpenCode
opencode mcp list

# App
grep -E '^(supabase|google)' local.properties
./gradlew :androidApp:assembleDebug
```

## Estado actual en este equipo

- Git por SSH: funciona.
- `gh` con keyring: funciona; se eliminó el `GITHUB_TOKEN` inválido de `~/.bashrc` y `~/.config/environment.d/github.conf`. Reinicia OpenCode si el proceso actual conserva la variable antigua.
- GitHub MCP: conectado con `~/.config/opencode/github-token`.
- `local.properties`: configurado con el proyecto `akdxazcgujwvmgbrlqzh`, su publishable key y el Web Client ID de Google.
- Supabase MCP: conectado (modo `read_only`) tras corregir el `project_ref`. El MCP temporal de escritura se usó solo para aplicar el esquema y se eliminó.
- Token antiguo `~/.config/opencode/supabase-token` (scoped a DivvyUp): eliminado.
- Base de datos: esquema aplicado a 2026-12-03 (18 tablas, incluidas `test_goals`, `messages`, `opposition_calls` y `push_tokens`, RLS en todas, buckets `profile-images` y `legal`, trigger de perfil, 20 oposiciones y 92 pruebas físicas). Las migraciones se aplicaron desde el SQL Editor porque el MCP está en `read_only`.
- Pendiente: ejecutar la app en dispositivo/emulador y validar login, Google y flujos reales.
