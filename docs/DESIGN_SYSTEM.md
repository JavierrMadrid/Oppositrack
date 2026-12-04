# Sistema de diseño de Oppositrack

Dirección visual: **tinta y cobalto**. Fondo azul-tinta profundo, superficies
separadas por tono y borde fino, un único acento azul cobalto para acciones y
datos clave, y tipografía **Outfit** en toda la app.

No es un rediseño de producto: es una capa visual consistente para que la app
deje de parecer Material 3 por defecto sin añadir complejidad de uso.

## Paleta

| Rol | Oscuro | Claro |
|---|---|---|
| Fondo | `#080D14` | `#F6F7F1` |
| Superficie / tarjeta | `#101923` | `#FFFFFF` |
| Superficie elevada | `#192533` | `#EBEEE4` |
| Acento (primario) | `#5B8CFF` | `#2563EB` |
| Sobre acento | `#06101F` | `#FFFFFF` |
| Contenedor de acento | `#16294A` | `#DBEAFE` |
| Sobre contenedor de acento | `#EAF1FF` | `#0B1F4D` |
| Informativo (secundario) | `#8AD8FF` | `#00658A` |
| Éxito (terciario) | `#6FE8A8` | `#0B6B45` |
| Error | `#FF8A80` | `#B3261E` |
| Borde | `#1D2A38` | `#E1E5DA` |

Regla: el azul cobalto se usa en **acciones primarias y cifras clave**. La
selección se marca con el contenedor de acento y texto claro, no con azul
sobre azul. Los iconos que van sobre `primaryContainer` o `tertiaryContainer`
usan su `on*Container`, nunca `primary`. El resto de la interfaz vive en tonos
tinta y gris azulado. Nada de bloques grandes de color saturado.

## Tipos de entrenamiento

El calendario mensual y las tarjetas de entrenamiento comparten el mismo
código de color. Se usa un punto + etiqueta, nunca solo color:

| Tipo | Color | Etiqueta |
|---|---|---|
| Libre | violeta `#8B7CFF` | Entrenamiento libre |
| Prueba | sky `#8AD8FF` | Simulación de prueba |
| Asignado | ámbar `#FFC857` | Asignado por entrenador |
| Nota | rosa `#F472B6` | Nota |

La tarjeta mantiene su superficie neutra; el punto identifica el tipo y el
estado (Pendiente/Completado) se sigue mostrando aparte a la derecha.

## Tipografía

- Familia única: **Outfit** (400 / 500 / 600 / 700), incluida en
  `composeResources/font`.
- Escala en `presentation/theme/Type.kt`.
- Títulos con tracking ligeramente negativo; cuerpo con tracking neutro.
- Los números grandes (estadísticas) usan `headlineMedium`/`headlineLarge`.

## Espaciado y formas

- Escala base 4 dp en `theme/Dimension.kt` (`Spacing.xs` … `Spacing.xxxl`).
- Tarjetas: radio 20 dp, borde de 1 dp, sin sombra.
- Botones: radio 16 dp, altura mínima 52 dp.
- Campos: radio 14 dp.
- Hojas inferiores: 28 dp arriba.

## Marca

El icono de la app usa el mismo lenguaje: un anillo cobalto con un hueco en la
parte superior derecha y un chevron ascendente sobre fondo tinta. Está en
`androidApp/src/main/res/drawable-v24/ic_launcher_foreground.xml` y en los
mipmaps heredados. El splash usa `OppositrackLogo`, que dibuja la misma marca
en Compose (nítida en Android e iOS) en lugar de un icono Material genérico.

## Componentes base

- `ModernCard`: ancho completo por defecto, fondo tonal, borde fino y sin
  elevación. Es la superficie de sección de toda la app.
- `TrainingStatsSection`: resumen compacto con cifra grande, barra segmentada
  y leyenda de una línea. Sustituye a los donuts grandes.
- `ProgressChart`: evolución de una prueba con serie cobalto, umbral de
  aprobado en terciario, objetivo personal opcional en secundario (sky), área
  degradada, tooltip al tocar y resumen accesible. El umbral nunca comparte
  color con la serie; si objetivo y aprobado coinciden, se dibuja una sola
  línea y la leyenda lo indica.
- `Sparkline`: mini tendencia sin ejes para las tarjetas de prueba; no sustituye
  a `ProgressChart`, solo anticipa la forma de la evolución.
- `ActivityHeatmap`: constancia de 12 semanas a partir de los resultados
  registrados, con cuatro niveles y leyenda "Menos / Más".
- `ExamCountdownCard`: fecha del examen y días restantes; sin fecha se
  convierte en una tarjeta compacta que lleva a editar el perfil. El bloque de
  cifra usa `primaryContainer` mientras el examen no ha pasado.
- `GoalDialog`: objetivo personal por prueba, con una sola acción primaria y
  validación inline. El objetivo es opcional y distinto del mínimo de aprobado.
- `SessionCard`: modo sesión con cronómetro, progreso de ejercicios y descanso.
  El tiempo usa cifras tabulares; el descanso mantiene un único botón primario
  contextual (Iniciar/Pausar/Reanudar/Otra vez) y un reinicio icon-only.
- `SessionFeedbackDialog` / `SessionFeedbackCard`: RPE 1-10 y notas de hasta
  500 caracteres. El diálogo aparece al completar y se puede saltar; la tarjeta
  queda en el detalle para verlo o editarlo después.
- `DuplicateTrainingDatePickerDialog`: selector de fecha para duplicar un
  entrenamiento; conserva la hora original y muestra el error inline.
- `TrainerAlertsCard`: panel compacto de alertas del entrenador; una fila por
  cliente, severidad con color + texto y máximo 5 visibles. No usa solo color.
- `ChatScreen`: burbujas propias a la derecha (`primaryContainer`) y ajenas a
  la izquierda (`surfaceContainerHigh`), hora y estado leído; sin realtime.
- `OnboardingScreen`: tres páginas con icono, título y texto, indicador de puntos
  y una sola CTA; sin ilustraciones externas.
- `AchievementsScreen`: tarjetas con icono en cápsula, estado escrito
  (“Conseguido”/“Bloqueado”) y barra de progreso global.
- `OppositionCallsScreen`: tarjetas de convocatoria con fecha grande, plazo y
  fuente; formulario de alta para entrenador.
- `ResultInputDialog`: diálogo propio con entrada central grande, stepper para
  repeticiones, chip de estado (Apto / No apto / Introduce un resultado) y una
  sola acción primaria.
- `QuickActionButton`: tile con cápsula de acento e icono claro; tres acciones
  alineadas a ancho completo.
- `GroupCard` (gestión de grupos): los grupos inactivos usan superficie
  atenuada, elevación 0 y chip "Inactivo"; el detalle muestra su estado.

## Diálogos y formularios

Los formularios no usan el `AlertDialog` de Material: el texto, las opciones y
los botones se agolpaban en la tarjeta y cada pantalla inventaba su ritmo. El
lenguaje común vive en `presentation/components`:

- `AppDialog`: cabecera con antetítulo, título y descripción; icono opcional en
  cápsula; cuerpo desplazable y acciones apiladas. La principal es un botón lleno
  a ancho completo (52 dp); la secundaria, una acción de texto debajo. Máximo
  440 dp de ancho. La X solo aparece si el diálogo se puede cerrar.
- `AppDialogAction`: etiqueta, estado, carga y variante destructiva. Mientras
  carga, el botón se deshabilita y muestra el progreso junto a la etiqueta.
- `AppTextField`: campo con etiqueta flotante, contenedor
  `surfaceContainerHigh`, borde `outlineVariant` y radio 14 dp. La ayuda y el
  contador comparten la línea inferior ("Opcional" a la izquierda, "0/500" a la
  derecha).
- `FormSection` / `FormFieldLabel`: etiqueta de sección y agrupación con 8 dp.
- `FormOptionGroup`: selección única en filas, no en chips sueltos. Una opción
  por fila, alto estable, check a la derecha y `primaryContainer` en la activa.
- `FormLinkGroup` / `FormLink`: filas de navegación con título, descripción y
  chevron (documentos legales, ayudas).
- `FormError`: icono + texto de error, siempre junto al control.

Reglas:

1. Un formulario en diálogo se hace con `AppDialog`; una confirmación simple
   (sí/no, borrar) puede seguir siendo `AlertDialog`.
2. Una sola acción primaria por diálogo, llena y a ancho completo; el resto son
   acciones de texto.
3. No dejes etiquetas sueltas ni el contador debajo del campo: usa
   `FormSection` y `AppTextField(counter = ...)`.
4. Mientras se guarda, `dismissible = false` y la acción va en `loading`.
5. Los errores de formulario van con `FormError`, no como párrafo rojo.

## Patrones de pantalla

- **Inicio**: saludo + cuenta atrás del examen (si existe) + héroe del
  entrenamiento + estadísticas compactas + acciones rápidas.
- **Crear simulación**: selector de prueba como fila con icono y descripción
  corta; al pulsar, hoja inferior con la lista. Fecha y hora comparten tarjeta.
- **Detalle del entrenamiento**: cabecera a ancho completo, modo sesión,
  **información del entrenamiento** en una sola tarjeta (fecha, estado,
  dificultad/categoría/duración y recuento), **ejercicios justo debajo**,
  resultado, sensaciones y barra de acciones inferior. El duplicado vive en la
  top bar con selector de fecha.
- **Registrar resultado**: un dato protagonista, estado discreto y notas
  opcionales. Sin bloques rojos gigantes.
- **Estadísticas**: resumen de tres métricas, filtros de prueba y periodo,
  tarjetas con sparkline, delta y objetivo personal, evolución de la prueba
  filtrada, mapa de constancia e histórico compacto. El histórico completo vive
  en su pantalla.
- **Chat**: hilo cronológico con burbujas, separadores de día discretos y barra
  de entrada fija; sin estados de escritura ni realtime.
- **Simulacro completo**: formulario de título/fecha + lista de pruebas y
  resumen con tres contadores; nunca se presenta como nota o baremo.
- **Logros**: cabecera con progreso global y lista de hitos; el estado va
  escrito, no solo por color.
- **Convocatorias**: lista de fechas con plazo de inscripción; el cliente puede
  usarla como fecha de examen y el entrenador añadir/borrar.
- **Ficha del cliente (entrenador)**: información personal, tarjeta compacta
  "Esta semana" y una única tarjeta "Gestión del cliente" con filas para plan,
  revisión semanal y mensaje fijado. Las gráficas completas viven en la pestaña
  Estadísticas, no duplicadas en Información.

## Adaptabilidad, movimiento y accesibilidad

- **Anchos:** navigation rail a ≥600 dp; maestro-detalle a ≥840 dp con maestro
  de 360–420 dp. El contenido de una columna se limita a 900 dp; los dos
  paneles pueden llegar a 1200 dp.
- **Movimiento:** transiciones de pestañas de 240 ms (fade + slide) y gesto de
  sesión completada de 260 ms (scale + fade). Nada de animaciones infinitas.
- **Reduce motion:** `rememberReduceMotionEnabled()` lee el ajuste del
  sistema y deja las duraciones en 0. Cualquier animación nueva debe usarlo.
- **Contraste:** texto normal ≥4,5:1 (WCAG 2.2 AA). Los textos secundarios usan
  `onSurfaceVariant` opaco, no transparencias. `ThemeContrastTest` protege los
  pares rol/on-rol del tema.
- **Toques:** mínimo 48×48 dp en controles personalizados; para círculos
  pequeños, amplía el área interactiva sin agrandar el elemento visual.
- **Semántica:** iconos que son la única etiqueta necesitan
  `contentDescription`; los decorativos van a `null`. Usa `heading()` en
  títulos de pantalla y describe las visualizaciones (gráficas, barras) con un
  resumen textual.

## Reglas para nuevas pantallas

1. Usa `ModernCard` para secciones; no añadas sombras.
2. Usa `MaterialTheme.colorScheme.*` y `Spacing.*`; evita hex y dp sueltos.
3. Una sola acción primaria por pantalla, en azul cobalto.
4. Máximo dos niveles de texto secundario antes del contenido.
5. Si una tarjeta no ocupa el ancho disponible, justifica por qué.
6. Los estados vacíos deben decir qué falta y cómo continuar, sin ilustraciones
   ni párrafos.

## Estado

Aplicado al tema global, `ModernCard`, tarjetas de entrenamiento, Inicio
(`ExamCountdownCard`), creación de simulación, detalle de entrenamiento
(`SessionCard`, `SessionFeedbackDialog`, `DuplicateTrainingDatePickerDialog`),
diálogo de resultado, edición de perfil y Estadísticas (`ProgressChart`,
`Sparkline`, `ActivityHeatmap` y `GoalDialog`).

Los formularios de diálogo comparten ya `AppDialog` y los campos de
`FormComponents`: pedir y resolver un ajuste, objetivo, sensaciones,
convocatorias (alta, bandas y checklist), firmar el informe, generar un plan,
grupos del entrenador (crear, editar y añadir miembros), reto colectivo, unirse
a un grupo, plantillas de la semana, filtros de clientes y del calendario,
añadir ejercicio, mensaje fijado, añadir red social, código de invitación,
eliminar cuenta, cambio de contraseña y login/registro.
Las confirmaciones de una sola pregunta (borrar, desvincular, publicar) siguen
usando `AlertDialog`, que es el patrón correcto para una decisión binaria.

Las pantallas no auditadas heredan paleta y tipografía, pero pueden conservar
espaciados o componentes antiguos.
