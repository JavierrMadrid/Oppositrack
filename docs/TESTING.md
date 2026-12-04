# Testing

Oppositrack usa **fakes in-memory**. Los tests no tocan Supabase, no consumen red y no dependen de credenciales externas. Eso los hace rápidos y reproducibles, pero no validan SQL real ni RLS.

Estado actual: **1101 tests, 0 fallos** en `:composeApp:testAndroidHostTest`.

## Estrategia

| Nivel | Herramienta | Qué cubre |
|---|---|---|
| Utilidades | `kotlin.test` | `Result<T>`, modelos, reglas de negocio puras. |
| Casos de uso | Fakes de repositorio | Validaciones y flujos de dominio. |
| Repositorios fake | Fakes in-memory | Contratos de repositorio y flujos completos. |
| ViewModels | `runTest` + fakes | Estados, eventos, errores, filtros y paginación con dispatchers de test. |
| UI | Pendiente | No hay Compose UI tests ni screenshots; la accesibilidad visual se valida en AVD. |

No hay tests de integración contra Postgres, Supabase local ni un proyecto de test. Las migraciones y RLS se validan manualmente.

## Dónde están

```
composeApp/src/commonTest/kotlin/com/oppositrack/
├── core/ResultUtilTest.kt
├── data/repository/
│   ├── ChatRepositoryFakeTest.kt
│   ├── TestResultRepositoryFakeTest.kt
│   ├── TestGoalRepositoryFakeTest.kt
│   ├── FakeRepositoriesQuickTest.kt
│   └── fake/
│       ├── FakeChatRepository.kt
│       ├── FakeGroupRepository.kt
│       ├── FakeOppositionRepository.kt
│       ├── FakeTestGoalRepository.kt
│       ├── FakeTestResultRepository.kt
│       ├── FakeTrainingRepository.kt
│       └── FakeUserRepository.kt
├── domain/
│   ├── ChatUseCaseTest.kt
│   ├── DomainModelTest.kt
│   ├── DuplicateTrainingUseCaseTest.kt
│   ├── FullSimulationUseCaseTest.kt
│   ├── GoalAndExamDateUseCaseTest.kt
│   ├── OppositionCallUseCaseTest.kt
│   ├── TrainingFeedbackUseCaseTest.kt
│   ├── TrainingSessionUseCaseTest.kt
│   └── UseCaseValidationTest.kt
└── presentation/
    ├── achievements/AchievementRulesTest.kt
    ├── calls/CallsFormattingTest.kt
    ├── chat/ChatFormattingTest.kt
    ├── home/HomeExamCountdownTest.kt
    ├── result/RecordResultMetricsTest.kt
    ├── stats/StatsMetricsTest.kt
    ├── trainer/clients/TrainerAlertRulesTest.kt
    ├── training/detail/TrainingDetailFormatTest.kt
    ├── training/full_simulation/FullSimulationFormatTest.kt
    └── util/{CsvExportTest, ShareTextTest}.kt
```

## Comandos

```bash
# Suite JVM/Android (la que se usa en desarrollo)
./gradlew :composeApp:testAndroidHostTest

# Suite completa de targets
./gradlew :composeApp:allTests

# Un test concreto
./gradlew :composeApp:testAndroidHostTest --tests "*TestResultRepositoryFakeTest*"

# Un método concreto
./gradlew :composeApp:testAndroidHostTest --tests "*FakeRepositoriesQuickTest.FakeTrainingRepository*"
```

El informe HTML queda en `composeApp/build/reports/tests/testAndroidHostTest/index.html` y los XML en `composeApp/build/test-results/testAndroidHostTest/`.

## Fakes disponibles

### `FakeTestResultRepository`

- Prueba `fake-physical-test-1` (1000 m, tiempo).
- Tres resultados con tendencia `IMPROVING`.
- Cálculo de estadísticas y tendencia alineado con la implementación real (regresión lineal y `lowerIsBetter`).
- `clear()` y `reset()` para aislar tests.

### `FakeTrainingRepository`

- Entrenamientos programados y completados.
- Ejercicios, comentarios y adjuntos.
- Soporta operaciones por cliente, por entrenador y por lista de clientes.

### `FakeUserRepository`

- Clientes y entrenadores.
- Suscripciones, oposición, género, edad, fecha de examen y vínculo con entrenador.
- Subida de imágenes simulada en memoria.

### `FakeTestGoalRepository`

- Objetivos personales en memoria, con la misma unicidad por cliente/prueba que la tabla.
- `get`, `set` (crea o actualiza) y `delete` por cliente y prueba.
- `clear()` para aislar tests.

### `FakeGroupRepository`

- Grupos con y sin espacio.
- Membresías, límite de miembros, unirse/salir/eliminar.
- Códigos de invitación de prueba.

### `FakeOppositionRepository`

- Oposición `fake-opposition-1` con tres pruebas físicas (tiempo, repeticiones y centímetros).
- `addPhysicalTest(...)` / `clear()` / `reset()` para montar escenarios de simulacro completo.

### `FakeChatRepository`

- Mensajes directos por par `(trainerId, clientId)`, orden cronológico y `limit`.
- Marcado de leídos solo sobre los mensajes del otro participante.
- Conteo de no leídos como entrenador y como cliente.
- `getAll()` y `clear()` para aislar tests.

## Escribir un test

```kotlin
@Test
fun `should create a free training`() = runBlocking {
    val repository = FakeTrainingRepository()

    val result = repository.createTraining(
        clientId = "fake-client-1",
        trainerId = null,
        groupId = null,
        title = "Cardio suave",
        description = "30 minutos",
        scheduledDate = Clock.System.now(),
        trainingType = TrainingType.FREE,
        physicalTestId = null,
        exercises = emptyList()
    )

    assertTrue(result.isSuccess)
    assertEquals("Cardio suave", result.getOrNull()!!.title)
}
```

Reglas:

- Una instancia de fake por test (o `reset()`).
- Usa `runBlocking` o `runTest` para `suspend`.
- Nombres descriptivos en backticks.
- Prueba success y error.
- No uses `TrainingRepositoryImp` ni `SupabaseClientProvider` en tests unitarios.

## Añadir tests de ViewModel

No hay infraestructura todavía. Si los añades:

- Usa `kotlinx-coroutines-test` y `StandardTestDispatcher`.
- Inyecta fakes en el constructor del ViewModel.
- Prueba el `StateFlow` y los eventos, no la UI.
- Evita `Dispatchers.Main` real; sustitúyelo con `Dispatchers.setMain`.

## Limitaciones

- Los fakes no validan consultas Postgrest, nombres de columnas ni RLS.
- No hay tests de migraciones SQL.
- No hay tests de UI, accesibilidad ni navegación.
- El test de iOS requiere macOS para ejecutarse; en Linux solo se compila.
- `ComposeAppCommonTest` es un test de humo mínimo.
