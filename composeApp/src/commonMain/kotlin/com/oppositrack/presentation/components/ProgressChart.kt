package com.oppositrack.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.presentation.theme.Spacing
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.time.Instant
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Un punto de la gráfica de progreso.
 */
data class ProgressChartPoint(
    val value: Double,
    val date: Instant
)

private object ProgressChartDefaults {
    val height = 196.dp
    val gutterRight = 8.dp
    val gutterTop = 12.dp
    val gutterBottom = 24.dp
    val labelGap = 8.dp
    val lineWidth = 2.5.dp
    val dotRadius = 2.2.dp
    val selectedDotRadius = 4.dp
    val revealDurationMillis = 260
}

/**
 * Gráfica de evolución de una prueba física.
 *
 * Serie en cobalto y umbral de aprobado en terciario (nunca el mismo color).
 * Al tocar o arrastrar aparece un crosshair con la fecha y el valor. También
 * se leen el mínimo y el máximo en el eje Y, así que el tooltip no es la única
 * forma de conocer los datos.
 */
@Composable
fun ProgressChart(
    points: List<ProgressChartPoint>,
    unit: TestUnit,
    modifier: Modifier = Modifier,
    threshold: Double? = null,
    goal: Double? = null,
    height: Dp = ProgressChartDefaults.height,
    showLegend: Boolean = true
) {
    if (points.isEmpty()) {
        Box(
            modifier = modifier.fillMaxWidth().height(height),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Aún no hay resultados en este periodo",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    if (points.size == 1) {
        SinglePointChart(points.first(), unit, modifier, height, goal)
        return
    }

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val range = remember(points, unit, threshold, goal) {
        chartValueRange(points.map { it.value }, unit, threshold, goal)
    }
    val yLabels = remember(range, unit) {
        listOf(
            formatChartValue(range.second, unit) + axisUnitSuffix(unit),
            formatChartValue((range.first + range.second) / 2.0, unit),
            formatChartValue(range.first, unit)
        )
    }
    val axisStyle = MaterialTheme.typography.labelSmall.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val measuredLabels = remember(yLabels, axisStyle) {
        yLabels.map { textMeasurer.measure(it, axisStyle) }
    }
    val gutterLeft = with(density) {
        measuredLabels.maxOf { it.size.width }.toFloat() + ProgressChartDefaults.labelGap.toPx()
    }
    val gutterRightPx = with(density) { ProgressChartDefaults.gutterRight.toPx() }

    val primary = MaterialTheme.colorScheme.primary
    val thresholdColor = MaterialTheme.colorScheme.tertiary
    val goalColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val bubbleColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val bubbleBorder = MaterialTheme.colorScheme.outlineVariant
    val tooltipDateStyle = MaterialTheme.typography.labelSmall.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val tooltipValueStyle = MaterialTheme.typography.titleSmall.copy(
        color = MaterialTheme.colorScheme.onSurface
    )
    val dateStyle = MaterialTheme.typography.labelSmall.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    var selectedIndex by remember(points.size) { mutableStateOf<Int?>(null) }
    var chartWidth by remember { mutableFloatStateOf(0f) }

    val reveal = remember { Animatable(0f) }
    LaunchedEffect(points.size, unit, threshold, goal) {
        reveal.snapTo(0f)
        reveal.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = ProgressChartDefaults.revealDurationMillis)
        )
    }

    val summary = remember(points, unit, threshold, goal) {
        chartSummary(points, unit, threshold, goal)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (showLegend) {
            // La leyenda solo anuncia el umbral si de verdad se dibuja.
            ChartLegend(
                unit = unit,
                threshold = threshold?.takeIf { it in range.first..range.second },
                goal = goal?.takeIf { it in range.first..range.second }
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .onSizeChanged { chartWidth = it.width.toFloat() }
                .semantics { contentDescription = summary }
                .pointerInput(points.size, chartWidth, gutterLeft) {
                    if (points.size < 2 || chartWidth <= 0f) return@pointerInput
                    val plotWidth = (chartWidth - gutterLeft - gutterRightPx).coerceAtLeast(1f)
                    fun scrub(x: Float) {
                        val ratio = ((x - gutterLeft) / plotWidth).coerceIn(0f, 1f)
                        selectedIndex = (ratio * (points.size - 1))
                            .roundToInt()
                            .coerceIn(0, points.size - 1)
                    }
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var scrubbing = false
                        // Tocar muestra el dato al instante.
                        scrub(down.position.x)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            // Solo se captura el gesto cuando es claramente
                            // horizontal, para no bloquear el scroll vertical.
                            if (!scrubbing && abs(dx) > abs(dy) && abs(dx) > touchSlop) {
                                scrubbing = true
                            }
                            if (scrubbing) {
                                scrub(change.position.x)
                                change.consume()
                            }
                        }
                    }
                }
        ) {
            val left = gutterLeft
            val right = size.width - gutterRightPx
            val top = ProgressChartDefaults.gutterTop.toPx()
            val bottom = size.height - ProgressChartDefaults.gutterBottom.toPx()
            val plotWidth = (right - left).coerceAtLeast(1f)
            val plotHeight = (bottom - top).coerceAtLeast(1f)
            val yMin = range.first
            val yMax = range.second
            val ySpan = (yMax - yMin).coerceAtLeast(1e-9)

            fun xAt(index: Int): Float = left + plotWidth * index / (points.size - 1)
            fun yAt(value: Double): Float = bottom - (((value - yMin) / ySpan).toFloat() * plotHeight)

            // Rejilla y valores del eje Y (el superior lleva la unidad).
            listOf(yMax, (yMin + yMax) / 2.0, yMin).forEachIndexed { labelIndex, value ->
                val y = yAt(value)
                drawLine(
                    color = gridColor,
                    start = Offset(left, y),
                    end = Offset(right, y),
                    strokeWidth = 1.dp.toPx()
                )
                val layout = textMeasurer.measure(yLabels[labelIndex], axisStyle)
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(
                        x = left - layout.size.width - ProgressChartDefaults.labelGap.toPx(),
                        y = y - layout.size.height / 2f
                    )
                )
            }

            // Umbral de aprobado: discontinuo y en otro color que la serie.
            val goalCoincides = threshold != null && goal != null &&
                abs(threshold - goal) < 1e-9
            if (threshold != null && threshold in yMin..yMax) {
                val y = yAt(threshold)
                drawLine(
                    color = thresholdColor.copy(alpha = 0.9f),
                    start = Offset(left, y),
                    end = Offset(right, y),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(6.dp.toPx(), 4.dp.toPx())
                    )
                )
            }

            // Objetivo personal: otra línea discontinua, en secundario. Si
            // coincide con el aprobado no se duplica el trazo.
            if (goal != null && !goalCoincides && goal in yMin..yMax) {
                val y = yAt(goal)
                drawLine(
                    color = goalColor.copy(alpha = 0.9f),
                    start = Offset(left, y),
                    end = Offset(right, y),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(2.dp.toPx(), 3.dp.toPx())
                    )
                )
            }

            val coordinates = points.mapIndexed { index, point ->
                Offset(xAt(index), yAt(point.value))
            }

            // Área bajo la curva con degradado sutil.
            val areaPath = Path().apply {
                moveTo(coordinates.first().x, bottom)
                coordinates.forEach { lineTo(it.x, it.y) }
                lineTo(coordinates.last().x, bottom)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(primary.copy(alpha = 0.12f), primary.copy(alpha = 0f)),
                    startY = top,
                    endY = bottom
                ),
                alpha = reveal.value
            )

            val linePath = Path().apply {
                moveTo(coordinates.first().x, coordinates.first().y)
                coordinates.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(
                path = linePath,
                color = primary,
                alpha = reveal.value,
                style = Stroke(
                    width = ProgressChartDefaults.lineWidth.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            if (points.size <= 24) {
                coordinates.forEachIndexed { index, offset ->
                    if (index != selectedIndex) {
                        drawCircle(
                            color = primary,
                            radius = ProgressChartDefaults.dotRadius.toPx(),
                            center = offset
                        )
                    }
                }
            }

            // Fechas reales en el eje X (3 a 5 según el número de puntos).
            xLabelIndices(points.size).forEach { index ->
                val layout = textMeasurer.measure(chartDateLabel(points[index].date), dateStyle)
                val x = (xAt(index) - layout.size.width / 2f)
                    .coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(x, bottom + 5.dp.toPx())
                )
            }

            // Crosshair + tooltip del punto tocado.
            selectedIndex?.let { index ->
                val point = points[index]
                val x = xAt(index)
                val y = yAt(point.value)

                drawLine(
                    color = primary.copy(alpha = 0.35f),
                    start = Offset(x, top),
                    end = Offset(x, bottom),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(3.dp.toPx(), 3.dp.toPx())
                    )
                )
                drawCircle(
                    color = primary.copy(alpha = 0.18f),
                    radius = 9.dp.toPx(),
                    center = Offset(x, y)
                )
                drawCircle(
                    color = primary,
                    radius = ProgressChartDefaults.selectedDotRadius.toPx(),
                    center = Offset(x, y)
                )

                val dateLayout = textMeasurer.measure(chartDateLabel(point.date), tooltipDateStyle)
                val valueLayout = textMeasurer.measure(
                    chartTooltipValue(point.value, unit),
                    tooltipValueStyle
                )
                val padH = 8.dp.toPx()
                val padV = 6.dp.toPx()
                val bubbleWidth = max(dateLayout.size.width, valueLayout.size.width) + padH * 2
                val bubbleHeight = dateLayout.size.height + valueLayout.size.height + padV * 2
                val bubbleLeft = (x - bubbleWidth / 2f)
                    .coerceIn(left, (right - bubbleWidth).coerceAtLeast(left))
                val preferredTop = y - bubbleHeight - 10.dp.toPx()
                val bubbleTop = if (preferredTop >= top) {
                    preferredTop
                } else {
                    (y + 12.dp.toPx()).coerceAtMost(bottom - bubbleHeight)
                }

                drawRoundRect(
                    color = bubbleColor,
                    topLeft = Offset(bubbleLeft, bubbleTop),
                    size = Size(bubbleWidth, bubbleHeight),
                    cornerRadius = CornerRadius(8.dp.toPx())
                )
                drawRoundRect(
                    color = bubbleBorder,
                    topLeft = Offset(bubbleLeft, bubbleTop),
                    size = Size(bubbleWidth, bubbleHeight),
                    cornerRadius = CornerRadius(8.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx())
                )
                drawText(
                    textLayoutResult = dateLayout,
                    topLeft = Offset(bubbleLeft + padH, bubbleTop + padV)
                )
                drawText(
                    textLayoutResult = valueLayout,
                    topLeft = Offset(
                        bubbleLeft + padH,
                        bubbleTop + padV + dateLayout.size.height
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChartLegend(unit: TestUnit, threshold: Double?, goal: Double?) {
    val primary = MaterialTheme.colorScheme.primary
    val thresholdColor = MaterialTheme.colorScheme.tertiary
    val goalColor = MaterialTheme.colorScheme.secondary
    val coincides = threshold != null && goal != null && abs(threshold - goal) < 1e-9

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        LegendEntry(color = primary, label = "Evolución", dashed = false)

        if (threshold != null) {
            LegendEntry(
                color = thresholdColor,
                label = if (coincides) {
                    "Objetivo = aprobado"
                } else {
                    "Aprobado ${chartLegendValue(threshold, unit)}"
                },
                dashed = true
            )
        }

        if (goal != null && !coincides) {
            LegendEntry(
                color = goalColor,
                label = "Objetivo ${chartLegendValue(goal, unit)}",
                dashed = true
            )
        }
    }
}

@Composable
private fun LegendEntry(color: Color, label: String, dashed: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dashed) {
            Canvas(modifier = Modifier.width(16.dp).height(2.dp)) {
                val segment = size.width / 2f
                drawLine(
                    color = color,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(segment * 0.7f, size.height / 2f),
                    strokeWidth = size.height
                )
                drawLine(
                    color = color,
                    start = Offset(segment, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = size.height
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .width(16.dp)
                    .height(2.dp)
                    .background(color, RoundedCornerShape(1.dp))
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun chartLegendValue(value: Double, unit: TestUnit): String =
    formatChartValue(value, unit) + axisUnitSuffix(unit)

@Composable
private fun SinglePointChart(
    point: ProgressChartPoint,
    unit: TestUnit,
    modifier: Modifier,
    height: Dp,
    goal: Double? = null
) {
    val value = formatChartValue(point.value, unit)
    val date = chartDateLabel(point.date)
    val goalText = goal?.let {
        "Objetivo: ${formatChartValue(it, unit)}${axisUnitSuffix(unit)}"
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                contentDescription = buildString {
                    append("Un único resultado registrado: $value el $date")
                    goalText?.let { append(". $it") }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "$date · primer registro",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            goalText?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

/**
 * Rango del eje Y sin forzar el cero. En pruebas de tiempo el umbral forma
 * parte del rango para que la línea de aprobado siempre sea visible.
 */
private fun chartValueRange(
    values: List<Double>,
    unit: TestUnit,
    threshold: Double?,
    goal: Double? = null
): Pair<Double, Double> {
    if (values.isEmpty()) return 0.0 to 1.0

    var lowest = values.min()
    var highest = values.max()
    if (unit == TestUnit.TIME && threshold != null) {
        lowest = min(lowest, threshold)
        highest = max(highest, threshold)
    }
    // El objetivo personal siempre entra en el rango, sea cual sea la unidad,
    // para que su línea discontinua se vea sin recortar la serie.
    if (goal != null) {
        lowest = min(lowest, goal)
        highest = max(highest, goal)
    }

    val span = if (highest - lowest > 0.0) highest - lowest else max(abs(highest) * 0.1, 1.0)
    var yMin = lowest - span * 0.14
    var yMax = highest + span * 0.14
    if (lowest >= 0.0 && yMin < 0.0) yMin = 0.0
    if (yMax - yMin < 1e-9) yMax = yMin + 1.0
    return yMin to yMax
}

/**
 * Índices de las fechas del eje X: todas si son pocas, cinco repartidas si no.
 */
private fun xLabelIndices(count: Int): List<Int> = when {
    count <= 5 -> (0 until count).toList()
    else -> listOf(0, count / 4, count / 2, (3 * count) / 4, count - 1).distinct()
}

/**
 * Resumen para lectores de pantalla: el dato no depende del tooltip.
 */
private fun chartSummary(
    points: List<ProgressChartPoint>,
    unit: TestUnit,
    threshold: Double?,
    goal: Double?
): String {
    val minValue = points.minOf { it.value }
    val maxValue = points.maxOf { it.value }
    val text = StringBuilder()
    text.append("Evolución de ${points.size} resultados, del ")
    text.append(chartDateLabel(points.first().date))
    text.append(" al ")
    text.append(chartDateLabel(points.last().date))
    text.append(". Mínimo ${formatChartValue(minValue, unit)}, máximo ")
    text.append(formatChartValue(maxValue, unit))
    val coincides = threshold != null && goal != null && abs(threshold - goal) < 1e-9
    if (threshold != null && !coincides) {
        text.append(". Mínimo para aprobar ${formatChartValue(threshold, unit)}")
    }
    if (goal != null) {
        text.append(
            if (coincides) {
                ". Objetivo = aprobado ${formatChartValue(goal, unit)}"
            } else {
                ". Objetivo personal ${formatChartValue(goal, unit)}"
            }
        )
    }
    return text.toString()
}

private fun chartTooltipValue(value: Double, unit: TestUnit): String =
    formatChartValue(value, unit) + axisUnitSuffix(unit)

/**
 * Unidad compacta para las pruebas cuyo valor no la lleva implícita.
 */
private fun axisUnitSuffix(unit: TestUnit): String = when (unit) {
    TestUnit.REPETITIONS -> " reps"
    TestUnit.POINTS -> " pts"
    else -> ""
}

/**
 * "2 dic": fecha corta del eje X y del tooltip.
 */
internal fun chartDateLabel(instant: Instant): String {
    val date = instant.toLocalDateTime(TimeZone.currentSystemDefault()).date
    val month = when (date.month) {
        Month.JANUARY -> "ene"
        Month.FEBRUARY -> "feb"
        Month.MARCH -> "mar"
        Month.APRIL -> "abr"
        Month.MAY -> "may"
        Month.JUNE -> "jun"
        Month.JULY -> "jul"
        Month.AUGUST -> "ago"
        Month.SEPTEMBER -> "sep"
        Month.OCTOBER -> "oct"
        Month.NOVEMBER -> "nov"
        Month.DECEMBER -> "dic"
    }
    return "${date.day} $month"
}

