# Guía de Desarrollo — Oppositrack

**Actualizado**: 2026-03-02
**Estado**: MVP completado | Testing robusto implementado

---

## Estado del Proyecto

### Backend (completado)
- 12 tablas en Supabase con Row Level Security
- Storage bucket `profile-images` con políticas RLS
- 9 Repositories con batch loading anti-N+1
- 22+ Use Cases para todas las operaciones de negocio
- Flujo reactivo con `SharedFlow`
- Cache estratégico (1 min Training, 2 min User, 10 min Opposition)

### Auth (completado)
- Email/Password via Supabase Auth
- Google OAuth2 — Android nativo (Credential Manager + compose-auth)
- Google OAuth2 — iOS (stub, requiere pod GoogleSignIn)

### Módulo Cliente (completado)
- Pantalla de inicio con entrenamiento del día, racha y estadísticas
- Calendario semanal + mensual
- Simulaciones de prueba + RecordResult con 5 tipos de input
- Estadísticas con gráficas y regresión lineal
- Historial de entrenamientos y resultados paginados
- Perfil con foto (AsyncImage), edición de datos y foto de perfil
- Storage de fotos de perfil en Supabase (bucket `profile-images`)

### Módulo Entrenador (completado)
- Calendario propio + clientes (incluye auto-asignados)
- Calendario mensual
- Lista y detalle de clientes con stats
- Creación de entrenamientos, simulaciones, notas
- Simulaciones para grupos
- Gestión de plantillas
- Sistema de invitaciones por código (8 chars)
- Desvinculación de cliente/entrenador

---

## Workflow de Desarrollo

### Ramas
- `main` — producción
- `claude/*` — ramas de desarrollo

### Comandos Útiles

```bash
# Compilar Android (solo common + Android)
./gradlew :composeApp:compileKotlinAndroid

# APK debug
./gradlew :androidApp:assembleDebug

# Instalar en dispositivo
./gradlew :androidApp:installDebug

# Tests
./gradlew test

# Limpiar build
./gradlew clean
```

---

## Estructura del Proyecto

```
Oppositrack/
├── androidApp/                          # App Android (MainActivity, Manifest)
├── composeApp/
│   └── src/
│       ├── commonMain/kotlin/com/oppositrack/
│       │   ├── core/
│       │   │   ├── data/               # SupabaseClientProvider (expect)
│       │   │   ├── presentation/       # BaseViewModel, UiState, UiEvent
│       │   │   └── util/               # Result<T>, extensions
│       │   ├── data/
│       │   │   └── repository/         # Implementations (Supabase)
│       │   ├── di/
│       │   │   └── AppModule.kt        # Koin DI
│       │   ├── domain/
│       │   │   ├── model/              # User, Training, PhysicalTest, ...
│       │   │   ├── repository/         # Interfaces
│       │   │   └── usecase/            # Use Cases por feature
│       │   └── presentation/
│       │       ├── auth/               # Login (email + Google), Register
│       │       ├── calendar/
│       │       ├── components/         # Componentes reutilizables
│       │       ├── history/
│       │       ├── home/
│       │       ├── main/               # BottomNav
│       │       ├── navigation/         # NavGraph.kt, Screen.kt
│       │       ├── note/
│       │       ├── profile/            # ProfileScreen, EditProfileScreen
│       │       ├── stats/
│       │       ├── trainer/
│       │       ├── training/
│       │       └── util/               # ImagePicker, GoogleSignIn (expect)
│       ├── androidMain/                # Código específico Android
│       │   └── kotlin/com/oppositrack/
│       │       ├── core/data/          # SupabaseConfig.android + installPlatformAuth
│       │       └── presentation/util/  # ImagePicker.android + GoogleSignIn.android
│       └── iosMain/                    # Código específico iOS
│           └── kotlin/com/oppositrack/
│               ├── core/data/          # SupabaseConfig.ios + installPlatformAuth (no-op)
│               └── presentation/util/  # ImagePicker.ios + GoogleSignIn.ios (stub)
├── iosApp/                             # App iOS (SwiftUI wrapper)
├── docs/
│   ├── sql/                            # 16+ migraciones SQL
│   ├── ARCHITECTURE.md
│   ├── DEVELOPMENT_GUIDE.md
│   ├── SETUP.md
│   └── TESTING_GUIDE.md
└── gradle/
    └── libs.versions.toml              # Versiones centralizadas
```

---

## Cómo Implementar un Nuevo Feature

### Patrón estándar: Use Case → Repository → ViewModel → Screen

```kotlin
// 1. Modelo de dominio (si es nuevo)
data class MiEntidad(val id: String, val nombre: String)

// 2. Método en el Repository interface
interface MiRepository {
    suspend fun getMiEntidad(id: String): Result<MiEntidad>
}

// 3. Implementación con Supabase
class MiRepositoryImp : MiRepository {
    override suspend fun getMiEntidad(id: String): Result<MiEntidad> = try {
        val data = postgrest.from("mi_tabla")
            .select { filter { eq("id", id) } }
            .decodeSingle<MiData>()
        Result.success(data.toDomainEntity())
    } catch (e: Exception) {
        Result.error(e, "Error al cargar entidad")
    }
}

// 4. Use Case
class GetMiEntidadUseCase(private val repo: MiRepository) {
    suspend operator fun invoke(id: String) = repo.getMiEntidad(id)
}

// 5. State, Event, ViewModel (MVI)
data class MiState(val entidad: MiEntidad? = null, val isLoading: Boolean = false) : UiState
sealed class MiEvent : UiEvent { data class Load(val id: String) : MiEvent() }

class MiViewModel(private val getMiEntidadUseCase: GetMiEntidadUseCase) : BaseViewModel<MiState, MiEvent>() {
    override fun initialState() = MiState()
    override fun onEvent(event: MiEvent) = when (event) {
        is MiEvent.Load -> load(event.id)
    }
    private fun load(id: String) {
        updateState { copy(isLoading = true) }
        launch {
            getMiEntidadUseCase(id).handleResult(
                onSuccess = { updateState { copy(entidad = it, isLoading = false) } },
                onError = { _, _ -> updateState { copy(isLoading = false) } }
            )
        }
    }
}

// 6. Screen composable
// 7. Registrar en AppModule.kt
// 8. Añadir ruta en Screen.kt + NavGraph.kt
```

---

## Añadir Código Específico de Plataforma

Usa el patrón `expect/actual`:

```kotlin
// commonMain
expect fun miFuncion(): String

// androidMain
actual fun miFuncion(): String = "Android"

// iosMain
actual fun miFuncion(): String = "iOS"
```

Ejemplos existentes en `presentation/util/`:
- `ImagePicker` — galería de fotos
- `GoogleSignIn` — Google Sign-In (Android: compose-auth, iOS: stub)

Y en `core/data/`:
- `SupabaseClientBuilder.installPlatformAuth()` — ComposeAuth plugin
- `SupabaseConfig` — credenciales en tiempo de compilación

---

## Google Sign-In — Notas de Implementación

### Flujo Android (implementado)

1. `rememberGoogleSignInLauncher` (androidMain) invoca `rememberSignInWithGoogle` de `compose-auth`
2. Credential Manager muestra el selector de cuentas Google (sin abrir el navegador)
3. compose-auth verifica el ID token con Supabase y establece la sesión
4. `LoginEvent.GoogleSignInSucceeded` → `LoginViewModel` → `SignInWithGoogleUseCase`
5. `SupabaseAuthRepositoryImp.signInWithGoogle()`: lee la sesión establecida; si es primer login crea el perfil con nombre/avatar de Google y rol CLIENT por defecto

### Flujo iOS (pendiente)

Para activar Google Sign-In nativo en iOS:

1. Añadir a `iosApp/Podfile`: `pod 'GoogleSignIn', '~> 7.0'`
2. Ejecutar `pod install` en `iosApp/`
3. Actualizar `GoogleSignIn.ios.kt` para usar el SDK nativo
4. Configurar `REVERSED_CLIENT_ID` como URL scheme en `Info.plist`

---

## Convenciones de Código

- **Naming**: PascalCase clases, camelCase funciones/propiedades
- **Packages**: `com.oppositrack.{layer}.{feature}`
- **Commits**: Conventional Commits (`feat:`, `fix:`, `docs:`, `refactor:`)
- **Errores**: usar `Result<T>` siempre — nunca lanzar excepciones en repositorios
- **Estado**: inmutable, actualizar con `updateState { copy(...) }`
- **Coroutines**: `launch { }` de BaseViewModel; nunca GlobalScope

---

## Post-MVP — Pendiente

- [ ] Notificaciones push (Supabase Realtime o FCM)
- [ ] Exportar datos a PDF/CSV
- [ ] Modo offline con sincronización
- [ ] Google Sign-In nativo iOS (pod GoogleSignIn)
- [ ] Migración cache a DataStore (ver CACHE_MIGRATION_PLAN.md)
- [ ] Tests adicionales para nuevos use cases
