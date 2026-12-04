package com.oppositrack.presentation.calls

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.OppositionCall
import com.oppositrack.presentation.components.AppDialog
import com.oppositrack.presentation.components.AppDialogAction
import com.oppositrack.presentation.components.AppTextField
import com.oppositrack.presentation.components.FormError
import com.oppositrack.presentation.components.FormSection
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.ChipShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.theme.TextFieldShape
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock
import kotlin.time.Instant

/** Ancho máximo de lectura en tablet. */
private val CallsMaxWidth = 900.dp

/**
 * Calendario de convocatorias (F-05).
 *
 * El cliente consulta las convocatorias de su oposición y puede fijar una como
 * fecha de examen. El entrenador elige la oposición y administra su calendario.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OppositionCallsScreen(
    onNavigateBack: () -> Unit,
    onOpenCall: (String) -> Unit,
    viewModel: OppositionCallsViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.examDateSaved) {
        if (state.examDateSaved) {
            snackbarHostState.showSnackbar("Fecha de examen actualizada")
            viewModel.onEvent(OppositionCallsEvent.ClearMessages)
        }
    }

    LaunchedEffect(state.deletedCallId) {
        if (state.deletedCallId != null) {
            snackbarHostState.showSnackbar("Convocatoria eliminada")
            viewModel.onEvent(OppositionCallsEvent.ClearMessages)
        }
    }

    LaunchedEffect(state.actionError) {
        state.actionError?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.onEvent(OppositionCallsEvent.ClearMessages)
        }
    }

    OppositionCallsContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onOpenCall = onOpenCall,
        onEvent = viewModel::onEvent
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OppositionCallsContent(
    state: OppositionCallsState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onOpenCall: (String) -> Unit,
    onEvent: (OppositionCallsEvent) -> Unit
) {
    if (state.showForm) {
        CallFormDialog(state = state, onEvent = onEvent)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Convocatorias") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { onEvent(OppositionCallsEvent.Refresh) }) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Actualizar convocatorias"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (state.isTrainer && !state.isLoading && !state.noOppositionConfigured) {
                ExtendedFloatingActionButton(
                    onClick = { onEvent(OppositionCallsEvent.OpenForm) },
                    shape = ButtonShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null
                        )
                    },
                    text = { Text("Añadir convocatoria") }
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                state.error != null -> {
                    CallsError(
                        error = state.error,
                        onRetry = { onEvent(OppositionCallsEvent.Refresh) },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                state.noOppositionConfigured -> {
                    NoOppositionContent(
                        isTrainer = state.isTrainer,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                else -> {
                    CallsList(
                        state = state,
                        onOpenCall = onOpenCall,
                        onEvent = onEvent
                    )
                }
            }
        }
    }
}

@Composable
private fun CallsList(
    state: OppositionCallsState,
    onOpenCall: (String) -> Unit,
    onEvent: (OppositionCallsEvent) -> Unit
) {
    val today = remember {
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = CallsMaxWidth)
            .fillMaxWidth(),
        contentPadding = PaddingValues(
            start = Spacing.lg,
            end = Spacing.lg,
            top = Spacing.lg,
            bottom = Sizes.buttonMinHeight + Spacing.xxxl
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        item {
            if (state.isTrainer) {
                TrainerOppositionSelector(
                    oppositions = state.oppositions,
                    selectedOppositionId = state.selectedOppositionId,
                    onSelect = { onEvent(OppositionCallsEvent.SelectOpposition(it)) }
                )
            } else {
                ClientOppositionHeader(name = state.selectedOppositionName ?: "Tu oposición")
            }
        }

        item {
            Text(
                text = if (state.calls.isEmpty()) {
                    "Próximas convocatorias"
                } else {
                    "Próximas convocatorias (${state.calls.size})"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (state.calls.isEmpty()) {
            item {
                EmptyCalls(isTrainer = state.isTrainer)
            }
        } else {
            items(state.calls, key = { it.id }) { call ->
                CallCard(
                    call = call,
                    today = today,
                    isTrainer = state.isTrainer,
                    onOpen = { onOpenCall(call.id) },
                    onUseAsExamDate = { onEvent(OppositionCallsEvent.UseAsExamDate(call)) },
                    onDelete = { onEvent(OppositionCallsEvent.DeleteCall(call.id)) }
                )
            }
        }
    }
}

/**
 * Cabecera del cliente: oposición a la que pertenecen las convocatorias.
 */
@Composable
private fun ClientOppositionHeader(name: String) {
    ModernCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Icon(
                imageVector = Icons.Outlined.School,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconLarge),
                tint = MaterialTheme.colorScheme.primary
            )
            Column {
                Text(
                    text = "Tu oposición",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Selector de oposición para el entrenador.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrainerOppositionSelector(
    oppositions: List<Opposition>,
    selectedOppositionId: String?,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = oppositions.firstOrNull { it.id == selectedOppositionId }

    ModernCard {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it }
        ) {
            OutlinedTextField(
                value = selected?.name ?: "Selecciona una oposición",
                onValueChange = {},
                readOnly = true,
                label = { Text("Oposición") },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
            )

            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                oppositions.forEach { opposition ->
                    DropdownMenuItem(
                        text = { Text(opposition.name) },
                        onClick = {
                            expanded = false
                            onSelect(opposition.id)
                        }
                    )
                }
            }
        }
    }
}

/**
 * Tarjeta de una convocatoria con sus fechas, estado de inscripción, notas y
 * fuente oficial. El entrenador puede eliminarla; el cliente, usarla como
 * fecha de examen.
 */
@Composable
private fun CallCard(
    call: OppositionCall,
    today: LocalDate,
    isTrainer: Boolean,
    onOpen: () -> Unit,
    onUseAsExamDate: () -> Unit,
    onDelete: () -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val days = daysUntil(today, call.callDate)
    val status = registrationStatus(today, call.registrationStart, call.registrationEnd)
    val sourceUrl = call.sourceUrl?.takeIf { isHttpUrl(it) }

    if (showDeleteDialog) {
        DeleteCallDialog(
            callTitle = call.title,
            onConfirm = {
                showDeleteDialog = false
                onDelete()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    ModernCard(onClick = onOpen) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = call.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = formatCallDateLong(call.callDate),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (isTrainer) {
                IconButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.size(Sizes.touchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Eliminar convocatoria ${call.title}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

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
            style = MaterialTheme.typography.bodySmall,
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

        Spacer(modifier = Modifier.height(Spacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ver detalle y baremo",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconMedium),
                tint = MaterialTheme.colorScheme.primary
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

        if (!isTrainer) {
            Spacer(modifier = Modifier.height(Spacing.xs))
            HorizontalDivider()
            TextButton(
                onClick = onUseAsExamDate,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.touchTarget)
            ) {
                Icon(
                    imageVector = Icons.Outlined.EventAvailable,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconSmall)
                )
                Spacer(modifier = Modifier.width(Spacing.sm))
                Text("Usar como fecha de examen")
            }
        }
    }
}

@Composable
internal fun StatusPill(
    text: String,
    container: Color,
    content: Color
) {
    Surface(
        shape = ChipShape,
        color = container,
        contentColor = content
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)
        )
    }
}

@Composable
internal fun registrationStatusContainer(status: RegistrationStatus): Color =
    when (status) {
        RegistrationStatus.OPEN -> MaterialTheme.colorScheme.primaryContainer
        RegistrationStatus.UPCOMING -> MaterialTheme.colorScheme.tertiaryContainer
        RegistrationStatus.CLOSED,
        RegistrationStatus.NOT_ANNOUNCED -> MaterialTheme.colorScheme.surfaceVariant
    }

@Composable
internal fun registrationStatusContent(status: RegistrationStatus): Color =
    when (status) {
        RegistrationStatus.OPEN -> MaterialTheme.colorScheme.onPrimaryContainer
        RegistrationStatus.UPCOMING -> MaterialTheme.colorScheme.onTertiaryContainer
        RegistrationStatus.CLOSED,
        RegistrationStatus.NOT_ANNOUNCED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

@Composable
private fun EmptyCalls(isTrainer: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Icon(
            imageVector = Icons.Outlined.EventBusy,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconExtraLarge),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Aún no hay convocatorias publicadas",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = if (isTrainer) {
                "Añade la primera con el botón «Añadir convocatoria»."
            } else {
                "Cuando tu entrenador publique una convocatoria, aparecerá aquí."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun NoOppositionContent(
    isTrainer: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Icon(
            imageVector = Icons.Outlined.School,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconExtraLarge),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = if (isTrainer) {
                "No hay oposiciones disponibles"
            } else {
                "Aún no has elegido tu oposición"
            },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = if (isTrainer) {
                "Cuando existan oposiciones dadas de alta podrás publicar sus convocatorias."
            } else {
                "Selecciona tu oposición en «Mi Oposición» para consultar sus convocatorias."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CallsError(
    error: String,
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
            text = "No hemos podido cargar las convocatorias",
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

// =============================================================================
// FORMULARIO DE ALTA (ENTRENADOR)
// =============================================================================

private enum class CallDateField { CALL, REGISTRATION_START, REGISTRATION_END }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallFormDialog(
    state: OppositionCallsState,
    onEvent: (OppositionCallsEvent) -> Unit
) {
    var pickerTarget by remember { mutableStateOf<CallDateField?>(null) }

    pickerTarget?.let { target ->
        CallDatePickerDialog(
            initialDate = when (target) {
                CallDateField.CALL -> state.callDate
                CallDateField.REGISTRATION_START -> state.registrationStart
                CallDateField.REGISTRATION_END -> state.registrationEnd
            },
            onDateSelected = { date ->
                when (target) {
                    CallDateField.CALL -> onEvent(OppositionCallsEvent.CallDateChanged(date))
                    CallDateField.REGISTRATION_START ->
                        onEvent(OppositionCallsEvent.RegistrationStartChanged(date))
                    CallDateField.REGISTRATION_END ->
                        onEvent(OppositionCallsEvent.RegistrationEndChanged(date))
                }
                pickerTarget = null
            },
            onDismiss = { pickerTarget = null }
        )
    }

    AppDialog(
        title = "Nueva convocatoria",
        subtitle = "Añade la fecha del examen y, si ya se conocen, las fechas del plazo de inscripción.",
        onDismissRequest = { if (!state.isSaving) onEvent(OppositionCallsEvent.CloseForm) },
        dismissible = !state.isSaving,
        primaryAction = AppDialogAction(
            label = if (state.isSaving) "Guardando…" else "Guardar",
            onClick = { onEvent(OppositionCallsEvent.SaveCall) },
            enabled = state.canSave,
            loading = state.isSaving
        ),
        secondaryAction = AppDialogAction(
            label = "Cancelar",
            onClick = { onEvent(OppositionCallsEvent.CloseForm) },
            enabled = !state.isSaving
        )
    ) {
        state.formError?.let { message ->
            FormError(text = message)
        }

        AppTextField(
            value = state.title,
            onValueChange = { onEvent(OppositionCallsEvent.TitleChanged(it)) },
            label = "Título",
            placeholder = "Ej.: Convocatoria 2027",
            enabled = !state.isSaving,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next
            )
        )

        DateField(
            label = "Fecha de la convocatoria",
            value = state.callDate,
            placeholder = "Elegir fecha",
            enabled = !state.isSaving,
            onClick = { pickerTarget = CallDateField.CALL }
        )

        FormSection(
            label = "Plazo de inscripción",
            helpingText = "Opcional. Puedes rellenarlo cuando se publique."
        ) {
            DateField(
                label = "Inicio de inscripción",
                value = state.registrationStart,
                placeholder = "Sin fecha",
                enabled = !state.isSaving,
                onClick = { pickerTarget = CallDateField.REGISTRATION_START },
                onClear = {
                    onEvent(OppositionCallsEvent.RegistrationStartChanged(null))
                }
            )

            DateField(
                label = "Fin de inscripción",
                value = state.registrationEnd,
                placeholder = "Sin fecha",
                enabled = !state.isSaving,
                onClick = { pickerTarget = CallDateField.REGISTRATION_END },
                onClear = {
                    onEvent(OppositionCallsEvent.RegistrationEndChanged(null))
                }
            )
        }

        AppTextField(
            value = state.sourceUrl,
            onValueChange = { onEvent(OppositionCallsEvent.SourceUrlChanged(it)) },
            label = "Enlace a la fuente",
            placeholder = "https://www.boe.es/…",
            supportingText = "Opcional",
            enabled = !state.isSaving,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Next
            )
        )

        AppTextField(
            value = state.notes,
            onValueChange = { onEvent(OppositionCallsEvent.NotesChanged(it)) },
            label = "Notas",
            supportingText = "Opcional",
            enabled = !state.isSaving,
            minLines = 3,
            maxLines = 6,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Default
            )
        )
    }
}

/**
 * Campo de fecha de solo lectura que abre el DatePicker al pulsarlo.
 *
 * El texto del campo se oculta a los lectores de pantalla y el overlay aporta
 * una descripción única con la fecha elegida.
 */
@Composable
internal fun DateField(
    label: String,
    value: LocalDate?,
    placeholder: String,
    enabled: Boolean,
    onClick: () -> Unit,
    onClear: (() -> Unit)? = null
) {
    val displayValue = value?.let(::formatCallDateShort)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            OutlinedTextField(
                value = displayValue.orEmpty(),
                onValueChange = {},
                readOnly = true,
                enabled = enabled,
                label = { Text(label) },
                placeholder = { Text(placeholder) },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null
                    )
                },
                shape = TextFieldShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    disabledBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    focusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics {}
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(TextFieldShape)
                    .clickable(enabled = enabled, onClickLabel = "Elegir ${label}", onClick = onClick)
                    .semantics {
                        contentDescription = "$label: ${displayValue ?: placeholder}"
                    }
            )
        }

        if (onClear != null && value != null) {
            IconButton(
                onClick = onClear,
                enabled = enabled,
                modifier = Modifier.size(Sizes.touchTarget)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Clear,
                    contentDescription = "Quitar $label"
                )
            }
        }
    }
}

/**
 * Diálogo de Material 3 para elegir una fecha.
 *
 * DatePicker trabaja en milisegundos UTC a medianoche; por eso la conversión
 * usa [TimeZone.UTC] en ambos sentidos y así no se desplaza un día en husos
 * con offset negativo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CallDatePickerDialog(
    initialDate: LocalDate?,
    onDateSelected: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val today = remember {
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = (initialDate ?: today)
            .atStartOfDayIn(TimeZone.UTC)
            .toEpochMilliseconds()
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val date = Instant.fromEpochMilliseconds(millis)
                            .toLocalDateTime(TimeZone.UTC)
                            .date
                        onDateSelected(date)
                    }
                },
                enabled = datePickerState.selectedDateMillis != null
            ) {
                Text("Aceptar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    ) {
        DatePicker(
            state = datePickerState,
            title = {
                Text(
                    text = "Elige una fecha",
                    modifier = Modifier.padding(start = Spacing.xxl, top = Spacing.lg)
                )
            }
        )
    }
}

@Composable
private fun DeleteCallDialog(
    callTitle: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text("Eliminar convocatoria") },
        text = {
            Text(
                text = "¿Seguro que quieres eliminar «$callTitle»? " +
                    "Esta acción no se puede deshacer."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = ButtonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("Eliminar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

private fun isHttpUrl(url: String): Boolean =
    url.startsWith("http://", ignoreCase = true) ||
        url.startsWith("https://", ignoreCase = true)
