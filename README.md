# Oppositrack

Aplicación multiplataforma (Android + iOS) para preparar las **pruebas físicas de oposiciones en España**. Permite entrenar por cuenta propia o con un entrenador, registrar resultados y seguir la evolución.

[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF.svg)](https://kotlinlang.org)
[![Compose Multiplatform](https://img.shields.io/badge/Compose%20Multiplatform-1.13.0-4285F4.svg)](https://www.jetbrains.com/lp/compose-multiplatform/)
[![Supabase](https://img.shields.io/badge/Supabase-3.9.0-3ECF8E.svg)](https://supabase.com)

## Qué hace

- **Cliente**: elige oposición, fija la fecha del examen, entrena, registra resultados y consulta estadísticas.
- **Entrenador**: gestiona clientes, grupos y plantillas, asigna entrenamientos, recibe alertas y chatea con sus clientes.
- **Sesión**: modo sesión con cronómetro, checks y descanso, RPE y notas al completar, y duplicado de entrenamientos.
- **Oposición**: simulacro completo por prueba, convocatorias, logros y cuenta atrás.
- **Progreso**: objetivos personales por prueba, gráficas, tendencias, tasa de aprobado, share y export CSV.
- **Social**: invitaciones por código, grupos y desvinculación.
- **Multiplataforma**: UI compartida en Compose Multiplatform para Android e iOS.

### Tipos de entrenamiento

`FREE` (libre), `TEST_SIMULATION` (simulación de prueba), `TRAINER_ASSIGNED` (asignado por entrenador) y `NOTE` (nota de calendario).

## Stack

| Área | Tecnología |
|---|---|
| Lenguaje | Kotlin 2.4.21 |
| UI | Compose Multiplatform 1.13.0 + Material 3 |
| Arquitectura | Clean Architecture + MVI |
| DI | Koin 4.2.2 |
| Backend | Supabase (Auth, Postgrest, Storage) |
| Red | Ktor 3.6.2 |
| Navegación | Navigation Compose 2.10.0 type-safe |
| Imágenes | Coil 3.6.3 |
| Fechas | kotlinx-datetime 0.8.0 |
| Android | AGP 9.5.3, Gradle 9.9.3, minSdk 24, targetSdk 37, compileSdk 37.1 |
| iOS | iOS 18.2+, Xcode, framework KMP |

## Quick start

```bash
git clone git@github.com:JavierrMadrid/oppositrack.git
cd oppositrack
cp local.properties.example local.properties
# Edita local.properties con tu URL/key de Supabase y el Web Client ID de Google
./gradlew :androidApp:assembleDebug
./gradlew :composeApp:testAndroidHostTest
```

La configuración completa (Supabase, Google OAuth, iOS y troubleshooting) está en **[docs/DEVELOPMENT.md](docs/DEVELOPMENT.md)**.

## Documentación

| Documento | Contenido |
|---|---|
| **[ARCHITECTURE.md](docs/ARCHITECTURE.md)** | Capas, módulos, MVI, DI, auth, caché y plataforma. |
| **[FEATURES.md](docs/FEATURES.md)** | Roles, flujos, pantallas, tipos de entrenamiento y limitaciones. |
| **[ROADMAP.md](docs/ROADMAP.md)** | Fuente única de verdad de producto y ejecución: fases, pendientes, servicios por conectar y progreso. |
| **[BUSINESS_MODEL.md](docs/BUSINESS_MODEL.md)** | Productos Coach y Solo, precios, reglas, métricas y secuencia de monetización. |
| **[DATA_MODEL.md](docs/DATA_MODEL.md)** | Tablas, relaciones, RLS, Storage y deuda del esquema. |
| **[DEVELOPMENT.md](docs/DEVELOPMENT.md)** | Setup, build, comandos, convenciones, release y troubleshooting. |
| **[TESTING.md](docs/TESTING.md)** | Estrategia de tests, fakes, comandos y cómo escribir tests. |
| **[REVIEW_NOTES.md](docs/REVIEW_NOTES.md)** | Decisiones tomadas y preguntas abiertas para la revisión de producto. |
| **[AI_AGENTS.md](docs/AI_AGENTS.md)** | Orquestador, subagentes y skills de IA del proyecto. |
| **[CREDENTIALS.md](docs/CREDENTIALS.md)** | Dónde va cada token: Git, GitHub MCP, Supabase y Google. |
| **[docs/sql/README.md](docs/sql/README.md)** | Orden de migraciones, seeds y verificación de Supabase. |

## Estado

**MVP completado.** El proyecto se modernizó en diciembre de 2026: stack actualizado, compilación iOS corregida, configuration cache arreglado y documentación consolidada.

| Área | Estado |
|---|---|
| Base de datos Supabase (esquema + RLS) | Completo |
| Auth email/contraseña + verificación | Completo |
| Google Sign-In Android | Completo |
| Google Sign-In iOS | Pendiente (stub) |
| Módulo cliente | Completo |
| Módulo entrenador | Completo |
| Grupos e invitaciones | Completo |
| Plantillas | Completo |
| Notificaciones in-app | Completo |
| Push FCM | Android conectado y probado; iOS pendiente de APNs |
| Chat en tiempo real | Completo (Realtime, mensajes nuevos sin refrescar) |
| RGPD | Política pública, exportación JSON y borrado de cuenta in-app |
| Pagos | Placeholder |
| Offline | No implementado |
| Tests de UI | No implementado |

## Tests

```bash
./gradlew :composeApp:testAndroidHostTest
```

1029 tests rápidos con fakes in-memory, sin Supabase ni red. Ver **[TESTING.md](docs/TESTING.md)**.

## Agentes de IA

El repositorio incluye un orquestador (`#max`) y dos subagentes (`#high`) para backend y UX, además de 67 skills de Kotlin, KMP, Compose y diseño móvil. Ver **[AI_AGENTS.md](docs/AI_AGENTS.md)**.

## Estructura

```
androidApp/        App Android
composeApp/        Módulo KMP compartido (UI + dominio + datos)
iosApp/            Wrapper SwiftUI + Xcode
docs/              Documentación y SQL
supabase/          Edge Functions
.opencode/         Agentes del proyecto
.agents/skills/    Skills de IA
```

## Licencia

No hay licencia definida en el repositorio.
