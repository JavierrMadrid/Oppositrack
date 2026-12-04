package com.oppositrack.presentation.calls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.OppositionCall
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.ScoreGender
import com.oppositrack.domain.usecase.call.SaveCallScoringUseCase
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.ChipShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.training.full_simulation.testUnitLabel
import com.oppositrack.presentation.util.PlatformBackHandler
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Ancho máximo de lectura en tablet. */
private val CallDetailMaxWidth = 900.dp

private val GENDER_OPTIONS = listOf(
    ScoreGender.ALL,
    ScoreGender.FEMALE,
    ScoreGender.MALE
)

/**
 * Detalle de una convocatoria (P-13).
 *
 * Cualquier usuario de la oposición consulta fechas y baremo. El entrenador
 * creador puede abrir el editor y reemplazar el baremo completo; el resto lo
 * ve en solo lectura.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OppositionCallDetailScreen(
    callId: String,
    onNavigateBack: () -> Unit,
    viewModel: OppositionCallDetailViewModel = koinViewModel { parametersOf(callId) }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedback) {
        state.feedback?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.onEvent(OppositionCallDetailEvent.ClearMessages)
        }
    }

    LaunchedEffect(state.actionError) {
        state.actionError?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.onEvent(OppositionCallDetailEvent.ClearMessages)
        }
    }

    LaunchedEffect(state.checklistActionError) {
        state.checklistActionError?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.onEvent(OppositionCallDetailEvent.ClearMessages)
        }
    }

    // El recordatorio diario del checklist es best-effort: se pide una vez al
    // abrir y cualquier fallo se ignora sin bloquear la pantalla.
    LaunchedEffect(Unit) {
        viewModel.onEvent(OppositionCallDetailEvent.RequestChecklistReminder)
    }

    // Con un editor abierto, el gesto de volver cierra el editor en vez de
    // abandonar la convocatoria. Los diálogos gestionan su propio back.
    PlatformBackHandler(enabled = state.editingScoring && state.form == null) {
        viewModel.onEvent(OppositionCallDetailEvent.CloseScoringEditor)
    }

    PlatformBackHandler(enabled = state.editingChecklist && state.checklistForm == null) {
        viewModel.onEvent(OppositionCallDetailEvent.CloseChecklistEditor)
    }

    OppositionCallDetailContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onEvent = viewModel::onEvent
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OppositionCallDetailContent(
    state: OppositionCallDetailState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onEvent: (OppositionCallDetailEvent) -> Unit
) {
    var showEmptySaveConfirm by remember { mutableStateOf(false) }
    var showEmptyChecklistConfirm by remember { mutableStateOf(false) }
    val showsBottomBar = (state.editingScoring && state.hasTests) || state.editingChecklist

    if (state.form != null) {
        ScoreBandDialog(form = state.form, tests = state.tests, onEvent = onEvent)
    }

    if (state.checklistForm != null) {
        ChecklistItemDialog(
            form = state.checklistForm,
            callDate = state.call?.callDate,
            onEvent = onEvent
        )
    }

    if (showEmptyChecklistConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyChecklistConfirm = false },
            title = { Text("Guardar sin items") },
            text = {
                Text(
                    "El checklist se quedará vacío y tus clientes no verán ningún " +
                        "documento ni plazo. ¿Quieres guardarlo así?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEmptyChecklistConfirm = false
                        onEvent(OppositionCallDetailEvent.SaveChecklist)
                    },
                    shape = ButtonShape
                ) {
                    Text("Guardar sin items")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyChecklistConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showEmptySaveConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptySaveConfirm = false },
            title = { Text("Guardar sin bandas") },
            text = {
                Text(
                    "El baremo se quedará vacío y dejarás la convocatoria sin cortes. " +
                        "¿Quieres guardarlo así?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEmptySaveConfirm = false
                        onEvent(OppositionCallDetailEvent.SaveScoring)
                    },
                    shape = ButtonShape
                ) {
                    Text("Guardar sin bandas")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptySaveConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            state.editingScoring -> "Baremo"
                            state.editingChecklist -> "Checklist"
                            else -> "Convocatoria"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            when {
                                state.editingScoring ->
                                    onEvent(OppositionCallDetailEvent.CloseScoringEditor)
                                state.editingChecklist ->
                                    onEvent(OppositionCallDetailEvent.CloseChecklistEditor)
                                else -> onNavigateBack()
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        },
        bottomBar = {
            when {
                state.editingScoring && state.hasTests -> {
                    ScoringEditorBottomBar(
                        state = state,
                        onSave = {
                            if (state.draftScores.isEmpty()) {
                                showEmptySaveConfirm = true
                            } else {
                                onEvent(OppositionCallDetailEvent.SaveScoring)
                            }
                        }
                    )
                }
                state.editingChecklist -> {
                    ChecklistEditorBottomBar(
                        state = state,
                        onSave = {
                            if (state.checklistDraft.isEmpty()) {
                                showEmptyChecklistConfirm = true
                            } else {
                                onEvent(OppositionCallDetailEvent.SaveChecklist)
                            }
                        }
                    )
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .then(
                    if (showsBottomBar) {
                        Modifier
                    } else {
                        Modifier.navigationBarsPadding()
                    }
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                state.error != null -> {
                    CallDetailError(
                        message = state.error,
                        onRetry = { onEvent(OppositionCallDetailEvent.Reload) },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                state.notFound || state.call == null -> {
                    CallNotFound(
                        onBack = onNavigateBack,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                state.editingChecklist -> {
                    ChecklistEditor(
                        state = state,
                        onEvent = onEvent
                    )
                }

                state.editingScoring -> {
                    ScoringEditor(
                        state = state,
                        onEvent = onEvent
                    )
                }

                else -> {
                    CallDetail(
                        state = state,
                        call = state.call,
                        onEvent = onEvent
                    )
                }
            }
        }
    }
}

// =============================================================================
// DETALLE
// =============================================================================

@Composable
private fun CallDetail(
    state: OppositionCallDetailState,
    call: OppositionCall?,
    onEvent: (OppositionCallDetailEvent) -> Unit
) {
    val currentCall = call ?: return
    val today = remember {
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = CallDetailMaxWidth)
            .fillMaxWidth(),
        contentPadding = PaddingValues(
            start = Spacing.lg,
            end = Spacing.lg,
            top = Spacing.lg,
            bottom = Spacing.xxxl
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        item {
            CallOverviewCard(call = currentCall, today = today)
        }

        // ---------------------------------------------------------------------
        // P-16 · checklist de inscripción
        // ---------------------------------------------------------------------

        item {
            ChecklistSectionHeader(state = state, onEvent = onEvent)
        }

        when {
            state.isChecklistLoading || !state.hasLoadedChecklist -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Spacing.xl),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            state.checklistError != null -> {
                item {
                    SectionError(
                        title = "No hemos podido cargar el checklist",
                        message = state.checklistError,
                        onRetry = { onEvent(OppositionCallDetailEvent.RetryChecklist) }
                    )
                }
            }

            state.checklist.isEmpty() -> {
                item {
                    EmptyChecklistCard(
                        isOwner = state.isOwner,
                        isTrainer = state.isTrainer
                    )
                }
            }

            else -> {
                items(state.checklist, key = { it.item.id }) { progress ->
                    ChecklistItemCard(
                        progress = progress,
                        today = today,
                        canToggle = state.canToggleChecklist,
                        isToggling = progress.item.id in state.togglingItemIds,
                        onToggle = {
                            onEvent(
                                OppositionCallDetailEvent.ToggleChecklistItem(
                                    progress.item.id
                                )
                            )
                        }
                    )
                }

                if (state.isTrainer && !state.isOwner) {
                    item {
                        InfoNote(
                            text = "Solo el entrenador que creó la convocatoria puede " +
                                "editar el checklist.",
                            isWarning = false
                        )
                    }
                }
            }
        }

        item {
            ScoringHeader(
                canConfigure = state.canConfigureScoring,
                isTrainer = state.isTrainer,
                isOwner = state.isOwner,
                onConfigure = { onEvent(OppositionCallDetailEvent.OpenScoringEditor) }
            )
        }

        when {
            state.isScoringLoading || !state.hasLoadedScoring -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Spacing.xl),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            state.scoringError != null -> {
                item {
                    SectionError(
                        message = state.scoringError,
                        onRetry = { onEvent(OppositionCallDetailEvent.RetryScoring) }
                    )
                }
            }

            state.groupedScores.isEmpty() -> {
                item {
                    EmptyScoring(
                        isOwner = state.isOwner,
                        isTrainer = state.isTrainer
                    )
                }
            }

            else -> {
                items(state.groupedScores, key = { it.testId }) { group ->
                    ScoreGroupCard(group = group)
                }
            }
        }

        if (state.testsError != null) {
            item {
                InfoNote(
                    text = state.testsError,
                    isWarning = true
                )
            }
        }

        if (state.isTrainer && !state.isOwner) {
            item {
                InfoNote(
                    text = "Solo el entrenador que creó esta convocatoria puede editar su baremo.",
                    isWarning = false
                )
            }
        }
    }
}

@Composable
private fun CallOverviewCard(call: OppositionCall, today: LocalDate) {
    val uriHandler = LocalUriHandler.current
    val days = daysUntil(today, call.callDate)
    val status = registrationStatus(today, call.registrationStart, call.registrationEnd)
    val sourceUrl = call.sourceUrl?.takeIf { isHttpUrl(it) }

    ModernCard {
        Text(
            text = call.title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(Spacing.xs))
        Text(
            text = formatCallDateLong(call.callDate),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(Spacing.sm))

        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                text = daysRemainingLabel(days),
                container = if (days < 0) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                content = if (days < 0) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                }
            )
            StatusPill(
                text = registrationStatusLabel(status),
                container = registrationStatusContainer(status),
                content = registrationStatusContent(status)
            )
        }

        Spacer(modifier = Modifier.height(Spacing.sm))

        Text(
            text = formatRegistrationRange(call.registrationStart, call.registrationEnd),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        call.notes?.takeIf { it.isNotBlank() }?.let { notes ->
            Spacer(modifier = Modifier.height(Spacing.sm))
            Text(
                text = notes,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (sourceUrl != null) {
            Spacer(modifier = Modifier.height(Spacing.xs))
            TextButton(
                onClick = { runCatching { uriHandler.openUri(sourceUrl) } },
                modifier = Modifier.heightIn(min = Sizes.touchTarget)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Link,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconSmall)
                )
                Spacer(modifier = Modifier.width(Spacing.xs))
                Text("Ver fuente oficial")
                Spacer(modifier = Modifier.width(Spacing.xs))
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconSmall)
                )
            }
        }
    }
}

@Composable
private fun ScoringHeader(
    canConfigure: Boolean,
    isTrainer: Boolean,
    isOwner: Boolean,
    onConfigure: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            text = "Baremo",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Cortes y coeficientes por prueba",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (canConfigure) {
            Button(
                onClick = onConfigure,
                shape = ButtonShape,
                contentPadding = PaddingValues(
                    horizontal = Spacing.md,
                    vertical = Spacing.sm
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconSmall)
                )
                Spacer(modifier = Modifier.width(Spacing.xs))
                Text("Configurar baremo")
            }
        }

        if (isTrainer && !isOwner) {
            Text(
                text = "Puedes consultar el baremo, pero solo su creador puede modificarlo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ScoreGroupCard(group: CallScoreGroup) {
    val test = group.test
    val unit = test?.measurementUnit

    ModernCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = Icons.Filled.FitnessCenter,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconLarge),
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = test?.name ?: "Prueba no disponible",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = test?.let { testUnitLabel(it.measurementUnit) }
                        ?: "Revisa la configuración de la oposición",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        group.scores.forEachIndexed { index, score ->
            if (index > 0) {
                Spacer(modifier = Modifier.height(Spacing.sm))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(Spacing.sm))
            } else {
                Spacer(modifier = Modifier.height(Spacing.sm))
            }
            ScoreBandRow(score = score, unit = unit)
        }
    }
}

@Composable
private fun ScoreBandRow(
    score: CallScore,
    unit: com.oppositrack.domain.model.TestUnit?
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BandTag(text = scoreGenderLabel(score.gender))
            BandTag(text = ageBandLabel(score.ageMin, score.ageMax))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            ScoreStat(
                label = "Corte",
                value = formatScoreCut(score.cutValue, unit),
                modifier = Modifier.weight(1.2f)
            )
            ScoreStat(
                label = "Coeficiente",
                value = formatScoreNumber(score.coefficient),
                modifier = Modifier.weight(1f)
            )
            formatMaxPoints(score.maxPoints)?.let { maxPoints ->
                ScoreStat(
                    label = "Máximo",
                    value = maxPoints,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        scoreSourceLabel(score.source, score.sourceDate)?.let { source ->
            Text(
                text = "Fuente: $source",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BandTag(text: String) {
    Surface(
        shape = ChipShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)
        )
    }
}

@Composable
private fun ScoreStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun EmptyScoring(isOwner: Boolean, isTrainer: Boolean) {
    ModernCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = Icons.Filled.FitnessCenter,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconExtraLarge),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Sin baremo configurado",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = when {
                    isOwner ->
                        "Añade las bandas de cada prueba con su corte, coeficiente y fuente."
                    isTrainer ->
                        "El entrenador que creó la convocatoria aún no ha publicado los cortes."
                    else ->
                        "Tu entrenador aún no ha publicado los cortes de esta convocatoria."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun SectionError(
    message: String,
    onRetry: () -> Unit,
    title: String = "No hemos podido cargar el baremo"
) {
    ModernCard {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(Sizes.iconMedium)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        TextButton(
            onClick = onRetry,
            modifier = Modifier.heightIn(min = Sizes.touchTarget)
        ) {
            Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconSmall)
            )
            Spacer(modifier = Modifier.width(Spacing.xs))
            Text("Reintentar")
        }
    }
}

@Composable
internal fun InfoNote(text: String, isWarning: Boolean) {
    val container = if (isWarning) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val content = if (isWarning) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = container,
        contentColor = content,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(Spacing.md),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = if (isWarning) {
                    Icons.Outlined.WarningAmber
                } else {
                    Icons.Outlined.Info
                },
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconMedium)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

// =============================================================================
// EDITOR DE BAREMO
// =============================================================================

@Composable
private fun ScoringEditor(
    state: OppositionCallDetailState,
    onEvent: (OppositionCallDetailEvent) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = CallDetailMaxWidth)
            .fillMaxWidth(),
        contentPadding = PaddingValues(
            start = Spacing.lg,
            end = Spacing.lg,
            top = Spacing.lg,
            bottom = Spacing.xxxl
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        item {
            Text(
                text = "Configura el baremo de la convocatoria",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(Spacing.xs))
            Text(
                text = "Al guardar se reemplaza el baremo completo. Los cambios no se " +
                    "aplican hasta que pulses «Guardar baremo». Máximo " +
                    "${SaveCallScoringUseCase.MAX_ROWS} bandas.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (state.saveError != null) {
            item {
                InfoNote(text = state.saveError, isWarning = true)
            }
        }

        if (state.testsError != null) {
            item {
                InfoNote(text = state.testsError, isWarning = true)
            }
        }

        if (!state.hasTests) {
            item {
                NoTestsCard()
            }
        }

        if (state.hasTests && state.draftScores.isEmpty()) {
            item {
                EmptyDraft()
            }
        } else if (state.draftScores.isNotEmpty()) {
            itemsIndexed(
                items = state.draftScores,
                key = { index, _ -> "band-$index" }
            ) { index, score ->
                DraftBandCard(
                    score = score,
                    test = state.tests.firstOrNull { it.id == score.physicalTestId },
                    enabled = !state.isSaving && state.hasTests,
                    onEdit = { onEvent(OppositionCallDetailEvent.EditBand(index)) },
                    onDelete = { onEvent(OppositionCallDetailEvent.DeleteBand(index)) }
                )
            }
        }

        if (state.hasTests) {
            item {
                TextButton(
                    onClick = { onEvent(OppositionCallDetailEvent.AddBand) },
                    enabled = !state.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.touchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconMedium)
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Añadir banda")
                }
            }
        }
    }
}

@Composable
private fun ScoringEditorBottomBar(
    state: OppositionCallDetailState,
    onSave: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = CallDetailMaxWidth)
                    .fillMaxWidth()
                    .padding(
                        start = Spacing.lg,
                        end = Spacing.lg,
                        top = Spacing.sm,
                        bottom = Spacing.md
                    ),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Text(
                    text = if (state.draftScores.isEmpty()) {
                        "El baremo se guardará vacío"
                    } else {
                        "${state.draftScores.size} " +
                            if (state.draftScores.size == 1) "banda" else "bandas"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onSave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Sizes.buttonMinHeight),
                    enabled = !state.isSaving,
                    shape = ButtonShape
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Sizes.iconSmall),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = Sizes.hairline * 2
                        )
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Text("Guardando…")
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconMedium)
                        )
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Text("Guardar baremo")
                    }
                }
            }
        }
    }
}

@Composable
private fun DraftBandCard(
    score: CallScore,
    test: PhysicalTest?,
    enabled: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val bandLabel = buildString {
        append(test?.name ?: "prueba")
        append(", ")
        append(scoreGenderLabel(score.gender))
        append(", ")
        append(ageBandLabel(score.ageMin, score.ageMax))
    }

    ModernCard {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = test?.name ?: "Prueba no disponible",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(Spacing.xs))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BandTag(text = scoreGenderLabel(score.gender))
                    BandTag(text = ageBandLabel(score.ageMin, score.ageMax))
                }
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = "Corte ${formatScoreCut(score.cutValue, test?.measurementUnit)}" +
                        " · Coef. ${formatScoreNumber(score.coefficient)}" +
                        (formatMaxPoints(score.maxPoints)?.let { " · Máx. $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                scoreSourceLabel(score.source, score.sourceDate)?.let { source ->
                    Text(
                        text = "Fuente: $source",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = onEdit,
                enabled = enabled,
                modifier = Modifier.size(Sizes.touchTarget)
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "Editar banda de $bandLabel",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onDelete,
                enabled = enabled,
                modifier = Modifier.size(Sizes.touchTarget)
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Eliminar banda de $bandLabel",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun NoTestsCard() {
    ModernCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconExtraLarge),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "La oposición no tiene pruebas físicas",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Configura las pruebas de la oposición antes de definir su baremo.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun EmptyDraft() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Icon(
            imageVector = Icons.Filled.FitnessCenter,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconExtraLarge),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Todavía no hay bandas",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Añade la primera banda con prueba, género, tramo de edad, corte " +
                "y coeficiente.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

// =============================================================================
// FORMULARIO DE BANDA
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScoreBandDialog(
    form: ScoreBandForm,
    tests: List<PhysicalTest>,
    onEvent: (OppositionCallDetailEvent) -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        CallDatePickerDialog(
            initialDate = form.sourceDate,
            onDateSelected = { date ->
                onEvent(OppositionCallDetailEvent.BandSourceDateChanged(date))
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = { onEvent(OppositionCallDetailEvent.CloseBandForm) },
        title = { Text(if (form.isEditing) "Editar banda" else "Nueva banda") },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(top = Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                if (form.errors.duplicate != null) {
                    InfoNote(text = form.errors.duplicate, isWarning = true)
                }

                if (tests.isEmpty()) {
                    InfoNote(
                        text = "La oposición no tiene pruebas físicas configuradas.",
                        isWarning = true
                    )
                } else {
                    TestSelector(
                        tests = tests,
                        selectedTestId = form.physicalTestId,
                        onSelect = {
                            onEvent(OppositionCallDetailEvent.BandTestChanged(it))
                        },
                        error = form.errors.physicalTestId
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        text = "Género *",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        GENDER_OPTIONS.forEach { gender ->
                            FilterChip(
                                selected = form.gender == gender,
                                onClick = {
                                    onEvent(
                                        OppositionCallDetailEvent.BandGenderChanged(gender)
                                    )
                                },
                                label = { Text(scoreGenderLabel(gender)) }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedTextField(
                        value = form.ageMin,
                        onValueChange = {
                            onEvent(OppositionCallDetailEvent.BandAgeMinChanged(it))
                        },
                        label = { Text("Edad mínima") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true,
                        isError = form.errors.ageMin != null,
                        supportingText = form.errors.ageMin?.let { error ->
                            { Text(error) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = form.ageMax,
                        onValueChange = {
                            onEvent(OppositionCallDetailEvent.BandAgeMaxChanged(it))
                        },
                        label = { Text("Edad máxima") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true,
                        isError = form.errors.ageMax != null,
                        supportingText = form.errors.ageMax?.let { error ->
                            { Text(error) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                val selectedTest = tests.firstOrNull { it.id == form.physicalTestId }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedTextField(
                        value = form.cutValue,
                        onValueChange = {
                            onEvent(OppositionCallDetailEvent.BandCutValueChanged(it))
                        },
                        label = { Text("Corte *") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true,
                        isError = form.errors.cutValue != null,
                        supportingText = {
                            Text(
                                form.errors.cutValue
                                    ?: "En ${cutUnitLabel(selectedTest?.measurementUnit)}"
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = form.coefficient,
                        onValueChange = {
                            onEvent(OppositionCallDetailEvent.BandCoefficientChanged(it))
                        },
                        label = { Text("Coeficiente *") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true,
                        isError = form.errors.coefficient != null,
                        supportingText = {
                            Text(
                                form.errors.coefficient
                                    ?: "Puntos por unidad"
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = form.maxPoints,
                    onValueChange = {
                        onEvent(OppositionCallDetailEvent.BandMaxPointsChanged(it))
                    },
                    label = { Text("Máximo de puntos (opcional)") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    singleLine = true,
                    isError = form.errors.maxPoints != null,
                    supportingText = form.errors.maxPoints?.let { error ->
                        { Text(error) }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = form.source,
                    onValueChange = {
                        onEvent(OppositionCallDetailEvent.BandSourceChanged(it))
                    },
                    label = { Text("Fuente (opcional)") },
                    placeholder = { Text("BOE, boletín autonómico, web oficial…") },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                DateField(
                    label = "Fecha de la fuente (opcional)",
                    value = form.sourceDate,
                    placeholder = "Sin fecha",
                    enabled = true,
                    onClick = { showDatePicker = true },
                    onClear = {
                        onEvent(OppositionCallDetailEvent.BandSourceDateChanged(null))
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onEvent(OppositionCallDetailEvent.SaveBand) },
                shape = ButtonShape
            ) {
                Text(if (form.isEditing) "Guardar" else "Añadir")
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(OppositionCallDetailEvent.CloseBandForm) }) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TestSelector(
    tests: List<PhysicalTest>,
    selectedTestId: String,
    onSelect: (String) -> Unit,
    error: String?
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = tests.firstOrNull { it.id == selectedTestId }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selected?.let { "${it.name} · ${testUnitLabel(it.measurementUnit)}" }
                .orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text("Prueba *") },
            placeholder = { Text("Elige una prueba") },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
            isError = error != null,
            supportingText = error?.let { message -> { Text(message) } },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            tests.forEach { test ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(test.name)
                            Text(
                                text = testUnitLabel(test.measurementUnit),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(test.id)
                    }
                )
            }
        }
    }
}

// =============================================================================
// ESTADOS DE CARGA / ERROR
// =============================================================================

@Composable
private fun CallDetailError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconExtraLarge),
            tint = MaterialTheme.colorScheme.error
        )
        Text(
            text = "No hemos podido cargar la convocatoria",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(onClick = onRetry, shape = ButtonShape) {
            Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconMedium)
            )
            Spacer(modifier = Modifier.width(Spacing.sm))
            Text("Reintentar")
        }
    }
}

@Composable
private fun CallNotFound(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconExtraLarge),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Esta convocatoria ya no está disponible",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Puede que se haya eliminado o que no tengas acceso a ella.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(onClick = onBack, shape = ButtonShape) {
            Text("Volver a convocatorias")
        }
    }
}

private fun isHttpUrl(url: String): Boolean =
    url.startsWith("http://", ignoreCase = true) ||
        url.startsWith("https://", ignoreCase = true)
