package com.oppositrack.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private object SparklineDefaults {
    val height = 56.dp
    val strokeWidth = 2.dp
    val dotRadius = 2.5.dp
}

/**
 * Mini gráfica sin ejes para las tarjetas de prueba.
 *
 * Dibuja el área degradada, la línea y un punto final que marca el último
 * registro. Con un solo valor muestra el punto centrado.
 */
@Composable
fun Sparkline(
    values: List<Double>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    height: Dp = SparklineDefaults.height
) {
    if (values.isEmpty()) return

    if (values.size == 1) {
        Box(
            modifier = modifier.fillMaxWidth().height(height),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(SparklineDefaults.dotRadius * 2)
                    .background(color, CircleShape)
            )
        }
        return
    }

    val description = "Tendencia de ${values.size} resultados"
    val endColor = color

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description }
    ) {
        val top = SparklineDefaults.strokeWidth.toPx()
        val bottom = size.height - SparklineDefaults.strokeWidth.toPx()
        val lowest = values.min()
        val highest = values.max()
        val span = if (highest - lowest > 0.0) highest - lowest else max(abs(highest) * 0.1, 1.0)
        val yMin = min(lowest - span * 0.08, lowest)
        val yMax = max(highest + span * 0.08, highest)
        val yRange = (yMax - yMin).coerceAtLeast(1e-9)

        fun xAt(index: Int): Float =
            size.width * index / (values.size - 1)

        fun yAt(value: Double): Float =
            bottom - (((value - yMin) / yRange).toFloat() * (bottom - top))

        val coordinates = values.mapIndexed { index, value ->
            Offset(xAt(index), yAt(value))
        }

        val areaPath = Path().apply {
            moveTo(coordinates.first().x, bottom)
            coordinates.forEach { lineTo(it.x, it.y) }
            lineTo(coordinates.last().x, bottom)
            close()
        }
        drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.12f), color.copy(alpha = 0f)),
                startY = top,
                endY = bottom
            )
        )

        val linePath = Path().apply {
            moveTo(coordinates.first().x, coordinates.first().y)
            coordinates.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(
            path = linePath,
            color = endColor,
            style = Stroke(
                width = SparklineDefaults.strokeWidth.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        drawCircle(
            color = endColor,
            radius = SparklineDefaults.dotRadius.toPx(),
            center = coordinates.last()
        )
    }
}
