# Notas de revisión · decisiones y preguntas abiertas

> Documento de trabajo para la revisión posterior con el responsable del
> producto. **No bloquea la ejecución del roadmap**: las decisiones marcadas
> como "recomendada" se han aplicado ya y aquí queda el porqué y la
> alternativa. Última actualización: 2026-12-03.

## 1. Decisiones de diseño e implementación ya aplicadas

| Fecha | Tema | Decisión aplicada | Alternativa / por qué revisarla |
|---|---|---|---|
| 2026-12-03 | RGPD: exportar y borrar cuenta | Edge Functions `export-account-data` y `delete-account` con `service_role`; el consentimiento se guarda en `auth.users.user_metadata`. | Podría hacerse con RPC y borrado lógico. La función permite auditar y centralizar el borrado en cascada. |
| 2026-12-03 | RGPD: páginas legales | Función pública `legal` que sirve HTML desde el bucket público `legal`. | GitHub Pages está activado, pero requiere publicar `/docs/legal`. La función evita depender de un dominio propio. |
| 2026-12-03 | P-01: enrutado del código | 8 caracteres = entrenador; 6 = grupo. Se guarda en `user_metadata.pending_invite_code` y se aplica tras confirmar el email/login. | Podría validarse contra la BD antes de crear la cuenta. Se dejó así para no bloquear el registro si el código caduca. |
| 2026-12-03 | P-01: join de grupo | RPC `join_group_by_code` (SECURITY DEFINER): valida código, aforo y duplicados en servidor. | Abrir un `SELECT` público de `trainer_groups` habría expuesto todos los códigos. La RPC es la opción segura. |
| 2026-12-03 | P-01: fallo al aplicar el código | El código se descarta y se muestra un aviso para no repetir el error en cada arranque. | La pantalla `JoinInvitationScreen` sí permite reintentar u omitir, pero hoy solo se usa en el flujo de registro con sesión inmediata. Ver pregunta 3.4. |
| 2026-12-03 | Chat Realtime | Cliente OkHttp (`ktor-client-okhttp`) porque `ktor-client-android` no soporta WebSocket. | Añade una dependencia Android; en iOS se usa Darwin. |
| 2026-12-03 | Push Android | FCM + `push_tokens` + Database Webhook + Edge Function `send-push-notification`. | APNs/iOS queda pendiente de cuenta Apple. |
| 2026-12-03 | Onboarding de invitación | Si el registro devuelve sesión inmediata, se navega a `JoinInvitation`; si exige confirmar email, el código se aplica al entrar en `Main` y se avisa con snackbar. | Ver pregunta 3.4. |
| 2026-12-03 | P-04: check-in | Tres columnas `smallint` 1-5 nullable en `trainings`; se capturan en el diálogo de sensaciones, también tras el "Finalizar" de Inicio. El entrenador lo ve resumido en la ficha del cliente. | El dolor va en dirección inversa (1 = sin dolor, 5 = mucho) y hoy solo se resalta en color; ver pregunta 2.9. |
| 2026-12-03 | P-05: revisión semanal | Tabla `weekly_reviews` por cliente y lunes ISO en Europe/Madrid; el entrenador marca/desmarca y el cliente ve un banner en Inicio. Sin notas ni puntuación. | Ver preguntas 2.10: notas, push, historial y automatización. |
| 2026-12-03 | P-06: feedback anclado | `comments` admite ancla a sesión o marca; el entrenador comenta desde el detalle de sesión o el historial de marcas, y el cliente ve el feed en Inicio. | Fix de RLS: `test_results_select` ahora incluye al entrenador personal/de grupo. El botón "Consultar historial completo" aparece siempre que haya marcas para poder comentarlas. Ver pregunta 2.11. |
| 2026-12-04 | P-07: pedir ajuste | Tabla `adjustment_requests` con 5 motivos; el cliente crea desde una sesión, el entrenador ve una cola y resuelve/descarta con nota; ambos reciben notificación. | Ver preguntas 2.12: límites de solicitudes, historial del entrenador y tono de la respuesta. |
| 2026-12-04 | P-08: comentario fijado | Tabla `pinned_messages` con un destino (cliente o grupo); el entrenador fija/edita/desfija desde la ficha o el grupo, y el cliente ve el fijado directo y el de su grupo destacados en Inicio. | Ver preguntas 2.13: varios grupos, prioridad y notificación al fijar. |
| 2026-12-04 | P-09: plan inverso | Plan DRAFT con semanas/bloques y plantillas generado desde la fecha de examen; distribución 40/30/20/10, edición semanal y sin publicación automática. | Ver preguntas 2.14: reparto de bloques, plan único, transacción y plantillas. |
| 2026-12-04 | P-10: semana publicada | Publicar/despublicar el plan; el cliente ve "Semana X de Y · preparada por [entrenador]" con bloque y sesiones. El plan publicado es de solo lectura para el entrenador. | Ver preguntas 2.15: aviso al publicar, edición en caliente y archivo. |
| 2026-12-04 | P-11: contexto de ajustes | La cola muestra adherencia de 14 días, RPE medio, última marca, días hasta el examen y sesión ancla, calculados en lote. | Ver preguntas 2.16: definición de días disponibles, adherencia con grupos y rendimiento del historial. |
| 2026-12-04 | P-12: asignación masiva | Repetición por semanas/días con insert batch por fecha y duplicado de la semana anterior con entrenamientos y ejercicios. | Ver preguntas 2.17: alcance del duplicado, notas y límites de la repetición. |
| 2026-12-04 | P-13: cortes y coeficientes | Bandas por convocatoria/prueba/género/edad con corte, coeficiente, máximo, fuente y fecha; el entrenador creador edita y el cliente lee. | Ver preguntas 2.18: atomicidad del reemplazo, borrado de pruebas y resolución de bandas. |
| 2026-12-04 | P-14: nota estimada | Puntos por prueba con el baremo, nota 0-10 solo con simulacro completo, delta/puntos que faltan, peor prueba y fallback apto/no apto. | Ver preguntas 2.19: nota solo completa, clientId para el entrenador y unidades. |
| 2026-12-04 | P-15: informe post-simulacro | 2 prioridades desde la nota, firma del entrenador e informe visible para el cliente; conversión en TRAINER_ASSIGNED el próximo lunes a las 18:00. | Ver preguntas 2.20: número de prioridades, fecha de conversión y visibilidad. |
| 2026-12-04 | P-16: checklist de inscripción | Items por convocatoria, progreso por cliente y editor con diff que conserva el progreso de los items que sobreviven; recordatorio diario in-app + push. | Ver preguntas 2.21: cron real, borrado de items y recordatorios. |
| 2026-12-04 | P-17: audio y vídeo | Bucket privado, adjuntos con duración y URLs firmadas (1 h), selector de archivos, reproducción de audio y borrado por autor/entrenador. | Ver preguntas 2.22: grabación in-app, caducidad y vídeo. |
| 2026-12-04 | P-18: grupo como pertenencia | Pulso con agregados vía RPC SECURITY DEFINER (sin exponer miembros), reto colectivo y mensaje fijado; sin ranking. | Ver preguntas 2.23: retos solapados y notificaciones. |
| 2026-12-04 | P-19: retos persistentes | Progreso almacenado por trigger al completar (sin dobles conteos), notificación al alcanzar el objetivo y retos de 7 días sin solapamiento. | Ver preguntas 2.24: carreras de solapamiento y privacidad del progreso por miembro. |
| 2026-12-04 | P-20: widget y recordatorios | Widget Android con RemoteViews alimentado por caché; recordatorio diario con WorkManager. iOS bloqueado por WidgetKit/Mac. | Ver preguntas 2.25: iOS, precisión de WorkManager y frescura de la caché. |
| 2026-12-04 | P-22: compartir tarjeta/PDF | PNG con encoder propio y `GraphicsLayer`, PDF 1.4 en commonMain y `ShareFile` con FileProvider/UIActivityViewController; CSV adjunto. | Ver preguntas 2.26: tamaño del PNG, iPad, PDF mensual y BOM del CSV. |
| 2026-12-04 | P-23: paneles, a11y y motion | Dos paneles a ≥840 dp, claves de ViewModel por cliente, contraste WCAG con tests, 48 dp y reduce motion Android/iOS. | Ver preguntas 2.27: atrás en tablet, retención de ViewModels y celda de 44 dp. |

## 2. Preguntas abiertas para la revisión

### 2.1 Email transaccional (bloqueante para producción)

- Supabase rechaza registros con `over_email_send_rate_limit` al usar su SMTP
  integrado. Ya ha ocurrido durante la validación de P-01.
- **Pregunta:** ¿contratamos SMTP propio (Resend, SendGrid, Amazon SES…) y con
  qué dominio? Sin esto, los registros reales pueden fallar en horas punta.
- Mientras tanto, los usuarios de prueba se crean por Admin API/SQL con
  `email_confirm_at`; no es un flujo de producción.

### 2.2 Dominio y páginas legales

- **Pregunta:** ¿compramos dominio (p. ej. `oppositrack.es`) antes del
  lanzamiento? Hoy las URLs públicas son las de Supabase:
  `/functions/v1/legal?doc=privacy` y `?doc=terms`.
- GitHub Pages está activado, pero `/docs/legal` aún no se ha publicado.
  **Pregunta:** ¿preferimos páginas estáticas en el dominio propio o manter la
  función? Afecta a la imagen de marca y al RGPD (responsable del tratamiento).

### 2.3 Pagos y precios

- No hay pasarela. `BUSINESS_MODEL.md` define Coach (B2B) y Solo (B2C).
- **Pregunta:** ¿RevenueCat (móvil) o Stripe (web/checkout)? ¿Se lanza primero
  Solo o Coach? ¿Precio de lanzamiento y prueba gratuita?
- P-24/P-25/P-26 están bloqueadas por productos y credenciales de tienda.

### 2.4 iOS y tiendas

- **Pregunta:** ¿hay cuenta de Apple Developer y Mac disponible? Sin ello no
  se puede validar Google Sign-In iOS, APNs, ni publicar en App Store.
- Push iOS, Google iOS y release P-28 quedan bloqueados por esto.

### 2.5 Modelo de entrenador y grupos

- Hoy `profiles.trainer_id` se rellena con el código de entrenador. Un cliente
  puede pertenecer a varios grupos, incluso de entrenadores distintos.
- **Pregunta:** ¿el grupo debe fijar también un "entrenador principal"? ¿Qué
  manda si hay conflicto entre el código de entrenador y el grupo?
- Los códigos de grupo son de 6 caracteres (32^6 ≈ 1.000 millones). **Pregunta:**
  ¿caducan o se rotan? Hoy no caducan.

### 2.6 Navegación post-login de la invitación

- Si el código llega por registro con confirmación de email, hoy se aplica en
  `MainViewModel` y se muestra un snackbar; no se abre la pantalla
  `JoinInvitation` con reintento/omitir.
- **Pregunta:** ¿preferimos llevar siempre a `JoinInvitation` tras el login
  cuando hay código pendiente? Requiere decidir si al terminar va a `Main` o a
  `Onboarding` para usuarios que ya tienen oposición.

### 2.7 Onboarding

- El onboarding de 3 páginas no se persiste: solo aparece en el registro nuevo.
- **Pregunta:** ¿queremos un flag por usuario para no repetirlo y poder
  enseñarlo también a usuarios invitados que llegan por login?

### 2.8 RGPD y datos de salud

- El consentimiento cubre el tratamiento de datos físicos. **Pregunta:** ¿hace
  falta revisión legal externa, registro de actividades de tratamiento y
  política de conservación? La exportación y el borrado ya están resueltos.

### 2.9 Check-in de 3 toques

- Sueño (1 malo → 5 bueno), dolor (1 sin dolor → 5 mucho) y energía
  (1 agotado → 5 mucha). El dolor alto se resalta en rojo en la ficha, pero no
  genera aviso ni notificación al entrenador.
- **Pregunta:** ¿queremos una alerta cuando el dolor sea 4-5 o cuando el sueño
  caiga varios días? ¿El entrenador debería poder comentar el check-in?
- **Pregunta:** ¿la escala 1-5 es suficiente o queremos caras/emoji para el
  cliente?
- El check-in se guarda en `trainings`; si se registra desde Inicio, se abre
  el mismo diálogo de sensaciones tras completar. Validar si ese paso extra
  frena a los clientes que usan el atajo "Finalizar".

### 2.10 Revisión semanal

- Hoy la revisión es un acuse binario (revisada / no revisada) de la semana en
  curso. No tiene notas, puntuación ni historial navegable.
- **Pregunta:** ¿queremos que el entrenador deje un comentario o un resumen de
  la semana al marcarla? ¿Y que el cliente reciba push al ser revisado?
- **Pregunta:** ¿debe poder revisarse una semana pasada o solo la actual?
  `weekly_reviews` ya guarda `week_start`, así que el historial es barato.
- **Pregunta:** ¿la marca debe automatizarse al completar X sesiones o quedar
  siempre en manos del entrenador?

### 2.11 Feedback anclado

- El feed de Inicio muestra los 3 últimos comentarios del entrenador, pero
  las anclas de marca no navegan a un detalle (no existe ruta de detalle de
  resultado); solo las de sesión abren el entrenamiento.
- **Pregunta:** ¿añadimos una pantalla de detalle de marca con sus comentarios
  o basta con el historial y la hoja de comentarios?
- **Pregunta:** ¿el cliente debe poder responder al comentario del entrenador
  (hilo) o el feedback es solo de lectura?
- **Pregunta:** ¿queremos notificar al cliente cuando el entrenador comenta,
  igual que ya se notifica el chat?

### 2.12 Pedir ajuste

- El cliente puede crear varias solicitudes pendientes seguidas; no hay límite
  ni agrupación por sesión.
- El entrenador resuelve con una nota libre; no hay respuestas rápidas
  predefinidas ni plantillas.
- **Pregunta:** ¿limitamos a una solicitud pendiente por cliente/sesión para
  no saturar la cola?
- **Pregunta:** ¿el entrenador debe ver también el historial de solicitudes ya
  resueltas de un cliente (hoy solo ve las pendientes)? P-11 lo necesitará.
- **Pregunta:** ¿la resolución debe proponer un cambio concreto de
  entrenamiento (reprogramar, bajar carga) y aplicarlo, o basta la nota?

### 2.13 Comentario fijado

- El cliente puede ver el fijado directo y los fijados de sus grupos a la vez.
  Con muchos grupos, la tarjeta de Inicio puede crecer.
- **Pregunta:** ¿mostramos solo el fijado directo y, si no hay, el del grupo
  principal? ¿O todos con un límite?
- **Pregunta:** ¿el fijado debe caducar (p. ej. una semana) o mantenerse hasta
  que el entrenador lo cambie?
- **Pregunta:** ¿avisamos al cliente (push/in-app) cuando el entrenador fija o
  cambia el mensaje?

### 2.14 Plan inverso

- El reparto 40/30/20/10 y el número de semanas son una recomendación, no
  un modelo fisiológico validado. El entrenador puede editar cada semana.
- Solo puede existir un plan activo por cliente (DRAFT/PUBLISHED); para crear
  otro hay que borrar el borrador o archivar el publicado (P-10).
- La creación no es transaccional: si falla un paso, la limpieza es
  best-effort. Valorar una RPC transaccional si aparece el problema.
- **Pregunta:** ¿el reparto de bloques debe depender de la oposición, del
  número de sesiones o del historial del cliente?
- **Pregunta:** ¿la generación debe asignar plantillas por categoría
  (fuerza/cardio/mixto) en lugar de ciclarlas en orden?
- **Pregunta:** ¿el entrenador debe poder duplicar un plan de otro cliente o
  guardar plantillas de plan reutilizables?

### 2.15 Semana publicada

- Publicar deja el plan en solo lectura; para cambiar algo hay que
  despublicar. El cliente no recibe aviso al publicar.
- **Pregunta:** ¿notificamos al cliente al publicar o al empezar una semana
  nueva?
- **Pregunta:** ¿queremos edición en caliente con aviso ("semana
  actualizada") en lugar de obligar a despublicar?
- **Pregunta:** ¿archivamos planes antiguos al crear uno nuevo (hoy el plan
  activo es único y no hay UI de archivar)?
- **Pregunta:** ¿el cliente necesita una pantalla con el plan completo o
  basta la tarjeta de la semana actual?

### 2.16 Contexto de la cola de ajustes

- "Días disponibles" se ha interpretado como días hasta el examen, no como
  disponibilidad semanal del cliente (no existe ese dato). **Pregunta:** ¿es lo
  que queremos o hace falta un calendario de disponibilidad?
- La adherencia usa 14 días y entrenamientos no cancelados; el RPE medio solo
  de completados con RPE. **Pregunta:** ¿la ventana debe ser 7 días, 14 o la
  semana del plan?
- La RLS de `profiles` no expone clientes de grupo que no sean clientes
  personales; en esos casos los días hasta el examen quedan vacíos. Es una
  deuda de visibilidad, no un fallo de la cola.
- El cálculo carga todo el historial de entrenamientos de los clientes
  implicados; con años de datos conviene una consulta por rango de fechas.

### 2.17 Asignación masiva por semanas

- La repetición crea una sesión por fecha y miembro del grupo; con muchos
  miembros y semanas puede generar cientos de filas.
- El duplicado copia entrenamientos y ejercicios, pero no notas de sesión,
  RPE, check-in, comentarios ni resultados (correcto para una copia limpia).
- **Pregunta:** ¿la repetición debe saltar festivos o días sin disponibilidad?
- **Pregunta:** ¿conviene un límite duro de sesiones por operación (p. ej. 200)
  y un aviso antes de crear?
- **Pregunta:** ¿el duplicado debe permitir elegir origen/destino o siempre
  semana anterior → actual?

### 2.18 Cortes y coeficientes

- El reemplazo del baremo no es transaccional: si falla el insert tras el
  delete, el baremo anterior se pierde. Valorar una RPC transaccional.
- Las pruebas con baremo no se pueden borrar (FK sin cascade), lo que protege
  datos pero puede bloquear la limpieza de pruebas antiguas.
- **Pregunta:** ¿los coeficientes y cortes son por convocatoria o deberían
  heredarse de una plantilla de baremo reutilizable?
- **Pregunta:** ¿la resolución de bandas por edad debe usar la edad del cliente
  o la edad a fecha de examen? Hoy P-14 decidirá con la edad disponible.
- **Pregunta:** ¿hace falta soportar pruebas con puntuación máxima por tramos
  además del máximo global?

### 2.19 Nota estimada

- La nota 0-10 solo se muestra con el simulacro completo y máximos en todas
  las pruebas; con datos parciales se muestran puntos/delta. **Pregunta:** ¿es
  lo deseado o queremos una nota provisional?
- El caso de uso calcula con el usuario en sesión; el entrenador que abre el
  resumen de un cliente verá un error de nota. Habría que añadir `clientId` al
  contrato.
- La unidad de la marca se toma del catálogo de pruebas; el `TestResult` no
  guarda la unidad. **Pregunta:** ¿normalizamos las marcas para evitar
  confusiones cm/m?
- **Pregunta:** ¿la "prueba que más penaliza" debe ser la de menor ratio o la
  que más puntos resta al corte global?

### 2.20 Informe post-simulacro

- Siempre se generan hasta 2 prioridades; no se pueden añadir, quitar ni
  reordenar antes de firmar (solo editar el entrenamiento convertido).
- La conversión usa el próximo lunes a las 18:00 por defecto, sin selector de
  fecha en la UI.
- **Pregunta:** ¿el entrenador debe poder editar las prioridades antes de
  firmar (texto/objetivo)?
- **Pregunta:** ¿la conversión debe pedir fecha/hora o crear un borrador de
  entrenamiento editable?
- **Pregunta:** ¿el cliente debe ver el informe solo si está firmado (hoy sí)
  y recibir aviso al firmarse?

### 2.21 Checklist de inscripción

- El recordatorio se crea al abrir la convocatoria (dedupe diario), no con un
  cron servidor. Si el cliente no abre la app, no hay recordatorio.
- Eliminar un item borra el progreso de todos los clientes para ese item;
  editar el título ya no lo borra.
- **Pregunta:** ¿configuramos un cron diario (Edge Function + pg_cron) para el
  recordatorio aunque el cliente no abra la app?
- **Pregunta:** ¿los items deben ser una plantilla reutilizable entre
  convocatorias?
- **Pregunta:** ¿el entrenador debe ver el progreso de cada cliente en su ficha
  (hoy el repositorio lo permite, pero no hay UI)?

### 2.22 Audio y vídeo

- v1 usa selector de archivos, no grabación in-app. El requisito original
  hablaba de nota de voz/vídeo de 15-30 s; el backend acepta 1-60 s.
- Las URLs firmadas caducan en 1 h; el detalle las renueva al reabrir, pero una
  reproducción larga podría caducar.
- El vídeo se abre con el reproductor externo; el audio se reproduce in-app.
- **Pregunta:** ¿implementamos grabación con micrófono/cámara (permisos,
  compresión, duración) en Android e iOS?
- **Pregunta:** ¿las URLs deben durar más o renovarse durante la reproducción?
- **Pregunta:** ¿el vídeo debe reproducirse in-app (Media3/AVPlayer) o vale el
  reproductor del sistema?

### 2.23 Grupo como pertenencia

- La RLS de grupos/perfiles impedía contar miembros desde el cliente; se
  resolvió con la RPC `get_group_pulse` que solo devuelve agregados.
- Puede haber varios retos solapados; el pulso usa el más reciente.
- **Pregunta:** ¿un reto por grupo y semana, con reinicio automático?
- **Pregunta:** ¿notificamos a los miembros cuando se alcanza el reto?
- **Pregunta:** ¿el reto debe poder incluir marcas o solo participación
  (hoy solo cuenta entrenamientos completados)?

### 2.24 Retos persistentes

- El no solapamiento se valida en el caso de uso, no con constraint de
  exclusión; una carrera podría crear dos retos solapados.
- La política SELECT de progreso permite a un miembro leer filas con
  `client_id` (la app solo usa el agregado).
- El trigger es AFTER UPDATE: un INSERT directo ya COMPLETED no cuenta.
- **Pregunta:** ¿cerramos la lectura por miembro (vista/RPC solo agregada)?
- **Pregunta:** ¿los retos se reinician automáticamente cada semana o los crea
  el entrenador?
- **Pregunta:** ¿notificamos también cada avance o solo al completar el reto?

### 2.25 Widget y recordatorios

- El widget solo se actualiza cuando Inicio vuelve a cargar; si el cliente
  crea/edita un entrenamiento y no vuelve a Inicio, la caché queda vieja.
- WorkManager no es una alarma exacta; puede retrasarse en Doze.
- La adición del widget al launcher es manual; la preview ya renderiza.
- **Bloqueo:** iOS WidgetKit y UNUserNotificationCenter requieren un target
  Xcode y un Mac; no se puede validar aquí.
- **Pregunta:** ¿queremos actualizar la caché desde más pantallas o con un
  worker de fondo?
- **Pregunta:** ¿el recordatorio debe ser una hora fija o depender del
  entrenamiento del día?

### 2.26 Compartir progreso y archivos

- El PNG usa deflate «stored»: no hay compresión y una tarjeta grande pesa
  varios MB. La alternativa es un expect/actual con zlib/Skia o un deflate
  Huffman fijo.
- `GraphicsLayer.toImageBitmap()` puede fallar en Android muy antiguo; se
  captura la excepción y se muestra un error, pero no hay fallback a un
  bitmap nativo.
- El PDF es de progreso (agregados y marcas), no el informe mensual con
  entrenamientos de F-17.
- En iPad, `UIActivityViewController` necesita
  `popoverPresentationController`; hoy se asume iPhone.
- El CSV se escribe en UTF-8 sin BOM. Excel en Windows puede abrir mal los
  acentos al hacer doble clic; se podría añadir BOM o documentar la
  importación.
- **Pregunta:** ¿merece la pena comprimir el PNG a costa de un expect/actual?
- **Pregunta:** ¿el informe PDF debe incluir entrenamientos y periodo mensual
  (F-17) o basta el progreso deportivo?
- **Pregunta:** ¿compartimos también la tarjeta como texto para clientes que
  no quieran imagen?

### 2.27 Dos paneles, accesibilidad y movimiento

- El umbral de dos paneles es 840 dp de ventana, aunque el rail reste ancho al
  contenido. En 840–900 dp el detalle queda justo; se validó a 1066 dp.
- En tablet, el atrás del sistema no limpia la selección del cliente: no hay
  `BackHandler` común. Se limpia al cambiar de cliente/pestaña o desvincular.
- Las instancias de ViewModel por cliente se retienen en el store de Main
  durante la sesión; no se refrescan si cambian desde otra pantalla.
- `MonthlyCalendarScreen.DayCell` mide ~44 dp en pantallas de 320 dp. Forzar
  48 dp exige 336 dp para 7 columnas y rompería la rejilla.
- El FAB global de notificaciones se oculta en Estadísticas y Calendario para
  no tapar compartir ni el selector de mes; el badge de Perfil sigue visible.
- Reduce motion se lee del sistema; si el usuario cambia el ajuste con la app
  abierta, Android lo aplica en vivo y iOS al recibir la notificación.
- **Pregunta:** ¿queremos un botón explícito para cerrar el detalle en tablet?
- **Pregunta:** ¿la selección de cliente debe sobrevivir al cambio de pestaña
  o limpiarse siempre?
- **Pregunta:** ¿los ViewModels por cliente deben desecharse al cambiar de
  selección para no acumular memoria?

### 2.28 Delta y tendencia en pruebas de tiempo

- El delta de la tarjeta usa una tolerancia relativa del 2 % para reps, metros y
  puntos, pero del 0,5 % para tiempo. Con el 2 % anterior, 14:08 → 13:58 se
  mostraba como «Sin cambios» (10 s < 17 s de umbral).
- La regresión de tendencia mantiene su umbral del 2 %: mide dirección a largo
  plazo, no el último salto. Por eso el delta puede ser «mejora» y la tendencia
  «estable» sin contradecirse.
- Se retiró la tarjeta «Mejoras consecutivas» porque la gráfica de evolución y
  el chip de tendencia ya cubren esa información.
- **Pregunta:** ¿la tolerancia de tiempo debería ser absoluta (1 s) en lugar de
  relativa (0,5 %)? En pruebas de 50 m, 0,5 % son centésimas; en 1.000 m, ~1 s.
- **Pregunta:** ¿queremos explicar el delta con signo («-10 s») o con lenguaje
  («10 s más rápido»)?

## 3. Bloqueos externos (no se pueden resolver desde el código)

| Bloqueo | Qué falta | Tarea afectada |
|---|---|---|
| SMTP | Proveedor y dominio verificado | Registro real, P-01 en producción |
| Apple Developer | Cuenta, certificados, APNs, Mac | Push iOS, Google iOS, P-28 |
| Tiendas | Fichas, firma, credenciales, CI | P-28 |
| Pagos | RevenueCat/Stripe, productos y precios | P-24, P-25, P-26 |
| Dominio | Compra y DNS | Legal público, marketing |
| Revisión legal | Texto definitivo y base jurídica | RGPD |

## 4. Verificaciones E2E ya realizadas (evidencia)

- **P-01 entrenador:** usuario creado con `pending_invite_code=P01TEST8`;
  tras login, `profiles.trainer_id` = entrenador, invitación en `ACCEPTED` y
  código limpiado. Verificado en AVD `divvyup`.
- **P-01 grupo:** usuario con `pending_invite_code=EJER26`; la primera prueba
  destapó que la RLS ocultaba `trainer_groups` y el join fallaba. Se añadió la
  RPC `join_group_by_code` y se validó de nuevo: membresía `ACTIVE` en el
  grupo `EJER26`.
- **RGPD:** exportación JSON y borrado de cuenta probados contra Supabase con
  usuarios reales; el borrado devolvió `{"success":true}` y las filas
  relacionadas desaparecieron.
- **Push Android:** notificación real recibida en AVD.
- **Chat Realtime:** mensaje recibido sin refrescar en AVD.
- **P-22:** en AVD se generó un PNG 909×1176 válido, un PDF 1.4 del que
  `pdftotext` extrajo acentos correctos y un CSV adjunto sin prefijo. El
  arreglo del FAB se comprobó con una notificación sin leer.
- **P-23:** en AVD tablet (1600×2560 a 240 dpi, 1066 dp) se vieron los dos
  paneles en calendario y clientes, se cambió de cliente sin datos residuales
  y se comprobaron las descripciones del calendario. Con
  `animator_duration_scale=0` los cambios de pestaña siguieron funcionando.
- **Suite:** 1100 tests, 0 fallos; `assembleDebug` y
  `compileKotlinIosSimulatorArm64` OK.
