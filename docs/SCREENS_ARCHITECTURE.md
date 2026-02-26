# 📱 Arquitectura de Pantallas — Oppositrack

**Actualizado**: 2026-02-25
**Estado**: MVP completo. Todas las pantallas implementadas y funcionales.

---

## Resumen de Pantallas

| Área | Pantallas | Estado |
|------|-----------|--------|
| Auth | Login, Register, SelectOpposition | ✅ |
| Cliente | Home, Calendar, MonthlyCalendar, TrainingDetail, CreateTraining, CreateTestSimulation, RecordResult, Stats, ResultHistory, TrainingHistory, Profile | ✅ |
| Entrenador | Home, Calendar, TrainerMonthlyCalendar, Clients, ClientDetail, TrainingHistory, ResultHistory, Templates, TemplateDetail, CreateTrainerTraining, CreateTestSimulation, CreateGroupTestSimulation | ✅ |
| Compartidas | CreateNote, NoteDetail, TrainingDetail | ✅ |

---

## 🔐 Autenticación

### LoginScreen
- Email + password con toggle visibilidad
- Feedback de error inline
- Navega a `Main` si hay sesión

### RegisterScreen
- Email, nombre, contraseña, rol (cliente/entrenador)
- Género (para criterios de pruebas físicas)
- Valida antes de enviar

### SelectOppositionScreen
- Lista con búsqueda de las 10 oposiciones disponibles
- Solo para clientes sin oposición configurada
- Obligatoria al primer login

---

## 📱 Estructura Principal

### MainScreen (BottomNav)

```
Cliente:
  🏠 Inicio → HomeScreen(isClient=true)
  📅 Calendario → CalendarScreen
  📊 Estadísticas → StatsScreen
  👤 Perfil → ProfileScreen

Entrenador:
  📅 Calendario → CalendarScreenTrainer
  👥 Clientes → ClientsScreen
  📋 Plantillas → TemplatesScreen
  📊 Estadísticas → StatsScreen (trainer mode)
  👤 Perfil → ProfileScreen
```

---

## 👤 Módulo Cliente

### HomeScreen
**ViewModel**: `HomeViewModel`

**Estado**:
- `entrenamientoHoy: Training?` — entrenamiento del día (excluye NOTEs)
- `entrenamientoHoyTestName/TestUnit` — para TEST_SIMULATION, cargado de `OppositionRepository`
- `racha: List<DayStreak>` — 7 días de racha
- `trainingTypeCounts`, `testTypeCounts` — estadísticas del período

**Funcionalidad**:
- Tarjeta hero con el entrenamiento del día
- Botón "Finalizar": si es `TEST_SIMULATION` → navega a `RecordResult`; si no → completa directamente
- Widget de racha semanal (7 días)
- Estadísticas de tipos de entrenamiento (filtro: semanal/mensual/anual)

### CalendarScreen (cliente)
**ViewModel**: `CalendarViewModel`

- Vista semanal (Lun-Dom)
- Punto de color por tipo de entrenamiento
- Botón del mes → navega a `MonthlyCalendarScreen`
- Opciones al pulsar un día: crear entrenamiento libre, simulación, nota

### MonthlyCalendarScreen
**ViewModel**: `MonthlyCalendarViewModel`

- Grid mensual con días con entrenamientos marcados
- Navegar mes anterior/siguiente con caché 5 min
- Al seleccionar día → vuelve al calendario semanal en esa fecha

### TrainingDetailScreen
**ViewModel**: `TrainingDetailViewModel`

- Header con tipo y estado (colored badge)
- Lista de ejercicios con series/reps/peso
- Sección de comentarios con avatar
- Upload de adjuntos (imagen, PDF, video)
- Botón "Completar" (solo si SCHEDULED)
- Botón "Editar" (para entrenador)

### CreateTrainingScreen
**ViewModel**: `CreateTrainingViewModel`

- Tipo: FREE o TRAINER_ASSIGNED
- Título, descripción, fecha, hora
- Añadir ejercicios dinámicamente
- Selección de plantilla opcional

### CreateTestSimulationScreen
**ViewModel**: `CreateTestSimulationViewModel`

- Selector de prueba física (dropdown)
- Título y descripción auto-rellenados
- Fecha y hora con pickers Material 3
- Para entrenadores: selecciona cliente y carga su oposición
- Cuando grupo no tiene oposición: muestra banner de aviso en lugar de pantalla de error
- Botón desactivado si no hay oposición configurada

### RecordResultScreen
**ViewModel**: `RecordResultViewModel`

- Input numérico para el resultado
- Muestra criterio de aprobado/suspenso (M/F)
- Feedback inmediato: ✅ Aprobado / ❌ Suspenso
- Notas opcionales
- Guarda `TestResult` vinculado al `trainingId`

### StatsScreen
**ViewModel**: `StatsViewModel`

- Filtros: Semana / Mes / Año
- Para cada prueba seleccionada:
  - Gráfica de evolución (regresión lineal)
  - N intentos aprobados + N suspendidos
  - Texto: "Se muestran estadísticas sobre las simulaciones de pruebas físicas"
- Botón "Ver historial completo" → `ResultHistoryScreen`
- Modo entrenador: recibe `clientId` como parámetro

### ResultHistoryScreen
**ViewModel**: `ResultHistoryViewModel`

- Filter chips por prueba (nombres reales, no "Prueba 1")
- Paginación de 20 resultados
- Filtro de período (última semana, mes, año, todo)
- Lista con fecha, valor, ✅/❌

### TrainingHistoryScreen
**ViewModel**: `TrainingHistoryViewModel`

- Búsqueda por título
- Filter chips: Todos, Libre, Simulación, Asignado
- Filter chips por grupo
- Infinite scroll (10 por página)
- Caché 5 min

### CreateNoteScreen
**ViewModel**: `CreateNoteViewModel`

- Campo de texto (3-6 líneas)
- 8 colores predefinidos
- Overlay de carga durante guardado
- Cuando el usuario es TRAINER: guarda con `trainer_id` para aparecer en calendario del entrenador

### ProfileScreen
**ViewModel**: `ProfileViewModel`

- Avatar con upload desde cámara/galería
- Nombre, email, teléfono, género
- Oposición seleccionada (con botón para cambiar)
- Cerrar sesión

---

## 🏋️ Módulo Entrenador

### CalendarScreenTrainer
**ViewModel**: `TrainerCalendarViewModel`

- Vista semanal con todos los entrenamientos
- Incluye: entrenamientos asignados por el entrenador + entrenamientos propios de clientes (FREE, TEST_SIMULATION)
- Botón del mes → `TrainerMonthlyCalendarScreen`
- Opciones al pulsar día: crear entrenamiento (libre/simulación/nota), crear para cliente específico

### TrainerMonthlyCalendarScreen
**ViewModel**: `TrainerMonthlyCalendarViewModel`

- Igual que MonthlyCalendarScreen pero carga:
  - Entrenamientos del entrenador (`trainer_id = userId`)
  - Entrenamientos de sus clientes (`client_id IN (clientIds)`)
- Caché 5 min independiente

### ClientsScreen
**ViewModel**: `ClientsViewModel`

- Lista de todos los clientes del entrenador
- Búsqueda por nombre
- Filtro por grupo
- Tarjeta por cliente: nombre, oposición, último entrenamiento

### ClientDetailScreen
**ViewModel**: `ClientDetailViewModel`

3 tabs:
1. **Info**: datos personales, grupos, oposición, próximos entrenamientos, últimos 5 entrenamientos
   - "No hay entrenamientos recientes" solo aparece si NO hay ni próximos ni recientes
   - Botón "Ver historial completo" si hay más de 5 recientes
2. **Pagos**: placeholder (próximamente)
3. **Estadísticas**: reutiliza `StatsContent` + `StatsViewModel` con `clientId` como parámetro

### TemplatesScreen / TemplateDetailScreen
**ViewModel**: `TemplatesViewModel` / `TemplateDetailViewModel`

- Lista de plantillas con nombre y tipo
- Detalle: ejercicios, descripción
- Usar plantilla → crear entrenamiento con ejercicios pre-rellenados

### CreateTrainerTrainingScreen
**ViewModel**: `CreateTrainerTrainingViewModel`

- Selección de cliente o grupo
- Tipo: TRAINER_ASSIGNED o TEST_SIMULATION
- Fecha y hora
- Ejercicios (si es TRAINER_ASSIGNED)

### CreateGroupTestSimulationScreen
**ViewModel**: `CreateGroupTestSimulationViewModel`

- Carga la oposición del grupo
- Si el grupo no tiene oposición: muestra banner de aviso, botón desactivado
- Selector de prueba física
- Fecha y hora
- Overlay de carga durante guardado

---

## 🔗 Flujo de Navegación

```
Login
  ↓
SelectOpposition (si cliente sin oposición)
  ↓
Main (BottomNav)
  ├── [Cliente] Home
  │     └── Entrenamiento del día → TrainingDetail
  │           └── (TEST_SIMULATION) Finalizar → RecordResult
  ├── [Cliente] Calendar
  │     ├── Pulsar día → opciones de creación
  │     └── Pulsar mes → MonthlyCalendar → seleccionar día
  ├── [Cliente] Stats
  │     └── Ver historial → ResultHistory
  ├── [Entrenador] Calendar
  │     ├── Pulsar día → opciones (crear, asignar a cliente/grupo)
  │     └── Pulsar mes → TrainerMonthlyCalendar
  ├── [Entrenador] Clients
  │     └── Cliente → ClientDetail
  │           ├── Tab Info → TrainingHistory
  │           └── Tab Stats → ResultHistory
  └── Templates
        └── Usar plantilla → CreateTrainerTraining
```

---

## 🎨 Componentes Compartidos

| Componente | Uso |
|-----------|-----|
| `TrainingHeroCard` | Home: tarjeta grande del entrenamiento del día |
| `TrainingCard` | Listas de entrenamientos |
| `ModernCard` | Contenedor estilizado con elevación y padding |
| `StreakWidget` | Racha semanal (7 círculos) |
| `CreateTestSimulationContent` | Formulario compartido para simulaciones (cliente/entrenador/grupo) |
| `StatsContent` | Gráficas y stats (cliente y entrenador) |
| `MonthlyCalendarScreen` | Acepta `BaseViewModel` opcional para soportar variante entrenador |

---

**Mantenido por**: Claude Code Agent
**Última revisión**: 2026-02-25
