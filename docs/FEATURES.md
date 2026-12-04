# Funcionalidades y flujos

> Este documento describe **lo que la app hace hoy**. Lo que falta, el orden de
ejecución y los servicios por conectar viven en [ROADMAP.md](ROADMAP.md). El
modelo de productos, precios y reglas de cobro, en
[BUSINESS_MODEL.md](BUSINESS_MODEL.md).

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

- Gestiona su lista de clientes y su calendario. El filtro por tipo
  (todos/individuales/grupos) se elige dentro del diálogo de filtros, junto a
  grupo, cliente y oposición; la cabecera del calendario solo muestra chips
  cuando hay filtros activos.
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

No hay pasarela de pago integrada. La suscripción es un campo del perfil y `canManageGroups` la usa como regla de negocio; la facturación es Post-MVP. El modelo de planes y precios está en [BUSINESS_MODEL.md](BUSINESS_MODEL.md).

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

1. El usuario se registra con email/contraseña o con Google (Android). En el registro con email debe aceptar los términos y la política de privacidad, incluido el consentimiento para tratar sus datos físicos; el timestamp queda en `user_metadata`.
2. Supabase Auth confirma el email si está activada la verificación y devuelve al usuario a la app mediante el deep link `com.oppositrack.app://auth-callback`. Lo mismo aplica a la recuperación de contraseña.
3. Un trigger de base de datos crea el perfil en `profiles` usando `name` y `role` de los metadatos.
4. El registro acepta un código de invitación opcional: 8 caracteres vinculan al cliente con un entrenador; 6 lo unen a un grupo. El código se guarda en `user_metadata.pending_invite_code`; tras confirmar el email e iniciar sesión se aplica automáticamente y se limpia.
5. Al entrar, el cliente sin oposición es enviado a seleccionar una.
6. La pantalla principal muestra pestañas distintas según el rol.

### 2. Cliente: entrenamiento diario

1. Inicio muestra la cuenta atrás hasta el examen (si está configurada), el entrenamiento de hoy, la racha de 7 días y estadísticas por tipo.
2. En el detalle, el cliente puede iniciar el **modo sesión**: cronómetro, check por ejercicio y temporizador de descanso. El inicio se guarda en `started_at` y el entrenamiento pasa a `IN_PROGRESS`, por lo que sigue apareciendo en Inicio. El orden de la pantalla es: cabecera, modo sesión, **información del entrenamiento** (fecha, estado, dificultad/categoría/duración y recuento de ejercicios), **ejercicios**, resultado y secciones sociales.
3. Al completar, se pide el **RPE (1-10)**, un **check-in de 3 toques** (sueño, dolor y energía, 1-5) y notas de sensaciones; todo es opcional, se puede saltar y añadir o editar después desde el detalle. Al guardar se envían siempre los tres valores actuales del check-in, para que editar solo el RPE no borre un check-in previo.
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
  hacia el umbral de aprobado. En pruebas de tiempo el delta usa una tolerancia
  del 0,5 % (no el 2 % general) para no ocultar mejoras de segundos en pruebas
  largas: 14:08 → 13:58 se muestra como mejora.
- Gráfica de evolución interactiva: tooltip con fecha y marca, umbral de
  aprobado diferenciado, objetivo personal opcional y vista a pantalla completa.
- Objetivo personal por prueba (`test_goals`): una marca por cliente y prueba,
  distinta del mínimo de aprobado; el entrenador puede verla pero no editarla.
- Mapa de constancia de 12 semanas basado en los resultados registrados.
- Mejor resultado, peor resultado, media, aprobados/suspendidos y tasa de aprobado.
- Tendencia: `IMPROVING`, `STABLE`, `DECLINING`, `INSUFFICIENT_DATA`.
- La tarjeta «Mejoras consecutivas» se retiró: duplicaba la información de la
  gráfica de evolución y del delta de la tarjeta. La tendencia sigue en el chip
  de cada prueba y en la gráfica.
- Historial paginado de resultados y de entrenamientos.

### 5. Entrenador: clientes e invitaciones

1. El entrenador genera un código de 8 caracteres, de un solo uso y válido 7 días.
2. Comparte el código por cualquier canal.
3. El cliente introduce el código en su perfil o en el registro.
4. Se valida que el código existe, está pendiente, no ha expirado y que el cliente no tiene entrenador.
5. Se vincula `profiles.trainer_id` y la invitación pasa a `ACCEPTED`.
6. Cliente y entrenador pueden desvincularse.
7. En la ficha del cliente, las tarjetas de **Últimos Entrenamientos** muestran una línea compacta con el check-in registrado ("Sueño 4/5 · Dolor 2/5 · Energía 3/5"); el entrenador solo lo lee, nunca lo edita. Un dolor alto (4-5) se resalta con el color de error.

### 6. Entrenador: grupos

1. El entrenador crea un grupo con nombre, descripción, límite de miembros y oposición opcional.
2. El grupo recibe un código único de 6 caracteres.
3. El cliente puede previsualizar el grupo y unirse con el código, o introducirlo en el registro.
4. El entrenador puede añadir o quitar miembros y asignar entrenamientos al grupo completo.
5. Los grupos pueden tener una oposición asociada para crear simulaciones grupales.
6. El cliente ve el código de 6 caracteres en `Mi Entrenador → Mis Grupos` y puede copiarlo con la acción "Copiar código" (confirmación "Código copiado").

### 7. Entrenador: plantillas y asignaciones

1. Crea una plantilla con nombre, categoría, dificultad, duración y ejercicios.
2. En la pestaña "Plantillas", cada tarjeta muestra un botón "Asignar" visible (y el detalle de una plantilla guardada, una acción de asignar en la barra superior). Eliminar vive en el menú de overflow y pide confirmación.
3. Asigna la plantilla a un cliente o grupo en una fecha o por semanas, o crea un entrenamiento desde cero.
4. Se crea un `TRAINER_ASSIGNED` con los ejercicios (copiados de la plantilla o definidos a mano).
5. El cliente lo ve en su calendario y lo completa. En sus tarjetas y en el detalle aparece el sello "Preparado por tu entrenador" (o "Preparado por <nombre>" si está disponible); el sello no se muestra en libres, simulaciones ni notas, ni en la vista del entrenador.
6. El entrenador puede editar o eliminar la asignación.

### 8. Chat entrenador-cliente

- Conversación directa 1:1 entre un entrenador y su cliente.
- El entrenador entra desde la ficha del cliente; el cliente desde “Mi Entrenador”.
- Mensajes de 1 a 2000 caracteres, con estado leído/no leído del destinatario.
- RLS: solo los dos participantes leen; solo el emisor inserta y solo el destinatario marca como leído.
- Los mensajes nuevos llegan por Realtime en un canal por conversación; el botón de refrescar queda como fallback. El badge de no leídos se actualiza al abrir o refrescar.

### 9. Simulacro completo

1. El cliente elige “Nueva actividad → Simulacro completo”.
2. Se cargan todas las pruebas de su oposición y se elige título y fecha.
3. Se crea un entrenamiento `TEST_SIMULATION` por prueba, unido por `simulation_group_id`.
4. El resumen muestra aptos, suspendidos y pendientes por prueba; no calcula baremo oficial.
5. Desde cada prueba se puede abrir su entrenamiento para registrar la marca.

### 10. Onboarding

- Si el registro trae código de invitación, antes del onboarding se muestra "Tu entrenador te espera" o "Tu grupo te espera", con reintento y opción de omitir.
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
- Tocar una tarjeta abre el detalle de la convocatoria y su baremo (P-13). El
  entrenador creador puede configurarlo; el resto lo lee en solo lectura.
- Sin seed: la tabla nace vacía hasta que un entrenador publique convocatorias.

### 13. Notificaciones

- Notificaciones in-app en la tabla `notifications`.
- Al pulsar una notificación se abre la pantalla asociada: entrenamiento,
  comentario, resultado o hito → detalle del entrenamiento; invitación de
  grupo → Mi Entrenador; informativas (suscripción, general) → solo se marcan
  como leídas.
- Contador de no leídas en la barra inferior y botón flotante.
- Marcar una o todas como leídas; borrar todas.
- Retención de 30 días.
- Push Android conectado: el cliente registra el token FCM en `push_tokens`, el Database Webhook inserta en `notifications` y la Edge Function `send-push-notification` envía a FCM. iOS queda pendiente de APNs y cuenta Apple. Las notificaciones en primer plano aún no se muestran.

### 14. Privacidad, exportación y borrado

- **Política de privacidad** en `PrivacyScreen` y versión pública en la Edge Function `legal`.
- **Exportación completa**: Ajustes → Privacidad y datos → Exportar mis datos. La Edge Function `export-account-data` devuelve un JSON con cuenta, perfil, entrenamientos, ejercicios, resultados, objetivos, grupos, mensajes, notificaciones, invitaciones, plantillas, comentarios, adjuntos, tokens push y convocatorias creadas.
- **Borrado de cuenta**: Ajustes → Privacidad y datos → Eliminar cuenta. Exige escribir `ELIMINAR`; la Edge Function `delete-account` borra el avatar y `auth.users`, y las FKs en cascada limpian el resto. Después se limpia la sesión local y se vuelve al login.
- **Consentimiento**: el registro exige aceptar términos y privacidad; el momento de aceptación se guarda en `auth.users.user_metadata` (`terms_accepted_at`, `privacy_accepted_at`) y se incluye en la exportación.

### 15. Revisión semanal

El entrenador da el visto bueno a cada semana del cliente y el cliente lo ve en
su Inicio. Sirve de acuse de recibo semanal, sin notas ni puntuaciones.

**Ficha del cliente (entrenador)**

- Pestaña Información → fila "Revisión semanal" dentro de la tarjeta única
  "Gestión del cliente", con la semana en curso ("Semana del 30 nov 2026") y su
  estado.
- Si está pendiente, acción "Marcar": guarda al momento y la fila pasa a
  "Revisada el 3 dic 2026".
- Si ya está revisada, acción "Desmarcar", que pide confirmación antes de
  borrar la marca (el cliente deja de verla).
- Estados cubiertos: comprobando, error de carga con "Reintentar", guardando
  (progreso en la acción) y error al guardar (texto en la fila).

**Inicio del cliente**

- Cuando la semana en curso está revisada aparece un aviso discreto
  "Tu entrenador ha revisado tu semana · Revisado el 3 dic 2026" entre la cuenta
  atrás del examen y el entrenamiento del día. Sin revisión no se muestra nada.
- El aviso se refresca al volver a Inicio (cambio de pestaña o vuelta desde otra
  pantalla) sin recargar el resto de la pantalla. Si esa carga falla se omite en
  silencio: es información secundaria y no tapa el contenido principal.

**Persistencia y fechas**

- Se guarda en `weekly_reviews` con una fila por cliente y semana ISO (lunes
  como inicio, fecha local Europe/Madrid).
- El lunes y la zona horaria los resuelve el dominio (`weekStartOf`,
  `currentWeekStart`); la UI solo pinta la fecha de `reviewedAt` en
  Europe/Madrid con formato "3 dic 2026".
- Marcar dos veces la misma semana es idempotente: actualiza la fecha y las
  notas, no duplica.

### 16. Feedback anclado

El entrenador puede comentar una sesión (`TRAINING`) o una marca
(`TEST_RESULT`) y ese comentario queda unido al dato, no solo al chat.

**Dónde se comenta**

- **Detalle del entrenamiento**: tarjeta "Comentarios" después de los
  ejercicios y del resultado, junto a las sensaciones (F-09) y los adjuntos.
  Lista autor, fecha y contenido, y ofrece campo + "Enviar" al usuario actual
  (cliente o entrenador). El comentario devuelto se añade a la lista sin
  recargar la pantalla.
- **Historial de resultados**: cada tarjeta de marca tiene "Comentar", que abre
  una hoja inferior con los comentarios de esa marca, su carga (cargando,
  vacío, error con "Reintentar") y el mismo campo + "Enviar". Funciona igual en
  la vista del cliente (`clientId` nulo) y en la del entrenador (historial de
  un cliente): el autor es siempre el usuario autenticado.
- **Inicio del cliente**: tarjeta "Feedback de tu entrenador" con los 3 últimos
  comentarios (autor, fecha, contenido y ancla). Los anclados a una sesión
  (`TRAINING`) abren su detalle; los anclados a una marca (`TEST_RESULT`) se
  muestran solo como lectura, porque no hay ruta de detalle de marca. Se coloca
  después del entrenamiento de hoy para no tapar la acción principal ni el
  aviso de revisión semanal; sin feedback no se pinta.
- El feed se carga en `loadHomeData` con
  `getRecentTrainerFeedback(clientId, limit = 3)` (comentarios de entrenador
  sobre las sesiones y marcas del cliente, del más reciente al más antiguo y
  sin los escritos por el propio cliente) y se refresca al volver a Inicio,
  igual que el aviso de revisión semanal, sin recargar el resto de la pantalla.
  Si falla se omite en silencio: es información secundaria.
- Validación en la UI: no se envía un comentario vacío, se avisa al superar los
  1000 caracteres y se conserva el texto si falla el envío.
- Contratos: `CommentRepository`, `AddCommentUseCase`,
  `AddResultCommentUseCase`, `GetCommentsForResultUseCase` y
  `GetRecentTrainerFeedbackUseCase`. El detalle de un entrenamiento carga sus
  comentarios en `Training.comments`.

**Persistencia**

- Tabla `comments` con dos anclas excluyentes: `training_id` o
  `test_result_id` (nunca ambas, nunca ninguna).
- Contenido de 1 a 1000 caracteres, validado en los casos de uso y en la app
  antes de llamar a Supabase.
- RLS: el ancla debe ser visible para leer y para insertar; solo el autor
  actualiza o borra.
- La etiqueta del ancla la resuelve el repositorio: título de la sesión o
  "nombre de prueba · marca" (p. ej. `Press banca · 45 reps`).

### 17. Solicitudes de ajuste (flujo, contrato y persistencia)

**Qué hace**

- El cliente pide un ajuste desde el detalle de un entrenamiento con el botón
  "Pedir ajuste": motivo obligatorio en chips (`AdjustmentReason.label`),
  mensaje opcional de hasta 500 caracteres con contador y envío anclado a esa
  sesión (`trainingId`). El diálogo muestra el error del caso de uso si el
  cliente no tiene entrenador. Al enviar, snackbar "Solicitud enviada a tu
  entrenador".
- Entradas del cliente: tarjeta "¿Necesitas un ajuste?" en el detalle de la
  sesión (solo si no está completada ni es una nota) e item "Mis solicitudes"
  en Perfil, dentro de la zona del entrenador.
- Entrada del entrenador: tarjeta "Solicitudes de ajuste" en el panel de
  clientes, junto a las alertas, con contador de pendientes y botón "Ver
  solicitudes". El contador se refresca al volver a la pestaña sin recargar la
  lista de clientes.
- P-11 · cada tarjeta de la cola incluye una caja "Contexto del cliente" con
  los datos de progreso que el entrenador necesita para decidir sin abrir la
  ficha. El contrato lo calcula el dominio en lote; la presentación solo lo
  formatea:
  - adherencia: "Adherencia 67% (2/3)" y barra lineal con el porcentaje;
  - RPE medio: "RPE medio 7.5", siempre con un decimal;
  - última marca: "Última marca · Flexiones" y debajo
    "45 reps · Apto · 2 dic 2026" (valor con unidad, Apto/No apto y fecha);
  - examen: "Examen en 101 días", "Examen hoy" o "Examen hace 4 días" si ya
    pasó;
  - sesión ancla: "Sesión ancla · Series 400 m" y su fecha y hora.
  Los campos null no dejan huecos: cada línea se pinta solo si hay dato y, si
  no queda ninguno, la caja no aparece. El contexto se muestra también, en
  versión compacta, en el diálogo de resolver y descartar para decidir junto a
  la nota.
- Una sola pantalla `AdjustmentRequestsScreen` (ruta
  `Screen.AdjustmentRequests`), con dos caras según el rol de la sesión:
  - Título "Solicitudes de ajuste" (entrenador). Cola de PENDING cargada con
    `GetPendingAdjustmentsWithContextUseCase`, con nombre del cliente, motivo,
    mensaje, fecha y el contexto de P-11. "Resolver" y "Descartar" abren un
    diálogo con el resumen compacto del contexto, nota opcional (máx. 500) y
    error inline; al responder, la solicitud sale de la cola y se confirma con
    un snackbar.
  - Título "Mis solicitudes" (cliente). Historial de las 20 últimas con estado
    Pendiente/Resuelta/Descartada/Cancelada, nota y fecha de resolución.
    "Cancelar solicitud" (con confirmación) solo en las pendientes.
  - Estados de carga, vacío y error con reintento comunes.
- Notificaciones: `ADJUSTMENT_REQUESTED` y `ADJUSTMENT_RESOLVED` abren
  `Screen.AdjustmentRequests`; el rol de la sesión decide si se ve la cola o
  el historial. El id de la solicitud no se usa como ancla porque la pantalla
  muestra siempre la lista completa.
- UI con tokens del tema (`Spacing`, `Sizes`, `ButtonShape`,
  `MaterialTheme.colorScheme`), targets táctiles de al menos 48 dp,
  `contentDescription` en las acciones y textos escalables.

**Contrato**

- `AdjustmentReason`: `CANT_TODAY` ("No puedo hoy"), `PAIN` ("Me duele"),
  `TOO_HARD` ("Me ha costado"), `INCREASE_LOAD` ("Subir carga") y
  `DATE_CHANGE` ("Cambio de fecha").
- `AdjustmentStatus`: `PENDING`, `RESOLVED`, `DISMISSED` y `CANCELLED`.
- `AdjustmentRequest` incluye cliente, entrenador, sesión opcional, nombre del
  cliente resuelto, motivo, mensaje, estado, nota de resolución y fechas.
- Casos de uso: `CreateAdjustmentRequestUseCase`,
  `GetPendingAdjustmentsForTrainerUseCase`, `GetAdjustmentsForClientUseCase`,
  `ResolveAdjustmentRequestUseCase` y `CancelAdjustmentRequestUseCase`.
- P-11 · `GetPendingAdjustmentsWithContextUseCase` devuelve
  `List<AdjustmentRequestWithContext>` (orden descendente por fecha de
  creación). Cada elemento envuelve la solicitud y un
  `AdjustmentRequestContext`:
  - `adherencePercent: Int?`: entrenamientos `COMPLETED` / programados en
    los últimos 14 días. El denominador son los entrenamientos con
    `scheduled_date` en `[hoy-13, hoy]`, en Europe/Madrid, excluyendo notas
    (`NOTE`) y `CANCELLED`. Redondeo entero. Null si el denominador es 0.
  - `averageRpe: Double?`: media de `rpe` de los `COMPLETED` de esa ventana
    con RPE no nulo, redondeada a 1 decimal. Null si no hay datos.
  - `lastResult: LastResultSummary?`: última marca del cliente por
    `recorded_date` con `physicalTestName`, `value`, `unit`, `passed` y
    `recordedDate`. Null si no hay marcas o la prueba ya no existe.
  - `daysToExam: Int?`: `profiles.exam_date - hoy` en Europe/Madrid. Null
    sin fecha; puede ser negativo si el examen ya pasó (la UI decide cómo
    mostrarlo).
  - `trainingTitle` / `trainingDate`: sesión ancla de la solicitud, si tiene
    `training_id`; null si no hay ancla o ya no existe.
  - `completedTrainings14d` / `scheduledTrainings14d`: numerador y
    denominador de `adherencePercent`, para que la UI pueda explicarlo.
- La cola con contexto carga en lote por cliente (perfiles, entrenamientos,
  resultados y pruebas físicas de las últimas marcas) y no hace N+1.
  `GetPendingAdjustmentsForTrainerUseCase` se mantiene por compatibilidad.

**Reglas**

- El cliente se resuelve por sesión. El entrenador destinatario se resuelve, en
  este orden, por el `trainerId` explícito del caso de uso, por el entrenador
  personal del perfil o por el entrenador del primer grupo del cliente.
- Mensaje y nota de resolución: máximo 500 caracteres. Resolver solo admite
  `RESOLVED`/`DISMISSED`; cancelar solo una solicitud propia `PENDING`.
- Crear notifica al entrenador (`ADJUSTMENT_REQUESTED`, título "Nueva solicitud
  de ajuste"); resolver notifica al cliente (`ADJUSTMENT_RESOLVED`, título "Tu
  entrenador ha respondido a tu solicitud"). El `relatedEntityId` es el id de
  la solicitud. La notificación es best-effort: si falla, la solicitud ya
  guardada sigue siendo válida. El push no se duplica: el webhook ya escucha
  los INSERT de `notifications`.

**Persistencia**

- Tabla `adjustment_requests`; migración
  `migration-2026-12-04-add-adjustment-requests.sql`, aplicada en remoto el
  2026-12-04.
- RLS: el cliente crea hacia su entrenador real y cancela lo suyo; el
  entrenador destinatario lee, resuelve y descarta.
- La migración amplía el CHECK de `notifications.type` y su política de INSERT
  para que el cliente pueda notificar a su entrenador.

### 18. Mensaje fijado (flujo, contrato y persistencia)

**Qué hace**

- El entrenador fija **un** mensaje por cliente o por grupo. El cliente lo ve
  destacado en Inicio; los miembros de un grupo ven el fijado colectivo.
- Fijar de nuevo el mismo destino **reemplaza** el contenido: no se acumulan
  mensajes ni se duplican filas.
- El cliente ve, en una sola lista, su fijado directo más los fijados de los
  grupos a los que pertenece, del más reciente al más antiguo y con el nombre
  del entrenador que lo escribió.
- El entrenador ve ese mismo conjunto en la ficha del cliente.

**Dónde se ve y se gestiona**

- **Ficha del cliente (entrenador)**, pestaña Información → fila "Mensaje
  fijado" dentro de "Gestión del cliente". Si hay fijado directo muestra el
  contenido (máx. 2 líneas) y las acciones "Editar" y el icono de desfijar;
  desfijar pide confirmación. Sin fijado directo, acción "Fijar". Los fijados de
  sus grupos se muestran debajo como tarjetas informativas ("Se gestiona en el
  detalle del grupo"): desde la ficha no se editan para no duplicar el flujo.
- **Detalle de grupo (entrenador)** → misma tarjeta "Mensaje fijado" bajo la
  información del grupo. Carga solo el fijado de ese grupo
  (`GetPinnedMessageForGroupUseCase`), permite fijarlo si no hay, editarlo o
  desfijarlo con confirmación.
- **Inicio del cliente** → tarjeta "Mensaje de tu entrenador" con el fijado
  directo como principal (`tertiaryContainer`) y, si existe, "Mensaje para tu
  grupo" (`secondaryContainer`) debajo. Muestra autor, contenido y fecha. Se
  coloca después del feedback y del entrenamiento de hoy, y no tapa la revisión
  semanal. Sin fijados no se pinta nada.
- **Formulario común** (`PinMessageDialog`): campo multilínea con etiqueta
  "Mensaje", contador "n / 500" y límite de entrada. "Guardar" se deshabilita
  con el texto vacío o mientras guarda; el diálogo muestra el error del caso de
  uso si falla y conserva el texto. Al guardar se reemplaza el fijado del mismo
  destino, sin recargar la pantalla.
- **Estados y accesibilidad**: la tarjeta del entrenador cubre comprobando,
  error de carga con "Reintentar", sin mensaje y con mensaje; los errores de
  guardar/desfijar se muestran dentro de la tarjeta. Las acciones llevan
  `contentDescription`, los botones mantienen al menos 48 dp de alto y el color
  no es el único indicador (icono + texto). Las tarjetas del cliente se anuncian
  como un único bloque con lector de pantalla.
- Los fijados de Inicio y de la ficha se refrescan al volver a la pantalla
  (`RefreshPinned`) sin recargar el resto. Si falla la carga en Inicio se omite
  en silencio: es información secundaria.

**Contrato**

- `PinnedMessage`: `id`, `trainerId`, `clientId` nullable, `groupId`
  nullable, `content`, `createdAt`, `updatedAt` y `trainerName` resuelto por
  la capa de datos. `isForGroup` indica si el destino es un grupo.
- `PinnedMessageRepository`:
  - `getForClient(clientId): Result<List<PinnedMessage>>` — fijado directo +
    fijados de los grupos del cliente.
  - `getForTrainerClient(clientId): Result<List<PinnedMessage>>` — el mismo
    conjunto para la ficha del entrenador.
  - `getForGroup(groupId): Result<PinnedMessage?>` — fijado vigente del grupo
    o null; lo usa el detalle de grupo para mostrarlo, editarlo o desfijarlo.
  - `pinForClient(clientId, content): Result<PinnedMessage>`.
  - `pinForGroup(groupId, content): Result<PinnedMessage>`.
  - `unpin(id): Result<Unit>`.
- Casos de uso (Koin, `domainModule`):
  `GetPinnedMessagesForClientUseCase`,
  `GetPinnedMessagesForTrainerClientUseCase`, `GetPinnedMessageForGroupUseCase`,
  `PinClientMessageUseCase`, `PinGroupMessageUseCase` y
  `UnpinMessageUseCase`.

**Reglas**

- El contenido se recorta y debe quedar entre 1 y 500 caracteres
  (`PinnedMessage.MAX_CONTENT_LENGTH`); vacío o demasiado largo devuelve error
  en español y no escribe nada.
- El entrenador se resuelve siempre por la sesión (`GetCurrentUserUseCase`):
  los casos de uso de escritura y de lectura de la ficha rechazan sesiones que
  no sean de entrenador. El cliente que lee Inicio se resuelve igual y debe ser
  `CLIENT`.
- Un entrenador no puede fijarse un mensaje a sí mismo.
- `unpin` exige sesión de entrenador; RLS limita el borrado al autor.
- La lectura de gestión del grupo (`GetPinnedMessageForGroupUseCase`) también
  exige sesión de entrenador y rechaza un `groupId` vacío.

**Persistencia**

- Tabla `pinned_messages` (migración
  `migration-2026-12-04-add-pinned-messages.sql`, aplicada en remoto el
  2026-12-04). El proyecto pasa a 21 tablas.
- Destino exclusivo: `num_nonnulls(client_id, group_id) = 1`. Índices únicos
  parciales por `client_id` y `group_id`, así que solo hay un fijado por
  cliente y uno por grupo. Reemplazar es un UPDATE de esa fila; si no existía,
  un INSERT.
- RLS: lee el entrenador autor, el cliente destinatario o un miembro activo del
  grupo. Solo el entrenador autor inserta, actualiza y borra, y solo sobre un
  cliente suyo (personal o de grupo) o un grupo suyo.
- `trainerName` se resuelve en lote contra `profiles`, sin N+1; si esa
  consulta falla, la lista sigue siendo válida con el nombre a null.

### 19. Plan inverso desde la fecha de examen

**Estado**

- P-09 está implementado de punta a punta en la vista del entrenador: la ficha
  del cliente muestra el plan activo o el botón para generar uno, y un editor
  permite ajustar las semanas. La generación deja un borrador editable y no lo
  publica.
- P-10 está implementado en la UI: el editor publica y despublica el plan con
  confirmación, deja el plan publicado en solo lectura y el Inicio del cliente
  pinta la tarjeta "Semana X de Y · preparada por [entrenador]" con la semana
  en curso. Queda pendiente la validación visual en emulador antes de marcar
  P-10 en el ROADMAP.

**Flujo en la app**

- **Entrada en la ficha del cliente** (`ClientDetailScreen`, pestaña
  Información): fila "Plan de entrenamiento" dentro de la tarjeta "Gestión del
  cliente", con cuatro estados:
  - comprobando, con indicador de carga;
  - error con "Reintentar";
  - sin plan: "Sin plan · genera un borrador desde su examen" y acción
    "Generar";
  - con plan: nombre, semanas y estado ("Borrador"/"Publicado"/"Archivado"),
    con acción "Abrir".
  La fila comparte tarjeta con la revisión semanal y el mensaje fijado para no
  acumular tres tarjetas grandes. La ficha refresca el plan al volver del editor.
- **Generar plan** (`GeneratePlanDialog`): fecha de examen (precargada del
  perfil del cliente; obligatoria), inicio (lunes de la semana actual por
  defecto; al elegir otro día se ajusta al lunes), duración automática o manual
  entre 4 y 24 semanas, y sesiones por semana entre 1 y 7 (por defecto 3).
  Antes de generar muestra un resumen con el rango del plan, las semanas, las
  sesiones y el examen. Los errores del caso de uso (examen pasado, examen no
  posterior al inicio, plan existente) se muestran dentro del diálogo sin
  cerrarlo. Al crear el borrador se abre el editor.
- **Editor del plan** (`TrainingPlanScreen`, ruta `TrainingPlan(clientId)`):
  cabecera con nombre, estado, rango y examen; lista de semanas con número y
  fecha de inicio. Cada semana se edita de forma independiente:
  - chips de bloque BASE/BUILD/PEAK/TAPER/EXAM;
  - foco y notas editables (un texto en blanco se guarda como `null`);
  - plantillas asignadas, con nombre resuelto contra las plantillas del
    entrenador;
  - "Guardar semana" solo se activa si hay cambios; el guardado tiene su propio
    estado de carga y error, y confirma con un snackbar.
  "Cambiar plantillas" abre un selector con las plantillas del entrenador,
  máximo 7 y sin duplicados; vaciar la selección deja la semana sin plantillas.
  "Eliminar borrador" pide confirmación, solo aparece en `DRAFT` y al terminar
  vuelve a la ficha.
- **Publicar y despublicar** (P-10): la cabecera del editor muestra la
  insignia de estado y un aviso explícito ("el cliente todavía no puede verlo"
  en `DRAFT`, "el cliente ya puede verlo. Despublica para editar" en
  `PUBLISHED`). El botón "Publicar plan" (o "Despublicar plan") pide
  confirmación en un diálogo, muestra progreso mientras llama al caso de uso y,
  si falla, deja el mensaje dentro del diálogo para reintentar sin perder el
  contexto. Los cambios sin guardar no se publican: el diálogo recuerda
  guardar cada semana antes de publicar.
- Un plan `PUBLISHED` es de solo lectura en el editor: chips de bloque, foco,
  notas, selector de plantillas y "Guardar semana" quedan deshabilitados, y el
  ViewModel ignora cualquier evento de edición hasta despublicarlo. Solo el
  borrador ofrece "Eliminar borrador".
- La pantalla cubre carga, error con reintento y vacío (sin plan activo). Las
  acciones de semanas y plantillas no bloquean la lista: cada tarjeta muestra
  su error y conserva lo escrito.
- **Inicio del cliente** (P-10): `HomeViewModel` carga
  `GetPublishedPlanForClientUseCase.Params(userId)` junto al resto de Inicio.
  Sin plan publicado (o con un borrador) no se pinta nada: la tarjeta es
  opcional y no añade un estado vacío. Con plan publicado se muestra "Plan de
  entrenamiento" y:
  - **Semana X de Y · preparada por [trainerName]** cuando el plan está en
    curso. X sale de comparar el lunes de hoy (`currentWeekStart()`) con el
    `weekStart` de cada semana; Y es el total de semanas. Se añaden el bloque,
    el foco y el número de sesiones (plantillas) de la semana actual.
  - **"Empieza el [fecha]"** si hoy es anterior al inicio del plan.
  - **"Plan finalizado"** si hoy es posterior a la fecha de examen.
  La tarjeta se pinta después de la revisión semanal, el entrenamiento de hoy,
  el feedback del entrenador y el mensaje fijado, para no tapar ninguna acción
  principal. Se refresca al volver a Inicio sin recargar toda la pantalla.
  Se mantiene compacta: no hay pantalla "ver plan completo" en esta iteración.

**Qué hace el contrato**

- `GeneratePlanDraftUseCase.Params(clientId, examDate, startDate =
  currentWeekStart(), totalWeeks = null, sessionsPerWeek = 3)`:
  - exige sesión de entrenador, cliente suyo (personal o de grupo) y
    `examDate > startDate`; una fecha de examen pasada devuelve error;
  - si `totalWeeks` es null calcula `ceil(días/7)` y lo clampa a 4..24; si se
    indica, debe estar en 4..24;
  - la semana que contiene el examen es `EXAM` y la anterior `TAPER`. El resto
    se reparte 40% `BASE`, 30% `BUILD`, 20% `PEAK` y 10% `TAPER`, con un
    mínimo de una semana `TAPER` y relleno cronológico BASE → BUILD → PEAK;
  - asigna `sessionsPerWeek` plantillas por semana ciclando la lista del
    entrenador; sin plantillas crea las semanas vacías y no falla;
  - el plan se crea en `DRAFT` con nombre "Plan hacia dd/MM/yyyy".
- `GetActivePlanUseCase.Params(clientId)`, `UpdatePlanWeekUseCase.Params(
  weekId, block, focus?, notes?)`, `SetWeekTemplatesUseCase.Params(weekId,
  templateIds)` (máximo 7, sin duplicados) y `DeletePlanDraftUseCase.Params(
  planId)` (solo `DRAFT`).
- `PublishPlanUseCase.Params(planId)`: exige sesión de entrenador y delega en
  un update atómico que solo acepta `DRAFT`; deja el plan en `PUBLISHED`.
- `UnpublishPlanUseCase.Params(planId)`: exige sesión de entrenador y solo
  acepta `PUBLISHED`; devuelve el plan a `DRAFT` para editarlo.
- `GetPublishedPlanForClientUseCase.Params(clientId)`: exige sesión de
  cliente y que `clientId` sea el propio; devuelve el plan `PUBLISHED` con
  semanas, plantillas y `trainerName`, o `null` si no hay plan publicado.
- Modelo: `TrainingPlan` con `weeks: List<PlanWeek>` y
  `trainerName: String?` (resuelto por la capa de datos); `PlanWeek` con
  `block: TrainingBlock` y `templates`; `PlanWeekTemplate` con
  `templateId` nullable y `sortOrder`. Enums `PlanStatus` y
  `TrainingBlock` con etiquetas en español (`displayName()`).
- Repositorio: `TrainingPlanRepository.getActivePlan`, `getPublishedPlanForClient`,
  `createDraft`, `updateWeek`, `setWeekTemplates`, `deleteDraft`,
  `publish` y `unpublish`. Koin registra el repositorio y los ocho casos de
  uso.

**Persistencia**

- Tablas `training_plans`, `plan_weeks` y `plan_week_templates`; migración
  `migration-2026-12-04-add-training-plans.sql`, aplicada en remoto el
  2026-12-04. El proyecto pasa a 24 tablas.
- Un plan activo por cliente (`DRAFT`/`PUBLISHED`); `ARCHIVED` queda como
  histórico. `plan_weeks` es única por `(plan_id, week_number)` y
  `plan_week_templates` por `(plan_week_id, sort_order)`.
- Si la plantilla original se borra, `plan_week_templates.template_id` pasa a
  null y se conserva el hueco de la sesión.
- RLS: el entrenador autor lee y escribe el plan; el cliente solo lee el plan
  `PUBLISHED`. Semanas y plantillas heredan la autorización del plan.
- **Publicación (P-10):** el estado se cambia con un update filtrado por el
  estado de origen (`DRAFT` → `PUBLISHED` y `PUBLISHED` → `DRAFT`), así
  que un estado inválido no toca la fila. El trigger de `updated_at` refresca
  la marca. `getPublishedPlanForClient` filtra explícitamente por
  `PUBLISHED`: un borrador no se devuelve ni siquiera al entrenador.
- `trainerName` se resuelve contra `profiles` en la lectura del plan con una
  sola consulta; si falla, queda `null` y el plan sigue siendo válido.
- No hay migración nueva para P-10: usa `training_plans`, `plan_weeks` y
  `plan_week_templates` con la RLS ya aplicada el 2026-12-04.
- Tests de dominio con fakes in-memory: semanas y bloques, clamp 4..24, examen
  pasado, cliente ajeno, plantillas cicladas, edición de semana, reemplazo de
  plantillas, borrado de borradores, publicar/despublicar, estados inválidos,
  cliente ve el plan publicado, cliente no ve el borrador y `trainerName`.
- Tests de ViewModel con los mismos fakes: generación (automática y manual),
  examen pasado, examen no posterior al inicio, plan existente, límites de
  sesiones, precarga del examen, carga del plan, edición y guardado por semana,
  error de guardado, selector de plantillas (límite de 7 y duplicados),
  borrado del borrador y errores de carga/borrado. Para P-10: publicar pide
  confirmación y deja el plan en `PUBLISHED`, error al publicar mantiene el
  diálogo y el borrador, un plan publicado se carga de solo lectura y no acepta
  ediciones, despublicar lo devuelve a `DRAFT` y un error al despublicar lo
  deja publicado. En Inicio: semana actual correcta, sin plan, borrador oculto,
  antes del inicio, después del examen, error de carga sin romper Inicio y
  refresco al volver tras publicar.

### 20. Asignación masiva por semanas y duplicado de semana

**Estado**

- P-12 está implementado en dominio, datos, contrato y UI. No hay migración
  SQL: se reutilizan `trainings` y `training_exercises`.
- La asignación de una sola fecha (`AssignTemplateUseCase`) se mantiene sin
  cambios de contrato y sigue disponible en la misma pantalla. La asignación
  por semanas la envuelve y el duplicado usa una inserción en lote nueva.

**Flujo implementado (UI)**

- Entrada: pestaña "Plantillas" del entrenador (`TrainingTemplatesScreen`) →
  botón "Asignar" de la tarjeta, o acción "Asignar a clientes o grupos" del
  detalle de una plantilla guardada → `AssignTemplateScreen`
  (`presentation/template/assign/`). El listado de plantillas del calendario
  (`TemplateListScreen`) también ofrece "Asignar" en cada tarjeta.
- La pantalla abre en el modo "Una fecha" de siempre: fecha y hora, clientes
  y/o grupos, notas y "Asignar entrenamiento". Al terminar vuelve atrás.
- El selector segmentado "Repetir por semanas" cambia al modo P-12, con la
  misma lista de destinatarios y notas:
  - fecha de inicio (por defecto el lunes de la semana actual);
  - chips 1..12 para el número de semanas;
  - chips L-M-X-J-V-S-D para los días (con descripción accesible completa);
  - hora de inicio (por defecto 18:00).
- Resumen en vivo bajo el formulario: "12 sesiones en 4 semanas: 30 nov, 2 dic,
  4 dic…". El cálculo es local (`weekSchedule`) y replica la regla del caso de
  uso; un test comprueba que coincide con `Summary.dates`.
- Validación inline junto al campo que falla: sin destinatarios, sin días,
  semanas fuera de 1..12 y sin fecha de inicio. Los errores de red o de sesión
  se muestran al final del formulario.
- Al confirmar se llama a `AssignTemplateForWeeksUseCase` con el `trainerId`
  de la sesión y, al terminar, un diálogo resume lo ocurrido: entrenamientos
  creados, fechas fallidas ("No se pudieron asignar: 2 dic, 4 dic") y el resto
  de fechas programadas. "Hecho" cierra la pantalla.
- Si la fecha de inicio no es lunes, la pantalla avisa de que la semana
  empieza el lunes y de que los días anteriores no se asignan (misma regla que
  el caso de uso).
- Duplicado: en `GroupDetailScreen`, tarjeta "Duplicar la semana anterior"
  con el rango origen → destino ("De la semana del 30 nov – 6 dic a la del
  7 – 13 dic"). El diálogo de confirmación repite el sentido de la copia y llama a
  `DuplicateGroupWeekUseCase`; la cabecera muestra progreso y el error se
  queda dentro del diálogo. Al terminar, snackbar con "Se han duplicado N
  entrenamientos…" (o "No había entrenamientos que duplicar…"), se cierra el
  diálogo y la vista se refresca sin tapar el contenido con el loader.

**Contrato**

- `AssignTemplateForWeeksUseCase.Params(templateId, trainerId, groupIds?,
  clientIds?, startDate, weeks, daysOfWeek, hour = 18, minute = 0,
  notes?)`. Valida sesión de entrenador (y que `trainerId` coincida),
  destinatarios, `weeks` 1..12, días no vacíos, hora 0..23 y minuto 0..59.
  Devuelve `Summary(createdCount, dates, failedDates)`.
- Fechas: lunes de `startDate` (`weekStartOf`) + desplazamiento ISO del día
  + 7 días por semana. Se descartan las anteriores a `startDate`; la hora se
  interpreta en `Europe/Madrid` (CET/CEST incluidos).
- Cada fecha delega en `AssignTemplateUseCase`. Un fallo se acumula en
  `failedDates` y no cancela el resto. El repositorio inserta en lote todos
  los destinatarios de una fecha, así que el coste es O(fechas), no
  O(fechas × clientes).
- `DuplicateGroupWeekUseCase.Params(groupId, sourceWeekStart,
  targetWeekStart = sourceWeekStart + 7 días)`. Exige sesión de entrenador y
  que el grupo sea suyo. Carga los entrenamientos del grupo en
  `[sourceWeekStart, sourceWeekStart + 7)` con sus ejercicios y crea copias
  desplazadas, manteniendo la hora local, cliente, grupo, plantilla, título,
  descripción, dificultad, duración y ejercicios. Las copias nacen
  `SCHEDULED` y sin RPE, notas de sesión, check-in, comentarios, adjuntos,
  resultados, color ni `simulation_group_id`. Las notas (`NOTE`) no se
  duplican. Semana vacía → 0.
- Repositorio: `TrainingRepository.getTrainingsForGroupInRange(groupId,
  start, endExclusive)` y `createTrainingsBatch(List<NewTraining>)`.
  `NewTraining` es el modelo de entrada del lote. La inserción es todo o
  nada y no envía notificaciones.
- `TrainingTemplateRepository.assignTemplate` conserva ahora el
  `group_id` de cada miembro y copia dificultad, categoría y duración de la
  plantilla; es lo que permite que el duplicado de semana encuentre y
  reproduzca los entrenamientos asignados por grupo.

**Persistencia**

- Sin tablas nuevas ni migración. `group_id` ya existe en `trainings`. El
  duplicado no copia comentarios, adjuntos ni `test_results`, porque viven en
  tablas aparte y nunca se insertan.
- RLS se mantiene: el entrenador solo puede leer y escribir entrenamientos de
  sus clientes/grupos; el lote no relaja ninguna política.

**Tests**

- Dominio con fakes in-memory: 4 semanas × 3 días = 12 fechas cruzando mes y
  año, descarte de fechas anteriores al inicio, hora local en invierno y
  verano, días vacíos, semanas fuera de rango, destinatarios vacíos,
  `trainerId` ajeno/sin sesión, grupo con varios miembros y fallo parcial que
  conserva el resto de fechas.
- Duplicado: 3 entrenamientos con ejercicios, fechas +7 y misma hora local,
  grupo/cliente/plantilla preservados, estado y feedback limpios, cambio de
  hora (CEST → CET), semana vacía, grupo ajeno, sesión no entrenadora y error
  del lote sin copias parciales.
- ViewModel con fakes in-memory (`AssignTemplateViewModelTest`, 8 casos):
  carga de plantilla, destinatarios y lunes por defecto; repetición por
  semanas (2 semanas × L/X) que crea una sesión por fecha, usa las 18:00
  locales, coincide con el resumen y termina en el diálogo; inicio en
  miércoles que descarta el lunes anterior; días vacíos, semanas fuera de
  rango y sin destinatarios con error inline sin llamar al caso de uso; fallo
  parcial que conserva las demás fechas; y la asignación de una sola fecha
  sigue funcionando.
- `GroupDetailDuplicateWeekViewModelTest` (4 casos): duplicado con snackbar
  y refresco, semana vacía sin error ni inserciones, error del lote que
  mantiene el diálogo con el mensaje y cierre del diálogo que limpia el error.
  La semana actual se inyecta con un proveedor fijo, sin depender del reloj.

### 21. Convocatoria con cortes y coeficientes (P-13)

**Estado**

- Backend, contrato de dominio y UI listos. La nota estimada y los puntos que
  faltan se apoyan en este baremo y se documentan en el apartado 22 (P-14).
- El entrenador creador configura el baremo de su convocatoria; el cliente
  puede leerlo. No se inventan cortes: si falta una fila aplicable, la
  resolución devuelve `null`.

**Flujo de UI**

- Desde la lista de convocatorias (`OppositionCallsScreen`) se toca una
  tarjeta para abrir `Screen.OppositionCallDetail(callId)`. La tarjeta muestra
  «Ver detalle y baremo» y conserva el alta y el borrado que ya existían.
- El detalle enseña título, fecha, cuenta atrás, plazo de inscripción, enlace
  a la fuente y notas. La sección «Baremo» agrupa las bandas por prueba y
  muestra género, tramo de edad, corte con su unidad, coeficiente, máximo de
  puntos y fuente/fecha.
- El cliente y cualquier entrenador que no sea el creador ven el baremo en
  solo lectura. El creador ve «Configurar baremo».
- El editor trabaja sobre un borrador: lista de bandas con editar y eliminar,
  «Añadir banda» y un formulario con prueba de la oposición, género
  (`Todos`/`Mujeres`/`Hombres`), edades opcionales, corte, coeficiente, máximo
  opcional, fuente y fecha de la fuente.
- Validación inline: prueba obligatoria, edades numéricas y `min <= max`,
  corte y coeficiente obligatorios y no negativos, máximo mayor que cero si se
  informa y sin duplicados por `(prueba, género, edad mínima, edad máxima)`.
  Los errores del caso de uso se muestran encima de la lista sin cerrar el
  editor.
- «Guardar baremo» reemplaza el baremo completo y vuelve al detalle con un
  snackbar de confirmación. Si el borrador está vacío se pide confirmación
  porque deja la convocatoria sin cortes.
- Estados cubiertos: carga del detalle, carga del baremo, error con reintento,
  convocatoria inexistente, baremo vacío y oposición sin pruebas físicas (se
  avisa y se bloquea «Añadir banda»).
- En Android, el gesto de volver cierra el editor antes que la pantalla; el
  botón de la barra superior hace lo mismo en ambas plataformas.

**Modelo**

- `CallScore`: `id`, `callId`, `physicalTestId`, `gender`
  (`ScoreGender.MALE`/`FEMALE`/`ALL`), `ageMin`, `ageMax`, `cutValue`,
  `coefficient`, `maxPoints`, `source`, `sourceDate` y timestamps.
  `isAllAges` indica que la fila no restringe por edad.
- `ScoreGender`: `MALE`, `FEMALE` y `ALL`. `ALL` es respaldo: nunca
  compite con una fila del género exacto.
- Helper puro `resolveScoreFor(scores, physicalTestId, gender, age)`:
  1. filtra por prueba;
  2. si hay filas del género exacto, ignora las `ALL`; si no, usa las `ALL`;
  3. con edad conocida prefiere la banda que la contiene, y entre varias la de
     menor amplitud (extremos abiertos = infinito; en empate, la que tenga más
     límites definidos);
  4. si ninguna banda contiene la edad, usa la fila sin restricción de edad;
     con edad desconocida solo compiten las filas sin restricción;
  5. sin fila aplicable devuelve `null`.

**Contrato**

- `CallScoringRepository`:
  - `getForCall(callId): Result<List<CallScore>>`.
  - `replaceForCall(callId, scores): Result<List<CallScore>>`: borra el
    baremo anterior e inserta en lote. Sin transacción entre delete e insert.
  - `getForCalls(callIds): Result<Map<String, List<CallScore>>>`: lote para
    P-14; cada id solicitado aparece, con lista vacía si no tiene filas.
- `OppositionCallRepository.getCallById(callId): Result<OppositionCall?>`
  para que el caso de uso compruebe la autoría antes de escribir.
- Casos de uso (Koin, `callsModule`):
  - `GetCallScoringUseCase.Params(callId)`.
  - `SaveCallScoringUseCase.Params(callId, scores)`.
  - `GetApplicableCallScoreUseCase.Params(callId, physicalTestId, gender,
    age)`, que aplica `resolveScoreFor` y devuelve `CallScore?`.

**Reglas de guardado**

- Sesión obligatoria y rol `TRAINER`; la convocatoria debe existir y su
  `createdBy` debe ser el usuario de la sesión.
- Máximo 200 filas por convocatoria.
- Cada `physicalTestId` debe pertenecer a la oposición de la convocatoria.
- `ageMin <= ageMax` y edades no negativas; `cutValue >= 0`;
  `coefficient >= 0`; `maxPoints > 0` si existe.
- Sin duplicados por `(physicalTestId, gender, ageMin, ageMax)`.
- El `source` se recorta y un texto vacío queda `null`.
- El reemplazo es completo: guardar con lista vacía deja la convocatoria sin
  baremo.

**Persistencia y RLS**

- Tabla `opposition_call_scores` (migración
  `migration-2026-12-04-add-call-scoring.sql`, aplicada en remoto el
  2026-12-04). El proyecto pasa a 25 tablas.
- `SELECT` para cualquier autenticado; `INSERT`/`UPDATE`/`DELETE` solo si
  existe `opposition_calls` con `id = call_id` y `created_by = auth.uid()`.
- Checks de tabla como última barrera para género, rango de edad, corte y
  coeficiente no negativos y `max_points > 0`.

**Tests**

- Dominio con fakes in-memory: guardar, reemplazar, vaciar, sesión de cliente,
  sin sesión, entrenador que no creó la convocatoria, convocatoria inexistente,
  prueba de otra oposición, duplicados, rango de edad invertido, corte o
  coeficiente negativos, máximo de puntos no positivo, más de 200 filas y get
  como entrenador y como cliente.
- ViewModel con fakes in-memory (`OppositionCallDetailViewModelTest`, 11
  casos): carga del detalle, pruebas y baremo del creador; cliente en solo
  lectura sin acceso al editor; convocatoria inexistente; error de lectura del
  baremo con reintento; alta de banda y guardado completo; duplicado inline;
  validación de edades y campos obligatorios; edición conservando el id;
  borrado de una banda antes de guardar; error del caso de uso que mantiene el
  editor y el borrador; y oposición sin pruebas que bloquea «Añadir banda».
- Resolución: género exacto frente a `ALL`, banda más específica, banda
  abierta, respaldo sin edad, `null` sin coincidencia y edad desconocida.
- La RLS real no se testea con fakes; se verificó en remoto con consultas a
  `pg_policies`, `pg_constraint` y `pg_indexes`.

### 22. Nota estimada y puntos que faltan (P-14)

**Estado**

- Backend, modelo, contrato de dominio y UI listos. La nota se pinta en el
  resumen del simulacro (`FullSimulationSummaryScreen`) junto al resumen F-04.
- Sin migración SQL: reutiliza `opposition_call_scores` (P-13), `trainings`,
  `test_results` y `physical_tests`.
- Solo cálculo para el usuario en sesión. Ver la nota de un cliente desde el
  entrenador exigiría ampliar `Params` con un `clientId` explícito.

**Flujo de UI**

- `FullSimulationSummaryViewModel` carga en paralelo el resumen F-04 y la nota
  con el mismo `simulationGroupId`. La nota es información secundaria: su
  carga y su error viven en `isScoreLoading` y `scoreError`, y un fallo del
  cálculo no oculta ni invalida el resumen de aptos/suspendidos/pendientes.
- La tarjeta «Nota estimada» va entre la cabecera y los contadores:
  - Con `estimatedGrade`: nota en grande `X,X/10`, puntos totales
    (`36 de 40 puntos`), delta al corte con signo (`+2 puntos sobre el
    corte`), puntos que faltan en rojo y la prueba que más penaliza.
  - Sin nota pero con `hasScoring`: «Aún sin nota», total de puntos, delta y
    puntos que faltan, con el aviso «Completa todas las pruebas para la nota».
  - Sin baremo (`hasScoring=false`): «Sin baremo de convocatoria», explicación,
    conteo de aptas/no aptas/pendientes y ninguna cifra de puntos inventada.
  - `callTitle` aparece como subtítulo de la tarjeta cuando hay convocatoria.
- Si la nota falla, la tarjeta se sustituye por un error con «Reintentar» que
  vuelve a lanzar solo las dos cargas; mientras refresca con datos previos se
  muestra un indicador pequeño en la cabecera de la tarjeta.
- El desglose por prueba usa `TestScoreBreakdown`: nombre, chip de estado
  (Pendiente / Sin baremo / Apto / No apto), línea `Marca … · Corte …`, línea
  de puntos y distancia al corte, y «Abrir» para ir al entrenamiento. La prueba
  de `worstTest` se marca con «La prueba que más te penaliza».
  - Con baremo: `+20 pts de 30 · 10s más rápido que el corte`.
  - Sin baremo: `Apto · 10 m por debajo del corte`, sin puntos.
  - Pendiente: `Sin marca todavía · Corte 10 reps`, sin resultado.
- Si la nota aún no ha cargado o ha fallado, la tarjeta de pruebas cae a las
  filas simples de F-04 (marca y apto/no apto), sin bloquear la pantalla.
- La nota pie de página distingue tres casos: nota orientativa con baremo, modo
  apto/no apto sin baremo y cálculo pendiente.

**Entrada y resolución de la convocatoria**

- `GetSimulationScoreUseCase.Params(simulationGroupId, callId = null)`.
- Carga los entrenamientos del grupo del cliente de la sesión (consulta básica),
  sus resultados por `training_id` en lote y las pruebas físicas implicadas en
  lote.
- Con `callId` explícito usa esa convocatoria; si no existe, devuelve error.
- Sin `callId` usa la primera convocatoria futura de la oposición del cliente
  (fecha local de hoy). Sin oposición o sin convocatorias, modo sin baremo.
- La banda de género y edad se resuelve con `resolveScoreFor` de P-13. Si falta
  género se usa `ALL`; si falta edad solo compiten las filas sin tramo de edad.
  No se inventa una banda.

**Modelo**

- `SimulationScore`: `estimatedGrade`, `totalPoints`, `totalMaxPoints`,
  `deltaToCut`, `pointsMissing`, `worstTest`, `tests`, `hasScoring`,
  `pendingTests`, `unscoredTests`, `callId`, `callTitle`. Derivadas:
  `isComplete`, `passedCount` y `failedCount`.
- `TestScoreBreakdown`: `physicalTestId`, `trainingId`, `testName`, `unit`,
  `rawValue`, `cutValue`, `coefficient`, `maxPoints`, `points`, `passed`,
  `rawDistanceToCut`, `isEliminatory` y `status`.
- `TestScoreStatus`: `SCORED`, `PENDING` y `UNSCORED`. Precedencia: sin marca
  → `PENDING`; con marca pero sin baremo → `UNSCORED`; con marca y baremo →
  `SCORED`.

**Fórmula**

- `TIME` (menor es mejor): `points = (cutValue - value) * coefficient`.
- Resto de unidades (mayor es mejor):
  `points = (value - cutValue) * coefficient`.
- Si hay `maxPoints`, se recorta por arriba: `points = min(points, maxPoints)`.
  Los puntos negativos se conservan: el corte son 0 puntos, no un mínimo.
- `deltaToCut = totalPoints` (0 = corte; positivo por encima, negativo por
  debajo). `pointsMissing = max(0, -totalPoints)`.
- `estimatedGrade = sum(points) / sum(maxPoints) * 10`, redondeada a 1 decimal
  y limitada a 0..10. **Solo se publica con el simulacro completo** (todas las
  pruebas con marca y baremo) y con `maxPoints` en todas: normalizar sobre un
  subconjunto daría una nota que no existe. Con datos parciales se muestran
  puntos, delta y distancia.
- `worstTest` = prueba puntuada de menor ratio `points/maxPoints`; si el baremo
  no define máximo, la de menos puntos.
- `rawDistanceToCut` va en unidades de la prueba: `cut - value` en `TIME` y
  `value - cut` en el resto. Positivo = por encima del corte.

**Fallback sin baremo**

- `hasScoring = false`, `estimatedGrade = null`, `totalPoints = 0`,
  `deltaToCut = 0`, `pointsMissing = 0` y `worstTest = null`.
- Cada prueba muestra `passed` (del `TestResult` ya registrado) y
  `rawDistanceToCut` calculado con el `PassingCriteria` de género/edad y la
  unidad: en `TIME` el corte es `maxValue`; en el resto, `minValue`. Sin
  criterio aplicable, la distancia queda `null`.
- `cutValue` se rellena con ese corte genérico, pero `coefficient` y `points`
  quedan `null`: la UI no debe pintar puntos que no existen.

**Contrato**

```
GetSimulationScoreUseCase.Params(simulationGroupId: String, callId: String? = null)
GetSimulationScoreUseCase(...): Result<SimulationScore>
```

Dependencias: `GetCurrentUserUseCase`, `TrainingRepository`,
`TestResultRepository`, `OppositionRepository`,
`OppositionCallRepository` y `CallScoringRepository`. Registrado en Koin
(`simulationModule`).

**Errores**

- Simulacro vacío o inexistente → «No se encontro el simulacro».
- Sin sesión → «No se pudo cargar la nota: inicia sesion de nuevo».
- Convocatoria explícita inexistente → «No se encontro la convocatoria solicitada».
- Fallo de lectura de resultados, pruebas físicas, convocatorias o baremo →
  error con mensaje en español; no se degrada a pendiente para no inventar.

**Tests**

- Dominio con fakes in-memory (`SimulationScoreUseCaseTest`, 25 casos):
  fórmula en `TIME` y repeticiones, puntos negativos, tope por `maxPoints`,
  nota normalizada completa (9.0), nota `null` con pendientes o sin máximo,
  clamp 0..10, peor prueba por ratio y por puntos, pendientes, prueba sin
  baremo con distancia genérica, fallback completo apto/no apto, elección de la
  primera convocatoria futura, `callId` explícito en el pasado, ausencia de
  oposición/convocatorias, banda de género/edad, género ausente, edad ausente,
  grupo inexistente, sin sesión, convocatoria inexistente y errores de lectura.
- ViewModel con fakes in-memory (`FullSimulationSummaryViewModelTest`, 5
  casos): nota completa junto al resumen, simulacro parcial con puntos sin nota,
  modo sin baremo con apto/no apto y distancia genérica, fallo de la nota que
  mantiene el resumen y se reintenta, y fallo del resumen que no borra la nota
  ya cargada. Los casos de uso reales se montan sobre los fakes de repositorio.
- Formato puro (`FullSimulationFormatTest`): nota con coma, puntos y delta con
  signo, puntos que faltan, distancia al corte según unidad, y etiquetas de
  marca/resultado que no pintan puntos en pruebas pendientes o sin baremo.

### 23. Informe post-simulacro con prioridades (P-15)

**Estado**

- Backend, migración, modelo, contrato de dominio y UI listos.
- El entrenador genera el informe de un simulacro de un cliente suyo, lo firma
  y convierte cada prioridad en un entrenamiento con un toque. El cliente solo
  puede leer el informe cuando está firmado.
- Sin tablas nuevas de simulacro: se reutiliza `trainings.simulation_group_id`
  y la nota P-14.

**Modelo**

- `SimulationReport`: `id`, `simulationGroupId`, `clientId`, `trainerId`,
  `callId?`, `status`, `priorities`, `createdAt`, `signedAt?`, `signedBy?`.
- `SimulationPriority`: `id`, `reportId`, `physicalTestId`, `title`, `reason`,
  `suggestedAction`, `targetValue?`, `sortOrder`, `convertedTrainingId?`.
- `SimulationReportStatus`: `DRAFT` y `SIGNED`. Derivadas `isSigned` e
  `isConverted`.

**Contrato**

```
GenerateSimulationReportUseCase.Params(simulationGroupId: String)
GetSimulationReportUseCase.Params(simulationGroupId: String)
SignSimulationReportUseCase.Params(reportId: String)
ConvertPriorityToTrainingUseCase.Params(
    priorityId: String,
    scheduledDate: LocalDate = nextMonday(),
    hour: Int = 18
)
```

- `SimulationReportRepository`:
  - `getForSimulation(simulationGroupId): Result<SimulationReport?>`.
  - `getById(reportId): Result<SimulationReport?>` y
    `getPriorityById(priorityId): Result<SimulationPriority?>` para validar la
    autoría antes de firmar o convertir.
  - `create(report): Result<SimulationReport>`.
  - `sign(reportId): Result<SimulationReport>`.
  - `markPriorityConverted(priorityId, trainingId): Result<SimulationPriority>`.
- `GetSimulationScoreUseCase` conserva su contrato P-14 y expone
  `executeForUser(simulationGroupId, user, callId = null)` para calcular la
  nota de un cliente ya resuelto. El caso de uso del informe valida antes que
  el cliente es del entrenador (personal o de grupo); así la UI P-14 no cambia.
- Todo registrado en Koin (`simulationModule`), junto al repositorio.

**UI en el resumen (extiende F-04)**

- Pantalla `FullSimulationSummaryScreen` y `FullSimulationSummaryViewModel`,
  más la tarjeta `SimulationReportSection`. La nota P-14 sigue arriba y el
  informe va justo debajo, antes de contadores y pruebas.
- Contexto antes de cargar:
  - el ViewModel resuelve la sesión (`GetCurrentUserUseCase`) para saber si es
    entrenador o cliente;
  - el cliente del simulacro sale del **primer entrenamiento del grupo**
    (`TrainingRepository.getTrainingsForSimulationGroup`). El `clientId` de la
    ruta queda como respaldo si esa consulta falla o viene vacía;
  - si es el entrenador, carga el `User` del cliente (`getUserById`) y calcula
    la nota con `GetSimulationScoreUseCase.executeForUser`. El cliente calcula
    la suya con su propia sesión.
- Tres cargas independientes con estado propio: resumen (F-04), nota (P-14) e
  informe (P-15). Un fallo del informe solo pinta un error en su tarjeta con
  «Reintentar» (`RetryReport`); no toca resumen ni nota.
- Entrenador:
  - sin informe → texto explicativo y botón «Generar informe post-simulacro»
    (`GenerateReport`), con progreso y error aislados;
  - borrador → lista de hasta dos prioridades (posición, título, motivo, acción
    sugerida y objetivo con la unidad real de la prueba tomada de la nota),
    chip «Borrador», aviso de firma y botón «Firmar informe»;
  - firmar pide confirmación en un `AlertDialog` que explica a quién afecta
    (`SignReport`). Al firmar, chip «Firmado» y fecha de firma;
  - cada prioridad sin convertir tiene «Convertir en entrenamiento» (un toque,
    próximo lunes a las 18:00). Mientras convierte muestra «Convirtiendo…» y
    deshabilita el resto; al terminar, la prioridad queda marcada «Ya es un
    entrenamiento» y un snackbar anuncia la fecha programada;
  - las prioridades ya convertidas no se pueden volver a convertir.
- Cliente: solo ve la tarjeta cuando el informe está `SIGNED`, en lectura
  (sin firma ni conversión). Sin informe firmado no se pinta la sección, ni su
  carga ni sus errores. El estado además esconde cualquier borrador por si la
  consulta devolviera uno.
- Los mensajes de éxito (informe creado, firmado, entrenamiento programado) se
  muestran una vez en un snackbar y el estado los limpia. Los errores de acción
  se quedan en la tarjeta del informe.
- Accesibilidad y adaptabilidad: botones de acción a ancho completo con altura
  mínima de 52 dp, conversión con objetivo táctil de 48 dp y
  `contentDescription` que incluye el nombre de la prioridad, chips con texto
  (no solo color), todo el texto escala sin romper el layout y la tarjeta se
  apila en una columna dentro del scroll existente (móvil, tablet y rotación).

**Generación y criterio de prioridades**

- Sesión obligatoria y rol `TRAINER`. El simulacro debe existir y pertenecer a
  un único cliente del entrenador.
- Si el simulacro ya tiene informe, se devuelve tal cual: no se duplican
  prioridades ni se reescribe el borrador.
- La nota P-14 del cliente ordena las pruebas de peor a mejor:
  1. pruebas puntuadas: primero las que están por debajo del corte y, dentro de
     cada grupo, menor ratio `points/maxPoints` o menos puntos si el baremo no
     define máximo;
  2. pruebas con marca pero sin baremo: primero las no superadas y con mayor
     distancia negativa al corte genérico;
  3. pruebas pendientes, en el orden estable del simulacro.
- Se toman como máximo dos. Si hay menos de dos pruebas puntuadas se completan
  con las siguientes del orden anterior, sin inventar marcas, puntos ni
  baremos.
- Textos:
  - `title` = `"Mejorar <prueba>"`.
  - `reason` usa la distancia real en unidades de la prueba y los puntos
    (p. ej. «La marca está 10s por debajo del corte y faltan 20 pts»). Sin
    baremo explica que no se pueden calcular puntos.
  - `suggestedAction` = `"Trabajo específico de <prueba>: <objetivo>"`; el
    objetivo es recuperar puntos, alcanzar el corte o registrar una marca de
    referencia según el estado.
  - `targetValue` solo se rellena con un corte real del baremo o del criterio
    de aprobado; queda `null` si no existe.
- El informe nace en `DRAFT` con `callId` de la convocatoria usada por la nota
  (o `null` si no hay).

**Firma**

- Solo el entrenador autor puede firmar. `DRAFT -> SIGNED` guarda `signed_at` y
  `signed_by`; firmar de nuevo devuelve el informe actual sin reescribir.
- El cliente no firma. La RLS solo le muestra el informe y sus prioridades
  cuando está `SIGNED`.

**Conversión en entrenamiento**

- Solo el entrenador autor del informe. Crea un `TRAINER_ASSIGNED` para el
  cliente con el título de la prioridad, una descripción con motivo y acción,
  `physical_test_id` y `trainer_id`.
- Por defecto se programa el próximo lunes a las 18:00 en Europe/Madrid. Si se
  indica `scheduledDate`, se respeta esa fecha y la hora indicada (0..23).
- Tras crear el entrenamiento marca `converted_training_id`. Si esa marca
  falla, borra el entrenamiento recién creado para no dejarlo huérfano.
- Si la prioridad ya estaba convertida devuelve el mismo entrenamiento sin
  crear otro (idempotente ante doble toque). Nunca se convierte dos veces.

**Persistencia y RLS**

- Migración `migration-2026-12-04-add-simulation-reports.sql`, aplicada en
  remoto el 2026-12-04. El proyecto pasa a **27 tablas**.
- `simulation_reports`: único por `simulation_group_id`; checks de estado y
  grupo no vacío; índices por cliente, entrenador y convocatoria.
- `simulation_priorities`: FK en cascada al informe, FK a la prueba física y al
  entrenamiento convertido (`set null`); único `(report_id, sort_order)`.
- `SELECT` del informe: entrenador autor, entrenador del cliente (personal o de
  grupo) y cliente solo si `SIGNED`. `INSERT/UPDATE/DELETE`: solo el entrenador
  del cliente; el `INSERT` exige `trainer_id = auth.uid()`.
- Las prioridades heredan la autorización del informe con las funciones
  `SECURITY DEFINER` `is_simulation_report_trainer` e
  `is_simulation_report_client`.
- La misma migración amplía `profiles_select` y `trainings_select` con
  `is_trainer_of_group_client`, necesario para que el entrenador de grupo
  pueda resolver el perfil y el simulacro del cliente.

**Errores**

- Sin sesión → «No se pudo generar/firmar/convertir…: inicia sesión de nuevo».
- Cliente en lugar de entrenador → «Solo un entrenador puede …».
- Cliente ajeno → «No puedes generar un informe para un cliente que no es tuyo».
- Simulacro inexistente → «No se encontró el simulacro».
- Simulacro sin pruebas físicas → «El simulacro no tiene pruebas físicas para
  generar prioridades».
- Informe o prioridad inexistente → error con mensaje en español.
- Entrenador no autor al firmar/convertir → «Solo el entrenador autor puede …».

**Tests**

- Dominio con fakes in-memory (`SimulationReportUseCaseTest`, 20 casos): dos
  prioridades por peor ratio y por debajo del corte, orden y textos, objetivo
  del corte, informe existente sin duplicar, menos de dos prioridades, relleno
  con prueba pendiente, fallback sin baremo sin inventar puntos, simulacro sin
  pruebas, error de creación, permisos de generación (cliente, otro entrenador,
  sin sesión), simulacro inexistente, firma e idempotencia, permisos y errores
  de firma, conversión a `TRAINER_ASSIGNED` con fecha/hora y marca de la
  prioridad, no duplicado, lunes por defecto, permisos de conversión, limpieza
  del entrenamiento si falla la marca, validación de id/hora y lectura del
  informe.
- La RLS real no se testea con fakes; se verificó en remoto con consultas a
  `information_schema`, `pg_policies`, `pg_indexes` y `pg_proc`.
- UI (`FullSimulationSummaryViewModelTest`, 11 casos en total): los cinco de
  P-14, el respaldo de `clientId` desde el primer entrenamiento y seis de
  P-15: el entrenador genera y firma junto a la nota, convierte una prioridad
  en `TRAINER_ASSIGNED` para el próximo lunes con snackbar de fecha, el cliente
  solo ve el informe firmado y no puede generar, la nota del entrenador es la
  del cliente (no la suya), y los errores de lectura y de generación del
  informe quedan aislados sin tumbar resumen ni nota.
- Formato (`FullSimulationFormatTest`): etiquetas «Borrador»/«Firmado»,
  objetivo con la unidad de la prueba y numeración de prioridades.

## Inventario de pantallas

| Área | Pantalla | Propósito |
|---|---|---|
| Auth | `SplashScreen` | Gate de arranque: comprueba la sesión persistida y decide entre Login y la app. |
| Auth | `LoginScreen` | Email/contraseña y Google. |
| Auth | `RegisterScreen` | Registro con rol y verificación de email. |
| Auth | `SelectOppositionScreen` | Elegir oposición y datos físicos. |
| Cliente | `HomeScreen` | Cuenta atrás del examen, aviso de revisión semanal, entrenamiento del día, feedback, mensaje fijado, plan de entrenamiento publicado (semana actual), racha y resumen. |
| Cliente | `CalendarScreen` | Semana, creación y acceso a notas. |
| Cliente | `MonthlyCalendarScreen` | Vista mensual. |
| Cliente | `TrainingsListScreen` | Listado completo de entrenamientos. |
| Cliente | `StatsScreen` | Progreso, objetivos, gráficas e historial. |
| Cliente | `ResultHistoryScreen` | Historial paginado de resultados. |
| Cliente | `TrainingHistoryScreen` | Historial paginado de entrenamientos. |
| Cliente | `RecordResultScreen` | Registrar resultado de una prueba. |
| Cliente | `ProfileScreen` | Perfil, oposición, entrenador, grupos, ajustes. |
| Cliente | `GroupPulseScreen` | Pulso del grupo: miembros que entrenan hoy, completados, reto colectivo con progreso y mensaje fijado. Sin ranking de marcas (P-18). |
| Cliente | `EditProfileScreen` | Editar datos, foto, fecha de examen e información adicional. |
| Compartida | `TrainingDetailScreen` | Detalle, modo sesión, RPE, duplicado, resumen de simulacro, ejercicios y resultados. |
| Compartida | `CreateFullSimulationScreen` | Crear un simulacro completo de la oposición. |
| Compartida | `FullSimulationSummaryScreen` | Resumen de aptos/suspendidos/pendientes, nota estimada con desglose por prueba (P-14) e informe post-simulacro con prioridades, firma y conversión en entrenamientos (P-15). |
| Compartida | `ChatScreen` | Chat directo entrenador-cliente. |
| Compartida | `OnboardingScreen` | Propuesta de valor tras el registro. |
| Compartida | `AchievementsScreen` | Logros del cliente calculados localmente. |
| Compartida | `OppositionCallsScreen` | Convocatorias: lectura para clientes, alta/borrado para entrenadores; cada tarjeta abre el detalle. |
| Compartida | `OppositionCallDetailScreen` | Detalle de convocatoria, baremo por prueba y editor de bandas para el entrenador creador (P-13); checklist de inscripción con progreso del cliente y editor para el creador (P-16). |
| Compartida | `CreateFreeTrainingScreen` | Crear entrenamiento libre. |
| Compartida | `CreateTestSimulationScreen` | Crear simulación de prueba. |
| Compartida | `CreateNoteScreen` / `NoteDetailScreen` | Notas de calendario. |
| Entrenador | `TrainerClientsScreen` | Lista y búsqueda de clientes. |
| Entrenador | `ClientDetailScreen` | Información, plan de entrenamiento (tarjeta), revisión semanal, mensaje fijado, pagos (placeholder) y estadísticas. |
| Entrenador | `TrainingPlanScreen` | Editor del plan por semanas: bloques, foco, notas, plantillas, publicar/despublicar y borrado del borrador (P-09/P-10). |
| Entrenador | `ManageGroupsScreen` / `GroupDetailScreen` | Grupos, miembros, pulso y reto colectivo (P-18), mensaje fijado y duplicado de la semana anterior del grupo (P-12). |
| Entrenador | `TrainingTemplatesScreen` / `TemplateDetailScreen` | Plantillas. |
| Entrenador | `AssignTemplateScreen` | Asignar plantilla en una fecha o repetirla por semanas (P-12). |
| Entrenador | `CreateTrainerTrainingScreen` | Asignar entrenamiento. |
| Entrenador | `CreateGroupTestSimulationScreen` | Simulación para un grupo. |
| Entrenador | `GroupPreviewScreen` | Previsualizar grupo antes de unirse. |
| Entrenador | `TrainerInfoScreen` | Datos del entrenador, desvinculación y "Mis Grupos": cada grupo abre su pulso (P-18). |
| Compartida | `NotificationsScreen` | Bandeja de notificaciones. |
| Compartida | `AdjustmentRequestsScreen` | Cola de ajustes del entrenador o historial del cliente; resolver, descartar y cancelar (P-07). |
| Compartida | `SettingsScreen` / `ChangePasswordScreen` / `TermsScreen` / `PrivacyScreen` / `ContactScreen` | Ajustes, recordatorios locales (interruptor y hora), legales, exportación y borrado de cuenta. |

Hay rutas legacy (`CreateTraining`, `Profile`, `ClientDashboard`, `Progress`) que redirigen o están sin implementar; no forman parte del flujo actual.

## Reglas de negocio destacadas

- Un cliente solo puede tener un entrenador y un entrenador no puede ser su propio cliente.
- Un código de invitación de entrenador es de un solo uso y caduca a los 7 días.
- Un grupo tiene un código único de 6 caracteres y un límite opcional de miembros.
- Un cliente no puede unirse dos veces al mismo grupo.
- El código pendiente del registro se aplica automáticamente tras el login; si falla, se avisa y se descarta para no bloquear accesos posteriores.
- El join de grupo se resuelve con la RPC `join_group_by_code` (SECURITY DEFINER): valida código, aforo y duplicados sin exponer `trainer_groups` a quien aún no es miembro.
- Las notas no se completan; solo se crean, editan y eliminan.
- Las simulaciones requieren una prueba física y una oposición configurada.
- El aprobado se calcula con el criterio de género y, si existe, el tramo de edad del cliente.
- La fecha de examen es opcional, puede estar en el pasado y se puede borrar.
- Cada cliente tiene como máximo un objetivo personal por prueba; el mínimo de aprobado viene de la oposición.
- El modo sesión fija `started_at` y deja el entrenamiento en `IN_PROGRESS`; solo el cliente puede iniciarlo y marcar ejercicios.
- El RPE es opcional, de 1 a 10; las notas de sesión tienen un máximo de 500 caracteres. El entrenador puede leerlas, no editarlas.
- El check-in (sueño, dolor y energía) es opcional y va de 1 a 5, con dirección propia en cada escala: sueño 1 = muy malo y 5 = muy bueno; dolor 1 = sin dolor y 5 = mucho dolor; energía 1 = agotado y 5 = con mucha energía.
- El check-in se registra en el mismo diálogo de sensaciones al completar el entrenamiento, tanto desde el detalle como desde el botón "Finalizar" de Inicio, y se puede editar después desde el detalle.
- El entrenador ve el check-in resumido en las tarjetas de entrenamientos recientes de la ficha del cliente, pero no puede editarlo.
- Duplicar: el cliente copia simulaciones como simulación y el resto como libre; el entrenador copia como asignado (o simulación si el origen lo era). Las notas no se duplican.
- Los entrenamientos completados no se pueden editar.
- Un simulacro completo es un grupo de `TEST_SIMULATION` con el mismo `simulation_group_id`; el resumen cuenta aptos/suspendidos/pendientes y calcula la nota estimada con el baremo de la primera convocatoria futura. Sin baremo, se queda en apto/no apto y distancia al corte, sin inventar puntos.
- El chat es 1:1 entre un entrenador y su cliente; los mensajes no se borran desde la app y el emisor no puede marcar sus propios mensajes como leídos.
- Una solicitud de ajuste nace PENDING y solo el entrenador destinatario la resuelve o descarta; el cliente solo puede cancelar la suya mientras siga PENDING. Responderla la saca de la cola del entrenador.
- El share de progreso es texto; el CSV se comparte como texto con separador `;` (no adjunto).
- Las convocatorias no se editan: solo se crean y se borran. La RLS deja leer a cualquier autenticado y escribir solo al entrenador creador.
- El checklist de inscripción solo lo edita el entrenador creador; el cliente marca su propio progreso y nunca ve el de otros. Editar un item conserva ese progreso; eliminarlo lo borra al guardar.
- Los logros se calculan en cliente; no hay tabla de logros ni notificaciones al desbloquear.
- El onboarding no se persiste: se muestra solo en el flujo de registro nuevo.
- El registro con email exige aceptar términos y privacidad; el consentimiento se guarda en `user_metadata`.
- La exportación de datos y el borrado de cuenta se ejecutan en Edge Functions; el borrado es permanente.
- La política pública se sirve en `/functions/v1/legal?doc=privacy`; los términos, en `?doc=terms`.

### 24. Checklist de inscripción (P-16)

**Estado**

- Completo: backend, migración, modelo, contrato de dominio, recordatorio
  diario y UI en el detalle de la convocatoria (cliente y entrenador creador).
  Pendiente solo la validación en emulador y marcar P-16 en el ROADMAP.
- Dos tablas nuevas: `call_checklist_items` (definición del entrenador) y
  `client_checklist_progress` (estado de cada cliente). El proyecto pasa a 29
  tablas.

**Modelo**

- `CallChecklistItem`: `id`, `callId`, `title`, `description?`, `kind`,
  `dueDate?`, `isRequired` y `sortOrder`. El `id` va vacío hasta guardar.
- `ChecklistItemProgress`: `item`, `done` y `doneAt?`. Los items sin fila de
  progreso llegan con `done = false`.
- `ChecklistKind`: `DOCUMENT`, `FEE`, `DEADLINE` y `OTHER`.

**Contrato**

```
GetCallChecklistUseCase.Params(callId: String)
SaveCallChecklistUseCase.Params(callId: String, items: List<CallChecklistItem>)
ToggleChecklistItemUseCase.Params(itemId: String, done: Boolean)
CreateChecklistReminderUseCase()   // sin parámetros; usa la sesión
```

- `CallChecklistRepository`:
  - `getItemsForCall(callId): Result<List<CallChecklistItem>>`.
  - `replaceItems(callId, items): Result<List<CallChecklistItem>>`: diff por
    id. Actualiza los items cuyo id pertenece a la convocatoria (conservando el
    progreso), inserta los de id vacío o desconocido y borra solo los que ya no
    aparecen en la lista. Devuelve la lista resultante con ids reales. No hay
    transacción entre las escrituras; el caso de uso valida todo antes.
  - `getProgressForClient(clientId, callId): Result<List<ChecklistItemProgress>>`
    y `getProgressForTrainer(clientId, callId)` (mismo resultado; el contrato
    separa la vista del cliente y la del entrenador).
  - `setDone(itemId, done): Result<Unit>`: upsert sobre `(client_id, item_id)`
    con el cliente de la sesión de Supabase.
- Todo registrado en Koin (`callsModule`), junto al repositorio y al baremo.

**Reglas de guardado**

- Sesión obligatoria y rol `TRAINER`; la convocatoria debe existir y su
  `createdBy` debe ser el usuario de la sesión.
- Máximo 30 items. Título obligatorio, recortado, de 1 a 120 caracteres;
  descripción opcional de hasta 500. El plazo no puede ser posterior a la
  fecha de la convocatoria.
- `sortOrder` se normaliza al índice de la lista, así el orden que ve el
  entrenador es el que se guarda. La sincronización es un diff por id: editar
  un item conserva su progreso y el de los demás; solo se pierde el progreso de
  los items que el entrenador elimina. Nunca se borra la convocatoria.
- El cliente no puede guardar el checklist; el entrenador no puede marcar
  items por el cliente. RLS vuelve a comprobar la autoría y la propiedad.

**Lectura y toggle**

- El cliente ve los items con su estado hecho/pendiente y la fecha de marcado.
- Tocar un item hace upsert del progreso; desmarcarlo limpia `done_at`. La
  operación es idempotente y no duplica filas.
- El entrenador puede leer el progreso de un cliente con
  `getProgressForTrainer`, pero el toggle de la app queda reservado al cliente.

**UI del cliente**

- El detalle de la convocatoria muestra la sección «Checklist de inscripción»
  entre la ficha de la convocatoria y el baremo. La cabecera resume el avance
  («X/Y hechos») con una barra de progreso; si no hay items, aparece el estado
  vacío con el aviso de que el entrenador aún no lo ha publicado.
- Cada item es una tarjeta con checkbox, tipo (Documento, Tasa, Plazo, Otro),
  etiqueta Obligatorio/Opcional, descripción opcional y plazo. Toda la tarjeta
  es el objetivo táctil (≥ 48 dp) y anuncia el estado al lector de pantalla.
- Plazos resaltados: vencidos en color de error («Venció ayer», «Vencido hace
  N días»), hoy y dentro de la ventana del recordatorio en color terciario
  («Vence hoy», «Vence mañana», «Vence en N días»); el resto, en gris.
- Tocar el item llama a `ToggleChecklistItemUseCase`; mientras responde se
  muestra un indicador por item. Un fallo aparece en snackbar y no altera la
  lista. Al marcar, el título se tacha y el progreso se recalcula al instante.
- Estados de carga y error con botón «Reintentar» (`RetryChecklist`). Un error
  del checklist no oculta la convocatoria ni el baremo.

**UI del entrenador creador**

- La cabecera muestra «Configurar», que abre el editor a pantalla completa (el
  gesto de volver lo cierra sin salir del detalle).
- El editor lista el borrador con tipo, obligatoriedad y plazo, y permite
  añadir, editar, eliminar y reordenar con «Subir»/«Bajar». El formulario pide
  título (1–120), descripción (hasta 500), tipo, fecha límite (≤ fecha de la
  convocatoria) y obligatoriedad, con validación inline.
- **Conservación de ids**: el formulario guarda el id real del item editado y
  lo mantiene en el borrador; los items nuevos viajan con `id = ""`. Así
  `SaveCallChecklistUseCase` actualiza en vez de borrar y los clientes no
  pierden su progreso.
- Al eliminar un item se avisa de que, al guardar, también se borrará el
  progreso que los clientes tuvieran marcado en él.
- La barra inferior resume el número de items y guarda con
  `SaveCallChecklistUseCase`; si el borrador queda vacío se pide confirmación
  antes de guardar «sin items». Estados de carga (spinner y botón deshabilitado)
  y de error (aviso dentro del editor conservando el borrador).
- El resto de entrenadores ve la lista en solo lectura con una nota de que solo
  el creador puede editarla. Un cliente no puede abrir el editor.

**Recordatorio diario**

- `CreateChecklistReminderUseCase` se invoca al abrir el detalle de la
  convocatoria con un `LaunchedEffect` (una vez por apertura; el ViewModel lo
  guarda con `reminderRequested`). Es best-effort: si falla, la pantalla sigue
  igual y no se muestra error. Solo actúa con sesión de `CLIENT`.
- Recorre las convocatorias futuras de la oposición del cliente. Si hay items
  **requeridos**, **pendientes** y con `dueDate <= hoy + 3 días` (incluye los
  vencidos), crea una notificación in-app por convocatoria.
- Tipo `CHECKLIST_REMINDER`, con `related_entity_id` = id de la convocatoria.
  Al pulsarla se abre `Screen.OppositionCallDetail(callId)`.
- Dedupe: como máximo una notificación por convocatoria y día, comprobando
  `(user_id, type, related_entity_id)` con `created_at` dentro del día actual.
  Al día siguiente puede volver a recordarse si sigue pendiente.
- El Database Webhook existente de `notifications` hace el push Android sin
  cambios; iOS sigue pendiente de APNs.

**Tests**

- `CallChecklistUseCaseTest` cubre la sincronización por id, la conservación
  del progreso al editar un item, la desaparición del progreso al eliminar un
  item, la lectura con progreso, el toggle (marcar/desmarcar), validaciones
  (título, descripción, plazo, máximo de 30), permisos (cliente que intenta
  guardar, entrenador que intenta togglear, entrenador que no creó la
  convocatoria) y recordatorio (dentro de plazo, fuera de plazo, vencido,
  hecho, opcional, sin pendientes, dedupe del día y sin oposición).
- `OppositionCallDetailChecklistViewModelTest` cubre la UI: carga del
  checklist con el progreso del cliente, toggle (marcar/desmarcar y error),
  entrenador que no puede togglear, cliente que no abre el editor, guardado con
  ids conservados (editar mantiene el progreso y los nuevos reciben id real),
  borrado de un item con su progreso, reordenación, validación inline (título y
  plazo), error de carga con reintento, error de guardado que conserva el
  borrador y recordatorio invocado una sola vez (y sin oposición).
- `NotificationNavigationTest` cubre que `CHECKLIST_REMINDER` abre el detalle
  de la convocatoria.

### 25. Feedback con audio o vídeo corto (P-17)

**Qué cubre.** El cliente puede anclar una nota de voz o un vídeo corto a una
sesión; el entrenador puede responder con audio o con texto. El texto ya
existía con los comentarios anclados de P-06. Aquí se describe el contrato de
backend/dominio y la **UI del detalle de sesión** que lo consume.

**Modelo**

- `Attachment` incorpora `durationSeconds: Int?` y `storagePath: String?`.
- `AttachmentType` gana `AUDIO`. Tipos válidos: `AUDIO`, `VIDEO`, `IMAGE`,
  `PDF`, `OTHER`.
- `Attachment.fileUrl` es siempre una URL lista para consumir: en filas nuevas
  es una **URL firmada de 1 hora** generada al leer; nunca se usa
  `publicUrl`.

**Casos de uso**


```kotlin
AddSessionMediaUseCase(
    trainingRepository
)(AddSessionMediaUseCase.Params(
    trainingId = "...",
    uploadedBy = "...",           // auth.uid()
    fileName = "nota de voz.m4a",
    mimeType = "audio/mp4",       // audio/* o video/*
    fileData = bytes,
    durationSeconds = 24          // 1..60 o null
))

DeleteSessionMediaUseCase(trainingRepository)(
    DeleteSessionMediaUseCase.Params(attachmentId = "...")
)
```


`AddSessionMediaUseCase` valida antes de tocar Storage: MIME de audio o vídeo
(ignora parámetros `; codecs=...`), contenido no vacío, tamaño máximo de
**25 MB** y duración **1..60 s** cuando se conoce. Deduce el tipo del MIME y lo
delega al repositorio. `DeleteSessionMediaUseCase` valida el id y delega; la
autorización real vive en RLS.

**Datos y Storage**

- Bucket **privado** `training-attachments`: 25 MB, MIME `audio/*`,
  `video/*`, `image/*` y `application/pdf`.
- Ruta del objeto: `{trainingId}/{uuid}.{ext}`. El nombre original se conserva
  solo en `file_name`; la ruta se guarda en `storage_path`.
- `addAttachment(...)` sube al bucket, guarda `storage_path` y `file_url`
  (= ruta privada) y devuelve el adjunto con URL firmada.
- `getAttachments(trainingId)` y el detalle de sesión
  (`getTrainingById`) resuelven todas las firmas en una sola llamada
  (`createSignedUrls`, 1 h). Si Storage falla, se conserva la ruta para no
  romper el detalle.
- `deleteAttachment(attachmentId)` lee la fila, la borra y después elimina el
  objeto (best-effort). La RLS permite borrar al uploader o al entrenador del
  training.
- Políticas de `storage.objects` (SELECT/INSERT/DELETE) y de `attachments`
  se resuelven con `can_access_training_media(training_id)` y
  `can_access_training_media_path(name)` (`SECURITY DEFINER`); el borrado de
  la fila usa además `is_training_trainer(training_id)`.

**UI en el detalle de sesión**

- El detalle del entrenamiento muestra la tarjeta «Adjuntos» después de los
  comentarios. Lista cada adjunto con icono de tipo, nombre,
  tipo legible («Nota de voz», «Vídeo», «Imagen», «PDF»), duración en mm:ss
  cuando `durationSeconds != null` y autor («Tú», nombre real o
  «Entrenador»/«Cliente» si aún no se ha resuelto).
- Cliente y entrenador ven dos botones, «Adjuntar audio» y «Adjuntar vídeo»,
  que abren el selector **del sistema** filtrado por `audio/*` o
  `video/*`. No hay grabación con micrófono/cámara en v1: queda como
  **pregunta abierta** (permisos, duración y compresión en Android e iOS).
  Mientras se sube, la tarjeta muestra una barra indeterminada y el nombre del
  archivo; los botones se deshabilitan. El contrato del repositorio no expone
  progreso por bytes, así que la barra no representa un porcentaje real.
- Validación antes de subir, con el mismo criterio que
  `AddSessionMediaUseCase`: archivo no vacío, máximo 25 MB, MIME de audio o
  vídeo y duración 1..60 s. Los errores aparecen dentro de la tarjeta con un
  botón para descartarlos; los mensajes son los del dominio («Solo se pueden
  adjuntar notas de voz o vídeos», «El archivo no puede superar los 25 MB»,
  «La duración debe estar entre 1 y 60 segundos»).
- **Audio in-app**: Android usa `MediaPlayer` y iOS `AVPlayer` (APIs del
  sistema, sin dependencias nuevas) mediante el patrón `expect/actual` del
  proyecto. El botón alterna reproducir/detener; al terminar, el estado vuelve
  a «detenido». La URL que se reproduce es la `fileUrl` firmada del adjunto.
- **Vídeo, imágenes y PDF**: se abren con la app externa del sistema a partir
  de la URL firmada (reproductor de vídeo, visor de imágenes o de PDF). No hay
  reproductor de vídeo ni visor de documentos embebidos en v1.
- El botón de borrar solo aparece para el uploader o el entrenador de la
  sesión; antes de borrar se pide confirmación. Aun así la RLS es la que manda
  y un fallo de permisos se muestra en la tarjeta.
- Al reabrir el detalle se vuelven a pedir los adjuntos a
  `getAttachments(trainingId)` para renovar las firmas de 1 hora y resolver
  los nombres de autor en una sola consulta batch.
- La tarjeta no se pinta si el usuario no participa en la sesión y no hay
  adjuntos. Estados cubiertos: carga inicial (spinner), vacío («Aún no hay
  notas de voz ni vídeos…»), subida, borrado por adjunto, error y contenido.

**Tests**

- `SessionMediaUseCaseTest` (fakes in-memory): alta de audio y vídeo, MIME
  normalizado, duración desconocida, rechazo de imagen/PDF/MIME desconocido,
  rechazo de fichero vacío y > 25 MB, duración fuera de rango, training
  inexistente, propagación de error del repositorio, listado por sesión y
  borrado propio, por entrenador, ajeno y de un id inexistente.
- `TrainingDetailAttachmentsViewModelTest`: carga de adjuntos con nombre de
  autor, subida correcta (URL firmada, autor, duración y lista local), error
  del repositorio, rechazo de archivos de más de 25 MB y de MIME que no es
  audio/vídeo, borrado propio, borrado ajeno bloqueado por permisos, borrado
  por el entrenador, refresco que recoge adjuntos añadidos después de la
  primera carga y alternancia de reproducción/detención del audio.

### 26. Grupo como pertenencia: pulso y reto colectivo (P-18)

**Estado**

- Backend, dominio, contrato, persistencia **y UI** implementados.
- Migración `migration-2026-12-04-add-group-challenges.sql`. El proyecto pasó
  a 30 tablas; P-19 añade `group_challenge_progress` y lo deja en 31.
- Desde P-19 el reto es semanal (7 días), no se solapa con otro del grupo y su
  progreso se persiste en servidor. Ver §27.
- Los agregados del pulso se calculan en servidor con la RPC
  `get_group_pulse` (`migration-2026-12-04-add-group-pulse-rpc.sql`): la RLS
  oculta a un miembro las membresías, perfiles y entrenamientos de los demás.
- Sin ranking de marcas por defecto: el pulso solo publica participación
  agregada (cuántos entrenan, cuántos han completado y el avance de un reto
  colectivo). No compara marcas ni expone resultados individuales.

**Qué responde**

- "Hoy entrenan 8 de tu grupo": `GroupPulse.trainingTodayCount`.
- "5 ya han terminado": `GroupPulse.completedTodayCount`.
- "Reto del grupo: 12/30 entrenamientos": `GroupPulse.activeChallenge`.
- Mensaje fijado del grupo (P-08): `GroupPulse.pinnedMessage`.

**Flujo de UI**

- **Cliente · pantalla `GroupPulseScreen`** (`Screen.GroupPulse(groupId)`):
  - entrada desde **Mi entrenador → Mis Grupos**: cada grupo de la lista es
    tocable y abre su pulso; si el cliente tiene varios grupos elige cuál
    abrir tocando el suyo;
  - tarjeta "Mi grupo" con nombre del grupo, entrenador (si se pudo resolver)
    y dos contadores: "X de N entrenan hoy" y "Z ya han completado";
  - tarjeta "Reto del grupo": título, descripción, barra de progreso
    `currentTrainings/targetTrainings`, fechas "Del 2 dic al 20 dic" y estado
    "En curso" / "Conseguido"; sin reto, una frase motivadora que invita a
    seguir sumando;
  - mensaje fijado del grupo (P-08) con `GroupPulsePinnedCard`: autor y
    contenido, sin acciones de gestión;
  - nota final que recuerda que el pulso es de participación y no compara
    marcas ni resultados individuales;
  - estados cubiertos: carga, error con reintento, contenido y refresco
    manual desde la barra superior (sin tapar el contenido ya visible).
- **Entrenador · `GroupDetailScreen`**:
  - tarjeta "Pulso del grupo" con miembros que entrenan hoy, completados y el
    reto activo con su progreso y estado;
  - sin reto: explicación y botón "Crear reto"; con reto: botón "Eliminar
    reto" (con confirmación) — nunca las dos acciones a la vez;
  - diálogo "Nuevo reto del grupo": título (máx. 120), descripción opcional
    (máx. 500), objetivo numérico (> 0) y fechas de inicio/fin con selector
    nativo; validación inline y error del caso de uso dentro del diálogo sin
    cerrarlo;
  - errores de carga y de acción visibles en la propia tarjeta, con reintento
    para la carga.

**Modelo**

- `GroupChallenge`: `id`, `groupId`, `title`, `description?`,
  `targetTrainings`, `startDate`, `endDate`, `createdBy`, `createdAt` y
  `updatedAt`. `startDate` y `endDate` son `LocalDate` (días de calendario,
  no instantes). `isActiveOn(date)` comprueba la ventana inclusiva.
- `GroupPulseAggregate`: `memberCount`, `trainingTodayCount`,
  `completedTodayCount` y `activeChallenge?`. Es la respuesta agregada de la
  RPC, sin identidades de otros miembros.
- `GroupPulse`: `groupId`, `groupName`, `trainerName?`, `memberCount`,
  `trainingTodayCount`, `completedTodayCount`, `activeChallenge?` y
  `pinnedMessage?`.
- `GroupChallengeProgress`: `challenge` y `currentTrainings`, más
  `targetTrainings`, `isTargetReached` y `fraction` (0..1 acotada) como
  helpers de presentación.

**Contrato**

```kotlin
GetGroupPulseUseCase.Params(groupId: String)
    -> Result<GroupPulse>

CreateGroupChallengeUseCase.Params(
    groupId: String,
    title: String,
    description: String? = null,
    targetTrainings: Int,
    startDate: LocalDate,
    endDate: LocalDate
) -> Result<GroupChallenge>

DeleteGroupChallengeUseCase.Params(challengeId: String)
    -> Result<Unit>
```

- `GroupChallengeRepository`:
  - `getGroupPulse(groupId): Result<GroupPulseAggregate>`: invoca la RPC
    `get_group_pulse`; es la única lectura de agregados del pulso.
  - `getActiveForGroup(groupId, onDate): Result<GroupChallenge?>`: reto
    vigente ese día; si hay varios solapados, el creado más recientemente.
  - `getById(challengeId): Result<GroupChallenge?>`.
  - `create(groupId, title, description?, targetTrainings, startDate, endDate,
    createdBy): Result<GroupChallenge>`.
  - `delete(challengeId): Result<Unit>`.
- Koin (`dataModule`/`domainModule`): `GroupChallengeRepository`,
  `GetGroupPulseUseCase`, `CreateGroupChallengeUseCase` y
  `DeleteGroupChallengeUseCase`.

**Semántica del pulso (Europe/Madrid)**

- Los agregados se calculan en **servidor** con `get_group_pulse`, no en
  cliente: la RLS de `group_memberships`, `profiles` y `trainings` oculta a
  un miembro los datos de los demás (un grupo de 2 parecía de 1).
- Autorización: la RPC comprueba que `auth.uid()` sea el entrenador del grupo
  o un miembro **ACTIVE**; si no, lanza `42501` y el repositorio devuelve
  "No perteneces a este grupo".
- `memberCount`: miembros ACTIVE del grupo.
- `trainingTodayCount`: miembros distintos con algún entrenamiento no `NOTE`
  y no `CANCELLED` **programado hoy** (`scheduled_date` local).
- `completedTodayCount`: miembros distintos con algún `COMPLETED` cuyo
  `completed_at` cae **hoy**. Un entrenamiento completado hoy cuenta aunque
  estuviera programado ayer; dos sesiones del mismo miembro cuentan una vez.
- `GroupChallengeProgress.currentTrainings`: suma de
  `group_challenge_progress.completed_trainings` del reto (P-19). El trigger
  suma cada entrenamiento COMPLETED dentro de `[start_date, end_date]`, ambos
  inclusive; un miembro puede sumar varios y el pulso no recalcula.
- La RPC no devuelve nombres ni ids de otros miembros. El caso de uso resuelve
  aparte `groupName`, `trainerName` (best-effort) y el mensaje fijado.

**Reglas de creación y borrado**

- Solo el entrenador del grupo crea y borra. El cliente no puede.
- Título recortado de 1 a 120 caracteres; descripción opcional de hasta 500
  (vacía queda `null`); `targetTrainings > 0`.
- Reto semanal: exactamente 7 días (`endDate = startDate + 6`).
- Sin solapamiento: el caso de uso consulta los retos del grupo cuya ventana
  cruza con la nueva y rechaza con "Ya hay un reto del grupo entre esas
  fechas; elige otra semana". El CHECK de 7 días es la última barrera en BD.
- Borrar exige que el reto exista y que el grupo sea del entrenador de la
  sesión; RLS limita el DELETE al entrenador del grupo.

**Persistencia y RLS**

- Tabla `group_challenges`; migración
  `migration-2026-12-04-add-group-challenges.sql`. Índice
  `(group_id, end_date)` para resolver el reto vigente y `(created_by)`.
- RPC `get_group_pulse(p_group_id uuid)`; migración
  `migration-2026-12-04-add-group-pulse-rpc.sql`. `SECURITY DEFINER`,
  `search_path = ''`, `EXECUTE` solo para `authenticated`. Calcula los
  contadores en un `jsonb` sin exponer identidades.
- `SELECT`: entrenador del grupo (`is_group_trainer`) o miembro activo
  (`is_active_group_member`).
- `INSERT`: `created_by = auth.uid()` y `is_group_trainer(group_id)`.
- `UPDATE`/`DELETE`: solo `is_group_trainer(group_id)`, que equivale a
  `trainer_groups.trainer_id = auth.uid()`.

**Tests**

- `GroupPulseUseCaseTest` (fake del repositorio): agregados de la RPC
  (miembros, hoy y completados), lectura por miembro y por entrenador, no
  miembro rechazado, sin reto, reto conseguido, mensaje fijado
  presente/ausente, nombre del entrenador best-effort y propagación de errores
  de la RPC y del fijado. Incluye tests del fake para entrenamientos
  completados (no miembros distintos) y para el progreso persistido leído por
  el pulso.
- `GroupChallengeUseCaseTest`: alta con recorte, descripción vacía a null,
  validaciones de título/descripción/objetivo/fechas, reto de 7 días aceptado,
  ventanas de 6 y 8 días rechazadas, solapamiento rechazado y semana contigua
  aceptada, cliente y entrenador ajeno rechazados, grupo inexistente, error
  del repositorio, borrado por entrenador, reto inexistente,
  cliente/entrenador ajeno, sesión ausente y errores de lectura/borrado.
- `GroupPulseViewModelTest` (fakes, reloj fijo): pulso del miembro con reto y
  fijado, pulso sin reto ni fijado, reto conseguido (`fraction == 1`), error de
  carga y recuperación al refrescar.
- `GroupDetailPulseViewModelTest` (fakes, reloj fijo): carga del pulso por el
  entrenador, alta de reto y refresco, validaciones de título vacío, objetivo
  no positivo y fechas invertidas, borrado con confirmación, error de alta que
  mantiene el diálogo abierto, error de borrado y error de carga del pulso.

### 27. Retos semanales persistentes (P-19)

**Estado**

- Backend, migración, dominio y contrato implementados; UI pendiente de UX
  (solo notificación y ajustes menores sobre P-18).
- Migración `migration-2026-12-04-add-challenge-progress.sql` aplicada en
  remoto el 2026-12-04. El proyecto pasa a **31 tablas**.
- El pulso deja de recalcular el reto al abrirse: `current_trainings` sale de
  `group_challenge_progress`.

**Qué cambia**

- **Reto semanal:** dura exactamente 7 días (`end_date = start_date + 6`) y no
  se solapa con otro reto del grupo. Se valida en
  `CreateGroupChallengeUseCase`; el CHECK de la tabla es la última barrera.
- **Progreso persistido:** `group_challenge_progress` guarda una fila por reto
  y cliente con `completed_trainings`. La crea y actualiza el trigger
  `on_training_completed_for_challenge` sobre `trainings`, no el cliente.
- **Sin dobles conteos:** el trigger solo actúa cuando `NEW.status =
  'COMPLETED'` y `OLD.status <> 'COMPLETED'`. Una segunda actualización de la
  misma training no vuelve a sumar.
- **Notificación:** al cruzar el objetivo se inserta una notificación
  `CHALLENGE_COMPLETED` para cada miembro ACTIVE del grupo, con
  `related_entity_id = group_id`. El cruce exacto (suma total del reto), el
  bloqueo `FOR UPDATE` del reto y un `NOT EXISTS` de deduplicación garantizan
  una sola notificación por reto.
- **Backfill:** la migración reconstruye el progreso desde trainings ya
  COMPLETED dentro de cada reto existente. No es testeable en `commonTest`;
  se verificó en remoto con una transacción revertida.

**Flujo**

1. El cliente completa una training del grupo (`status = COMPLETED`).
2. El trigger calcula la fecha local Europe/Madrid de `completed_at`, busca
   los retos activos del grupo y hace upsert `+1` del progreso del cliente.
3. Si la suma total del reto alcanza el objetivo, notifica a los miembros.
4. `get_group_pulse` devuelve `current_trainings` como la suma persistida.
5. Al pulsar la notificación, la app abre
   `Screen.GroupPulse(groupId = related_entity_id)`.

**Modelo y contrato**

- `NotificationType.CHALLENGE_COMPLETED`; navegación a
  `Screen.GroupPulse(groupId)` e icono de trofeo en la lista.
- `GroupChallenge.WEEK_LENGTH_DAYS = 7` y validación semanal.
- `GroupChallengeRepository` añade:
  - `getOverlapping(groupId, startDate, endDate): Result<List<GroupChallenge>>`
    para rechazar solapamientos antes de insertar;
  - `getProgress(challengeId): Result<Int>` para leer la suma persistida.
- RLS de `group_challenge_progress`: SELECT del entrenador del grupo o un
  miembro ACTIVE; sin INSERT/UPDATE/DELETE para `authenticated`.

**Tests**

- `GroupChallengeUseCaseTest`: 7 días aceptado, 6/8 rechazados, solapamiento
  rechazado, semana contigua aceptada.
- `GroupPulseUseCaseTest`: el progreso persistido manda sobre el recuento de
  trainings y un miembro puede sumar varios entrenamientos.
- `NotificationNavigationTest`: `CHALLENGE_COMPLETED` abre el pulso del grupo
  y sin `relatedEntityId` no navega.
- `GroupDetailPulseViewModelTest`: el alta desde el diálogo usa la semana de
  7 días y refresca el pulso.

### 28. Widget de inicio y recordatorios locales (P-20, Android)

**Estado**

- Android implementado. iOS bloqueado: WidgetKit y UNUserNotificationCenter
  necesitan un target de extensión en Xcode y una máquina macOS; `iosApp` no
  tiene target de widgets ni notificaciones locales programadas.

**Widget de inicio**

- Muestra el próximo entrenamiento (título y "Hoy / Mañana / fecha · hora"),
  la racha actual de días consecutivos y la cuenta atrás del examen.
- Sin caché (app recién instalada) muestra "Abre Oppositrack" y una invitación
  a configurar el primer entrenamiento.
- Sin entrenamiento próximo mantiene la racha y la cuenta atrás; sin fecha de
  examen invita a añadirla.
- Al pulsarlo se abre la app. Se actualiza al colocarlo/redimensionarlo y
  cuando Inicio cambia la caché local (no hay polling ni red).
- Soporta claro/oscuro mediante `values-night` y se adapta a 4×2 celdas
  (`resizeMode` horizontal y vertical).

**Recordatorios locales**

- Ajustes → **Recordatorios**: interruptor y hora (24 h). El ajuste es local
  del dispositivo, no del perfil.
- Al activarlo, cambiar la hora o desactivarlo se programa o cancela un único
  trabajo diario de WorkManager. Nunca se acumulan avisos duplicados.
- El worker lee la caché del widget y publica una notificación:
  "Mañana tienes <entrenamiento>", "Te quedan X días para el examen" o ambas.
  Si no hay entrenamiento próximo ni cuenta atrás, no molesta.
- Si el usuario revoca `POST_NOTIFICATIONS`, el worker no publica nada y
  espera a que vuelva a concederse. El canal
  `oppositrack_training_reminders` se puede silenciar por separado.

**Datos y límites**

- No hay tablas ni endpoints nuevos: la caché se deriva de los entrenamientos,
  la racha y la fecha de examen que Inicio ya carga.
- La caché y el ajuste viven en el almacén local (`SharedPreferences` en
  Android, `NSUserDefaults` en iOS). En iOS se guardan, pero no hay widget ni
  notificación nativa que los consuma todavía.

**Tests**

- `WidgetSnapshotTest`: próximo entrenamiento, racha consecutiva y notas.
- `WidgetCacheTest`: ida/vuelta, campos opcionales y no reescribir contenido
  idéntico.
- `TrainingReminderTest`: saneado de hora, almacén y cálculo de la próxima
  ejecución (hoy/mañana/límite exacto).
- `WidgetFormatTest`: textos del widget y del recordatorio (singular/plural,
  estados vacíos y entrenamiento ya pasado).

### 29. Compartir progreso, informe PDF y CSV como archivo (P-22)

**Tarjeta de progreso**

- El icono de compartir de Estadísticas abre una vista previa con la tarjeta
  tal como se compartirá. Incluye oposición (o «Mi progreso»), pruebas con
  datos, resultados, % de aprobados, tendencias y hasta tres mejores marcas.
- No incluye edad, peso, lesiones, correo ni identificadores: solo agregados y
  marcas deportivas.
- La tarjeta se captura con `GraphicsLayer` y se codifica a PNG real con un
  encoder propio en commonMain (RGBA8, CRC-32, Adler-32 y deflate «stored»).
  El archivo se llama `progreso-oppositrack-YYYY-MM-DD.png`.
- En el AVD se generó un PNG de 909×1176 y ~4,1 MB, válido según `file` y
  comprobado con Python.

**Informe PDF**

- El diálogo ofrece «Informe PDF». Se genera en commonMain un PDF 1.4 A4 con
  Helvetica, codificación WinAnsi (acentos y signos españoles), tablas con
  cabeceras repetidas al paginar y pie «página X de Y».
- Contenido: resumen, progreso por prueba (mejor, última, tendencia, objetivo)
  y hasta 20 resultados recientes con fecha, prueba, valor y apto/no apto.
- Se comparte como `informe-progreso-oppositrack-YYYY-MM-DD.pdf`. Verificado
  en AVD y con `pdftotext`: acentos correctos y sin errores de sintaxis.

**CSV como archivo**

- Los historiales de entrenamientos y resultados comparten un adjunto
  `entrenamientos-oppositrack-YYYY-MM-DD.csv` y
  `resultados-oppositrack-YYYY-MM-DD.csv`, con MIME `text/csv`.
- Ya no se pega el CSV como texto ni se añade el prefijo «CSV de …».
- En Android se escribe en `cacheDir/exports` y se expone con
  `FileProvider` (`${applicationId}.fileprovider`); en iOS se escribe en
  `NSTemporaryDirectory()` y se comparte la `NSURL`.
- Se limpian las exportaciones anteriores antes de escribir una nueva.

**Tests**

- `ProgressShareDataTest`: datos de tarjeta/informe, límites y ausencia de PII.
- `PngEncoderTest`: firma, chunks, CRC y Adler.
- `ProgressReportPdfTest`: estructura, xref, acentos y paginación.
- `ShareFileTest` y nombres de CSV en `CsvExportTest`.

**Límites**

- El PNG usa deflate sin compresión; una tarjeta grande pesa varios MB.
- `GraphicsLayer.toImageBitmap()` puede no estar soportado en Android muy
  antiguo; el error se captura y se muestra un mensaje accionable.
- El PDF es un informe de progreso, no el informe mensual con entrenamientos
  de F-17. En iPad, `UIActivityViewController` necesitaría configurar el
  `popoverPresentationController`.

### 30. Dos paneles, accesibilidad y movimiento (P-23)

**Maestro-detalle en tablet (V-05)**

- `TwoPaneLayout` usa un umbral de 840 dp: maestro de 360–420 dp con divisor
  hairline y detalle a la derecha. Por debajo, la pantalla conserva su columna
  única.
- Calendario cliente y entrenador: cabecera, filtros y `WeekStrip` en el
  maestro; fecha, entrenamientos/notas, estados vacío/error y FAB en el
  detalle. El swipe de días sigue funcionando.
- Clientes (entrenador): lista a la izquierda y detalle embebido a la derecha
  sin navegar. Sin selección se muestra «Selecciona un cliente»; al
  desvincular se limpia la selección y se refresca la lista.
- Las claves de ViewModel incluyen el id del cliente
  (`client-detail-<id>`, `client-stats-<id>`); sin ellas, Koin reutilizaba
  la instancia y el panel derecho mostraba datos del cliente anterior.
- El contenido puede crecer hasta 1200 dp solo en dos paneles. El FAB global
  de notificaciones se oculta donde taparía acciones (Clientes en tablet,
  Estadísticas y Calendario).

**Accesibilidad (V-06)**

- `presentation/accessibility/Contrast.kt` implementa la luminancia relativa
  y la ratio WCAG 2.2. `ThemeContrastTest` comprueba 12 pares rol/on-rol por
  tema con ≥4,5:1; el más ajustado es `onPrimary/primary` claro (5,17:1).
- Los textos secundarios translúcidos (`onSurfaceVariant.copy(alpha = 0.7f)`
  y similares) pasan a opacos; también se corrigieron la hora/ticks del chat,
  el mes del `WeekStrip`, marcas sin resultado y etiquetas de gráficas.
- La paleta de colores de notas tiene 48 dp de área táctil, scroll horizontal
  y semántica `selectable` con `Role.RadioButton`.
- Se añadieron encabezados semánticos en Inicio, Calendario, Estadísticas,
  Perfil, Clientes, Plantillas y calendario mensual, y un resumen accesible de
  la barra segmentada de estadísticas.

**Movimiento (V-07)**

- `Motion.kt` fija `TabTransitionMillis = 240` y `CompletionMillis = 260`.
- Las pestañas entran/salen con fade + slide horizontal según su orden. Al
  completar una sesión, el diálogo muestra un check con `scaleIn + fadeIn`; al
  marcar un ejercicio, el check da un pulso de escala.
- `rememberReduceMotionEnabled()` lee la escala de animaciones en Android
  (con `ContentObserver` para cambios en vivo) y
  `UIAccessibilityIsReduceMotionEnabled` en iOS (con observador de la
  notificación). Con reduce motion las duraciones son 0 y las transiciones
  se aplican de inmediato.

**Tests**

- `TwoPaneLayoutTest` (umbral 839/840 y ancho del maestro).
- `ViewModelKeysTest` (estabilidad y unicidad de claves).
- `MotionTest` (duraciones, reduce motion y dirección de tabs).
- `ThemeContrastTest` (fórmula WCAG y pares del tema).

**Límites**

- En tablet, el botón atrás del sistema no limpia la selección del cliente;
  se limpia al cambiar de cliente/pestaña o al desvincular.
- Las instancias de ViewModel por cliente quedan vivas en el store de Main
  durante la sesión.
- `MonthlyCalendarScreen.DayCell` mide ~44 dp en pantallas de 320 dp; forzar
  48 dp rompería la rejilla de 7 columnas.

## Limitaciones conocidas (Post-MVP)

- Pagos: pestaña placeholder, sin pasarela.
- Push iOS: APNs, cuenta Apple y SDK de Firebase iOS pendientes. Android ya está conectado y probado.
- Google Sign-In iOS: stub; requiere el SDK nativo y configuración de URL scheme.
- Widget de inicio iOS: bloqueado. Requiere un target de extensión WidgetKit
  en Xcode/macOS y compartir la caché por App Group.
- Recordatorios locales iOS: bloqueados. Requieren UNUserNotificationCenter,
  permiso de notificaciones y un target/máquina macOS para probarlos.
- PNG de progreso sin compresión: puede pesar varios MB. El PDF es de progreso,
  no el informe mensual con entrenamientos (F-17). En iPad falta configurar el
  popover de la hoja de compartir.
- Maestro-detalle: el atrás del sistema no limpia la selección y los
  ViewModels por cliente se retienen durante la sesión. La celda del calendario
  mensual queda en ~44 dp en pantallas de 320 dp.
