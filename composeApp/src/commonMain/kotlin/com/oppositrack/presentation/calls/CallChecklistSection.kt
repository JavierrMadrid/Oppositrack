package com.oppositrack.presentation.calls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.CallChecklistItem
import com.oppositrack.domain.model.ChecklistItemProgress
import com.oppositrack.domain.model.ChecklistKind
import com.oppositrack.domain.usecase.call.CreateChecklistReminderUseCase
import com.oppositrack.domain.usecase.call.SaveCallChecklistUseCase
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.ChipShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import kotlinx.datetime.LocalDate

/**
 * Sección del checklist de inscripción de una convocatoria (P-16).
 *
 * El cliente ve el progreso y marca sus items; el entrenador creador abre el
 * editor y define el checklist. El peso de la pantalla está en el detalle, así
 * que todas las piezas son composables de item para poder añadirlas a la
 * misma LazyColumn.
 */

private val ChecklistMaxWidth = 900.dp

/** Etiqueta visible del tipo de item. */
internal fun checklistKindLabel(kind: ChecklistKind): String = when (kind) {
    ChecklistKind.DOCUMENT -> "Documento"
    ChecklistKind.FEE -> "Tasa"
    ChecklistKind.DEADLINE -> "Plazo"
    ChecklistKind.OTHER -> "Otro"
}

private fun checklistKindIcon(kind: ChecklistKind): ImageVector = when (kind) {
    ChecklistKind.DOCUMENT -> Icons.Outlined.Description
    ChecklistKind.FEE -> Icons.Outlined.Payments
    ChecklistKind.DEADLINE -> Icons.Outlined.Schedule
    ChecklistKind.OTHER -> Icons.Outlined.Checklist
}

/** Urgencia visual de un plazo del checklist. */
internal enum class ChecklistDueState {
    /** Sin fecha límite. */
    NONE,

    /** El plazo ya pasó. */
    OVERDUE,

    /** Vence hoy. */
    TODAY,

    /** Vence dentro de los próximos días del recordatorio. */
    SOON,

    /** Vence más adelante. */
    LATER
}

/** Estado del plazo respecto a [today], con la misma ventana que el recordatorio. */
internal fun checklistDueState(today: LocalDate, dueDate: LocalDate?): ChecklistDueState {
    if (dueDate == null) return ChecklistDueState.NONE
    if (dueDate < today) return ChecklistDueState.OVERDUE
    if (dueDate == today) return ChecklistDueState.TODAY
    if (daysUntil(today, dueDate) <= CreateChecklistReminderUseCase.REMINDER_DAYS) {
        return ChecklistDueState.SOON
    }
    return ChecklistDueState.LATER
}

/** Texto del plazo: "Vencido hace 2 días", "Vence hoy", "Vence el 12 mar 2027". */
internal fun checklistDueLabel(today: LocalDate, dueDate: LocalDate): String {
    val days = daysUntil(today, dueDate)
    return when (checklistDueState(today, dueDate)) {
        ChecklistDueState.NONE -> ""
        ChecklistDueState.OVERDUE -> when (days) {
            -1 -> "Venció ayer"
            else -> "Vencido hace ${-days} días"
        }
        ChecklistDueState.TODAY -> "Vence hoy"
        ChecklistDueState.SOON -> if (days == 1) "Vence mañana" else "Vence en $days días"
        ChecklistDueState.LATER -> "Vence el ${formatCallDateShort(dueDate)}"
    }
}

/** Resumen "X/Y hechos" del progreso del cliente. */
internal fun checklistProgressLabel(done: Int, total: Int): String = when {
    total == 0 -> "Sin items"
    done == total -> "Todo hecho · $done/$total"
    else -> "$done/$total hechos"
}

// =============================================================================
// LECTURA (CLIENTE)
// =============================================================================

@Composable
internal fun ChecklistSectionHeader(
    state: OppositionCallDetailState,
    onEvent: (OppositionCallDetailEvent) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Checklist de inscripción",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = when {
                        state.isOwner ->
                            "Documentos, tasas y plazos que tus clientes deben completar."
                        state.isTrainer ->
                            "Documentos, tasas y plazos de esta convocatoria."
                        else ->
                            "Marca lo que ya tengas listo para no perder ningún plazo."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (state.canConfigureChecklist) {
                TextButton(
                    onClick = { onEvent(OppositionCallDetailEvent.OpenChecklistEditor) },
                    modifier = Modifier.heightIn(min = Sizes.touchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconSmall)
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Configurar")
                }
            }
        }

        if (
            state.isClient &&
            state.hasLoadedChecklist &&
            state.checklistError == null &&
            state.checklist.isNotEmpty()
        ) {
            val done = state.checklistDoneCount
            val total = state.checklistTotalCount
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                LinearProgressIndicator(
                    progress = { done.toFloat() / total },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(ChipShape)
                        // El texto de al lado ya anuncia el progreso.
                        .clearAndSetSemantics { },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Text(
                    text = checklistProgressLabel(done = done, total = total),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Fila de un item del checklist.
 *
 * Para el cliente toda la tarjeta es el objetivo táctil del checkbox (toggleable,
 * mínimo 48 dp). El entrenador la ve en solo lectura.
 */
@Composable
internal fun ChecklistItemCard(
    progress: ChecklistItemProgress,
    today: LocalDate,
    canToggle: Boolean,
    isToggling: Boolean,
    onToggle: () -> Unit
) {
    val item = progress.item
    val done = progress.done
    val dueState = checklistDueState(today, item.dueDate)
    val tint = when {
        done -> MaterialTheme.colorScheme.onSurfaceVariant
        dueState == ChecklistDueState.OVERDUE -> MaterialTheme.colorScheme.error
        dueState == ChecklistDueState.TODAY || dueState == ChecklistDueState.SOON ->
            MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val rowModifier = if (canToggle) {
        Modifier.toggleable(
            value = done,
            enabled = !isToggling,
            role = Role.Checkbox,
            onValueChange = { onToggle() }
        )
    } else {
        Modifier
    }

    ModernCard(modifier = rowModifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            if (canToggle) {
                Box(
                    modifier = Modifier.size(Sizes.touchTarget),
                    contentAlignment = Alignment.Center
                ) {
                    if (isToggling) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Sizes.iconMedium),
                            strokeWidth = Sizes.hairline * 2
                        )
                    } else {
                        Checkbox(
                            checked = done,
                            onCheckedChange = null
                        )
                    }
                }
            } else {
                Icon(
                    imageVector = checklistKindIcon(item.kind),
                    contentDescription = null,
                    modifier = Modifier
                        .size(Sizes.touchTarget)
                        .padding(Spacing.sm),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    color = if (done) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )

                item.description?.takeIf { it.isNotBlank() }?.let { description ->
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    ChecklistTag(text = checklistKindLabel(item.kind))
                    ChecklistTag(
                        text = if (item.isRequired) "Obligatorio" else "Opcional",
                        container = if (item.isRequired) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        content = if (item.isRequired) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    if (item.dueDate != null) {
                        Text(
                            text = checklistDueLabel(today, item.dueDate),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (!done &&
                                (dueState == ChecklistDueState.OVERDUE ||
                                    dueState == ChecklistDueState.TODAY ||
                                    dueState == ChecklistDueState.SOON)
                            ) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                            color = tint
                        )
                    }
                    if (done) {
                        Text(
                            text = "Hecho",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistTag(
    text: String,
    container: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(shape = ChipShape, color = container, contentColor = content) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs / 2)
        )
    }
}

@Composable
internal fun EmptyChecklistCard(isOwner: Boolean, isTrainer: Boolean) {
    ModernCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = Icons.Outlined.Checklist,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconExtraLarge),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Sin checklist configurado",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = when {
                    isOwner ->
                        "Añade los documentos, tasas y plazos que tus clientes deben " +
                            "completar. Lo verán aquí con su progreso."
                    isTrainer ->
                        "El entrenador que creó la convocatoria aún no ha publicado el " +
                            "checklist de inscripción."
                    else ->
                        "Tu entrenador aún no ha publicado el checklist de inscripción de " +
                            "esta convocatoria."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

// =============================================================================
// EDITOR (ENTRENADOR CREADOR)
// =============================================================================

@Composable
internal fun ChecklistEditor(
    state: OppositionCallDetailState,
    onEvent: (OppositionCallDetailEvent) -> Unit
) {
    var itemToDelete by remember { mutableStateOf<Pair<Int, String>?>(null) }

    itemToDelete?.let { (index, title) ->
        DeleteChecklistItemDialog(
            itemTitle = title,
            onConfirm = {
                itemToDelete = null
                onEvent(OppositionCallDetailEvent.DeleteChecklistItem(index))
            },
            onDismiss = { itemToDelete = null }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = ChecklistMaxWidth)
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
                text = "Configura el checklist de inscripción",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(Spacing.xs))
            Text(
                text = "Los clientes marcan cada item desde su detalle. Al guardar se " +
                    "reemplaza el checklist completo; los items que mantengas conservan " +
                    "su progreso. Máximo ${SaveCallChecklistUseCase.MAX_ITEMS} items.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (state.checklistSaveError != null) {
            item {
                InfoNote(text = state.checklistSaveError, isWarning = true)
            }
        }

        if (state.checklistDraft.isEmpty()) {
            item { EmptyChecklistDraft() }
        } else {
            itemsIndexed(
                items = state.checklistDraft,
                key = { index, _ -> "checklist-draft-$index" }
            ) { index, item ->
                DraftChecklistItemCard(
                    item = item,
                    index = index,
                    total = state.checklistDraft.size,
                    enabled = !state.isSavingChecklist,
                    onMoveUp = {
                        onEvent(
                            OppositionCallDetailEvent.MoveChecklistItem(index = index, delta = -1)
                        )
                    },
                    onMoveDown = {
                        onEvent(
                            OppositionCallDetailEvent.MoveChecklistItem(index = index, delta = 1)
                        )
                    },
                    onEdit = {
                        onEvent(OppositionCallDetailEvent.EditChecklistItem(index))
                    },
                    onDelete = { itemToDelete = index to item.title }
                )
            }
        }

        item {
            TextButton(
                onClick = { onEvent(OppositionCallDetailEvent.AddChecklistItem) },
                enabled = !state.isSavingChecklist && state.canAddChecklistItem,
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
                Text("Añadir item")
            }
        }

        if (!state.canAddChecklistItem) {
            item {
                InfoNote(
                    text = "Has llegado al máximo de " +
                        SaveCallChecklistUseCase.MAX_ITEMS +
                        " items. Elimina alguno para añadir otro.",
                    isWarning = false
                )
            }
        }
    }
}

@Composable
private fun EmptyChecklistDraft() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Icon(
            imageVector = Icons.Outlined.Checklist,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconExtraLarge),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Todavía no hay items",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Añade el primer documento, tasa o plazo que el cliente deba completar.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DraftChecklistItemCard(
    item: CallChecklistItem,
    index: Int,
    total: Int,
    enabled: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    ModernCard {
        Row(verticalAlignment = Alignment.Top) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                item.description?.takeIf { it.isNotBlank() }?.let { description ->
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    ChecklistTag(text = checklistKindLabel(item.kind))
                    ChecklistTag(text = if (item.isRequired) "Obligatorio" else "Opcional")
                    if (item.dueDate != null) {
                        ChecklistTag(text = "Límite: ${formatCallDateShort(item.dueDate)}")
                    }
                }
            }

            IconButton(onClick = onEdit, enabled = enabled) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "Editar ${item.title}"
                )
            }
            IconButton(onClick = onDelete, enabled = enabled) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Eliminar ${item.title}",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onMoveUp,
                enabled = enabled && index > 0,
                modifier = Modifier.heightIn(min = Sizes.touchTarget)
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowUp,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconSmall)
                )
                Text("Subir")
            }
            TextButton(
                onClick = onMoveDown,
                enabled = enabled && index < total - 1,
                modifier = Modifier.heightIn(min = Sizes.touchTarget)
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconSmall)
                )
                Text("Bajar")
            }
        }
    }
}

@Composable
internal fun ChecklistEditorBottomBar(
    state: OppositionCallDetailState,
    onSave: () -> Unit
) {
    val total = state.checklistDraft.size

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
                    .widthIn(max = ChecklistMaxWidth)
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
                    text = if (total == 0) {
                        "El checklist se guardará vacío"
                    } else {
                        "$total " + if (total == 1) "item" else "items"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onSave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Sizes.buttonMinHeight),
                    enabled = !state.isSavingChecklist,
                    shape = ButtonShape
                ) {
                    if (state.isSavingChecklist) {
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
                        Text("Guardar checklist")
                    }
                }
            }
        }
    }
}

// =============================================================================
// DIÁLOGOS
// =============================================================================

@Composable
internal fun DeleteChecklistItemDialog(
    itemTitle: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text("Eliminar item") },
        text = {
            Text(
                "Si guardas el checklist sin «$itemTitle», también se borrará el " +
                    "progreso que tus clientes hayan marcado en él. Esta acción no se " +
                    "puede deshacer."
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChecklistItemDialog(
    form: ChecklistItemForm,
    callDate: LocalDate?,
    onEvent: (OppositionCallDetailEvent) -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        CallDatePickerDialog(
            initialDate = form.dueDate,
            onDateSelected = { date ->
                onEvent(OppositionCallDetailEvent.ChecklistDueDateChanged(date))
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = { onEvent(OppositionCallDetailEvent.CloseChecklistForm) },
        title = { Text(if (form.isEditing) "Editar item" else "Nuevo item") },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(top = Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                OutlinedTextField(
                    value = form.title,
                    onValueChange = {
                        onEvent(OppositionCallDetailEvent.ChecklistTitleChanged(it))
                    },
                    label = { Text("Título *") },
                    placeholder = { Text("Ej.: DNI en vigor") },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    singleLine = true,
                    isError = form.errors.title != null,
                    supportingText = form.errors.title?.let { error ->
                        { Text(error) }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = form.description,
                    onValueChange = {
                        onEvent(OppositionCallDetailEvent.ChecklistDescriptionChanged(it))
                    },
                    label = { Text("Descripción (opcional)") },
                    placeholder = { Text("Ej.: copia y original, cita para la revisión…") },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Default
                    ),
                    minLines = 2,
                    maxLines = 4,
                    isError = form.errors.description != null,
                    supportingText = {
                        Text(
                            form.errors.description
                                ?: "${form.description.length}/" +
                                SaveCallChecklistUseCase.MAX_DESCRIPTION_LENGTH
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        text = "Tipo",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        ChecklistKind.entries.forEach { kind ->
                            FilterChip(
                                selected = form.kind == kind,
                                onClick = {
                                    onEvent(OppositionCallDetailEvent.ChecklistKindChanged(kind))
                                },
                                label = { Text(checklistKindLabel(kind)) }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    DateField(
                        label = "Fecha límite (opcional)",
                        value = form.dueDate,
                        placeholder = "Sin plazo",
                        enabled = true,
                        onClick = { showDatePicker = true },
                        onClear = {
                            onEvent(OppositionCallDetailEvent.ChecklistDueDateChanged(null))
                        }
                    )
                    if (form.errors.dueDate != null) {
                        Text(
                            text = form.errors.dueDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (callDate != null) {
                        Text(
                            text = "El plazo no puede ser posterior al " +
                                formatCallDateShort(callDate) + ".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Obligatorio",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Cuenta para el recordatorio de plazos próximos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = form.isRequired,
                        onCheckedChange = {
                            onEvent(OppositionCallDetailEvent.ChecklistRequiredChanged(it))
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onEvent(OppositionCallDetailEvent.SaveChecklistItem) },
                shape = ButtonShape
            ) {
                Text(if (form.isEditing) "Guardar" else "Añadir")
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(OppositionCallDetailEvent.CloseChecklistForm) }) {
                Text("Cancelar")
            }
        }
    )
}
