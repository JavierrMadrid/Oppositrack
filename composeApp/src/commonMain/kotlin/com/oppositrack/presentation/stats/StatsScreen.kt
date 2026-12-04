package com.oppositrack.presentation.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.domain.model.TestGoal
import com.oppositrack.domain.model.TestProgress
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.presentation.components.ActivityHeatmap
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.components.ProgressChart
import com.oppositrack.presentation.components.ProgressChartPoint
import com.oppositrack.presentation.components.SkeletonCard
import com.oppositrack.presentation.components.SkeletonMetricRow
import com.oppositrack.presentation.components.SkeletonText
import com.oppositrack.presentation.components.Sparkline
import com.oppositrack.presentation.components.StatsFilterRow
import com.oppositrack.presentation.components.statsFilterChipColors
import com.oppositrack.presentation.home.TrainingStatsFilter
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.ChipShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.theme.tabular
import com.oppositrack.presentation.share.ProgressShareDialog
import com.oppositrack.presentation.share.toProgressReportData
import com.oppositrack.presentation.share.toProgressShareData
import com.oppositrack.presentation.util.clientStatsViewModelKey
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** Resultados que se muestran en la vista previa del histórico. */
private const val RESULTS_PREVIEW_LIMIT = 5

/** Altura de la gráfica principal dentro de la tarjeta de evolución. */
private val EvolutionChartHeight = 220.dp

/** Altura de la sparkline de cada tarjeta de prueba. */
private val CardSparklineHeight = 56.dp

/** Altura de la barra hacia el objetivo. */
private val GoalBarHeight = 6.dp

/** Alto del separador entre métricas del resumen. */
private val SummaryDividerHeight = 32.dp

/** Tamaño de los iconos de los estados vacío y de error. */
private val StateIconSize = Sizes.iconExtraLarge
private val ErrorIconSize = Sizes.touchTarget

/** Alto de los títulos simulados del esqueleto de carga. */
private val SkeletonHeadingHeight = 28.dp

/** Altura de la gráfica en la pantalla completa. */
private val FullScreenChartHeight = 240.dp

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
            // V-05 · key por cliente: la pantalla puede reutilizarse para otro
            // cliente (detalle embebido) y no debe heredar sus datos.
            koinViewModel<StatsViewModel>(key = clientStatsViewModelKey(clientId)) {
                parametersOf(clientId)
            }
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

    // The ViewModel survives bottom-tab switches, so refresh when the tab is
    // shown again. Skip the first composition because init already loads.
    LaunchedEffect(Unit) {
        if (!state.isLoading) {
            viewModel.onEvent(StatsEvent.Refresh)
        }
    }

    Scaffold(contentWindowInsets = WindowInsets(0)) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                state.isLoading && !state.hasData -> {
                    StatsLoadingSkeleton()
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
                        onNavigateToResultHistory = onNavigateToResultHistory,
                        showShareAction = true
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
    onNavigateToResultHistory: ((clientId: String?) -> Unit)? = null,
    canEditGoals: Boolean = true,
    showShareAction: Boolean = false
) {
    var fullScreenProgress by remember { mutableStateOf<TestProgress?>(null) }

    val resultsByTestId = state.resultsByTestId
    // Los filtros de periodo se aplican una vez por cambio de rango, no en cada
    // recomposición.
    val filteredByTest = remember(
        resultsByTestId,
        state.chartFilter,
        state.selectedMonth,
        state.selectedYear
    ) {
        resultsByTestId.mapValues { (_, results) ->
            filterByChartTime(results, state.chartFilter, state)
        }
    }
    val orderedByTest = remember(resultsByTestId) {
        resultsByTestId.mapValues { (_, results) -> results.sortedBy { it.recordedDate } }
    }
    val activityByDay = remember(orderedByTest) {
        countResultsPerDay(orderedByTest.values.flatten())
    }
    val progressByTestId = remember(state.allProgress) {
        state.allProgress.associateBy { it.testId }
    }

    // P-22 · la tarjeta y el informe se generan al abrir el diálogo, no en
    // cada recomposición. El instante fija la fecha del nombre de archivo.
    var shareRequestedAt by remember { mutableStateOf<Instant?>(null) }

    shareRequestedAt?.let { generatedAt ->
        val shareData = remember(
            state.allProgress,
            state.resultsByTestId,
            state.goalsByTestId,
            state.oppositionName,
            generatedAt
        ) {
            state.toProgressShareData(
                oppositionName = state.oppositionName,
                generatedAt = generatedAt
            )
        }
        val reportData = remember(
            state.allProgress,
            state.resultsByTestId,
            state.goalsByTestId,
            state.oppositionName,
            generatedAt
        ) {
            state.toProgressReportData(
                oppositionName = state.oppositionName,
                generatedAt = generatedAt
            )
        }
        ProgressShareDialog(
            data = shareData,
            reportData = reportData,
            onDismiss = { shareRequestedAt = null }
        )
    }

    fullScreenProgress?.let { progress ->
        FullScreenChartDialog(
            progress = progress,
            results = orderedByTest[progress.testId].orEmpty(),
            goal = state.goalsByTestId.goalForTest(progress.testId),
            onDismiss = { fullScreenProgress = null }
        )
    }

    val goalDialogProgress = state.goalDialogProgress
    if (goalDialogProgress != null && canEditGoals) {
        GoalDialog(
            testName = goalDialogProgress.testName,
            unit = goalDialogProgress.measurementUnit,
            currentGoal = state.goalsByTestId.goalForTest(goalDialogProgress.testId),
            isSaving = state.isSavingGoal,
            error = state.goalError,
            onDismiss = { onEvent(StatsEvent.DismissGoalDialog) },
            onDismissError = { onEvent(StatsEvent.DismissGoalError) },
            onSave = { value ->
                onEvent(StatsEvent.SaveGoal(goalDialogProgress.testId, value))
            },
            onDelete = {
                onEvent(StatsEvent.DeleteGoal(goalDialogProgress.testId))
            }
        )
    }

    val filteredResults = state.filteredResults
    val displayedResults = filteredResults.take(RESULTS_PREVIEW_LIMIT)
    val hasMoreResults = filteredResults.size > RESULTS_PREVIEW_LIMIT
    val showTestName = state.selectedTestId == null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = Spacing.lg,
            vertical = Spacing.lg
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Text(
                        text = "Estadísticas",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Tu progreso en las pruebas físicas de tu oposición",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (showShareAction) {
                    IconButton(
                        onClick = { shareRequestedAt = Clock.System.now() },
                        enabled = state.totalResults > 0
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Compartir mi progreso",
                            modifier = Modifier.size(Sizes.iconLarge),
                            tint = if (state.totalResults > 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }

        item {
            SummaryCard(
                testsWithData = state.testsWithData,
                totalResults = state.totalResults,
                passRatePercent = state.passRatePercent
            )
        }

        item {
            TestFilterChips(
                allProgress = state.allProgress,
                selectedTestId = state.selectedTestId,
                onSelectTest = { testId -> onEvent(StatsEvent.SelectTest(testId)) },
                onClearFilter = { onEvent(StatsEvent.ClearFilter) }
            )
        }

        item {
            StatsFilterRow(
                selectedFilter = when (state.chartFilter) {
                    StatsChartFilter.LAST_7_DAYS -> TrainingStatsFilter.LAST_7_DAYS
                    StatsChartFilter.MONTH -> TrainingStatsFilter.MONTHLY
                    StatsChartFilter.YEAR -> TrainingStatsFilter.YEARLY
                },
                selectedMonth = state.selectedMonth,
                selectedYear = state.selectedYear,
                onFilterChange = { filter ->
                    val chartFilter = when (filter) {
                        TrainingStatsFilter.LAST_7_DAYS -> StatsChartFilter.LAST_7_DAYS
                        TrainingStatsFilter.MONTHLY -> StatsChartFilter.MONTH
                        TrainingStatsFilter.YEARLY -> StatsChartFilter.YEAR
                    }
                    onEvent(StatsEvent.ChangeChartFilter(chartFilter))
                },
                onMonthChange = { onEvent(StatsEvent.ChangeChartMonth(it)) },
                onYearChange = { onEvent(StatsEvent.ChangeChartYear(it)) }
            )
        }

        item {
            Text(
                text = if (state.selectedTestId != null) "Progreso detallado" else "Tu progreso",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        }

        items(
            items = state.displayProgress,
            key = { it.testId }
        ) { progress ->
            ProgressCard(
                progress = progress,
                results = orderedByTest[progress.testId].orEmpty(),
                filteredResults = filteredByTest[progress.testId].orEmpty(),
                goal = state.goalsByTestId.goalForTest(progress.testId),
                canEditGoal = canEditGoals,
                onEditGoal = { onEvent(StatsEvent.OpenGoalDialog(progress.testId)) },
                onShowFullScreen = { fullScreenProgress = progress }
            )
        }

        // La evolución completa solo ocupa espacio cuando hay una prueba filtrada.
        if (state.selectedTestId != null && state.selectedTestProgress != null) {
            val selected = state.selectedTestProgress
            item {
                EvolutionCard(
                    progress = selected,
                    results = filteredByTest[selected.testId].orEmpty(),
                    goal = state.goalsByTestId.goalForTest(selected.testId)
                )
            }

            item {
                TrendsCard(
                    progress = selected,
                    historicalResults = orderedByTest[selected.testId].orEmpty()
                )
            }
        }

        if (activityByDay.isNotEmpty()) {
            item {
                ModernCard {
                    ActivityHeatmap(countsByDay = activityByDay)
                }
            }
        }

        if (displayedResults.isNotEmpty()) {
            item {
                HistoryCard(
                    results = displayedResults,
                    totalCount = filteredResults.size,
                    progressByTestId = progressByTestId,
                    resultsByTestId = orderedByTest,
                    showTestName = showTestName
                )
            }
        }

        // P-06: el historial completo también es la entrada a los comentarios
        // anclados a una marca, así que debe ser accesible aunque quepan todas
        // en la vista previa.
        if (filteredResults.isNotEmpty()) {
            item {
                OutlinedButton(
                    onClick = { onNavigateToResultHistory?.invoke(state.clientId) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = ButtonShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconMedium)
                    )
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Text("Consultar historial completo (${filteredResults.size} resultados)")
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(Spacing.lg))
        }
    }
}

/**
 * Esqueleto de la primera carga: título, resumen y dos tarjetas de prueba, con
 * la misma silueta que el contenido real.
 */
@Composable
private fun StatsLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Spacing.lg, vertical = Spacing.lg)
            .semantics { contentDescription = "Cargando" },
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            SkeletonText(widthFraction = 0.45f, height = SkeletonHeadingHeight)
            SkeletonText(widthFraction = 0.7f)
        }

        ModernCard {
            SkeletonMetricRow(count = 3)
        }

        repeat(2) {
            SkeletonCard(lines = 3)
        }
    }
}

/**
 * Resumen de tres métricas al principio de la pantalla.
 */
@Composable
private fun SummaryCard(
    testsWithData: Int,
    totalResults: Int,
    passRatePercent: Int
) {
    val dividerColor = MaterialTheme.colorScheme.outlineVariant

    ModernCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SummaryMetric(
                value = testsWithData.toString(),
                label = "pruebas",
                modifier = Modifier.weight(1f)
            )
            MetricDivider(color = dividerColor)
            SummaryMetric(
                value = totalResults.toString(),
                label = "resultados",
                modifier = Modifier.weight(1f)
            )
            MetricDivider(color = dividerColor)
            SummaryMetric(
                value = "$passRatePercent%",
                label = "aprobado",
                modifier = Modifier.weight(1f),
                highlight = true
            )
        }
    }
}

@Composable
private fun SummaryMetric(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.tabular(),
            fontWeight = FontWeight.Bold,
            color = if (highlight) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MetricDivider(color: Color) {
    Box(
        modifier = Modifier
            .height(SummaryDividerHeight)
            .width(Sizes.hairline)
            .background(color)
    )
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
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            text = "Filtrar por prueba",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            item {
                FilterChip(
                    selected = selectedTestId == null,
                    onClick = onClearFilter,
                    label = { Text("Todas") },
                    leadingIcon = if (selectedTestId == null) {
                        {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(Sizes.iconSmall)
                            )
                        }
                    } else {
                        null
                    },
                    colors = statsFilterChipColors()
                )
            }

            items(allProgress, key = { it.testId }) { progress ->
                FilterChip(
                    selected = selectedTestId == progress.testId,
                    onClick = { onSelectTest(progress.testId) },
                    label = { Text(progress.testName) },
                    leadingIcon = if (selectedTestId == progress.testId) {
                        {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(Sizes.iconSmall)
                            )
                        }
                    } else {
                        null
                    },
                    colors = statsFilterChipColors()
                )
            }
        }
    }
}

/**
 * Tarjeta de progreso de una prueba: cifra principal, delta, sparkline y
 * objetivo. La gráfica completa vive en [EvolutionCard] y en el diálogo.
 */
@Composable
private fun ProgressCard(
    progress: TestProgress,
    results: List<TestResult>,
    filteredResults: List<TestResult>,
    goal: TestGoal?,
    canEditGoal: Boolean,
    onEditGoal: () -> Unit,
    onShowFullScreen: () -> Unit
) {
    val unit = progress.measurementUnit
    val latest = results.lastOrNull()
    val previous = results.getOrNull(results.lastIndex - 1)
    val delta = if (previous != null) {
        deltaBetween(previous.value, latest?.value ?: previous.value, unit)
    } else {
        null
    }
    val passed = results.count { it.passed }
    val failed = results.size - passed

    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Text(
                        text = progress.testName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = attemptsLabel(progress.totalAttempts),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TrendChip(progress.trend)
                    IconButton(onClick = onShowFullScreen) {
                        Icon(
                            imageVector = Icons.Default.Fullscreen,
                            contentDescription = "Ver evolución de ${progress.testName}",
                            modifier = Modifier.size(Sizes.iconMedium),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        text = "Último resultado",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = latest?.let { formatStatValue(it.value, unit) } ?: "—",
                        style = MaterialTheme.typography.headlineMedium.tabular(),
                        fontWeight = FontWeight.Bold
                    )
                }

                if (delta != null) {
                    DeltaBadge(delta = delta, unit = unit)
                } else {
                    Text(
                        text = "Primer registro",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (filteredResults.isNotEmpty()) {
                Sparkline(
                    values = filteredResults.map { it.value },
                    height = CardSparklineHeight
                )
            } else {
                Text(
                    text = "Sin resultados en este periodo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            progress.passingThreshold?.let { threshold ->
                GoalProgress(
                    current = progress.currentValue,
                    threshold = threshold,
                    unit = unit
                )
            }

            PersonalGoalRow(
                progress = progress,
                goal = goal,
                canEditGoal = canEditGoal,
                onEditGoal = onEditGoal
            )

            if (results.isNotEmpty()) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Mejor ${formatStatValue(progress.bestValue, unit)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$passed aptos · $failed no aptos",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Objetivo personal de la prueba. Se mantiene como una fila discreta para no
 * competir con la cifra principal ni con la barra del mínimo de aprobado.
 */
@Composable
private fun PersonalGoalRow(
    progress: TestProgress,
    goal: TestGoal?,
    canEditGoal: Boolean,
    onEditGoal: () -> Unit
) {
    if (goal != null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Flag,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconSmall),
                tint = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = "Objetivo personal · ${formatStatValue(goal.targetValue, progress.measurementUnit)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
            if (canEditGoal) {
                IconButton(
                    onClick = onEditGoal,
                    modifier = Modifier.size(Sizes.touchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Editar objetivo de ${progress.testName}",
                        modifier = Modifier.size(Sizes.iconMedium),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else if (canEditGoal) {
        TextButton(onClick = onEditGoal) {
            Icon(
                imageVector = Icons.Outlined.Flag,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconSmall)
            )
            Spacer(modifier = Modifier.width(Spacing.sm))
            Text("Añadir objetivo")
        }
    }
}

/**
 * Chip de tendencia con icono + texto y color semántico.
 */
@Composable
private fun TrendChip(trend: ProgressTrend) {
    val (container, content, icon, label) = when (trend) {
        ProgressTrend.IMPROVING -> TrendChipStyle(
            container = MaterialTheme.colorScheme.tertiaryContainer,
            content = MaterialTheme.colorScheme.onTertiaryContainer,
            icon = Icons.AutoMirrored.Filled.TrendingUp,
            label = "Mejorando"
        )
        ProgressTrend.DECLINING -> TrendChipStyle(
            container = MaterialTheme.colorScheme.errorContainer,
            content = MaterialTheme.colorScheme.onErrorContainer,
            icon = Icons.AutoMirrored.Filled.TrendingDown,
            label = "Bajando"
        )
        ProgressTrend.STABLE -> TrendChipStyle(
            container = MaterialTheme.colorScheme.surfaceContainerHighest,
            content = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.AutoMirrored.Filled.TrendingFlat,
            label = "Estable"
        )
        ProgressTrend.INSUFFICIENT_DATA -> TrendChipStyle(
            container = MaterialTheme.colorScheme.surfaceVariant,
            content = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.Default.Info,
            label = "Pocos datos"
        )
    }

    Surface(shape = ChipShape, color = container) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconSmall),
                tint = content
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = content
            )
        }
    }
}

private data class TrendChipStyle(
    val container: Color,
    val content: Color,
    val icon: ImageVector,
    val label: String
)

/**
 * Delta respecto al resultado anterior, con flecha y color según la unidad.
 */
@Composable
private fun DeltaBadge(delta: ResultDelta, unit: TestUnit) {
    val color = when {
        delta.isFlat -> MaterialTheme.colorScheme.onSurfaceVariant
        delta.isImprovement -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }
    val icon = when {
        delta.isFlat -> Icons.AutoMirrored.Filled.TrendingFlat
        delta.raw > 0 -> Icons.AutoMirrored.Filled.TrendingUp
        else -> Icons.AutoMirrored.Filled.TrendingDown
    }

    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconSmall),
                tint = color
            )
            Text(
                text = formatStatDelta(delta, unit),
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = color
            )
        }
        Text(
            text = "vs. anterior",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Barra de progreso hacia el objetivo de la prueba.
 */
@Composable
private fun GoalProgress(
    current: Double,
    threshold: Double,
    unit: TestUnit
) {
    val progress = goalProgress(current, threshold, unit)
    val achieved = progress >= 1f
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val fillColor = if (achieved) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primary
    }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Aprobado: ${formatStatValue(threshold, unit)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${(progress * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = if (achieved) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontWeight = FontWeight.Medium
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(GoalBarHeight)
        ) {
            drawRoundRect(
                color = trackColor,
                cornerRadius = CornerRadius(size.height / 2f)
            )
            if (progress > 0f) {
                drawRoundRect(
                    color = fillColor,
                    size = Size(size.width * progress, size.height),
                    cornerRadius = CornerRadius(size.height / 2f)
                )
            }
        }
    }
}

/**
 * Gráfica principal del periodo para la prueba filtrada.
 */
@Composable
private fun EvolutionCard(
    progress: TestProgress,
    results: List<TestResult>,
    goal: TestGoal?
) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Evolución",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (results.size == 1) "1 registro" else "${results.size} registros",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ProgressChart(
                points = results.map {
                    ProgressChartPoint(value = it.value, date = it.recordedDate)
                },
                unit = progress.measurementUnit,
                threshold = progress.passingThreshold,
                goal = goal?.targetValue,
                height = EvolutionChartHeight
            )
        }
    }
}

/**
 * Histórico compacto: una sola tarjeta con filas separadas por divisores.
 */
@Composable
private fun HistoryCard(
    results: List<TestResult>,
    totalCount: Int,
    progressByTestId: Map<String, TestProgress>,
    resultsByTestId: Map<String, List<TestResult>>,
    showTestName: Boolean
) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Historial",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$totalCount en total",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            results.forEachIndexed { index, result ->
                if (index > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                }
                val testProgress = progressByTestId[result.physicalTestId]
                val unit = testProgress?.measurementUnit
                val previousValue = previousValueFor(
                    result = result,
                    results = resultsByTestId[result.physicalTestId].orEmpty()
                )
                val delta = if (previousValue != null && unit != null) {
                    deltaBetween(previousValue, result.value, unit)
                } else {
                    null
                }

                HistoryRow(
                    result = result,
                    testName = testProgress?.testName.orEmpty(),
                    unit = unit,
                    delta = delta,
                    showTestName = showTestName
                )
            }
        }
    }
}

@Composable
private fun HistoryRow(
    result: TestResult,
    testName: String,
    unit: TestUnit?,
    delta: ResultDelta?,
    showTestName: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Text(
                text = formatStatDate(result.recordedDate),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            if (showTestName && testName.isNotBlank()) {
                Text(
                    text = testName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Text(
                    text = formatStatValue(result.value, unit),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    fontWeight = FontWeight.Bold
                )
                if (delta != null && unit != null) {
                    Text(
                        text = formatStatDelta(delta, unit),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = deltaColor(delta)
                    )
                }
            }
            StatusChip(passed = result.passed)
        }
    }
}

@Composable
private fun deltaColor(delta: ResultDelta): Color = when {
    delta.isFlat -> MaterialTheme.colorScheme.onSurfaceVariant
    delta.isImprovement -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.error
}

@Composable
private fun StatusChip(passed: Boolean) {
    Surface(
        shape = ChipShape,
        color = if (passed) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.errorContainer
        }
    ) {
        Text(
            text = if (passed) "Apto" else "No apto",
            style = MaterialTheme.typography.labelSmall,
            color = if (passed) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.onErrorContainer
            },
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)
        )
    }
}

private fun previousValueFor(result: TestResult, results: List<TestResult>): Double? {
    val index = results.indexOfFirst { it.id == result.id }
    return if (index > 0) results[index - 1].value else null
}

private fun attemptsLabel(attempts: Int): String = when (attempts) {
    0 -> "Sin registros"
    1 -> "1 registro"
    else -> "$attempts registros"
}

/**
 * State shown when user has no opposition configured
 */
@Composable
private fun NoOppositionContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Icon(
            imageVector = Icons.Default.BarChart,
            contentDescription = null,
            modifier = Modifier.size(StateIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        )
        Text(
            text = "Sin oposición configurada",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Las estadísticas se calculan sobre las pruebas de tu oposición. Selecciónala en tu perfil para ver tu progreso.",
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
            .padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.BarChart,
            contentDescription = null,
            modifier = Modifier.size(StateIconSize),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        )

        Spacer(modifier = Modifier.height(Spacing.lg))

        Text(
            text = "Aún no hay estadísticas",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(Spacing.sm))

        Text(
            text = "Tus estadísticas se construyen con los resultados de las simulaciones de pruebas físicas. Crea una simulación y registra tu primera marca para empezar.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(Spacing.xxl))

        Button(
            onClick = { onNavigateToCreateTraining?.invoke() },
            enabled = onNavigateToCreateTraining != null,
            shape = ButtonShape
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconMedium)
            )
            Spacer(modifier = Modifier.width(Spacing.sm))
            Text("Crear entrenamiento")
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
            .padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Error,
            contentDescription = null,
            modifier = Modifier.size(ErrorIconSize),
            tint = MaterialTheme.colorScheme.error
        )

        Spacer(modifier = Modifier.height(Spacing.lg))

        Text(
            text = "No hemos podido cargar tus estadísticas",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(Spacing.sm))

        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(Spacing.xxl))

        Button(
            onClick = onRetry,
            shape = ButtonShape
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconMedium)
            )
            Spacer(modifier = Modifier.width(Spacing.sm))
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
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            modifier = Modifier.padding(Spacing.xxxl)
        ) {
            Icon(
                imageVector = Icons.Default.Groups,
                contentDescription = null,
                modifier = Modifier.size(StateIconSize),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            )
            Text(
                text = "Estadísticas del entrenador",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
                textAlign = TextAlign.Center
            )
            Text(
                text = "Próximamente: comparativa de clientes y gráficas por grupo.",
                style = MaterialTheme.typography.bodyMedium,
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

    val trendColor = when (progress.trend) {
        ProgressTrend.IMPROVING -> MaterialTheme.colorScheme.tertiary
        ProgressTrend.DECLINING -> MaterialTheme.colorScheme.error
        ProgressTrend.STABLE -> MaterialTheme.colorScheme.onSurfaceVariant
        ProgressTrend.INSUFFICIENT_DATA -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val trendIcon = when (progress.trend) {
        ProgressTrend.IMPROVING -> Icons.AutoMirrored.Filled.TrendingUp
        ProgressTrend.DECLINING -> Icons.AutoMirrored.Filled.TrendingDown
        ProgressTrend.STABLE -> Icons.AutoMirrored.Filled.TrendingFlat
        ProgressTrend.INSUFFICIENT_DATA -> Icons.Default.Info
    }
    val trendLabel = when (progress.trend) {
        ProgressTrend.IMPROVING -> "mejoras consecutivas"
        ProgressTrend.DECLINING -> "descensos consecutivos"
        ProgressTrend.STABLE -> "resultados estables"
        ProgressTrend.INSUFFICIENT_DATA -> "datos insuficientes"
    }

    ModernCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showExplanationDialog = true },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = trendIcon,
                    contentDescription = null,
                    tint = trendColor,
                    modifier = Modifier.size(Sizes.iconLarge)
                )

                Text(
                    text = when {
                        progress.trend == ProgressTrend.INSUFFICIENT_DATA -> "Datos insuficientes"
                        consecutiveCount == 0 -> trendLabel.replaceFirstChar { it.uppercase() }
                        else -> "$consecutiveCount $trendLabel"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "Cómo se calcula la tendencia",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(Sizes.iconMedium)
            )
        }
    }

    if (showExplanationDialog) {
        TrendExplanationDialog(onDismiss = { showExplanationDialog = false })
    }
}

/**
 * Dialog explaining trend calculation requirements
 */
@Composable
private fun TrendExplanationDialog(onDismiss: () -> Unit) {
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
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(
                    text = "Las tendencias muestran cuántas pruebas consecutivas has mejorado, empeorado o mantenido estable.",
                    style = MaterialTheme.typography.bodyMedium
                )

                HorizontalDivider()

                Text(
                    text = "Requisitos mínimos",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = "• Hacen falta al menos 3 resultados registrados",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "• Se usa una regresión lineal para detectar la dirección del progreso",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "• Los cambios menores al 2 % se consideran estables",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "• En las pruebas de tiempo, bajar es mejorar; en el resto, subir",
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

    val sortedResults = historicalResults.sortedBy { it.recordedDate }
    val lowerIsBetter = measurementUnit.lowerIsBetter()

    var count = 0
    for (i in sortedResults.size - 1 downTo 1) {
        val current = sortedResults[i].value
        val previous = sortedResults[i - 1].value

        val isImproving = if (lowerIsBetter) {
            current < previous * 0.95
        } else {
            current > previous * 1.05
        }
        val isDeclining = if (lowerIsBetter) {
            current > previous * 1.05
        } else {
            current < previous * 0.95
        }

        val matchesTrend = when (currentTrend) {
            ProgressTrend.IMPROVING -> isImproving
            ProgressTrend.DECLINING -> isDeclining
            ProgressTrend.STABLE -> !isImproving && !isDeclining
            ProgressTrend.INSUFFICIENT_DATA -> false
        }

        if (matchesTrend) {
            count++
        } else {
            break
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
    results: List<TestResult>,
    goal: TestGoal?,
    onDismiss: () -> Unit
) {
    val unit = progress.measurementUnit
    val passed = results.count { it.passed }
    val latest = results.lastOrNull()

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
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg)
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
                            text = attemptsLabel(results.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar"
                        )
                    }
                }

                ModernCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SummaryMetric(
                            value = latest?.let { formatStatValue(it.value, unit) } ?: "—",
                            label = "último",
                            modifier = Modifier.weight(1f)
                        )
                        MetricDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SummaryMetric(
                            value = formatStatValue(progress.bestValue, unit),
                            label = "mejor",
                            modifier = Modifier.weight(1f)
                        )
                        MetricDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SummaryMetric(
                            value = "$passed/${results.size}",
                            label = "aptos",
                            modifier = Modifier.weight(1f),
                            highlight = true
                        )
                    }
                }

                ProgressChart(
                    points = results.map {
                        ProgressChartPoint(value = it.value, date = it.recordedDate)
                    },
                    unit = unit,
                    threshold = progress.passingThreshold,
                    goal = goal?.targetValue,
                    height = FullScreenChartHeight
                )

                if (results.isNotEmpty()) {
                    Text(
                        text = "Últimos resultados",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    ModernCard {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            results.asReversed().take(RESULTS_PREVIEW_LIMIT)
                                .forEachIndexed { index, result ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = Spacing.xs),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = formatStatDate(result.recordedDate),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = formatStatValue(result.value, unit),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            StatusChip(passed = result.passed)
                                        }
                                    }
                                }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.lg))
            }
        }
    }
}

/**
 * Filter test results by chart time range
 */
private fun filterByChartTime(
    results: List<TestResult>,
    filter: StatsChartFilter,
    state: StatsState
): List<TestResult> {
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
