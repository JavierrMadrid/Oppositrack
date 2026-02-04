# 🧪 Guía de Testing - Oppositrack

**Actualizado**: 2026-02-04
**Tests Totales**: 29
**Costo de Ejecución**: $0.00 (0 queries a BD)
**Tiempo de Ejecución**: ~80ms

---

## 📋 Tabla de Contenidos

1. [Visión General](#visión-general)
2. [Estrategia de Testing](#estrategia-de-testing)
3. [Fake Repositories](#fake-repositories)
4. [Ejecutar Tests](#ejecutar-tests)
5. [Escribir Nuevos Tests](#escribir-nuevos-tests)
6. [Test Data Setup](#test-data-setup)

---

## Visión General

Oppositrack utiliza **Fake Repositories** (implementaciones in-memory) para testing, permitiendo:

✅ **0 costo**: No consume cuota de Supabase
✅ **0 contaminación**: No ensucia la base de datos
✅ **Ultra-rápido**: ~1ms por test
✅ **Aislamiento completo**: Tests independientes
✅ **Datos realistas**: Pre-poblados con ejemplos reales

---

## Estrategia de Testing

**⚠️ IMPORTANTE**: Este proyecto **NO utiliza base de datos real** para tests. Todos los tests se ejecutan exclusivamente contra **Fake Repositories** (implementaciones in-memory). No hay scripts SQL de datos de test ni proyectos de Supabase dedicados a testing.

### Comparación de Estrategias

| Estrategia | Pros | Contras | Estado en Oppositrack |
|-----------|------|---------|----------------------|
| **Fake Repositories** ⭐ | 0 costo, ultra-rápido, aislado | No valida queries SQL reales | ✅ **Implementado y usado** |
| **Supabase Local** (Docker) | Entorno realista, queries reales | Setup complejo, más lento | ❌ No implementado |
| **Supabase Cloud** (Test Project) | Entorno real | Consume cuota, requiere cleanup | ❌ No implementado |

### Nuestra Elección: Fake Repositories

```
┌─────────────────────────────────────────────────┐
│         FAKE REPOSITORIES (In-Memory)           │
│  ✓ Implementaciones que simulan la BD          │
│  ✓ Datos pre-poblados en memoria               │
│  ✓ Reset automático entre tests                │
│  ✓ Métodos helper para testing                 │
└─────────────────────────────────────────────────┘
```

---

## Fake Repositories

### Ubicación
```
composeApp/src/commonTest/kotlin/com/oppositrack/data/repository/fake/
```

### Repositories Disponibles (4)

#### 1. FakeTestResultRepository
```kotlin
class FakeTestResultRepository : TestResultRepository {
    private val testResults = mutableListOf<TestResult>()
    private val physicalTests = mutableMapOf<String, PhysicalTest>()

    // Pre-poblado con 3 resultados mostrando tendencia IMPROVING
    init {
        setupSampleData()
    }

    // Métodos helper para testing
    fun clear()  // Limpiar todos los datos
    fun reset()  // Restaurar datos de ejemplo
}
```

**Tests**: 17
**Cobertura**:
- Registro de resultados
- Cálculo de progreso
- Tendencias (IMPROVING, STABLE, DECLINING)
- Estadísticas
- Validaciones

#### 2. FakeTrainingRepository
```kotlin
class FakeTrainingRepository : TrainingRepository {
    private val trainings = mutableListOf<Training>()
    private val exercises = mutableListOf<TrainingExercise>()
    private val comments = mutableListOf<Comment>()
    private val attachments = mutableListOf<Attachment>()

    // Pre-poblado con 2 entrenamientos (1 scheduled, 1 completed)
}
```

**Tests**: 2 (integración)
**Cobertura**:
- CRUD entrenamientos
- Ejercicios
- Comentarios
- Adjuntos (simula storage con fake:// URLs)

#### 3. FakeUserRepository
```kotlin
class FakeUserRepository : UserRepository {
    private val users = mutableMapOf<String, User>()
    private val uploadedImages = mutableMapOf<String, ByteArray>()

    // Pre-poblado con 3 usuarios (2 clientes, 1 entrenador)

    fun getUploadedImage(userId: String): ByteArray?  // Helper para tests
}
```

**Tests**: 3 (integración)
**Cobertura**:
- CRUD usuarios
- Gestión de suscripciones
- Upload de imágenes de perfil
- Búsqueda de usuarios

#### 4. FakeGroupRepository
```kotlin
class FakeGroupRepository : GroupRepository {
    private val groups = mutableListOf<TrainerGroup>()
    private val memberships = mutableListOf<GroupMembership>()

    // Pre-poblado con 2 grupos (1 con espacio, 1 lleno)

    fun getActiveMembersCount(groupId: String): Int  // Helper
}
```

**Tests**: 5 (integración)
**Cobertura**:
- CRUD grupos
- Unirse a grupo con código
- Validación de duplicados
- Límite de miembros
- Leave/remove members

### Tests de Integración

**FakeRepositoriesQuickTest.kt** - 12 smoke tests que validan:
- Operaciones básicas de cada repository
- Interacción entre repositories
- Flujos completos end-to-end

---

## Ejecutar Tests

### Comando Básico
```bash
# Ejecutar todos los tests
./gradlew test

# Output esperado:
# BUILD SUCCESSFUL in 2s
# 29 tests completed, 0 failed
```

### Tests Específicos
```bash
# Solo Fake Repositories
./gradlew test --tests "*Fake*"

# Solo TestResult repository
./gradlew test --tests "TestResultRepositoryFakeTest"

# Solo tests de integración
./gradlew test --tests "FakeRepositoriesQuickTest"

# Test específico
./gradlew test --tests "FakeRepositoriesQuickTest.FakeTrainingRepository*"
```

### Con Output Detallado
```bash
./gradlew test --console=plain

# Verás output como:
# ✅ FakeTrainingRepository: All operations work
# ✅ FakeUserRepository: Subscription management works
# ✅ FakeGroupRepository: Max members limit works
```

### Performance Benchmarks

```
┌──────────────────────────────────┬─────────┐
│ Test Suite                       │ Tiempo  │
├──────────────────────────────────┼─────────┤
│ TestResultRepositoryFakeTest (17)│ ~50ms   │
│ FakeRepositoriesQuickTest (12)   │ ~30ms   │
│ TOTAL (29 tests)                 │ ~80ms   │
└──────────────────────────────────┴─────────┘
```

---

## Escribir Nuevos Tests

### 1. Test Básico de Repository

```kotlin
@Test
fun `should create training successfully`() = runBlocking {
    // Given
    val repository = FakeTrainingRepository()

    // When
    val result = repository.createTraining(
        clientId = "test-client",
        trainerId = "test-trainer",
        groupId = null,
        title = "Morning Run",
        description = "5km run",
        scheduledDate = Clock.System.now(),
        exercises = listOf(...)
    )

    // Then
    assertTrue(result.isSuccess)
    val training = result.getOrNull()!!
    assertEquals("Morning Run", training.title)
    assertEquals(1, training.exercises.size)

    println("✅ Test passed: Training created")
}
```

### 2. Test con Validaciones

```kotlin
@Test
fun `should reject empty training title`() = runBlocking {
    // Given
    val repository = FakeTrainingRepository()

    // When
    val result = repository.createTraining(
        title = "",  // ❌ Vacío
        ...
    )

    // Then
    assertTrue(result.isError)
    val error = result as Result.Error
    assertTrue(error.message?.contains("título") == true)

    println("✅ Test passed: Validation works")
}
```

### 3. Test de Flujo Completo

```kotlin
@Test
fun `should complete full training workflow`() = runBlocking {
    // Given
    val trainingRepo = FakeTrainingRepository()
    val resultRepo = FakeTestResultRepository()

    // When - Create training
    val training = trainingRepo.createTraining(...).getOrNull()!!

    // When - Record results for exercises
    training.exercises.forEach { exercise ->
        resultRepo.recordTestResult(
            clientId = training.clientId,
            physicalTestId = exercise.physicalTestId,
            trainingId = training.id,
            value = exercise.targetValue!! - 10.0,  // Better than target
            notes = "Great performance"
        )
    }

    // When - Complete training
    val completed = trainingRepo.completeTraining(training.id).getOrNull()!!

    // Then
    assertEquals(TrainingStatus.COMPLETED, completed.status)
    assertNotNull(completed.completedAt)

    // Then - Check progress improved
    val progress = resultRepo.getClientProgressForTest(
        clientId = training.clientId,
        physicalTestId = training.exercises[0].physicalTestId
    ).getOrNull()!!

    assertEquals(ProgressTrend.IMPROVING, progress.trend)

    println("✅ Test passed: Full workflow works")
}
```

### 4. Test de Aislamiento

```kotlin
@Test
fun `should isolate test data between tests`() = runBlocking {
    // Given
    val repository1 = FakeTrainingRepository()
    val repository2 = FakeTrainingRepository()

    // When - Modify repo1
    repository1.createTraining(...)

    // Then - repo2 is not affected
    val trainings1 = repository1.getTrainingsForClient("client").getOrNull()!!
    val trainings2 = repository2.getTrainingsForClient("client").getOrNull()!!

    assertEquals(3, trainings1.size)  // 2 pre-populated + 1 new
    assertEquals(2, trainings2.size)  // Solo pre-populated

    println("✅ Test passed: Isolation works")
}
```

### 5. Test con Reset

```kotlin
@Test
fun `should reset to initial state`() = runBlocking {
    // Given
    val repository = FakeTrainingRepository()

    // When - Modify data
    repository.createTraining(...)
    repository.createTraining(...)

    // When - Reset
    repository.reset()

    // Then - Back to initial state
    val trainings = repository.getTrainingsForClient("fake-client-1").getOrNull()!!
    assertEquals(2, trainings.size)  // Solo datos pre-poblados

    println("✅ Test passed: Reset works")
}
```

---

## Test Data Setup

### Datos Pre-poblados

Cada Fake Repository viene con datos realistas:

#### FakeTestResultRepository
```kotlin
// Pre-poblado con:
- 1 PhysicalTest: "1000m Running" (fake-physical-test-1)
- 3 TestResults para fake-client-1:
  * Resultado 1 (30 días atrás): 250.5s (no pasó)
  * Resultado 2 (15 días atrás): 235.0s (pasó)
  * Resultado 3 (5 días atrás): 220.0s (pasó)
- Tendencia: IMPROVING ✅
```

#### FakeTrainingRepository
```kotlin
// Pre-poblado con:
- Training 1 (fake-training-1): Scheduled, +1 día
  * 1 ejercicio
  * 1 comentario
- Training 2 (fake-training-2): Completed, -10 días
  * 1 ejercicio
```

#### FakeUserRepository
```kotlin
// Pre-poblado con:
- User 1 (fake-client-1): Cliente con suscripción FREE
- User 2 (fake-client-2): Otro cliente FREE
- User 3 (fake-trainer-1): Entrenador con TRAINER_PRO
```

#### FakeGroupRepository
```kotlin
// Pre-poblado con:
- Group 1 (fake-group-1): "Police Training Group"
  * Código: TEST01
  * Max members: 10
  * 1 miembro: fake-client-1
- Group 2 (fake-group-2): "Full Group" (ya lleno)
  * Código: FULL01
  * Max members: 1
  * 1 miembro: fake-client-2
```

### IDs de Referencia

Para escribir tests consistentes, usa estos IDs pre-poblados:

```kotlin
// Clients
const val FAKE_CLIENT_1 = "fake-client-1"
const val FAKE_CLIENT_2 = "fake-client-2"

// Trainer
const val FAKE_TRAINER_1 = "fake-trainer-1"

// Groups
const val FAKE_GROUP_1 = "fake-group-1"  // Code: TEST01
const val FAKE_GROUP_2 = "fake-group-2"  // Code: FULL01 (lleno)

// Trainings
const val FAKE_TRAINING_1 = "fake-training-1"  // Scheduled
const val FAKE_TRAINING_2 = "fake-training-2"  // Completed

// Physical Tests
const val FAKE_PHYSICAL_TEST_1 = "fake-physical-test-1"  // 1000m Running
```

⚠️ **Nota Importante**: Este proyecto NO usa datos de test en Supabase. Todos los tests se ejecutan contra Fake Repositories (in-memory) únicamente. No existe ningún script SQL de datos de test porque no es necesario.

---

## Mejores Prácticas

### ✅ Do's

1. **Usar Fake Repositories para desarrollo**
   ```kotlin
   val repository = FakeTrainingRepository()  // ✅ Correcto
   ```

2. **Escribir tests independientes**
   ```kotlin
   @Test
   fun `test 1`() = runBlocking {
       val repo = FakeTrainingRepository()  // Nueva instancia
       // ...
   }

   @Test
   fun `test 2`() = runBlocking {
       val repo = FakeTrainingRepository()  // Nueva instancia
       // ...
   }
   ```

3. **Validar tanto success como error paths**
   ```kotlin
   @Test
   fun `should succeed with valid data`() { ... }

   @Test
   fun `should fail with invalid data`() { ... }
   ```

4. **Usar nombres descriptivos**
   ```kotlin
   @Test
   fun `should calculate IMPROVING trend when results improve over time`() { ... }
   ```

5. **Incluir println para debugging**
   ```kotlin
   println("✅ Test passed: Description")
   ```

### ❌ Don'ts

1. **No compartir instancias entre tests**
   ```kotlin
   // ❌ Incorrecto
   val sharedRepo = FakeTrainingRepository()

   @Test
   fun test1() = runBlocking {
       sharedRepo.create(...)  // Afecta test2
   }
   ```

2. **No usar BD real para tests unitarios**
   ```kotlin
   // ❌ Incorrecto
   val repository = TrainingRepositoryImp()  // Usa Supabase real

   // ✅ Correcto
   val repository = FakeTrainingRepository()  // Usa memoria
   ```

3. **No olvidar runBlocking**
   ```kotlin
   // ❌ Incorrecto
   @Test
   fun test() {
       repository.method()  // suspend function needs coroutine
   }

   // ✅ Correcto
   @Test
   fun test() = runBlocking {
       repository.method()
   }
   ```

---

## Debugging Tests

### Ver Output de Tests
```bash
# Con prints visibles
./gradlew test --console=plain --info

# Ver solo failures
./gradlew test --console=plain | grep -A 10 "FAILED"
```

### Debugging en IDE
1. Pon breakpoint en el test
2. Click derecho → "Debug 'TestName'"
3. Inspecciona variables

### Common Issues

**Test falla: "Unresolved reference 'runBlocking'"**
```kotlin
// Agregar import:
import kotlinx.coroutines.runBlocking
```

**Test falla: "Result.data!! - Unresolved reference"**
```kotlin
// ❌ Incorrecto
val data = result.data!!

// ✅ Correcto
val data = result.getOrNull()!!
```

**Tests pasan localmente pero fallan en CI**
```bash
# Verificar que no dependan de:
# - Timestamps específicos (usar relative dates)
# - Orden de ejecución
# - Estado global compartido
```

---

## Roadmap de Testing

### ✅ Completado (Sprint 1-2)
- ✅ Fake Repositories (4/4)
- ✅ Tests unitarios básicos (29 tests)
- ✅ Tests de integración

### ⏳ En Progreso (Sprint 3-4)
- [ ] Tests para ViewModels (con Fake Repositories)
- [ ] Tests de navegación

### 🔮 Futuro (Post-MVP)
- [ ] Tests de UI con Compose Testing
- [ ] Screenshot tests (Paparazzi/Roborazzi)
- [ ] Performance tests
- [ ] Accessibility tests

---

## Recursos

- **Kotlin Test**: https://kotlinlang.org/api/latest/kotlin.test/
- **Coroutines Testing**: https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-test/
- **Compose Testing**: https://developer.android.com/jetpack/compose/testing

---

**Última actualización**: 2026-02-04
**Versión**: 2.0
**Mantenido por**: Claude Code Agent
