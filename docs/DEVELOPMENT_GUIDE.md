# 🚀 Guía de Desarrollo — Oppositrack

**Actualizado**: 2026-02-25
**Estado Actual**: MVP completo ✅ | Post-MVP en curso 🔄

---

## Estado del Proyecto

### ✅ Backend (100% completado)
- 12 tablas en Supabase con Row Level Security
- 6 Repositories implementados con batch loading anti-N+1
- Use Cases para todas las operaciones de negocio
- Flujo reactivo con `SharedFlow` para actualizaciones en tiempo real
- Cache estratégico (1 min Training, 2 min User, 10 min Opposition)

### ✅ Módulo Cliente (100% completado)
- Pantalla de inicio con entrenamiento del día, racha y estadísticas
- Calendario semanal + mensual
- Simulaciones de prueba + RecordResult
- Estadísticas con gráficas y regresión lineal
- Historial de entrenamientos y resultados paginados
- Perfil con avatar

### ✅ Módulo Entrenador (100% completado)
- Calendario con entrenamientos propios + de clientes (incluye auto-asignados)
- Calendario mensual del entrenador
- Lista y detalle de clientes con stats
- Creación de entrenamientos, simulaciones de prueba, notas
- Simulaciones para grupos (con validación inline de oposición)
- Gestión de plantillas

---

## Workflow de Desarrollo

### Ramas
- `main` — producción (no modificar directamente)
- `claude/post-mvp-roadmap-lAj0y` — rama de desarrollo actual

### Comandos Útiles

```bash
# Compilar Android
./gradlew :composeApp:compileKotlinAndroid --no-configuration-cache

# Ensamblar debug APK
./gradlew :composeApp:assembleDebug

# Limpiar build
./gradlew clean
```

### Estructura del Proyecto

```
composeApp/src/commonMain/kotlin/com/oppositrack/
├── core/
│   ├── data/               # SupabaseClientProvider
│   ├── presentation/       # BaseViewModel, UiState, UiEvent
│   └── util/               # Result<T>, extensions
├── data/
│   └── repository/         # TrainingRepositoryImp, UserRepositoryImp, etc.
├── di/
│   └── AppModule.kt        # Koin DI: repos, use cases, ViewModels
├── domain/
│   ├── model/              # Training, User, PhysicalTest, etc.
│   ├── repository/         # Interfaces de repositorios
│   └── usecase/            # Use Cases por feature
└── presentation/
    ├── auth/               # Login, Register
    ├── calendar/           # CalendarScreen, MonthlyCalendarScreen
    ├── components/         # TrainingCard, ModernCard, TrainingHeroCard, etc.
    ├── history/            # TrainingHistoryScreen, ResultHistoryScreen
    ├── home/               # HomeScreen, HomeViewModel
    ├── main/               # MainScreen, MainViewModel (BottomNav)
    ├── navigation/         # NavGraph.kt, Screen.kt
    ├── note/               # CreateNoteScreen, NoteDetailScreen
    ├── profile/            # ProfileScreen
    ├── stats/              # StatsScreen, StatsViewModel
    ├── theme/              # Colors, Typography, Shapes
    ├── trainer/            # Módulo entrenador
    │   ├── calendar/       # TrainerCalendarViewModel, TrainerMonthlyCalendarViewModel
    │   ├── clientdetail/   # ClientDetailScreen
    │   ├── clients/        # ClientsScreen
    │   └── templates/      # TemplatesScreen, TemplateDetailScreen
    └── training/           # create_test/, CreateTrainingScreen, etc.
```

---

## Guía para Añadir Nuevas Pantallas

### 1. Definir la ruta en Screen.kt
```kotlin
@Serializable
data class MyNewScreen(val param: String) : Screen
```

### 2. Crear State, Event y ViewModel
```kotlin
data class MyState(val isLoading: Boolean = true) : UiState
sealed class MyEvent : UiEvent { data object Refresh : MyEvent() }

class MyViewModel(private val repo: MyRepository) : BaseViewModel<MyState, MyEvent>() {
    override fun initialState() = MyState()
    override fun onEvent(event: MyEvent) { when (event) { MyEvent.Refresh -> load() } }
}
```

### 3. Registrar en AppModule.kt
```kotlin
// Sin parámetros:
viewModelOf(::MyViewModel)

// Con parámetros:
factory { (param: String) -> MyViewModel(param, get(), get()) }
```

### 4. Crear la Composable Screen
```kotlin
@Composable
fun MyNewScreen(param: String, onNavigateBack: () -> Unit) {
    val viewModel = koinViewModel<MyViewModel> { parametersOf(param) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // ...
}
```

### 5. Añadir ruta en NavGraph.kt
```kotlin
composable<Screen.MyNewScreen> { backStackEntry ->
    val args = backStackEntry.toRoute<Screen.MyNewScreen>()
    MyNewScreen(param = args.param, onNavigateBack = { navController.popBackStack() })
}
```

---

## Patrones Clave

### Batch Loading (Anti N+1)
Usar `isIn()` para queries masivas en lugar de loops:
```kotlin
postgrest.from("training_exercises").select {
    filter { isIn("training_id", trainingIds) }
}
```

### Flujo reactivo en ViewModel
```kotlin
launch {
    trainingRepository.observeTrainings(userId).collectLatest { result ->
        result.handleResult(
            onSuccess = { trainings -> updateState { copy(trainings = trainings) } },
            onError = { _, _ -> }
        )
    }
}
```

### Carga paralela
```kotlin
coroutineScope {
    val aDeferred = async { repositoryA.getData() }
    val bDeferred = async { repositoryB.getData() }
    val a = aDeferred.await()
    val b = bDeferred.await()
}
```

### Pantalla de carga durante guardado
```kotlin
// En la pantalla, encima del contenido:
if (state.isSaving) {
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)),
        contentAlignment = Alignment.Center
    ) { CircularProgressIndicator() }
}
```

---

## Troubleshooting

### Error: "File has not been read yet"
El tool `Edit` requiere que el archivo haya sido leído con `Read` en la misma sesión antes de editarlo.

### Build falla por AGP no encontrado
El Android Gradle Plugin puede fallar al resolverse en entornos sin acceso completo a internet (proxy). Usar `--offline` si el plugin está en caché local:
```bash
./gradlew assembleDebug --offline
```

### Nota del entrenador no aparece en calendario
Las notas creadas por un entrenador deben tener `trainer_id = userId` además de `client_id = userId`. El `CreateNoteViewModel` ya lo gestiona verificando el rol del usuario.

### Simulación de grupo — pantalla de error
Si aparece la pantalla de error en lugar del aviso inline, verificar que `CreateGroupTestSimulationViewModel.loadData()` establece `oppositionMissing = true` (no `error`) cuando el grupo no tiene oposición.

---

## Convenciones

- **Packages**: `com.oppositrack.*`
- **ViewModels**: `[Pantalla]ViewModel` con `BaseViewModel<State, Event>`
- **State**: `data class [Pantalla]State(...) : UiState`
- **Events**: `sealed class [Pantalla]Event : UiEvent`
- **Repositorios**: Interface en `domain/repository/`, implementación en `data/repository/`
- **DI**: Repositorios como `single`, ViewModels como `viewModelOf` o `factory`
- **Textos en español**: Toda la UI en español (es-ES)

---

**Mantenido por**: Claude Code Agent
**Última revisión**: 2026-02-25
