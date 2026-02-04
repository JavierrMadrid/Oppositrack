# 🎯 Guía: Dónde Colocar Lógica de Negocio en la Arquitectura

**Fecha**: 2026-02-03  
**Contexto**: Arquitectura Clean simplificada con 2 capas

---

## 📊 Arquitectura Actual

```
┌─────────────────────────────────────────────────────┐
│  PRESENTATION LAYER                                 │
│  - ViewModels (estado UI)                          │
│  - Screens (UI)                                     │
└─────────────────────────────────────────────────────┘
                    ↓ llama
┌─────────────────────────────────────────────────────┐
│  DOMAIN LAYER                                       │
│  - Use Cases (LÓGICA DE NEGOCIO PRINCIPAL) ⭐       │
│  - Models (entidades)                               │
│  - Repository Interfaces                            │
└─────────────────────────────────────────────────────┘
                    ↓ llama
┌─────────────────────────────────────────────────────┐
│  DATA LAYER                                         │
│  - Repository Implementations (validaciones básicas)│
│  - Manejo de errores                                │
│  - Queries a BD                                     │
└─────────────────────────────────────────────────────┘
```

---

## 🎯 Regla de Oro: ¿Dónde Poner Cada Tipo de Lógica?

### ⭐ **USE CASES** - Lógica de Negocio Principal

**✅ SÍ poner aquí:**
- Validaciones de reglas de negocio complejas
- Coordinación entre múltiples repositorios
- Cálculos de negocio
- Validaciones de permisos/roles
- Transformaciones de datos para casos de uso específicos
- Orquestación de operaciones

**❌ NO poner aquí:**
- Queries a base de datos
- Manejo de errores de red
- Serialización/deserialización
- Lógica específica de UI

---

### 🗄️ **REPOSITORIES** - Validaciones Básicas de Datos

**✅ SÍ poner aquí:**
- Validaciones de formato (IDs no vacíos, etc.)
- Manejo de errores de BD/red
- Conversión DTO → Domain
- Verificación de existencia de datos

**❌ NO poner aquí:**
- Validaciones de reglas de negocio complejas
- Coordinación entre múltiples entidades
- Cálculos de negocio

---

### 🎨 **VIEWMODELS** - Lógica de Presentación

**✅ SÍ poner aquí:**
- Validación de inputs de UI (campos vacíos, formatos)
- Estado de la UI
- Debounce, throttling
- Formateo para mostrar

**❌ NO poner aquí:**
- Validaciones de reglas de negocio
- Queries a BD
- Lógica que debería ser reusable

---

## 📝 Ejemplos Prácticos por Tipo de Validación

### 1️⃣ Validaciones de Formato/Sintaxis → **Repository**

```kotlin
// ✅ CORRECTO - En Repository
class OppositionRepositoryImpl : OppositionRepository {
    
    override suspend fun getOppositionById(oppositionId: String): Result<OppositionType> {
        return try {
            // ✅ Validación básica de formato
            if (oppositionId.isBlank()) {
                return Result.error(
                    IllegalArgumentException("Opposition ID cannot be empty"),
                    "ID de oposición inválido"
                )
            }
            
            val oppositionData = postgrest
                .from("opposition_types")
                .select { filter { eq("id", oppositionId) } }
                .decodeSingle<OppositionTypeData>()

            val opposition = oppositionData.toDomain()
            Result.success(opposition)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar oposición")
        }
    }
}
```

---

### 2️⃣ Validaciones de Reglas de Negocio → **Use Case**

```kotlin
// ✅ CORRECTO - En Use Case
class RecordTestResultUseCase(
    private val testResultRepository: TestResultRepository,
    private val oppositionRepository: OppositionRepository,
    private val authRepository: AuthRepository
) : UseCase<RecordTestResultUseCase.Params, TestResult> {

    data class Params(
        val physicalTestId: String,
        val value: Double,
        val recordedDate: Instant
    )

    override suspend fun invoke(params: Params): Result<TestResult> {
        // ✅ 1. Validación de regla de negocio: usuario debe estar autenticado
        val currentUserResult = authRepository.getCurrentUser()
        if (currentUserResult.isError) {
            return Result.error(
                IllegalStateException("User not authenticated"),
                "Debes iniciar sesión para registrar resultados"
            )
        }
        val user = currentUserResult.data!!

        // ✅ 2. Solo clientes pueden registrar resultados
        if (user.role != UserRole.CLIENT) {
            return Result.error(
                IllegalStateException("Only clients can record results"),
                "Solo los clientes pueden registrar resultados"
            )
        }

        // ✅ 3. Obtener la prueba física para validar
        val physicalTestResult = oppositionRepository.getPhysicalTestById(params.physicalTestId)
        if (physicalTestResult.isError) {
            return Result.error(
                physicalTestResult.error!!,
                "No se encontró la prueba física"
            )
        }
        val physicalTest = physicalTestResult.data!!

        // ✅ 4. Validación de regla de negocio: valor debe ser positivo
        if (params.value <= 0) {
            return Result.error(
                IllegalArgumentException("Value must be positive"),
                "El valor debe ser mayor a 0"
            )
        }

        // ✅ 5. Validación de regla de negocio: fecha no puede ser futura
        if (params.recordedDate > Clock.System.now()) {
            return Result.error(
                IllegalArgumentException("Date cannot be in the future"),
                "La fecha no puede ser futura"
            )
        }

        // ✅ 6. Calcular si pasó la prueba según criterios de género
        val passed = calculateIfPassed(
            value = params.value,
            physicalTest = physicalTest,
            userGender = user.gender // Asumiendo que existe
        )

        // ✅ 7. Registrar el resultado
        return testResultRepository.recordTestResult(
            clientId = user.id,
            physicalTestId = params.physicalTestId,
            value = params.value,
            passed = passed,
            recordedDate = params.recordedDate
        )
    }

    // ✅ Lógica de negocio: cálculo de aprobación
    private fun calculateIfPassed(
        value: Double,
        physicalTest: PhysicalTest,
        userGender: Gender
    ): Boolean {
        val criteria = when (userGender) {
            Gender.MALE -> physicalTest.passingCriteriaMale
            Gender.FEMALE -> physicalTest.passingCriteriaFemale
        } ?: return false

        return when (physicalTest.measurementUnit) {
            TestUnit.TIME -> {
                // Menor tiempo es mejor
                criteria.maxValue?.let { value <= it } ?: false
            }
            TestUnit.REPETITIONS, TestUnit.DISTANCE, TestUnit.CENTIMETERS -> {
                // Mayor valor es mejor
                criteria.minValue?.let { value >= it } ?: false
            }
            TestUnit.POINTS -> {
                // Debe alcanzar el target
                criteria.targetValue?.let { value >= it } ?: false
            }
        }
    }
}
```

---

### 3️⃣ Validaciones de Permisos/Autorización → **Use Case**

```kotlin
// ✅ CORRECTO - En Use Case
class CreateTrainingUseCase(
    private val trainingRepository: TrainingRepository,
    private val authRepository: AuthRepository,
    private val groupRepository: GroupRepository
) : UseCase<CreateTrainingUseCase.Params, Training> {

    data class Params(
        val clientId: String,
        val title: String,
        val description: String?,
        val scheduledDate: Instant,
        val exercises: List<TrainingExercise>
    )

    override suspend fun invoke(params: Params): Result<Training> {
        // ✅ 1. Validar que el usuario actual está autenticado
        val currentUserResult = authRepository.getCurrentUser()
        if (currentUserResult.isError) {
            return Result.error(
                IllegalStateException("User not authenticated"),
                "Debes iniciar sesión"
            )
        }
        val currentUser = currentUserResult.data!!

        // ✅ 2. Validación de permisos según roles
        when (currentUser.role) {
            UserRole.TRAINER -> {
                // ✅ El entrenador debe tener una suscripción activa
                if (!currentUser.hasActiveSubscription) {
                    return Result.error(
                        IllegalStateException("Subscription expired"),
                        "Tu suscripción ha expirado. Actualiza tu plan para crear entrenamientos."
                    )
                }
                
                // ✅ El entrenador debe tener permiso para asignar al cliente
                val canAssign = verifyTrainerCanAssignToClient(
                    trainerId = currentUser.id,
                    clientId = params.clientId
                )
                if (!canAssign) {
                    return Result.error(
                        IllegalStateException("Cannot assign to client"),
                        "No tienes permiso para asignar entrenamientos a este cliente"
                    )
                }
            }
            UserRole.CLIENT -> {
                // ✅ El cliente solo puede crear entrenamientos para sí mismo
                if (params.clientId != currentUser.id) {
                    return Result.error(
                        IllegalStateException("Cannot create for others"),
                        "Solo puedes crear entrenamientos para ti mismo"
                    )
                }
            }
        }

        // ✅ 3. Validaciones de reglas de negocio
        if (params.title.isBlank()) {
            return Result.error(
                IllegalArgumentException("Title cannot be empty"),
                "El título no puede estar vacío"
            )
        }

        if (params.exercises.isEmpty()) {
            return Result.error(
                IllegalArgumentException("Must have at least one exercise"),
                "Debe tener al menos un ejercicio"
            )
        }

        if (params.scheduledDate < Clock.System.now()) {
            return Result.error(
                IllegalArgumentException("Date cannot be in the past"),
                "La fecha no puede ser en el pasado"
            )
        }

        // ✅ 4. Crear el entrenamiento
        return trainingRepository.createTraining(
            clientId = params.clientId,
            trainerId = if (currentUser.role == UserRole.TRAINER) currentUser.id else null,
            title = params.title,
            description = params.description,
            scheduledDate = params.scheduledDate,
            exercises = params.exercises
        )
    }

    private suspend fun verifyTrainerCanAssignToClient(
        trainerId: String,
        clientId: String
    ): Boolean {
        // ✅ Lógica de negocio: verificar si el cliente está en algún grupo del entrenador
        val groupsResult = groupRepository.getGroupsByTrainer(trainerId)
        if (groupsResult.isError) return false

        val groups = groupsResult.data!!
        return groups.any { group ->
            // Verificar si el cliente es miembro del grupo
            // (esto requeriría otra query o que el grupo incluya sus miembros)
            true // Simplificado para el ejemplo
        }
    }
}
```

---

### 4️⃣ Validaciones de UI (Inputs del Usuario) → **ViewModel**

```kotlin
// ✅ CORRECTO - En ViewModel
class CreateTrainingViewModel(
    private val createTrainingUseCase: CreateTrainingUseCase
) : BaseViewModel<CreateTrainingState, CreateTrainingIntent>() {

    override fun createInitialState() = CreateTrainingState()

    override fun handleIntent(intent: CreateTrainingIntent) {
        when (intent) {
            is CreateTrainingIntent.TitleChanged -> {
                // ✅ Validación de UI inmediata
                val titleError = validateTitle(intent.title)
                setState { 
                    copy(
                        title = intent.title,
                        titleError = titleError
                    ) 
                }
            }
            
            is CreateTrainingIntent.ScheduledDateChanged -> {
                // ✅ Validación de UI inmediata
                val dateError = validateScheduledDate(intent.date)
                setState { 
                    copy(
                        scheduledDate = intent.date,
                        dateError = dateError
                    ) 
                }
            }

            is CreateTrainingIntent.CreateTraining -> {
                createTraining()
            }
        }
    }

    // ✅ Validaciones de UI (solo formato/presencia)
    private fun validateTitle(title: String): String? {
        return when {
            title.isBlank() -> "El título no puede estar vacío"
            title.length < 3 -> "El título debe tener al menos 3 caracteres"
            title.length > 100 -> "El título es demasiado largo (máx. 100 caracteres)"
            else -> null
        }
    }

    private fun validateScheduledDate(date: Instant?): String? {
        return when {
            date == null -> "Selecciona una fecha"
            // Aquí solo validación de UI básica, el Use Case validará la regla de negocio
            else -> null
        }
    }

    private fun createTraining() {
        val state = currentState

        // ✅ Validar todos los campos antes de llamar al Use Case
        val titleError = validateTitle(state.title)
        val dateError = validateScheduledDate(state.scheduledDate)

        if (titleError != null || dateError != null) {
            setState { 
                copy(
                    titleError = titleError,
                    dateError = dateError
                ) 
            }
            return
        }

        // ✅ Llamar al Use Case que contiene la lógica de negocio real
        viewModelScope.launch {
            setState { copy(isLoading = true) }

            val result = createTrainingUseCase(
                CreateTrainingUseCase.Params(
                    clientId = state.selectedClientId,
                    title = state.title,
                    description = state.description,
                    scheduledDate = state.scheduledDate!!,
                    exercises = state.exercises
                )
            )

            setState { copy(isLoading = false) }

            when {
                result.isSuccess -> {
                    // Navegar a la pantalla de detalle
                    setState { copy(trainingCreated = true) }
                }
                result.isError -> {
                    setState { 
                        copy(error = result.message ?: "Error al crear entrenamiento") 
                    }
                }
            }
        }
    }
}
```

---

## 🎯 Tabla de Decisión Rápida

| Tipo de Validación | ¿Dónde? | Ejemplo |
|-------------------|---------|---------|
| Campo vacío (UI) | ViewModel | `title.isBlank()` |
| Formato email | ViewModel | `email.matches(regex)` |
| Longitud de texto | ViewModel | `title.length < 3` |
| ID no vacío | Repository | `if (id.isBlank()) return Error` |
| Entidad existe en BD | Repository | Query a BD |
| Permisos de usuario | Use Case | `if (user.role != TRAINER)` |
| Reglas de negocio | Use Case | `if (date < now())` |
| Cálculos de negocio | Use Case | `calculateIfPassed()` |
| Coordinación entre repos | Use Case | Múltiples llamadas a repos |
| Límites de suscripción | Use Case | `if (!hasActiveSubscription)` |

---

## 💡 Principios Clave

### 1. **Regla del "¿Es reusable?"**
- Si la lógica puede necesitarse en otra pantalla → **Use Case**
- Si es solo para mostrar en esta UI → **ViewModel**

### 2. **Regla del "¿Involucra múltiples entidades?"**
- Si coordina Training + User + Group → **Use Case**
- Si solo consulta una tabla → **Repository**

### 3. **Regla del "¿Es una regla de negocio?"**
- "Solo entrenadores con suscripción activa pueden crear grupos" → **Use Case**
- "El campo email no puede estar vacío" → **ViewModel**
- "El ID debe ser un UUID válido" → **Repository**

### 4. **Regla del "Fail Fast"**
- Validaciones de UI → **ViewModel** (inmediatas, antes de llamar Use Case)
- Validaciones de datos → **Repository** (antes de query)
- Validaciones de negocio → **Use Case** (después de obtener datos)

---

## 🔄 Flujo Completo de Validación

```kotlin
┌─────────────────────────────────────────────────────┐
│  USER INPUT                                         │
│  - Usuario escribe "abc" como título               │
└─────────────────────────────────────────────────────┘
                    ↓
┌─────────────────────────────────────────────────────┐
│  VIEWMODEL                                          │
│  ✅ Validar: title.length >= 3                      │
│  ✅ Validar: title.length <= 100                    │
│  ✅ Validar: title.isNotBlank()                     │
│  → Si falla: mostrar error en UI                   │
│  → Si pasa: llamar Use Case                        │
└─────────────────────────────────────────────────────┘
                    ↓
┌─────────────────────────────────────────────────────┐
│  USE CASE                                           │
│  ✅ Validar: usuario autenticado                    │
│  ✅ Validar: tiene permisos (rol)                   │
│  ✅ Validar: suscripción activa                     │
│  ✅ Validar: reglas de negocio (fecha no pasada)   │
│  ✅ Calcular: valores derivados                     │
│  → Si falla: return Result.error()                 │
│  → Si pasa: llamar Repository                      │
└─────────────────────────────────────────────────────┘
                    ↓
┌─────────────────────────────────────────────────────┐
│  REPOSITORY                                         │
│  ✅ Validar: IDs no vacíos                          │
│  ✅ Validar: formato de datos                       │
│  → Si falla: return Result.error()                 │
│  → Si pasa: ejecutar query a BD                    │
└─────────────────────────────────────────────────────┘
                    ↓
┌─────────────────────────────────────────────────────┐
│  SUPABASE                                           │
│  - Insertar en BD                                   │
│  - Validaciones de BD (constraints, etc.)          │
└─────────────────────────────────────────────────────┘
```

---

## ✅ Ejemplos de tu Proyecto

### Ejemplo Real: Validar Registro de TestResult

```kotlin
// ❌ MAL - Todo en Repository
class TestResultRepositoryImpl : TestResultRepository {
    override suspend fun recordTestResult(/*...*/): Result<TestResult> {
        // ❌ Validación de negocio en Repository (INCORRECTO)
        if (value <= 0) return Result.error(...)
        if (recordedDate > Clock.System.now()) return Result.error(...)
        
        // Query a BD...
    }
}

// ✅ BIEN - Separado correctamente
// 1. Repository: solo validaciones básicas
class TestResultRepositoryImpl : TestResultRepository {
    override suspend fun recordTestResult(/*...*/): Result<TestResult> {
        // ✅ Solo validación de formato
        if (clientId.isBlank()) {
            return Result.error(IllegalArgumentException(), "ID inválido")
        }
        
        // Query a BD...
    }
}

// 2. Use Case: lógica de negocio
class RecordTestResultUseCase(/*...*/) : UseCase<Params, TestResult> {
    override suspend fun invoke(params: Params): Result<TestResult> {
        // ✅ Validaciones de negocio
        if (params.value <= 0) {
            return Result.error(IllegalArgumentException(), "Valor debe ser positivo")
        }
        
        if (params.recordedDate > Clock.System.now()) {
            return Result.error(IllegalArgumentException(), "Fecha no puede ser futura")
        }
        
        // ✅ Cálculo de negocio
        val passed = calculateIfPassed(params.value, physicalTest)
        
        // Llamar repository
        return repository.recordTestResult(/*...*/, passed)
    }
}

// 3. ViewModel: validaciones de UI
class RecordResultViewModel(/*...*/) : BaseViewModel<State, Intent>() {
    private fun validateValue(value: String): String? {
        // ✅ Solo validación de formato de UI
        return when {
            value.isBlank() -> "Ingresa un valor"
            value.toDoubleOrNull() == null -> "Valor inválido"
            else -> null
        }
    }
}
```

---

## 📚 Conclusión

### ✅ Arquitectura de Validaciones:

```
ViewModel (UI)
    ↓ Validaciones de formato/UI
Use Case (Negocio)
    ↓ Validaciones de reglas de negocio
Repository (Datos)
    ↓ Validaciones básicas de datos
Database (Constraints)
    ↓ Validaciones de integridad
```

**Regla de oro**: Cada capa valida solo lo que le corresponde, y las validaciones se van volviendo más complejas conforme bajamos en la arquitectura.

---

**Autor**: Asistente IA  
**Fecha**: 2026-02-03
