# 📋 Plan de Desarrollo Oppositrack
## Estado Actual y Roadmap

---

## 📚 Documentación Relacionada

- **[SCREENS_ARCHITECTURE.md](./SCREENS_ARCHITECTURE.md)**: Arquitectura completa de las 18 pantallas del MVP con diseños UI, estados, navegación y componentes reutilizables
- **[SUPABASE_SETUP.md](./SUPABASE_SETUP.md)**: Guía paso a paso para configurar la base de datos
- **[supabase-complete-schema.sql](./supabase-complete-schema.sql)**: Script SQL completo con 11 tablas y RLS
- **[supabase-initial-data.sql](./supabase-initial-data.sql)**: Datos iniciales con 10 oposiciones y 40 pruebas físicas

---

## 📊 Estado Actual del Proyecto (2026-02-03)

### ✅ COMPLETADO (40% del MVP)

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

- [x] **6 Repository Interfaces** definidas:
  - AuthRepository ✅ IMPLEMENTADO
  - TrainingRepository
  - UserRepository
  - OppositionRepository
  - GroupRepository
  - TestResultRepository

- [x] **6 Use Cases** implementados:
  - LoginUseCase, RegisterUseCase, GetCurrentUserUseCase
  - GetMyTrainingsUseCase, CreateTrainingUseCase
  - RecordTestResultUseCase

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

#### Documentación
- [x] **SCREENS_ARCHITECTURE.md**: Especificación completa de 18 pantallas
  - UI mockups en texto
  - States y ViewModels
  - Use Cases necesarios por pantalla
  - Plan de implementación por Sprints
- [x] **SUPABASE_SETUP.md**: Guía completa de configuración
- [x] **SQL Scripts**: Schema + Initial Data

---

## ❌ PENDIENTE (60% del MVP)

### 🔴 CRÍTICO - Sprint 2 (1 semana) - Repositorios Core
**Objetivo**: Implementar los repositorios necesarios para el flujo Cliente

**Orden de implementación**:

**1. OppositionRepository** (Más simple - solo lectura)
- [ ] Tabla `opposition_types` (10 oposiciones españolas predefinidas)
- [ ] Tabla `physical_tests` (~60 pruebas con criterios por género)
- [ ] Tabla `trainer_groups` (grupos de entrenadores)
- [ ] Tabla `group_memberships` (relación cliente-grupo-oposición)
- [ ] Tabla `trainings` (entrenamientos programados)
- [ ] Tabla `training_exercises` (ejercicios por entrenamiento)
- [ ] Tabla `test_results` (resultados de pruebas físicas)
- [ ] Tabla `comments` (comentarios en entrenamientos)
- [ ] Tabla `attachments` (archivos adjuntos)
- [ ] Tabla `notifications` (sistema de notificaciones)
- [ ] Row Level Security (RLS) en todas las tablas
- [ ] Triggers automáticos (updated_at, etc.)
- [ ] Inserción de datos iniciales (oposiciones + pruebas)

**2. Implementar Data Sources & Repositories**
- [ ] OppositionDataSource + OppositionRepositoryImpl
  - Cargar oposiciones predefinidas
  - Filtrar por categoría
  - Buscar oposiciones
- [ ] TrainingDataSource + TrainingRepositoryImpl
  - CRUD entrenamientos
  - Filtrar por cliente/entrenador/estado
  - Agregar comentarios y adjuntos
- [ ] GroupDataSource + GroupRepositoryImpl
  - CRUD grupos
  - Gestionar membresías
  - Unirse mediante código de invitación
- [ ] TestResultDataSource + TestResultRepositoryImpl
  - Registrar resultados
  - Calcular progreso
  - Estadísticas y tendencias
- [ ] UserDataSource + UserRepositoryImpl
  - Actualizar perfil
  - Upload imagen de perfil
  - Gestionar suscripciones

**3. Use Cases críticos**
- [ ] Trainings:
  - GetTrainingDetailUseCase
  - UpdateTrainingUseCase
  - DeleteTrainingUseCase
  - CompleteTrainingUseCase
  - AddCommentUseCase
  - AddAttachmentUseCase
- [ ] Groups:
  - CreateGroupUseCase
  - GetMyGroupsUseCase
  - JoinGroupByCodeUseCase
  - GetGroupMembersUseCase
  - RemoveMemberUseCase
- [ ] Progress:
  - GetMyProgressUseCase
  - GetProgressForOppositionUseCase
  - GetProgressForTestUseCase
  - GetHistoricalResultsUseCase
- [ ] Oppositions:
  - GetAllOppositionsUseCase
  - GetOppositionDetailUseCase
  - SearchOppositionsUseCase

---

### 🟠 ALTA PRIORIDAD - Sprint 2 (2-3 semanas)
#### UI & Features Principales

**1. Dashboard del Cliente**
- [ ] ClientDashboardScreen
  - Próximos entrenamientos
  - Progreso general
  - Estadísticas rápidas
  - Acciones rápidas

**2. Gestión de Entrenamientos**
- [ ] TrainingsListScreen (lista de entrenamientos)
- [ ] TrainingDetailScreen (ver detalle + completar)
- [ ] CreateTrainingScreen (entrenador crea entrenamiento)
- [ ] ViewModels correspondientes (MVI)

**3. Sistema de Progreso**
- [ ] ProgressScreen
  - Gráficos de evolución (línea, barras)
  - Comparación con objetivos
  - Histórico de resultados
  - Filtros por prueba física
- [ ] CalendarScreen (calendario de entrenamientos)

**4. Gestión de Grupos**
- [ ] GroupsListScreen (lista de grupos)
- [ ] CreateGroupScreen (entrenador crea grupo)
- [ ] GroupDetailScreen (ver miembros, gestionar)
- [ ] JoinGroupScreen (cliente se une con código)

**5. Perfil de Usuario**
- [ ] ProfileScreen
  - Ver/editar información
  - Cambiar foto de perfil
  - Gestionar suscripción
  - Configuración
  - Cerrar sesión

**6. Oposiciones**
- [ ] OppositionsListScreen (seleccionar oposición objetivo)
- [ ] OppositionDetailScreen (ver pruebas físicas y criterios)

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

### 🏁 Milestone 2: MVP Backend (🔄 EN PROGRESO)
- Todas las tablas creadas
- Repositorios implementados
- Use cases principales

### 🏁 Milestone 3: MVP UI Cliente (⏳ PRÓXIMO)
- Cliente puede ver y completar entrenamientos
- Cliente puede registrar resultados
- Cliente puede ver su progreso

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

**PRIORIDAD MÁXIMA**: Crear el esquema completo de la base de datos en Supabase

1. Generar script SQL completo con:
   - Todas las tablas
   - Row Level Security
   - Triggers
   - Datos iniciales (oposiciones + pruebas físicas)

2. Ejecutarlo en Supabase SQL Editor

3. Implementar OppositionRepository (más simple, solo lectura)

4. Implementar TrainingRepository (CRUD completo)

---

**Última actualización**: 2026-02-03
**Versión del plan**: 1.0
