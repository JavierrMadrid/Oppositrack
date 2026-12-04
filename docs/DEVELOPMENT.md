# Desarrollo

Guía práctica para configurar, compilar, probar y extender Oppositrack.

## Requisitos

| Herramienta | Versión | Notas |
|---|---|---|
| JDK | 21 | El módulo Android compila a Java 21; el módulo KMP a Java 11. |
| Android Studio | Última estable con soporte KMP | Para Android y edición de Compose. |
| Android SDK | Platform 37.1 + Build Tools 37 | `compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 24`. |
| Xcode | 16+ | Solo macOS. Deployment target actual: iOS 18.2. |
| Gradle | 9.9.3 (wrapper) | No instales Gradle global. |

Las versiones de Kotlin, Compose, AGP y librerías están centralizadas en `gradle/libs.versions.toml`. El wrapper en `gradle/wrapper/gradle-wrapper.properties` fija Gradle.

Instala el SDK 37.1 si no lo tienes:

```bash
sdkmanager "platforms;android-37.1" "build-tools;37.0.0"
```

## Puesta en marcha

### 1. Clonar y configurar credenciales

```bash
git clone git@github.com:JavierrMadrid/oppositrack.git
cd oppositrack
cp local.properties.example local.properties
```

Edita `local.properties`:

```properties
supabase.url=https://TU_PROJECT_ID.supabase.co
supabase.key=TU_SUPABASE_ANON_KEY
google.web.client.id=TU_WEB_CLIENT_ID.apps.googleusercontent.com
```

`local.properties` está en `.gitignore`. Nunca lo subas al repositorio. El mapa completo de tokens (Git, GitHub MCP, Supabase MCP y Google) está en **[CREDENTIALS.md](CREDENTIALS.md)**.

Android e iOS generan su `SupabaseConfig` en build desde `local.properties`: `composeApp/build/generated/supabase/androidMain/...` y `.../iosMain/...`. El módulo KMP ya no usa `BuildConfig` (el plugin Android-KMP no lo soporta).

### 2. Configurar Supabase

1. Crea un proyecto en [supabase.com](https://supabase.com).
2. Copia la URL y la `anon key` a `local.properties`.
3. Ejecuta el setup base y las migraciones en orden. Consulta `docs/sql/README.md`.
4. Ejecuta el seed de pruebas físicas si quieres el catálogo inicial. Si ya tienes usuarios de prueba, puedes cargar `docs/sql/seed-2026-12-02-dataset-pruebas-completas.sql` para tener entrenamientos, resultados, grupos y notificaciones de demo.
5. En **Authentication → Providers**:
   - Email habilitado.
   - Google habilitado si vas a usar el login nativo.
6. En **Authentication → URL Configuration**, añade las URLs de redirección que use tu proyecto.

La verificación de email es opcional. Si está activada, el registro no devuelve sesión y el perfil se crea con el trigger de `auth.users`.

### 3. Google Sign-In (Android)

1. Crea un proyecto en Google Cloud Console.
2. Habilita Google Identity Services.
3. Crea un **Web Client ID** y un **Android Client ID**.
4. Registra el package `com.oppositrack.app` y el SHA-1 de tu keystore de debug/release.
5. Copia el **Web Client ID** a `local.properties` y configúralo en Supabase → Auth → Google.
6. Añade el Client Secret y el redirect URI en Google Cloud Console.

El flujo Android usa **Credential Manager** directamente: obtiene el ID token y lo intercambia con Supabase Auth. No usa el plugin `compose-auth`.

### Google Sign-In en iOS (pendiente)

La implementación iOS es un stub. Para activarla:

1. Añade el SDK nativo de Google (CocoaPods o Swift Package Manager) al proyecto Xcode.
2. Configura el `REVERSED_CLIENT_ID` como URL scheme en `iosApp/iosApp/Info.plist`.
3. Implementa el flujo nativo en `composeApp/src/iosMain/.../GoogleSignIn.ios.kt` y entrega el ID token a Supabase Auth.
4. Prueba el login en un dispositivo real.

### Deep links de Auth

La confirmación de email y la recuperación de contraseña vuelven a la app
mediante `com.oppositrack.app://auth-callback`:

- Android: intent filter en `AndroidManifest.xml`, `launchMode="singleTop"` y
  `MainActivity.onNewIntent` → `handleAuthDeepLinkIntent`.
- iOS: `CFBundleURLTypes` en `Info.plist` y `onOpenURL` en `ContentView` →
  `DeepLinkHandlerKt.handleAuthDeepLink`.
- Cliente Supabase: `scheme` y `host` en `install(Auth)`
  (`core/data/SupabaseClient.kt`).
- Supabase Dashboard → Auth → URL Configuration → Additional Redirect URLs:
  añade `com.oppositrack.app://auth-callback`.

El scheme coincide con el `applicationId`/bundle ID. Si cambia la identidad hay
que actualizar `AuthDeepLink.kt`, el manifest, el `Info.plist` y la redirect URL
de Supabase.

### Realtime del chat

- La tabla `messages` debe estar en la publicación `supabase_realtime`:

  ```sql
  alter publication supabase_realtime add table public.messages;
  ```

- El cliente instala el plugin `Realtime` en `core/data/SupabaseClient.kt`.
- En Android se usa **OkHttp** (`ktor-client-okhttp`). El motor
  `ktor-client-android` no soporta WebSockets y el canal falla con
  `Engine doesn't support WebSocketCapability`.
- `ChatRepositoryImp.observeMessages` crea un canal por conversación
  (`chat:<trainerId>:<clientId>`) y escucha los INSERT de `messages`.

### Push Android (FCM)

Requisitos locales:

1. Crear el proyecto `oppositrack-f95ba` en Firebase y la app Android
   `com.oppositrack.app`.
2. Descargar `google-services.json` en `androidApp/google-services.json`
   (gitignored).
3. Guardar el JSON de la service account fuera del repo, por ejemplo
   `~/.config/oppositrack/*-firebase-adminsdk-*.json` con permisos 600.

La app registra el token FCM en `public.push_tokens` al iniciar sesión y lo
borra al cerrar sesión. La tabla se crea con
`docs/sql/migration-2026-12-03-add-push-tokens.sql`.

Los Database Webhooks requieren la extensión `pg_net`; en este proyecto ya está
habilitada.

### Desplegar la Edge Function de push

Autentica la CLI una vez:

```bash
npx supabase login
```

Prepara el archivo local de secretos (nunca en el repo):

```bash
# ~/.config/oppositrack/push.env
FCM_PROJECT_ID=oppositrack-f95ba
FCM_SERVICE_ACCOUNT_JSON='{"type":"service_account",...}'
WEBHOOK_SECRET=<secreto-aleatorio>
```

Despliega y sube los secretos:

```bash
npx supabase secrets set --env-file ~/.config/oppositrack/push.env \
  --project-ref akdxazcgujwvmgbrlqzh
npx supabase functions deploy send-push-notification \
  --project-ref akdxazcgujwvmgbrlqzh
```

En Supabase → Database → Webhooks crea uno sobre `notifications` (evento
`INSERT`) que haga POST a:

```text
https://akdxazcgujwvmgbrlqzh.supabase.co/functions/v1/send-push-notification
```

con la cabecera:

```text
x-webhook-secret: <valor de ~/.config/oppositrack/webhook-secret>
```

La función se despliega con `verify_jwt = false` (ver `supabase/config.toml`)
porque la autenticación se hace con ese secreto compartido.

### Widget y recordatorios locales (Android, P-20)

Dependencia añadida: `androidx.work:work-runtime-ktx` **solo en `androidApp`**
(versión en `gradle/libs.versions.toml`). No toca `commonMain` ni iOS.

Flujo:

1. `HomeViewModel` deriva un `WidgetSnapshot` (próximo entrenamiento, racha y
   fecha de examen) de los datos que ya tiene y lo guarda en `WidgetCache`
   (`multiplatform-settings`, SharedPreferences en Android). Si el contenido
   visible cambió, llama a `refreshHomeWidget()`.
2. El `actual` Android envía un broadcast explícito a la propia app;
   `HomeWidgetProvider` actualiza todos los widgets con `RemoteViews`
   (`androidApp/src/main/res/layout/widget_home.xml`). No se usa Glance.
3. En Ajustes, `TrainingReminderManager` guarda el ajuste y llama a
   `syncReminderSchedule()`. El receptor `ReminderSyncReceiver` programa o
   cancela un único `PeriodicWorkRequest` de 1 día con nombre fijo
   (`oppositrack_daily_training_reminder`).
4. `TrainingReminderWorker` lee `TrainingReminderStore` y `WidgetCache`,
   construye el texto en shared (`buildReminderContent`) y publica la
   notificación local en el canal `oppositrack_training_reminders`.

El archivo de preferencias que comparten la app y el worker es el que usa la
librería no-arg: `<applicationId>_preferences` (en este proyecto,
`com.oppositrack.app_preferences`). No lo leas/edites desde otro sitio: usa
`WidgetCache` y `TrainingReminderStore`.

iOS: los `actual` de `refreshHomeWidget()` y `syncReminderSchedule()` son
no-op. Crear el widget y las notificaciones requiere Xcode/macOS (ver
`docs/FEATURES.md`).

### RGPD: exportar y borrar cuenta

Tres Edge Functions:

- `export-account-data`: devuelve un JSON con todos los datos personales del
  usuario autenticado.
- `delete-account`: borra el avatar y `auth.users` con `service_role`; las FKs
  en cascada limpian el resto. La app limpia la sesión local después.
- `legal`: sirve la política de privacidad y los términos desde el bucket
  público `legal` con `Content-Type: text/html`.

Despliegue:

```bash
npx supabase functions deploy delete-account export-account-data legal \
  --remote=akdxazcgujwvmgbrlqzh --use-api --yes
```

El bucket se crea con
`docs/sql/migration-2026-12-03-add-legal-bucket.sql`. Las páginas fuente están
en `docs/legal/`; después de editarlas, vuelve a subirlas al bucket (Storage →
`legal`). URLs públicas actuales:

- `https://akdxazcgujwvmgbrlqzh.supabase.co/functions/v1/legal?doc=privacy`
- `https://akdxazcgujwvmgbrlqzh.supabase.co/functions/v1/legal?doc=terms`

### 4. Compilar y ejecutar

```bash
# APK debug
./gradlew :androidApp:assembleDebug

# Instalar en un dispositivo/emulador conectado
./gradlew :androidApp:installDebug

# Compilar solo el código compartido + Android
./gradlew :composeApp:compileAndroidMain

# Compilar el target iOS (cross-compile en Linux/macOS)
./gradlew :composeApp:compileKotlinIosSimulatorArm64

# Framework para Xcode (macOS)
./gradlew :composeApp:embedAndSignAppleFrameworkForXcode
```

Abre `androidApp` en Android Studio para ejecutar en Android. Para iOS, abre `iosApp/iosApp.xcodeproj` en Xcode después de generar el framework.

## Tests

```bash
# Tests JVM/Android (rápidos, sin red)
./gradlew :composeApp:testAndroidHostTest

# Suite completa (incluye targets nativos; puede requerir macOS para ejecutar iOS)
./gradlew :composeApp:allTests

# Un test concreto
./gradlew :composeApp:testAndroidHostTest --tests "*FakeRepositoriesQuickTest*"
```

La estrategia y el inventario de tests están en `docs/TESTING.md`.

## Estructura

```
oppositrack/
├── androidApp/                 # Application Android (MainActivity, Manifest, recursos)
├── composeApp/                 # Módulo KMP compartido
│   └── src/
│       ├── commonMain/         # UI, ViewModels, dominio, datos, DI
│       ├── androidMain/        # SupabaseConfig, Google Sign-In, ImagePicker, Share
│       ├── iosMain/            # SupabaseConfig generado, stubs y adaptadores iOS
│       └── commonTest/         # Tests y fakes in-memory
├── iosApp/                     # Wrapper SwiftUI + proyecto Xcode
├── docs/                       # Documentación y SQL
├── supabase/functions/         # Edge Functions (push)
├── gradle/libs.versions.toml   # Catálogo de versiones
└── .opencode/                  # Agentes de IA del proyecto
```

### Configuración Android (AGP 9)

- `composeApp` aplica `org.jetbrains.kotlin.multiplatform` + `com.android.kotlin.multiplatform.library` y configura el target dentro de `kotlin { android { ... } }`.
- `androidApp` aplica solo `com.android.application` y el plugin de Compose; AGP 9 trae Kotlin integrado, así que **no** se aplica `kotlin("android")`.
- El plugin Android-KMP no soporta `BuildConfig`; `SupabaseConfig` se genera como código Kotlin para Android e iOS desde `local.properties`.
- Los tests de host del módulo KMP se habilitan explícitamente con `withHostTestBuilder {}.configure {}` dentro de `kotlin { android { ... } }`.
- `compileSdk` es 37.1 porque Compose Multiplatform 1.13 lo exige; `targetSdk` es 37.

### Capas y paquetes

```
com.oppositrack
├── core/
│   ├── data/           # SupabaseClientProvider, SupabaseConfig (expect/actual)
│   ├── domain/         # UseCase, ParamsUseCase, NoParamsUseCase
│   ├── presentation/   # BaseViewModel, UiState, UiEvent
│   └── util/           # Result<T>, formateo multiplataforma
├── domain/
│   ├── model/          # Entidades y enums
│   ├── repository/     # Interfaces
│   └── usecase/        # Casos de uso por feature
├── data/
│   └── repository/     # Implementaciones Supabase + DTOs + mappers
├── di/                 # Módulos Koin
└── presentation/
    ├── auth/ calendar/ dashboard/ group/ history/ home/ main/
    ├── note/ notifications/ opposition/ profile/ result/ settings/
    ├── stats/ template/ trainer/ training/ trainings/
    ├── components/     # Componentes reutilizables
    ├── navigation/     # Screen.kt, NavGraph.kt
    ├── theme/          # Color, Type, Shape, Theme
    └── util/           # expect/actual de plataforma
```

## Flujo de trabajo

- `master` es la rama principal del repositorio.
- Para cambios grandes, usa una rama `feat/...` o `fix/...` y abre PR.
- No hay CI configurado actualmente; la verificación es local (build Android, tests y compilación iOS).
- Evita commits mezclando refactors masivos con cambios funcionales.
- No subas `local.properties`, keystores ni secretos.

## Convenciones

- **Idioma**: código e identificadores en inglés; textos de UI, comentarios y documentación en español.
- **Nombres**: `PascalCase` clases, `camelCase` funciones/propiedades, `UPPER_SNAKE_CASE` constantes.
- **Paquetes**: `com.oppositrack.{capa}.{feature}`.
- **Errores**: los repositorios devuelven `Result<T>`; no lanzan excepciones hacia la UI.
- **Estado**: inmutable; se actualiza con `updateState { copy(...) }`.
- **Coroutines**: usa `launch { }` de `BaseViewModel`; nunca `GlobalScope`.
- **MVI**: `State` + `Event` + `ViewModel` + `Screen`. La navegación se dispara desde la pantalla o el `NavGraph`, no desde el ViewModel.
- **Multiplataforma**: nada de APIs JVM en `commonMain`. Para plataforma, `expect/actual`.
- **Supabase**: no hardcodees credenciales; usa `SupabaseConfig` (generada en build).
- **Tests**: fakes in-memory, sin red ni Supabase real.
- **Commits**: Conventional Commits (`feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `chore:`).

No hay ktlint, detekt ni spotless configurados. El repositorio incluye `.editorconfig` (UTF-8, LF, 4 espacios en Kotlin y 2 en Markdown/JSON/YAML). Si añades un formateador, aplícalo solo a los archivos que toques para no generar un diff masivo.

## Añadir una funcionalidad

1. **Modelo** en `domain/model` si hace falta.
2. **Interfaz** en `domain/repository` y método en la implementación de `data/repository`.
3. **Caso de uso** en `domain/usecase/{feature}` con `operator fun invoke`.
4. **Koin**: registra repositorio y caso de uso en `di/AppModule.kt`.
5. **Estado/eventos/ViewModel** en `presentation/{feature}`.
6. **Pantalla** Compose y `@Preview` si aplica.
7. **Navegación**: ruta en `navigation/Screen.kt` y entrada en `NavGraph.kt`.
8. **Tests** con fakes y, si aplica, test del ViewModel.
9. **Documentación**: actualiza `docs/FEATURES.md` o `docs/DATA_MODEL.md` si cambia el comportamiento o el esquema.
10. **Verificación**: build Android, tests y compilación iOS.

### Añadir código de plataforma

```kotlin
// commonMain
expect fun miFuncion(): String

// androidMain
actual fun miFuncion(): String = "Android"

// iosMain
actual fun miFuncion(): String = "iOS"
```

Ejemplos existentes: `GoogleSignIn`, `ImagePicker`, `ShareUtils`, `SupabaseConfig`, `installPlatformAuth`.

## Actualizar dependencias

1. Cambia la versión en `gradle/libs.versions.toml`.
2. Comprueba compatibilidad Kotlin ↔ Compose Multiplatform ↔ AGP ↔ Gradle ↔ KSP.
3. Actualiza en bloque las versiones que dependen entre sí (Kotlin/Compose/AGP).
4. Ejecuta:
   ```bash
   ./gradlew :androidApp:assembleDebug
   ./gradlew :composeApp:testAndroidHostTest
   ./gradlew :composeApp:compileKotlinIosSimulatorArm64
   ```
5. AGP 9 ya está aplicado: el módulo KMP usa `com.android.kotlin.multiplatform.library` y `androidApp` usa Kotlin integrado de AGP 9. Para futuras actualizaciones, no vuelvas a aplicar `org.jetbrains.kotlin.android` en `androidApp` ni `com.android.library` en `composeApp`.

No actualices material-icons-extended más allá de 1.7.3 si no hay una versión nueva compatible.

Cambios de API encontrados al subir a Compose Multiplatform 1.13 / Material3 1.5:

- `MenuAnchorType` pasó a llamarse `ExposedDropdownMenuAnchorType` en `ExposedDropdownMenuBox`.
- Evita APIs JVM en `commonMain`; usa `formatDecimals` o `padStart` en lugar de `String.format`.

## Troubleshooting

### El build falla por configuración de Supabase

Comprueba que `local.properties` existe y tiene `supabase.url` y `supabase.key`. En iOS, borra `composeApp/build/generated/supabase` y vuelve a compilar.

### Google Sign-In falla en Android

- SHA-1 registrado en Google Cloud Console.
- Package name correcto (`com.oppositrack.app`).
- Web Client ID en `local.properties` y en Supabase.
- Client Secret y redirect URI en Google Cloud Console.
- Si Supabase devuelve error de reauth, cierra sesión y reintenta.

### iOS no compila por APIs JVM

Busca `String.format`, `java.*`, `Locale`, `System.*` en `commonMain`. Usa formateo multiplataforma (`padStart`, redondeo manual, `kotlinx.datetime`).

### Configuration cache

El proyecto tiene `org.gradle.configuration-cache=true`. Las tareas personalizadas deben usar `@Input`/`@OutputDirectory` y no capturar objetos del script de Gradle. Si algo falla, revisa `build/reports/configuration-cache`.

### Tests de iOS

`compileKotlinIosSimulatorArm64` compila en Linux, pero ejecutar tests de iOS requiere macOS con simulador. No interpretes un `allTests` fallido en Linux como un fallo de código sin leer qué tarea falló.

### La app arranca sin datos

- ¿Se ejecutaron las migraciones y el seed?
- ¿La oposición está activa?
- ¿El usuario tiene `opposition_id`?
- ¿Las políticas RLS permiten leer sus datos?

## Checklist de release

- [x] Identidad de código: `com.oppositrack.app` en Android (namespace y applicationId) e iOS (bundle ID).
- [ ] Registrar el package/bundle en Google Cloud, Firebase y las tiendas.
- [ ] Configurar keystore de release y signing.
- [ ] Activar minify/R8 y probar la release.
- [ ] Revisar ProGuard/R8 keep rules.
- [ ] Verificar RLS en producción.
- [ ] Revisar textos legales, privacidad y términos.
- [ ] Probar login email y Google en dispositivo real.
- [ ] Probar iOS en dispositivo real.
- [ ] Configurar CI (build Android + tests + compilación iOS en macOS).
- [ ] Versionar con `versionCode`/`versionName` y tag.
