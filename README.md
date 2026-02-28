# Oppositrack

**Aplicación multiplataforma (Android + iOS) para la gestión y seguimiento de entrenamientos para oposiciones con pruebas físicas en España.**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.3.0-blue.svg)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Compose-1.8.0-green.svg)](https://www.jetbrains.com/lp/compose-multiplatform/)
[![Supabase](https://img.shields.io/badge/Supabase-3.3.0-3ECF8E.svg)](https://supabase.com)

---

## Qué es Oppositrack

Oppositrack es una aplicación móvil que ayuda a personas que preparan oposiciones en España a:

- Gestionar entrenamientos personalizados para pruebas físicas
- Seguir su progreso con métricas y estadísticas detalladas
- Preparar oposiciones específicas (Policía, Bomberos, Guardia Civil, etc.)
- Colaborar con entrenadores mediante sistema de grupos e invitaciones
- Registrar resultados de pruebas físicas y ver tendencias
- Analizar rendimiento con gráficos y estadísticas

### Modelo Freemium

- **Clientes FREE**: Pueden auto-gestionar sus entrenamientos
- **Entrenadores TRAINER_BASIC**: Pueden crear grupos y gestionar múltiples clientes

---

## Quick Start

```bash
# 1. Clonar repositorio
git clone <repository-url>
cd Oppositrack

# 2. Copiar configuración
cp local.properties.example local.properties
# → Editar local.properties con tus credenciales de Supabase y Google

# 3. Compilar Android
./gradlew :composeApp:assembleDebug

# 4. Ejecutar tests
./gradlew test

# 5. Instalar en dispositivo Android
./gradlew :androidApp:installDebug
```

Para configuración completa, lee la [Guía de Setup](docs/SETUP.md).

---

## Documentación

| Documento | Descripción |
|-----------|-------------|
| **[ARCHITECTURE.md](docs/ARCHITECTURE.md)** | Arquitectura completa (Clean Architecture + MVI) |
| **[DEVELOPMENT_GUIDE.md](docs/DEVELOPMENT_GUIDE.md)** | Guía de desarrollo, estructura, convenciones y roadmap |
| **[TESTING_GUIDE.md](docs/TESTING_GUIDE.md)** | Estrategia de testing con Fake Repositories |
| **[SETUP.md](docs/SETUP.md)** | Configuración inicial paso a paso |

---

## Stack Tecnológico

### Core
- **Kotlin Multiplatform** 2.3.0
- **Compose Multiplatform** 1.8.0 (UI compartida Android/iOS)
- **Kotlin Coroutines** 1.10.1
- **Kotlinx Serialization** 1.8.0
- **Kotlinx DateTime** 0.6.1

### Arquitectura
- **Koin** 4.1.0 (Dependency Injection)
- **Navigation Compose** 2.9.1 (type-safe navigation)
- **MVI Pattern** (Model-View-Intent)
- **Clean Architecture** (Domain → Data → Presentation)

### Backend
- **Supabase Kotlin SDK** 3.3.0
  - Auth (email/password + Google OAuth2)
  - Postgrest (base de datos)
  - Storage (imágenes de perfil)
  - ComposeAuth (Google Sign-In nativo Android)

### UI y recursos
- **Material3** (Design System)
- **Coil** 3.0.4 (carga de imágenes asíncrona)

### Plataformas
- **Android** API 24+ (min), API 36 (target)
- **iOS** iOS 15+ (via Xcode)

---

## Arquitectura

```
Presentation Layer (Compose UI + ViewModels + MVI)
    ↓ Events
Domain Layer (Use Cases + Entities + Repository Interfaces)
    ↓ Results
Data Layer (Repositories + DTOs + Supabase Client)
    ↓ API Calls
Core (SupabaseClientProvider + Result<T> + BaseViewModel)
```

Más detalles en [ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## Estado del Proyecto

### MVP: completado

| Módulo | Estado |
|--------|--------|
| Backend (Supabase + RLS) | Completado |
| Auth email/password | Completado |
| Auth Google OAuth2 (Android) | Completado |
| Módulo Cliente completo | Completado |
| Módulo Entrenador completo | Completado |
| Storage fotos de perfil | Completado |
| Tests con Fake Repositories | Completado |

### Post-MVP en curso
- Notificaciones push
- Exportar datos (PDF/CSV)
- Modo offline
- Google Sign-In nativo iOS (requiere pod GoogleSignIn via CocoaPods)

---

## Autenticación

### Email / Password
Registro y login con email y contraseña vía Supabase Auth.

### Google OAuth2 (Android)
Login nativo sin abrir el navegador mediante Google Credential Manager.

**Requisitos:**
1. Crear un proyecto en [Google Cloud Console](https://console.cloud.google.com)
2. Habilitar Google Sign-In en Supabase Dashboard → Auth → Providers → Google
3. Añadir el **Web Client ID** en `local.properties`:
   ```
   google.web.client.id=XXXX.apps.googleusercontent.com
   ```

Ver [SETUP.md](docs/SETUP.md) para instrucciones completas.

---

## Testing

```bash
# Ejecutar todos los tests (0 coste, ~80ms)
./gradlew test
```

- 29 tests unitarios e integración con Fake Repositories
- Sin coste de Supabase ni red

Ver [TESTING_GUIDE.md](docs/TESTING_GUIDE.md).

---

## Comandos Comunes

```bash
# Build completo
./gradlew clean build

# Android: APK debug
./gradlew :androidApp:assembleDebug

# Android: instalar en dispositivo
./gradlew :androidApp:installDebug

# iOS: compilar framework (antes de abrir Xcode)
./gradlew :composeApp:embedAndSignAppleFrameworkForXcode

# Tests
./gradlew test

# Compilar solo el módulo common
./gradlew :composeApp:compileKotlinAndroid
```

---

## Plataformas Soportadas

- **Android** (API 24+) — Android Studio + Gradle
- **iOS** (iOS 15+) — Xcode en macOS

---

## Licencia

MIT. Ver [LICENSE](LICENSE).

---

**Versión**: 0.2.0
**Estado**: En Desarrollo Activo
**Última actualización**: 2026-02-28
