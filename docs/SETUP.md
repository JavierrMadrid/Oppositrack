# Setup Guide — Oppositrack

**Actualizado**: 2026-02-28

---

## Requisitos

| Herramienta | Versión mínima | Notas |
|-------------|----------------|-------|
| JDK | 17+ | Recomendado: 21 |
| Android Studio | Ladybug+ | Con plugin KMP |
| Xcode | 15+ | Solo macOS, para iOS |
| Gradle | 8.x | Incluido via wrapper |

---

## 1. Configuración inicial

### 1.1 Clonar el repositorio

```bash
git clone <repository-url>
cd Oppositrack
```

### 1.2 Crear `local.properties`

```bash
cp local.properties.example local.properties
```

Editar `local.properties` con tus credenciales:

```properties
# Supabase
supabase.url=https://TU_PROJECT_ID.supabase.co
supabase.key=TU_SUPABASE_ANON_KEY

# Google OAuth2 (solo necesario para Google Sign-In en Android)
google.web.client.id=TU_WEB_CLIENT_ID.apps.googleusercontent.com
```

> `local.properties` está en `.gitignore` — nunca lo commits.

---

## 2. Configuración de Supabase

### 2.1 Crear proyecto

1. Ir a [supabase.com](https://supabase.com) → New Project
2. Anotar la **URL** y la **anon key** del proyecto
3. Copiarlas a `local.properties`

### 2.2 Ejecutar migraciones SQL

En Supabase Dashboard → SQL Editor, ejecutar en orden:

```
docs/sql/00-setup-completo-unificado.sql
docs/sql/migration-2026-02-06-add-gender.sql
docs/sql/migration-2026-02-06-fix-test-results-rls.sql
docs/sql/migration-2026-02-10-add-trainer-invitations.sql
docs/sql/migration-2026-02-15-fix-trainer-view-clients-rls.sql
docs/sql/migration-2026-02-16-fix-group-memberships-rls.sql
docs/sql/migration-2026-02-16-training-templates.sql
docs/sql/migration-2026-02-17-add-trainer-assigned-type.sql
docs/sql/migration-2026-02-17-remove-target-value.sql
docs/sql/migration-2026-02-18-add-training-template-fields.sql
docs/sql/migration-2026-02-20-decouple-exercises-from-physical-tests.sql
docs/sql/migration-2026-02-20-fix-rls-training-completion.sql
docs/sql/migration-2026-02-25-add-note-type-and-color.sql
docs/sql/migration-2026-02-25-fix-trainer-view-client-own-trainings.sql
docs/sql/migration-2026-02-27-make-client-email-optional.sql
docs/sql/migration-2026-02-27-profile-images-storage.sql
```

### 2.3 Configurar Auth

En Supabase Dashboard → Authentication → Providers:
- **Email**: habilitado (confirmar email: desactivado para desarrollo)
- **Google**: habilitado (ver sección Google OAuth2 más abajo)

---

## 3. Google OAuth2 (Android)

El login con Google usa **Credential Manager** (nativo, sin navegador) en Android.

### 3.1 Crear proyecto en Google Cloud Console

1. Ir a [console.cloud.google.com](https://console.cloud.google.com)
2. Crear proyecto o seleccionar el existente
3. Habilitar la API **"Google Identity Services"**
4. En **Credenciales → Crear credencial → ID de cliente OAuth2**:
   - Tipo: **Aplicación web** → anotar el Client ID (termina en `.apps.googleusercontent.com`)
   - Tipo: **Android** → introducir el package name (`com.example.oppositrack`) y el SHA-1 del keystore

### 3.2 Configurar Supabase

En Supabase Dashboard → Authentication → Providers → Google:
- **Client ID**: el Web Client ID del paso anterior
- **Client Secret**: el secret del Web Client ID
- **Authorized redirect URI**: copiarlo y añadirlo en Google Cloud Console → Credenciales → URIs de redireccionamiento autorizadas

### 3.3 Añadir el Web Client ID a `local.properties`

```properties
google.web.client.id=XXXX-xxxx.apps.googleusercontent.com
```

### 3.4 iOS — Google Sign-In (pendiente)

Google Sign-In nativo para iOS requiere el pod `GoogleSignIn` via CocoaPods:

1. Añadir a `iosApp/Podfile`:
   ```ruby
   pod 'GoogleSignIn', '~> 7.0'
   ```
2. Ejecutar `pod install` desde `iosApp/`
3. Configurar el URL scheme en `iosApp/iosApp/Info.plist`
4. Añadir `REVERSED_CLIENT_ID` como URL scheme
5. Actualizar `iOSApp.swift` para delegar URLs a Supabase Auth

Hasta que se configure, el botón de Google en iOS muestra un mensaje informativo.

---

## 4. Compilar y ejecutar

### Android

```bash
# Debug APK
./gradlew :androidApp:assembleDebug

# Instalar en dispositivo/emulador
./gradlew :androidApp:installDebug

# Compilar solo el módulo common
./gradlew :composeApp:compileKotlinAndroid
```

### iOS

```bash
# Compilar framework KMP (necesario antes de Xcode)
./gradlew :composeApp:embedAndSignAppleFrameworkForXcode

# Luego: abrir iosApp/iosApp.xcodeproj en Xcode y ejecutar
```

### Tests

```bash
./gradlew test
# 29 tests, ~80ms, 0 coste Supabase
```

---

## 5. Credenciales de prueba

```
Cliente:    client@test.com   / 123456
Entrenador: trainer@test.com  / 123456
```

---

## 6. Troubleshooting

### Error "No bucket profile-images"
Ejecutar la migración `migration-2026-02-27-profile-images-storage.sql` en Supabase.

### Error "GOOGLE_WEB_CLIENT_ID vacío"
Añadir `google.web.client.id=...` en `local.properties` y recompilar.

### Google Sign-In falla en Android
- Verificar que el SHA-1 del keystore está registrado en Google Cloud Console
- Verificar que el Web Client ID y Secret están correctos en Supabase Auth → Google
- Verificar que el redirect URI coincide

### iOS build falla por ComposeAuth
El módulo `compose-auth` está incluido solo en `androidMain`. iOS usa su propia implementación stub que no depende de ningún SDK nativo de Google.

### Error de compilación iOS "expect/actual"
Limpiar el build: `./gradlew clean` y volver a compilar.

---

## 7. Estructura de módulos

```
Oppositrack/
├── androidApp/          # App Android (Activity, Manifest)
├── composeApp/          # Módulo KMP compartido
│   ├── src/commonMain/  # Código compartido (UI, ViewModels, Domain, Data)
│   ├── src/androidMain/ # Código específico Android (ComposeAuth, ImagePicker)
│   └── src/iosMain/     # Código específico iOS (stubs y adaptadores)
├── iosApp/              # App iOS (SwiftUI wrapper)
├── docs/                # Documentación y migraciones SQL
└── gradle/              # Versiones de dependencias (libs.versions.toml)
```
