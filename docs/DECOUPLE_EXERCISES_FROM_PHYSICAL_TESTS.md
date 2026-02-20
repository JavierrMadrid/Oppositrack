# Desacoplamiento de Ejercicios de Physical Tests

**Fecha**: 2026-02-20  
**Estado**: ✅ Completado

---

## 📋 Resumen de Cambios

Hemos eliminado la dependencia entre los ejercicios de entrenamientos **TRAINER_ASSIGNED** (asignados por entrenador) y la tabla `physical_tests`. Ahora los ejercicios usan nombres libres de texto en lugar de referencias obligatorias a pruebas físicas de oposiciones.

---

## 🎯 Motivación

**Problema Original**: Los ejercicios de entrenamientos asignados por entrenadores estaban vinculados a `physical_tests`, que son específicos de oposiciones. Esto causaba:

1. ❌ No se podían crear ejercicios personalizados (ej: "Press banca", "Sentadillas")
2. ❌ Error al intentar guardar entrenamientos con ejercicios que no estaban en el catálogo de oposiciones
3. ❌ Confusión conceptual: los entrenamientos TRAINER_ASSIGNED son genéricos (fuerza, cardio), no pruebas de oposición

**Solución**: Desacoplar completamente los ejercicios de `physical_tests` para entrenamientos TRAINER_ASSIGNED.

---

## 🔄 Cambios en el Modelo de Datos

### 1. Domain Models

#### `TrainingExercise` (Training.kt)
```kotlin
// ANTES
data class TrainingExercise(
    val id: String,
    val trainingId: String,
    val physicalTestId: String,  // ❌ Obligatorio
    // ...
)

// DESPUÉS
data class TrainingExercise(
    val id: String,
    val trainingId: String,
    val exerciseName: String,           // ✅ Nombre libre
    val physicalTestId: String? = null, // ✅ Opcional (solo para TEST_SIMULATION)
    // ...
)
```

#### `TemplateExercise` (TrainingTemplate.kt)
```kotlin
// ANTES
data class TemplateExercise(
    val id: String,
    val templateId: String,
    val physicalTestId: String,  // ❌ Obligatorio
    // ...
)

// DESPUÉS
data class TemplateExercise(
    val id: String,
    val templateId: String,
    val exerciseName: String,  // ✅ Nombre libre
    // ...
)
```

### 2. Data Layer (DTOs)

#### `TrainingExerciseData` e `Insert` (TrainingRepositoryImp.kt)
```kotlin
@Serializable
private data class TrainingExerciseData(
    @SerialName("id") val id: String,
    @SerialName("training_id") val trainingId: String,
    @SerialName("exercise_name") val exerciseName: String,           // ✅ Nuevo
    @SerialName("physical_test_id") val physicalTestId: String? = null, // ✅ Nullable
    // ...
)

@Serializable
private data class TrainingExerciseInsert(
    @SerialName("training_id") val trainingId: String,
    @SerialName("exercise_name") val exerciseName: String,           // ✅ Nuevo
    @SerialName("physical_test_id") val physicalTestId: String? = null, // ✅ Nullable
    // ...
)
```

#### `TemplateExerciseData` e `Insert` (TrainingTemplateRepositoryImp.kt)
```kotlin
@Serializable
private data class TemplateExerciseData(
    val id: String,
    @SerialName("template_id") val templateId: String,
    @SerialName("exercise_name") val exerciseName: String,  // ✅ Nuevo
    // ... (physical_test_id eliminado)
)
```

### 3. Repositories

#### TrainingRepositoryImp.kt
- ✅ `createTraining`: Ahora inserta `exercise_name`
- ✅ `updateTraining`: Actualizado para usar `exercise_name`
- ✅ Mappers: Actualizados `toDomain()` para mapear `exerciseName`

#### TrainingTemplateRepositoryImp.kt
- ✅ `createTemplate`: Inserta `exercise_name`
- ✅ `updateTemplate`: Actualizado para `exercise_name`
- ✅ `createTrainingFromTemplate`: Convierte ejercicios de plantilla a entrenamiento con `exerciseName`

---

## 🎨 Cambios en Presentation Layer

### ViewModels Actualizados

1. **TemplateDetailViewModel.kt**
   - ✅ Eliminada validación de catálogo de ejercicios
   - ✅ `addExercise()`: Usa nombre libre directamente
   - ✅ `saveAsTraining()`: Crea `TrainingExercise` con `exerciseName`
   - ✅ Eliminada búsqueda en `availablePhysicalTests`

2. **EditTrainingViewModel.kt**
   - ✅ `TrainingExerciseInput`: Cambiado `physicalTestId` → `exerciseName`
   - ✅ `addNewExercise()`: Usa nombre libre
   - ✅ `updateExercise()`: Actualizado para `exerciseName`
   - ✅ `saveChanges()`: Comparación usa `exerciseName`

3. **CreateTrainingForClientViewModel.kt**
   - ✅ `TrainingExerciseInput`: Usa `exerciseName`
   - ✅ `addExercise()`: Obtiene nombre del test seleccionado
   - ✅ `createTraining()`: Convierte a `TrainingExercise` con `exerciseName`

4. **TrainingDetailViewModel.kt**
   - ✅ `loadExercisePhysicalTests()`: Solo carga tests si `physicalTestId` existe

### Screens Actualizados

1. **TemplateDetailScreen.kt**
   - ✅ `ExerciseCard`: Muestra `exercise.exerciseName` directamente
   - ✅ Eliminado parámetro `physicalTest` de `ExerciseCard`

2. **EditTrainingScreen.kt**
   - ✅ `ExerciseItem`: Muestra `exercise.exerciseName`
   - ✅ Eliminado parámetro `physicalTest`

3. **TrainingDetailScreen.kt**
   - ✅ `ExerciseCard`: Muestra `exercise.exerciseName`
   - ✅ Solo busca `physicalTest` si `physicalTestId != null`
   - ✅ Botón "Registrar resultado" solo visible para TEST_SIMULATION

---

## 🗄️ Migración de Base de Datos

### Script SQL: `migration-2026-02-20-decouple-exercises-from-physical-tests.sql`

**Cambios aplicados:**

1. ✅ **Añadir columna `exercise_name`** a `training_exercises` y `template_exercises`
2. ✅ **Migrar datos existentes**: Copiar nombres de `physical_tests` a `exercise_name`
3. ✅ **Hacer `physical_test_id` nullable** en ambas tablas
4. ✅ **Limpiar entrenamientos TRAINER_ASSIGNED**: Establecer `physical_test_id = NULL`
5. ✅ **Hacer `exercise_name` NOT NULL**

**Verificaciones incluidas:**
- Estructura de columnas
- Conteo de registros migrados
- Validación de entrenamientos TRAINER_ASSIGNED

---

## 📊 Diferencias por Tipo de Entrenamiento

| Tipo | `exerciseName` | `physicalTestId` | Uso |
|------|----------------|------------------|-----|
| **FREE** | ❌ N/A | ❌ NULL | Solo título y descripción |
| **TEST_SIMULATION** | ✅ Del catálogo | ✅ UUID válido | Referencia a `physical_tests` |
| **TRAINER_ASSIGNED** | ✅ Libre | ❌ NULL | Ejercicios genéricos (Press banca, etc.) |

---

## ✅ Beneficios

1. **✨ Flexibilidad Total**: Los entrenadores pueden crear cualquier ejercicio sin depender del catálogo
2. **🎯 Separación de Conceptos**: 
   - Entrenamientos genéricos → Nombres libres
   - Simulaciones de pruebas → Referencias a `physical_tests`
3. **🚀 Sin Restricciones**: No más errores al guardar ejercicios personalizados
4. **📝 Nombres Descriptivos**: "Press banca", "Dominadas", "Sentadillas", etc.
5. **🔄 Mantiene Compatibilidad**: TEST_SIMULATION sigue funcionando con `physical_tests`

---

## 🔍 Casos de Uso

### Entrenador crea plantilla con ejercicios personalizados
```kotlin
// ANTES: ❌ Error si el ejercicio no está en physical_tests
TemplateExercise(
    physicalTestId = "Press banca"  // ❌ No es un UUID válido
)

// DESPUÉS: ✅ Funciona perfectamente
TemplateExercise(
    exerciseName = "Press banca"  // ✅ Nombre libre
)
```

### Cliente simula prueba física
```kotlin
// Sigue funcionando igual
TrainingExercise(
    exerciseName = "Flexiones",
    physicalTestId = "uuid-de-prueba-flexiones",  // ✅ Para TEST_SIMULATION
    // ...
)
```

---

## 🧪 Testing

### Archivos que necesitan actualización de tests:
- [ ] `TrainingRepositoryImpTest.kt` (si existe)
- [ ] `TrainingTemplateRepositoryImpTest.kt` (si existe)
- [ ] `TemplateDetailViewModelTest.kt` (si existe)
- [ ] Tests de integración

---

## 📚 Documentación Relacionada

- **EJERCICIOS_PERSONALIZADOS.md**: Explicación del problema original y soluciones propuestas
- **ARCHITECTURE.md**: Debe actualizarse para reflejar el nuevo modelo
- **SQL Migration**: `migration-2026-02-20-decouple-exercises-from-physical-tests.sql`

---

## ⚠️ Notas Importantes

1. **Migración Requerida**: Ejecutar el script SQL antes de desplegar esta versión
2. **Breaking Change**: Los datos antiguos son migrados automáticamente
3. **Compatibilidad**: Los entrenamientos TEST_SIMULATION mantienen su funcionalidad
4. **Validación**: No hay validación de nombres - cualquier texto es válido

---

## 🎉 Resultado Final

✅ Los entrenamientos TRAINER_ASSIGNED ahora son completamente independientes del catálogo de pruebas físicas  
✅ Los entrenadores pueden crear ejercicios con cualquier nombre  
✅ Las simulaciones de pruebas (TEST_SIMULATION) siguen funcionando normalmente  
✅ Mayor flexibilidad y menos restricciones  
✅ Modelo de datos más claro y semántico

