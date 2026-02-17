# 🎨 Arquitectura de Pantallas MVP - Oppositrack

**Versión**: 1.0
**Fecha**: 2026-02-03
**Estado**: Definición aprobada

---

## 📋 Índice

1. [Visión General](#visión-general)
2. [Pantallas por Rol](#pantallas-por-rol)
3. [Navegación](#navegación)
4. [Componentes Reutilizables](#componentes-reutilizables)
5. [Estados y ViewModels](#estados-y-viewmodels)
6. [Plan de Implementación](#plan-de-implementación)

---

## 🎯 Visión General

### Objetivo del MVP
Crear un flujo funcional completo para que:
- **Clientes** puedan auto-gestionar sus entrenamientos, registrar resultados y ver progreso
- **Entrenadores** puedan crear grupos, gestionar clientes y asignar entrenamientos

### Principios de Diseño
- ✅ **Mobile-first**: Diseño optimizado para pantallas pequeñas
- ✅ **Rol-based navigation**: Navegación diferente según rol del usuario
- ✅ **Material 3**: Seguir guidelines de Material Design 3
- ✅ **Accesibilidad**: Textos legibles, contraste adecuado, touch targets >= 48dp
- ✅ **Performance**: Lazy loading, paginación donde sea necesario

---

## 📱 Pantallas por Rol

### Pantallas Totales: 18
- **Compartidas**: 3 (Login, Register, Profile base)
- **Cliente**: 7 pantallas exclusivas
- **Entrenador**: 8 pantallas exclusivas

---

## 🔐 Fase 0: Autenticación (Compartidas)

### 1. SplashScreen
**Ruta**: `/splash`
**Propósito**: Verificar sesión activa y redirigir

#### UI
```
┌─────────────────────┐
│                     │
│                     │
│      [LOGO]         │
│    Oppositrack      │
│                     │
│   ⏳ Cargando...    │
│                     │
└─────────────────────┘
```

#### Lógica
1. Verificar si hay sesión activa (GetCurrentUserUseCase)
2. Si hay sesión:
   - Cliente → OppositionSelectionScreen (si no tiene oposición) o ClientDashboardScreen
   - Entrenador → TrainerDashboardScreen
3. Si no hay sesión → LoginScreen

#### State
```kotlin
sealed interface SplashState {
    data object Loading : SplashState
    data class Authenticated(val user: User) : SplashState
    data object Unauthenticated : SplashState
}
```

---

### 2. LoginScreen ✅ (EXISTE - actualizar)
**Ruta**: `/login`
**Propósito**: Iniciar sesión con email/password

#### UI Actual
```
┌─────────────────────┐
│   Iniciar Sesión    │
│                     │
│ Email:              │
│ [____________]      │
│                     │
│ Contraseña:         │
│ [____________] 👁   │
│                     │
│ [¿Olvidaste tu     ]│
│  contraseña?]       │
│                     │
│ [  INICIAR SESIÓN  ]│
│                     │
│ ¿No tienes cuenta?  │
│ [   REGÍSTRATE   ]  │
└─────────────────────┘
```

#### Mejoras Pendientes (Futuro - OAuth)
- Agregar botón "Continuar con Google" (OAuth)
- Separador "O" entre OAuth y email/password

#### Navegación
- Success → Según rol:
  - Cliente → OppositionSelectionScreen (si no tiene oposición) o ClientDashboardScreen
  - Entrenador → TrainerDashboardScreen
- Click "Regístrate" → RegisterScreen
- Click "¿Olvidaste tu contraseña?" → (Futuro) ForgotPasswordScreen

---

### 3. RegisterScreen ✅ (EXISTE - actualizar)
**Ruta**: `/register`
**Propósito**: Crear cuenta nueva

#### UI Actual
```
┌─────────────────────┐
│     Registro        │
│                     │
│ Nombre:             │
│ [____________]      │
│                     │
│ Email:              │
│ [____________]      │
│                     │
│ Contraseña:         │
│ [____________] 👁   │
│                     │
│ Confirmar:          │
│ [____________] 👁   │
│                     │
│ Rol:                │
│ ⚪ Cliente          │
│ ⚪ Entrenador       │
│                     │
│ [   REGISTRARSE  ]  │
│                     │
│ ¿Ya tienes cuenta?  │
│ [  INICIAR SESIÓN ] │
└─────────────────────┘
```

#### Navegación
- Success:
  - Cliente → OppositionSelectionScreen
  - Entrenador → TrainerDashboardScreen
- Click "Iniciar sesión" → LoginScreen

---

## 👤 Fase 1: Flujo Cliente (PRIORIDAD ALTA)

### 4. OppositionSelectionScreen (NUEVA)
**Ruta**: `/opposition-selection`
**Propósito**: Cliente selecciona su oposición objetivo (onboarding)

#### UI
```
┌─────────────────────┐
│ ← [X]  Elige tu     │
│        Oposición    │
│                     │
│ [🔍 Buscar...]      │
│                     │
│ Filtro: [Todas ▼]  │
│                     │
│ ┌─────────────────┐ │
│ │ 🚓 Policía Nac. │ │
│ │ Escala Básica   │ │
│ └─────────────────┘ │
│                     │
│ ┌─────────────────┐ │
│ │ 🚒 Bomberos CM  │ │
│ │ Conductor/a     │ │
│ └─────────────────┘ │
│                     │
│ ┌─────────────────┐ │
│ │ 🚓 Guardia Civil│ │
│ │ Cabos y Guardias│ │
│ └─────────────────┘ │
│                     │
│     ... (más)       │
└─────────────────────┘
```

#### Features
- Lista de 10 oposiciones predefinidas
- Filtro por categoría (dropdown):
  - Todas
  - Policía
  - Bomberos
  - Guardia Civil
  - Militar
  - Otros
- Buscador en tiempo real
- Cards con:
  - Emoji/icono
  - Nombre de la oposición
  - Categoría
- Click en card → Mostrar diálogo de confirmación
- Después de seleccionar → guardar en perfil → ClientDashboardScreen

#### State
```kotlin
data class OppositionSelectionState(
    val oppositions: List<OppositionType> = emptyList(),
    val filteredOppositions: List<OppositionType> = emptyList(),
    val selectedCategory: OppositionCategory? = null,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val error: String? = null
)
```

#### Use Cases Necesarios
- `GetAllOppositionsUseCase`
- `SelectOppositionUseCase` (actualizar perfil del usuario)

---

### 5. ClientDashboardScreen (NUEVA)
**Ruta**: `/client/dashboard`
**Propósito**: Pantalla principal del cliente

#### UI
```
┌─────────────────────┐
│ ☰  Hola, Juan       │
│     [Foto] 🔔       │
│                     │
│ 🎯 Oposición:       │
│ Policía Nacional    │
│ [Cambiar]           │
│                     │
│ 📅 Próximo Entre..  │
│ ┌─────────────────┐ │
│ │ Resistencia     │ │
│ │ 📅 Hoy 18:00    │ │
│ │ 4 ejercicios    │ │
│ └─────────────────┘ │
│                     │
│ 📊 Tu Progreso      │
│ ┌─────────────────┐ │
│ │ 🎯 65% aprobado │ │
│ │ ▓▓▓▓▓▓▓░░░      │ │
│ │ 13/20 pruebas   │ │
│ └─────────────────┘ │
│                     │
│ 🚀 Acciones Rápidas│
│ [➕ Entrenar]       │
│ [📊 Progreso]       │
│ [📅 Calendario]     │
│                     │
│ [══════════]        │
│  HOME LISTA PERFIL │
└─────────────────────┘
```

#### Features
- **Header**:
  - Hamburger menu (drawer con opciones)
  - Nombre del usuario + foto
  - Icono de notificaciones (badge si hay nuevas)
- **Widget Oposición**:
  - Mostrar oposición objetivo
  - Botón para cambiar → OppositionSelectionScreen
- **Widget Próximo Entrenamiento**:
  - Card con el entrenamiento SCHEDULED más próximo
  - Si no hay → mostrar "No hay entrenamientos programados"
  - Click → TrainingDetailScreen
- **Widget Progreso**:
  - % de pruebas aprobadas
  - Barra de progreso visual
  - Texto: "X/Y pruebas aprobadas"
  - Click → ProgressScreen
- **Acciones Rápidas**:
  - Botón: Crear entrenamiento → CreateTrainingScreen
  - Botón: Ver progreso → ProgressScreen
  - Botón: Ver calendario → (Futuro) CalendarScreen
- **Bottom Navigation**:
  - Home (actual)
  - Entrenamientos → TrainingsListScreen
  - Perfil → ProfileScreen

#### State
```kotlin
data class ClientDashboardState(
    val user: User? = null,
    val opposition: OppositionType? = null,
    val nextTraining: Training? = null,
    val progressPercentage: Int = 0,
    val approvedTests: Int = 0,
    val totalTests: Int = 0,
    val isLoading: Boolean = false,
    val error: String? = null
)
```

#### Use Cases Necesarios
- `GetCurrentUserUseCase`
- `GetOppositionByIdUseCase`
- `GetNextTrainingUseCase`
- `GetClientProgressSummaryUseCase`

---

### 6. TrainingsListScreen ✅ (IMPLEMENTADA)
**Ruta**: `/client/trainings`
**Propósito**: Ver todos los entrenamientos del cliente
**Implementación**: 2026-02-17

#### UI
```
┌─────────────────────┐
│ ← Entrenamientos    │
│                     │
│ [Próximos] [Comp.] │
│  [Perdidos]         │
│                     │
│ ┌─────────────────┐ │
│ │ Resistencia     │ │
│ │ 📅 Hoy 18:00    │ │
│ │ 🏃 4 ejercicios │ │
│ │ SCHEDULED       │ │
│ └─────────────────┘ │
│                     │
│ ┌─────────────────┐ │
│ │ Fuerza Superior │ │
│ │ 📅 Mañana 19:00 │ │
│ │ 💪 3 ejercicios │ │
│ │ SCHEDULED       │ │
│ └─────────────────┘ │
│                     │
│     ... (más)       │
│                     │
│          [➕]       │
└─────────────────────┘
```

#### Features
- **Tabs** (filtro por estado):
  - Próximos (SCHEDULED)
  - Completados (COMPLETED)
  - Perdidos (MISSED)
- **Lista de entrenamientos**:
  - Card por entrenamiento:
    - Título
    - Fecha y hora
    - Número de ejercicios
    - Icono según tipo de ejercicios
    - Chip de estado
  - Click en card → TrainingDetailScreen
  - Swipe para acciones rápidas (opcionales):
    - Editar
    - Eliminar
    - Marcar como completado
- **FAB** (Floating Action Button):
  - Click → CreateTrainingScreen

#### State
```kotlin
data class TrainingsListState(
    val trainings: List<Training> = emptyList(),
    val selectedFilter: TrainingStatus = TrainingStatus.SCHEDULED,
    val isLoading: Boolean = false,
    val error: String? = null
)
```

#### Use Cases Necesarios
- `GetMyTrainingsUseCase` (ya existe)
- `DeleteTrainingUseCase`
- `CompleteTrainingUseCase`

---

### 7. CreateTrainingScreen (NUEVA)
**Ruta**: `/client/training/create`
**Propósito**: Cliente crea su propio entrenamiento

#### UI
```
┌─────────────────────┐
│ ← Crear Entrena...  │
│                [✓]  │
│                     │
│ Título *            │
│ [____________]      │
│                     │
│ Descripción         │
│ [____________]      │
│ [____________]      │
│                     │
│ Fecha *             │
│ [📅 Hoy] [🕐 18:00]│
│                     │
│ Ejercicios *        │
│ ┌─────────────────┐ │
│ │ ➕ Añadir       │ │
│ │   ejercicio     │ │
│ └─────────────────┘ │
│                     │
│ ┌─────────────────┐ │
│ │ 🏃 Carrera 1000m│ │
│ │ Objetivo: 4:00  │ │
│ │ 3 series        │ │
│ │         [✏️] [🗑️]│ │
│ └─────────────────┘ │
│                     │
│ [  GUARDAR  ]       │
└─────────────────────┘
```

#### Features
- **Formulario**:
  - Título (TextField, obligatorio)
  - Descripción (TextField multiline, opcional)
  - Fecha (DatePicker)
  - Hora (TimePicker)
- **Sección Ejercicios**:
  - Botón: Añadir ejercicio → Modal de selección de prueba física
  - Lista de ejercicios añadidos:
    - Nombre de la prueba física
    - Objetivo definido
    - Series/repeticiones (opcional)
    - Botones: editar, eliminar
- **Modal: Seleccionar Prueba Física**:
  - Lista de pruebas físicas de la oposición del usuario
  - Cada prueba muestra:
    - Nombre
    - Unidad de medida
    - Criterio de aprobación
  - Click → Modal de configuración de ejercicio
- **Modal: Configurar Ejercicio**:
  - Prueba física seleccionada (no editable)
  - Input: Objetivo (número según unidad)
  - Input: Series (opcional)
  - Input: Repeticiones (opcional)
  - Botón: Añadir
- **Validación**:
  - Título no vacío
  - Al menos 1 ejercicio
  - Fecha no en el pasado (warning, no bloqueante)
- **Botón Guardar**:
  - Validar formulario
  - Guardar entrenamiento
  - Navegación: volver a TrainingsListScreen

#### State
```kotlin
data class CreateTrainingState(
    val title: String = "",
    val description: String = "",
    val scheduledDate: LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
    val exercises: List<TrainingExerciseForm> = emptyList(),
    val physicalTests: List<PhysicalTest> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val showExerciseDialog: Boolean = false,
    val selectedTestForExercise: PhysicalTest? = null,
    val errors: Map<String, String> = emptyMap(),
    val saveSuccess: Boolean = false
)

data class TrainingExerciseForm(
    val physicalTestId: String,
    val physicalTestName: String,
    val targetValue: Double?,
    val sets: Int?,
    val repetitions: Int?,
    val notes: String?
)
```

#### Use Cases Necesarios
- `GetPhysicalTestsForOppositionUseCase`
- `CreateTrainingUseCase` (ya existe)

---

### 8. TrainingDetailScreen (NUEVA)
**Ruta**: `/client/training/:id`
**Propósito**: Ver y completar entrenamiento

#### UI
```
┌─────────────────────┐
│ ← Resistencia  [⋮]  │
│                     │
│ 📅 Hoy, 18:00       │
│ Estado: SCHEDULED   │
│                     │
│ Descripción:        │
│ Trabajo de resisten │
│ cia aeróbica...     │
│                     │
│ Ejercicios (4)      │
│                     │
│ ┌─────────────────┐ │
│ │☐ Carrera 1000m  │ │
│ │  Objetivo: 4:00 │ │
│ │  3 series       │ │
│ │  [REGISTRAR]    │ │
│ └─────────────────┘ │
│                     │
│ ┌─────────────────┐ │
│ │☑ Dominadas      │ │
│ │  Objetivo: 10   │ │
│ │  ✓ 12 reps      │ │
│ │  [VER RESULTADO]│ │
│ └─────────────────┘ │
│                     │
│ [MARCAR COMPLETADO] │
│                     │
│ Comentarios (0)     │
│ (Futuro)            │
└─────────────────────┘
```

#### Features
- **Header**:
  - Título del entrenamiento
  - Menú (⋮): Editar, Eliminar, Cancelar
- **Info del entrenamiento**:
  - Fecha y hora programada
  - Estado (chip visual)
  - Descripción
- **Lista de ejercicios**:
  - Checkbox para marcar como hecho (visual, no guarda)
  - Nombre de la prueba física
  - Objetivo definido
  - Series/repeticiones si se definieron
  - Si ya tiene resultado registrado:
    - Mostrar valor logrado
    - Botón: "Ver resultado" → RecordResultScreen (modo lectura)
  - Si no tiene resultado:
    - Botón: "Registrar resultado" → RecordResultScreen (modo escritura)
- **Botón: Marcar como completado**:
  - Solo visible si estado = SCHEDULED o IN_PROGRESS
  - Cambia estado a COMPLETED
  - Guarda fecha de completado
- **Sección Comentarios** (Futuro):
  - Lista de comentarios
  - Input para añadir comentario (si hay entrenador)

#### State
```kotlin
data class TrainingDetailState(
    val training: Training? = null,
    val exercises: List<TrainingExerciseWithResult> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val showMenu: Boolean = false,
    val showDeleteDialog: Boolean = false
)

data class TrainingExerciseWithResult(
    val exercise: TrainingExercise,
    val result: TestResult?
)
```

#### Use Cases Necesarios
- `GetTrainingDetailUseCase`
- `CompleteTrainingUseCase`
- `DeleteTrainingUseCase`
- `UpdateTrainingStatusUseCase`

---

### 9. RecordResultScreen (NUEVA)
**Ruta**: `/client/result/record`
**Propósito**: Registrar resultado de una prueba física

#### UI (Modal o Pantalla Completa)
```
┌─────────────────────┐
│ ✕ Registrar Res...  │
│                     │
│ Prueba:             │
│ 🏃 Carrera 1000m    │
│                     │
│ Resultado *         │
│ [____] minutos      │
│ [____] segundos     │
│                     │
│ Objetivo: 4:00      │
│ Aprobado: < 4:00    │
│                     │
│ ┌─────────────────┐ │
│ │ ℹ️ Introducir   │ │
│ │ tu tiempo real  │ │
│ └─────────────────┘ │
│                     │
│ Notas (opcional)    │
│ [____________]      │
│ [____________]      │
│                     │
│ [   GUARDAR   ]     │
└─────────────────────┘
```

#### Features
- **Prueba seleccionada**:
  - Nombre
  - Icono
  - No editable
- **Input de resultado**:
  - Varía según unidad de medida:
    - TIME: Minutos + Segundos (o HH:MM:SS)
    - REPETITIONS: Número entero
    - DISTANCE: Número decimal + unidad (metros, km)
    - POINTS: Número decimal
    - CENTIMETERS: Número entero
- **Info de aprobación**:
  - Mostrar objetivo definido en el entrenamiento (si aplica)
  - Mostrar criterio de aprobación de la prueba física
  - Indicador visual: "Necesitas X para aprobar"
- **Cálculo automático**:
  - Al introducir el valor, calcular si aprobó o no
  - Mostrar feedback visual:
    - ✅ Verde si aprobó
    - ❌ Rojo si no aprobó
    - 💪 "¡Mejorado!" si es su mejor resultado
- **Notas** (opcional):
  - TextField multiline
  - Ej: "Me sentí cansado", "Condiciones de lluvia"
- **Botón Guardar**:
  - Validar que hay resultado
  - Guardar en base de datos
  - Si viene de entrenamiento, asociar trainingId
  - Volver a pantalla anterior
- **Adjuntos (Futuro)**:
  - Subir foto/video del resultado

#### State
```kotlin
data class RecordResultState(
    val physicalTest: PhysicalTest? = null,
    val trainingId: String? = null,
    val trainingExercise: TrainingExercise? = null,
    val value: Double? = null,
    val valueMinutes: Int? = null, // Para TIME
    val valueSeconds: Int? = null, // Para TIME
    val notes: String = "",
    val passed: Boolean? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val saveSuccess: Boolean = false
)
```

#### Use Cases Necesarios
- `RecordTestResultUseCase` (ya existe)
- `GetPhysicalTestByIdUseCase`

---

### 10. ProgressScreen (NUEVA)
**Ruta**: `/client/progress`
**Propósito**: Ver evolución del cliente

#### UI
```
┌─────────────────────┐
│ ← Mi Progreso       │
│                     │
│ [General] [Por Prueba]│
│                     │
│ 📊 Resumen General  │
│ ┌─────────────────┐ │
│ │ Pruebas:        │ │
│ │ 13/20 aprobadas │ │
│ │ ▓▓▓▓▓▓▓░░░ 65%  │ │
│ └─────────────────┘ │
│                     │
│ 📈 Evolución        │
│ ┌─────────────────┐ │
│ │   ^             │ │
│ │ 15│  •──•       │ │
│ │ 10│ •    •──•   │ │
│ │  5│•            │ │
│ │  0└────────────>│ │
│ │   E F M A M J   │ │
│ └─────────────────┘ │
│                     │
│ 📋 Por Prueba       │
│ ┌─────────────────┐ │
│ │ 🏃 Carrera 1000m│ │
│ │ Mejor: 3:45 ✅  │ │
│ │ Últ.: 3:50  ✅  │ │
│ │ Progreso: ↗️ +5%│ │
│ └─────────────────┘ │
│                     │
│     ... (más)       │
└─────────────────────┘
```

#### Features
- **Tabs**:
  - General: Resumen de todas las pruebas
  - Por Prueba: Detalle por prueba física
- **Tab General**:
  - Widget resumen:
    - Número de pruebas aprobadas / total
    - Barra de progreso
    - Porcentaje
  - Gráfico de evolución general (línea):
    - Eje X: Tiempo (últimos 6 meses)
    - Eje Y: % de pruebas aprobadas
    - Puntos interactivos
  - Lista de pruebas:
    - Nombre
    - Estado (aprobada/no aprobada)
    - Último resultado
    - Tendencia (mejorando/estable/empeorando)
    - Click → Ver detalle de esa prueba
- **Tab Por Prueba**:
  - Selector: Prueba física (dropdown)
  - Gráfico específico de esa prueba:
    - Eje X: Fechas de registros
    - Eje Y: Valor logrado
    - Línea horizontal: Criterio de aprobación
    - Área verde: Zona de aprobado
    - Puntos: Resultados registrados
  - Tabla de historial:
    - Fecha, Valor, Aprobado, Notas
    - Click → Ver detalle del resultado

#### State
```kotlin
data class ProgressState(
    val selectedTab: ProgressTab = ProgressTab.GENERAL,
    val overallProgress: ClientProgress? = null,
    val selectedPhysicalTestId: String? = null,
    val testProgress: ClientProgress? = null,
    val physicalTests: List<PhysicalTest> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

enum class ProgressTab {
    GENERAL,
    BY_TEST
}
```

#### Use Cases Necesarios
- `GetClientProgressForOppositionUseCase`
- `GetClientProgressForTestUseCase`
- `GetTestResultsInRangeUseCase`

---

### 11. ProfileScreen (NUEVA)
**Ruta**: `/profile`
**Propósito**: Ver y editar perfil del usuario

#### UI
```
┌─────────────────────┐
│ ← Perfil            │
│                     │
│     [Foto]          │
│   [Cambiar foto]    │
│                     │
│ Nombre              │
│ Juan Pérez          │
│ [✏️]                │
│                     │
│ Email               │
│ juan@example.com    │
│                     │
│ Teléfono            │
│ +34 600 123 456     │
│ [✏️]                │
│                     │
│ Rol                 │
│ 👤 Cliente          │
│                     │
│ Oposición           │
│ 🚓 Policía Nacional │
│ [Cambiar]           │
│                     │
│ Suscripción         │
│ 🆓 Gratis           │
│                     │
│ [  CERRAR SESIÓN  ] │
└─────────────────────┘
```

#### Features
- **Foto de perfil**:
  - Avatar circular
  - Botón: Cambiar foto → (Futuro) Abrir galería/cámara
- **Campos editables**:
  - Nombre (click en ✏️ → modal o inline edit)
  - Teléfono (click en ✏️ → modal o inline edit)
- **Campos no editables**:
  - Email (mostrar pero no editable)
  - Rol (mostrar como chip)
- **Oposición objetivo**:
  - Mostrar oposición actual
  - Botón: Cambiar → OppositionSelectionScreen
- **Suscripción**:
  - Mostrar tipo de suscripción
  - Si es entrenador: Botón "Gestionar suscripción" → (Futuro) SubscriptionScreen
- **Botón Cerrar sesión**:
  - Mostrar diálogo de confirmación
  - Logout → LoginScreen

#### State
```kotlin
data class ProfileState(
    val user: User? = null,
    val opposition: OppositionType? = null,
    val isEditingName: Boolean = false,
    val editedName: String = "",
    val isEditingPhone: Boolean = false,
    val editedPhone: String = "",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val showLogoutDialog: Boolean = false
)
```

#### Use Cases Necesarios
- `GetCurrentUserUseCase`
- `UpdateProfileUseCase`
- `UploadProfileImageUseCase` (Futuro)
- `LogoutUseCase`

---

## 👨‍🏫 Fase 2: Flujo Entrenador (EN DESARROLLO)

**Estado**: 🔄 En desarrollo - Fase 1 MVP
**Branch**: `claude/trainer-mvp-iaonV`
**Documentación completa**: Ver `docs/TRAINER_MODULE.md`

### Resumen del Módulo Entrenador

El módulo de entrenador permite a los usuarios con rol TRAINER:
- Gestionar grupos de clientes
- Invitar clientes por email
- Ver calendario con entrenamientos de todos sus clientes
- Acceder a listado de clientes con filtros
- Ver progreso individual de cada cliente

**Alcance Fase 1 (MVP)**:
- ✅ Gestión completa de grupos
- ✅ Sistema de invitación de clientes
- ✅ Calendario del entrenador
- ✅ Listado y detalle de clientes
- ✅ Perfil del entrenador

**Excluido de Fase 1** (Futuro - Fase 2):
- ⏳ Sistema de plantillas de entrenamientos
- ⏳ Asignación de entrenamientos
- ⏳ Sistema de pagos
- ⏳ Notificaciones push

---

### 12. Trainer Calendar Screen ⏳
**Ruta**: `/trainer/calendar`
**Bottom Bar Icon**: 📅 Calendar (posición 1)

Ver especificación completa en `docs/TRAINER_MODULE.md` - Pantalla 1

**Resumen**: Calendario mensual con todos los entrenamientos de los clientes del entrenador, con filtros por grupo/cliente.

---

### 13. Trainer Clients List Screen ⏳
**Ruta**: `/trainer/clients`
**Bottom Bar Icon**: 👥 People (posición 2)

Ver especificación completa en `docs/TRAINER_MODULE.md` - Pantalla 2

**Resumen**: Listado de clientes con búsqueda, filtros (grupo/oposición), y tarjetas con progreso.

---

### 14. Client Detail Screen ⏳
**Ruta**: `/trainer/clients/{clientId}`

Ver especificación completa en `docs/TRAINER_MODULE.md` - Pantalla 3

**Resumen**: Detalle de cliente con 3 tabs: Info Personal, Pagos (placeholder), Estadísticas.

---

### 15. Manage Groups Screen ⏳
**Ruta**: `/trainer/groups`

Ver especificación completa en `docs/TRAINER_MODULE.md` - Pantalla 4

**Resumen**: Lista de grupos del entrenador con opción de crear/editar/eliminar.

---

### 16. Group Detail Screen ⏳
**Ruta**: `/trainer/groups/{groupId}`

Ver especificación completa en `docs/TRAINER_MODULE.md` - Pantalla 5

**Resumen**: Detalle de grupo con lista de miembros, añadir/quitar miembros, código de invitación.

---

### 17. Invite Client Screen ⏳
**Ruta**: `/trainer/invite`

Ver especificación completa en `docs/TRAINER_MODULE.md` - Pantalla 6

**Resumen**: Formulario para invitar clientes por email y ver invitaciones pendientes.

---

### 18. Trainer Profile Screen ⏳
**Ruta**: `/trainer/profile`
**Bottom Bar Icon**: 👤 Profile (posición 3)

Ver especificación completa en `docs/TRAINER_MODULE.md` - Pantalla 7

**Resumen**: Perfil adaptado para entrenador con opciones: Gestionar Grupos, Invitar Cliente, Ver Oposiciones.

**Nota**: Para ver mockups completos de UI, estados, use cases y especificaciones detalladas de cada pantalla, consultar `docs/TRAINER_MODULE.md`

---

## 🧭 Navegación

### Navigation Graph (Compose Navigation)

```kotlin
sealed class Screen(val route: String) {
    // Auth
    data object Splash : Screen("splash")
    data object Login : Screen("login")
    data object Register : Screen("register")

    // Client
    data object OppositionSelection : Screen("client/opposition-selection")
    data object ClientDashboard : Screen("client/dashboard")
    data object TrainingsList : Screen("client/trainings")
    data object CreateTraining : Screen("client/training/create")
    data class TrainingDetail(val trainingId: String) : Screen("client/training/{trainingId}") {
        fun createRoute(trainingId: String) = "client/training/$trainingId"
    }
    data object RecordResult : Screen("client/result/record")
    data object Progress : Screen("client/progress")
    data object Profile : Screen("profile")

    // Trainer
    data object TrainerDashboard : Screen("trainer/dashboard")
    data object GroupsList : Screen("trainer/groups")
    data object CreateGroup : Screen("trainer/group/create")
    data class GroupDetail(val groupId: String) : Screen("trainer/group/{groupId}") {
        fun createRoute(groupId: String) = "trainer/group/$groupId"
    }
    data object ClientsList : Screen("trainer/clients")
    data object CreateTrainingForClient : Screen("trainer/training/create")
}
```

### Navegación Condicional

```kotlin
// En SplashScreen
when {
    user == null -> navigate(Screen.Login)
    user.role == UserRole.CLIENT -> {
        if (user.hasOppositionSelected()) {
            navigate(Screen.ClientDashboard)
        } else {
            navigate(Screen.OppositionSelection)
        }
    }
    user.role == UserRole.TRAINER -> navigate(Screen.TrainerDashboard)
}
```

---

## 🧩 Componentes Reutilizables

### Design System Components (Crear en `presentation/common/components/`)

1. **OppositionCard**
   - Input: OppositionType
   - Muestra: Emoji, nombre, categoría
   - Click callback

2. **TrainingCard**
   - Input: Training
   - Muestra: Título, fecha, estado, ejercicios
   - Click callback
   - Swipe actions (opcional)

3. **ExerciseCard**
   - Input: TrainingExercise, TestResult?
   - Muestra: Nombre, objetivo, resultado
   - Botones: Registrar/Ver resultado

4. **ProgressBar**
   - Input: percentage: Int
   - Barra visual animada

5. **StatusChip**
   - Input: TrainingStatus
   - Chip con color según estado

6. **EmptyState**
   - Input: message, icon, actionText, onAction
   - Pantalla vacía con ilustración

7. **ErrorState**
   - Input: error, onRetry
   - Pantalla de error con botón reintentar

8. **LoadingIndicator**
   - Spinner centrado

9. **PhysicalTestItem**
   - Input: PhysicalTest
   - Muestra: Nombre, unidad, criterio
   - Selectable

10. **ResultInputField**
    - Input: PhysicalTest, value, onChange
    - Input adaptado según unidad de medida

---

## 🎨 Estados y ViewModels

### Patrón MVI (Model-View-Intent)

Todas las pantallas seguirán este patrón:

```kotlin
// State
data class XxxState(
    val data: Type? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

// Events (User actions)
sealed interface XxxEvent {
    data object LoadData : XxxEvent
    data class OnFieldChanged(val value: String) : XxxEvent
    data object OnSaveClicked : XxxEvent
}

// ViewModel
class XxxViewModel(
    private val useCase: XxxUseCase
) : BaseViewModel<XxxState, XxxEvent>() {

    override fun createInitialState() = XxxState()

    override fun onEvent(event: XxxEvent) {
        when (event) {
            is XxxEvent.LoadData -> loadData()
            // ...
        }
    }

    private fun loadData() {
        viewModelScope.launch {
            updateState { copy(isLoading = true) }
            useCase()
                .onSuccess { data ->
                    updateState { copy(data = data, isLoading = false) }
                }
                .onError { error ->
                    updateState { copy(error = error.message, isLoading = false) }
                }
        }
    }
}
```

---

## 📅 Plan de Implementación

### Sprint 1: Auth + Navegación Base (1 semana)
**Prioridad**: 🔴 CRÍTICA

1. ✅ Actualizar LoginScreen (mantener email/password, sin OAuth)
2. ✅ Actualizar RegisterScreen (mantener email/password, sin OAuth)
3. ✅ Crear SplashScreen con verificación de sesión
4. ✅ Implementar navegación condicional según rol
5. ✅ Actualizar `Screen.kt` con todas las rutas
6. ✅ Actualizar `NavGraph.kt` con navegación completa

**Dependencias**: Ninguna (ya tenemos Auth funcional)

---

### Sprint 2: Repositorios Core (1 semana)
**Prioridad**: 🔴 CRÍTICA

**Orden de implementación**:

1. **OppositionRepository** (Más simple)
   - DTOs: OppositionTypeDto, PhysicalTestDto
   - DataSource: OppositionDataSource
   - Repository: OppositionRepositoryImpl
   - Mappers: DTO → Entity
   - Use Cases:
     - GetAllOppositionsUseCase
     - GetOppositionByIdUseCase
     - GetPhysicalTestsForOppositionUseCase
     - GetPhysicalTestByIdUseCase

2. **TrainingRepository** (Core)
   - DTOs: TrainingDto, TrainingExerciseDto
   - DataSource: TrainingDataSource
   - Repository: TrainingRepositoryImpl
   - Mappers: DTO ↔ Entity
   - Use Cases:
     - GetTrainingDetailUseCase
     - UpdateTrainingStatusUseCase
     - DeleteTrainingUseCase
     - CompleteTrainingUseCase

3. **TestResultRepository**
   - DTOs: TestResultDto
   - DataSource: TestResultDataSource
   - Repository: TestResultRepositoryImpl
   - Mappers: DTO ↔ Entity
   - Use Cases:
     - GetClientProgressForOppositionUseCase
     - GetClientProgressForTestUseCase
     - GetTestResultsInRangeUseCase

4. **UserRepository** (Perfil)
   - DTOs: UserDto
   - DataSource: UserDataSource
   - Repository: UserRepositoryImpl
   - Mappers: DTO ↔ Entity
   - Use Cases:
     - UpdateProfileUseCase
     - SelectOppositionUseCase
     - LogoutUseCase

**Actualizar Koin DI** con todos los nuevos módulos.

---

### Sprint 3: Pantallas Cliente Core (1 semana)
**Prioridad**: 🔴 CRÍTICA

1. OppositionSelectionScreen + ViewModel
2. ClientDashboardScreen + ViewModel
3. TrainingsListScreen + ViewModel
4. CreateTrainingScreen + ViewModel
5. TrainingDetailScreen + ViewModel

**Componentes reutilizables**:
- OppositionCard
- TrainingCard
- StatusChip
- EmptyState
- ErrorState
- LoadingIndicator

---

### Sprint 4: Progreso y Perfil (1 semana)
**Prioridad**: 🟠 ALTA

1. RecordResultScreen + ViewModel
2. ProgressScreen + ViewModel
3. ProfileScreen + ViewModel

**Componentes reutilizables**:
- ExerciseCard
- ProgressBar
- ResultInputField
- PhysicalTestItem

---

### Sprint 5: Flujo Entrenador (2 semanas)
**Prioridad**: 🟡 MEDIA

1. Implementar GroupRepository
2. TrainerDashboardScreen + ViewModel
3. GroupsListScreen + ViewModel
4. CreateGroupScreen + ViewModel
5. GroupDetailScreen + ViewModel
6. ClientsListScreen + ViewModel
7. CreateTrainingForClientScreen + ViewModel

---

### Sprint 6: Polish & Testing (1 semana)
**Prioridad**: 🟢 BAJA

1. Animaciones y transiciones
2. Skeleton loaders
3. Pull to refresh
4. Mejoras UX
5. Tests unitarios críticos
6. Tests de integración

---

## ✅ Checklist de Implementación

### Por cada pantalla:

- [ ] Crear archivo `XxxScreen.kt` en paquete correspondiente
- [ ] Crear `XxxState` (data class)
- [ ] Crear `XxxEvent` (sealed interface)
- [ ] Crear `XxxViewModel` extendiendo BaseViewModel
- [ ] Crear Composable `XxxScreen` (UI)
- [ ] Crear Composable `XxxContent` (UI sin estado)
- [ ] Preview de Compose para la UI
- [ ] Registrar ViewModel en Koin (presentationModule)
- [ ] Agregar ruta en `Screen.kt`
- [ ] Agregar navegación en `NavGraph.kt`
- [ ] Documentar en este archivo (marcar como ✅)

---

## 📝 Convenciones

### Nombrado de archivos
- Screen: `XxxScreen.kt`
- ViewModel: `XxxViewModel.kt`
- State: Dentro de `XxxViewModel.kt`
- Components: `XxxCard.kt`, `XxxItem.kt`, etc.

### Estructura de carpetas
```
presentation/
├── auth/
│   ├── login/
│   │   ├── LoginScreen.kt
│   │   └── LoginViewModel.kt
│   └── register/
│       ├── RegisterScreen.kt
│       └── RegisterViewModel.kt
├── client/
│   ├── dashboard/
│   ├── trainings/
│   ├── progress/
│   └── profile/
├── trainer/
│   ├── dashboard/
│   ├── groups/
│   └── clients/
├── common/
│   └── components/
│       ├── OppositionCard.kt
│       ├── TrainingCard.kt
│       └── ...
└── navigation/
    ├── Screen.kt
    └── NavGraph.kt
```

---

**Última actualización**: 2026-02-17
**Versión**: 1.2
**Estado**: ✅ Cliente completado 85% | 🔄 Entrenador en desarrollo (Fase 1 MVP)

## 📈 Resumen de Implementación (2026-02-17)

### Pantallas Cliente Completadas:
- ✅ LoginScreen
- ✅ RegisterScreen
- ✅ SelectOppositionScreen
- ✅ MainScreen (con BottomBar - Home, Calendar, Stats, Profile)
- ✅ HomeScreen
- ✅ CalendarScreen
- ✅ **TrainingsListScreen** (nuevo - 2026-02-17)
- ✅ SelectTrainingTypeScreen
- ✅ CreateFreeTrainingScreen
- ✅ CreateTestSimulationScreen
- ✅ TrainingDetailScreen
- ✅ EditTrainingScreen
- ✅ **RecordResultScreen** (nuevo - 2026-02-17)
- ✅ StatsScreen (ProgressScreen)
- ✅ ProfileScreen

### Pantallas Cliente Pendientes:
- ⏳ CreateTrainingScreen (versión unificada - pendiente)

### Mejoras Recientes:
- 🔗 Navegación completa de plantillas conectada
- 📊 Sistema de registro de resultados implementado
- 📋 Lista de entrenamientos con filtros por estado
- ✅ Navegación desde TrainingDetail a RecordResult (ciclo completo cerrado)
