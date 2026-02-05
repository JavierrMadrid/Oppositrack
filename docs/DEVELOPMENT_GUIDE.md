# 🚀 Guía de Desarrollo - Oppositrack

**Actualizado**: 2026-02-05
**Versión MVP**: 92% completado
**Estado Actual**: Backend 100% ✅ | UI Cliente 100% ✅ | UI Trainer 0% ⏳

---

## 📋 Tabla de Contenidos

1. [Estado Actual del Proyecto](#estado-actual-del-proyecto)
2. [Roadmap de Desarrollo](#roadmap-de-desarrollo)
3. [Workflow de Desarrollo](#workflow-de-desarrollo)
4. [Comandos Útiles](#comandos-útiles)
5. [Estructura del Proyecto](#estructura-del-proyecto)
6. [Guía para Implementar Nuevas Features](#guía-para-implementar-nuevas-features)
7. [Validaciones y Lógica de Negocio](#validaciones-y-lógica-de-negocio)
8. [Troubleshooting](#troubleshooting)

---

## Estado Actual del Proyecto

### ✅ Milestone 1: Auth Completo (COMPLETADO)
- ✅ Login/Register funcional
- ✅ Supabase Auth integrado
- ✅ Navegación básica

### ✅ Milestone 2: MVP Backend (COMPLETADO - 2026-02-04)
- ✅ 11 tablas creadas con RLS
- ✅ 6 Repositories implementados
  - AuthRepository
  - OppositionRepository (solo lectura)
  - TrainingRepository (CRUD completo)
  - TestResultRepository (progreso y tendencias)
  - UserRepository (perfil, suscripciones, imágenes)
  - GroupRepository (grupos, membresías, códigos)
- ✅ 21 Use Cases implementados
- ✅ 29 tests funcionando (0 costo BD)
- ✅ Koin DI configurado

### ✅ Milestone 3: Theme System + Navigation (COMPLETADO - 2026-02-05)
**Objetivo**: Sistema de diseño moderno y navegación BottomBar

**Completado:**
- ✅ ClientDashboardScreen + ViewModel (legado - pre-navigation refactor)
- ✅ Theme System
  - Colores: Primary (Azul Eléctrico #2563EB), Secondary (Verde Menta #10B981)
  - Shapes: RoundedCornerShape(16.dp) cards, Pills (50) para botones
  - ModernCard: Componente base reutilizable
  - Typography Material3 completa
- ✅ Navigation con BottomBar
  - 4 tabs: Home, Calendario, Estadísticas, Perfil
  - Contenido dinámico según user.role (CLIENT/TRAINER)
  - MainViewModel con MVI pattern

### ✅ Milestone 4: UI Cliente Completa (COMPLETADO - 2026-02-05)
**Objetivo**: Flujo completo para clientes

**Home (Cliente):** ✅
- ✅ Hero Section: "Entrenamiento de Hoy" (TrainingHeroCard)
- ✅ Widget Racha: 7 días con círculos (verde = completado)
- ✅ Acciones rápidas: Calendario, Estadísticas, Registrar
- ✅ HomeViewModel con MVI pattern
- ✅ Componentes reutilizables: StreakWidget, TrainingHeroCard

**Calendario (Cliente):** ✅
- ✅ WeekStrip: 14 días scrollable (-7 a +6 desde hoy)
- ✅ Month View: DatePicker modal Material3
- ✅ Lista de entrenamientos del día seleccionado
- ✅ FAB: Crear entrenamiento
- ✅ CalendarViewModel con MVI pattern
- ✅ Componentes reutilizables: WeekStrip, TrainingCard
- ✅ Estados: Loading, Error, Empty, Content

**Estadísticas (Cliente):** ✅
- ✅ StatsViewModel con MVI pattern
- ✅ Summary card con contadores de tendencias (Mejorando/Estables/Bajando)
- ✅ Filter chips para seleccionar pruebas individuales
- ✅ Progress cards con tendencias (IMPROVING/STABLE/DECLINING)
- ✅ Trend badges color-coded con iconos (TrendingUp/Flat/Down)
- ✅ Progress bars (current vs best value)
- ✅ Histórico de resultados (últimos 10)
- ✅ Smart value formatting (tiempo, distancia, repeticiones)
- ✅ Integración con GetMyProgressUseCase, GetProgressForTestUseCase, GetHistoricalResultsUseCase
- ✅ Estados: Loading, Error, Empty, Content

**Perfil (Cliente):** ✅
- ✅ Avatar con iniciales (círculo primario)
- ✅ Información personal: nombre, email, role badge
- ✅ Suscripción: Plan Gratuito / Premium con hint de upgrade
- ✅ Configuración de oposición objetivo
- ✅ Editar Perfil, Privacidad, Notificaciones (placeholders)
- ✅ Botón Cerrar Sesión (navegación a Login)
- ✅ ProfileViewModel con MVI pattern
- ✅ Estados: Loading, Error, Content
- ✅ Logout navigation integrado

### ⏳ Milestone 5: UI Entrenador (SPRINT 4 - Semana 5-6)
**Objetivo**: Vista CRM y gestión de clientes

**Prerequisitos (5 Use Cases nuevos):**
- ⏳ GetMyClientsUseCase
- ⏳ GetTrainingsForMyClientsUseCase
- ⏳ GetClientProgressUseCase
- ⏳ GetAllClientsStatsUseCase
- ⏳ UpdateClientPaymentStatusUseCase (campo manual isPaid)

**Home (Trainer):**
- ⏳ Vista CRM: Lista de clientes
- ⏳ ClientCard: Avatar, nombre, chips de estado
- ⏳ Acciones: Ver perfil, Editar rutina
- ⏳ Filtros: Todos, Pagados, Pendientes

**Calendario (Trainer):**
- ⏳ WeekStrip compartido
- ⏳ Lista agrupada por cliente
- ⏳ Indicador visual de a quién pertenece cada entrenamiento
- ⏳ FAB: Asignar entrenamiento

**Estadísticas (Trainer):**
- ⏳ Dropdown: "Todos los clientes" / Cliente específico
- ⏳ Gráficos comparativos (modo todos)
- ⏳ Gráficos detallados (modo individual)

**Perfil (Trainer):**
- ⏳ Información personal
- ⏳ Gestión de grupos
- ⏳ Configuración de suscripción

### ⏳ Milestone 6: Features Avanzadas (POST-MVP)
- Comentarios en tiempo real
- Adjuntos (imágenes, videos)
- Notificaciones push
- Modo offline
- Sistema de pagos integrado (Stripe/PayPal)

---

## Roadmap de Desarrollo

### 🎯 Sprint 3 - UI Foundation (Semana 3 - 2026-02-05)
**Objetivo**: Theme System + Navigation + Pantallas Cliente

**Día 1-2: Theme System & Navigation** ⭐
- [x] Crear `presentation/theme/Color.kt`
  - Primary: Color(0xFF2563EB) - Azul Eléctrico
  - Secondary: Color(0xFF10B981) - Verde Menta
  - Surface: Color.White
  - Background: Color(0xFFF8F9FA)
  - Error, Success, Warning
- [x] Crear `presentation/theme/Shape.kt`
  - CardShape: RoundedCornerShape(16.dp)
  - ButtonShape: RoundedCornerShape(50) - Pill
- [x] Crear `presentation/theme/Type.kt`
  - Typography con Material3
- [x] Crear `presentation/theme/Theme.kt`
  - OpposiTrackTheme composable
- [x] Crear `presentation/components/ModernCard.kt`
  - Wrapper de ElevatedCard con defaults
- [x] Implementar MainScreen con NavigationBar
  - 4 tabs: Home, Calendario, Stats, Perfil
  - Scaffold con BottomBar persistente
  - Routing dinámico según user.role

**Día 3-4: HomeScreen (Cliente)** ✅
- [x] HomeViewModel (MVI)
  - State: entrenamientoHoy, racha (7 días), isLoading
  - Events: StartTraining, Refresh, Navigate actions
  - Use Cases: GetMyTrainingsUseCase, GetCurrentUserUseCase
  - calculateStreak() para racha de 7 días
- [x] HomeScreen UI
  - Hero Section: "Entrenamiento de Hoy" (ModernCard grande)
  - Widget Racha: Fila de 7 círculos con estados (completado/pendiente/hoy)
  - Acciones rápidas: 3 botones pill (Calendario, Estadísticas, Registrar)
  - Saludo personalizado: "¡Hola, [Nombre]!"
- [x] Componente reutilizable: StreakWidget
- [x] Componente reutilizable: TrainingHeroCard

**Día 5-7: CalendarScreen (Cliente)** ✅
- [x] CalendarViewModel (MVI)
  - State: selectedDate, trainings (filtrados por fecha), showMonthPicker
  - Events: SelectDate, CreateTraining, OpenMonthPicker
  - Filtrado automático de trainings por selectedDate
- [x] CalendarScreen UI
  - WeekStrip: LazyRow con 14 días (-7 a +6 desde hoy)
  - Header con botón de Month picker
  - Lista de entrenamientos del día seleccionado
  - FAB: Crear entrenamiento
  - Empty state con CTA
- [x] Componente reutilizable: WeekStrip (con auto-scroll)
- [x] Componente reutilizable: TrainingCard (status indicators)
- [x] DatePicker modal (Material3)

**Día 8: ProfileScreen** ✅
- [x] ProfileViewModel (MVI)
  - State: user, isLoading, error, computed properties
  - Events: Refresh, EditProfile, Logout, ManageGroups, SelectOpposition
  - loadProfile() con GetCurrentUserUseCase
- [x] ProfileScreen UI
  - Avatar con iniciales (círculo primario)
  - Header: nombre, email, role badge (AssistChip)
  - Subscription card con hint de upgrade
  - Secciones específicas por rol (TRAINER: Gestionar Grupos, CLIENT: Mi Oposición)
  - Cuenta: Editar Perfil, Privacidad, Notificaciones
  - Botón Cerrar Sesión (error color)
  - App version footer
- [x] Logout navigation integrado (Main → Login, clear stack)
- [x] getInitials() helper para avatar

**Día 9: StatsScreen (Cliente)** ✅
- [x] StatsViewModel (MVI)
  - State: allProgress, selectedTestId, historicalResults, filteredResults
  - Events: Refresh, SelectTest, ClearFilter, ViewTestDetail
  - loadProgress(), loadHistoricalResults(), selectTest()
  - Computed properties: improvingCount, decliningCount, stableCount
- [x] StatsScreen UI
  - Summary card: 3 columnas con contadores de tendencias + iconos color-coded
  - Filter chips: LazyRow con "Todas" + chips individuales por prueba
  - Progress cards: Cada test con trend badge, current/best values, progress bar
  - Historical results: Lista de últimos 10 resultados con fecha y notas
  - Empty state con CTA "Registrar Resultado"
- [x] Smart formatting helpers:
  - formatValue(): mm:ss para tiempos, X.XX m para distancias, X reps para repeticiones
  - formatDate(): "D MMM YYYY" (español)
- [x] Trend visualization:
  - IMPROVING: Tertiary color + TrendingUp icon
  - STABLE: OnSurfaceVariant + TrendingFlat icon
  - DECLINING: Error color + TrendingDown icon
- [x] Estados completos: Loading, Error, Empty, Content

**Prioridad 3: RecordResultScreen** (2 días)
- [ ] RecordResultViewModel
  - State: selected test, value, validation
  - Events: selectTest, updateValue, submit
- [ ] RecordResultScreen UI
  - Selector de prueba física
  - Input de valor
  - Validaciones
  - Guardar resultado
- [ ] Integración con RecordTestResultUseCase

### 📅 Sprint 2 (Semana 3-4)
**Objetivo**: Progreso y grupos

**Prioridad 4: ProgressScreen** (2-3 días)
- [ ] ProgressViewModel
- [ ] Gráficos de evolución
- [ ] Histórico de resultados
- [ ] Filtros por prueba física

**Prioridad 5: GroupsScreen** (2-3 días)
- [ ] GroupsListViewModel
- [ ] Lista de grupos
- [ ] JoinGroupScreen (código invitación)

### 📅 Sprint 3 (Semana 5-6)
**Objetivo**: Dashboard entrenador

- [ ] TrainerDashboardScreen
- [ ] CreateTrainingScreen
- [ ] ClientsListScreen
- [ ] GroupDetailScreen

---

## Workflow de Desarrollo

### 1. Para Implementar una Nueva Screen

```bash
# 1. Crear el ViewModel (MVI Pattern)
# Ubicación: presentation/[feature]/[Feature]ViewModel.kt
# Incluir: State, Events, BaseViewModel

# 2. Crear la Screen (Compose UI)
# Ubicación: presentation/[feature]/[Feature]Screen.kt
# Usar Material3 components

# 3. Registrar ViewModel en Koin
# Archivo: di/AppModule.kt
# Agregar: viewModelOf(::[Feature]ViewModel)

# 4. Agregar ruta en Screen.kt
# Si tiene parámetros: data class Feature(val id: String)
# Si no: data object Feature

# 5. Configurar en NavGraph.kt
# Agregar composable<Screen.Feature> { ... }

# 6. Conectar con Use Cases existentes
# Inyectar en constructor del ViewModel
```

### 2. Para Implementar un Nuevo Use Case

```bash
# 1. Verificar que el Repository existe
# Si no existe, implementar primero el Repository

# 2. Crear Use Case
# Ubicación: domain/usecase/[category]/[Action][Resource]UseCase.kt
# Extender: ParamsUseCase<Params, T>

# 3. Definir Params data class
data class Params(
    val param1: String,
    val param2: Int
)

# 4. Implementar execute()
override suspend fun execute(params: Params): Result<T> {
    return repository.method(params)
}

# 5. Registrar en Koin
# Archivo: di/AppModule.kt
# Agregar: singleOf(::[Action][Resource]UseCase)
```

### 3. Para Implementar un Nuevo Repository

```bash
# 1. Definir interfaz en domain/repository
interface [Resource]Repository {
    suspend fun method(): Result<T>
}

# 2. Crear DTOs en data/repository
@Serializable
data class [Resource]Data(@SerialName("...") ...)

# 3. Crear mapper
fun [Resource]Data.toDomain(): [Resource] = ...

# 4. Implementar Repository
class [Resource]RepositoryImp : [Resource]Repository {
    private val supabase = SupabaseClientProvider.client

    override suspend fun method(): Result<T> {
        return try {
            val data = supabase.postgrest.from("table")...
            Result.success(data.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error message")
        }
    }
}

# 5. Registrar en Koin
# Archivo: di/AppModule.kt
# Agregar: singleOf(::[Resource]RepositoryImp) bind [Resource]Repository::class
```

---

## Comandos Útiles

### Build & Run

```bash
# Build Android debug APK
./gradlew :composeApp:assembleDebug

# Run all tests
./gradlew test

# Run specific test
./gradlew test --tests "FakeRepositoriesQuickTest"

# Clean build
./gradlew clean build

# List all Gradle tasks
./gradlew tasks
```

### Git

```bash
# Commit con mensaje descriptivo
git add -A
git commit -m "feat: Add TrainingsListScreen with filters"
git push -u origin [branch-name]

# Branches siempre empiezan con: claude/
```

### Testing

```bash
# Run Fake repository tests (ultra-fast, 0 DB cost)
./gradlew test --tests "*Fake*"

# Run all tests with verbose output
./gradlew test --console=plain
```

---

## Estructura del Proyecto

```
Oppositrack/
├── composeApp/
│   └── src/
│       ├── commonMain/kotlin/com/oppositrack/
│       │   ├── core/
│       │   │   ├── data/
│       │   │   │   └── SupabaseClientProvider.kt
│       │   │   ├── domain/
│       │   │   │   └── UseCase.kt
│       │   │   ├── presentation/
│       │   │   │   └── BaseViewModel.kt
│       │   │   └── util/
│       │   │       └── Result.kt
│       │   ├── data/
│       │   │   └── repository/
│       │   │       ├── TrainingRepositoryImp.kt
│       │   │       ├── TestResultRepositoryImp.kt
│       │   │       ├── UserRepositoryImp.kt
│       │   │       ├── GroupRepositoryImp.kt
│       │   │       ├── OppositionRepositoryImp.kt
│       │   │       └── SupabaseAuthRepositoryImp.kt
│       │   ├── domain/
│       │   │   ├── model/
│       │   │   │   ├── User.kt
│       │   │   │   ├── Opposition.kt
│       │   │   │   ├── Training.kt
│       │   │   │   ├── TestResult.kt
│       │   │   │   └── Group.kt
│       │   │   ├── repository/
│       │   │   │   └── [All Repository Interfaces]
│       │   │   └── usecase/
│       │   │       ├── auth/
│       │   │       ├── opposition/
│       │   │       ├── training/
│       │   │       ├── progress/
│       │   │       └── group/
│       │   ├── presentation/
│       │   │   ├── auth/
│       │   │   │   ├── login/
│       │   │   │   └── register/
│       │   │   ├── dashboard/
│       │   │   │   ├── ClientDashboardViewModel.kt
│       │   │   │   └── ClientDashboardScreen.kt
│       │   │   ├── home/
│       │   │   └── navigation/
│       │   │       ├── Screen.kt
│       │   │       └── NavGraph.kt
│       │   ├── di/
│       │   │   └── AppModule.kt
│       │   └── App.kt
│       ├── commonTest/kotlin/
│       │   └── com/oppositrack/data/repository/
│       │       ├── fake/
│       │       │   ├── FakeTrainingRepository.kt
│       │       │   ├── FakeTestResultRepository.kt
│       │       │   ├── FakeUserRepository.kt
│       │       │   └── FakeGroupRepository.kt
│       │       ├── FakeRepositoriesQuickTest.kt
│       │       ├── TestResultRepositoryFakeTest.kt
│       │       └── README_TESTS.md
│       ├── androidMain/
│       └── iosMain/
├── docs/
│   ├── ARCHITECTURE.md
│   ├── DEVELOPMENT_GUIDE.md (este archivo)
│   ├── TESTING_GUIDE.md
│   ├── SETUP.md
│   └── sql/
│       ├── supabase-complete-schema.sql
│       ├── supabase-initial-data.sql
│       └── test-data-setup.sql
├── README.md
└── CLAUDE.md (instrucciones para Claude Code)
```

---

## Guía para Implementar Nuevas Features

### Checklist Completo

**1. Domain Layer**
- [ ] Crear/actualizar entidades en `domain/model/`
- [ ] Definir interface Repository en `domain/repository/`
- [ ] Crear Use Case en `domain/usecase/[category]/`

**2. Data Layer**
- [ ] Crear DTOs con `@Serializable` y `@SerialName`
- [ ] Implementar mapper `toDomain()`
- [ ] Implementar Repository en `data/repository/`
- [ ] Manejar errores con `Result<T>`

**3. Presentation Layer**
- [ ] Crear State data class (implements `UiState`)
- [ ] Crear Events sealed class (implements `UiEvent`)
- [ ] Implementar ViewModel (extends `BaseViewModel`)
- [ ] Crear Screen con Compose UI
- [ ] Manejar loading/error/success states

**4. Navigation**
- [ ] Agregar ruta en `Screen.kt`
- [ ] Configurar composable en `NavGraph.kt`
- [ ] Conectar navegación desde otras screens

**5. DI (Koin)**
- [ ] Registrar Repository en `dataModule`
- [ ] Registrar Use Cases en `domainModule`
- [ ] Registrar ViewModel en `presentationModule`

**6. Testing**
- [ ] Crear Fake Repository (opcional)
- [ ] Escribir tests unitarios
- [ ] Probar flujos completos

---

## Validaciones y Lógica de Negocio

### Validaciones de Usuario

**Email:**
- Formato válido (regex)
- No puede estar vacío

**Contraseña:**
- Mínimo 6 caracteres
- No puede estar vacía

**Perfil:**
- Nombre: mínimo 2 caracteres
- Teléfono: formato español opcional (+34 XXX XXX XXX)

### Validaciones de Entrenamientos

**Crear Entrenamiento:**
- Título: no vacío
- scheduledDate: no puede ser en el pasado (modo estricto)
- Al menos 1 ejercicio
- targetValue de ejercicios: > 0

**Completar Entrenamiento:**
- Solo entrenamientos SCHEDULED o IN_PROGRESS
- Registra completedAt automáticamente

**Comentarios:**
- Content: no vacío
- Máximo 500 caracteres

### Validaciones de Resultados

**Registrar Resultado:**
- value: > 0
- Debe existir el physicalTest
- Valida automáticamente si pasa o no según criterios

### Validaciones de Grupos

**Crear Grupo:**
- name: no vacío, 3-50 caracteres
- invitationCode: auto-generado (6 caracteres alfanuméricos)
- maxMembers: opcional, si se especifica debe ser > 0

**Unirse a Grupo:**
- invitationCode: exactamente 6 caracteres
- No puede estar ya en el grupo
- Respeta límite maxMembers

### Subscripciones

**Límites por Plan:**
- **FREE**:
  - 0 grupos máximo
  - Ver solo sus propios datos
- **TRAINER_BASIC**:
  - 3 grupos máximo
  - 10 clientes por grupo
- **TRAINER_PRO**:
  - Grupos ilimitados
  - 50 clientes por grupo
  - Estadísticas avanzadas

---

## Troubleshooting

### Errores Comunes

**1. "Result.data!! - Unresolved reference"**
```kotlin
// ❌ Incorrecto
val data = result.data!!

// ✅ Correcto
val data = result.getOrNull()!!
// o mejor aún:
result.handleResult(
    onSuccess = { data -> ... },
    onError = { _, message -> ... }
)
```

**2. "kotlinx.datetime.DateTimeUnit no encontrado"**
```kotlin
// ❌ Incorrecto
import kotlinx.datetime.DateTimeUnit
now.minus(DateTimeUnit.DAY, 7)

// ✅ Correcto
import kotlin.time.Duration.Companion.days
now.minus(7.days)
```

**3. "Supabase query no devuelve resultados"**
```kotlin
// Verificar:
// 1. RLS policies en Supabase
// 2. Usuario autenticado
// 3. Nombres de columnas con snake_case
// 4. @SerialName en DTOs

// Debug:
postgrest.from("table").select().decodeList<DTO>()
    .also { println("Results: $it") }
```

**4. "ViewModel no se inyecta"**
```kotlin
// Verificar en AppModule.kt:
val presentationModule = module {
    viewModelOf(::YourViewModel) // ✅ Debe estar registrado
}

// En Screen:
val viewModel = koinViewModel<YourViewModel>() // ✅ Correcto
```

**5. "Navigation no funciona"**
```kotlin
// Verificar:
// 1. Screen definida en Screen.kt
// 2. Composable configurado en NavGraph.kt
// 3. @Serializable en Screen sealed class
// 4. Usar navController.navigate(Screen.YourScreen)
```

### Performance Tips

1. **Usa Fake Repositories para desarrollo**
   - 0 latencia
   - 0 costo de BD
   - Desarrollo más rápido

2. **Limita queries de Supabase**
   - Usa `.limit()` en listados
   - Implementa paginación para listas largas

3. **Cache de datos**
   - StateFlow mantiene estado en memoria
   - Considera agregar cache local (futuro)

4. **Compose Performance**
   - Usa `remember` para cálculos costosos
   - `LazyColumn` para listas largas
   - `derivedStateOf` para estados derivados

---

## Próximos Pasos

### Corto Plazo (Esta Semana)
1. Implementar TrainingsListScreen
2. Implementar TrainingDetailScreen
3. Implementar RecordResultScreen

### Mediano Plazo (Próximas 2 Semanas)
1. ProgressScreen con gráficos
2. GroupsScreen con funcionalidad completa
3. Dashboard del Entrenador

### Largo Plazo (Próximo Mes)
1. Sistema de comentarios mejorado
2. Upload de archivos
3. Notificaciones push
4. Offline support con SQLDelight

---

## Recursos Adicionales

- **Documentación Completa**: Ver `/docs/ARCHITECTURE.md`
- **Guía de Testing**: Ver `/docs/TESTING_GUIDE.md`
- **Setup Inicial**: Ver `/docs/SETUP.md`
- **Kotlin Multiplatform**: https://kotlinlang.org/docs/multiplatform.html
- **Compose Multiplatform**: https://www.jetbrains.com/lp/compose-multiplatform/
- **Supabase Kotlin**: https://supabase.com/docs/reference/kotlin/introduction

---

**Última actualización**: 2026-02-04
**Versión**: 2.0
**Mantenido por**: Claude Code Agent
