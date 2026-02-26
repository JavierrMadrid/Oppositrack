package com.oppositrack.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
    isStatsLoading: Boolean = false,
    onFilterChange: (TrainingStatsFilter) -> Unit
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

            // Header + filter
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TrainingStatsFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = filter == selectedFilter,
                            onClick = { onFilterChange(filter) },
                            label = {
                                Text(
                                    text = when (filter) {
                                        TrainingStatsFilter.WEEKLY  -> "Semana"
                                        TrainingStatsFilter.MONTHLY -> "Mes"
                                        TrainingStatsFilter.YEARLY  -> "Año"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }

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

