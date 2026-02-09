package com.oppositrack.presentation.stats

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.domain.model.TestProgress
import com.oppositrack.domain.model.TestResult
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.components.LineChart
import com.oppositrack.presentation.components.formatChartValue
import com.oppositrack.presentation.theme.ButtonShape
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.koinInject
import kotlin.time.Instant

/**
 * Statistics screen - different content based on user role
 *
 * CLIENT: Progress graphs, trends, historical results
 * TRAINER: Client selector dropdown + comparative/individual graphs (TODO: Sprint 4)
 *
 * @param isClient True if user is CLIENT, false if TRAINER
 * @param viewModel StatsViewModel (CLIENT only)
 */
@Composable
fun StatsScreen(
    isClient: Boolean,
    viewModel: StatsViewModel = koinInject()
) {
    if (isClient) {
        StatsScreenClient(viewModel = viewModel)
    } else {
        StatsScreenTrainer()
    }
}

/**
 * Stats screen for CLIENT
 * Shows progress, trends, and historical results
 */
@Composable
private fun StatsScreenClient(
    viewModel: StatsViewModel
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                state.isLoading && !state.hasData -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                state.error != null && !state.hasData -> {
                    ErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(StatsEvent.Refresh) }
                    )
                }
                !state.hasData -> {
                    EmptyStateContent()
                }
                else -> {
                    StatsContent(
                        state = state,
                        onEvent = viewModel::onEvent
                    )
                }
            }
        }
    }
}

/**
 * Main stats content
 */
@Composable
private fun StatsContent(
    state: StatsState,
    onEvent: (StatsEvent) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Estadísticas",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Solo se muestran simulaciones de pruebas físicas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Summary card
        item {
            SummaryCard(
                improvingCount = state.improvingCount,
                stableCount = state.stableCount,
                decliningCount = state.decliningCount
            )
        }

        // Filter chips (if there's data)
        if (state.allProgress.isNotEmpty()) {
            item {
                TestFilterChips(
                    allProgress = state.allProgress,
                    selectedTestId = state.selectedTestId,
                    onSelectTest = { testId ->
                        onEvent(StatsEvent.SelectTest(testId))
                    },
                    onClearFilter = {
                        onEvent(StatsEvent.ClearFilter)
                    }
                )
            }
        }

        // Progress cards
        item {
            Text(
                text = if (state.selectedTestId != null) "Progreso Detallado" else "Tu Progreso",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        items(state.displayProgress) { progress ->
            val historicalResults = state.resultsByTestId[progress.testId] ?: emptyList()
            ProgressCard(
                progress = progress,
                historicalResults = historicalResults
            )
        }

        // Historical results section
        if (state.filteredResults.isNotEmpty()) {
            item {
                Text(
                    text = "Histórico de Resultados",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }

            items(state.filteredResults.take(10)) { result ->
                HistoricalResultCard(result = result)
            }

            if (state.filteredResults.size > 10) {
                item {
                    Text(
                        text = "... y ${state.filteredResults.size - 10} resultados más",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

/**
 * Summary card with trend counts
 */
@Composable
private fun SummaryCard(
    improvingCount: Int,
    stableCount: Int,
    decliningCount: Int
) {
    ModernCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        elevation = 3.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            TrendSummaryItem(
                count = improvingCount,
                label = "Mejorando",
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                color = MaterialTheme.colorScheme.tertiary
            )

            VerticalDivider(modifier = Modifier.height(60.dp))

            TrendSummaryItem(
                count = stableCount,
                label = "Estables",
                icon = Icons.AutoMirrored.Filled.TrendingFlat,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            VerticalDivider(modifier = Modifier.height(60.dp))

            TrendSummaryItem(
                count = decliningCount,
                label = "Bajando",
                icon = Icons.AutoMirrored.Filled.TrendingDown,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

/**
 * Individual trend summary item
 */
@Composable
private fun TrendSummaryItem(
    count: Int,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: androidx.compose.ui.graphics.Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(32.dp)
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

/**
 * Filter chips for test selection
 */
@Composable
private fun TestFilterChips(
    allProgress: List<TestProgress>,
    selectedTestId: String?,
    onSelectTest: (String) -> Unit,
    onClearFilter: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Filtrar por prueba:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // "Todas" chip
            item {
                FilterChip(
                    selected = selectedTestId == null,
                    onClick = onClearFilter,
                    label = { Text("Todas") },
                    leadingIcon = if (selectedTestId == null) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null
                )
            }

            // Individual test chips
            items(allProgress) { progress ->
                FilterChip(
                    selected = selectedTestId == progress.testId,
                    onClick = { onSelectTest(progress.testId) },
                    label = { Text(progress.testName) },
                    leadingIcon = if (selectedTestId == progress.testId) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null
                )
            }
        }
    }
}

/**
 * Progress card for a single test
 */
@Composable
private fun ProgressCard(
    progress: TestProgress,
    historicalResults: List<TestResult>
) {
    val trendColor = when (progress.trend) {
        ProgressTrend.IMPROVING -> MaterialTheme.colorScheme.tertiary
        ProgressTrend.DECLINING -> MaterialTheme.colorScheme.error
        ProgressTrend.STABLE -> MaterialTheme.colorScheme.onSurfaceVariant
        ProgressTrend.INSUFFICIENT_DATA -> MaterialTheme.colorScheme.outline
    }

    val trendIcon = when (progress.trend) {
        ProgressTrend.IMPROVING -> Icons.AutoMirrored.Filled.TrendingUp
        ProgressTrend.DECLINING -> Icons.AutoMirrored.Filled.TrendingDown
        ProgressTrend.STABLE -> Icons.AutoMirrored.Filled.TrendingFlat
        ProgressTrend.INSUFFICIENT_DATA -> Icons.Default.Info
    }

    val trendText = when (progress.trend) {
        ProgressTrend.IMPROVING -> "Mejorando"
        ProgressTrend.DECLINING -> "Bajando"
        ProgressTrend.STABLE -> "Estable"
        ProgressTrend.INSUFFICIENT_DATA -> "Datos insuficientes"
    }

    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Header with test name and trend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = progress.testName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${progress.totalAttempts} intentos registrados",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Trend badge
                AssistChip(
                    onClick = { },
                    label = { Text(trendText, fontWeight = FontWeight.SemiBold) },
                    leadingIcon = {
                        Icon(
                            imageVector = trendIcon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = trendColor.copy(alpha = 0.15f),
                        labelColor = trendColor,
                        leadingIconContentColor = trendColor
                    )
                )
            }

            HorizontalDivider()

            // Current value and best value
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Último resultado",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatValue(progress.currentValue, progress.testName),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Mejor resultado",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatValue(progress.bestValue, progress.testName),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            // Historical trend chart
            if (historicalResults.size >= 2) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Evolución",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LineChart(
                        dataPoints = historicalResults.map { it.value },
                        lineColor = trendColor,
                        showGrid = true,
                        minLabel = formatChartValue(progress.bestValue, progress.testName),
                        maxLabel = formatChartValue(historicalResults.maxOf { it.value }, progress.testName)
                    )
                }
            }

            // Progress indicator (linear progress showing current vs best)
            if (progress.bestValue > 0) {
                val progressFraction = (progress.currentValue / progress.bestValue).coerceIn(0.0, 1.0)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { progressFraction.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = trendColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Text(
                        text = "${(progressFraction * 100).toInt()}% de tu mejor marca",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Historical result card
 */
@Composable
private fun HistoricalResultCard(
    result: TestResult
) {
    ModernCard(elevation = 1.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatDate(result.recordedDate),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = result.notes ?: "Sin notas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = formatValue(result.value, ""),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * Empty state when no progress data
 */
@Composable
private fun EmptyStateContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.BarChart,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        )

        Text(
            text = "Sin Estadísticas",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Las estadísticas muestran tu progreso en simulaciones de pruebas físicas.\n\nCrea entrenamientos de tipo \"Simulación de Prueba\" y registra tus resultados para ver tu evolución.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = { /* Navigate to record result */ },
            shape = ButtonShape
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Registrar Resultado")
        }
    }
}

/**
 * Error content with retry
 */
@Composable
private fun ErrorContent(
    error: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Error,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.error
        )

        Text(
            text = "Error al cargar estadísticas",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Button(
            onClick = onRetry,
            shape = ButtonShape
        ) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Reintentar")
        }
    }
}

/**
 * Placeholder for TRAINER stats (Sprint 4)
 */
@Composable
private fun StatsScreenTrainer() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Groups,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            )
            Text(
                text = "Estadísticas Entrenador",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Próximamente: Dropdown de clientes + Gráficos comparativos",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Format value with appropriate units
 */
private fun formatValue(value: Double, testName: String): String {
    return when {
        // Time-based tests: carrera, natación, tiempo
        testName.contains("tiempo", ignoreCase = true) ||
        testName.contains("carrera", ignoreCase = true) ||
        testName.contains("natación", ignoreCase = true) ||
        testName.contains("natacion", ignoreCase = true) ||
        testName.contains("metros", ignoreCase = true) -> {
            // Time format: mm:ss or hh:mm:ss
            val totalSeconds = value.toInt()
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60

            when {
                hours > 0 -> "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
                minutes > 0 -> "$minutes:${seconds.toString().padStart(2, '0')}"
                else -> "${seconds}s"
            }
        }
        // Distance tests
        testName.contains("distancia", ignoreCase = true) || testName.contains("salto", ignoreCase = true) -> {
            // Distance format: X.XX m
            "${(value * 100).toInt() / 100.0} m"
        }
        // Repetition-based tests
        testName.contains("repeticiones", ignoreCase = true) ||
        testName.contains("flexiones", ignoreCase = true) ||
        testName.contains("abdominales", ignoreCase = true) -> {
            // Count format: X reps
            "${value.toInt()} reps"
        }
        else -> {
            // Generic format
            if (value % 1.0 == 0.0) {
                value.toInt().toString()
            } else {
                "${(value * 100).toInt() / 100.0}"
            }
        }
    }
}

/**
 * Format date for display
 */
private fun formatDate(instant: Instant): String {
    val localDateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
    val date = localDateTime.date

    val day = date.day
    val month = when (date.month) {
        kotlinx.datetime.Month.JANUARY -> "Ene"
        kotlinx.datetime.Month.FEBRUARY -> "Feb"
        kotlinx.datetime.Month.MARCH -> "Mar"
        kotlinx.datetime.Month.APRIL -> "Abr"
        kotlinx.datetime.Month.MAY -> "May"
        kotlinx.datetime.Month.JUNE -> "Jun"
        kotlinx.datetime.Month.JULY -> "Jul"
        kotlinx.datetime.Month.AUGUST -> "Ago"
        kotlinx.datetime.Month.SEPTEMBER -> "Sep"
        kotlinx.datetime.Month.OCTOBER -> "Oct"
        kotlinx.datetime.Month.NOVEMBER -> "Nov"
        kotlinx.datetime.Month.DECEMBER -> "Dic"
    }
    val year = date.year

    return "$day $month $year"
}
