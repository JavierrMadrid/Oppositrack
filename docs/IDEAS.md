# Ideas de producto y diseño

Documento de ideación, no de compromiso. Recoge funcionalidades y mejoras
visuales que encajan con el MVP actual. Antes de implementar, cada idea debe
convertirse en un plan con criterios de aceptación y reflejarse en
`FEATURES.md`.

## Cómo se prioriza

| Valor | Significado |
|---|---|
| **Impacto** | 1-5. Cuánto ayuda a que el opositor llegue mejor preparado y a que el entrenador ahorre tiempo. |
| **Esfuerzo** | **S** (< 1 semana), **M** (1-3 semanas), **L** (> 3 semanas). |
| **Confianza** | Alta si el dato ya existe o la UI es directa; baja si depende de datos externos o de terceros. |

Principios:

- El centro es la **preparación de una oposición con fecha**, no un gimnasio genérico.
- Nada de métricas que la app no pueda calcular con datos fiables.
- La comparación social es opcional, con consentimiento y seudónimo.
- El entrenador debe poder actuar, no solo mirar.

## Resumen

> **Implementado (dic 2026)**: F-01 (fecha de examen y cuenta atrás; el plan
> inverso sigue pendiente), F-02 (una marca personal por prueba; la marca
> soñada no está modelada), F-08 (sesión con cronómetro, checks y descanso),
> F-09 (RPE y notas; sueño/carga semanal pendientes), F-14 (duplicar un
> entrenamiento, no la semana completa), V-10 y V-11. El resto sigue siendo ideación.

### Apuestas

| ID | Idea | Impacto | Esfuerzo |
|---|---|---|---|
| F-01 | Cuenta atrás y plan inverso hasta la convocatoria | 5 | M |
| F-02 | Objetivo por prueba (mínimo, personal, soñado) | 5 | S/M |
| F-03 | Simulacro completo con puntuación global | 5 | L |
| F-04 | Nota/baremo estimado y comparación con cortes | 4 | M |
| F-15 | Panel de alertas del entrenador | 4 | M |
| F-16 | Chat entrenador-cliente | 4 | M |
| V-10 | Rediseño de Estadísticas (sparklines, heatmap, radar) | 5 | M |

### Quick wins

| ID | Idea | Esfuerzo |
|---|---|---|
| F-08 | Modo sesión: checks, cronómetro y descanso | S/M |
| F-09 | RPE y bienestar al terminar | S |
| F-14 | Duplicar entrenamiento o semana | S |
| F-24 | Tarjeta de progreso compartible | S |
| F-27 | Export CSV del historial | S |
| V-01 | Unificar espaciado, skeletons e iconografía | S |
| V-12 | Delta vs. resultado anterior y récord personal | S |

## Funcionalidades

### Núcleo opositor

#### F-01 · Cuenta atrás y plan inverso
- **Qué**: fecha de examen/convocatoria en el perfil y bloque destacado en Inicio
  con días restantes y qué toca esta semana.
- **Valor**: convierte el calendario en un plan; es el ancla emocional de la app.
- **Estado**: implementado el 2026-12-02 como **fecha de examen + cuenta atrás**
  (`profiles.exam_date`, tarjeta en Inicio y selector en Editar perfil). El plan
  inverso y el calendario de convocatorias siguen pendientes.
- **Técnico**: nuevo `profiles.exam_date` y, opcionalmente, `opposition_calls`
  para convocatorias oficiales. El plan semanal puede empezar como plantillas
  sugeridas, sin generación automática.
- **Riesgo**: no prometer un plan adaptativo si no hay datos suficientes.

#### F-02 · Objetivo por prueba
- **Qué**: tres marcas por prueba: mínima (corte), personal y soñada. Línea en la
  gráfica y barra de progreso hacia el objetivo.
- **Valor**: convierte "mejorar" en algo medible.
- **Estado**: implementado el 2026-12-02 como **una marca personal por prueba**
  (`test_goals`). El mínimo sigue viniendo de `passing_threshold`; la marca
  soñada no está modelada. El entrenador puede verla, no editarla.
- **Técnico**: tabla `test_goals (client_id, physical_test_id, target_value)` con
  una fila por par. `ProgressChart` distingue aprobado (terciario) y objetivo
  (secundario).
- **Riesgo**: el corte depende de la convocatoria; marcar la fuente y la fecha.

#### F-03 · Simulacro completo
- **Qué**: encadenar todas las pruebas de la oposición en una sesión, con orden,
  descansos, resultado por prueba y **puntuación global**.
- **Valor**: es lo más parecido al día del examen; hoy las simulaciones son de
  una prueba suelta.
- **Estado**: implementado el 2026-12-02 como **grupo de entrenamientos**
  `TEST_SIMULATION` unidos por `simulation_group_id`, con pantalla de creación y
  resumen. No hay orden/descansos encadenados ni nota global.
- **Técnico**: `CreateFullSimulationUseCase`, `GetFullSimulationSummaryUseCase`
  y columna `trainings.simulation_group_id`. La creación no es transaccional.
- **Riesgo**: grupo parcial si falla un insert; requiere RPC transaccional.

#### F-04 · Nota/baremo estimado
- **Qué**: puntuación global de la oposición sumando pruebas, con comparación
  con cortes de convocatorias anteriores si existen.
- **Valor**: el opositor entiende "cuánto me falta", no solo prueba a prueba.
- **Estado**: parcial. El resumen del simulacro cuenta aptos/suspendidos/
  pendientes, pero **no calcula nota ni baremo** porque faltan coeficientes y
  cortes oficiales.
- **Técnico**: ampliar `passing_criteria` con tabla de puntos o añadir
  `test_scoring`; función de cálculo en dominio con tests.
- **Riesgo**: sin datos de cortes, limitarse a "tu marca vs. exigencia".

#### F-05 · Calendario de convocatorias
- **Qué**: convocatorias por oposición y comunidad, con plazos de inscripción y
  recordatorios.
- **Valor**: evita perder una convocatoria, que es un fallo irreversible.
- **Estado**: implementado el 2026-12-02 con tabla `opposition_calls`, lectura
  autenticada y alta/borrado por entrenador. Cliente puede usar la fecha como
  `exam_date`. Sin seed ni recordatorios todavía.
- **Técnico**: `OppositionCallRepository`, 3 casos de uso y
  `OppositionCallsScreen`.
- **Riesgo**: mantenimiento de datos; sin convocatorias publicadas la pantalla
  queda vacía.

#### F-06 · Checklist de inscripción
- **Qué**: documentos, tasas y plazos por oposición, con estado hecho/pendiente.
- **Valor**: reduce ansiedad administrativa.
- **Técnico**: plantilla por oposición + estado local o tabla propia.
- **Riesgo**: contenido legal cambiante; marcar última revisión.

#### F-07 · Predicción de marca
- **Qué**: "a este ritmo alcanzas el corte el 12 de marzo", con banda de
  confianza y mínimo de resultados.
- **Valor**: orienta el esfuerzo; ya existe regresión lineal en progreso.
- **Técnico**: usar la regresión actual y mostrar intervalo; no usar IA.
- **Riesgo**: falsa precisión. Ocultar con menos de 6-8 resultados.

### Entrenamiento diario

#### F-08 · Modo sesión
- **Qué**: al abrir un entrenamiento, checks por ejercicio, progreso x/y,
  cronómetro y temporizador de descanso flotante.
- **Valor**: la app acompaña durante la sesión, no solo antes y después.
- **Estado**: implementado el 2026-12-02. El inicio se persiste en
  `trainings.started_at` y el check en `training_exercises.is_completed`; el
  cronómetro sobrevive a salir de la pantalla. Carga semanal y semáforo de
  recuperación siguen pendientes.
- **Técnico**: `StartTrainingSessionUseCase`, `SetExerciseCompletedUseCase` y
  `SessionCard`; las migraciones están aplicadas.
- **Riesgo**: que el temporizador se pierda al morir el proceso; el descanso es
  local, el tiempo de sesión se recalcula desde `started_at`.

#### F-09 · RPE y bienestar
- **Qué**: al completar, RPE (1-10), sensaciones, sueño y molestias; carga
  semanal y semáforo de recuperación.
- **Valor**: contexto para el entrenador y prevención de sobrecarga.
- **Estado**: implementado el 2026-12-02 como **RPE + notas** de sesión
  (`trainings.rpe`, `trainings.session_notes`). El sueño estructurado y la carga
  semanal siguen pendientes.
- **Técnico**: `UpdateTrainingFeedbackUseCase`, `SessionFeedbackDialog` y
  `SessionFeedbackCard`; el entrenador puede leer el feedback, no editarlo.
- **Riesgo**: no medicalizar la app; textos prudentes.

#### F-10 · Biblioteca de ejercicios
- **Qué**: ejercicios con vídeo/GIF, técnica, variantes y errores comunes,
  reutilizables en plantillas.
- **Valor**: mejora la ejecución y reduce dudas.
- **Técnico**: tabla `exercises` + Storage; reutiliza el patrón de adjuntos.
- **Riesgo**: producción de vídeo; empezar con los 20 ejercicios más usados.

#### F-11 · Modo offline
- **Qué**: lectura del plan y registro de resultados sin conexión, con cola de
  sincronización y resolución de conflictos.
- **Valor**: pistas y gimnasios sin cobertura.
- **Técnico**: SQLDelight o Room KMP, repositorios locales y sync.
- **Riesgo**: es un proyecto en sí; hacerlo después de estabilizar el modelo.

#### F-12 · Widget y recordatorios
- **Qué**: widget con próximo entrenamiento, racha y cuenta atrás; recordatorios
  locales configurables.
- **Valor**: devuelve al usuario a la app sin depender de push.
- **Técnico**: Glance en Android y WidgetKit en iOS; notificaciones locales.
- **Riesgo**: duplicar lógica de negocio en el widget; usar datos cacheados.

#### F-13 · Health Connect / HealthKit
- **Qué**: importar FC, pasos y calorías; zonas de FC por edad.
- **Valor**: enriquece el contexto sin pedir más al usuario.
- **Técnico**: APIs nativas con expect/actual; permisos y privacidad.
- **Riesgo**: revisión de App Store y Play; no bloquear el flujo si se deniega.

#### F-14 · Duplicar entrenamiento o semana
- **Qué**: repetir una sesión o copiar la semana anterior.
- **Valor**: ahorra creación manual, sobre todo al entrenador.
- **Estado**: implementado el 2026-12-02 para **un entrenamiento** con selector
  de fecha. Copiar la semana completa sigue pendiente.
- **Técnico**: `DuplicateTrainingUseCase` clona título, hora, ejercicios y
  metadatos; respeta el rol (cliente → libre/simulación, entrenador → asignado)
  y no copia notas, comentarios, resultados ni RPE.
- **Riesgo**: evitar duplicados accidentales; el selector de fecha confirma antes.

### Entrenador

#### F-15 · Panel de alertas
- **Qué**: clientes inactivos 7 días, racha rota, prueba suspendida dos veces,
  marca estancada y resultados sin revisar.
- **Valor**: el entrenador actúa sobre lo importante, no revisa todo.
- **Estado**: implementado en la lista de clientes con 4 reglas, una alerta por
  cliente y skeleton propio.
- **Técnico**: `TrainerAlertRules`, `TrainerAlertsCard` y carga batch de
  entrenamientos + resultados.
- **Riesgo**: N consultas de resultados por cliente; conviene un endpoint batch.

#### F-16 · Chat entrenador-cliente
- **Qué**: conversación directa además de los comentarios por entrenamiento.
- **Valor**: sustituye WhatsApp y deja el contexto en la app.
- **Estado**: implementado 1:1 con tabla `messages`, RLS, pantalla de chat y
  accesos desde ficha de cliente y “Mi Entrenador”. Sin realtime ni push.
- **Técnico**: `ChatRepository`, 4 casos de uso, `ChatScreen`; refresco manual.
- **Riesgo**: hilos largos sin paginación y sin aviso en tiempo real.

#### F-17 · Informe mensual PDF
- **Qué**: resumen por cliente o grupo: asistencia, marcas, tendencia y notas.
- **Valor**: entregable profesional para el entrenador.
- **Técnico**: generar en cliente o Edge Function; reutilizar gráficas.
- **Riesgo**: fuentes y paginación; empezar con CSV si el PDF se complica.

#### F-18 · Comparativa de grupo
- **Qué**: quién mejora, quién se estanca y distribución por prueba.
- **Valor**: gestión de grupo basada en datos.
- **Técnico**: agregados en dominio; cuidado con RLS y privacidad.
- **Riesgo**: comparar personas puede desmotivar; mostrar posición relativa
  solo si el grupo lo acepta.

#### F-19 · Asistencia a sesiones
- **Qué**: sesiones de grupo con lista de asistencia y notas.
- **Valor**: control operativo del entrenador.
- **Técnico**: tabla `group_sessions` + `attendance`.
- **Riesgo**: solapamiento con entrenamientos; decidir si una sesión es un
  `training` de grupo.

#### F-20 · Co-entrenador
- **Qué**: varios entrenadores por grupo con permisos.
- **Valor**: gimnasios y equipos.
- **Técnico**: el modelo ya prevé `CO_TRAINER`; falta UI y RLS.
- **Riesgo**: permisos finos; definir quién puede editar plantillas.

#### F-21 · Pagos y suscripciones
- **Qué**: cobro de `TRAINER_BASIC`/`TRAINER_PRO` y gestión de estado.
- **Valor**: convierte la app en negocio.
- **Técnico**: RevenueCat o Stripe; validar recibos en servidor.
- **Riesgo**: comisiones de tiendas y fiscalidad; fuera del alcance técnico.

#### F-22 · Onboarding de cliente
- **Qué**: al vincularse, generar plan inicial según oposición y fecha.
- **Valor**: el cliente empieza con algo, no con una pantalla vacía.
- **Estado**: parcial. Hay onboarding de producto (3 páginas tras el registro),
  pero **no** se genera un plan inicial automático. Sin flag persistido.
- **Técnico**: `OnboardingScreen` + navegación tras registro.
- **Riesgo**: un plan mal asignado es peor que ninguno; revisión del entrenador.

### Motivación y social

#### F-23 · Logros y retos
- **Qué**: hitos reales (primer aprobado, récord, 4 semanas seguidas) y retos
  semanales.
- **Valor**: constancia.
- **Estado**: parcial. 6 logros locales (primer entreno, 10 entrenos, primera
  marca, primer apto, 5 pruebas, racha de 7 días) con pantalla y tests. Retos
  semanales y persistencia/notificación pendientes.
- **Técnico**: `AchievementRules`, `AchievementsViewModel` y
  `AchievementsScreen`.
- **Riesgo**: gamificación vacía; cada logro debe corresponder a un hecho.

#### F-24 · Tarjeta de progreso compartible
- **Qué**: imagen con racha, mejor marca y evolución para compartir.
- **Valor**: difusión orgánica y orgullo.
- **Estado**: parcial. Se comparte un **texto** con pruebas, resultados, tasa de
  aprobado y mejor marca; la imagen renderizada queda pendiente.
- **Técnico**: `buildProgressShareText` + share nativo; sin datos sensibles.
- **Riesgo**: privacidad; ocultar peso, edad y lesiones por defecto.

#### F-25 · Ranking opcional de grupo
- **Qué**: clasificación por prueba dentro del grupo, con seudónimo.
- **Valor**: competición sana.
- **Técnico**: agregado y consentimiento explícito.
- **Riesgo**: desmotivación y presión; desactivado por defecto.

#### F-26 · Resumen mensual "wrapped"
- **Qué**: recapitulación visual del mes con entrenamientos, marcas y racha.
- **Valor**: refuerzo y compartibilidad.
- **Técnico**: plantilla de informe + captura.
- **Riesgo**: sin datos suficientes, omitir el bloque.

### Datos y confianza

#### F-27 · Export CSV/PDF
- **Qué**: historial de resultados y entrenamientos exportable.
- **Valor**: el opositor es dueño de sus datos; útil para preparadores.
- **Estado**: CSV implementado en historiales de resultados y entrenamientos,
  compartido como texto (sin adjunto). PDF pendiente.
- **Técnico**: `CsvExport` con separador `;`, escape RFC 4180 y share nativo.
- **Riesgo**: no incluye unidades en resultados; el CSV viaja como texto.

#### F-28 · Privacidad y RGPD
- **Qué**: borrado de cuenta y datos, descarga completa y política clara.
- **Valor**: requisito legal y de confianza.
- **Técnico**: Edge Function de borrado + Storage; confirmación fuerte.
- **Riesgo**: borrado en cascada; probar con cuenta de prueba.

## Diseño visual

> Estado (dic 2026): **V-10** y **V-11** están implementados como prototipo en
> `StatsScreen`, `ProgressChart`, `Sparkline` y `ActivityHeatmap`. El resto son
> propuestas pendientes de priorizar.

### Global

- **V-01 · Espaciado y jerarquía**: sustituir la mezcla de 12/16/20 dp por la
  escala 4/8/12/16/24 y una sola separación vertical por pantalla.
  **Implementado** en el flujo principal (Inicio, Calendario, Estadísticas,
  Perfil, Detalle y Registrar resultado).
- **V-02 · Carga**: skeletons en Inicio, Estadísticas y Calendario en lugar de
  spinner centrado. **Implementado** (`Skeleton.kt`, MainScreen, Inicio, Stats
  y Calendario).
- **V-03 · Iconografía**: unificar a Material Symbols Rounded y tamaños 20/24;
  hoy conviven `filled` y `automirrored`. **Implementado** en navegación y
  pantallas del alcance; el resto usa la familia existente con tamaños token.
- **V-04 · Números**: cifras tabulares en marcas y estadísticas para que no
  bailen al actualizarse. **Implementado** (`TextStyle.tabular()` en Stats,
  Inicio, cuenta atrás, racha y Registrar resultado).
- **V-05 · Adaptativo**: navigation rail y dos paneles en tablet (calendario +
  detalle, lista + detalle de cliente). **Parcial**: rail >= 600 dp y ancho de
  lectura; los dos paneles maestros-detalle siguen pendientes.
- **V-06 · Accesibilidad**: revisar contraste de `onSurfaceVariant` sobre tinta,
  toques de 48 dp y descripciones de iconos.
- **V-07 · Movimiento**: transiciones de 200-300 ms entre tabs y al completar;
  respetar reduce motion.

### Inicio

- **V-08 · Cabecera compacta**: fecha + oposición + avatar en una fila; saludo
  grande solo la primera vez del día.
- **V-09 · Héroe con cuenta atrás**: días para el examen, estado "hoy toca" y
  progreso semanal; una única CTA.
- Racha como tira de 7 días con hoy marcado, no solo llama.
- 3 KPIs con sparkline y delta; el detalle vive en Estadísticas.
- Acciones rápidas: mantener 3 tiles o FAB expandible, no ambas.

### Calendario

- Semana con barras de carga por día y puntos por tipo; hoy con anillo.
- Mes con heatmap de constancia, leyenda fija y auto-scroll al mes actual.
- Añadir vista agenda (lista continua) además de semana y mes.
- Drag & drop para reprogramar (cliente) y reasignar (entrenador).
- Sugerir huecos libres al crear.

### Estadísticas

- **V-10 · Rediseño de tarjetas y gráficas**:
  - Cabecera resumen: pruebas activas, aprobados, racha y mejor mes.
  - Tarjeta por prueba: última marca, delta vs. anterior, sparkline, chip de
    tendencia y barra hacia el objetivo.
  - Gráfica principal a ancho completo con área degradada, tooltip, eje X con
    fechas y banda de objetivo.
  - Comparativa "vs. periodo anterior" como línea fantasma.
- **V-11 · Constancia y perfil**: heatmap de 12 semanas y radar de pruebas de la
  oposición para detectar la prueba débil.
- Historial como tabla con filas alternas y chips Apto/No apto; filtros pegados.
- Fullscreen: añadir pinch-zoom y exportar PNG.

### Detalle de entrenamiento

- Barra de progreso de sesión (x/y) y checks grandes por ejercicio.
- Temporizador flotante de descanso.
- Cabecera con fecha, tipo, duración, dificultad y entrenador; acciones en
  bottom bar.
- Comentarios con avatar y agrupación por día; adjuntos con preview.
- Al completar, sheet de RPE + nota + resumen (récord, delta).

### Registrar resultado

- **V-12 · Marca protagonista**: teclado numérico, objetivo y mejor marca
  visibles, delta en vivo y estado Apto/No apto. **Implementado** con hero de
  marca, mejor/anterior/objetivo, delta, récord y háptico. La mini gráfica
  queda pendiente.
- Feedback háptico y microanimación al batir récord.

### Perfil y ajustes

- Cabecera con foto, nombre, oposición, entrenador y grupos; secciones en
  tarjetas.
- Suscripción y estado visibles; ajustes agrupados por tema y tema
  claro/oscuro/sistema.

### Entrenador

- Clientes: tarjetas con avatar, última sesión, racha, chip de estado y alerta;
  búsqueda, filtros y vista compacta.
- Detalle: pestañas Resumen / Entrenamientos / Resultados / Notas, KPIs con
  sparkline y timeline.
- Grupos: código copiable, avatares de miembros, progreso medio y acciones
  masivas.
- Plantillas: duración, dificultad, tags y "usada N veces"; duplicar.
- Notificaciones agrupadas por fecha y tipo, con swipe para leer o borrar.

### Auth y onboarding

- Onboarding de 3 pantallas con propuesta de valor (plan, progreso, entrenador).
- Selección de oposición con búsqueda, categoría y tarjetas; pedir fecha de
  examen.
- Login con más marca y menos fricción; completar Google en iOS.

### Gráficas: reglas concretas

- **Color**: serie en cobalto, objetivo en ámbar, corte/umbral en gris o
  terciario. Hoy la serie y el umbral usan `primary` y se confunden.
- **Trazo**: 2,5-3 px de grosor, puntos de 4-5 px solo al tocar, área con alpha
  0,12, grid con alpha 0,08, sin 3D.
- **Ejes**: X con 3-5 fechas, Y con 3 valores y unidad; no forzar cero si
  distorsiona (en tiempo sí incluir el corte).
- **Interacción**: tooltip, crosshair y leyenda; animación de entrada de 300 ms.
- **Arquitectura**: evolucionar `LineChart` a un componente por capas (grid,
  bandas, serie, marcadores, tooltip). Evitar Vico (solo Android); KoalaPlot si
  se quiere ahorrar, pero el control fino se queda en Canvas.

## Roadmap sugerido

### Fase 1 · Foco y pulido (2-4 semanas)
- [x] F-01 cuenta atrás (plan inverso pendiente) y F-02 objetivo personal.
- [x] V-10 y V-11: rediseño de Estadísticas, sparklines, heatmap y tooltip.
- [x] V-01 a V-04: espaciado, skeletons, iconografía y cifras tabulares.
- [x] V-05 parcial: rail y ancho de lectura (dos paneles pendientes).
- [x] Quick wins: F-08 modo sesión, F-09 RPE/notas y F-14 duplicar entrenamiento.
- [x] V-12 delta/récord y pulido restante.

**Salida**: el opositor ve cuánto falta, qué le falta y cómo va; la app se siente
terminada.

### Fase 2 · Diferenciación (4-8 semanas)
- [x] F-03 simulacro completo (sin nota/baremo).
- [~] F-04 resumen global: aptos/suspendidos/pendientes; baremo pendiente.
- [x] F-15 panel de alertas y F-16 chat.
- [x] F-24 share de texto y F-27 export CSV (PDF/imagen pendientes).

**Salida**: propuesta difícil de copiar con una hoja de cálculo; el entrenador
tiene motivos para pagar.

### Fase 3 · Escala (según negocio)
- [x] F-22 onboarding de producto (plan inicial automático pendiente).
- [x] F-05 convocatorias (sin seed ni recordatorios).
- [x] F-23 logros locales (retos pendientes).
- [ ] F-11 offline: requiere SQLDelight/Room y sync; **bloqueado por alcance**.
- [ ] F-12 widget, F-13 Health y F-21 pagos: dependen de APIs nativas,
  credenciales y revisión de tiendas; **bloqueados por integración externa**.

**Salida**: retención y operación; requiere validar coste de mantenimiento.

## No objetivos

- Red social abierta o feed público.
- Planes nutricionales complejos o consejo médico.
- Gamificación agresiva que trivialice la oposición.
- Predicciones con pocos datos o IA generativa sin base medible.
- Ranking activado por defecto.

## Cómo usar este documento

1. Elegir una idea y escribir un plan corto con criterios de aceptación.
2. Si toca datos o contratos, definir el modelo antes que la UI.
3. Al implementarla, mover la descripción a `FEATURES.md` y borrar la entrada
   de aquí para no duplicar.
4. Medir: entrenamientos completados por semana, resultados registrados,
   retención a 4 semanas y uso del panel del entrenador.
