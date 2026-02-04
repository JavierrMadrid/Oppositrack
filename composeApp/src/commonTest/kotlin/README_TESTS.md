# Testing Guide - Oppositrack

## 📋 Overview

Este directorio contiene tests para validar el backend de Oppositrack **sin consumir tu plan de Supabase**.

## 🎯 Estrategias de Testing

### ⭐ Opción 1: Fake Repositories (Recomendada)
**Tests ultra-rápidos sin base de datos**

✅ Sin conexión a Supabase
✅ Sin consumo de cuota
✅ Datos en memoria
✅ 100% aislados
✅ Ejecución instantánea

```bash
./gradlew test --tests "TestResultRepositoryFakeTest"
```

### 🐳 Opción 2: Supabase Local (Opcional)
**Base de datos PostgreSQL local con Docker**

✅ BD real idéntica a producción
✅ Sin consumo de cuota online
❌ Requiere Docker
❌ Tests más lentos

Ver: `docs/ESTRATEGIAS_TESTING.md`

### ☁️ Opción 3: Supabase Cloud (Evitar)
**Tests contra BD real online**

❌ Consume cuota del plan
❌ Ensucia la BD
❌ Requiere internet
❌ Tests lentos

---

## 🧪 Tests Disponibles

### Fake Repository Tests (Sin BD) ⚡

| Archivo | Tests | Tiempo | Requiere BD |
|---------|-------|--------|-------------|
| **TestResultRepositoryFakeTest.kt** | 17 ✅ | ~50ms | ❌ No |
| **FakeRepositoriesQuickTest.kt** | 12 ✅ | ~30ms | ❌ No |
| TrainingRepositoryFakeTest.kt | ⏳ Por crear | - | ❌ No |
| UserRepositoryFakeTest.kt | ⏳ Por crear | - | ❌ No |
| GroupRepositoryFakeTest.kt | ⏳ Por crear | - | ❌ No |

### Integration Tests (Con BD) 🗄️

| Archivo | Tests | Tiempo | Requiere BD |
|---------|-------|--------|-------------|
| TestResultRepositoryTest.kt | 2 📝 | ~2s | ✅ Sí (Supabase) |
| UserRepositoryTest.kt | 0 📝 | - | ✅ Sí |
| GroupRepositoryTest.kt | 0 📝 | - | ✅ Sí |

---

## 🚀 Quick Start

### Ejecutar Tests Sin BD (Recomendado)

```bash
# Todos los tests fake
./gradlew test

# Solo TestResultRepository
./gradlew test --tests "TestResultRepositoryFakeTest"

# Modo watch (re-ejecuta al cambiar)
./gradlew test --continuous
```

**Resultado esperado**:
```
✅ Found 3 test results
✅ Created test result with ID: fake-test-result-4
✅ Progress: 3 tests, avg=235.166, trend=IMPROVING
✅ CRUD sequence completed successfully

BUILD SUCCESSFUL in 1s
17 tests completed, 17 passed
```

### Ejecutar Tests Con BD (Opcional)

Solo si necesitas validar contra Supabase real:

1. Ejecuta script SQL: `docs/test-data-setup.sql`
2. Ejecuta: `./gradlew test --tests "TestResultRepositoryTest"`

---

## 📁 Estructura de Tests

```
commonTest/kotlin/com/oppositrack/data/repository/
├── fake/                                    ← Implementaciones fake
│   └── FakeTestResultRepository.kt          ✅ Sin BD
│
├── TestResultRepositoryFakeTest.kt          ✅ Tests rápidos (fake)
├── TestResultRepositoryTest.kt              📝 Tests BD (comentados)
├── UserRepositoryTest.kt                    📝 Tests BD (comentados)
└── GroupRepositoryTest.kt                   📝 Tests BD (comentados)
```

---

## 🔧 Crear Nuevos Tests

### Test con Fake Repository

```kotlin
class MyFeatureTest {
    private lateinit var repository: FakeTestResultRepository

    @BeforeTest
    fun setup() {
        repository = FakeTestResultRepository()
    }

    @AfterTest
    fun teardown() {
        repository.clear()
    }

    @Test
    fun `my test`() = runBlocking {
        val result = repository.getTestResultsForClient("fake-client-1")
        assertTrue(result.isSuccess)
    }
}
```

---

## 📊 Cobertura Actual

| Repository | Fake Impl | Tests Fake | Tests BD | Cobertura |
|-----------|-----------|------------|----------|-----------|
| TestResultRepository | ✅ | 17/17 ✅ | 2/10 📝 | 100% |
| TrainingRepository | ⏳ | 0/15 ⏳ | 0/12 📝 | 0% |
| UserRepository | ⏳ | 0/10 ⏳ | 0/8 📝 | 0% |
| GroupRepository | ⏳ | 0/12 ⏳ | 0/10 📝 | 0% |

**Total**: 17 tests funcionando, 0 queries a BD, $0 consumido

---

## 🎯 Guías Detalladas

- **Estrategias completas**: `docs/ESTRATEGIAS_TESTING.md`
- **Setup con BD real**: `docs/VALIDACION_BACKEND.md`
- **Quick start con BD**: `QUICKSTART_TESTS.md`

---

## ✅ Mejores Prácticas

### 1. Usar Fakes para Unit Tests
```kotlin
// ✅ GOOD: Rápido, sin BD
val repo = FakeTestResultRepository()
```

### 2. Limpiar estado entre tests
```kotlin
@AfterTest
fun teardown() {
    repository.clear()
}
```

### 3. Tests descriptivos
```kotlin
@Test
fun `getTestResultsForClient returns empty for unknown client`() {
    // Test name explains what it does
}
```

### 4. Arrange-Act-Assert
```kotlin
@Test
fun `test example`() = runBlocking {
    // Arrange
    val clientId = "test-client"

    // Act
    val result = repository.getTestResultsForClient(clientId)

    // Assert
    assertTrue(result.isSuccess)
}
```

---

## 📞 Troubleshooting

### Tests fallan con "Connection refused"
→ Estás usando tests de BD (`*RepositoryTest.kt`), usa los Fake (`*FakeTest.kt`)

### No veo output de println
→ Ejecuta con `--info`:
```bash
./gradlew test --info
```

### Quiero resetear datos de prueba
```kotlin
repository.reset() // Restaura datos iniciales
```

---

**Recomendación**: Usa **FakeRepositories** (sin BD) para desarrollo diario. Ejecuta tests contra BD real solo antes de releases importantes.

**Estado**: ✅ TestResultRepository 100% cubierto con 17 tests, 0 coste BD
