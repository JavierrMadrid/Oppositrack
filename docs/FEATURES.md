# Funcionalidades y flujos

Oppositrack organiza el entrenamiento de oposiciones físicas en dos roles: **cliente** y **entrenador**. Un cliente puede entrenar por su cuenta o vincularse a un entrenador; un entrenador puede gestionar clientes, grupos y plantillas.

## Roles y suscripciones

### CLIENT

- Se auto-gestiona: elige oposición, crea entrenamientos libres, simulaciones y notas.
- Configura la fecha de su examen y ve la cuenta atrás en Inicio.
- Define un objetivo personal por prueba y lo ve junto al mínimo de aprobado.
- Registra resultados de pruebas físicas y consulta su progreso.
- Puede vincularse a un entrenador con un código de invitación.
- Puede pertenecer a grupos de entrenamiento.

### TRAINER

- Gestiona su lista de clientes y su calendario.
- Crea grupos y añade clientes.
- Crea plantillas de entrenamiento y las asigna a clientes o grupos.
- Crea simulaciones de prueba para clientes o grupos.
- Consulta el detalle, historial y estadísticas de cada cliente.
- Genera códigos de invitación para captar clientes.

### Suscripciones

| Valor | Uso actual |
|---|---|
| `FREE` | Cliente sin coste; entrenador sin gestión de grupos. |
| `TRAINER_BASIC` | Entrenador con gestión de grupos. |
| `TRAINER_PRO` | Reservado para funciones avanzadas. |

No hay pasarela de pago integrada. La suscripción es un campo del perfil y `canManageGroups` la usa como regla de negocio; la facturación es Post-MVP.

## Tipos de entrenamiento

| Tipo | Quién lo crea | Contenido | Se completa |
|---|---|---|---|
| `FREE` | Cliente | Título, descripción, fecha y ejercicios libres. | Sí |
| `TEST_SIMULATION` | Cliente o entrenador | Prueba física de la oposición + fecha. | Sí, registrando resultado |
| `TRAINER_ASSIGNED` | Entrenador | Entrenamiento con ejercicios, desde plantilla o desde cero; dificultad y duración opcionales. | Sí |
| `NOTE` | Cliente o entrenador | Texto y color asociados a un día. | No |

Estados: `SCHEDULED`, `IN_PROGRESS`, `COMPLETED`, `MISSED`, `CANCELLED`.

## Flujos principales

### 1. Registro y acceso

1. El usuario se registra con email/contraseña o con Google (Android).
2. Supabase Auth confirma el email si está activada la verificación.
3. Un trigger de base de datos crea el perfil en `profiles` usando `name` y `role` de los metadatos.
4. Al entrar, el cliente sin oposición es enviado a seleccionar una.
5. La pantalla principal muestra pestañas distintas según el rol.

### 2. Cliente: entrenamiento diario

1. Inicio muestra la cuenta atrás hasta el examen (si está configurada), el entrenamiento de hoy, la racha de 7 días y estadísticas por tipo.
2. En el detalle, el cliente puede iniciar el **modo sesión**: cronómetro, check por ejercicio y temporizador de descanso. El inicio se guarda en `started_at` y el entrenamiento pasa a `IN_PROGRESS`, por lo que sigue apareciendo en Inicio.
3. Al completar, se pide el **RPE (1-10)** y notas de sensaciones; se puede saltar y añadir después desde el detalle.
4. Cualquier entrenamiento no-nota se puede **duplicar** en otra fecha, conservando hora, título y ejercicios.
5. Si el entrenamiento es una simulación, el botón de finalizar abre el registro de resultado.
6. El calendario semanal permite crear entrenamiento libre, simulación o nota.
7. El calendario mensual permite navegar por meses y volver a una fecha concreta.

### 3. Cliente: registrar una prueba física

1. Se elige la prueba (o se llega desde una simulación).
2. El formulario se adapta a la unidad: tiempo, repeticiones, distancia, puntos o centímetros.
3. Se calcula el aprobado según género y, si existe, tramo de edad.
4. Se guarda el resultado con fecha, valor, notas y `trainingId` si corresponde.
5. El resultado alimenta estadísticas, historial y tendencia.

### 4. Cliente: progreso

- Estadísticas por prueba con filtros de semana, mes y año.
- Resumen de pruebas con datos, resultados totales y tasa de aprobado.
- Tarjeta por prueba con último resultado, delta vs. anterior, sparkline y avance
  hacia el umbral de aprobado.
- Gráfica de evolución interactiva: tooltip con fecha y marca, umbral de
  aprobado diferenciado, objetivo personal opcional y vista a pantalla completa.
- Objetivo personal por prueba (`test_goals`): una marca por cliente y prueba,
  distinta del mínimo de aprobado; el entrenador puede verla pero no editarla.
- Mapa de constancia de 12 semanas basado en los resultados registrados.
- Mejor resultado, peor resultado, media, aprobados/suspendidos y tasa de aprobado.
- Tendencia: `IMPROVING`, `STABLE`, `DECLINING`, `INSUFFICIENT_DATA`.
- Historial paginado de resultados y de entrenamientos.

### 5. Entrenador: clientes e invitaciones

1. El entrenador genera un código de 8 caracteres, de un solo uso y válido 7 días.
2. Comparte el código por cualquier canal.
3. El cliente introduce el código en su perfil.
4. Se valida que el código existe, está pendiente, no ha expirado y que el cliente no tiene entrenador.
5. Se vincula `profiles.trainer_id` y la invitación pasa a `ACCEPTED`.
6. Cliente y entrenador pueden desvincularse.

### 6. Entrenador: grupos

1. El entrenador crea un grupo con nombre, descripción, límite de miembros y oposición opcional.
2. El grupo recibe un código único de 6 caracteres.
3. El cliente puede previsualizar el grupo y unirse con el código.
4. El entrenador puede añadir o quitar miembros y asignar entrenamientos al grupo completo.
5. Los grupos pueden tener una oposición asociada para crear simulaciones grupales.

### 7. Entrenador: plantillas y asignaciones

1. Crea una plantilla con nombre, categoría, dificultad, duración y ejercicios.
2. Asigna la plantilla a un cliente o grupo en una fecha, o crea un entrenamiento desde cero.
3. Se crea un `TRAINER_ASSIGNED` con los ejercicios (copiados de la plantilla o definidos a mano).
4. El cliente lo ve en su calendario y lo completa.
5. El entrenador puede editar o eliminar la asignación.

### 8. Chat entrenador-cliente

- Conversación directa 1:1 entre un entrenador y su cliente.
- El entrenador entra desde la ficha del cliente; el cliente desde “Mi Entrenador”.
- Mensajes de 1 a 2000 caracteres, con estado leído/no leído del destinatario.
- RLS: solo los dos participantes leen; solo el emisor inserta y solo el destinatario marca como leído.
- Sin realtime ni push: refresco manual y badge pendiente para una fase posterior.

### 9. Simulacro completo

1. El cliente elige “Nueva actividad → Simulacro completo”.
2. Se cargan todas las pruebas de su oposición y se elige título y fecha.
3. Se crea un entrenamiento `TEST_SIMULATION` por prueba, unido por `simulation_group_id`.
4. El resumen muestra aptos, suspendidos y pendientes por prueba; no calcula baremo oficial.
5. Desde cada prueba se puede abrir su entrenamiento para registrar la marca.

### 10. Onboarding

- Tras el registro, 3 páginas explican fecha/cuenta atrás, modo sesión y entrenador.
- “Empezar” lleva a Inicio; el cliente sin oposición ve la tarjeta para configurarla.
- No se persiste un flag: solo aparece en el registro nuevo; los usuarios existentes no lo ven.

### 11. Logros

- Catálogo local de 6 hitos: primer entrenamiento, 10 entrenamientos, primera marca,
  primer apto, 5 pruebas distintas y racha de 7 días.
- Se evalúan al abrir la pantalla con entrenamientos y resultados del cliente.
- Entrada desde Perfil (solo clientes); no hay tabla ni backend de logros.

### 12. Convocatorias

- Cualquier usuario autenticado lee las convocatorias de una oposición.
- El entrenador puede crear y borrar convocatorias (título, fecha, plazo de
  inscripción, fuente y notas); RLS exige rol TRAINER y autoría.
- El cliente puede usar una convocatoria como fecha de examen.
- Sin seed: la tabla nace vacía hasta que un entrenador publique convocatorias.

### 13. Notificaciones

- Notificaciones in-app en la tabla `notifications`.
- Contador de no leídas en la barra inferior y botón flotante.
- Marcar una o todas como leídas; borrar todas.
- Retención de 30 días.
- El envío push por FCM está esbozado en `supabase/functions/send-push-notification`, pero no está conectado al cliente (no hay registro de `fcm_token` ni SDK de Firebase). Se considera Post-MVP.

## Inventario de pantallas

| Área | Pantalla | Propósito |
|---|---|---|
| Auth | `LoginScreen` | Email/contraseña y Google. |
| Auth | `RegisterScreen` | Registro con rol y verificación de email. |
| Auth | `SelectOppositionScreen` | Elegir oposición y datos físicos. |
| Cliente | `HomeScreen` | Cuenta atrás del examen, entrenamiento del día, racha y resumen. |
| Cliente | `CalendarScreen` | Semana, creación y acceso a notas. |
| Cliente | `MonthlyCalendarScreen` | Vista mensual. |
| Cliente | `TrainingsListScreen` | Listado completo de entrenamientos. |
| Cliente | `StatsScreen` | Progreso, objetivos, gráficas e historial. |
| Cliente | `ResultHistoryScreen` | Historial paginado de resultados. |
| Cliente | `TrainingHistoryScreen` | Historial paginado de entrenamientos. |
| Cliente | `RecordResultScreen` | Registrar resultado de una prueba. |
| Cliente | `ProfileScreen` | Perfil, oposición, entrenador, grupos, ajustes. |
| Cliente | `EditProfileScreen` | Editar datos, foto, fecha de examen e información adicional. |
| Compartida | `TrainingDetailScreen` | Detalle, modo sesión, RPE, duplicado, resumen de simulacro, ejercicios, comentarios y adjuntos. |
| Compartida | `CreateFullSimulationScreen` | Crear un simulacro completo de la oposición. |
| Compartida | `FullSimulationSummaryScreen` | Resumen de aptos/suspendidos/pendientes del simulacro. |
| Compartida | `ChatScreen` | Chat directo entrenador-cliente. |
| Compartida | `OnboardingScreen` | Propuesta de valor tras el registro. |
| Compartida | `AchievementsScreen` | Logros del cliente calculados localmente. |
| Compartida | `OppositionCallsScreen` | Convocatorias: lectura para clientes, alta/borrado para entrenadores. |
| Compartida | `CreateFreeTrainingScreen` | Crear entrenamiento libre. |
| Compartida | `CreateTestSimulationScreen` | Crear simulación de prueba. |
| Compartida | `CreateNoteScreen` / `NoteDetailScreen` | Notas de calendario. |
| Entrenador | `TrainerClientsScreen` | Lista y búsqueda de clientes. |
| Entrenador | `ClientDetailScreen` | Información, pagos (placeholder) y estadísticas. |
| Entrenador | `ManageGroupsScreen` / `GroupDetailScreen` | Grupos y miembros. |
| Entrenador | `TrainingTemplatesScreen` / `TemplateDetailScreen` | Plantillas. |
| Entrenador | `CreateTrainerTrainingScreen` | Asignar entrenamiento. |
| Entrenador | `CreateGroupTestSimulationScreen` | Simulación para un grupo. |
| Entrenador | `GroupPreviewScreen` | Previsualizar grupo antes de unirse. |
| Entrenador | `TrainerInfoScreen` | Datos del entrenador y desvinculación. |
| Compartida | `NotificationsScreen` | Bandeja de notificaciones. |
| Compartida | `SettingsScreen` / `ChangePasswordScreen` / `TermsScreen` / `ContactScreen` | Ajustes y legales. |

Hay rutas legacy (`CreateTraining`, `Profile`, `ClientDashboard`, `Progress`) que redirigen o están sin implementar; no forman parte del flujo actual.

## Reglas de negocio destacadas

- Un cliente solo puede tener un entrenador y un entrenador no puede ser su propio cliente.
- Un código de invitación de entrenador es de un solo uso y caduca a los 7 días.
- Un grupo tiene un código único de 6 caracteres y un límite opcional de miembros.
- Un cliente no puede unirse dos veces al mismo grupo.
- Las notas no se completan; solo se crean, editan y eliminan.
- Las simulaciones requieren una prueba física y una oposición configurada.
- El aprobado se calcula con el criterio de género y, si existe, el tramo de edad del cliente.
- La fecha de examen es opcional, puede estar en el pasado y se puede borrar.
- Cada cliente tiene como máximo un objetivo personal por prueba; el mínimo de aprobado viene de la oposición.
- El modo sesión fija `started_at` y deja el entrenamiento en `IN_PROGRESS`; solo el cliente puede iniciarlo y marcar ejercicios.
- El RPE es opcional, de 1 a 10; las notas de sesión tienen un máximo de 500 caracteres. El entrenador puede leerlas, no editarlas.
- Duplicar: el cliente copia simulaciones como simulación y el resto como libre; el entrenador copia como asignado (o simulación si el origen lo era). Las notas no se duplican.
- Los entrenamientos completados no se pueden editar.
- Un simulacro completo es un grupo de `TEST_SIMULATION` con el mismo `simulation_group_id`; el resumen cuenta aptos/suspendidos/pendientes, sin baremo.
- El chat es 1:1 entre un entrenador y su cliente; los mensajes no se borran desde la app y el emisor no puede marcar sus propios mensajes como leídos.
- El share de progreso es texto; el CSV se comparte como texto con separador `;` (no adjunto).
- Las convocatorias no se editan: solo se crean y se borran. La RLS deja leer a cualquier autenticado y escribir solo al entrenador creador.
- Los logros se calculan en cliente; no hay tabla de logros ni notificaciones al desbloquear.
- El onboarding no se persiste: se muestra solo en el flujo de registro nuevo.

## Limitaciones conocidas (Post-MVP)

- Pagos: pestaña placeholder, sin pasarela.
- Push: función Edge y modelo de notificaciones, sin registro de token ni SDK FCM.
- Google Sign-In iOS: stub; requiere el SDK nativo y configuración de URL scheme.
- Offline: no hay base de datos local ni sincronización.
- Exportación PDF/CSV: no implementada.
- `applicationId` y bundle ID siguen siendo `com.example.oppositrack`; deben cambiarse antes de publicar.
- Tests de UI/Compose: no hay suite; los tests actuales son de dominio, datos y ViewModels.
- Chat sin realtime ni push: requiere refrescar para ver mensajes nuevos.
- Simulacro completo sin nota/baremo oficial: faltan cortes y coeficientes por convocatoria.
- Compartir progreso como texto e imagen pendiente; CSV compartido como texto, no como archivo adjunto.
- Convocatorias sin seed ni edición; dependen de que un entrenador las publique.
- Logros sin backend ni persistencia; se recalculan en cada apertura.
- Offline, widgets nativos, Health Connect/HealthKit y pagos no están implementados.
- Las migraciones de `exam_date`/`test_goals`, feedback (`rpe`, `session_notes`) y seguimiento de sesión (`started_at`, `is_completed`) están aplicadas en Supabase desde el 2026-12-02.
