package com.oppositrack.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.oppositrack.presentation.theme.Spacing
import kotlinx.datetime.*
import kotlin.time.Clock

private object HeatmapDefaults {
    val weeks = 12
    val cell = 13.dp
    val gap = 3.dp
    val labelWidth = 14.dp
    val labelRowHeight = 14.dp
    val cellRadius = 3.dp
    val legendCell = 10.dp
    val maxLevel = 4
}

/**
 * Mapa de constancia de las últimas 12 semanas.
 *
 * Cada celda es un día y su intensidad depende del número de resultados
 * registrados ese día. Se basa solo en resultados, no en entrenamientos.
 */
@Composable
fun ActivityHeatmap(
    countsByDay: Map<LocalDate, Int>,
    modifier: Modifier = Modifier,
    weeks: Int = HeatmapDefaults.weeks,
    endDate: LocalDate? = null
) {
    val today = remember {
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    }
    val lastDay = endDate ?: today
    val gridStart = remember(lastDay, weeks) {
        startOfWeek(lastDay).plus(-(weeks - 1) * 7, DateTimeUnit.DAY)
    }

    val maxCount = remember(countsByDay) { countsByDay.values.maxOrNull() ?: 0 }
    val totalResults = remember(countsByDay, gridStart, lastDay, weeks) {
        (0 until weeks * 7).sumOf { offset ->
            val date = gridStart.plus(offset, DateTimeUnit.DAY)
            if (date <= lastDay) countsByDay[date] ?: 0 else 0
        }
    }
    val activeDays = remember(countsByDay, gridStart, lastDay, weeks) {
        (0 until weeks * 7).count { offset ->
            val date = gridStart.plus(offset, DateTimeUnit.DAY)
            date <= lastDay && (countsByDay[date] ?: 0) > 0
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val emptyColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val gridWidth = HeatmapDefaults.cell * weeks + HeatmapDefaults.gap * (weeks - 1)
    val gridHeight = HeatmapDefaults.cell * 7 + HeatmapDefaults.gap * 6
    val totalWidth = HeatmapDefaults.labelWidth + gridWidth
    val totalHeight = HeatmapDefaults.labelRowHeight + Spacing.xs + gridHeight
    val dayStyle = MaterialTheme.typography.labelSmall.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    )
    val monthStyle = MaterialTheme.typography.labelSmall.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val textMeasurer = rememberTextMeasurer()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = "Constancia",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Resultados registrados en las últimas $weeks semanas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Canvas(
            modifier = Modifier
                .size(width = totalWidth, height = totalHeight)
                .semantics {
                    contentDescription =
                        "$totalResults resultados en $activeDays días de las últimas $weeks semanas"
                }
        ) {
            val cellPx = HeatmapDefaults.cell.toPx()
            val gapPx = HeatmapDefaults.gap.toPx()
            val labelPx = HeatmapDefaults.labelWidth.toPx()
            val gridTop = HeatmapDefaults.labelRowHeight.toPx() + Spacing.xs.toPx()

            // Etiquetas de mes: solo cuando cambia el mes de la semana.
            var previousMonth: Month? = null
            for (column in 0 until weeks) {
                val weekStart = gridStart.plus(column * 7, DateTimeUnit.DAY)
                if (previousMonth == null || weekStart.month != previousMonth) {
                    val layout = textMeasurer.measure(monthShort(weekStart.month), monthStyle)
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(labelPx + column * (cellPx + gapPx), 0f)
                    )
                    previousMonth = weekStart.month
                }
            }

            // Iniciales de los días impares para no saturar la columna.
            listOf(0 to "L", 2 to "X", 4 to "V").forEach { (row, label) ->
                val layout = textMeasurer.measure(label, dayStyle)
                val y = gridTop + row * (cellPx + gapPx) + cellPx / 2f - layout.size.height / 2f
                drawText(textLayoutResult = layout, topLeft = Offset(0f, y))
            }

            for (column in 0 until weeks) {
                for (row in 0 until 7) {
                    val date = gridStart.plus(column * 7 + row, DateTimeUnit.DAY)
                    val count = countsByDay[date] ?: 0
                    val isFuture = date > lastDay
                    val level = heatLevel(count, maxCount)
                    val color = when {
                        isFuture -> emptyColor.copy(alpha = 0.15f)
                        level == 0 -> emptyColor
                        else -> primary.copy(alpha = levelAlpha(level))
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(
                            labelPx + column * (cellPx + gapPx),
                            gridTop + row * (cellPx + gapPx)
                        ),
                        size = Size(cellPx, cellPx),
                        cornerRadius = CornerRadius(HeatmapDefaults.cellRadius.toPx())
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Menos",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(
                modifier = Modifier
                    .size(HeatmapDefaults.legendCell)
                    .background(emptyColor, RoundedCornerShape(2.dp))
            )
            (1..HeatmapDefaults.maxLevel).forEach { level ->
                Box(
                    modifier = Modifier
                        .size(HeatmapDefaults.legendCell)
                        .background(
                            primary.copy(alpha = levelAlpha(level)),
                            RoundedCornerShape(2.dp)
                        )
                )
            }
            Text(
                text = "Más",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Nivel de intensidad (0-4) de un día según sus resultados y el máximo del periodo.
 */
internal fun heatLevel(count: Int, maxCount: Int): Int {
    if (count <= 0 || maxCount <= 0) return 0
    return when {
        count >= maxCount -> 4
        count * 4 >= maxCount * 3 -> 3
        count * 2 >= maxCount -> 2
        else -> 1
    }
}

private fun levelAlpha(level: Int): Float = when (level) {
    1 -> 0.28f
    2 -> 0.5f
    3 -> 0.72f
    else -> 1f
}

private fun startOfWeek(date: LocalDate): LocalDate =
    date.minus(date.dayOfWeek.ordinal, DateTimeUnit.DAY)

private fun monthShort(month: Month): String = when (month) {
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
