package com.oppositrack.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.presentation.home.TrainingStatsFilter
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private val MONTH_NAMES = listOf(
    "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
    "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
)

/**
 * Shared composable: two donut charts showing:
 * 1. Completed trainings by type (FREE / TRAINER_ASSIGNED / TEST_SIMULATION)
 * 2. Completed test simulations by test name
 *
 * Reused in HomeScreen (client) and ClientDetailScreen (trainer view of a client).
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
    val colorFree    = MaterialTheme.colorScheme.primary
    val colorTrainer = Color(0xFFF59E0B)
    val colorSim     = MaterialTheme.colorScheme.secondary

    val trainingSegments = listOf(
        Triple(colorFree,    typeCounts[TrainingType.FREE]             ?: 0, "Libre"),
        Triple(colorTrainer, typeCounts[TrainingType.TRAINER_ASSIGNED] ?: 0, "Entrenador"),
        Triple(colorSim,     typeCounts[TrainingType.TEST_SIMULATION]  ?: 0, "Simulación")
    )

    val testPalette = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        Color(0xFFF59E0B),
        MaterialTheme.colorScheme.error,
        Color(0xFF8B5CF6)
    )
    val testSegments = testCounts.entries.mapIndexed { idx, (name, count) ->
        Triple(testPalette[idx % testPalette.size], count, name)
    }

    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {

            // ── Header ────────────────────────────────────────────────────
            Text(
                text = "Estadísticas",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            // ── Filtros ───────────────────────────────────────────────────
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
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            } else {
                // Chart 1: trainings by type
                Text(
                    text = "Entrenamientos completados",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    DonutChart(
                        segments = trainingSegments,
                        totalCount = totalTrainingCount,
                        modifier = Modifier.size(140.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        trainingSegments.forEach { (color, count, label) ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(10.dp),
                                    shape = CircleShape,
                                    color = color
                                ) {}
                                Text(
                                    text = "$label: $count",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                // Chart 2: simulations by test
                Text(
                    text = "Simulaciones completadas",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    DonutChart(
                        segments = testSegments,
                        totalCount = totalTestCount,
                        modifier = Modifier.size(140.dp)
                    )
                    if (testSegments.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            testSegments.forEach { (color, count, label) ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        modifier = Modifier.size(10.dp),
                                        shape = CircleShape,
                                        color = color
                                    ) {}
                                    Text(
                                        text = "${if (label.length > 14) label.take(14) + "…" else label}: $count",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Sin simulaciones completadas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Fila de filtros:
 * - "7 días": últimos 7 días
 * - "Mes ▼" + "YYYY ▼" (aparece al activar Mes): filtra por mes+año combinados
 * - "Año ▼": filtra el año entero sin mes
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
    var yearForMonthDropdownOpen by remember { mutableStateOf(false) }
    var yearDropdownOpen by remember { mutableStateOf(false) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // ── 7 días ───────────────────────────────────────────────────────
        FilterChip(
            selected = selectedFilter == TrainingStatsFilter.LAST_7_DAYS,
            onClick = { onFilterChange(TrainingStatsFilter.LAST_7_DAYS) },
            label = { Text("7 días", style = MaterialTheme.typography.labelSmall) }
        )

        // ── Mes ▼ ────────────────────────────────────────────────────────
        Box {
            FilterChip(
                selected = selectedFilter == TrainingStatsFilter.MONTHLY,
                onClick = {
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
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                }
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

        // ── Selector de año del mes (solo cuando MONTHLY está activo) ────
        if (selectedFilter == TrainingStatsFilter.MONTHLY) {
            Box {
                FilterChip(
                    selected = true,
                    onClick = { yearForMonthDropdownOpen = true },
                    label = {
                        Text(selectedYear.toString(), style = MaterialTheme.typography.labelSmall)
                    },
                    trailingIcon = {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
                DropdownMenu(
                    expanded = yearForMonthDropdownOpen,
                    onDismissRequest = { yearForMonthDropdownOpen = false }
                ) {
                    years.forEach { year ->
                        DropdownMenuItem(
                            text = { Text(year.toString()) },
                            onClick = { onYearChange(year); yearForMonthDropdownOpen = false }
                        )
                    }
                }
            }
        }

        // ── Año ▼ (año completo) ─────────────────────────────────────────
        Box {
            FilterChip(
                selected = selectedFilter == TrainingStatsFilter.YEARLY,
                onClick = {
                    onFilterChange(TrainingStatsFilter.YEARLY)
                    yearDropdownOpen = true
                },
                label = {
                    Text(
                        text = if (selectedFilter == TrainingStatsFilter.YEARLY)
                            selectedYear.toString() else "Año",
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                trailingIcon = {
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            )
            DropdownMenu(
                expanded = yearDropdownOpen && selectedFilter == TrainingStatsFilter.YEARLY,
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

/**
 * Donut / pie chart drawn with Canvas.
 */
@Composable
fun DonutChart(
    segments: List<Triple<Color, Int, String>>,
    totalCount: Int,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 900),
        label = "donut_fill"
    )
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 38.dp.toPx()
            val diameter = minOf(size.width, size.height)
            val arcSz = Size(diameter - strokePx, diameter - strokePx)
            val topLeft = Offset(
                x = (size.width - arcSz.width) / 2f,
                y = (size.height - arcSz.height) / 2f
            )
            if (totalCount == 0 || segments.isEmpty()) {
                drawArc(
                    color = emptyColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSz,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
            } else {
                var startAngle = -90f
                segments.forEach { (color, value, _) ->
                    val fraction = value.toFloat() / totalCount
                    val sweep = fraction * 360f * animatedProgress
                    if (sweep > 0f) {
                        drawArc(
                            color = color,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSz,
                            style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                        )
                    }
                    startAngle += fraction * 360f * animatedProgress
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$totalCount",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "total",
                style = MaterialTheme.typography.labelSmall,
                color = onSurfaceVariant
            )
        }
    }
}
