package com.oppositrack.domain.model

import kotlin.time.Instant

/**
 * P-15 · Informe post-simulacro que firma el entrenador.
 *
 * Un informe pertenece a un simulacro completo ([simulationGroupId]) y a un
 * cliente. Nace en [SimulationReportStatus.DRAFT] con hasta dos prioridades
 * para las proximas dos semanas; el entrenador lo firma para que el cliente
 * pueda leerlo. [signedBy] es el entrenador que lo firmo y puede no coincidir
 * con [trainerId] si otro entrenador del mismo cliente lo firma.
 *
 * [callId] documenta la convocatoria cuyo baremo se uso para calcular las
 * prioridades; es null cuando el simulacro no tiene convocatoria o baremo.
 */
data class SimulationReport(
    val id: String,
    val simulationGroupId: String,
    val clientId: String,
    val trainerId: String,
    val callId: String? = null,
    val status: SimulationReportStatus = SimulationReportStatus.DRAFT,
    val priorities: List<SimulationPriority> = emptyList(),
    val createdAt: Instant,
    val signedAt: Instant? = null,
    val signedBy: String? = null
) {
    val isSigned: Boolean
        get() = status == SimulationReportStatus.SIGNED
}

/**
 * Estado del informe post-simulacro.
 *
 * - [DRAFT]: lo ve solo el entrenador que puede editarlo.
 * - [SIGNED]: el cliente ya puede leerlo y el entrenador puede convertir sus
 *   prioridades en entrenamientos.
 */
enum class SimulationReportStatus {
    DRAFT,
    SIGNED
}

/**
 * P-15 · Prioridad concreta para las proximas dos semanas.
 *
 * [targetValue] es un objetivo real (normalmente el corte de la prueba) y
 * queda null cuando no hay baremo ni criterio aplicable: no se inventan
 * marcas. [convertedTrainingId] apunta al entrenamiento creado al convertir la
 * prioridad; null mientras siga pendiente.
 */
data class SimulationPriority(
    val id: String,
    val reportId: String,
    val physicalTestId: String,
    val title: String,
    val reason: String,
    val suggestedAction: String,
    val targetValue: Double? = null,
    val sortOrder: Int,
    val convertedTrainingId: String? = null
) {
    val isConverted: Boolean
        get() = convertedTrainingId != null
}
