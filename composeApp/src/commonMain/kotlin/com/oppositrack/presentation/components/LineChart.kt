package com.oppositrack.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppositrack.domain.model.TestUnit
import kotlin.math.max
import kotlin.math.min

/**
 * Simple line chart component for displaying test result trends
 *
 * @param dataPoints List of values to plot (chronological order)
 * @param modifier Modifier for the chart
 * @param lineColor Color of the line
 * @param showGrid Whether to show grid lines
 * @param targetValue Optional target/passing value to show as horizontal line (deprecated, use passingThreshold)
 * @param passingThreshold Minimum value required to pass the test (shown as blue dashed line)
 * @param passingThresholdLabel Pre-formatted label for the threshold line (e.g. "1:30" for time tests). If null, falls back to raw number.
 * @param minLabel Label for minimum value
 * @param maxLabel Label for maximum value
 */
@Composable
fun LineChart(
    dataPoints: List<Double>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    showGrid: Boolean = true,
    targetValue: Double? = null,
    passingThreshold: Double? = null,
    passingThresholdLabel: String? = null,
    minLabel: String? = null,
    maxLabel: String? = null
) {
    if (dataPoints.isEmpty()) {
        Box(
            modifier = modifier.height(120.dp),
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            Text(
                text = "Sin datos suficientes",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val textMeasurer = rememberTextMeasurer()
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
    val targetColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
    val passingThresholdColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f) // Blue color for passing threshold
    // V-06 · la línea puede ser translúcida, pero su etiqueta es texto: en
    // claro el alpha 0.8 dejaba el umbral en ~3.6:1.
    val passingThresholdTextColor = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(150.dp)
            .padding(vertical = 8.dp)
    ) {
        val width = size.width
        val height = size.height
        val paddingHorizontal = 40f
        val paddingVertical = 20f

        // Calculate data bounds
        val maxValue = dataPoints.maxOrNull() ?: 1.0
        val minValue = dataPoints.minOrNull() ?: 0.0

        // Include passingThreshold in the range calculation if present
        val maxValueWithThreshold = if (passingThreshold != null) {
            max(maxValue, passingThreshold)
        } else {
            maxValue
        }
        val minValueWithThreshold = if (passingThreshold != null) {
            min(minValue, passingThreshold)
        } else {
            minValue
        }

        val valueRange = max(maxValueWithThreshold - minValueWithThreshold, 1.0) // Avoid division by zero

        // Add some padding to the range
        val paddedMax = maxValueWithThreshold + (valueRange * 0.1)
        val paddedMin = max(0.0, minValueWithThreshold - (valueRange * 0.1))
        val paddedRange = paddedMax - paddedMin

        // Draw grid lines
        if (showGrid && dataPoints.size > 1) {
            val gridLines = 4
            for (i in 0..gridLines) {
                val y = paddingVertical + (height - 2 * paddingVertical) * i / gridLines
                drawLine(
                    color = gridColor,
                    start = Offset(paddingHorizontal, y),
                    end = Offset(width - paddingHorizontal, y),
                    strokeWidth = 1f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                )
            }
        }

        // Draw target line if provided (legacy support)
        if (targetValue != null && targetValue >= paddedMin && targetValue <= paddedMax) {
            val normalizedTarget = (targetValue - paddedMin) / paddedRange
            val targetY = height - paddingVertical - (normalizedTarget * (height - 2 * paddingVertical)).toFloat()

            drawLine(
                color = targetColor,
                start = Offset(paddingHorizontal, targetY),
                end = Offset(width - paddingHorizontal, targetY),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 10f))
            )
        }

        // Draw passing threshold line if provided (shown in blue)
        if (passingThreshold != null && passingThreshold >= paddedMin && passingThreshold <= paddedMax) {
            val normalizedThreshold = (passingThreshold - paddedMin) / paddedRange
            val thresholdY = height - paddingVertical - (normalizedThreshold * (height - 2 * paddingVertical)).toFloat()

            // Draw blue dashed line
            drawLine(
                color = passingThresholdColor,
                start = Offset(paddingHorizontal, thresholdY),
                end = Offset(width - paddingHorizontal, thresholdY),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
            )

            // Draw label on the left side (Y axis) — use pre-formatted label if provided
            val thresholdLabel = passingThresholdLabel ?: if (passingThreshold % 1.0 == 0.0) {
                passingThreshold.toInt().toString()
            } else {
                val rounded = ((passingThreshold * 10).toInt() / 10.0)
                val intPart = rounded.toInt()
                val decimalPart = ((rounded - intPart) * 10).toInt()
                "$intPart.$decimalPart"
            }

            val thresholdTextLayoutResult = textMeasurer.measure(
                text = thresholdLabel,
                style = TextStyle(
                    fontSize = 11.sp,
                    color = passingThresholdTextColor,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
            )

            drawText(
                textLayoutResult = thresholdTextLayoutResult,
                topLeft = Offset(
                    x = 2f,
                    y = thresholdY - thresholdTextLayoutResult.size.height / 2f
                )
            )
        }

        // Calculate points
        val points = dataPoints.mapIndexed { index, value ->
            val x = paddingHorizontal + (width - 2 * paddingHorizontal) * index / (dataPoints.size - 1).coerceAtLeast(1)
            val normalizedValue = (value - paddedMin) / paddedRange
            val y = height - paddingVertical - (normalizedValue * (height - 2 * paddingVertical)).toFloat()
            Offset(x, y)
        }

        // Draw line
        if (points.size > 1) {
            val path = Path().apply {
                moveTo(points[0].x, points[0].y)
                for (i in 1 until points.size) {
                    lineTo(points[i].x, points[i].y)
                }
            }

            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 3f)
            )
        }

        // Draw points
        points.forEach { point ->
            drawCircle(
                color = lineColor,
                radius = 5f,
                center = point
            )
            // Outer circle for emphasis
            drawCircle(
                color = lineColor.copy(alpha = 0.3f),
                radius = 8f,
                center = point
            )
        }

        // Draw min/max labels if provided
        minLabel?.let { label ->
            val textLayoutResult = textMeasurer.measure(
                text = label,
                style = TextStyle(
                    fontSize = 10.sp,
                    color = labelColor
                )
            )
            drawText(
                textLayoutResult = textLayoutResult,
                topLeft = Offset(
                    x = 5f,
                    y = height - paddingVertical + 5f
                )
            )
        }

        maxLabel?.let { label ->
            val textLayoutResult = textMeasurer.measure(
                text = label,
                style = TextStyle(
                    fontSize = 10.sp,
                    color = labelColor
                )
            )
            drawText(
                textLayoutResult = textLayoutResult,
                topLeft = Offset(
                    x = 5f,
                    y = paddingVertical - textLayoutResult.size.height
                )
            )
        }
    }
}

/**
 * Format value for chart label using the test's measurement unit.
 */
fun formatChartValue(value: Double, unit: TestUnit): String {
    return when (unit) {
        TestUnit.TIME -> {
            val minutes = (value / 60).toInt()
            val seconds = value % 60
            if (minutes > 0) {
                "${minutes}:${seconds.toInt().toString().padStart(2, '0')}"
            } else {
                val rounded = (seconds * 10).toInt() / 10.0
                if (rounded % 1.0 == 0.0) "${rounded.toInt()}s" else "${rounded}s"
            }
        }
        TestUnit.DISTANCE -> "${(value * 100).toInt() / 100.0}m"
        TestUnit.CENTIMETERS -> "${value.toInt()}cm"
        TestUnit.REPETITIONS -> value.toInt().toString()
        TestUnit.POINTS -> "${(value * 10).toInt() / 10.0}"
    }
}
