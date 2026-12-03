package com.oppositrack.domain.model

import kotlin.time.Instant

/**
 * Motivo de una solicitud de ajuste (P-07).
 *
 * [label] es el texto corto en español que se usa en notificaciones y que la
 * UI puede reutilizar en el selector de motivo.
 */
enum class AdjustmentReason(val label: String) {
    CANT_TODAY("No puedo hoy"),
    PAIN("Me duele"),
    TOO_HARD("Me ha costado"),
    INCREASE_LOAD("Subir carga"),
    DATE_CHANGE("Cambio de fecha");

    companion object {
        /** Devuelve null si [raw] no es un motivo conocido. */
        fun fromRaw(raw: String): AdjustmentReason? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Estado de una solicitud de ajuste.
 *
 * PENDING: esperando respuesta del entrenador.
 * RESOLVED: el entrenador la ha aceptado o respondido.
 * DISMISSED: el entrenador la ha descartado.
 * CANCELLED: el cliente la retiró antes de que se resolviera.
 */
enum class AdjustmentStatus {
    PENDING,
    RESOLVED,
    DISMISSED,
    CANCELLED;

    val isTerminal: Boolean
        get() = this != PENDING

    companion object {
        /** Devuelve null si [raw] no es un estado conocido. */
        fun fromRaw(raw: String): AdjustmentStatus? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Solicitud de ajuste de un cliente a su entrenador (P-07).
 *
 * [trainingId] es opcional: la solicitud puede referirse a una sesión concreta
 * o ser general. [clientName] lo rellena la capa de datos al listar (en lote)
 * para que la cola del entrenador no tenga que resolver nombres uno a uno.
 * [resolvedAt] se escribe cuando la solicitud deja de estar PENDING.
 */
data class AdjustmentRequest(
    val id: String,
    val clientId: String,
    val trainerId: String,
    val trainingId: String? = null,
    val clientName: String? = null,
    val reason: AdjustmentReason,
    val message: String? = null,
    val status: AdjustmentStatus = AdjustmentStatus.PENDING,
    val resolutionNote: String? = null,
    val createdAt: Instant,
    val resolvedAt: Instant? = null
)
