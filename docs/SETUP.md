# 🚀 Setup Guide - Oppositrack

**Actualizado**: 2026-02-04

Esta guía cubre la configuración inicial completa del proyecto Oppositrack desde cero.

---

## 📋 Tabla de Contenidos

1. [Requisitos Previos](#requisitos-previos)
2. [Instalación del Proyecto](#instalación-del-proyecto)
3. [Configuración de Supabase](#configuración-de-supabase)
4. [Configuración del Proyecto](#configuración-del-proyecto)
5. [Build y Ejecución](#build-y-ejecución)
6. [Verificación](#verificación)
7. [Troubleshooting](#troubleshooting)

---

## Requisitos Previos

### Software Requerido

#### Todos los Desarrolladores

- **JDK 11+** (recomendado JDK 17)
  ```bash
  # Verificar instalación
  java -version
  ```

- **Android Studio** Ladybug Feature Drop | 2024.3.1 o superior
  - [Descargar Android Studio](https://developer.android.com/studio)
  - Incluye Android SDK y herramientas necesarias

- **Git**
  ```bash
  git --version
  ```

#### Desarrolladores iOS (macOS únicamente)

- **Xcode 15.0+**
  - Instalar desde Mac App Store
  - Incluye iOS SDK y simuladores

- **CocoaPods** (opcional, no usado actualmente)
  ```bash
  sudo gem install cocoapods
  ```

### Cuentas Necesarias

- **Cuenta de Supabase** (gratis)
  - Registrarse en [supabase.com](https://supabase.com)
  - Crear un nuevo proyecto

---

## Instalación del Proyecto

### 1. Clonar el Repositorio

```bash
git clone <repository-url>
cd Oppositrack
```

### 2. Verificar Estructura del Proyecto

```bash
ls -la
```

Deberías ver:
```
├── composeApp/          # Código multiplatforma
├── iosApp/              # Proyecto Xcode para iOS
├── docs/                # Documentación
├── gradle/              # Gradle wrapper
├── build.gradle.kts     # Build configuration
├── settings.gradle.kts  # Project settings
└── README.md
```

### 3. Sync Gradle

```bash
# Descargar dependencias y configurar proyecto
./gradlew tasks
```

Este comando:
- Descarga Gradle 8.14.3
- Descarga todas las dependencias
- Configura el proyecto

Tiempo estimado: 2-5 minutos (primera vez)

---

## Configuración de Supabase

### 1. Crear Proyecto en Supabase

1. Ve a [supabase.com](https://supabase.com)
2. Inicia sesión o crea una cuenta
3. Click en "New Project"
4. Completa los datos:
   - **Name**: Oppositrack
   - **Database Password**: Guárdala en un lugar seguro
   - **Region**: Selecciona la más cercana (EU West para España)
   - **Pricing Plan**: Free (suficiente para desarrollo)
5. Click "Create new project"
6. ⏳ Espera 2-3 minutos mientras se crea

### 2. Obtener Credenciales del Proyecto

Una vez creado el proyecto:

1. Ve a **Settings** (⚙️) > **API**
2. Copia estas credenciales:
   - **Project URL**: `https://xxxxx.supabase.co`
   - **anon public key**: `eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...`

### 3. Ejecutar Esquema de Base de Datos

#### 3.1. Esquema Completo

1. Ve a **SQL Editor** en el panel izquierdo
2. Click en **+ New query**
3. Abre el archivo: `docs/sql/supabase-complete-schema.sql`
4. Copia **TODO** el contenido
5. Pégalo en el SQL Editor
6. Click **Run** (o `Ctrl/Cmd + Enter`)
7. ⏳ Espera 30-60 segundos

✅ **Resultado esperado**: "Success. No rows returned"

#### 3.2. Datos Iniciales

1. Crea una **nueva query** en SQL Editor
2. Abre el archivo: `docs/sql/supabase-initial-data.sql`
3. Copia **TODO** el contenido
4. Pégalo en el SQL Editor
5. Click **Run**

✅ **Resultado esperado**:
```
DATOS INICIALES INSERTADOS CORRECTAMENTE
Oposiciones insertadas: 10
Pruebas físicas insertadas: 40
```

#### 3.3. Verificar Tablas Creadas

Ve a **Table Editor**, deberías ver:
- ✅ `profiles` (perfiles de usuario)
- ✅ `opposition_types` (10 oposiciones)
- ✅ `physical_tests` (~40 pruebas)
- ✅ `trainer_groups` (grupos de entrenadores)
- ✅ `group_memberships` (membresías)
- ✅ `trainings` (entrenamientos)
- ✅ `training_exercises` (ejercicios)
- ✅ `test_results` (resultados)
- ✅ `comments` (comentarios)
- ✅ `attachments` (adjuntos)
- ✅ `notifications` (notificaciones)

### 4. Configurar Autenticación

1. Ve a **Authentication** > **Providers**
2. Verifica que **Email** esté **habilitado**
3. Configuración recomendada para desarrollo:
   - ❌ **Enable email confirmations**: DESACTIVADO
   - ✅ **Secure email change**: ACTIVADO
   - ❌ **Enable phone confirmations**: DESACTIVADO

### 5. Configurar Storage (Opcional)

Para adjuntos en entrenamientos:

1. Ve a **Storage**
2. Click **Create bucket**
3. Configuración:
   - **Name**: `attachments`
   - **Public bucket**: ✅ ACTIVADO
4. Click **Create bucket**

Políticas de Storage (ejecutar en SQL Editor):

```sql
-- Permitir subir archivos a usuarios autenticados
INSERT INTO storage.policies (name, bucket_id, definition)
VALUES (
  'Users can upload attachments',
  'attachments',
  '(bucket_id = ''attachments''::text) AND (auth.role() = ''authenticated''::text)'
);

-- Permitir lectura pública
INSERT INTO storage.policies (name, bucket_id, definition)
VALUES (
  'Public can read attachments',
  'attachments',
  '(bucket_id = ''attachments''::text)'
);
```

---

## Configuración del Proyecto

### 1. Actualizar Credenciales de Supabase

Abre el archivo:
```
composeApp/src/commonMain/kotlin/com/oppositrack/core/data/SupabaseClientProvider.kt
```

Reemplaza con tus credenciales:

```kotlin
private const val SUPABASE_URL = "https://TU_PROJECT_ID.supabase.co"
private const val SUPABASE_KEY = "TU_ANON_KEY_AQUI"
```

⚠️ **Importante**:
- NO commitear credenciales de producción
- En producción, usar variables de entorno
- Para desarrollo, este método es aceptable

### 2. Verificar Configuración de Gradle

El archivo `gradle.properties` debe contener:

```properties
kotlin.code.style=official
android.useAndroidX=true
android.enableJetifier=false
kotlin.mpp.applyDefaultHierarchyTemplate=true
org.gradle.jvmargs=-Xmx2048M -Dfile.encoding=UTF-8 -Dkotlin.daemon.jvm.options\="-Xmx2048M"
org.gradle.configuration-cache=true
org.gradle.caching=true
```

### 3. Sync del Proyecto

```bash
./gradlew clean build
```

Esto compila el proyecto y verifica que todo esté correctamente configurado.

---

## Build y Ejecución

### Android

#### Opción 1: Android Studio

1. Abre el proyecto en Android Studio
2. Espera a que termine el sync de Gradle
3. Selecciona un dispositivo/emulador
4. Click en ▶️ **Run** (o `Shift + F10`)

#### Opción 2: Línea de Comandos

```bash
# Compilar APK debug
./gradlew :composeApp:assembleDebug

# Instalar en dispositivo conectado
./gradlew :composeApp:installDebug

# APK generado en:
# composeApp/build/outputs/apk/debug/composeApp-debug.apk
```

#### Troubleshooting Android

**Error: "SDK location not found"**
```bash
# Crear archivo local.properties
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

# En macOS/Linux:
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties

# En Windows:
echo "sdk.dir=C:\\Users\\USERNAME\\AppData\\Local\\Android\\Sdk" > local.properties
```

**Error: "No connected devices"**
```bash
# Verificar dispositivos/emuladores
adb devices

# Iniciar emulador (si no hay uno corriendo)
# Desde Android Studio: Tools > Device Manager
```

### iOS (Solo macOS)

#### Prerrequisitos

1. Abrir Xcode
2. Instalar componentes adicionales si se solicita

#### Opción 1: Xcode

1. Abre `iosApp/iosApp.xcodeproj` en Xcode
2. Espera a que se resuelvan las dependencias
3. Selecciona un simulador (ej: iPhone 15 Pro)
4. Click en ▶️ **Run** (o `Cmd + R`)

#### Opción 2: Línea de Comandos

```bash
# Compilar framework compartido
./gradlew :composeApp:embedAndSignAppleFrameworkForXcode

# Abrir en Xcode
open iosApp/iosApp.xcodeproj

# O ejecutar directamente (requiere xcodebuild)
cd iosApp
xcodebuild -project iosApp.xcodeproj \
  -scheme iosApp \
  -configuration Debug \
  -sdk iphonesimulator \
  -destination 'platform=iOS Simulator,name=iPhone 15 Pro'
```

#### Troubleshooting iOS

**Error: "No signing certificate"**
- Ve a Xcode > Settings > Accounts
- Añade tu Apple ID
- Ve al proyecto > Signing & Capabilities
- Selecciona tu Team

**Error: "Framework not found ComposeApp"**
```bash
# Compilar el framework manualmente
./gradlew :composeApp:embedAndSignAppleFrameworkForXcode
```

---

## Verificación

### Test 1: Compilación Exitosa ✅

```bash
./gradlew clean build

# Resultado esperado:
# BUILD SUCCESSFUL in XXs
```

### Test 2: Tests Unitarios ✅

```bash
./gradlew test

# Resultado esperado:
# 29 tests completed, 0 failed
# BUILD SUCCESSFUL in ~2s
```

### Test 3: Registro de Usuario ✅

1. Ejecuta la app en Android o iOS
2. Ve a la pantalla de **Registro**
3. Completa el formulario:
   - **Nombre**: Test User
   - **Email**: test@example.com
   - **Password**: Test1234!
   - **Role**: Cliente
4. Click **Registrarse**
5. ✅ Deberías ver la pantalla Home con el nombre del usuario

Verificación en Supabase:
- Ve a **Authentication** > **Users**
- ✅ Debería aparecer test@example.com
- Ve a **Table Editor** > **profiles**
- ✅ Debería aparecer el perfil con role=CLIENT

### Test 4: Login ✅

1. Cierra sesión en la app
2. Ve a la pantalla de **Login**
3. Ingresa:
   - **Email**: test@example.com
   - **Password**: Test1234!
4. Click **Iniciar Sesión**
5. ✅ Deberías ver la pantalla Home

### Test 5: Dashboard ✅

1. En la pantalla Home, click **Ir al Dashboard →**
2. ✅ Deberías ver:
   - Nombre del usuario en el TopBar
   - Card de Quick Actions (3 botones)
   - Card de Upcoming Trainings (vacío inicialmente)
   - FloatingActionButton (+ Registrar)

---

## Troubleshooting

### Problemas Comunes

#### 1. Error de Compilación: "Unresolved reference"

**Causa**: Dependencias no descargadas o cache corrupto

**Solución**:
```bash
./gradlew clean
./gradlew --stop
./gradlew build --refresh-dependencies
```

#### 2. Error de Supabase: "Invalid API key"

**Causa**: Credenciales incorrectas o no configuradas

**Solución**:
1. Verifica que copiaste correctamente las credenciales
2. Asegúrate de usar el **anon public key** (NO el service_role key)
3. Verifica que no haya espacios extra o caracteres ocultos

#### 3. Error RLS: "new row violates row-level security policy"

**Causa**: Políticas de seguridad no permiten la operación

**Solución**:
1. Verifica que ejecutaste el schema completo (`supabase-complete-schema.sql`)
2. Comprueba que estás autenticado (sesión activa)
3. En SQL Editor, verifica las políticas:
   ```sql
   SELECT * FROM pg_policies WHERE schemaname = 'public';
   ```

#### 4. Tests Fallan

**Causa**: Tests corren contra BD real en vez de Fake Repositories

**Solución**:
- Los tests deben usar `FakeXxxRepository` en lugar de implementaciones reales
- Ver `docs/TESTING_GUIDE.md` para más detalles

#### 5. App Crashea al Iniciar

**Causa**: Koin DI no puede resolver dependencias

**Solución**:
1. Verifica que todas las dependencias estén registradas en `di/AppModule.kt`
2. Revisa los logs de Logcat (Android) o Xcode Console (iOS)
3. Asegúrate de que `startKoin()` se llama en `App.kt`

#### 6. Gradle Sync Falla

**Causa**: Versión de Gradle o plugins incompatibles

**Solución**:
```bash
# Usar el wrapper incluido (versión correcta)
./gradlew --version

# Si falla, limpiar y reintentar
rm -rf .gradle
./gradlew clean
```

#### 7. iOS Build Falla: "Command PhaseScriptExecution failed"

**Causa**: Framework de Kotlin no compilado

**Solución**:
```bash
# Compilar el framework manualmente primero
./gradlew :composeApp:embedAndSignAppleFrameworkForXcode

# Luego abrir en Xcode
open iosApp/iosApp.xcodeproj
```

#### 8. Out of Memory Durante Build

**Causa**: JVM sin suficiente memoria

**Solución**:
Editar `gradle.properties`:
```properties
org.gradle.jvmargs=-Xmx4096M -Dfile.encoding=UTF-8
```

---

## Comandos Útiles

### Gradle

```bash
# Listar todas las tareas disponibles
./gradlew tasks

# Compilar sin ejecutar tests
./gradlew build -x test

# Ver dependencias del proyecto
./gradlew :composeApp:dependencies

# Limpiar y rebuild
./gradlew clean build

# Ejecutar tests con output detallado
./gradlew test --info

# Ver versión de Gradle
./gradlew --version

# Detener daemon de Gradle
./gradlew --stop
```

### Android

```bash
# Listar dispositivos conectados
adb devices

# Ver logs en tiempo real
adb logcat | grep "Oppositrack"

# Desinstalar app
adb uninstall com.example.oppositrack

# Tomar screenshot
adb shell screencap -p /sdcard/screen.png
adb pull /sdcard/screen.png

# Limpiar datos de la app
adb shell pm clear com.example.oppositrack
```

### Git

```bash
# Estado del repositorio
git status

# Ver cambios no commiteados
git diff

# Crear nueva rama
git checkout -b feature/nueva-funcionalidad

# Commitear cambios
git add .
git commit -m "feat: Add nueva funcionalidad"

# Push a remoto
git push origin feature/nueva-funcionalidad
```

---

## Próximos Pasos

Después de completar el setup:

1. **Revisar Arquitectura**
   - Lee `docs/ARCHITECTURE.md` para entender la estructura del proyecto

2. **Ver Plan de Desarrollo**
   - Lee `docs/DEVELOPMENT_GUIDE.md` para el roadmap y siguientes tareas

3. **Familiarizarse con Tests**
   - Lee `docs/TESTING_GUIDE.md` para escribir tests
   - Ejecuta `./gradlew test` para ver los tests existentes

4. **Explorar el Código**
   - Navega por `composeApp/src/commonMain/kotlin/com/oppositrack/`
   - Revisa las capas: domain, data, presentation

5. **Implementar Nueva Funcionalidad**
   - Sigue el patrón existente (Use Case → Repository → ViewModel → Screen)
   - Ver ejemplos en código actual

---

## Recursos Adicionales

### Documentación del Proyecto

- [ARCHITECTURE.md](./ARCHITECTURE.md) - Arquitectura completa
- [DEVELOPMENT_GUIDE.md](./DEVELOPMENT_GUIDE.md) - Guía de desarrollo
- [TESTING_GUIDE.md](./TESTING_GUIDE.md) - Guía de testing

### Documentación Externa

**Kotlin Multiplatform**
- [Documentación oficial](https://kotlinlang.org/docs/multiplatform.html)
- [Compose Multiplatform](https://www.jetbrains.com/lp/compose-multiplatform/)

**Supabase**
- [Supabase Docs](https://supabase.com/docs)
- [Supabase Kotlin Client](https://github.com/supabase-community/supabase-kt)
- [Row Level Security](https://supabase.com/docs/guides/auth/row-level-security)

**Jetpack Compose**
- [Compose Docs](https://developer.android.com/jetpack/compose)
- [Material3 Design](https://m3.material.io/)

**Koin**
- [Koin Docs](https://insert-koin.io/)
- [Koin Multiplatform](https://insert-koin.io/docs/reference/koin-mp/kmp/)

---

## Obtener Ayuda

Si encuentras problemas no cubiertos en esta guía:

1. **Revisa los logs**:
   - Android: Logcat en Android Studio
   - iOS: Console en Xcode
   - Supabase: Logs en el panel de Supabase

2. **Revisa la documentación**:
   - Consulta los archivos en `docs/`
   - Busca en la documentación oficial de las tecnologías

3. **Revisa el código existente**:
   - Busca patrones similares en el proyecto
   - Revisa los tests para ver ejemplos de uso

---

**Última actualización**: 2026-02-04
**Versión**: 1.0
**Mantenido por**: Equipo de Desarrollo Oppositrack
