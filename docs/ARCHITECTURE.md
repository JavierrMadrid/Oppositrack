# Arquitectura

Oppositrack es una app **Kotlin Multiplatform** con UI compartida en **Compose Multiplatform** para Android e iOS. La lógica de negocio, los datos y las pantallas viven en `commonMain`; solo las capacidades de plataforma se implementan con `expect/actual`.

## Principios

- **Clean Architecture ligera**: `presentation → domain → data → core`.
- **MVI**: estado inmutable, eventos de usuario y ViewModels que exponen `StateFlow`.
- **Un solo módulo compartido** (`composeApp`) organizado por paquetes, no por módulos Gradle.
- **Supabase como backend**: Auth, Postgrest y Storage; la autorización real vive en RLS.
- **Result<T>** en lugar de excepciones para los errores esperables.
- **Fakes in-memory** para tests rápidos y sin red.

## Módulos

```
androidApp/        Application Android (MainActivity, Manifest, recursos)
composeApp/        Módulo KMP compartido (Android + iOS)
iosApp/            Wrapper SwiftUI y proyecto Xcode
supabase/          Edge Functions (push)
docs/              Documentación y SQL
```

`composeApp/src`:

| Source set | Contenido |
|---|---|
| `commonMain` | UI, ViewModels, dominio, datos, DI, navegación. |
| `androidMain` | `SupabaseConfig`, Google Sign-In, ImagePicker, Share, Manifest. |
| `iosMain` | `SupabaseConfig` generado, Google Sign-In stub, ImagePicker, Share. |
| `commonTest` | Tests y fakes de repositorio. |

## Dependencias principales

| Librería | Versión | Uso |
|---|---|---|
| Kotlin Multiplatform | 2.4.21 | Lenguaje y targets Android/iOS. |
| Compose Multiplatform | 1.13.0 | UI compartida y Material 3. |
| AGP / Gradle | 9.5.3 / 9.9.3 | Build Android (KMP Android plugin) y wrapper. |
| Koin | 4.2.2 | Inyección de dependencias y ViewModels. |
| Ktor | 3.6.2 | Cliente HTTP usado por Supabase/Coil. |
| Supabase Kotlin SDK | 3.9.0 | Auth, Postgrest y Storage. |
| Navigation Compose | 2.10.0 | Rutas type-safe. |
| Lifecycle | 2.11.0 | ViewModel y `collectAsStateWithLifecycle`. |
| Coil | 3.6.3 | Carga de imágenes. |
| kotlinx-serialization | 1.13.0 | DTOs y rutas serializables. |
| kotlinx-coroutines | 1.11.0 | Concurrencia y Flow. |
| kotlinx-datetime | 0.8.0 | Fechas e instantes multiplataforma. |
| Multiplatform Settings | 1.3.0 | Base para ajustes/caché persistente (sin uso offline todavía). |
| AndroidX Activity | 1.13.0 | `ComponentActivity` y Compose. |
| AndroidX Credentials + Google ID | 1.6.0 / 1.2.1 | Google Sign-In nativo Android. |
| Material Icons Extended | 1.7.3 | Iconografía. |

Las versiones se fijan en `gradle/libs.versions.toml`; esta tabla es un resumen, no la fuente de verdad.

## Capas

```
┌──────────────────────────────────────────────────────┐
│ Presentation                                         │
│ Screens Compose + ViewModels MVI + NavGraph + theme  │
└───────────────────────┬──────────────────────────────┘
                        │ Use Cases
┌───────────────────────▼──────────────────────────────┐
│ Domain                                               │
│ Modelos + interfaces de repositorio + casos de uso    │
└───────────────────────┬──────────────────────────────┘
                        │ Implementaciones
┌───────────────────────▼──────────────────────────────┐
│ Data                                                 │
│ Repositorios Supabase + DTOs + mappers + caché       │
└───────────────────────┬──────────────────────────────┘
                        │ SDK
┌───────────────────────▼──────────────────────────────┐
│ Core                                                 │
│ SupabaseClientProvider + Result<T> + BaseViewModel   │
└──────────────────────────────────────────────────────┘
```

### `core`

- `core/data/SupabaseClientProvider`: singleton del cliente Supabase con Auth, Postgrest y Storage.
- `core/data/SupabaseConfig`: `expect object` con URL, key y Google Web Client ID; Android e iOS usan archivos generados en build desde `local.properties`.
- `core/domain/UseCase`: contratos `UseCase`, `ParamsUseCase`, `NoParamsUseCase`.
- `core/presentation/BaseViewModel`: `StateFlow`, `updateState`, `launch`, `handleResult`, `UiState`, `UiEvent`.
- `core/util/Result`: éxito/error con `map`, `flatMap`, `onSuccess`, `onError`, `getOrNull`.
- `core/util/NumberFormat`: formateo de decimales multiplataforma.

### `domain`

Modelos principales:

- `User`, `UserRole` (`CLIENT`/`TRAINER`), `SubscriptionType`, `Gender`.
- `Opposition`, `PhysicalTest`, `PassingCriteria`, `AgeSpecificCriteria`, `TestUnit`.
- `Training`, `TrainingType`, `TrainingStatus`, `TrainingExercise`.
- `TestResult`, `ClientProgress`, `ProgressStatistics`, `ProgressTrend`.
- `TrainerGroup`, `GroupMembership`, `TrainerInvitation`, `Notification`.
- `TrainingTemplate`, `TemplateExercise`, `TemplateDifficulty`, `TemplateCategory`.
- `TestGoal` (objetivo personal por prueba, F-02).
- `ChatMessage` (mensaje directo entrenador-cliente, F-16).
- `Comment` (anclado a sesión o marca) y `TrainerFeedback` (feed de Inicio),
  con `FeedbackAnchorType` (`TRAINING`/`TEST_RESULT`), P-06.
- `AdjustmentRequest`, `AdjustmentReason` y `AdjustmentStatus` (solicitud
  de ajuste cliente → entrenador, P-07).
- `AdjustmentRequestContext`, `LastResultSummary` y
  `AdjustmentRequestWithContext` (contexto de la cola del entrenador:
  adherencia, RPE medio, última marca, días hasta el examen y sesión ancla,
  P-11).
- `PinnedMessage` (mensaje fijado por cliente o grupo, P-08).
- `GroupChallenge`, `GroupPulse`, `GroupPulseAggregate` y
  `GroupChallengeProgress` (grupo como pertenencia, P-18/P-19): reto colectivo
  semanal con objetivo de entrenamientos, pulso diario (miembros, sesiones de
  hoy, completados, reto activo y mensaje fijado) y progreso sin ranking de
  marcas. `GroupChallenge.WEEK_LENGTH_DAYS = 7`; el reto no se solapa con otro
  del grupo. Desde P-19 el progreso se persiste en
  `group_challenge_progress` y lo escribe el trigger
  `on_training_completed_for_challenge`; `GroupPulseAggregate` lo recibe ya
  sumado desde `get_group_pulse` y no contiene identidades de otros miembros.
  Las fechas del reto son `LocalDate`; los contadores se calculan en
  Europe/Madrid. `NotificationType.CHALLENGE_COMPLETED` abre
  `Screen.GroupPulse(groupId)`.
- `TrainingPlan`, `PlanWeek`, `PlanWeekTemplate`, `PlanStatus` y
  `TrainingBlock` (plan de entrenamiento por semanas, P-09/P-10). El plan nace
  en `DRAFT`; el entrenador lo publica (`PUBLISHED`) y el cliente lo lee con
  `trainerName` ya resuelto por la capa de datos. Despublicar vuelve a
  `DRAFT`.
- `FullSimulationGroup`, `FullSimulationSummary`, `FullSimulationTestSummary`
  (simulacro completo y su resumen, F-03/F-04). El grupo no tiene tabla propia:
  se identifica por `Training.simulationGroupId`.
- `NewTraining` (P-12): entrada del insert en lote de entrenamientos. No es
  un DTO de Supabase ni tiene id; el repositorio genera el id y deja limpias
  las columnas de sesión, feedback y resultados.
- `CallScore` y `ScoreGender` (baremo de una convocatoria, P-13): corte y
  coeficiente por prueba, género y banda de edad. El helper puro
  `resolveScoreFor(scores, physicalTestId, gender, age)` (en
  `domain/util`) prioriza el género exacto sobre `ALL` y la banda de edad más
  específica; devuelve `null` si no hay fila aplicable.
- `SimulationScore`, `TestScoreBreakdown` y `TestScoreStatus` (nota estimada
  de un simulacro, P-14): puntos por prueba, delta al corte, puntos que faltan,
  prueba que más penaliza y modo apto/no apto cuando no hay baremo. La nota
  normalizada solo se publica con el simulacro completo y máximo de puntos en
  todas las pruebas.
- `SimulationReport` y `SimulationPriority` (informe post-simulacro, P-15) con
  `SimulationReportStatus` (`DRAFT`/`SIGNED`): hasta dos prioridades para las
  próximas dos semanas, objetivo real (normalmente el corte) y el
  entrenamiento creado al convertir cada prioridad.
- `CallChecklistItem`, `ChecklistItemProgress` y `ChecklistKind` (checklist de
  inscripción de una convocatoria, P-16): documentos, tasas y plazos con estado
  hecho/pendiente por cliente.
- `Attachment` (media de sesión, P-17): adjunto anclado a una sesión con
  `durationSeconds` y `storagePath`; `fileUrl` llega ya firmada (1 h) desde la
  capa de datos. `AttachmentType` incluye `AUDIO`. El bucket
  `training-attachments` es privado y se autoriza por participante del
  training.

Interfaces de repositorio (24):

`AccountDataRepository`, `AdjustmentRequestRepository`, `AuthRepository`, `CallChecklistRepository`, `CallScoringRepository`, `ChatRepository`, `CommentRepository`, `GroupChallengeRepository`, `GroupRepository`, `NotificationRepository`, `OppositionCallRepository`, `OppositionRepository`, `PendingInvitationRepository`, `PinnedMessageRepository`, `PushTokenRepository`, `SimulationReportRepository`, `TestGoalRepository`, `TestResultRepository`, `TrainerInvitationRepository`, `TrainingPlanRepository`, `TrainingRepository`, `TrainingTemplateRepository`, `UserRepository`, `WeeklyReviewRepository`.

Casos de uso por feature:

| Feature | Ejemplos |
|---|---|
| Auth | `LoginUseCase`, `RegisterUseCase`, `GetCurrentUserUseCase`, `SignInWithGoogleUseCase` |
| User | `UpdateProfileUseCase`, `GetUserByIdUseCase`, `UpdateUserOppositionUseCase`, `UpdateExamDateUseCase` |
| Training | `GetMyTrainingsUseCase`, `CreateTrainingUseCase`, `UpdateTrainingUseCase`, `CompleteTrainingUseCase`, `DeleteTrainingUseCase`, `AddCommentUseCase`, `AddResultCommentUseCase`, `GetCommentsForResultUseCase`, `GetRecentTrainerFeedbackUseCase`, `StartTrainingSessionUseCase`, `SetExerciseCompletedUseCase`, `AddSessionMediaUseCase`, `DeleteSessionMediaUseCase`, `UpdateTrainingFeedbackUseCase`, `DuplicateTrainingUseCase` |
| Progress | `RecordTestResultUseCase`, `GetMyProgressUseCase`, `GetProgressForTestUseCase`, `GetHistoricalResultsUseCase`, `GetStatsOverviewUseCase` |
| Goal | `GetTestGoalsUseCase`, `SetTestGoalUseCase`, `DeleteTestGoalUseCase` |
| Opposition | `GetAllOppositionsUseCase`, `SearchOppositionsUseCase`, `GetPhysicalTestsForOppositionUseCase` |
| Group | `CreateGroupUseCase`, `JoinGroupByCodeUseCase`, `GetGroupMembersUseCase`, `AddClientToGroupUseCase`, ... |
| Trainer | `GetTrainerClientsUseCase`, `CreateTrainerInvitationUseCase`, `JoinTrainerByCodeUseCase`, `UnlinkFromTrainerUseCase`, `RemoveClientUseCase` |
| Template | `GetTrainerTemplatesUseCase`, `CreateTemplateUseCase`, `AssignTemplateUseCase`, `AssignTemplateForWeeksUseCase`, `DuplicateGroupWeekUseCase`, `CreateTrainingFromTemplateUseCase`, ... |
| Notification | `GetMyNotificationsUseCase`, `MarkNotificationReadUseCase`, `DeleteAllNotificationsUseCase`, ... |
| Adjustment (P-07/P-11) | `CreateAdjustmentRequestUseCase`, `GetPendingAdjustmentsForTrainerUseCase`, `GetPendingAdjustmentsWithContextUseCase`, `GetAdjustmentsForClientUseCase`, `ResolveAdjustmentRequestUseCase`, `CancelAdjustmentRequestUseCase` |
| Pinned message (P-08) | `GetPinnedMessagesForClientUseCase`, `GetPinnedMessagesForTrainerClientUseCase`, `GetPinnedMessageForGroupUseCase`, `PinClientMessageUseCase`, `PinGroupMessageUseCase`, `UnpinMessageUseCase` |
| Group pulse and challenges (P-18/P-19) | `GetGroupPulseUseCase`, `CreateGroupChallengeUseCase` (valida semana de 7 días y no solapamiento), `DeleteGroupChallengeUseCase` |
| Call scoring (P-13) | `GetCallScoringUseCase`, `SaveCallScoringUseCase`, `GetApplicableCallScoreUseCase` (módulo Koin `callsModule`) |
| Call checklist (P-16) | `GetCallChecklistUseCase`, `SaveCallChecklistUseCase`, `ToggleChecklistItemUseCase`, `CreateChecklistReminderUseCase` (módulo Koin `callsModule`) |
| Plan (P-09/P-10) | `GeneratePlanDraftUseCase`, `GetActivePlanUseCase`, `UpdatePlanWeekUseCase`, `SetWeekTemplatesUseCase`, `DeletePlanDraftUseCase`, `PublishPlanUseCase`, `UnpublishPlanUseCase`, `GetPublishedPlanForClientUseCase` |
| Chat (F-16) | `GetChatMessagesUseCase`, `ObserveChatMessagesUseCase`, `SendChatMessageUseCase`, `MarkChatReadUseCase`, `GetChatUnreadCountUseCase` |
| RGPD | `ExportAccountDataUseCase`, `DeleteAccountUseCase` (Edge Functions `export-account-data` y `delete-account`) |
| Simulation (F-03/F-04) | `CreateFullSimulationUseCase`, `GetFullSimulationSummaryUseCase` (módulo Koin `simulationModule`) |
| Simulation scoring (P-14) | `GetSimulationScoreUseCase` (módulo Koin `simulationModule`): fórmula de puntos, nota normalizada, fallback apto/no apto. Expone `executeForUser` para que P-15 calcule la nota de un cliente ya validado por el caso de uso del informe. |
| Simulation report (P-15) | `GenerateSimulationReportUseCase`, `GetSimulationReportUseCase`, `SignSimulationReportUseCase`, `ConvertPriorityToTrainingUseCase` (módulo Koin `simulationModule`): genera hasta dos prioridades, firma el informe y crea un `TRAINER_ASSIGNED` por prioridad sin duplicar. |

### `data`

Cada repositorio implementa una interfaz de dominio y traduce DTOs `@Serializable` a modelos. Los mensajes de error están en español y se devuelven como `Result.Error`. Las operaciones de privacidad usan el plugin `Functions` para invocar Edge Functions autenticadas.

Patrones destacados:

- **Batch loading anti N+1** en `TrainingRepositoryImp`: los listados cargan entrenamientos y solo los `training_id` de sus ejercicios para el contador (`exerciseCount`); el detalle completo se reserva a `getTrainingById`. Los listados no cargan comentarios ni adjuntos.
- **Inserción en lote (P-12)** en `TrainingRepositoryImp.createTrainingsBatch`: un insert de `trainings` con ids generados en cliente y otro de `training_exercises`. Se usa para duplicar una semana de grupo y para asignar una plantilla a todos los miembros de una fecha; es todo o nada y no envía notificaciones.
- **Consultas batch** también en estadísticas (`GetStatsOverviewUseCase`), resumen de simulacro, miembros de grupos y resultados de varios clientes.
- **Paginación en servidor** en los historiales de entrenamientos y resultados (`range` + `count=exact`), con filtros server-side y exportación CSV completa solo al pulsar compartir.
- **Carga por lotes de pruebas físicas** en `OppositionRepositoryImp` para evitar una query por oposición.
- **Contexto de la cola de ajustes** (`GetPendingAdjustmentsWithContextUseCase`, P-11): carga perfiles (`UserRepository.getUsersByIds`), entrenamientos, resultados y pruebas físicas en lote por cliente. El número de consultas no crece con el de solicitudes.
- **Pulso de grupo** (`GetGroupPulseUseCase`, P-18/P-19): los agregados se piden a la RPC `get_group_pulse` (`GroupChallengeRepository.getGroupPulse`), que corre con `SECURITY DEFINER` y valida entrenador o miembro ACTIVE. Es imprescindible hacerlo en servidor: la RLS oculta al cliente las membresías, perfiles y entrenamientos de los demás. Desde P-19 `current_trainings` se lee de `group_challenge_progress` (suma persistida), no se recalcula desde trainings. Después se resuelven por separado el nombre del grupo, el nombre del entrenador (best-effort) y el mensaje fijado.
- **Progreso de retos** (`on_training_completed_for_challenge`, P-19): trigger `SECURITY DEFINER` que solo suma en el paso `OLD.status <> COMPLETED -> COMPLETED`, bloquea el reto con `FOR UPDATE` para serializar completions concurrentes, hace upsert por `(challenge_id, client_id)` y notifica `CHALLENGE_COMPLETED` cuando la suma total cruza el objetivo. `CreateGroupChallengeUseCase` valida la semana de 7 días y consulta `getOverlapping` antes de insertar.
- **Informe post-simulacro** (`SimulationReportRepositoryImp`, P-15): inserta la cabecera y luego las prioridades; si falla el segundo paso borra la cabecera para que el cascade no deje un borrador a medias. La firma usa un update filtrado por `DRAFT` y la conversión marca `converted_training_id` sin sobrescribir una conversión previa.
- **Checklist de inscripción** (`CallChecklistRepositoryImp`, P-16): `replaceItems` hace un diff por id (actualiza los existentes, inserta los nuevos y borra solo los ausentes) para no perder el progreso de todos los clientes al editar un título. Los items se leen ordenados por `sort_order`; el progreso se carga en una segunda consulta por lote de `item_id` y los items sin fila salen como pendientes. El toggle es un upsert sobre `(client_id, item_id)` con la sesión de Supabase, de modo que desmarcar limpia `done_at`.
- **Caché in-memory con TTL** por repositorio (ver tabla abajo).
- **Flujos reactivos** con `MutableSharedFlow` en `UserRepositoryImp` y `TrainingRepositoryImp` para notificar cambios sin duplicar datos.

### `presentation`

MVI:

```
Evento de UI → ViewModel.onEvent() → updateState { copy(...) } → recomposición
```

- `BaseViewModel<State, Event>` expone `StateFlow<State>`.
- Las pantallas reciben `state` y `onEvent`; la navegación se hace con callbacks.
- `Screen.kt` define rutas type-safe con `@Serializable`.
- `NavGraph.kt` conecta rutas, ViewModels y pantallas.
- `MainScreen` contiene la barra inferior; las pestañas dependen del rol.

Pestañas:

| Rol | Pestañas |
|---|---|
| CLIENT | Inicio, Calendario, Estadísticas, Perfil |
| TRAINER | Calendario, Clientes, Plantillas, Perfil |

Tema: Material 3 con paleta **tinta y cobalto**, modo claro y oscuro, tipografía **Outfit** y formas propias en `presentation/theme`. Guía visual: `docs/DESIGN_SYSTEM.md`.

## Autenticación

Al arrancar, `SplashScreen` (con `SplashViewModel`) comprueba la sesión
persistida mediante `GetCurrentUserUseCase` (hasta 3 intentos) y decide si
entrar en `Main` o mostrar `Login`. Así el usuario ya autenticado no ve el
formulario de acceso.

### Email/contraseña

- `SupabaseAuthRepositoryImp.login()` usa `auth.signInWith(Email)`.
- `register()` usa `auth.signUpWith(Email)` y pasa `name` y `role` como metadatos.
- Si la verificación de email está activa, el registro devuelve `null` y el perfil se crea con el trigger de `auth.users`.
- La sesión se persiste con `autoLoadFromStorage` y `autoSaveToStorage`.

### Google (Android)

1. `rememberGoogleSignInLauncher` usa **Credential Manager**.
2. Intenta One Tap con cuentas autorizadas; si no hay, abre el selector completo.
3. Obtiene el ID token y lo intercambia con `auth.signInWith(IDToken)` y `provider = Google`.
4. `SignInWithGoogleUseCase` lee la sesión y crea/recupera el perfil.
5. Si Supabase devuelve un error de reauth, se cierra la sesión y se reintenta.

### Google (iOS)

Stub. Muestra un mensaje indicando que hace falta configurar el SDK nativo de Google. No hay implementación funcional.

## Datos y caché

| Repositorio / capa | TTL | Notas |
|---|---|---|
| `TrainingRepositoryImp` | 1 min | Entrenamientos cambian con frecuencia. |
| `UserRepositoryImp` | 2 min | Perfiles y lista de clientes. |
| `SupabaseAuthRepositoryImp` | 2 min | Perfil del usuario actual. |
| `OppositionRepositoryImp` | 10 min | Catálogo estable. |
| `MonthlyCalendarViewModel` | 5 min | Caché de calendario mensual. |
| `TrainerMonthlyCalendarViewModel` | 5 min | Caché independiente del entrenador. |
| `TrainingHistoryViewModel` | 5 min | Historial y grupos. |

La caché es **en memoria** y se pierde al reiniciar. No hay persistencia local ni modo offline. La invalidación es manual en las operaciones de escritura y en `logout`.

## Plataforma

`expect/actual` en `commonMain`:

- `rememberGoogleSignInLauncher`: Android Credential Manager / iOS stub.
- `rememberImagePickerLauncher`: Android `ActivityResultContracts.GetContent` / iOS `UIImagePickerController`.
- `rememberShareLauncher`: Android `Intent` / iOS `UIActivityViewController`.
- `SupabaseConfig`: archivos generados para Android e iOS.
- `SupabaseClientBuilder.installPlatformAuth()`: Android no-op (Credential Manager directo) / iOS no-op.

## Build

- `composeApp` es una librería KMP con target Android (`com.android.kotlin.multiplatform.library`), `iosArm64` e `iosSimulatorArm64`. `compileSdk` es 37.1.
- `androidApp` es la aplicación Android y depende de `composeApp`.
- `iosApp` es un wrapper SwiftUI que llama a `MainViewController()`.
- Gradle usa catálogo de versiones y configuration cache.
- Las tareas `generateIosSupabaseConfig` y `generateAndroidSupabaseConfig` son tareas tipadas con `@Input`/`@OutputDirectory`, compatibles con configuration cache.

Las versiones exactas están en `gradle/libs.versions.toml` y en `gradle/wrapper/gradle-wrapper.properties`.

## Decisiones y deuda técnica

- **Un módulo por capas en paquetes**, no módulos Gradle por feature. Es simple para el tamaño actual, pero un módulo por feature facilitaría builds incrementales y límites de dependencias.
- **Sin capa de presentación separada de Android/iOS**: toda la UI es Compose Multiplatform; solo los lanzadores nativos son `actual`.
- **Sin offline**: Supabase es la única fuente de verdad. Cualquier caché persistente requeriría DataStore/Room y una estrategia de sincronización.
- **Sin tests de UI**: hay base de tests de dominio/datos, pero no de Compose, navegación ni accesibilidad.
- **Push incompleto**: existe Edge Function y tabla de notificaciones, pero falta registro de token FCM y SDK en el cliente.
- **Google iOS pendiente**.
- **applicationId/bundle ID de ejemplo**: cambiar antes de publicar.
- **Notificaciones**: la columna se normaliza con una migración nueva; revisar que el proyecto Supabase la tenga aplicada.
- **Deprecaciones de Compose 1.13/Koin 4.2**: quedan avisos de `PasswordVisualTransformation` (migrar a `BasicSecureTextField`/`OutputTransformation`), `LocalClipboardManager` (usar `LocalClipboard`) y `KoinApplication(application = ...)` (la API `config = koinConfiguration { }` aún no está disponible en esta combinación de artefactos). No rompen el build.
- **Coil/Skiko**: Coil 3.6.3 declara Skiko 0.150.1 y Compose 1.13 resuelve 0.156.1; se excluye la comprobación de compatibilidad de Compose. Riesgo bajo, pero conviene probar la carga de imágenes en iOS.
