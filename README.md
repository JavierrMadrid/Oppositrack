# 🏃 Oppositrack

**Aplicación multiplataforma (Android + iOS) para la gestión y seguimiento de entrenamientos para oposiciones con pruebas físicas en España.**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.3.0-blue.svg)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Compose-1.10.0-green.svg)](https://www.jetbrains.com/lp/compose-multiplatform/)
[![License](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

---

## 🎯 Qué es Oppositrack

Oppositrack es una aplicación móvil que ayuda a personas que preparan oposiciones en España a:

- ✅ **Gestionar entrenamientos** personalizados para pruebas físicas
- 📊 **Seguir su progreso** con métricas y estadísticas detalladas
- 🎯 **Preparar oposiciones específicas** (Policía, Bomberos, Guardia Civil, etc.)
- 👥 **Colaborar con entrenadores** mediante sistema de grupos
- 💪 **Registrar resultados** de pruebas físicas y ver tendencias
- 📈 **Analizar rendimiento** con gráficos y estadísticas

### Modelo Freemium

- **Clientes FREE**: Pueden auto-gestionar sus entrenamientos
- **Entrenadores PRO**: Pueden crear grupos y gestionar múltiples clientes

---

## 🚀 Quick Start

### Para Empezar Rápido

```bash
# 1. Clonar repositorio
git clone <repository-url>
cd Oppositrack

# 2. Compilar proyecto
./gradlew build

# 3. Ejecutar tests
./gradlew test

# 4. Instalar en Android
./gradlew :composeApp:installDebug
```

### Para Configuración Completa

Si es tu primera vez con el proyecto, lee la **[Guía de Setup](docs/SETUP.md)** que cubre:
- Instalación de prerrequisitos
- Configuración de Supabase
- Build para Android e iOS
- Troubleshooting común

---

## 📚 Documentación

El proyecto cuenta con documentación completa y actualizada:

| Documento | Descripción |
|-----------|-------------|
| **[🏗️ ARCHITECTURE.md](docs/ARCHITECTURE.md)** | Arquitectura completa del proyecto (Clean Architecture + MVI) |
| **[💻 DEVELOPMENT_GUIDE.md](docs/DEVELOPMENT_GUIDE.md)** | Guía de desarrollo, roadmap, convenciones y cómo implementar features |
| **[🧪 TESTING_GUIDE.md](docs/TESTING_GUIDE.md)** | Estrategia de testing con Fake Repositories (29 tests, $0.00 cost) |
| **[🚀 SETUP.md](docs/SETUP.md)** | Configuración inicial paso a paso (Android, iOS, Supabase) |

### Documentación Rápida

**¿Nuevo en el proyecto?** Sigue este orden:
1. 📖 Lee [SETUP.md](docs/SETUP.md) para configurar tu entorno
2. 🏗️ Lee [ARCHITECTURE.md](docs/ARCHITECTURE.md) para entender la estructura
3. 💻 Lee [DEVELOPMENT_GUIDE.md](docs/DEVELOPMENT_GUIDE.md) para empezar a desarrollar
4. 🧪 Lee [TESTING_GUIDE.md](docs/TESTING_GUIDE.md) para escribir tests

**¿Quieres implementar algo nuevo?**
- Ve a [DEVELOPMENT_GUIDE.md § Cómo Implementar Nuevo Feature](docs/DEVELOPMENT_GUIDE.md#cómo-implementar-nuevo-feature)

**¿Necesitas escribir tests?**
- Ve a [TESTING_GUIDE.md § Escribir Nuevos Tests](docs/TESTING_GUIDE.md#escribir-nuevos-tests)

---

## 📦 Stack Tecnológico

### Core
- **Kotlin Multiplatform** 2.3.0
- **Compose Multiplatform** 1.10.0 (UI compartida)
- **Kotlin Coroutines** 1.10.1 (Async/Concurrencia)
- **Kotlinx Serialization** 1.8.0 (JSON)
- **Kotlinx DateTime** 0.6.1 (Fechas)

### Arquitectura
- **Koin** 4.1.0 (Dependency Injection)
- **Navigation Compose** 2.9.0 (Navegación type-safe)
- **MVI Pattern** (Model-View-Intent)
- **Clean Architecture** (Domain → Data → Presentation)

### Backend
- **Supabase Kotlin** 3.3.0 (Auth + Database + Storage)
- **Ktor Client** 3.0.2 (HTTP Client)
- **PostgreSQL** (via Supabase)

### UI & Recursos
- **Material3** (Design System)
- **Coil** 3.0.4 (Carga de imágenes)

---

## 🏗️ Arquitectura

### Clean Architecture + MVI

```
📱 Presentation Layer (Compose UI + ViewModels + MVI)
    ↓ Events
💼 Domain Layer (Use Cases + Entities + Repository Interfaces)
    ↓ Results
🗄️ Data Layer (Repositories + Data Sources + DTOs)
    ↓ API Calls
🔧 Core (Supabase + Result Wrapper + Base Classes)
```

### Principios Aplicados

- ✅ **SOLID**: Separación clara de responsabilidades
- ✅ **Dependency Inversion**: Domain no depende de detalles
- ✅ **MVI Pattern**: Estado unidireccional y predecible
- ✅ **Functional Error Handling**: `Result<T>` en lugar de excepciones
- ✅ **Testable**: Fake Repositories para tests sin coste de BD

Más detalles en [ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## 📊 Estado del Proyecto

### Progreso del MVP: 85%

```
█████████████████████░ 85%
```

| Milestone | Estado | Progreso |
|-----------|--------|----------|
| **M1**: Backend Setup | ✅ Completado | 100% |
| **M2**: Repositorios Core | ✅ Completado | 100% |
| **M3**: UI Cliente Básica | ✅ Completado | 100% |
| **M4**: UI Cliente Avanzada | 🟡 En Progreso | 50% |
| **M5**: Flujo Entrenador | 🟡 En Progreso | 30% |

### Implementado

#### Backend (100%)
- [x] 11 tablas con Row Level Security (RLS)
- [x] 10 oposiciones españolas predefinidas
- [x] ~40 pruebas físicas con criterios por género
- [x] Auth con Email/Password
- [x] Storage para adjuntos
- [x] Scripts SQL unificados y optimizados

#### Domain (100%)
- [x] 5 Entidades: User, Opposition, Training, TestResult, Group
- [x] 6 Repository Interfaces
- [x] **21 Use Cases** implementados
- [x] Tipos de resultado por unidad de medida (TIME, REPS, DISTANCE, POINTS, CM)

#### Data (100%)
- [x] 6 Repositories con Supabase
- [x] 4 Fake Repositories para testing
- [x] TestResultRepository con guardado y recuperación de resultados

#### Presentation (85%)
**Pantallas Cliente:**
- [x] Login, Register, Home
- [x] ClientDashboard con MVI
- [x] TrainingsList con filtros
- [x] TrainingDetail con visualización de resultados
- [x] EditTraining para modificar entrenamientos
- [x] CreateFreeTraining (entrenamientos personalizados)
- [x] CreateTestSimulation (simulaciones de pruebas)
- [x] SelectOpposition (selección de oposición)
- [x] ResultInputDialog (inputs dinámicos según tipo de prueba)
- [ ] ProgressScreen con gráficas
- [ ] Profile completo

**Pantallas Entrenador:**
- [x] TrainerInfoScreen (información del entrenador)
- [ ] TrainerDashboard
- [ ] ClientsList
- [ ] GroupManagement

**Features Implementados:**
- [x] Sistema completo de TEST_SIMULATION con 5 tipos de inputs:
  - TimeResult (H:M:S)
  - RepetitionResult (contador)
  - DistanceResult (metros)
  - PointsResult (puntuación)
  - CentimetersResult (altura/distancia)
- [x] Evaluación automática de aprobado/suspenso
- [x] Visualización de resultados en detalle de entrenamiento
- [x] Notas opcionales en resultados

#### Testing (100%)
- [x] 29 tests (17 unitarios + 12 integración)
- [x] Fake Repositories (0 coste, ~80ms)
- [x] Test de cada repository

### Próximos Pasos

Ver [DEVELOPMENT_GUIDE.md § Roadmap](docs/DEVELOPMENT_GUIDE.md#roadmap-sprint-por-sprint) para el plan detallado.

**Sprint actual (Semana 4)**: UI Cliente Avanzada
- [x] Sistema completo de resultados de pruebas
- [x] Edición de entrenamientos
- [ ] ProgressScreen con gráficas y estadísticas
- [ ] Mejoras en selección de oposición (combos por tipo y género)
- [ ] Profile con edición de datos personales

---

## 🧪 Testing

El proyecto utiliza **Fake Repositories** para tests sin coste:

```bash
# Ejecutar todos los tests (29 tests, ~80ms)
./gradlew test

# Output esperado:
# BUILD SUCCESSFUL in 2s
# 29 tests completed, 0 failed
```

### Características del Testing

- ✅ **0 coste**: No consume cuota de Supabase
- ✅ **Ultra-rápido**: ~1ms por test
- ✅ **Aislado**: Tests independientes
- ✅ **Completo**: 4 Fake Repositories con datos realistas

Más detalles en [TESTING_GUIDE.md](docs/TESTING_GUIDE.md).

---

## 🔧 Comandos Comunes

```bash
# Build completo
./gradlew clean build

# Ejecutar tests
./gradlew test

# Android: Compilar APK debug
./gradlew :composeApp:assembleDebug

# Android: Instalar en dispositivo
./gradlew :composeApp:installDebug

# iOS: Compilar framework (antes de abrir Xcode)
./gradlew :composeApp:embedAndSignAppleFrameworkForXcode

# Ver todas las tareas disponibles
./gradlew tasks

# Limpiar cache
./gradlew clean --stop
```

Para más comandos, ver [SETUP.md § Comandos Útiles](docs/SETUP.md#comandos-útiles).

---

## 📱 Plataformas Soportadas

- ✅ **Android** (API 24+)
  - Smartphones y tablets
  - Android Studio + Gradle

- ✅ **iOS** (iOS 15+)
  - iPhone y iPad
  - Xcode + Simulator
  - Solo macOS para desarrollo

---

## 🤝 Contribuir

### Flujo de Desarrollo

1. **Crear rama** desde `main`:
   ```bash
   git checkout -b feature/nueva-funcionalidad
   ```

2. **Implementar** siguiendo la guía:
   - Lee [DEVELOPMENT_GUIDE.md § Cómo Implementar](docs/DEVELOPMENT_GUIDE.md#cómo-implementar-nuevo-feature)
   - Sigue el patrón: Use Case → Repository → ViewModel → Screen

3. **Escribir tests**:
   - Tests unitarios con Fake Repositories
   - Ver [TESTING_GUIDE.md](docs/TESTING_GUIDE.md)

4. **Verificar**:
   ```bash
   ./gradlew test
   ./gradlew build
   ```

5. **Commit** siguiendo Conventional Commits:
   ```bash
   git commit -m "feat: Add nueva funcionalidad"
   ```

6. **Push y PR**:
   ```bash
   git push origin feature/nueva-funcionalidad
   # Crear Pull Request en GitHub
   ```

### Convenciones de Código

- **Kotlin Style**: Oficial (configurado en `gradle.properties`)
- **Package Structure**: `com.oppositrack.{layer}.{feature}`
- **Naming**: PascalCase para clases, camelCase para funciones
- **Comments**: Solo cuando la lógica no es evidente
- **Commits**: Conventional Commits (feat, fix, docs, test, refactor)

Más detalles en [DEVELOPMENT_GUIDE.md § Convenciones](docs/DEVELOPMENT_GUIDE.md#convenciones-de-código).

---

## 📞 Recursos y Ayuda

### Documentación Interna

- [ARCHITECTURE.md](docs/ARCHITECTURE.md) - Arquitectura del proyecto
- [DEVELOPMENT_GUIDE.md](docs/DEVELOPMENT_GUIDE.md) - Guía de desarrollo
- [TESTING_GUIDE.md](docs/TESTING_GUIDE.md) - Guía de testing
- [SETUP.md](docs/SETUP.md) - Setup inicial

### Documentación Externa

- [Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html)
- [Compose Multiplatform](https://www.jetbrains.com/lp/compose-multiplatform/)
- [Supabase Docs](https://supabase.com/docs)
- [Supabase Kotlin Client](https://github.com/supabase-community/supabase-kt)
- [Koin DI](https://insert-koin.io/)

### Troubleshooting

Si encuentras problemas:
1. Revisa [SETUP.md § Troubleshooting](docs/SETUP.md#troubleshooting)
2. Revisa los logs (Logcat, Xcode Console, Supabase Logs)
3. Busca en Issues de GitHub
4. Crea un nuevo Issue con detalles

---

## 📄 Licencia

Este proyecto está bajo la licencia MIT. Ver el archivo [LICENSE](LICENSE) para más detalles.

---

## 🎯 Roadmap

Ver roadmap completo en [DEVELOPMENT_GUIDE.md § Roadmap](docs/DEVELOPMENT_GUIDE.md#roadmap-sprint-por-sprint).

### Versión 1.0 (MVP)
- [x] Backend completo con Supabase
- [x] Auth (Login/Register)
- [x] 21 Use Cases implementados
- [ ] UI cliente completa (60%)
- [ ] UI entrenador básica

### Versión 2.0 (Post-MVP)
- [ ] Notificaciones push
- [ ] Gráficos avanzados
- [ ] Exportar datos (PDF, CSV)
- [ ] Modo offline

---

**Versión**: 0.1.0
**Estado**: 🟢 En Desarrollo Activo
**Última actualización**: 2026-02-06
**Mantenido por**: Equipo de Desarrollo Oppositrack
