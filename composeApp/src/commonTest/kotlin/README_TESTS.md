# Testing Guide - Oppositrack

## 📋 Overview

This directory contains integration and unit tests for the Oppositrack application. Since we don't have UI screens yet, these tests serve as validation for the backend functionality.

## 🏗️ Test Structure

```
commonTest/
├── com/oppositrack/data/repository/
│   ├── TestResultRepositoryTest.kt
│   ├── TrainingRepositoryTest.kt (TODO)
│   ├── OppositionRepositoryTest.kt (TODO)
│   └── UserRepositoryTest.kt (TODO)
└── README_TESTS.md
```

## 🔧 Setup Requirements

### 1. Supabase Configuration

Ensure your `SupabaseClientProvider` is configured with valid credentials:

```kotlin
// composeApp/src/commonMain/kotlin/com/oppositrack/core/data/SupabaseClient.kt
object SupabaseClientProvider {
    val client = createSupabaseClient(
        supabaseUrl = "YOUR_SUPABASE_URL",
        supabaseKey = "YOUR_SUPABASE_ANON_KEY"
    ) {
        install(Postgrest)
        install(Auth)
        install(Storage)
    }
}
```

### 2. Test Data Setup

Before running tests, you need to create test data in your Supabase database:

#### A. Create Test User (Client)
```sql
-- Insert a test client user
INSERT INTO profiles (id, email, full_name, role, gender, date_of_birth, opposition_type_id)
VALUES (
    'test-client-uuid',
    'test-client@example.com',
    'Test Client',
    'CLIENT',
    'MALE',
    '1990-01-01',
    'some-opposition-id'
);
```

#### B. Create Test Physical Test
```sql
-- Get an existing physical test ID or create one
SELECT id FROM physical_tests LIMIT 1;
-- Use this ID as TEST_PHYSICAL_TEST_ID
```

#### C. Create Test Training (Optional)
```sql
-- Insert a test training
INSERT INTO trainings (id, client_id, title, scheduled_date, status)
VALUES (
    'test-training-uuid',
    'test-client-uuid',
    'Test Training',
    NOW(),
    'SCHEDULED'
);
```

### 3. Update Test Constants

In each test file, update the test constants with your actual UUIDs:

```kotlin
private val TEST_CLIENT_ID = "your-actual-client-uuid"
private val TEST_PHYSICAL_TEST_ID = "your-actual-physical-test-uuid"
private val TEST_TRAINING_ID = "your-actual-training-uuid"
```

## 🚀 Running Tests

### Run All Tests
```bash
./gradlew test
```

### Run Specific Test Class
```bash
./gradlew test --tests "com.oppositrack.data.repository.TestResultRepositoryTest"
```

### Run on Android
```bash
./gradlew testDebugUnitTest
```

### Run on iOS (from Xcode)
1. Open `iosApp/iosApp.xcodeproj` in Xcode
2. Press `Cmd + U` to run tests

## 📝 Test Categories

### Integration Tests
- **Purpose**: Test actual database operations with Supabase
- **Requirements**: Active Supabase connection + test data
- **Location**: `*RepositoryTest.kt`
- **Run with**: Real Supabase backend

### Unit Tests
- **Purpose**: Test business logic without database
- **Requirements**: None (uses mocks)
- **Location**: `*RepositoryUnitTest.kt`
- **Run with**: No external dependencies

## ✅ Test Coverage Status

| Repository | Integration Tests | Unit Tests | Status |
|-----------|------------------|------------|--------|
| TestResultRepository | ✅ Created | ✅ Structure ready | 🟡 Needs test data |
| TrainingRepository | ⏳ TODO | ⏳ TODO | ⏳ Pending |
| OppositionRepository | ⏳ TODO | ⏳ TODO | ⏳ Pending |
| UserRepository | ⏳ TODO | ⏳ TODO | ⏳ Pending |
| GroupRepository | ⏳ TODO | ⏳ TODO | ⏳ Pending |

## 🐛 Troubleshooting

### "Connection refused" or "Network error"
- ✅ Check Supabase URL and API key in `SupabaseClientProvider`
- ✅ Verify your internet connection
- ✅ Check Supabase project status in dashboard

### "No results found" or "404 Not Found"
- ✅ Ensure test data exists in database
- ✅ Verify test UUIDs match actual database records
- ✅ Check RLS policies allow test operations

### "Unauthorized" or "403 Forbidden"
- ✅ Verify Supabase anon key has correct permissions
- ✅ Check RLS policies on tables
- ✅ Ensure test user is authenticated if required

### Tests are commented out
- ✅ This is intentional - tests need setup first
- ✅ Uncomment tests after creating test data
- ✅ Update test constants with real UUIDs

## 📊 Writing New Tests

### Template for Integration Test
```kotlin
@Test
fun `test feature description`() = runBlocking {
    // Arrange
    val input = "test data"

    // Act
    val result = repository.someOperation(input)

    // Assert
    assertTrue(result.isSuccess)
    val data = result.data!!
    assertEquals(expected, data.someProperty)
}
```

### Template for Unit Test
```kotlin
@Test
fun `test logic description`() {
    // Arrange
    val input = listOf(1.0, 2.0, 3.0)

    // Act
    val output = calculateSomething(input)

    // Assert
    assertEquals(2.0, output)
}
```

## 🎯 Next Steps

1. **Create test data** in your Supabase instance
2. **Update test constants** with real UUIDs
3. **Uncomment tests** one by one
4. **Run tests** to validate backend functionality
5. **Add more tests** as you implement new repositories

## 📚 Resources

- [Kotlin Test Documentation](https://kotlinlang.org/api/latest/kotlin.test/)
- [Supabase Kotlin Client](https://github.com/supabase-community/supabase-kt)
- [KMP Testing Guide](https://kotlinlang.org/docs/multiplatform-run-tests.html)

---

**Note**: Until UI screens are implemented, these tests serve as the primary validation method for backend functionality. Once screens are built, you can add UI tests using Compose Testing framework.
