# Oppositrack

Aplicación multiplataforma (Android + iOS) para la gestión y seguimiento de entrenamientos para oposiciones con pruebas físicas en España.

## 🎯 Características

- **Modelo Freemium**: Clientes gratuitos pueden auto-gestionar entrenamientos, entrenadores con suscripción pueden gestionar grupos
- **Oposiciones predefinidas**: Catálogo de oposiciones españolas (Policía, Bomberos, Guardia Civil, etc.)
- **Seguimiento de progreso**: Métricas, estadísticas y tendencias de rendimiento
- **Sistema de grupos**: Entrenadores crean grupos e invitan clientes
- **Autenticación**: Login y registro de usuarios

## 🏗️ Arquitectura

### Clean Architecture + MVI

```
📱 Presentation (UI + ViewModel + MVI)
    ↓
💼 Domain (Models + Use Cases + Repository Interfaces)
    ↓
🗄️ Data (Repository Implementations + Data Sources)
    ↓
🔧 Core (Result Wrapper + Base Classes)
```

### Principios Aplicados
- ✅ **SOLID**: Separación clara de responsabilidades
- ✅ **Dependency Inversion**: El dominio no depende de detalles
- ✅ **MVI Pattern**: Estado predecible y unidireccional
- ✅ **Functional Error Handling**: Result<T> en lugar de excepciones
- ✅ **Dependency Injection**: Koin para DI multiplataforma

## 📦 Stack Tecnológico

### Core
- **Kotlin Multiplatform** 2.3.0
- **Compose Multiplatform** 1.10.0
- **Kotlin Coroutines** 1.10.1
- **Kotlinx Serialization** 1.8.0
- **Kotlinx DateTime** 0.6.1

### Arquitectura
- **Koin** 4.1.0 (Dependency Injection)
- **Navigation Compose** 2.9.0-alpha09 (Navegación)

### Networking & HTTP
- **Ktor Client** 3.0.2 (Cliente HTTP multiplataforma)
- **Supabase Kotlin** 3.3.0 (Backend as a Service - Auth, Database, Storage)

### UI & Resources
- **Coil** 3.0.4 (Carga de imágenes)
- **Material3** (Design System)

## 🔧 Configuración de Supabase

El proyecto utiliza Supabase como backend para autenticación y base de datos.

### Pasos de configuración:

1. **Ejecutar el esquema SQL**: Copia el contenido de `docs/supabase-schema.sql` y ejecútalo en el SQL Editor de Supabase
2. **Verificar autenticación**: Asegúrate de que el proveedor de Email esté habilitado en Authentication > Providers
3. **Leer documentación completa**: Ver `docs/SUPABASE_SETUP.md` para instrucciones detalladas

## 🧪 Testing

### Credenciales de Prueba

Después de configurar Supabase, puedes registrar nuevos usuarios directamente en la app.

**Nota**: Las credenciales mock anteriores (client@test.com, trainer@test.com) ya no funcionan con Supabase. Debes registrar nuevos usuarios.

## 📱 Compilar y Ejecutar

### Android
```bash
./gradlew :composeApp:installDebug
```

### iOS
1. Abrir `iosApp/iosApp.xcodeproj` en Xcode
2. Seleccionar simulador o dispositivo
3. Ejecutar (Cmd + R)

## 🚀 Estado del Proyecto

### ✅ Implementado (~50% del MVP)

#### Core & Arquitectura
- [x] Estructura Clean Architecture (Domain → Data → Presentation)
- [x] Patrón MVI en ViewModels
- [x] Result<T> wrapper para errores funcionales
- [x] BaseViewModel, BaseUseCase
- [x] Koin configurado para DI
- [x] Navigation Compose configurado

#### Backend (Supabase)
- [x] Supabase Kotlin 3.3.0 integrado
- [x] SupabaseClient configurado
- [x] Auth module funcional (Email/Password)
- [x] **11 tablas creadas con RLS**:
  - profiles, opposition_types, physical_tests
  - trainer_groups, group_memberships
  - trainings, training_exercises
  - test_results, comments, attachments, notifications
- [x] **10 oposiciones españolas predefinidas**
- [x] **~40 pruebas físicas con criterios por género**
- [x] SupabaseAuthRepository implementado

#### Domain Layer
- [x] 5 Entidades: User, Opposition, Training, TestResult, Group
- [x] 6 Repository Interfaces
- [x] 6 Use Cases implementados (Auth, Trainings básicos)

#### Presentation Layer
- [x] 3 Screens: Login, Register, Home (básico)
- [x] ViewModels con MVI pattern

#### Documentación
- [x] **SCREENS_ARCHITECTURE.md**: Especificación de 18 pantallas del MVP
- [x] **DEVELOPMENT_PLAN.md**: Roadmap completo y timeline
- [x] **SUPABASE_SETUP.md**: Guía de configuración paso a paso

### 🔜 Próximos Pasos

#### Sprint 2 - Repositorios Core (1 semana) 🔴
- [ ] OppositionRepository (lectura oposiciones y pruebas)
- [ ] TrainingRepository (CRUD entrenamientos)
- [ ] TestResultRepository (resultados y progreso)
- [ ] UserRepository (perfil y configuración)
- [ ] Use Cases correspondientes

#### Sprint 3 - Pantallas Cliente Core (1 semana) 🔴
- [ ] OppositionSelectionScreen
- [ ] ClientDashboardScreen
- [ ] TrainingsListScreen
- [ ] CreateTrainingScreen
- [ ] TrainingDetailScreen

#### Sprint 4 - Progreso y Perfil (1 semana) 🟠
- [ ] RecordResultScreen
- [ ] ProgressScreen con gráficos
- [ ] ProfileScreen

#### Sprint 5 - Flujo Entrenador (2 semanas) 🟡
- [ ] GroupRepository
- [ ] TrainerDashboardScreen
- [ ] Gestión de grupos y clientes
- [ ] Asignación de entrenamientos

Ver [DEVELOPMENT_PLAN.md](./docs/DEVELOPMENT_PLAN.md) para más detalles.

#### Fase 3 - Features Completas
- [ ] CRUD de entrenamientos
- [ ] Sistema de comentarios
- [ ] Adjuntos (imágenes, PDFs, videos)
- [ ] Dashboard de progreso con gráficas
- [ ] Gestión de grupos (crear, invitar, administrar)
- [ ] Notificaciones push
- [ ] Perfil de usuario editable

---

**Versión**: 0.1.0
**Estado**: En desarrollo inicial
**Última actualización**: 2026-02-02