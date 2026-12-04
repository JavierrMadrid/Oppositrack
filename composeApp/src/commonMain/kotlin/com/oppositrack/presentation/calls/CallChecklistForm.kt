package com.oppositrack.presentation.calls

import com.oppositrack.domain.model.CallChecklistItem
import com.oppositrack.domain.model.ChecklistKind
import com.oppositrack.domain.usecase.call.SaveCallChecklistUseCase
import kotlinx.datetime.LocalDate

/**
 * Formulario de un item del checklist de inscripción (P-16).
 *
 * [itemId] se conserva tal cual del item que se edita: si está vacío el
 * guardado lo trata como item nuevo. [editingIndex] sitúa el item dentro del
 * borrador mientras se edita; nunca se envía al caso de uso.
 */
data class ChecklistItemForm(
    val editingIndex: Int? = null,
    val itemId: String = "",
    val title: String = "",
    val description: String = "",
    val kind: ChecklistKind = ChecklistKind.DOCUMENT,
    val dueDate: LocalDate? = null,
    val isRequired: Boolean = true,
    val errors: ChecklistItemErrors = ChecklistItemErrors()
) {
    val isEditing: Boolean get() = editingIndex != null
}

/** Errores inline del formulario de item. */
data class ChecklistItemErrors(
    val title: String? = null,
    val description: String? = null,
    val dueDate: String? = null
) {
    val hasErrors: Boolean
        get() = title != null || description != null || dueDate != null
}

/** Valores ya normalizados de un item válido. */
data class ChecklistItemValues(
    val title: String,
    val description: String?,
    val kind: ChecklistKind,
    val dueDate: LocalDate?,
    val isRequired: Boolean
)

/** Resultado de validar el formulario: valores si es válido y errores si no. */
data class ChecklistItemValidation(
    val values: ChecklistItemValues?,
    val errors: ChecklistItemErrors
) {
    val isValid: Boolean get() = values != null
}

/**
 * Valida un item del checklist antes de añadirlo al borrador.
 *
 * Replica las reglas de [SaveCallChecklistUseCase] para dar el error inline y
 * no esperar al guardado completo. [callDate] es la fecha de la convocatoria:
 * el plazo no puede quedar después de las pruebas.
 */
fun validateChecklistItem(
    form: ChecklistItemForm,
    callDate: LocalDate?
): ChecklistItemValidation {
    val title = form.title.trim()
    val description = form.description.trim().takeIf { it.isNotEmpty() }

    val titleError = when {
        title.isEmpty() -> "Escribe un título para el item"
        title.length > SaveCallChecklistUseCase.MAX_TITLE_LENGTH ->
            "El título no puede superar los " +
                SaveCallChecklistUseCase.MAX_TITLE_LENGTH + " caracteres"
        else -> null
    }

    val descriptionError = if (
        description != null &&
        description.length > SaveCallChecklistUseCase.MAX_DESCRIPTION_LENGTH
    ) {
        "La descripción no puede superar los " +
            SaveCallChecklistUseCase.MAX_DESCRIPTION_LENGTH + " caracteres"
    } else {
        null
    }

    val dueDateError = if (form.dueDate != null && callDate != null && form.dueDate > callDate) {
        "El plazo no puede ser posterior a la fecha de la convocatoria"
    } else {
        null
    }

    val errors = ChecklistItemErrors(
        title = titleError,
        description = descriptionError,
        dueDate = dueDateError
    )

    val values = if (errors.hasErrors) {
        null
    } else {
        ChecklistItemValues(
            title = title,
            description = description,
            kind = form.kind,
            dueDate = form.dueDate,
            isRequired = form.isRequired
        )
    }

    return ChecklistItemValidation(values = values, errors = errors)
}

/**
 * Construye el item de dominio conservando [id] (vacío si es nuevo) y el orden
 * que le toque en el borrador.
 */
fun ChecklistItemValues.toChecklistItem(
    callId: String,
    id: String,
    sortOrder: Int
): CallChecklistItem = CallChecklistItem(
    id = id,
    callId = callId,
    title = title,
    description = description,
    kind = kind,
    dueDate = dueDate,
    isRequired = isRequired,
    sortOrder = sortOrder
)

/** Formulario vacío listo para añadir un item. */
fun emptyChecklistItemForm(): ChecklistItemForm = ChecklistItemForm()

/** Formulario precargado con un item existente del borrador. */
fun checklistItemFormFor(item: CallChecklistItem, index: Int): ChecklistItemForm =
    ChecklistItemForm(
        editingIndex = index,
        itemId = item.id,
        title = item.title,
        description = item.description.orEmpty(),
        kind = item.kind,
        dueDate = item.dueDate,
        isRequired = item.isRequired
    )
