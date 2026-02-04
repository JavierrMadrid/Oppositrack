# 📋 Plan de Desarrollo Oppositrack
## Estado Actual y Roadmap

---

## 📚 Documentación Relacionada

- **[SCREENS_ARCHITECTURE.md](./SCREENS_ARCHITECTURE.md)**: Arquitectura completa de las 18 pantallas del MVP con diseños UI, estados, navegación y componentes reutilizables
- **[SUPABASE_SETUP.md](./SUPABASE_SETUP.md)**: Guía paso a paso para configurar la base de datos
- **[supabase-complete-schema.sql](./supabase-complete-schema.sql)**: Script SQL completo con 11 tablas y RLS
- **[supabase-initial-data.sql](./supabase-initial-data.sql)**: Datos iniciales con 10 oposiciones y 40 pruebas físicas

---

## 📊 Estado Actual del Proyecto (2026-02-04)

### ✅ COMPLETADO (75% del MVP)

#### Core & Arquitectura
- [x] Estructura Clean Architecture (Domain → Data → Presentation)
- [x] Patrón MVI en ViewModels
- [x] Result<T> wrapper para manejo funcional de errores
- [x] BaseViewModel, BaseUseCase
- [x] Koin configurado para DI
- [x] Navigation Compose configurado

#### Backend (Supabase)
- [x] Supabase Kotlin 3.3.0 integrado
- [x] SupabaseClient configurado
- [x] Auth module funcional
- [x] Tabla `profiles` creada con RLS
- [x] SupabaseAuthRepository implementado

#### Domain Layer
- [x] **5 Entidades principales**:
  - User (con roles, suscripciones)
  - Opposition (tipos, pruebas físicas, criterios)
  - Training (sesiones, ejercicios, comentarios, adjuntos)
  - TestResult (resultados, progreso, tendencias)
  - Group (grupos, membresías, notificaciones)

- [x] **6 Repositories** TODOS IMPLEMENTADOS:
  - AuthRepository ✅ (SupabaseAuthRepositoryImp)
  - OppositionRepository ✅ (OppositionRepositoryImp)
  - TrainingRepository ✅ (TrainingRepositoryImp - CRUD completo)
  - TestResultRepository ✅ (TestResultRepositoryImp - con progreso y tendencias)
  - UserRepository ✅ (UserRepositoryImp - perfil, suscripciones, imágenes)
  - GroupRepository ✅ (GroupRepositoryImp - grupos, membresías, códigos)

- [x] **21 Use Cases** TODOS IMPLEMENTADOS:
  - **Auth (3)**: LoginUseCase, RegisterUseCase, GetCurrentUserUseCase
  - **Opposition (5)**: GetAllOppositions, GetOppositionById, SearchOppositions, GetPhysicalTestsForOpposition, GetPhysicalTestById
  - **Training (6)**: GetMyTrainings, CreateTraining, GetTrainingDetail, CompleteTraining, AddComment, UpdateTraining
  - **Progress (4)**: RecordTestResult, GetMyProgress, GetProgressForTest, GetHistoricalResults
  - **Group (2)**: JoinGroupByCode, GetMyGroups
  - **Estado**: Todos registrados en Koin DI

#### Presentation Layer
- [x] **3 Screens funcionales**:
  - LoginScreen + LoginViewModel (MVI completo)
  - RegisterScreen + RegisterViewModel (MVI completo)
  - HomeScreen (básico)
- [x] Navigation graph configurado

#### Database (Supabase)
- [x] **Esquema completo creado** (11 tablas):
  - profiles, opposition_types, physical_tests
  - trainer_groups, group_memberships
  - trainings, training_exercises
  - test_results, comments, attachments, notifications
- [x] **Row Level Security (RLS)** configurado en todas las tablas
- [x] **Datos iniciales** insertados:
  - 10 oposiciones españolas
  - ~40 pruebas físicas con criterios por género

#### Testing Infrastructure
- [x] **Fake Repositories** (29 tests totales):
  - FakeTestResultRepository (17 tests) ✅
  - FakeTrainingRepository (2 tests) ✅
  - FakeUserRepository (3 tests) ✅
  - FakeGroupRepository (5 tests) ✅
  - FakeRepositoriesQuickTest (12 integration tests) ✅
- [x] **Beneficios**: 0 costo BD, 0 cuota consumida, ultra-rápido (~80ms total)
- [x] **Documentación de testing**:
  - ESTRATEGIAS_TESTING.md (comparación de 3 estrategias)
  - README_TESTS.md (guía de ejecución)
  - VALIDACION_BACKEND.md (validación completa)

#### Documentación
- [x] **SCREENS_ARCHITECTURE.md**: Especificación completa de 18 pantallas
  - UI mockups en texto
  - States y ViewModels
  - Use Cases necesarios por pantalla
  - Plan de implementación por Sprints
- [x] **SUPABASE_SETUP.md**: Guía completa de configuración
- [x] **SQL Scripts**: Schema + Initial Data
- [x] **DEVELOPMENT_PLAN.md**: Plan actualizado (este documento)

---

## ❌ PENDIENTE (25% del MVP)

### 🔴 CRÍTICO - Sprint 3 (2-3 semanas) - UI & Presentación
**Objetivo**: Implementar la capa de presentación para el flujo Cliente

**Backend Layer Status**: ✅ 100% COMPLETADO
- ✅ Todos los repositorios implementados (6/6)
- ✅ Todos los Use Cases implementados (21/21)
- ✅ Testing infrastructure completa (29 tests, 0 costo BD)
- ✅ Koin DI configurado

**Siguiente Fase**: Implementar UI (Presentation Layer)

**Prioridad 1 - Dashboard del Cliente** (2-3 días)
- [ ] ClientDashboardViewModel (MVI: State + Event + Effect)
- [ ] ClientDashboardScreen (Compose UI)
  - Mostrar próximos entrenamientos
  - Mostrar progreso general
  - Estadísticas rápidas
  - Acciones rápidas (registrar resultado, ver entrenamientos)
  - Integración con Use Cases: GetMyTrainings, GetMyProgress

**Prioridad 2 - Gestión de Entrenamientos** (3-4 días)
- [ ] TrainingsListViewModel + TrainingsListScreen
  - Lista de entrenamientos con filtros (scheduled, completed)
  - Búsqueda y ordenamiento
  - Usar GetMyTrainingsUseCase
- [ ] TrainingDetailViewModel + TrainingDetailScreen
  - Ver detalle completo con ejercicios, comentarios, adjuntos
  - Botón "Completar entrenamiento"
  - Añadir comentarios
  - Usar GetTrainingDetailUseCase, CompleteTrainingUseCase, AddCommentUseCase
- [ ] Navegación entre pantallas

**Prioridad 3 - Sistema de Progreso** (2-3 días)
- [ ] ProgressViewModel + ProgressScreen
  - Gráficos de evolución (línea temporal, barras)
  - Comparación con objetivos
  - Histórico de resultados tabulado
  - Filtros por prueba física
  - Usar GetMyProgressUseCase, GetProgressForTestUseCase, GetHistoricalResultsUseCase
- [ ] RecordResultViewModel + RecordResultScreen
  - Formulario para registrar nuevo resultado
  - Validaciones de valores
  - Usar RecordTestResultUseCase

**Prioridad 4 - Gestión de Grupos** (2-3 días)
- [ ] GroupsListViewModel + GroupsListScreen
  - Lista de grupos del usuario
  - Usar GetMyGroupsUseCase
- [ ] JoinGroupViewModel + JoinGroupScreen
  - Input para código de invitación (6 caracteres)
  - Validación y feedback
  - Usar JoinGroupByCodeUseCase

**Prioridad 5 - Oposiciones** (2 días)
- [ ] OppositionsListViewModel + OppositionsListScreen
  - Lista de oposiciones disponibles
  - Búsqueda y filtros
  - Usar GetAllOppositionsUseCase, SearchOppositionsUseCase
- [ ] OppositionDetailViewModel + OppositionDetailScreen
  - Detalle de oposición con pruebas físicas
  - Criterios por género
  - Usar GetOppositionByIdUseCase, GetPhysicalTestsForOppositionUseCase

---

### 🟡 MEDIA PRIORIDAD - Sprint 3 (2-3 semanas)
#### Features Avanzadas

**1. Sistema de Comentarios**
- [ ] UI para comentarios en entrenamientos
- [ ] Notificaciones de nuevos comentarios
- [ ] Menciones (@usuario)

**2. Sistema de Adjuntos**
- [ ] Upload de imágenes
- [ ] Upload de videos
- [ ] Upload de PDFs
- [ ] Previsualización
- [ ] Supabase Storage configurado

**3. Notificaciones**
- [ ] Sistema de notificaciones in-app
- [ ] NotificationsScreen
- [ ] Badge de notificaciones no leídas
- [ ] Push notifications (Firebase Cloud Messaging)

**4. Dashboard del Entrenador**
- [ ] TrainerDashboardScreen
  - Resumen de clientes
  - Estadísticas de grupo
  - Entrenamientos pendientes de revisar
  - Acciones rápidas

**5. Gestión de Clientes**
- [ ] ClientsListScreen (entrenador ve sus clientes)
- [ ] ClientDetailScreen (progreso del cliente, historial)
- [ ] Comparación entre clientes

---

### 🟢 BAJA PRIORIDAD - Sprint 4 (2-3 semanas)
#### Polish & Optimización

**1. Offline Support**
- [ ] SQLDelight para cache local
- [ ] Sincronización automática
- [ ] Indicador de estado de conexión

**2. Realtime Features**
- [ ] Actualización en tiempo real de entrenamientos
- [ ] Comentarios en tiempo real
- [ ] Notificaciones push instantáneas

**3. Monetización**
- [ ] Integración de pagos (Stripe/RevenueCat)
- [ ] Pantalla de suscripciones
- [ ] Gestión de límites por plan
- [ ] Periodo de prueba gratuito

**4. Analytics & Tracking**
- [ ] Integración con Firebase Analytics
- [ ] Tracking de eventos clave
- [ ] Crashlytics

**5. Testing**
- [ ] Unit tests para Use Cases
- [ ] Integration tests para Repositories
- [ ] UI tests para screens críticas
- [ ] Tests de rendimiento

**6. UX Improvements**
- [ ] Animaciones y transiciones
- [ ] Skeleton loaders
- [ ] Error states mejorados
- [ ] Empty states
- [ ] Pull to refresh
- [ ] Infinite scroll

---

## 📅 Timeline Estimado

### Mes 1 - MVP Core
- **Semana 1-2**: Sprint 1 (Backend & Data Layer)
  - Crear todas las tablas en Supabase
  - Implementar repositorios
  - Use cases críticos

- **Semana 3-4**: Sprint 2 Parte 1 (UI Básica)
  - Dashboard del cliente
  - Lista y detalle de entrenamientos
  - Crear entrenamientos (entrenador)

### Mes 2 - Features Principales
- **Semana 5-6**: Sprint 2 Parte 2 (Progress & Groups)
  - Sistema de progreso con gráficos
  - Gestión de grupos
  - Perfil de usuario

- **Semana 7-8**: Sprint 3 (Features Avanzadas)
  - Comentarios
  - Adjuntos
  - Notificaciones
  - Dashboard del entrenador

### Mes 3 - Polish & Launch
- **Semana 9-10**: Sprint 4 Parte 1 (Offline & Realtime)
  - SQLDelight
  - Sincronización
  - Realtime updates

- **Semana 11-12**: Sprint 4 Parte 2 (Polish & Testing)
  - Testing completo
  - UX improvements
  - Bug fixes
  - Preparación para lanzamiento

---

## 🎯 Hitos del Proyecto

### 🏁 Milestone 1: Auth Completo (✅ COMPLETADO)
- Login/Register funcional
- Supabase Auth integrado
- Navegación básica

### 🏁 Milestone 2: MVP Backend (✅ COMPLETADO - 2026-02-04)
- ✅ Todas las tablas creadas con RLS
- ✅ 6 Repositorios implementados (Auth, Opposition, Training, TestResult, User, Group)
- ✅ 21 Use Cases implementados (Auth:3, Opposition:5, Training:6, Progress:4, Group:2)
- ✅ Testing infrastructure completa (29 tests, 0 costo BD)
- ✅ Koin DI configurado para todos los componentes

### 🏁 Milestone 3: MVP UI Cliente (🔄 EN PROGRESO - Iniciado 2026-02-04)
- [ ] Dashboard del Cliente (próximo)
- [ ] Cliente puede ver y completar entrenamientos
- [ ] Cliente puede registrar resultados
- [ ] Cliente puede ver su progreso
- [ ] Cliente puede unirse a grupos
- [ ] Cliente puede ver oposiciones y pruebas físicas

### 🏁 Milestone 4: MVP UI Entrenador (⏳ FUTURO)
- Entrenador puede crear grupos
- Entrenador puede asignar entrenamientos
- Entrenador puede ver progreso de clientes

### 🏁 Milestone 5: Features Completas (⏳ FUTURO)
- Comentarios y adjuntos
- Notificaciones
- Offline support

### 🏁 Milestone 6: Production Ready (⏳ FUTURO)
- Testing completo
- UX polish
- Analytics
- Publicación en stores

---

## 📝 Notas de Desarrollo

### Principios a seguir
1. **Mobile-first**: Diseñar pensando en pantallas pequeñas
2. **Offline-capable**: Cache local para mejor UX
3. **Type-safe**: Usar sealed classes y enums
4. **Testable**: Inyección de dependencias, interfaces claras
5. **Documented**: KDoc en clases y funciones públicas

### Stack Tecnológico Confirmado
- Kotlin Multiplatform 2.3.0
- Compose Multiplatform 1.10.0
- Supabase Kotlin 3.3.0
- Koin 4.1.0
- Ktor 3.0.2
- Navigation Compose 2.9.1
- SQLDelight (próximamente)
- Coil 3.0.4

### Convenciones de Código
- **Packages**: `com.oppositrack.*`
- **Naming**: PascalCase para clases, camelCase para funciones
- **Use Cases**: `[Verbo][Recurso]UseCase`
- **ViewModels**: MVI pattern con State + Event
- **Repositories**: `[Recurso]Repository` interface + `[Recurso]RepositoryImpl`

---

## 🚀 Próxima Acción Inmediata

**PRIORIDAD MÁXIMA**: Implementar ClientDashboardScreen (Milestone 3 - UI Cliente)

**Backend Status**: ✅ 100% COMPLETADO
- ✅ 6 Repositories implementados
- ✅ 21 Use Cases implementados
- ✅ 29 tests funcionando (0 costo BD)
- ✅ Arquitectura Clean Architecture completa

**Siguiente paso**:
1. Crear `ClientDashboardViewModel` con patrón MVI
   - State: próximos entrenamientos, progreso, estadísticas
   - Events: refresh, navigateToTrainings, navigateToProgress
   - Effects: navigation, snackbars

2. Crear `ClientDashboardScreen` (Compose UI)
   - Card con próximos entrenamientos
   - Card con progreso general
   - Cards de estadísticas (tests completados, tendencia)
   - Botones de acción rápida

3. Integrar Use Cases:
   - GetMyTrainingsUseCase (para próximos entrenamientos)
   - GetMyProgressUseCase (para progreso general)

4. Registrar ViewModel en Koin

5. Configurar navegación desde HomeScreen

---

**Última actualización**: 2026-02-04
**Versión del plan**: 2.0
