package com.oppositrack.presentation.result

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingFlat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.TestResultInput
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.stats.ResultDelta
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.ChipShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import kotlin.math.roundToInt

/** Medidas propias de la pantalla que no encajan en la escala común. */
private object RecordResultDefaults {
    /** Espacio extra al final para que el FAB no tape las notas. */
    val fabClearance: Dp = Sizes.buttonMinHeight + Spacing.xxxl

    /** Altura de la barra de avance hacia el objetivo. */
    val progressHeight: Dp = Spacing.sm
}

/**
 * Screen to record a physical test result
 *
 * La parte superior es una tarjeta protagonista con la marca actual, el estado
 * Apto/No apto, el contexto de la prueba (mejor marca, anterior y objetivo) y
 * el delta en vivo. Debajo quedan los campos de entrada y el guardado de
 * siempre.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordResultScreen(
    state: RecordResultState,
    onEvent: (RecordResultEvent) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Handle success navigation
    LaunchedEffect(state.success) {
        if (state.success) {
            onNavigateBack()
        }
    }

    // Show error snackbar
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.error) {
        state.error?.let { error ->
            snackbarHostState.showSnackbar(
                message = error,
                duration = SnackbarDuration.Short
            )
            onEvent(RecordResultEvent.ClearError)
        }
    }

    // Vibración corta al guardar un récord. Se dispara antes del evento para no
    // retrasar el guardado ni la navegación posterior.
    val haptics = LocalHapticFeedback.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Registrar Resultado") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!state.isLoading) {
                FloatingActionButton(
                    onClick = {
                        if (state.wouldBeRecord) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        onEvent(RecordResultEvent.SaveResult)
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    shape = ButtonShape
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Guardar resultado"
                    )
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                else -> {
                    RecordResultContent(
                        state = state,
                        onEvent = onEvent
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordResultContent(
    state: RecordResultState,
    onEvent: (RecordResultEvent) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
            .padding(top = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        RecordHeroCard(state = state)

        // Result input section
        ModernCard {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                Text(
                    text = "Tu marca",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                when (state.testUnit) {
                    TestUnit.TIME -> TimeInputFields(
                        timeResult = state.resultInput as? TestResultInput.TimeResult
                            ?: TestResultInput.TimeResult(),
                        onTimeChanged = { h, m, s, ms ->
                            onEvent(
                                RecordResultEvent.UpdateTimeResult(h, m, s, ms)
                            )
                        }
                    )
                    TestUnit.REPETITIONS -> RepetitionInputField(
                        repResult = state.resultInput as? TestResultInput.RepetitionResult
                            ?: TestResultInput.RepetitionResult(0),
                        onRepChanged = { count ->
                            onEvent(RecordResultEvent.UpdateRepetitionResult(count))
                        }
                    )
                    TestUnit.DISTANCE -> DistanceInputField(
                        distResult = state.resultInput as? TestResultInput.DistanceResult
                            ?: TestResultInput.DistanceResult(0.0),
                        onDistChanged = { meters ->
                            onEvent(RecordResultEvent.UpdateDistanceResult(meters))
                        }
                    )
                    TestUnit.POINTS -> PointsInputField(
                        pointsResult = state.resultInput as? TestResultInput.PointsResult
                            ?: TestResultInput.PointsResult(0.0),
                        onPointsChanged = { points ->
                            onEvent(RecordResultEvent.UpdatePointsResult(points))
                        }
                    )
                    TestUnit.CENTIMETERS -> CentimetersInputField(
                        cmResult = state.resultInput as? TestResultInput.CentimetersResult
                            ?: TestResultInput.CentimetersResult(0.0),
                        onCmChanged = { cm ->
                            onEvent(RecordResultEvent.UpdateCentimetersResult(cm))
                        }
                    )
                }
            }
        }

        // Pass/Fail switch
        ModernCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.touchTarget),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "¿Aprobado?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Indica si superaste la marca mínima",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.passed,
                    onCheckedChange = { passed ->
                        onEvent(RecordResultEvent.UpdatePassed(passed))
                    }
                )
            }
        }

        // Notes input
        ModernCard {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = "Notas (opcional)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = { notes ->
                        onEvent(RecordResultEvent.UpdateNotes(notes))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Añade observaciones sobre el resultado...") },
                    minLines = 3,
                    maxLines = 5
                )
            }
        }

        // Spacer for FAB
        Spacer(modifier = Modifier.height(RecordResultDefaults.fabClearance))
    }
}

/**
 * Tarjeta protagonista: la marca que se está escribiendo, su estado y el
 * contexto histórico de la prueba.
 */
@Composable
private fun RecordHeroCard(state: RecordResultState) {
    ModernCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = "PRUEBA FÍSICA",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = state.testName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ResultStatusChip(
                    passed = state.passed,
                    hasResult = state.hasResult
                )
                AnimatedVisibility(
                    visible = state.wouldBeRecord,
                    enter = fadeIn() + scaleIn(initialScale = 0.8f),
                    exit = fadeOut() + scaleOut(targetScale = 0.8f)
                ) {
                    RecordChip()
                }
            }

            Text(
                text = formatResultValue(
                    value = state.currentValue.takeIf { state.hasResult },
                    unit = state.testUnit
                ),
                modifier = if (state.hasResult) {
                    Modifier
                } else {
                    Modifier.clearAndSetSemantics {
                        contentDescription = "Aún no has escrito una marca"
                    }
                },
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Bold,
                color = if (state.hasResult) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    // V-06 · el placeholder también es texto: con alpha 0.45
                    // se quedaba en ~2.7:1 (claro) / ~3.8:1 (oscuro).
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            BaselineSection(state = state)
            DeltaSection(state = state)

            state.personalGoal?.let { goal ->
                GoalProgressSection(
                    goal = goal,
                    progress = state.goalProgress ?: 0f,
                    hasResult = state.hasResult,
                    unit = state.testUnit
                )
            }
        }
    }
}

@Composable
private fun ResultStatusChip(passed: Boolean, hasResult: Boolean) {
    val container = when {
        !hasResult -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)
        passed -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val content = when {
        !hasResult -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
        passed -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onErrorContainer
    }

    Surface(shape = ChipShape, color = container) {
        Text(
            text = when {
                !hasResult -> "Pendiente"
                passed -> "Apto"
                else -> "No apto"
            },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = content,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs)
        )
    }
}

@Composable
private fun RecordChip() {
    Surface(
        shape = ChipShape,
        color = MaterialTheme.colorScheme.tertiaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.EmojiEvents,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconSmall),
                tint = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Text(
                text = "Nuevo récord",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}

/**
 * Fila de contexto: mejor marca, última marca y objetivo. Si no hay ninguna
 * marca todavía se muestra "Primer registro"; si la carga falló, un aviso
 * discreto que no bloquea el formulario.
 */
@Composable
private fun BaselineSection(state: RecordResultState) {
    when {
        state.baselineLoading -> BaselineSkeleton()
        state.baselineUnavailable -> BaselineHint("Sin datos previos")
        else -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (!state.hasBaseline) {
                BaselineHint("Primer registro")
            }

            val hasContext = state.bestValue != null ||
                state.previousValue != null ||
                state.personalGoal != null

            if (hasContext) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    state.bestValue?.let { best ->
                        MetricCell(
                            label = "Mejor",
                            value = formatResultValue(best, state.testUnit),
                            showTrophy = state.wouldBeRecord,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    state.previousValue?.let { previous ->
                        MetricCell(
                            label = "Anterior",
                            value = formatResultValue(previous, state.testUnit),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    state.personalGoal?.let { goal ->
                        MetricCell(
                            label = "Objetivo",
                            value = formatResultValue(goal, state.testUnit),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BaselineHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
    )
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    showTrophy: Boolean = false
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showTrophy) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconSmall),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFeatureSettings = "tnum"
            ),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BaselineSkeleton() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        repeat(3) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                SkeletonBar(width = Spacing.xxxl, height = Spacing.sm)
                SkeletonBar(width = Spacing.xxl + Spacing.lg, height = Spacing.lg)
            }
        }
    }
}

@Composable
private fun SkeletonBar(width: Dp, height: Dp) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f))
    )
}

/**
 * Delta en vivo respecto a la marca anterior. La flecha muestra la dirección
 * del cambio y el color si es bueno para esa prueba.
 */
@Composable
private fun DeltaSection(state: RecordResultState) {
    val delta = state.delta ?: return

    // El delta se anuncia como una frase ("Mejoraste 2 reps...") en lugar de
    // leer la flecha, la cifra y el "vs. tu última marca" por separado.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = describeDelta(delta, state.testUnit)
            },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = deltaIcon(delta),
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconMedium),
            tint = deltaColor(delta)
        )
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = formatDeltaValue(delta, state.testUnit),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.SemiBold,
                color = deltaColor(delta)
            )
            if (!delta.isFlat) {
                Text(
                    text = "vs. tu última marca",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun GoalProgressSection(
    goal: Double,
    progress: Float,
    hasResult: Boolean,
    unit: TestUnit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Camino al objetivo",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
            )
            Text(
                text = if (hasResult) {
                    "${(progress * 100).roundToInt()} %"
                } else {
                    "Objetivo ${formatResultValue(goal, unit)}"
                },
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(RecordResultDefaults.progressHeight)
                .clip(ChipShape),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f)
        )
    }
}

@Composable
private fun deltaColor(delta: ResultDelta): Color = when {
    // V-06 · opaco lo suficiente para cumplir 4.5:1 en claro (0.6 daba 4.08).
    delta.isFlat -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
    delta.isImprovement -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.error
}

private fun deltaIcon(delta: ResultDelta): ImageVector = when {
    delta.isFlat -> Icons.Default.TrendingFlat
    delta.raw > 0 -> Icons.Default.TrendingUp
    else -> Icons.Default.TrendingDown
}

@Composable
private fun TimeInputFields(
    timeResult: TestResultInput.TimeResult,
    onTimeChanged: (Int, Int, Int, Int) -> Unit
) {
    var hoursText by remember { mutableStateOf(timeResult.hours.toString()) }
    var minutesText by remember { mutableStateOf(timeResult.minutes.toString()) }
    var secondsText by remember { mutableStateOf(timeResult.seconds.toString()) }
    var millisecondsText by remember { mutableStateOf(timeResult.milliseconds.toString()) }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            OutlinedTextField(
                value = hoursText,
                onValueChange = { value ->
                    hoursText = value.filter { it.isDigit() }
                    onTimeChanged(
                        hoursText.toIntOrNull() ?: 0,
                        minutesText.toIntOrNull() ?: 0,
                        secondsText.toIntOrNull() ?: 0,
                        millisecondsText.toIntOrNull() ?: 0
                    )
                },
                modifier = Modifier.weight(1f),
                label = { Text("Horas") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )
            OutlinedTextField(
                value = minutesText,
                onValueChange = { value ->
                    minutesText = value.filter { it.isDigit() }
                    onTimeChanged(
                        hoursText.toIntOrNull() ?: 0,
                        minutesText.toIntOrNull() ?: 0,
                        secondsText.toIntOrNull() ?: 0,
                        millisecondsText.toIntOrNull() ?: 0
                    )
                },
                modifier = Modifier.weight(1f),
                label = { Text("Minutos") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            OutlinedTextField(
                value = secondsText,
                onValueChange = { value ->
                    secondsText = value.filter { it.isDigit() }
                    onTimeChanged(
                        hoursText.toIntOrNull() ?: 0,
                        minutesText.toIntOrNull() ?: 0,
                        secondsText.toIntOrNull() ?: 0,
                        millisecondsText.toIntOrNull() ?: 0
                    )
                },
                modifier = Modifier.weight(1f),
                label = { Text("Segundos") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )
            OutlinedTextField(
                value = millisecondsText,
                onValueChange = { value ->
                    millisecondsText = value.filter { it.isDigit() }
                    onTimeChanged(
                        hoursText.toIntOrNull() ?: 0,
                        minutesText.toIntOrNull() ?: 0,
                        secondsText.toIntOrNull() ?: 0,
                        millisecondsText.toIntOrNull() ?: 0
                    )
                },
                modifier = Modifier.weight(1f),
                label = { Text("Milisegundos") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )
        }
    }
}

@Composable
private fun RepetitionInputField(
    repResult: TestResultInput.RepetitionResult,
    onRepChanged: (Int) -> Unit
) {
    var countText by remember { mutableStateOf(repResult.count.toString()) }

    OutlinedTextField(
        value = countText,
        onValueChange = { value ->
            countText = value.filter { it.isDigit() }
            onRepChanged(countText.toIntOrNull() ?: 0)
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Número de repeticiones") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true
    )
}

@Composable
private fun DistanceInputField(
    distResult: TestResultInput.DistanceResult,
    onDistChanged: (Double) -> Unit
) {
    var metersText by remember { mutableStateOf(distResult.meters.toString()) }

    OutlinedTextField(
        value = metersText,
        onValueChange = { value ->
            // Allow digits and one decimal point
            val filtered = value.filter { it.isDigit() || it == '.' }
            if (filtered.count { it == '.' } <= 1) {
                metersText = filtered
                onDistChanged(metersText.toDoubleOrNull() ?: 0.0)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Distancia (metros)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        suffix = { Text("m") }
    )
}

@Composable
private fun PointsInputField(
    pointsResult: TestResultInput.PointsResult,
    onPointsChanged: (Double) -> Unit
) {
    var pointsText by remember { mutableStateOf(pointsResult.points.toString()) }

    OutlinedTextField(
        value = pointsText,
        onValueChange = { value ->
            // Allow digits and one decimal point
            val filtered = value.filter { it.isDigit() || it == '.' }
            if (filtered.count { it == '.' } <= 1) {
                pointsText = filtered
                onPointsChanged(pointsText.toDoubleOrNull() ?: 0.0)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Puntos") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        suffix = { Text("pts") }
    )
}

@Composable
private fun CentimetersInputField(
    cmResult: TestResultInput.CentimetersResult,
    onCmChanged: (Double) -> Unit
) {
    var cmText by remember { mutableStateOf(cmResult.centimeters.toString()) }

    OutlinedTextField(
        value = cmText,
        onValueChange = { value ->
            // Allow digits and one decimal point
            val filtered = value.filter { it.isDigit() || it == '.' }
            if (filtered.count { it == '.' } <= 1) {
                cmText = filtered
                onCmChanged(cmText.toDoubleOrNull() ?: 0.0)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Altura/Distancia (centímetros)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        suffix = { Text("cm") }
    )
}
