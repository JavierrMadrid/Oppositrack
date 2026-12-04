package com.oppositrack.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.presentation.home.TrainingStatsFilter
import com.oppositrack.presentation.theme.ChartColor5
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.theme.TrainingTypeAssigned
import com.oppositrack.presentation.theme.tabular
import com.oppositrack.presentation.theme.TrainingTypeFree
import com.oppositrack.presentation.theme.TrainingTypeTest
import com.oppositrack.presentation.theme.Warning
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private val MONTH_NAMES = listOf(
    "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
    "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
)

private data class SummarySegment(val color: Color, val value: Int, val label: String)

private object StatsDefaults {
    val loadingHeight = 120.dp
    val progressSize = 24.dp
    val progressStroke = 2.dp
    val blockSpacing = 8.dp
    val legendSpacing = 12.dp
    val barHeight = 8.dp
    val barGap = 4.dp
    val dotSize = 8.dp
    val legendItemSpacing = 6.dp
    val chipSpacing = 8.dp
    val chipIcon = 16.dp
}

/**
 * Compact statistics block shared by the client home and the trainer's client
 * detail. Instead of two oversized donuts it shows a headline number, a slim
 * segmented bar and a one-line legend for each group.
 */
@Composable
fun TrainingStatsSection(
    typeCounts: Map<TrainingType, Int>,
    totalTrainingCount: Int,
    testCounts: Map<String, Int>,
    totalTestCount: Int,
    selectedFilter: TrainingStatsFilter,
    selectedMonth: Int,
    selectedYear: Int,
    isStatsLoading: Boolean = false,
    onFilterChange: (TrainingStatsFilter) -> Unit,
    onMonthChange: (Int) -> Unit,
    onYearChange: (Int) -> Unit
) {
    val trainingSegments = listOf(
        SummarySegment(TrainingTypeFree, typeCounts[TrainingType.FREE] ?: 0, "Libre"),
        SummarySegment(TrainingTypeAssigned, typeCounts[TrainingType.TRAINER_ASSIGNED] ?: 0, "Entrenador"),
        SummarySegment(TrainingTypeTest, typeCounts[TrainingType.TEST_SIMULATION] ?: 0, "Simulación")
    )

    val testPalette = listOf(
        TrainingTypeTest,
        MaterialTheme.colorScheme.tertiary,
        Warning,
        MaterialTheme.colorScheme.error,
        ChartColor5
    )
    val sortedTests = testCounts.entries.sortedByDescending { it.value }
    val topTests = sortedTests.take(3)
    val otherTestsCount = sortedTests.drop(3).sumOf { it.value }
    val testSegments = topTests.mapIndexed { index, (name, count) ->
        SummarySegment(testPalette[index % testPalette.size], count, name)
    } + if (otherTestsCount > 0) {
        listOf(SummarySegment(MaterialTheme.colorScheme.onSurfaceVariant, otherTestsCount, "Otros"))
    } else {
        emptyList()
    }

    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Estadísticas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = periodLabel(selectedFilter, selectedMonth, selectedYear),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            StatsFilterRow(
                selectedFilter = selectedFilter,
                selectedMonth = selectedMonth,
                selectedYear = selectedYear,
                onFilterChange = onFilterChange,
                onMonthChange = onMonthChange,
                onYearChange = onYearChange
            )

            if (isStatsLoading) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(StatsDefaults.loadingHeight),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(StatsDefaults.progressSize),
                        strokeWidth = StatsDefaults.progressStroke
                    )
                }
            } else {
                SummaryBlock(
                    title = if (totalTrainingCount == 1) {
                        "Entrenamiento completado"
                    } else {
                        "Entrenamientos completados"
                    },
                    total = totalTrainingCount,
                    segments = trainingSegments,
                    emptyLabel = "Aún no hay entrenamientos en este periodo"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                SummaryBlock(
                    title = if (totalTestCount == 1) {
                        "Simulación completada"
                    } else {
                        "Simulaciones completadas"
                    },
                    total = totalTestCount,
                    segments = testSegments,
                    emptyLabel = "Aún no hay simulaciones en este periodo"
                )
            }
        }
    }
}

@Composable
private fun SummaryBlock(
    title: String,
    total: Int,
    segments: List<SummarySegment>,
    emptyLabel: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(StatsDefaults.blockSpacing)) {
        Column {
            Text(
                text = total.toString(),
                style = MaterialTheme.typography.headlineMedium.tabular(),
                fontWeight = FontWeight.Bold
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (total == 0) {
            Text(
                text = emptyLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            SegmentedBar(segments = segments, total = total)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(StatsDefaults.legendSpacing)
            ) {
                segments
                    .filter { it.value > 0 }
                    .take(4)
                    .forEach { segment ->
                        LegendItem(
                            segment = segment,
                            modifier = Modifier.weight(1f)
                        )
                    }
            }
        }
    }
}

@Composable
private fun SegmentedBar(
    segments: List<SummarySegment>,
    total: Int
) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val visible = segments.filter { it.value > 0 }

    // V-06 · la barra es solo visual: se resume para lectores de pantalla.
    val barDescription = visible.joinToString(", ") { "${it.value} ${it.label}" }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(StatsDefaults.barHeight)
            .semantics {
                contentDescription = "$total entrenamientos: $barDescription"
            }
    ) {
        if (total <= 0 || visible.isEmpty()) {
            drawRoundRect(
                color = track,
                cornerRadius = CornerRadius(size.height / 2f)
            )
            return@Canvas
        }

        val gap = if (visible.size > 1) StatsDefaults.barGap.toPx() else 0f
        val usable = size.width - gap * (visible.size - 1)
        var x = 0f

        visible.forEach { segment ->
            val width = usable * (segment.value.toFloat() / total)
            drawRoundRect(
                color = segment.color,
                topLeft = Offset(x, 0f),
                size = Size(width.coerceAtLeast(1f), size.height),
                cornerRadius = CornerRadius(minOf(width, size.height) / 2f)
            )
            x += width + gap
        }
    }
}

@Composable
private fun LegendItem(
    segment: SummarySegment,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(StatsDefaults.legendItemSpacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(StatsDefaults.dotSize),
            shape = CircleShape,
            color = segment.color
        ) {}
        Text(
            text = segment.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun statsFilterChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
)

private fun periodLabel(
    filter: TrainingStatsFilter,
    month: Int,
    year: Int
): String = when (filter) {
    TrainingStatsFilter.LAST_7_DAYS -> "Últimos 7 días"
    TrainingStatsFilter.MONTHLY -> "${MONTH_NAMES[(month - 1).coerceIn(0, 11)]} $year"
    TrainingStatsFilter.YEARLY -> year.toString()
}

/**
 * Fila de filtros: 7 días / Mes / Anual, con un único selector de año
 * compartido entre Mes y Anual. Se desplaza horizontalmente en pantallas
 * estrechas para no cortar chips.
 */
@Composable
fun StatsFilterRow(
    selectedFilter: TrainingStatsFilter,
    selectedMonth: Int,
    selectedYear: Int,
    onFilterChange: (TrainingStatsFilter) -> Unit,
    onMonthChange: (Int) -> Unit,
    onYearChange: (Int) -> Unit
) {
    val currentYear = remember {
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).year
    }
    val years = (currentYear - 4..currentYear).toList().reversed()

    var monthDropdownOpen by remember { mutableStateOf(false) }
    var yearDropdownOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(StatsDefaults.chipSpacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = selectedFilter == TrainingStatsFilter.LAST_7_DAYS,
            onClick = {
                monthDropdownOpen = false
                yearDropdownOpen = false
                onFilterChange(TrainingStatsFilter.LAST_7_DAYS)
            },
            label = { Text("7 días", style = MaterialTheme.typography.labelSmall) },
            colors = statsFilterChipColors()
        )

        // Modo mensual: el chip muestra el mes elegido y abre su selector.
        Box {
            FilterChip(
                selected = selectedFilter == TrainingStatsFilter.MONTHLY,
                onClick = {
                    yearDropdownOpen = false
                    onFilterChange(TrainingStatsFilter.MONTHLY)
                    monthDropdownOpen = true
                },
                label = {
                    Text(
                        text = if (selectedFilter == TrainingStatsFilter.MONTHLY)
                            MONTH_NAMES[selectedMonth - 1] else "Mes",
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                trailingIcon = {
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(StatsDefaults.chipIcon))
                },
                colors = statsFilterChipColors()
            )
            DropdownMenu(
                expanded = monthDropdownOpen && selectedFilter == TrainingStatsFilter.MONTHLY,
                onDismissRequest = { monthDropdownOpen = false }
            ) {
                MONTH_NAMES.forEachIndexed { index, name ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        onClick = { onMonthChange(index + 1); monthDropdownOpen = false }
                    )
                }
            }
        }

        // Modo anual: es un modo, no un selector de año. El año se elige
        // en el único chip de año que aparece debajo.
        FilterChip(
            selected = selectedFilter == TrainingStatsFilter.YEARLY,
            onClick = {
                monthDropdownOpen = false
                yearDropdownOpen = false
                onFilterChange(TrainingStatsFilter.YEARLY)
            },
            label = { Text("Anual", style = MaterialTheme.typography.labelSmall) },
            colors = statsFilterChipColors()
        )

        // Un solo selector de año, compartido por Mes y Anual.
        if (selectedFilter == TrainingStatsFilter.MONTHLY || selectedFilter == TrainingStatsFilter.YEARLY) {
            Box {
                FilterChip(
                    selected = true,
                    onClick = { yearDropdownOpen = true },
                    label = {
                        Text(
                            text = selectedYear.toString(),
                            style = MaterialTheme.typography.labelSmall.tabular()
                        )
                    },
                    trailingIcon = {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(StatsDefaults.chipIcon))
                    },
                    colors = statsFilterChipColors()
                )
                DropdownMenu(
                    expanded = yearDropdownOpen,
                    onDismissRequest = { yearDropdownOpen = false }
                ) {
                    years.forEach { year ->
                        DropdownMenuItem(
                            text = { Text(year.toString()) },
                            onClick = { onYearChange(year); yearDropdownOpen = false }
                        )
                    }
                }
            }
        }
    }
}
