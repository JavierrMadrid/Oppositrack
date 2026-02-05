# 🔄 Arquitectura Reactiva - Oppositrack

## 📋 Tabla de Contenidos

1. [Introducción](#introducción)
2. [¿Qué es la Arquitectura Reactiva?](#qué-es-la-arquitectura-reactiva)
3. [Problema que Resuelve](#problema-que-resuelve)
4. [Componentes Principales](#componentes-principales)
5. [Implementación Actual](#implementación-actual)
6. [Flujo de Datos Completo](#flujo-de-datos-completo)
7. [Ejemplos Prácticos](#ejemplos-prácticos)
8. [Archivos Modificados](#archivos-modificados)
9. [Cómo Extender a Nuevos Datos](#cómo-extender-a-nuevos-datos)

---

## 🎯 Introducción

La **arquitectura reactiva** en Oppositrack permite que los cambios en los datos se propaguen automáticamente desde la base de datos hasta la interfaz de usuario, sin necesidad de refrescar manualmente las pantallas.

### Objetivo

Lograr que cuando un usuario:
- ✅ Selecciona una oposición → Se actualice en todas las pantallas automáticamente
- ✅ Crea un entrenamiento → Aparezca inmediatamente en calendario y home
- ✅ Edita un entrenamiento → Se actualice en todas las vistas
- ✅ Elimina un entrenamiento → Desaparezca automáticamente

**Sin escribir código de "refresh" en cada pantalla.**

---

## 🔍 ¿Qué es la Arquitectura Reactiva?

Es un patrón de diseño donde los datos **fluyen** automáticamente desde la fuente (base de datos) hasta los consumidores (UI), y cualquier cambio se **propaga reactivamente** a todos los observadores.

### Principios Fundamentales

1. **Single Source of Truth (SSOT)**
   - La base de datos es la única fuente de verdad
   - No duplicamos datos en memoria

2. **Event-Driven Architecture**
   - Los repositorios emiten eventos cuando cambian los datos
   - Los ViewModels observan estos eventos

3. **Reactive Streams (Kotlin Flows)**
   - Usamos `SharedFlow` para emitir eventos
   - Usamos `collectLatest` para observar cambios
   - La UI se actualiza automáticamente

### Tecnologías Utilizadas

- **kotlinx.coroutines.flow.SharedFlow** → Emitir eventos de cambio
- **kotlinx.coroutines.flow.collectLatest** → Observar cambios
- **collectAsStateWithLifecycle()** → Recomposición automática

---

## ❌ Problema que Resuelve

### Antes (Sin Arquitectura Reactiva)

```kotlin
// Usuario crea entrenamiento
createTraining(...)

// Vuelve a HomeScreen
navController.popBackStack()

// ❌ El entrenamiento NO aparece
// ❌ Hay que refrescar manualmente
// ❌ Código repetitivo en cada pantalla
```

### Ahora (Con Arquitectura Reactiva)

```kotlin
// Usuario crea entrenamiento
createTraining(...) // ← Emite evento automáticamente

// Vuelve a HomeScreen
navController.popBackStack()

// ✅ El entrenamiento aparece AUTOMÁTICAMENTE
// ✅ Se actualiza en TODAS las pantallas
// ✅ CERO código extra en UI
```

---

## 🏗️ Componentes Principales

### 1. SharedFlow (Emisor de Eventos)

```kotlin
class UserRepositoryImp : UserRepository {
    private val _userUpdates = MutableSharedFlow<User>(replay = 0)
    
    override suspend fun updateOpposition(...): Result<User> {
        val user = updateInDatabase(...)
        _userUpdates.emit(user) // ← Emite evento
        return Result.success(user)
    }
}
```

### 2. Flow Observable (Consumidor de Eventos)

```kotlin
override fun observeUserProfile(userId: String): Flow<Result<User>> {
    return _userUpdates
        .filter { it.id == userId }
        .map { Result.success(it) }
        .onStart { emit(getUserById(userId)) } // Valor inicial
}
```

### 3. ViewModel Observer

```kotlin
class HomeViewModel(
    private val userRepository: UserRepository
) {
    init {
        observeUserChanges()
    }
    
    private fun observeUserChanges() {
        launch {
            userRepository.observeUserProfile(userId).collectLatest { result ->
                updateState { copy(userName = result.name) }
            }
        }
    }
}
```

### 4. UI Reactive

```kotlin
@Composable
fun HomeScreen(viewModel: HomeViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Text(text = state.userName) // ← Se actualiza automáticamente
}
```

---

## ✅ Implementación Actual

### 1. UserRepository - Usuarios

**Eventos que emite:**
- ✅ updateProfile
- ✅ updateSubscription
- ✅ updateOpposition
- ✅ uploadProfileImage

**ViewModels que observan:**
- HomeViewModel
- ProfileViewModel
- SelectTrainingTypeViewModel

### 2. TrainingRepository - Entrenamientos

**Eventos que emite:**
- ✅ createTraining
- ✅ updateTraining
- ✅ deleteTraining
- ✅ completeTraining

**ViewModels que observan:**
- HomeViewModel
- CalendarViewModel

---

## 🔄 Flujo de Datos Completo

```
Usuario Selecciona Oposición
        ↓
SelectOppositionViewModel
        ↓
UpdateUserOppositionUseCase
        ↓
UserRepositoryImp.updateOpposition()
    1. Actualiza en Supabase ✅
    2. _userUpdates.emit(user) ✅
        ↓
        ├─→ HomeViewModel detecta cambio
        │   └─→ updateState { oppositionName = ... }
        │   └─→ HomeScreen RECOMPONE ✅
        │
        ├─→ ProfileViewModel carga al init
        │   └─→ ProfileScreen muestra nombre ✅
        │
        └─→ SelectTrainingTypeViewModel detecta cambio
            └─→ updateState { hasOppositionConfigured = true }
            └─→ Warning desaparece ✅
```

---

## 💡 Ejemplos Prácticos

### Ejemplo 1: Crear Entrenamiento

```
1. Usuario completa formulario
2. createTrainingUseCase(...)
3. TrainingRepository emite evento
4. HomeViewModel detecta → Actualiza "Entrenamiento de Hoy"
5. CalendarViewModel detecta → Muestra en calendario
✅ TODO AUTOMÁTICO
```

### Ejemplo 2: Configurar Oposición

```
1. Usuario selecciona "Policía Nacional"
2. updateUserOppositionUseCase(...)
3. UserRepository emite evento
4. HomeViewModel detecta → Muestra chip
5. SelectTrainingTypeViewModel detecta → Oculta warning
✅ TODO AUTOMÁTICO
```

---

## 📁 Archivos Modificados

### Repositories
- `UserRepositoryImp.kt` - SharedFlow<User>
- `TrainingRepositoryImp.kt` - SharedFlow<Pair<String, List<Training>>>

### ViewModels
- `HomeViewModel.kt` - Observa usuarios y entrenamientos
- `CalendarViewModel.kt` - Observa entrenamientos
- `ProfileViewModel.kt` - Carga oposición
- `SelectTrainingTypeViewModel.kt` - Observa usuarios

---

## 🔧 Cómo Extender a Nuevos Datos

### Checklist

1. **Repository:**
   - Añadir `MutableSharedFlow`
   - Emitir en create/update/delete
   - Implementar `observe...()`

2. **ViewModel:**
   - Añadir repository en constructor
   - Crear `observeChanges()`
   - Llamar en `init {}`

3. **UI:**
   - Nada - ya funciona con `collectAsStateWithLifecycle()`

---

## ✅ Resumen

**Implementado:**
- ✅ UserRepository reactivo
- ✅ TrainingRepository reactivo
- ✅ ViewModels observando cambios
- ✅ UI actualizándose automáticamente

**Resultado:** Los datos fluyen automáticamente desde la BD hasta la UI sin código manual de refresh.

**Fecha:** 2026-02-05  
**Versión:** 1.0
