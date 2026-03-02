# 🧪 Guía de Testing — Oppositrack

**Actualizado**: 2026-03-02
**Tests Totales**: ~80 tests
**Cobertura estimada**: >80% de la lógica de negocio
**Costo de Ejecución**: $0.00 (0 queries a BD)
**Tiempo de Ejecución**: ~200ms

---

## 📋 Tabla de Contenidos

1. [Visión General](#visión-general)
2. [Estrategia de Testing](#estrategia-de-testing)
3. [Estructura de Tests](#estructura-de-tests)
4. [Fake Repositories](#fake-repositories)
5. [Ejecutar Tests](#ejecutar-tests)
6. [Escribir Nuevos Tests](#escribir-nuevos-tests)
7. [IDs de Referencia](#ids-de-referencia)
8. [Buenas Prácticas](#buenas-prácticas)

---

## Visión General

Oppositrack utiliza **Fake Repositories** (implementaciones in-memory) para testing, permitiendo:

✅ **$0 costo**: No consume cuota de Supabase
✅ **0 contaminación**: No modifica la base de datos
✅ **Ultra-rápido**: ~1-2ms por test
✅ **Aislamiento completo**: Tests independientes
✅ **Datos realistas**: Pre-poblados con ejemplos representativos

---

## Estrategia de Testing

**⚠️ IMPORTANTE**: Este proyecto **NO utiliza base de datos real** para tests. Todos los tests se ejecutan exclusivamente contra **Fake Repositories** (implementaciones in-memory).

### Pirámide de Testing

```
┌─────────────────────────────────────────────────┐
│  1. DOMAIN MODEL TESTS  (DomainModelTest)       │
│  Propiedades computadas, lógica embebida en     │
│  data classes: User, Training, ClientProgress,  │
│  PhysicalTest.getPassingCriteria(), etc.        │
└─────────────────────────────────────────────────┘
┌─────────────────────────────────────────────────┐
│  2. USE CASE TESTS  (UseCaseValidationTest)     │
│  Validaciones de entrada, rutas happy/sad,      │
│  delegación correcta a repositorios fake.       │
│  TestResultInput (TimeResult, RepetitionResult) │
└─────────────────────────────────────────────────┘
┌─────────────────────────────────────────────────┐
│  3. REPOSITORY TESTS  (*FakeTest, QuickTest)    │
│  CRUD completo, filtros, gestión de estado,     │
│  flujos de integración multi-repositorio.       │
└─────────────────────────────────────────────────┘
┌─────────────────────────────────────────────────┐
│  4. UTILITY TESTS  (ResultUtilTest)             │
│  Result<T> sealed class: map, flatMap,          │
│  onSuccess, onError, resultOf { }.              │
└─────────────────────────────────────────────────┘
```

---

## Estructura de Tests

```
composeApp/src/commonTest/kotlin/
├── com/example/oppositrack/
│   └── ComposeAppCommonTest.kt              # Sanity check (1 test)
│
├── com/oppositrack/core/
│   └── ResultUtilTest.kt                    # Result<T> (~30 tests)
│
├── com/oppositrack/domain/
│   ├── DomainModelTest.kt                   # Modelos dominio (~25 tests)
│   └── UseCaseValidationTest.kt             # Use Cases (~25 tests)
│
└── com/oppositrack/data/repository/
    ├── TestResultRepositoryFakeTest.kt      # TestResult CRUD (~19 tests)
    ├── FakeRepositoriesQuickTest.kt         # Integración (~20 tests)
    └── fake/
        ├── FakeTestResultRepository.kt
        ├── FakeTrainingRepository.kt
        ├── FakeUserRepository.kt
        └── FakeGroupRepository.kt
```

### Cobertura por módulo

| Archivo de Test | Tests aprox. | Cubre |
|----------------|--------------|-------|
| `ResultUtilTest.kt` | 30 | `Result<T>`, `resultOf`, map/flatMap/onSuccess/onError |
| `DomainModelTest.kt` | 25 | User, Training, ClientProgress, ProgressStatistics, PhysicalTest, TrainerGroup, TrainingTemplate |
| `UseCaseValidationTest.kt` | 25 | CreateTraining, RecordTestResult, CreateGroup, JoinGroupByCode, CompleteTraining, DeleteTraining, TestResultInput |
| `TestResultRepositoryFakeTest.kt` | 19 | CRUD TestResult, progreso, tendencias (IMPROVING/STABLE/DECLINING), rango de fechas |
| `FakeRepositoriesQuickTest.kt` | 20 | Training (CRUD+filtros+adjuntos), User (suscripción+imágenes+entrenador), Group (join+leave+remove+addMember) |
| `ComposeAppCommonTest.kt` | 1 | Sanity check |

---

## Fake Repositories

### Ubicación
```
composeApp/src/commonTest/kotlin/com/oppositrack/data/repository/fake/
```

### FakeTestResultRepository

```kotlin
class FakeTestResultRepository : TestResultRepository {
    // Pre-poblado con 3 resultados (tendencia IMPROVING):
    //   fake-result-1: 250.5s — 30 días atrás, passed=false
    //   fake-result-2: 235.0s — 15 días atrás, passed=true, trainingId=fake-training-2
    //   fake-result-3: 220.0s —  5 días atrás, passed=true

    fun clear()   // Elimina todos los datos
    fun reset()   // Restaura datos de ejemplo
    val physicalTests: Map<String, PhysicalTest>  // Accesible para tests
}
```

### FakeTrainingRepository

```kotlin
class FakeTrainingRepository : TrainingRepository {
    // Pre-poblado con:
    //   fake-training-1: FREE, SCHEDULED, trainerId=fake-trainer-1 (+1 día)
    //   fake-training-2: TEST_SIMULATION, COMPLETED, trainerId=fake-trainer-1 (-10 días)

    fun getAllTrainings(): List<Training>
    fun getExercisesForTraining(trainingId): List<TrainingExercise>
    fun getCommentsForTraining(trainingId): List<Comment>
    fun clear() / fun reset()
}
```

**Implementa todos los métodos**: `getTrainingsForClientBasic`, `getTrainingsForClients`, `clearTrainerFromClientTrainings`, `createTraining(color)`, `updateTraining(color)`

### FakeUserRepository

```kotlin
class FakeUserRepository : UserRepository {
    // Pre-poblado con:
    //   fake-client-1: CLIENT, FREE, sin entrenador
    //   fake-client-2: CLIENT, FREE, trainerId=fake-trainer-1
    //   fake-trainer-1: TRAINER, TRAINER_PRO, subscripción válida +20 días

    fun addUser(user: User)
    fun getAllUsers(): List<User>
    fun getUploadedImage(userId): ByteArray?
    fun clear() / fun reset()
}
```

**Implementa todos los métodos**: `updateTrainer`, `getClientsByTrainerId`, `updateOpposition(gender?, age?)`, `updateProfile(weight, height, location, description, socialLinks, additionalInfo)`

### FakeGroupRepository

```kotlin
class FakeGroupRepository : GroupRepository {
    // Pre-poblado con:
    //   fake-group-1 (TEST01): max 10, 1 miembro (fake-client-1), con espacio
    //   fake-group-2 (FULL01): max 1, 1 miembro (fake-client-2), LLENO

    fun getAllGroups(): List<TrainerGroup>
    fun getAllMemberships(): List<GroupMembership>
    fun getMembershipsForGroup(groupId): List<GroupMembership>
    fun getActiveMembersCount(groupId): Int
    fun clear() / fun reset()
}
```

**Implementa todos los métodos**: `addMemberToGroup`, `updateGroup(clearOpposition, oppositionTypeId)`

---

## Ejecutar Tests

### Comando principal

```bash
# Todos los tests (unit tests de Android/JVM)
./gradlew :composeApp:testDebugUnitTest

# Con output detallado (verás los println)
./gradlew :composeApp:testDebugUnitTest --console=plain
```

### Tests específicos

```bash
# Por archivo
./gradlew :composeApp:testDebugUnitTest --tests "TestResultRepositoryFakeTest"
./gradlew :composeApp:testDebugUnitTest --tests "DomainModelTest"
./gradlew :composeApp:testDebugUnitTest --tests "ResultUtilTest"
./gradlew :composeApp:testDebugUnitTest --tests "UseCaseValidationTest"
./gradlew :composeApp:testDebugUnitTest --tests "FakeRepositoriesQuickTest"

# Por patrón
./gradlew :composeApp:testDebugUnitTest --tests "*Fake*"

# Test específico dentro de una clase
./gradlew :composeApp:testDebugUnitTest \
  --tests "FakeRepositoriesQuickTest.FakeTrainingRepository*"
```

### Output esperado

```
Testing started at...

✅ Result success creates Success instance
✅ Result map transforms Success value
✅ User isTrainer returns true for TRAINER role
✅ Training canBeEdited returns true for SCHEDULED and IN_PROGRESS
✅ Found 3 test results
✅ CRUD sequence completed successfully
✅ CreateTrainingUseCase: FREE training created successfully
✅ FakeGroupRepository: All operations work
...

BUILD SUCCESSFUL in ~5s
~80 tests completed, 0 failed
```

---

## Escribir Nuevos Tests

### 1. Test de repositorio

```kotlin
@Test
fun `createTraining stores and returns new training`() = runBlocking {
    val repo = FakeTrainingRepository()

    val result = repo.createTraining(
        clientId = "test-client",
        trainerId = null,
        groupId = null,
        trainingType = TrainingType.FREE,
        title = "Morning Run",
        description = null,
        physicalTestId = null,
        scheduledDate = Clock.System.now(),
        exercises = emptyList()
    )

    assertTrue(result.isSuccess)
    assertEquals("Morning Run", result.getOrNull()!!.title)
    assertEquals(TrainingStatus.SCHEDULED, result.getOrNull()!!.status)
}
```

### 2. Test de Use Case

```kotlin
@Test
fun `CreateTrainingUseCase rejects empty title`() = runBlocking {
    val useCase = CreateTrainingUseCase(FakeTrainingRepository())

    val result = useCase(
        CreateTrainingUseCase.Params(
            clientId = "client",
            trainerId = null,
            groupId = null,
            trainingType = TrainingType.FREE,
            title = "",
            description = null,
            physicalTestId = null,
            scheduledDate = Clock.System.now(),
            exercises = emptyList()
        )
    )

    assertTrue(result.isError)
}
```

### 3. Test de modelo de dominio

```kotlin
@Test
fun `User with active subscription can manage groups`() {
    val user = User(
        id = "t1", email = "t@t.com", name = "Trainer",
        role = UserRole.TRAINER,
        subscriptionType = SubscriptionType.TRAINER_PRO,
        subscriptionExpiresAt = Clock.System.now() + 30.days,
        createdAt = Clock.System.now(), updatedAt = Clock.System.now()
    )

    assertTrue(user.canManageGroups)
    assertTrue(user.hasActiveSubscription)
}
```

---

## IDs de Referencia

```kotlin
// Clientes
"fake-client-1"    // CLIENT, FREE, sin entrenador
"fake-client-2"    // CLIENT, FREE, trainerId=fake-trainer-1

// Entrenador
"fake-trainer-1"   // TRAINER, TRAINER_PRO

// Grupos
"fake-group-1"     // Código: TEST01, 9/10 libres
"fake-group-2"     // Código: FULL01, LLENO (1/1)

// Entrenamientos
"fake-training-1"  // FREE, SCHEDULED (+1 día)
"fake-training-2"  // TEST_SIMULATION, COMPLETED (-10 días)

// Resultados de test
"fake-result-1"    // 250.5s, passed=false (-30 días)
"fake-result-2"    // 235.0s, passed=true  (-15 días)
"fake-result-3"    // 220.0s, passed=true  (-5 días)

// Prueba física
"fake-physical-test-1"  // 1000m carrera, máx 240s
```

---

## Buenas Prácticas

### ✅ Do's

1. **Instancia nueva por test** — garantiza aislamiento total:
   ```kotlin
   @Test fun test() = runBlocking {
       val repo = FakeTrainingRepository()  // ✅ nueva instancia
   }
   ```

2. **Usar `result.getOrNull()!!`** para acceder al dato:
   ```kotlin
   val data = result.getOrNull()!!  // ✅
   ```

3. **Usar `runBlocking`** para suspend functions:
   ```kotlin
   @Test
   fun test() = runBlocking { ... }  // ✅
   ```

4. **Validar rutas happy AND sad path**:
   ```kotlin
   @Test fun `succeeds with valid data`() { ... }
   @Test fun `fails with invalid data`() { ... }
   ```

5. **Nombres descriptivos con backticks**:
   ```kotlin
   @Test
   fun `progress trend is INSUFFICIENT_DATA with fewer than 3 results`() { ... }
   ```

### ❌ Don'ts

- No compartir instancias de repositorio entre tests
- No usar implementaciones reales (Supabase) en tests unitarios
- No usar `result.data!!` directamente (no existe en `Result` sealed class)
- No olvidar `runBlocking` en suspend functions

---

## Roadmap de Testing

### ✅ Completado

- ✅ Fake Repositories (4/4) — alineados con interfaces actuales de Kotlin 2.3
- ✅ `ResultUtilTest` — cobertura completa de `Result<T>` y `resultOf`
- ✅ `DomainModelTest` — propiedades computadas de todos los modelos de dominio
- ✅ `UseCaseValidationTest` — validaciones de los Use Cases principales
- ✅ `TestResultRepositoryFakeTest` — CRUD + progreso + tendencias + rango de fechas
- ✅ `FakeRepositoriesQuickTest` — smoke tests de integración multi-repositorio
- ✅ Cobertura estimada >80% de la lógica de negocio testeable

### ⏳ Futuro (Post-MVP)

- [ ] Tests de ViewModels con `kotlinx-coroutines-test` y `turbine`
- [ ] Tests de navegación
- [ ] Tests de UI con Compose Testing
- [ ] Screenshot tests (Paparazzi/Roborazzi)
- [ ] Tests de integración contra Supabase Local (Docker)

---

## Recursos

- **kotlin.test**: https://kotlinlang.org/api/latest/kotlin.test/
- **Coroutines Testing**: https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-test/
- **Compose Testing**: https://developer.android.com/jetpack/compose/testing

---

**Última actualización**: 2026-03-02
**Versión**: 3.0
**Mantenido por**: Claude Code Agent
