package com.oppositrack.presentation.stats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.domain.model.TestProgress
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.presentation.components.LineChart
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.components.formatChartValue
import com.oppositrack.presentation.theme.ButtonShape
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Statistics screen - different content based on user role
 *
 * CLIENT: Progress graphs, trends, historical results
 * TRAINER: Client selector dropdown + comparative/individual graphs (TODO: Sprint 4)
 *
 * @param isClient True if user is CLIENT, false if TRAINER
 * @param clientId Optional client ID to show stats for (used when trainer views client detail)
 */
@Composable
fun StatsScreen(
    isClient: Boolean,
    clientId: String? = null,
    onNavigateToCreateTraining: (() -> Unit)? = null,
    onNavigateToResultHistory: ((clientId: String?) -> Unit)? = null
) {
    if (isClient) {
        // Get ViewModel with or without clientId
        val viewModel = if (clientId != null) {
            koinViewModel<StatsViewModel> { parametersOf(clientId) }
        } else {
            koinViewModel<StatsViewModel>()
        }
        StatsScreenClient(
            viewModel = viewModel,
            onNavigateToCreateTraining = onNavigateToCreateTraining,
            onNavigateToResultHistory = onNavigateToResultHistory
        )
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
    viewModel: StatsViewModel,
    onNavigateToCreateTraining: (() -> Unit)? = null,
    onNavigateToResultHistory: ((clientId: String?) -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(contentWindowInsets = WindowInsets(0)) { paddingValues ->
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
                state.noOppositionConfigured -> {
                    NoOppositionContent(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                state.error != null && !state.hasData -> {
                    StatsErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(StatsEvent.Refresh) }
                    )
                }
                !state.hasData -> {
                    EmptyStateContent(onNavigateToCreateTraining = onNavigateToCreateTraining)
                }
                else -> {
                    StatsContent(
                        state = state,
                        onEvent = viewModel::onEvent,
                        onNavigateToResultHistory = onNavigateToResultHistory
                    )
                }
            }
        }
    }
}

/**
 * Main stats content
 * Made public so it can be reused in ClientDetailScreen for trainers
 */
@Composable
fun StatsContent(
    state: StatsState,
    onEvent: (StatsEvent) -> Unit,
    onNavigateToResultHistory: ((clientId: String?) -> Unit)? = null
) {
    val resultsToShow = 5
    var fullScreenProgress by remember { mutableStateOf<TestProgress?>(null) }

    // Full-screen chart dialog (outside LazyColumn so state survives)
    fullScreenProgress?.let { prog ->
        val allResults = state.resultsByTestId[prog.testId] ?: emptyList()
        val filtered = filterByChartTime(allResults, state.chartFilter, state)
        FullScreenChartDialog(
            progress = prog,
            historicalResults = filtered,
            onDismiss = { fullScreenProgress = null }
        )
    }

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
                    text = "Se muestran estadísticas sobre las simulaciones de pruebas físicas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Filter chips (if there's data)
        if (state.allProgress.isNotEmpty()) {
            item {
                TestFilterChips(
                    allProgress = state.allProgress,
                    selectedTestId = state.selectedTestId,
                    onSelectTest = { testId -> onEvent(StatsEvent.SelectTest(testId)) },
                    onClearFilter = { onEvent(StatsEvent.ClearFilter) }
                )
            }

            // Chart time range filter chips
            item {
                com.oppositrack.presentation.components.StatsFilterRow(
                    selectedFilter = when (state.chartFilter) {
                        StatsChartFilter.LAST_7_DAYS -> com.oppositrack.presentation.home.TrainingStatsFilter.LAST_7_DAYS
                        StatsChartFilter.MONTH -> com.oppositrack.presentation.home.TrainingStatsFilter.MONTHLY
                        StatsChartFilter.YEAR  -> com.oppositrack.presentation.home.TrainingStatsFilter.YEARLY
                    },
                    selectedMonth = state.selectedMonth,
                    selectedYear = state.selectedYear,
                    onFilterChange = { tsf ->
                        val chartFilter = when (tsf) {
                            com.oppositrack.presentation.home.TrainingStatsFilter.LAST_7_DAYS -> StatsChartFilter.LAST_7_DAYS
                            com.oppositrack.presentation.home.TrainingStatsFilter.MONTHLY -> StatsChartFilter.MONTH
                            com.oppositrack.presentation.home.TrainingStatsFilter.YEARLY  -> StatsChartFilter.YEAR
                        }
                        onEvent(StatsEvent.ChangeChartFilter(chartFilter))
                    },
                    onMonthChange = { onEvent(StatsEvent.ChangeChartMonth(it)) },
                    onYearChange  = { onEvent(StatsEvent.ChangeChartYear(it)) }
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
            val allResults = state.resultsByTestId[progress.testId] ?: emptyList()
            val historicalResults = filterByChartTime(allResults, state.chartFilter, state)
            ProgressCard(
                progress = progress,
                historicalResults = historicalResults,
                onShowFullScreen = { fullScreenProgress = progress }
            )
        }

        // Trends card (only when filtering by specific test)
        if (state.selectedTestId != null && state.selectedTestProgress != null) {
            item {
                Text(
                    text = "Tendencia",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }

            item {
                val historicalResults = state.resultsByTestId[state.selectedTestId] ?: emptyList()
                TrendsCard(
                    progress = state.selectedTestProgress,
                    historicalResults = historicalResults
                )
            }
        }

        // Historical results section (with pagination - best practice)
        if (state.filteredResults.isNotEmpty()) {
            item {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Histórico de Resultados",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${state.filteredResults.size} total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Show paginated results (best practice for large lists)
        val displayedResults = state.filteredResults.take(resultsToShow)
        val hasMoreResults = state.filteredResults.size > resultsToShow

        // Historical results list (integrated in main LazyColumn)
        items(
            items = displayedResults,
            key = { it.id }
        ) { result ->
            val testName = if (state.selectedTestId != null) {
                state.selectedTestProgress?.testName ?: ""
            } else {
                state.allProgress.find { it.testId == result.physicalTestId }?.testName ?: ""
            }
            HistoricalResultCard(
                result = result,
                testName = testName
            )
        }

        // "Ver historial completo" button when there are more than 5 results
        if (hasMoreResults) {
            item {
                OutlinedButton(
                    onClick = { onNavigateToResultHistory?.invoke(state.clientId) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    shape = ButtonShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Consultar historial completo (${state.filteredResults.size} resultados)")
                }
            }
        }

        // Add bottom spacing after historical results
        if (state.filteredResults.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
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
    historicalResults: List<TestResult>,
    onShowFullScreen: () -> Unit = {}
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
            // Header with test name + fullscreen button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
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
                if (historicalResults.size >= 2) {
                    IconButton(
                        onClick = onShowFullScreen,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fullscreen,
                            contentDescription = "Ver gráfica completa",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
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
                        passingThreshold = progress.passingThreshold,
                        passingThresholdLabel = progress.passingThreshold?.let {
                            formatChartValue(it, progress.testName)
                        },
                        minLabel = formatChartValue(progress.bestValue, progress.testName),
                        maxLabel = formatChartValue(historicalResults.maxOf { it.value }, progress.testName)
                    )
                }
            }

            // Approved / failed attempt counts
            if (historicalResults.isNotEmpty()) {
                val passed = historicalResults.count { it.passed }
                val failed = historicalResults.size - passed
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = "$passed aprobados",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cancel,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "$failed suspendidos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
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
    result: TestResult,
    testName: String
) {
    ModernCard(elevation = 1.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (testName.isNotBlank()) {
                Text(
                    text = testName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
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
                    text = formatValue(result.value, testName),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * State shown when user has no opposition configured
 */
@Composable
private fun NoOppositionContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = Icons.Default.BarChart,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        )
        Text(
            text = "Sin oposición seleccionada",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Las estadísticas muestran tus resultados en simulaciones de pruebas físicas. Para verlas, primero selecciona tu oposición en el perfil.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Empty state when no progress data
 * Made public so it can be reused in ClientDetailScreen for trainers
 */
@Composable
fun EmptyStateContent(onNavigateToCreateTraining: (() -> Unit)? = null) {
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
            onClick = { onNavigateToCreateTraining?.invoke() },
            enabled = onNavigateToCreateTraining != null,
            shape = ButtonShape
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Crear Entrenamiento")
        }
    }
}

/**
 * Error content with retry
 * Made public so it can be reused in ClientDetailScreen for trainers
 */
@Composable
fun StatsErrorContent(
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
 * Trends card showing consecutive trend count
 */
@Composable
private fun TrendsCard(
    progress: TestProgress,
    historicalResults: List<TestResult>
) {
    var showExplanationDialog by remember { mutableStateOf(false) }

    val consecutiveCount = calculateConsecutiveTrendCount(
        historicalResults = historicalResults,
        currentTrend = progress.trend,
        measurementUnit = progress.measurementUnit
    )

    val (trendColor, trendIcon, trendLabel) = when (progress.trend) {
        ProgressTrend.IMPROVING -> Triple(
            MaterialTheme.colorScheme.tertiary, // Verde
            Icons.AutoMirrored.Filled.TrendingUp,
            "mejoras consecutivas"
        )
        ProgressTrend.DECLINING -> Triple(
            MaterialTheme.colorScheme.error, // Rojo
            Icons.AutoMirrored.Filled.TrendingDown,
            "descensos consecutivos"
        )
        ProgressTrend.STABLE -> Triple(
            MaterialTheme.colorScheme.primary, // Azul
            Icons.AutoMirrored.Filled.TrendingFlat,
            "resultados estables"
        )
        ProgressTrend.INSUFFICIENT_DATA -> Triple(
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Default.Info,
            "datos insuficientes"
        )
    }

    ModernCard(
        elevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showExplanationDialog = true },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = trendIcon,
                    contentDescription = null,
                    tint = trendColor,
                    modifier = Modifier.size(32.dp)
                )

                if (progress.trend == ProgressTrend.INSUFFICIENT_DATA) {
                    Text(
                        text = "Datos insuficientes",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    Text(
                        text = "$consecutiveCount $trendLabel",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "Más información",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (showExplanationDialog) {
        TrendExplanationDialog(
            onDismiss = { showExplanationDialog = false }
        )
    }
}

/**
 * Dialog explaining trend calculation requirements
 */
@Composable
private fun TrendExplanationDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "¿Cómo se calculan las tendencias?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Las tendencias muestran el número de pruebas consecutivas que has mejorado, empeorado o mantenido estable.",
                    style = MaterialTheme.typography.bodyMedium
                )

                HorizontalDivider()

                Text(
                    text = "Requisitos mínimos:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = "• Se necesitan al menos 3 resultados registrados para calcular tendencias",
                    style = MaterialTheme.typography.bodyMedium
                )

                Text(
                    text = "• Se utiliza regresión lineal para detectar la dirección de tu progreso",
                    style = MaterialTheme.typography.bodyMedium
                )

                Text(
                    text = "• Cambios menores al 2% por prueba se consideran estables",
                    style = MaterialTheme.typography.bodyMedium
                )

                Text(
                    text = "• El algoritmo diferencia entre pruebas de tiempo (menor es mejor) y repeticiones (mayor es mejor)",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Entendido")
            }
        }
    )
}

/**
 * Determine if a test is "lower is better" (time-based) or "higher is better" (reps/distance)
 * Based on the measurement unit from the database
 */
private fun isLowerBetter(measurementUnit: TestUnit): Boolean {
    return when (measurementUnit) {
        TestUnit.TIME -> true              // Lower time is better
        TestUnit.REPETITIONS -> false      // More reps is better
        TestUnit.DISTANCE -> false         // More distance is better (salto, lanzamiento)
        TestUnit.CENTIMETERS -> false      // More centimeters is better (salto, flexibilidad)
        TestUnit.POINTS -> false           // More points is better
    }
}

/**
 * Calculate consecutive trend count from historical results
 */
private fun calculateConsecutiveTrendCount(
    historicalResults: List<TestResult>,
    currentTrend: ProgressTrend,
    measurementUnit: TestUnit
): Int {
    if (historicalResults.size < 2 || currentTrend == ProgressTrend.INSUFFICIENT_DATA) {
        return 0
    }

    // Sort by date ascending (oldest first)
    val sortedResults = historicalResults.sortedBy { it.recordedDate }

    // Determine if lower or higher is better for this test
    val lowerIsBetter = isLowerBetter(measurementUnit)

    var count = 0
    // Start from the most recent result and go backwards
    for (i in sortedResults.size - 1 downTo 1) {
        val current = sortedResults[i].value
        val previous = sortedResults[i - 1].value

        // Calculate if improving or declining based on test type
        val isImproving = if (lowerIsBetter) {
            current < previous * 0.95 // For time-based tests, lower is better
        } else {
            current > previous * 1.05 // For reps/distance, higher is better
        }

        val isDeclining = if (lowerIsBetter) {
            current > previous * 1.05 // For time-based tests, higher is worse
        } else {
            current < previous * 0.95 // For reps/distance, lower is worse
        }

        val matchesTrend = when (currentTrend) {
            ProgressTrend.IMPROVING -> isImproving
            ProgressTrend.DECLINING -> isDeclining
            ProgressTrend.STABLE -> !isImproving && !isDeclining
        }

        if (matchesTrend) {
            count++
        } else {
            break // Stop counting when trend breaks
        }
    }

    return count
}


/**
 * Full-screen chart dialog
 */
@Composable
private fun FullScreenChartDialog(
    progress: TestProgress,
    historicalResults: List<TestResult>,
    onDismiss: () -> Unit
) {
    val trendColor = when (progress.trend) {
        ProgressTrend.IMPROVING -> MaterialTheme.colorScheme.tertiary
        ProgressTrend.DECLINING -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = progress.testName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${historicalResults.size} resultados",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }
                HorizontalDivider()
                if (historicalResults.size >= 2) {
                    LineChart(
                        dataPoints = historicalResults.map { it.value },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        lineColor = trendColor,
                        showGrid = true,
                        passingThreshold = progress.passingThreshold,
                        passingThresholdLabel = progress.passingThreshold?.let {
                            formatChartValue(it, progress.testName)
                        },
                        minLabel = formatChartValue(progress.bestValue, progress.testName),
                        maxLabel = historicalResults.maxOfOrNull { it.value }?.let {
                            formatChartValue(it, progress.testName)
                        }
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Se necesitan al menos 2 resultados para mostrar la gráfica",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Filter test results by chart time range
 */
private fun filterByChartTime(results: List<TestResult>, filter: StatsChartFilter, state: StatsState): List<TestResult> {
    return when (filter) {
        StatsChartFilter.LAST_7_DAYS -> {
            val cutoff = Clock.System.now() - 7.days
            results.filter { it.recordedDate >= cutoff }
        }
        StatsChartFilter.MONTH -> {
            results.filter { result ->
                val ldt = result.recordedDate.toLocalDateTime(TimeZone.currentSystemDefault())
                ldt.month.number == state.selectedMonth && ldt.year == state.selectedYear
            }
        }
        StatsChartFilter.YEAR -> {
            results.filter { result ->
                val ldt = result.recordedDate.toLocalDateTime(TimeZone.currentSystemDefault())
                ldt.year == state.selectedYear
            }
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
