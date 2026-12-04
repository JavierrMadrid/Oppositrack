package com.oppositrack.presentation.training.full_simulation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.FullSimulationSummary
import com.oppositrack.domain.model.FullSimulationTestSummary
import com.oppositrack.domain.model.SimulationScore
import com.oppositrack.domain.model.TestScoreBreakdown
import com.oppositrack.domain.model.TestScoreStatus
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.presentation.components.AppDialog
import com.oppositrack.presentation.components.AppDialogAction
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.ChipShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

/**
 * F-04 · Resumen global de un simulacro completo.
 *
 * Cabecera con estado global, contadores de aptos/suspensos/pendientes y una
 * fila por prueba. P-14 añade la tarjeta de nota estimada y enriquece cada
 * prueba con marca, corte, puntos y distancia al corte. Si la nota no se puede
 * cargar, el resumen de F-04 sigue visible.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullSimulationSummaryScreen(
    viewModel: FullSimulationSummaryViewModel,
    onNavigateBack: (() -> Unit)? = null,
    onNavigateToTrainingDetail: ((trainingId: String) -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Al volver del detalle de una prueba, refresca marcas, aptos, nota e informe.
    LaunchedEffect(Unit) {
        viewModel.onEvent(FullSimulationSummaryEvent.Refresh)
    }

    // El mensaje de una acción (informe generado, firmado o entrenamiento
    // programado) se muestra una sola vez: el ViewModel lo limpia al consumirlo.
    LaunchedEffect(state.feedback) {
        state.feedback?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.onEvent(FullSimulationSummaryEvent.ClearFeedback)
        }
    }

    FullSimulationSummaryContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onEvent = viewModel::onEvent,
        onNavigateBack = onNavigateBack,
        onNavigateToTrainingDetail = onNavigateToTrainingDetail
    )
}

/**
 * Contenido sin ViewModel: state + eventos, para poder previsualizarlo y
 * probarlo con estados sintéticos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FullSimulationSummaryContent(
    state: FullSimulationSummaryState,
    snackbarHostState: SnackbarHostState,
    onEvent: (FullSimulationSummaryEvent) -> Unit,
    onNavigateBack: (() -> Unit)? = null,
    onNavigateToTrainingDetail: ((trainingId: String) -> Unit)? = null
) {
    var showSignConfirm by remember { mutableStateOf(false) }

    if (showSignConfirm) {
        SignReportConfirmDialog(
            clientName = state.clientName,
            onConfirm = {
                showSignConfirm = false
                onEvent(FullSimulationSummaryEvent.SignReport)
            },
            onDismiss = { showSignConfirm = false }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Resumen del simulacro") },
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack?.invoke() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onEvent(FullSimulationSummaryEvent.Refresh) },
                        enabled = !state.isLoading && !state.isScoreLoading &&
                            !state.isReportLoading && !state.isBusy
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Actualizar resumen"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            val summary = state.summary
            when {
                state.isLoading && summary == null -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                summary == null && state.error != null -> {
                    SummaryErrorContent(
                        message = state.error,
                        onRetry = { onEvent(FullSimulationSummaryEvent.Refresh) },
                        onNavigateBack = onNavigateBack
                    )
                }

                summary == null -> {
                    EmptySummaryContent(onNavigateBack)
                }

                else -> {
                    SummaryContent(
                        state = state,
                        summary = summary,
                        onNavigateToTrainingDetail = onNavigateToTrainingDetail,
                        onEvent = onEvent,
                        onRequestSign = { showSignConfirm = true }
                    )
                }
            }

            if (state.isLoading && summary != null) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                )
            }
        }
    }
}

@Composable
private fun SignReportConfirmDialog(
    clientName: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val recipient = clientName?.takeIf { it.isNotBlank() }?.let { " a $it" }.orEmpty()
    AppDialog(
        title = "Firmar el informe",
        subtitle = "El informe del simulacro$recipient pasará a estar disponible para tu cliente.",
        icon = Icons.Default.Grade,
        onDismissRequest = onDismiss,
        primaryAction = AppDialogAction(
            label = "Firmar informe",
            onClick = onConfirm
        ),
        secondaryAction = AppDialogAction(
            label = "Cancelar",
            onClick = onDismiss
        )
    ) {
        Text(
            text = "Dejará de ser un borrador: ya no podrás cambiar las prioridades, " +
                "pero sí convertirlas en entrenamientos.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SummaryContent(
    state: FullSimulationSummaryState,
    summary: FullSimulationSummary,
    onNavigateToTrainingDetail: ((String) -> Unit)?,
    onEvent: (FullSimulationSummaryEvent) -> Unit,
    onRequestSign: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        if (state.error != null) {
            RefreshErrorBanner(
                message = state.error,
                onRetry = { onEvent(FullSimulationSummaryEvent.Refresh) }
            )
        }

        SummaryHeaderCard(summary)
        ScoreSection(
            score = state.score,
            isScoreLoading = state.isScoreLoading,
            scoreError = state.scoreError,
            onRetry = { onEvent(FullSimulationSummaryEvent.Refresh) }
        )
        // P-15 · informe post-simulacro. La carga y los errores del informe no
        // afectan al resumen ni a la nota: cada tarjeta los gestiona aparte.
        SimulationReportSection(
            state = state,
            onEvent = onEvent,
            onRequestSign = onRequestSign
        )
        MetricsCard(summary)
        TestsCard(
            summary = summary,
            score = state.score,
            onNavigateToTrainingDetail = onNavigateToTrainingDetail
        )
        ScoreFootNote(state.score)
    }
}

@Composable
private fun RefreshErrorBanner(message: String, onRetry: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Error,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            TextButton(onClick = onRetry) {
                Text("Reintentar")
            }
        }
    }
}

@Composable
private fun SummaryHeaderCard(summary: FullSimulationSummary) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(Sizes.touchTarget),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Checklist,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconMedium),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Text(
                        text = summary.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = simulationDateLabel(summary.scheduledDate),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            GlobalStatusChip(summary)
        }
    }
}

@Composable
private fun GlobalStatusChip(summary: FullSimulationSummary) {
    val container: Color
    val content: Color
    when (simulationGlobalStatus(summary)) {
        SimulationGlobalStatus.PASSED -> {
            container = MaterialTheme.colorScheme.tertiaryContainer
            content = MaterialTheme.colorScheme.onTertiaryContainer
        }
        SimulationGlobalStatus.FAILED -> {
            container = MaterialTheme.colorScheme.errorContainer
            content = MaterialTheme.colorScheme.onErrorContainer
        }
        SimulationGlobalStatus.PARTIAL -> {
            container = MaterialTheme.colorScheme.secondaryContainer
            content = MaterialTheme.colorScheme.onSecondaryContainer
        }
        SimulationGlobalStatus.PENDING -> {
            container = MaterialTheme.colorScheme.surfaceVariant
            content = MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    Surface(color = container, shape = ChipShape) {
        Text(
            text = simulationGlobalLabel(summary),
            modifier = Modifier.padding(
                horizontal = Spacing.md,
                vertical = Spacing.sm
            ),
            style = MaterialTheme.typography.labelLarge,
            color = content,
            fontWeight = FontWeight.SemiBold
        )
    }
}

// =============================================================================
// P-14 · NOTA ESTIMADA
// =============================================================================

@Composable
private fun ScoreSection(
    score: SimulationScore?,
    isScoreLoading: Boolean,
    scoreError: String?,
    onRetry: () -> Unit
) {
    when {
        score != null -> ScoreCard(score = score, isRefreshing = isScoreLoading)
        isScoreLoading -> ScoreLoadingCard()
        scoreError != null -> ScoreErrorCard(message = scoreError, onRetry = onRetry)
        else -> ScoreErrorCard(
            message = "No pudimos calcular la nota estimada. Inténtalo de nuevo.",
            onRetry = onRetry
        )
    }
}

@Composable
private fun ScoreLoadingCard() {
    ModernCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(Sizes.iconMedium),
                strokeWidth = 2.dp
            )
            Text(
                text = "Calculando la nota estimada…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ScoreErrorCard(message: String, onRetry: () -> Unit) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Error,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconMedium),
                    tint = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "No pudimos calcular la nota",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onRetry) {
                Text("Reintentar")
            }
        }
    }
}

@Composable
private fun ScoreCard(score: SimulationScore, isRefreshing: Boolean) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(Sizes.touchTarget),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Grade,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconMedium),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Text(
                        text = "Nota estimada",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    score.callTitle?.let { callTitle ->
                        Text(
                            text = callTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconSmall),
                        strokeWidth = 2.dp
                    )
                }
            }

            HorizontalDivider()

            if (score.hasScoring) {
                ScoringContent(score)
            } else {
                NoScoringContent(score)
            }
        }
    }
}

@Composable
private fun ScoringContent(score: SimulationScore) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        val grade = score.estimatedGrade
        if (grade != null) {
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription =
                        "Nota estimada: ${formatSimulationGrade(grade)} sobre 10"
                },
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Text(
                    text = formatSimulationGrade(grade),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "/ 10",
                    modifier = Modifier.padding(bottom = Spacing.xs),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Text(
                text = "Aún sin nota",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconSmall),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Completa todas las pruebas para la nota",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Text(
            text = simulationPointsLabel(score.totalPoints, score.totalMaxPoints),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )

        Text(
            text = simulationDeltaLabel(score.deltaToCut),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = deltaColor(score.deltaToCut)
        )

        simulationMissingLabel(score.pointsMissing)?.let { missing ->
            Text(
                text = missing,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        score.worstTest?.let { worst ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.TrendingDown,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconSmall),
                    tint = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "La que más te penaliza: ${worst.testName} (" +
                        simulationPointsLabel(worst.points ?: 0.0, worst.maxPoints) + ")",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NoScoringContent(score: SimulationScore) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            text = "Sin baremo de convocatoria",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Esta convocatoria no tiene cortes ni coeficientes publicados. " +
                "Se muestran apto/no apto y la distancia al corte de cada prueba, " +
                "sin calcular puntos.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val aptitude = simulationAptitudeSummary(
            passedCount = score.passedCount,
            failedCount = score.failedCount,
            pendingTests = score.pendingTests
        )
        if (aptitude.isNotEmpty()) {
            Text(
                text = aptitude,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ScoreFootNote(score: SimulationScore?) {
    val text = when {
        score == null ->
            "La nota se calcula con el baremo de la convocatoria cuando está disponible."
        score.hasScoring ->
            "Nota orientativa calculada con el baremo de la convocatoria. " +
                "No sustituye a la nota oficial."
        else ->
            "Sin baremo oficial. Se muestran apto/no apto y la distancia al corte " +
                "de cada prueba."
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconSmall),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun deltaColor(delta: Double): Color = when {
    delta > 0.0 -> MaterialTheme.colorScheme.tertiary
    delta < 0.0 -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

// =============================================================================
// CONTADORES Y PRUEBAS
// =============================================================================

@Composable
private fun MetricsCard(summary: FullSimulationSummary) {
    ModernCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetricCell(
                value = summary.passedCount,
                label = "Aptos",
                valueColor = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.weight(1f)
            )
            MetricDivider()
            MetricCell(
                value = summary.failedCount,
                label = "Suspensos",
                valueColor = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f)
            )
            MetricDivider()
            MetricCell(
                value = summary.pendingCount,
                label = "Pendientes",
                valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricCell(
    value: Int,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MetricDivider() {
    VerticalDivider(
        modifier = Modifier.height(Sizes.touchTarget),
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
private fun TestsCard(
    summary: FullSimulationSummary,
    score: SimulationScore?,
    onNavigateToTrainingDetail: ((String) -> Unit)?
) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(
                text = "Pruebas",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            HorizontalDivider()

            val breakdown = score?.tests.orEmpty()
            when {
                breakdown.isNotEmpty() -> {
                    val worstId = score?.worstTest?.physicalTestId
                    breakdown.forEachIndexed { index, test ->
                        ScoreBreakdownRow(
                            test = test,
                            isWorst = breakdown.size > 1 &&
                                worstId != null &&
                                worstId == test.physicalTestId,
                            onOpenTraining = onNavigateToTrainingDetail
                        )
                        if (index < breakdown.lastIndex) {
                            HorizontalDivider()
                        }
                    }
                }

                summary.tests.isEmpty() -> {
                    Text(
                        text = "Este simulacro no tiene pruebas registradas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    summary.tests.forEachIndexed { index, test ->
                        TestSummaryRow(
                            test = test,
                            onOpenTraining = onNavigateToTrainingDetail
                        )
                        if (index < summary.tests.lastIndex) {
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreBreakdownRow(
    test: TestScoreBreakdown,
    isWorst: Boolean,
    onOpenTraining: ((String) -> Unit)?
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(Sizes.touchTarget)
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                ScoreStatusIcon(status = test.status, passed = test.passed)
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = test.testName,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    ScoreStatusChip(status = test.status, passed = test.passed)
                }

                simulationTestMarkLabel(test)?.let { mark ->
                    Text(
                        text = mark,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                simulationTestResultLabel(test)?.let { result ->
                    Text(
                        text = result,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = resultColor(test)
                    )
                }

                if (isWorst) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.TrendingDown,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconSmall),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "La prueba que más te penaliza",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        val trainingId = test.trainingId
        if (trainingId != null && onOpenTraining != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = { onOpenTraining(trainingId) },
                    modifier = Modifier.semantics {
                        contentDescription = "Abrir ${test.testName}"
                    }
                ) {
                    Text("Abrir")
                }
            }
        }
    }
}

@Composable
private fun resultColor(test: TestScoreBreakdown): Color = when {
    test.status == TestScoreStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
    test.passed -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.error
}

@Composable
private fun ScoreStatusIcon(status: TestScoreStatus, passed: Boolean) {
    val icon: ImageVector
    val tint: Color
    when (status) {
        TestScoreStatus.PENDING -> {
            icon = Icons.Default.Schedule
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        }
        TestScoreStatus.UNSCORED -> {
            icon = Icons.Default.Info
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        }
        TestScoreStatus.SCORED -> {
            icon = if (passed) Icons.Default.Check else Icons.Default.Close
            tint = if (passed) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.onErrorContainer
            }
        }
    }
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(Sizes.iconMedium),
        tint = tint
    )
}

@Composable
private fun ScoreStatusChip(status: TestScoreStatus, passed: Boolean) {
    val container: Color
    val content: Color
    when (status) {
        TestScoreStatus.PENDING -> {
            container = MaterialTheme.colorScheme.surfaceVariant
            content = MaterialTheme.colorScheme.onSurfaceVariant
        }
        TestScoreStatus.UNSCORED -> {
            container = MaterialTheme.colorScheme.secondaryContainer
            content = MaterialTheme.colorScheme.onSecondaryContainer
        }
        TestScoreStatus.SCORED -> {
            container = if (passed) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            }
            content = if (passed) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.onErrorContainer
            }
        }
    }

    Surface(color = container, shape = ChipShape) {
        Text(
            text = simulationScoreStatusLabel(status = status, passed = passed),
            modifier = Modifier.padding(
                horizontal = Spacing.sm,
                vertical = Spacing.xs
            ),
            style = MaterialTheme.typography.labelMedium,
            color = content,
            fontWeight = FontWeight.SemiBold
        )
    }
}

// =============================================================================
// FALLBACK F-04 · FILAS SIN NOTA
// =============================================================================

@Composable
private fun TestSummaryRow(
    test: FullSimulationTestSummary,
    onOpenTraining: ((String) -> Unit)?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(Sizes.touchTarget)
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            TestStatusIcon(hasResult = test.hasResult, passed = test.passed)
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Text(
                text = test.testName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = simulationMarkText(test, test.measurementUnit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        TestStatusChip(hasResult = test.hasResult, passed = test.passed)

        val trainingId = test.trainingId
        if (trainingId != null && onOpenTraining != null) {
            TextButton(
                onClick = { onOpenTraining(trainingId) },
                modifier = Modifier.semantics {
                    contentDescription = "Abrir ${test.testName}"
                }
            ) {
                Text("Abrir")
            }
        }
    }
}

private fun simulationMarkText(test: FullSimulationTestSummary, unit: TestUnit?): String {
    if (!test.hasResult) return "Sin marca todavía"
    val value = test.resultValue ?: return "Marca registrada"
    return formatSimulationMark(value, unit)
}

@Composable
private fun TestStatusIcon(hasResult: Boolean, passed: Boolean?) {
    val icon: ImageVector
    val tint: Color
    when {
        !hasResult -> {
            icon = Icons.Default.Schedule
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        }
        passed == true -> {
            icon = Icons.Default.Check
            tint = MaterialTheme.colorScheme.onTertiaryContainer
        }
        else -> {
            icon = Icons.Default.Close
            tint = MaterialTheme.colorScheme.onErrorContainer
        }
    }
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(Sizes.iconMedium),
        tint = tint
    )
}

@Composable
private fun TestStatusChip(hasResult: Boolean, passed: Boolean?) {
    val container: Color
    val content: Color
    when {
        !hasResult -> {
            container = MaterialTheme.colorScheme.surfaceVariant
            content = MaterialTheme.colorScheme.onSurfaceVariant
        }
        passed == true -> {
            container = MaterialTheme.colorScheme.tertiaryContainer
            content = MaterialTheme.colorScheme.onTertiaryContainer
        }
        else -> {
            container = MaterialTheme.colorScheme.errorContainer
            content = MaterialTheme.colorScheme.onErrorContainer
        }
    }

    Surface(color = container, shape = ChipShape) {
        Text(
            text = simulationTestStatusLabel(hasResult = hasResult, passed = passed),
            modifier = Modifier.padding(
                horizontal = Spacing.sm,
                vertical = Spacing.xs
            ),
            style = MaterialTheme.typography.labelMedium,
            color = content,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun EmptySummaryContent(onNavigateBack: (() -> Unit)?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.SearchOff,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconExtraLarge),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(Spacing.lg))
        Text(
            text = "No encontramos este simulacro",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(Spacing.sm))
        Text(
            text = "Puede que se haya eliminado o que ya no tengas acceso a sus pruebas.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(Spacing.xl))
        Button(onClick = { onNavigateBack?.invoke() }, shape = ButtonShape) {
            Text("Volver")
        }
    }
}

@Composable
private fun SummaryErrorContent(
    message: String,
    onRetry: () -> Unit,
    onNavigateBack: (() -> Unit)?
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
            modifier = Modifier.size(Sizes.iconExtraLarge),
            tint = MaterialTheme.colorScheme.error
        )
        Spacer(Modifier.height(Spacing.lg))
        Text(
            text = "No pudimos cargar el resumen",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(Spacing.sm))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(Spacing.xl))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            TextButton(
                onClick = { onNavigateBack?.invoke() }
            ) {
                Text("Volver")
            }
            Button(onClick = onRetry, shape = ButtonShape) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconSmall)
                )
                Spacer(Modifier.width(Spacing.sm))
                Text("Reintentar")
            }
        }
    }
}
