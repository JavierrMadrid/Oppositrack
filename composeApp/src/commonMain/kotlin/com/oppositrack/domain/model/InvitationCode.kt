package com.oppositrack.domain.model

/**
 * Tipo de invitación según la longitud del código:
 * - 8 caracteres: vinculación con un entrenador.
 * - 6 caracteres: unión a un grupo.
 */
enum class InvitationKind {
    TRAINER,
    GROUP
}

fun invitationKindFor(code: String): InvitationKind? = when (code.trim().length) {
    8 -> InvitationKind.TRAINER
    6 -> InvitationKind.GROUP
    else -> null
}

/**
 * Normaliza lo que escribe el usuario: mayúsculas, sin espacios ni símbolos.
 */
fun normalizeInvitationCode(value: String): String = value
    .trim()
    .uppercase()
    .filter { it.isLetterOrDigit() }
    .take(8)
