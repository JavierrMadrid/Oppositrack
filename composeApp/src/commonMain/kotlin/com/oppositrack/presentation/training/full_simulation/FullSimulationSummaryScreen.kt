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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.FullSimulationSummary
import com.oppositrack.domain.model.FullSimulationTestSummary
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.ChipShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

/**
 * F-04 · Resumen global de un simulacro completo.
 *
 * Cabecera con estado global, contadores de aptos/suspensos/pendientes y una
 * fila por prueba. No calcula nota ni baremo: solo cuenta resultados.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullSimulationSummaryScreen(
    viewModel: FullSimulationSummaryViewModel,
    onNavigateBack: (() -> Unit)? = null,
    onNavigateToTrainingDetail: ((trainingId: String) -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Al volver del detalle de una prueba, refresca marcas y aptos.
    LaunchedEffect(Unit) {
        viewModel.onEvent(FullSimulationSummaryEvent.Refresh)
    }

    Scaffold(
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
                        onClick = { viewModel.onEvent(FullSimulationSummaryEvent.Refresh) },
                        enabled = !state.isLoading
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
                        message = state.error!!,
                        onRetry = { viewModel.onEvent(FullSimulationSummaryEvent.Refresh) },
                        onNavigateBack = onNavigateBack
                    )
                }

                summary == null -> {
                    EmptySummaryContent(onNavigateBack)
                }

                else -> {
                    SummaryContent(
                        summary = summary,
                        error = state.error,
                        trainingIdByTestId = state.trainingIdByTestId,
                        unitByTestId = state.unitByTestId,
                        onNavigateToTrainingDetail = onNavigateToTrainingDetail,
                        onRetry = { viewModel.onEvent(FullSimulationSummaryEvent.Refresh) }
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
private fun SummaryContent(
    summary: FullSimulationSummary,
    error: String?,
    trainingIdByTestId: Map<String, String>,
    unitByTestId: Map<String, TestUnit>,
    onNavigateToTrainingDetail: ((String) -> Unit)?,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        if (error != null) {
            RefreshErrorBanner(message = error, onRetry = onRetry)
        }

        SummaryHeaderCard(summary)
        MetricsCard(summary)

        ModernCard {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(
                    text = "Pruebas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                HorizontalDivider()

                if (summary.tests.isEmpty()) {
                    Text(
                        text = "Este simulacro no tiene pruebas registradas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    summary.tests.forEachIndexed { index, test ->
                        TestSummaryRow(
                            test = test,
                            trainingId = test.testId?.let { trainingIdByTestId[it] },
                            unit = test.testId?.let { unitByTestId[it] },
                            onOpenTraining = onNavigateToTrainingDetail
                        )
                        if (index < summary.tests.lastIndex) {
                            HorizontalDivider()
                        }
                    }
                }
            }
        }

        NoScaleNote()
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
private fun TestSummaryRow(
    test: FullSimulationTestSummary,
    trainingId: String?,
    unit: TestUnit?,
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
                text = simulationMarkText(test, unit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        TestStatusChip(hasResult = test.hasResult, passed = test.passed)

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
private fun NoScaleNote() {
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
            text = "Sin baremo oficial. Este resumen cuenta pruebas aptas, suspensas y " +
                "pendientes; no calcula una nota global.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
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
