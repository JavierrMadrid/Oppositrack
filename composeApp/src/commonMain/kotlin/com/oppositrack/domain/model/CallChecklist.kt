package com.oppositrack.domain.model

import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * Item del checklist de inscripcion de una convocatoria (P-16).
 *
 * El entrenador creador de la convocatoria define los documentos, tasas y
 * plazos que el cliente debe completar. El progreso es personal de cada
 * cliente y vive en [ChecklistItemProgress].
 *
 * [id] queda vacio en los items nuevos que aun no se han guardado. [kind]
 * clasifica el item para que la UI pueda agruparlo o pintar un icono;
 * [dueDate] es el plazo opcional y [isRequired] marca los que cuentan para el
 * recordatorio.
 */
data class CallChecklistItem(
    val id: String,
    val callId: String,
    val title: String,
    val description: String? = null,
    val kind: ChecklistKind = ChecklistKind.OTHER,
    val dueDate: LocalDate? = null,
    val isRequired: Boolean = true,
    val sortOrder: Int = 0
)

/**
 * Progreso de un cliente sobre un item del checklist.
 *
 * [item] es el item completo para que la UI pueda pintar la lista con una sola
 * carga. [done] es false cuando el cliente aun no ha tocado el item, aunque no
 * exista fila en la base. [doneAt] solo tiene valor cuando [done] es true.
 */
data class ChecklistItemProgress(
    val item: CallChecklistItem,
    val done: Boolean = false,
    val doneAt: Instant? = null
)

/**
 * Tipo de item del checklist de inscripcion.
 *
 * DOCUMENT (documentos), FEE (tasas), DEADLINE (plazos) y OTHER (cualquier
 * otro requisito). El valor se guarda como texto en la base.
 */
enum class ChecklistKind {
    DOCUMENT,
    FEE,
    DEADLINE,
    OTHER
}
