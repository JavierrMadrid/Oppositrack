package com.oppositrack.presentation.trainer.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.PlanWeek
import com.oppositrack.domain.model.TrainingBlock
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.model.displayName
import com.oppositrack.domain.usecase.plan.SetWeekTemplatesUseCase
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * P-09 · editor del plan de entrenamiento de un cliente (vista entrenador).
 *
 * Cada semana se edita de forma independiente: bloque de periodización, foco,
 * notas y plantillas de sesión. El guardado por semana evita perder cambios de
 * otras semanas y muestra su propio estado de carga y error.
 *
 * P-10 · el entrenador publica el borrador para que el cliente lo vea o lo
 * despublica para volver a editarlo. Mientras está PUBLISHED la pantalla es de
 * solo lectura: semanas y plantillas se deshabilitan y la cabecera invita a
 * despublicar. Solo el borrador se puede eliminar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingPlanScreen(
    clientId: String,
    onNavigateBack: () -> Unit,
    viewModel: TrainingPlanViewModel = koinViewModel {
        parametersOf(clientId)
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.onEvent(TrainingPlanEvent.FeedbackShown)
        }
    }

    LaunchedEffect(state.planDeleted) {
        if (state.planDeleted) onNavigateBack()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Plan de entrenamiento")
                        state.plan?.let { plan ->
                            Text(
                                text = "${plan.totalWeeks} semanas · " +
                                    plan.status.displayName(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                state.isLoading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )

                state.error != null -> PlanErrorContent(
                    message = state.error!!,
                    onRetry = { viewModel.onEvent(TrainingPlanEvent.Refresh) },
                    modifier = Modifier.align(Alignment.Center)
                )

                state.plan == null -> PlanEmptyContent(
                    modifier = Modifier.align(Alignment.Center)
                )

                else -> {
                    val plan = state.plan!!
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        item(key = "plan-header") {
                            PlanHeaderCard(
                                plan = plan,
                                isChangingStatus = state.isChangingStatus,
                                onPublish = {
                                    viewModel.onEvent(TrainingPlanEvent.RequestPublish)
                                },
                                onUnpublish = {
                                    viewModel.onEvent(TrainingPlanEvent.RequestUnpublish)
                                }
                            )
                        }

                        item(key = "weeks-heading") {
                            Text(
                                text = "Semanas del plan",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        items(plan.weeks, key = { it.id }) { week ->
                            PlanWeekCard(
                                week = week,
                                draft = state.draftFor(week.id) ?: PlanWeekDraft.from(week),
                                templateNames = week.templates.map { template ->
                                    when {
                                        template.templateId == null -> "Plantilla eliminada"
                                        else -> state.templateName(template.templateId)
                                            ?: "Plantilla no disponible"
                                    }
                                },
                                isSaving = week.id in state.savingWeekIds,
                                isEditable = !plan.isPublished,
                                isDirty = state.isWeekDirty(week),
                                error = state.weekErrors[week.id],
                                onBlockSelected = { block ->
                                    viewModel.onEvent(
                                        TrainingPlanEvent.SelectBlock(week.id, block)
                                    )
                                },
                                onFocusChange = { value ->
                                    viewModel.onEvent(TrainingPlanEvent.EditFocus(week.id, value))
                                },
                                onNotesChange = { value ->
                                    viewModel.onEvent(TrainingPlanEvent.EditNotes(week.id, value))
                                },
                                onSave = { viewModel.onEvent(TrainingPlanEvent.SaveWeek(week.id)) },
                                onChangeTemplates = {
                                    viewModel.onEvent(
                                        TrainingPlanEvent.OpenTemplatePicker(week.id)
                                    )
                                }
                            )
                        }

                        if (plan.isDraft) {
                            item(key = "delete-draft") {
                                DeleteDraftButton(
                                    onRequestDelete = {
                                        viewModel.onEvent(TrainingPlanEvent.RequestDeletePlan)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.pickerWeekId != null && state.pickerWeek != null) {
        TemplatePickerDialog(
            week = state.pickerWeek!!,
            templates = state.templates,
            selectedIds = state.pickerSelection,
            isLoading = state.isLoadingTemplates,
            templatesError = state.templatesError,
            isSaving = state.isSavingTemplates,
            error = state.pickerError,
            onToggle = { viewModel.onEvent(TrainingPlanEvent.ToggleTemplate(it)) },
            onRetryTemplates = { viewModel.onEvent(TrainingPlanEvent.RefreshTemplates) },
            onConfirm = { viewModel.onEvent(TrainingPlanEvent.ConfirmTemplates) },
            onDismiss = { viewModel.onEvent(TrainingPlanEvent.DismissTemplatePicker) }
        )
    }

    if (state.pendingStatusChange != null) {
        PlanStatusChangeDialog(
            action = state.pendingStatusChange!!,
            planName = state.plan?.name.orEmpty(),
            isWorking = state.isChangingStatus,
            error = state.statusChangeError,
            onConfirm = { viewModel.onEvent(TrainingPlanEvent.ConfirmStatusChange) },
            onDismiss = { viewModel.onEvent(TrainingPlanEvent.DismissStatusChange) }
        )
    }

    if (state.showDeleteDialog) {
        DeletePlanDialog(
            totalWeeks = state.plan?.totalWeeks ?: 0,
            isDeleting = state.isDeleting,
            error = state.deleteError,
            onConfirm = { viewModel.onEvent(TrainingPlanEvent.ConfirmDeletePlan) },
            onDismiss = { viewModel.onEvent(TrainingPlanEvent.DismissDeletePlan) }
        )
    }
}

/**
 * Cabecera con el nombre, el estado, el rango de fechas y el examen.
 *
 * P-10 · deja claro en todo momento si el cliente ve el plan y ofrece la acción
 * de publicar (DRAFT) o despublicar (PUBLISHED) con su estado de carga. El
 * aviso es texto explícito e insignia, así que no depende solo del color.
 */
@Composable
private fun PlanHeaderCard(
    plan: TrainingPlan,
    isChangingStatus: Boolean,
    onPublish: () -> Unit,
    onUnpublish: () -> Unit
) {
    ModernCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.EventNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(Sizes.iconMedium)
            )
            Text(
                text = plan.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            PlanStatusBadge(status = plan.status)
        }

        Spacer(modifier = Modifier.height(Spacing.sm))

        Text(
            text = "Del ${formatPlanDate(plan.startDate)} al " +
                formatPlanDate(planEndDate(plan.startDate, plan.totalWeeks)),
            style = MaterialTheme.typography.bodyMedium
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconSmall),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Examen: ${formatPlanDate(plan.examDate)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(Spacing.xs))
        Text(
            text = when {
                plan.isDraft ->
                    "Es un borrador: el cliente todavía no puede verlo. " +
                        "Publícalo cuando esté listo."
                plan.isPublished ->
                    "El cliente ya puede verlo. Despublica para editar."
                else -> "Este plan está archivado."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(Spacing.md))

        when {
            plan.isPublished -> OutlinedButton(
                onClick = onUnpublish,
                enabled = !isChangingStatus,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.buttonMinHeight),
                shape = ButtonShape
            ) {
                if (isChangingStatus) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconSmall),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Despublicando…")
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconSmall)
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Despublicar plan")
                }
            }

            plan.isDraft -> Button(
                onClick = onPublish,
                enabled = !isChangingStatus,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.buttonMinHeight),
                shape = ButtonShape
            ) {
                if (isChangingStatus) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconSmall),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Publicando…")
                } else {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconSmall)
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Publicar plan")
                }
            }
        }
    }
}

/**
 * Tarjeta de una semana. Los campos se editan sobre un borrador local y se
 * guardan con el botón de esa misma semana; el resto no se ve afectado.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanWeekCard(
    week: PlanWeek,
    draft: PlanWeekDraft,
    templateNames: List<String>,
    isSaving: Boolean,
    isEditable: Boolean,
    isDirty: Boolean,
    error: String?,
    onBlockSelected: (TrainingBlock) -> Unit,
    onFocusChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onSave: () -> Unit,
    onChangeTemplates: () -> Unit
) {
    ModernCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Semana ${week.weekNumber}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = formatPlanWeekRange(week.weekStart),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PlanBlockBadge(block = draft.block)
        }

        Spacer(modifier = Modifier.height(Spacing.sm))

        Text(text = "Bloque", style = MaterialTheme.typography.labelLarge)

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            TrainingBlock.entries.forEach { block ->
                FilterChip(
                    selected = draft.block == block,
                    onClick = { onBlockSelected(block) },
                    enabled = isEditable && !isSaving,
                    label = { Text(block.displayName()) }
                )
            }
        }

        Spacer(modifier = Modifier.height(Spacing.sm))

        OutlinedTextField(
            value = draft.focus,
            onValueChange = onFocusChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = isEditable && !isSaving,
            label = { Text("Foco de la semana") },
            placeholder = { Text("Ej.: técnica y series largas") },
            singleLine = true
        )

        OutlinedTextField(
            value = draft.notes,
            onValueChange = onNotesChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = isEditable && !isSaving,
            label = { Text("Notas (opcional)") },
            placeholder = { Text("Indicaciones para esta semana") },
            minLines = 2,
            maxLines = 4
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.xs))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Text(
                text = "Plantillas",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onChangeTemplates,
                enabled = isEditable && !isSaving,
                modifier = Modifier.heightIn(min = Sizes.touchTarget)
            ) {
                Text("Cambiar plantillas")
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            if (templateNames.isEmpty()) {
                Text(
                    text = "Sin plantillas asignadas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                templateNames.forEach { name -> PlanTag(text = name) }
            }
        }

        error?.let { message ->
            Spacer(modifier = Modifier.height(Spacing.xs))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(Spacing.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            if (isDirty && !isSaving) {
                Text(
                    text = "Cambios sin guardar",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            Button(
                onClick = onSave,
                enabled = isEditable && isDirty && !isSaving,
                shape = ButtonShape,
                modifier = Modifier.heightIn(min = Sizes.touchTarget)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconSmall),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Guardando…")
                } else {
                    Text("Guardar semana")
                }
            }
        }
    }
}

/** Insignia compacta del bloque de la semana. */
@Composable
private fun PlanBlockBadge(block: TrainingBlock) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = block.displayName(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)
        )
    }
}

/** Etiqueta de una plantilla asignada (no interactiva). */
@Composable
private fun PlanTag(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)
        )
    }
}

@Composable
private fun DeleteDraftButton(onRequestDelete: () -> Unit) {
    OutlinedButton(
        onClick = onRequestDelete,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.buttonMinHeight),
        shape = ButtonShape,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.error
        )
    ) {
        Icon(
            imageVector = Icons.Default.Delete,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconSmall)
        )
        Spacer(modifier = Modifier.width(Spacing.xs))
        Text("Eliminar borrador")
    }
}

/**
 * Selector de plantillas de una semana. Se puede vaciar la semana o elegir
 * hasta siete; el orden de selección es el orden de las sesiones.
 */
@Composable
private fun TemplatePickerDialog(
    week: PlanWeek,
    templates: List<TrainingTemplate>,
    selectedIds: List<String>,
    isLoading: Boolean,
    templatesError: String?,
    isSaving: Boolean,
    error: String?,
    onToggle: (String) -> Unit,
    onRetryTemplates: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Plantillas · Semana ${week.weekNumber}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Text(
                    text = "Elige hasta ${SetWeekTemplatesUseCase.MAX_TEMPLATES_PER_WEEK} " +
                        "plantillas para las sesiones de esta semana.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when {
                    isLoading -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Sizes.iconSmall),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Cargando plantillas…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    templatesError != null -> {
                        Text(
                            text = templatesError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        TextButton(
                            onClick = onRetryTemplates,
                            modifier = Modifier.heightIn(min = Sizes.touchTarget)
                        ) {
                            Text("Reintentar")
                        }
                    }

                    templates.isEmpty() -> Text(
                        text = "Todavía no tienes plantillas. Créalas desde " +
                            "Plantillas para poder asignarlas a las semanas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    else -> {
                        Text(
                            text = "${selectedIds.size} de " +
                                "${SetWeekTemplatesUseCase.MAX_TEMPLATES_PER_WEEK} seleccionadas",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        templates.forEach { template ->
                            val checked = template.id in selectedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Sizes.touchTarget)
                                    .toggleable(
                                        value = checked,
                                        enabled = !isSaving,
                                        role = Role.Checkbox,
                                        onValueChange = { onToggle(template.id) }
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = null,
                                    enabled = !isSaving
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = template.name,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "${template.category.displayName()} · " +
                                            "${template.exerciseCount} ejercicios",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isSaving && !isLoading && templatesError == null,
                shape = ButtonShape
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconSmall),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Guardando…")
                } else {
                    Text("Guardar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * Confirmación de publicar o despublicar (P-10). Mientras el caso de uso
 * trabaja el botón de confirmar muestra progreso y el diálogo no se puede
 * cerrar; si falla, el mensaje aparece dentro y se puede reintentar.
 */
@Composable
private fun PlanStatusChangeDialog(
    action: PlanStatusAction,
    planName: String,
    isWorking: Boolean,
    error: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isPublish = action == PlanStatusAction.PUBLISH

    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        icon = {
            Icon(
                imageVector = if (isPublish) Icons.Default.CheckCircle else Icons.Default.Visibility,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(action.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (planName.isNotBlank()) {
                    Text(
                        text = planName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = if (isPublish) {
                        "El cliente verá el plan publicado y dejará de poder editarse. " +
                            "Los cambios sin guardar no se incluyen: guarda cada semana antes " +
                            "de publicar."
                    } else {
                        "El cliente dejará de ver el plan y volverá a ser un borrador. " +
                            "Podrás editar las semanas y publicarlo de nuevo cuando quieras."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isWorking,
                shape = ButtonShape
            ) {
                if (isWorking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconSmall),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text(
                        if (isPublish) "Publicando…" else "Despublicando…"
                    )
                } else {
                    Text(action.confirmLabel)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isWorking) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun DeletePlanDialog(
    totalWeeks: Int,
    isDeleting: Boolean,
    error: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text("Eliminar el borrador") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = "Se eliminarán el plan, sus $totalWeeks semanas y las " +
                        "plantillas asignadas. Esta acción no se puede deshacer."
                )
                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isDeleting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = ButtonShape
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconSmall),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Eliminando…")
                } else {
                    Text("Eliminar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun PlanEmptyContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Icon(
            imageVector = Icons.Default.EventBusy,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconExtraLarge),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "No hay plan activo",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Vuelve a la ficha del cliente para generar un borrador.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PlanErrorContent(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center
        )
        OutlinedButton(
            onClick = onRetry,
            modifier = Modifier.heightIn(min = Sizes.touchTarget),
            shape = ButtonShape
        ) {
            Text("Reintentar")
        }
    }
}
