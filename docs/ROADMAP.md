# Roadmap y estado de ejecución

> **Fuente única de verdad del producto y de la ejecución.** Sustituye a
> `IDEAS.md` y `EXECUTION_STATE.md`, que se eliminaron al consolidar la
> documentación el 2026-12-03. El modelo de negocio vive en
> [BUSINESS_MODEL.md](BUSINESS_MODEL.md); el comportamiento ya implementado,
> en [FEATURES.md](FEATURES.md).

- **Última actualización:** 2026-12-04.
- **Fase actual:** Fase 4 · Profundidad y retención (en curso).
- **Siguiente tarea:** P-21 · Offline (requiere decidir alcance y tecnología).
  P-22 y P-23 están hechas; la Fase 5 depende de pagos y cuentas de tienda.
- **Estado de código:** `androidApp:assembleDebug` y
  `compileKotlinIosSimulatorArm64` OK el 2026-12-04. Árbol limpio; 39 commits
  locales por delante de `origin/master`.
- **Tests:** 1101 tests, 0 fallos (2026-12-04).

## 0. Cómo usar este documento (para agentes)

1. Lee este documento, [FEATURES.md](FEATURES.md) y
   [BUSINESS_MODEL.md](BUSINESS_MODEL.md) antes de tocar código.
2. Revisa `git status` y el diff actual. Hay trabajo en curso sin commitear.
3. Toma la primera tarea **Pendiente** de la fase actual. Si está bloqueada,
   pasa a la siguiente y anota el bloqueo.
4. Define el contrato de datos antes de la UI. Si toca dominio, datos o
   Supabase, delega en `backend`; si toca pantallas, navegación o tema,
   delega en `ux`.
5. Implementa con tests de dominio o ViewModel. No añadas dependencias sin
   justificar compatibilidad Android + iOS.
6. Verifica con los comandos de la sección 8.
7. Actualiza este documento: marca la tarea, añade una línea a la bitácora,
   cambia la fecha y el "siguiente". Si cambia el comportamiento, actualiza
   `FEATURES.md`.
8. Si una tarea depende de una cuenta o credencial, no la inventes: anótala
   como bloqueada y sigue.

**Reglas del proyecto:** no leer ni modificar `local.properties` ni secretos;
no arrancar el emulador salvo petición explícita (si se arranca, apagarlo al
terminar); comentarios y textos de UI en español; código e identificadores en
inglés; Clean Architecture + MVI.

## 1. Tesis de producto

**Oppositrack no compite por decidir por el opositor; compite por ser la app
donde su entrenador le entrena.** El modo Coach (entrenador + cliente) es el
foso y el producto principal. El modo Solo (autónomo) es el producto de
entrada y el embudo monetizable.

No competimos de frente en plan automático, catálogo nacional de baremos ni
biblioteca de vídeos: son caros, son commodity y son el foso de OpositorPro,
Trenzia y ScaleFit. Competimos en hacer visible y fácil el trabajo del
entrenador: plan con autor, feedback anclado, revisión semanal, baremo de tu
convocatoria e informe de simulacro con prioridades.

La regla de diseño:

> Si una función puede existir sin entrenador, es una función de embudo.
> Si hace visible o más fácil el trabajo del entrenador, es una función de
> producto.

Detalle competitivo y modelo de negocio en
[BUSINESS_MODEL.md](BUSINESS_MODEL.md).

## 2. Estado actual

### Hecho y verificado

| Área | Estado |
|---|---|
| Auth email/contraseña + verificación + deep link | Completo en Android e iOS. Google Android completo; iOS stub. |
| Cliente: oposición, fecha de examen, cuenta atrás | Completo. |
| Entrenamientos libres, simulaciones, notas, duplicado | Completo. |
| Modo sesión: cronómetro, checks, descanso | Completo. |
| RPE y notas de sesión | Completo. |
| Progreso: gráficas, tendencia, heatmap, objetivos, CSV, share texto | Completo. |
| Simulacro completo por prueba | Completo; con nota estimada y informe post-simulacro. |
| Entrenador: clientes, grupos, plantillas, asignación, alertas | Completo. |
| Presencia del entrenador | Sello, check-in de 3 toques, revisión semanal y feedback anclado a sesiones y marcas. |
| Chat 1:1 con Realtime | Completo; sin paginación ni indicador de escritura. |
| Notas de voz y vídeo en sesiones | Completo con selector de archivos (v1); grabación in-app pendiente. |
| Notificaciones in-app + push Android | Completo en Android; iOS pendiente de APNs. |
| Convocatorias | Completo; sin seed ni recordatorios. |
| Onboarding de producto, logros locales | Completo; sin plan inicial ni retos. |
| Tests de dominio/datos/ViewModel | 1101 tests rápidos con fakes. |
| Build Android e iOS | Última verificación documentada: OK. |
| RGPD | Política pública, exportación JSON, borrado de cuenta y consentimiento en el registro. |

### Parcial o pendiente

| Tema | Qué falta |
|---|---|
| Plan con autor | Asignación masiva por semanas; el plan inverso, la semana publicada y la cola con contexto ya están hechos. |
| Baremo | Completo: cortes/coeficientes por convocatoria y nota estimada del simulacro. |
| Convocatorias | Seed, checklist de inscripción y recordatorios. |
| Chat | Paginación, indicador de escritura y adjuntos visibles. |
| Compartir | Imagen renderizada y PDF; hoy solo texto/CSV. |
| Onboarding | No genera plan inicial. La invitación de entrenador/grupo ya se captura en el registro (P-01). |
| Pagos | Placeholder; sin RevenueCat ni entitlements. |
| Offline | No implementado. |
| Widgets, Health, Google iOS, push iOS | Bloqueados por integración externa. |
| Release y tiendas | Sin firma, R8, CI ni fichas. |

## 3. Fases

Cada fase tiene un objetivo, un alcance cerrado y criterios de aceptación. No
se abre la siguiente hasta cerrar la anterior salvo que la tarea esté
bloqueada por un servicio externo.

| Fase | Estado | Dependencia |
|---|---|---|
| 0 · Embudo y presencia | Cerrada | Nada. |
| 1 · Presencia y bucle de ajuste | Cerrada | Fase 0. |
| 2 · Plan con autor | Cerrada | Fase 1. |
| 3 · Baremo y simulacro | Cerrada | Fase 2 y datos de la convocatoria. |
| 4 · Profundidad y retención | En curso | Fase 3. |
| 5 · Publicación y escala | Pendiente y paralelizable | Servicios externos. |
| 6 · Web complementaria | Opcional, después de Fase 4 | Fase 4 y decisión de coste. |

### Fase 0 · Embudo y presencia (1-2 semanas) — CERRADA

**Objetivo:** que un cliente invitado por un entrenador entienda en 30 segundos
que su entrenador está dentro, y que el cliente vinculado vea su sello y su
check-in en el día a día.

| ID | Tarea | Criterio de aceptación | Depende de |
|---|---|---|---|
| P-01 | Onboarding de invitación | El registro acepta un código opcional: 8 caracteres vincula al entrenador; 6 une al grupo. Tras crear la cuenta, la acción se ejecuta automáticamente o con un tap; si falla, se puede omitir y continuar. La pantalla dice "Tu entrenador te espera" o "Tu grupo te espera". Tests de ViewModel y navegación. **Hecho 2026-12-03**: verificado en AVD con código de entrenador y de grupo; el join de grupo usa la RPC `join_group_by_code`. | Casos de uso `JoinTrainerByCodeUseCase` y `JoinGroupByCodeUseCase` (ya existen). |
| P-02 | Sello del entrenador | Las tarjetas y el detalle de un `TRAINER_ASSIGNED` muestran "Preparado por tu entrenador" (o el nombre si ya está cargado). No aparece en libres, notas ni simulaciones del cliente. **Hecho 2026-12-03**: verificado en AVD en calendario, dashboard y detalle; libre y simulación sin sello. | Nada. |
| P-03 | Compartir grupo desde el cliente | El cliente copia o comparte el código de 6 caracteres de su grupo desde su ficha. **Hecho 2026-12-03**: verificado en AVD; código `EJER26` visible en "Mi Entrenador → Mis Grupos" y snackbar "Código copiado". | Grupos existentes. |
| P-04 | Check-in de 3 toques | Al completar una sesión, además de RPE y notas, se registran sueño, dolor y energía (1-5). Se guardan y el entrenador los ve en la ficha del cliente. Migración idempotente y tests. **Hecho 2026-12-03**: verificado en AVD desde detalle y desde "Finalizar" de Inicio; editar solo RPE conserva el check-in; el entrenador lo ve en la ficha. | Migración nueva. |

**Archivos de arranque:** `presentation/auth/register/RegisterScreen.kt` y
`RegisterViewModel.kt`, `presentation/onboarding/OnboardingScreen.kt`,
`presentation/navigation/NavGraph.kt`, `presentation/profile/ProfileViewModel.kt`
(la lógica de vinculación ya existe), `domain/model/Training.kt`,
`data/repository/TrainingRepositoryImp.kt`,
`presentation/training/detail/SessionFeedbackDialog` y
`presentation/trainer/clientdetail/ClientDetailScreen.kt`.

**Salida:** el canal entrenador→cliente deja de tener fricción y el cliente
siente presencia desde el primer día.

### Fase 1 · Presencia y bucle de ajuste (2-3 semanas) — CERRADA

**Objetivo:** que el cliente sienta que su entrenador le sigue y que el
entrenador pueda actuar sin salir de la app.

| ID | Tarea | Criterio de aceptación | Depende de |
|---|---|---|---|
| P-05 | Estado de revisión semanal | El entrenador marca "semana revisada" en la ficha del cliente; el cliente ve "Revisado el [fecha]" en Inicio. Se guarda por cliente y semana. **Hecho 2026-12-03**: verificado en AVD; marcar, desmarcar y banner del cliente. | P-04, migración. |
| P-06 | Feedback anclado | El entrenador comenta una sesión o una marca; el comentario aparece en el detalle y en Inicio, no solo en el chat. **Hecho 2026-12-03**: verificado en AVD con comentarios en sesión y marca, feed "Feedback de tu entrenador" en Inicio y navegación "Ver sesión". | Modelo de comentario anclado. |
| P-07 | Pedir ajuste | El cliente envía una solicitud con motivo (no puedo hoy, me duele, me ha costado, subir carga, cambio de fecha). El entrenador la ve en una cola, la resuelve y el cliente ve el estado. **Hecho 2026-12-04**: verificado en AVD; crear desde la sesión, cola con contador, resolver con nota y estado "Resuelta" en "Mis solicitudes". | P-06, notificaciones. |
| P-08 | Comentario fijado | El entrenador fija un mensaje por cliente o grupo; el cliente lo ve destacado en Inicio. **Hecho 2026-12-04**: verificado en AVD con fijado directo y de grupo, edición/desfijado y tarjetas destacadas en Inicio. | Nada. |

**Salida:** el chat deja de ser el único canal; la relación queda anclada a
datos y el entrenador tiene una cola de acción.

### Fase 2 · Plan con autor (3-4 semanas) — CERRADA

**Objetivo:** que el plan tenga responsable visible y que ajustarlo cueste
minutos, no una conversación de WhatsApp.

| ID | Tarea | Criterio de aceptación | Depende de |
|---|---|---|---|
| P-09 | Plan inverso desde la fecha de examen | El entrenador genera un borrador de semanas/bloques a partir de la fecha y las plantillas; es editable y no se publica solo. **Hecho 2026-12-04**: verificado en AVD; plan DRAFT de 15 semanas, edición de bloque/foco y cambio de plantillas. | Fecha de examen, plantillas. |
| P-10 | Semana publicada | El cliente ve "Semana X de Y · preparada por [entrenador]"; el entrenador publica o despublica. **Hecho 2026-12-04**: verificado en AVD; publicar, tarjeta del cliente con semana/bloque/sesiones y despublicar. | P-09, P-02. |
| P-11 | Cola de ajustes con contexto | Cada solicitud muestra adherencia, RPE medio, última marca y días disponibles antes de decidir. **Hecho 2026-12-04**: verificado en AVD con adherencia 67% (2/3), RPE 6.5, última marca, examen en 101 días y sesión ancla, en la cola y en el diálogo de resolución. | P-07, datos de progreso. |
| P-12 | Asignación masiva por semanas | Asignar una plantilla a un grupo durante N semanas en menos de 5 minutos, con opción de duplicar la semana anterior. **Hecho 2026-12-04**: verificado en AVD con 4 semanas × 3 días (12 sesiones) y duplicado de la semana anterior con grupo/plantilla/hora preservados. | Plantillas y grupos. |

**Salida:** el cliente percibe un macrociclo sin que exista un motor adaptativo;
el entrenador ahorra horas de gestión.

### Fase 3 · Baremo y simulacro (3-4 semanas) — CERRADA

**Objetivo:** que el cliente sepa cuánto le falta de verdad y qué hacer esta
semana, usando la convocatoria que valida su entrenador.

| ID | Tarea | Criterio de aceptación | Depende de |
|---|---|---|---|
| P-13 | Convocatoria con cortes y coeficientes | El entrenador configura pruebas, cortes por género/edad, coeficientes, fuente y fecha. RLS: solo el entrenador creador edita; el cliente lee. **Hecho 2026-12-04**: verificado en AVD con una banda de 50 m (Todos, 18-30, corte 9 s, coef. 2, máx. 20, BOE) y lectura del cliente sin edición. | F-04, F-05. |
| P-14 | Nota estimada y puntos que faltan | El simulacro muestra nota estimada, delta al corte y prueba que más penaliza. Si faltan datos, muestra apto/no apto y distancia al corte, sin inventar. **Hecho 2026-12-04**: verificado en AVD con nota 7,0/10, +7 puntos, peor prueba y desglose; fallback sin baremo cubierto por tests. | P-13. |
| P-15 | Informe post-simulacro | Genera dos prioridades para las próximas dos semanas; el entrenador las firma y las convierte en entrenamientos con un tap. **Hecho 2026-12-04**: verificado en AVD; informe con 2 prioridades, firma, conversión a TRAINER_ASSIGNED y lectura del cliente. | P-14, P-10. |
| P-16 | Checklist de inscripción | Documentos, tasas y plazo con estado hecho/pendiente y recordatorio push. **Hecho 2026-12-04**: verificado en AVD; cliente marca Tasas, recordatorio creado y edición del DNI conserva el progreso. | F-05, push Android. |

**Salida:** el simulacro termina en un plan, no en una tabla. Es la función que
más se acerca al valor de un preparador humano.

### Fase 4 · Profundidad y retención (4-6 semanas) — EN CURSO

| ID | Tarea | Criterio de aceptación | Depende de |
|---|---|---|---|
| P-17 | Feedback con audio o vídeo corto | El cliente adjunta una nota de voz o vídeo de 15-30 s a una sesión; el entrenador responde con audio/texto. **Hecho 2026-12-04**: verificado en AVD con selector de audio, subida al bucket privado, reproducción y borrado por el entrenador; grabación in-app queda pendiente. | P-06, Storage. |
| P-18 | Grupo como pertenencia | "Hoy entrenan 8 de tu grupo", reto colectivo y mensaje fijado, sin ranking de marcas por defecto. **Hecho 2026-12-04**: verificado en AVD con 1 de 2, reto 1/5, mensaje fijado y borrado del reto; los agregados usan RPC SECURITY DEFINER para no exponer miembros. | Grupos, P-08. |
| P-19 | Retos semanales persistentes | Retos con progreso y notificación; no se recalculan solo al abrir. **Hecho 2026-12-04**: verificado en AVD; trigger al completar, progreso 2/2 persistido y notificación "Reto completado". | F-23. |
| P-20 | Widget y recordatorios | Widget con próximo entrenamiento, racha y cuenta atrás; recordatorios locales configurables. **Hecho 2026-12-04 (Android)**: widget con RemoteViews y caché, recordatorio diario con WorkManager; iOS bloqueado por WidgetKit/Mac. | Integración nativa. |
| P-21 | Offline | Lectura del plan y registro de sesiones sin conexión, con cola de sincronización. | SQLDelight/Room + sync. |
| P-22 | Share imagen/PDF | Tarjeta de progreso renderizada e informe PDF; el CSV deja de compartirse como texto. **Hecho 2026-12-04**: PNG real (909×1176), informe PDF 1.4 con acentos y CSV adjunto; verificado en AVD. | F-24, F-27. |
| P-23 | Accesibilidad, movimiento y dos paneles | V-06, V-07 y V-05 (maestro-detalle en tablet). **Hecho 2026-12-04**: dos paneles a ≥840 dp en calendario y clientes, contraste WCAG AA con tests, 48 dp en controles personalizados, transiciones de 240/260 ms y reduce motion Android/iOS; verificado en AVD móvil y tablet. | Nada. |

### Fase 5 · Publicación y escala (paralelizable)

| ID | Tarea | Criterio de aceptación | Depende de |
|---|---|---|---|
| P-24 | Coach de pago | Entitlements de plazas, paywall del entrenador, restauración y webhook. | RevenueCat + productos en tiendas. |
| P-25 | Solo Premium | Paywall del cliente, entitlements y gestión de suscripción. | RevenueCat + productos. |
| P-26 | Revisión puntual | Un cliente Solo puede pedir una revisión de plan a un entrenador; pago único o incluido. | P-24, P-25. |
| P-27 | RGPD y confianza | Hecho: política pública, exportación JSON, borrado de cuenta y consentimiento en el registro. Pendiente revisión legal y URL en tiendas. | Edge Function + legal. |
| P-28 | Release y tiendas | Firma, R8, versionado, CI, fichas y backups. | Credenciales y cuentas. |
| P-29 | Plan de arranque Solo | Plan de 4 semanas por reglas (días disponibles, oposición y fecha), editable y sin pretender ser adaptativo. | P-25. |

### Fase 6 · Web complementaria (opcional, después de Fase 4)

**Decisión:** no hacer una web espejo de toda la app. Una segunda UI completa
duplica mantenimiento, auth, diseño y soporte, y la experiencia de entrenar
sigue siendo móvil. Sí hacer una web **complementaria** que cubra los trabajos
que se hacen mejor con teclado y pantalla grande:

| ID | Tarea | Criterio de aceptación | Depende de |
|---|---|---|---|
| P-30 | Landing pública y checkout | Página pública con propuesta de valor, precios, legal y alta de entrenador. Checkout web para Coach (factura y sin comisión de tienda). | P-24, RGPD. |
| P-31 | Consola web del entrenador | Misma cuenta y datos que la app: clientes, grupos, plantillas, planificación, informes y export. Solo las acciones que ya existen; no duplicar el modo sesión. | Fase 2 y P-24. |
| P-32 | Portal web del cliente | Solo lectura y gestión: plan, progreso, historial, pagos, perfil y export. Sin cronómetro ni modo sesión. Incluido en Solo Premium y Coach. | P-25, P-31. |
| P-33 | Admin interno | Soporte, métricas, cuentas y moderación, protegido con Cloudflare Access. | P-30. |

**Stack recomendado:** Cloudflare Pages/Workers para entrega, R2 para assets,
Turnstile para formularios, Access para admin y WAF/rate limiting. Supabase
sigue siendo el backend (Auth, PostgREST, Realtime, Storage); no mover lógica
de negocio crítica a Workers ni exponer la `service_role` en el frontend. La
web usa la clave anónima y RLS.

**Por qué no Compose Multiplatform Web:** el proyecto no tiene target web y la
UI móvil no es una consola de escritorio. Compartir dominio y contratos sí;
compartir la UI no compensa el coste de adaptación. La web se escribe aparte
(Astro, Next.js o SvelteKit) y consume el mismo Supabase.

**Coste:** la infraestructura es barata (Cloudflare Free/Pro y Supabase Pro,
del orden de 0-60 $/mes al inicio); el coste real es el desarrollo y el
mantenimiento de una segunda UI. Por eso se hace después de validar el B2B y
solo si los entrenadores lo piden.

## 4. Backlog heredado y no objetivos

### Pendientes que no están en las fases anteriores

| ID | Tema | Decisión |
|---|---|---|
| F-02 | Marca soñada por prueba | Fase 4, si el objetivo personal se queda corto. |
| F-03 | Orden/descansos encadenados y RPC transaccional del simulacro | Fase 3, junto a P-13. |
| F-07 | Predicción de marca | Solo con 6-8 resultados y banda de confianza; no prometer precisión. |
| F-09 | Sueño estructurado y carga semanal | P-04 cubre el check-in; la carga semanal, Fase 4. |
| F-14 | Copiar semana completa | P-12. |
| F-15 | Endpoint batch de alertas | Fase 4, rendimiento. |
| F-16 | Paginación e indicador de escritura del chat | Fase 4. |
| F-17 | Informe mensual PDF | P-22 ya genera un PDF de progreso; el informe mensual con entrenamientos sigue pendiente. |
| F-18 | Comparativa de grupo | Opcional y con consentimiento; no por defecto. |
| F-19 | Asistencia a sesiones | Evaluar; no está en el foco actual. |
| F-20 | Co-entrenador | Futuro, cuando haya gimnasios. |
| F-26 | Resumen mensual "wrapped" | Futuro, si hay datos y retención. |
| F-13 | Health Connect / HealthKit | Futuro; bloqueado por permisos y revisión de tienda. |
| — | UI de comentarios y adjuntos | El modelo/DDL existe, pero no hay pantalla y el esquema de adjuntos está desalineado con el DTO. Fase 4. |
| — | Tests de UI/Compose | No hay suite; añadir pruebas de pantallas críticas y screenshots en Fase 4. |
| V-08/V-09 | Cabecera compacta e Inicio con héroe | Fase 4, pulido visual. |
| V-12 | Mini gráfica en Registrar resultado | Fase 4, pulido visual. |

### No hacer

- Biblioteca de vídeos propia (F-10).
- Web espejo con todas las funciones de la app.
- Catálogo nacional de convocatorias/baremos mantenido por nosotros.
- Motor adaptativo con IA.
- Ranking global o por grupo por defecto (F-25).
- Gamificación vacía, planes nutricionales o red social abierta.
- Predicciones con pocos datos o IA generativa sin base medible.
- Cobrar al cliente por enlazar un entrenador.

## 5. Servicios externos y configuración

> Los secretos y su ubicación viven en [CREDENTIALS.md](CREDENTIALS.md). No
> pegar credenciales en este documento.

| Área | Estado | Qué falta | Bloquea |
|---|---|---|---|
| Supabase producción | Parcial | 18 tablas con RLS, 20 oposiciones y 92 pruebas; `opposition_calls` vacía. Push tokens, Realtime y bucket `legal` activos. Falta Site URL y redirects, SMTP propio, proveedor Google, leaked password protection, separar dev/prod y pipeline de migraciones. | Registro real, seguridad y despliegues. |
| Push Android | Hecho | Mantener token y webhook. | Nada crítico. |
| Push iOS | Pendiente | APNs, cuenta Apple, Firebase iOS, permiso y prueba en dispositivo. | Notificaciones y recordatorios en iOS. |
| Google iOS | Pendiente | SDK, URL scheme, sustituir el stub y probar. | Paridad de login. |
| Pagos | Pendiente | RevenueCat o Stripe, productos Coach/Solo, entitlements, webhook, restaurar compras, fiscalidad. | P-24, P-25, P-26. |
| Legal/RGPD | Hecho | Política y términos públicos en Edge Function `legal`; exportación y borrado con Edge Functions; consentimiento en el registro. | Tiendas y confianza. |
| Release/tiendas | Pendiente | Firma Android/iOS, R8, versionado, fichas, CI, backups y enlaces de compartir (`ProfileScreen` usa `com.oppositrack` e `id-oppositrack`, que aún no existen). | Publicación y marketing. |
| Salud/widgets | Android hecho (widget + recordatorios); iOS pendiente de WidgetKit/HealthKit. | Permisos y target iOS. |
| Datos oficiales | Pendiente | Baremo y convocatorias reales con fuente y fecha. | P-13, P-14, seed de convocatorias. |
| Cloudflare (web) | Pendiente | Cuenta, Pages/Workers, dominio, R2, Turnstile, Access, WAF y variables públicas de Supabase. | P-30 a P-33. |

**Orden recomendado:** Supabase producción → push iOS/Google iOS → legal →
release/tiendas → pagos → salud/widgets. Los pagos se activan cuando exista
negocio que cobrar; no antes.

## 6. Decisiones abiertas de producto

| Decisión | Recomendación | Estado |
|---|---|---|
| Plan inverso: ¿automático o asistido? | Borrador por reglas, editable y publicado por el entrenador. Nunca automático. | Recomendado. |
| Baremo: ¿nacional o del entrenador? | Del entrenador, con fuente y fecha. Sin catálogo nacional. | Recomendado. |
| Offline: ¿ahora o después? | Después de Fase 3. Es un proyecto en sí. | Recomendado. |
| Ranking de grupo | Desactivado por defecto; solo con consentimiento y seudónimo. | Recomendado. |
| Vídeos de ejercicios | No hacer biblioteca propia; vídeo del entrenador y corrección del cliente. | Recomendado. |
| Web: ¿espejo o complementaria? | Complementaria: landing + checkout, consola del entrenador y portal del cliente. Nunca espejo completo. | Recomendado. |
| Precio y empaquetado | Ver [BUSINESS_MODEL.md](BUSINESS_MODEL.md). | Pendiente de validar. |

## 7. Historial y bitácora

### Fases cerradas

| Fase | Contenido | Verificación |
|---|---|---|
| Fase 1 · Foco y pulido | Cuenta atrás, objetivo, modo sesión, RPE, duplicado, estadísticas, espaciado, skeletons, iconografía, cifras tabulares, rail. | 239 tests; Android e iOS OK; smoke test en AVD. |
| Fase 2 · Diferenciación | Simulacro completo, alertas, chat, share texto, CSV. | 331 tests; Android e iOS OK; migraciones aplicadas. |
| Fase 3 · Escala | Convocatorias, onboarding, logros. | 399 tests; Android e iOS OK; smoke test. |
| Fase 0 · Embudo y presencia | Invitación de entrenador/grupo en el registro, sello del entrenador, código de grupo compartible y check-in de 3 toques. | 465 tests; Android e iOS OK; P-01 a P-04 verificadas en AVD. |
| Fase 1 · Presencia y bucle de ajuste | Revisión semanal, feedback anclado, pedir ajuste y comentario fijado. | 630 tests; Android e iOS OK; P-05 a P-08 verificadas en AVD. |
| Fase 2 · Plan con autor | Plan inverso, semana publicada, cola de ajustes con contexto y asignación masiva. | 781 tests; Android e iOS OK; P-09 a P-12 verificadas en AVD. |
| Fase 3 · Baremo y simulacro | Cortes/coeficientes, nota estimada, informe post-simulacro y checklist de inscripción. | 939 tests; Android e iOS OK; P-13 a P-16 verificadas en AVD. |
| Extra dic 2026 | Push Android, chat Realtime, estadísticas, pulido y RGPD. | 437 tests documentados; push y Realtime verificados en AVD; exportación y borrado verificados contra Supabase. |

### Bitácora

| Fecha | Cambio | Verificación | Siguiente |
|---|---|---|---|
| 2026-12-03 | Documentación consolidada en ROADMAP + BUSINESS_MODEL; se eliminan IDEAS, EXECUTION_STATE y PRODUCT_STRATEGY. | Sin cambios de código; revisión de enlaces. | P-01. |
| 2026-12-03 | Decisión de web complementaria (Fase 6): landing/checkout, consola del entrenador y portal del cliente; no web espejo. | Sin cambios de código. | P-01; web después de Fase 4. |
| 2026-12-03 | RGPD: política y términos públicos, consentimiento en registro, exportación JSON y borrado de cuenta. | Edge Functions `legal`, `export-account-data` y `delete-account` desplegadas; export/delete probados con usuario real; 437 tests; Android e iOS OK. | P-01. |
| 2026-12-03 | P-01 · invitación en el registro (8 = entrenador, 6 = grupo), pantalla "Tu entrenador/grupo te espera" y aplicación automática tras el login. | 443 tests, 0 fallos; Android e iOS OK; E2E en AVD: `profiles.trainer_id` vinculado, invitación `ACCEPTED` y membresía de grupo creada. El join de grupo necesitó la RPC `join_group_by_code` porque la RLS ocultaba `trainer_groups` a quien aún no era miembro. | P-02. |
| 2026-12-03 | P-02 · sello "Preparado por tu entrenador" en tarjetas y detalle de `TRAINER_ASSIGNED`, solo para el cliente. | 450 tests, 0 fallos; Android e iOS OK; verificado en AVD: sello en dashboard, calendario y detalle; libre y simulación sin sello. | P-03. |
| 2026-12-03 | P-03 · código del grupo visible y "Copiar código" en "Mi Entrenador → Mis Grupos". | 450 tests, 0 fallos; Android e iOS OK; verificado en AVD con `EJER26` y snackbar "Código copiado". | P-04. |
| 2026-12-03 | P-04 · check-in de 3 toques (sueño, dolor, energía 1-5) en el diálogo de sensaciones, desde detalle y desde "Finalizar" de Inicio; resumen en la ficha del cliente. | 465 tests, 0 fallos; Android e iOS OK; verificado en AVD: guardado 4/2/3, editar solo RPE conserva el check-in, segundo guardado desde Inicio 3/1/5 y línea compacta visible en la ficha del entrenador. | P-05. |
| 2026-12-03 | P-05 · revisión semanal: tabla `weekly_reviews` (cliente/semana ISO), marcar/desmarcar en la ficha del entrenador y banner "Revisado el …" en Inicio del cliente. | 505 tests, 0 fallos; Android e iOS OK; verificado en AVD con `week_start=2026-11-30`: marcar, desmarcar, volver a marcar y banner del cliente. | P-06. |
| 2026-12-03 | P-06 · feedback anclado: `comments` con ancla a sesión o marca, comentarios en el detalle, hoja de comentarios por marca en el historial y feed "Feedback de tu entrenador" en Inicio. | 532 tests, 0 fallos; Android e iOS OK; verificado en AVD con comentario de sesión y de marca, y feed del cliente. Incluye fix de RLS para que el entrenador vinculado vea las marcas de su cliente. | P-07. |
| 2026-12-04 | P-07 · pedir ajuste: tabla `adjustment_requests`, 5 motivos, cola del entrenador con contador, resolución/descarte con nota, historial y cancelación del cliente, y notificaciones de solicitud/resolución. | 581 tests, 0 fallos; Android e iOS OK; verificado en AVD: solicitud desde una sesión, notificación al entrenador, cola con 1 pendiente, resolución con nota y estado "Resuelta" en el cliente. | P-08. |
| 2026-12-04 | P-08 · comentario fijado: tabla `pinned_messages` por cliente o grupo, tarjeta de gestión en ficha y detalle de grupo, y tarjetas destacadas en Inicio (directa y de grupo). | 630 tests, 0 fallos; Android e iOS OK; verificado en AVD con fijado directo y de grupo, edición/desfijado y visualización en Inicio. | P-09. |
| 2026-12-04 | P-09 · plan inverso: tablas `training_plans`, `plan_weeks` y `plan_week_templates`, generación de 15 semanas con bloques BASE/BUILD/PEAK/TAPER, edición de bloque/foco/notas y plantillas, siempre en borrador. | 676 tests, 0 fallos; Android e iOS OK; verificado en AVD: generación, edición semanal y cambio de plantillas; el cliente no ve el borrador. | P-10. |
| 2026-12-04 | P-10 · semana publicada: publicar/despublicar el plan (DRAFT ↔ PUBLISHED) con edición bloqueada al publicar, y tarjeta del cliente "Semana X de Y · preparada por [entrenador]" con bloque y sesiones. | 710 tests, 0 fallos; Android e iOS OK; verificado en AVD: publicar, tarjeta del cliente y despublicar. | P-11. |
| 2026-12-04 | P-11 · cola de ajustes con contexto: adherencia de 14 días, RPE medio, última marca, días hasta el examen y sesión ancla, calculados en lote y visibles en la cola y al resolver. | 750 tests, 0 fallos; Android e iOS OK; verificado en AVD con 2/3 de adherencia, RPE 6.5, marca de 50 m, examen en 101 días y ancla. | P-12. |
| 2026-12-04 | P-12 · asignación masiva por semanas: repetir una plantilla en un grupo durante N semanas y días, con resumen de fechas, y duplicar la semana anterior con entrenamientos y ejercicios. | 781 tests, 0 fallos; Android e iOS OK; verificado en AVD: 12 sesiones en 4 semanas y duplicado de la semana anterior. | P-13. |
| 2026-12-04 | P-13 · cortes y coeficientes: tabla `opposition_call_scores`, detalle de convocatoria y editor de bandas por prueba/género/edad con corte, coeficiente, máximo, fuente y fecha; lectura del cliente. | 824 tests, 0 fallos; Android e iOS OK; verificado en AVD: banda de 50 m guardada y visible en solo lectura para el cliente. | P-14. |
| 2026-12-04 | P-14 · nota estimada: cálculo de puntos por prueba con el baremo (TIME vs reps, coeficiente, máximo), nota 0-10 solo con simulacro completo, delta al corte, puntos que faltan, peor prueba y fallback apto/no apto. | 861 tests, 0 fallos; Android e iOS OK; verificado en AVD con nota 7,0/10, +7 puntos y peor prueba. | P-15. |
| 2026-12-04 | P-15 · informe post-simulacro: 2 prioridades generadas desde la nota, firma del entrenador y conversión con un tap en un TRAINER_ASSIGNED; lectura firmada para el cliente. | 890 tests, 0 fallos; Android e iOS OK; verificado en AVD: generar, firmar, convertir la prioridad 1 y leer el cliente en solo lectura. | P-16. |
| 2026-12-04 | P-16 · checklist de inscripción: items por convocatoria, progreso por cliente, editor con diff que conserva progreso y recordatorio diario con push. | 939 tests, 0 fallos; Android e iOS OK; verificado en AVD: toggle del cliente, recordatorio y edición del entrenador sin perder el progreso de Tasas. | P-17. |
| 2026-12-04 | P-17 · audio y vídeo: bucket privado, adjuntos con duración y URLs firmadas, selector de archivos, reproducción de audio in-app y borrado por autor/entrenador. | 965 tests, 0 fallos; Android e iOS OK; verificado en AVD: subida de WAV, reproducción y borrado con Storage limpio. | P-18. |
| 2026-12-04 | P-18 · grupo como pertenencia: pulso con "X de N entrenan hoy", reto colectivo y mensaje fijado, sin ranking; RPC agregada para contar miembros sin exponer identidades. | 1022 tests, 0 fallos; Android e iOS OK; verificado en AVD: cliente y entrenador ven 1 de 2, reto 1/5 y el entrenador lo elimina. | P-19. |
| 2026-12-04 | P-19 · retos persistentes: tabla de progreso, trigger al completar (sin dobles conteos), notificación CHALLENGE_COMPLETED y pulso con progreso almacenado; retos de 7 días sin solapamiento. | 1029 tests, 0 fallos; Android e iOS OK; verificado en AVD: 2 completados, progreso 2/2 y notificación. | P-20. |
| 2026-12-04 | P-20 · widget y recordatorios (Android): widget RemoteViews con próximo entrenamiento/racha/examen y caché, recordatorio diario configurable con WorkManager; corregido el divisor no permitido en RemoteViews y el snapshot que elegía entrenamientos pasados. | 1055 tests, 0 fallos; Android OK; iOS compila (widget/recordatorios iOS bloqueados). Verificado en AVD: preview del widget renderiza, caché P20/examen y recordatorio programado. | P-21. |
| 2026-12-04 | P-22 · compartir tarjeta/PDF y CSV como archivo: tarjeta renderizada a PNG con codificador propio, informe PDF 1.4 generado en commonMain y ShareFile con FileProvider/UIActivityViewController; los historiales adjuntan .csv en lugar de texto. | 1086 tests, 0 fallos; Android e iOS OK. Verificado en AVD: PNG 909×1176, PDF con acentos extraído con pdftotext y CSV sin prefijo. | P-23. |
| 2026-12-04 | P-23 · dos paneles, accesibilidad y movimiento: maestro-detalle a ≥840 dp (calendario y clientes), claves de ViewModel por cliente, contraste WCAG AA con tests, 48 dp en controles personalizados, transiciones de 240/260 ms y reduce motion Android/iOS. | 1100 tests, 0 fallos; Android e iOS OK. Verificado en AVD: tablet 1066 dp con ambos paneles, cambio de cliente sin datos residuales, reduce motion y descripciones de calendario; corregido el FAB que tapaba compartir. | P-21. |
| 2026-12-04 | Pulido de marca y estadísticas: logo de Oppositrack en el splash (anillo + chevron en Compose), retirada de la tarjeta «Mejoras consecutivas» y delta de tiempo con tolerancia del 0,5 % para que 14:08 → 13:58 cuente como mejora. | 1101 tests, 0 fallos; Android e iOS OK. | P-21. |
| 2026-12-04 | Ficha del cliente más limpia: «Esta semana» compacta y una sola tarjeta «Gestión del cliente» con plan, revisión y mensaje fijado en filas; las gráficas completas se consultan en la pestaña Estadísticas. | 1101 tests, 0 fallos; Android e iOS OK. | P-21. |

> Añade una fila por tarea cerrada. No borres las anteriores: el historial es
> el handoff para el siguiente agente.

## 8. Definición de terminado

Una tarea se considera cerrada cuando:

1. El código compila y el diff se ha revisado.
2. Hay tests de dominio o ViewModel para la lógica nueva.
3. `./gradlew :composeApp:testAndroidHostTest` pasa.
4. `./gradlew :androidApp:assembleDebug` pasa.
5. Si toca `commonMain` o `iosMain`,
   `./gradlew :composeApp:compileKotlinIosSimulatorArm64` pasa.
6. `FEATURES.md` refleja el comportamiento nuevo, si cambió.
7. Este documento tiene la tarea marcada, la bitácora actualizada y el
   "siguiente" correcto.
8. No se han añadido secretos ni dependencias sin justificar.

## 9. Referencias

- [FEATURES.md](FEATURES.md) — qué hace la app hoy y reglas de negocio.
- [BUSINESS_MODEL.md](BUSINESS_MODEL.md) — productos, precios, métricas y
  secuencia de monetización.
- [ARCHITECTURE.md](ARCHITECTURE.md) — capas, MVI, DI y navegación.
- [DATA_MODEL.md](DATA_MODEL.md) — tablas, RLS y migraciones.
- [DEVELOPMENT.md](DEVELOPMENT.md) — setup, build y troubleshooting.
- [TESTING.md](TESTING.md) — estrategia de tests y fakes.
- [REVIEW_NOTES.md](REVIEW_NOTES.md) — decisiones tomadas y preguntas abiertas para la revisión con producto.
- [CREDENTIALS.md](CREDENTIALS.md) — dónde va cada token.
- [docs/sql/README.md](sql/README.md) — orden de migraciones y seeds.
