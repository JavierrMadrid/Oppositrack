package com.oppositrack.domain.model

import kotlin.time.Instant

/**
 * F-03 · Resultado de crear un simulacro completo.
 *
 * Un simulacro completo es un grupo de entrenamientos [TrainingType.TEST_SIMULATION],
 * uno por cada prueba física de la oposición, creados con la misma fecha y unidos
 * por [groupId]. No hay tabla de grupos: la agrupación vive en
 * [Training.simulationGroupId].
 *
 * @property groupId identificador generado al crear el simulacro.
 * @property title nombre del simulacro (se guarda como `description` de cada training).
 * @property scheduledDate fecha/hora del simulacro (idéntica en todas las pruebas).
 * @property oppositionId oposición de la que salen las pruebas.
 * @property tests pruebas físicas incluidas, en el orden devuelto por el catálogo.
 * @property trainings entrenamientos creados, en el mismo orden que [tests].
 */
data class FullSimulationGroup(
    val groupId: String,
    val title: String,
    val scheduledDate: Instant,
    val oppositionId: String,
    val tests: List<PhysicalTest>,
    val trainings: List<Training>
) {
    /** Número de pruebas del simulacro. */
    val total: Int
        get() = tests.size

    /** True cuando todas las pruebas del catálogo se convirtieron en entrenamientos. */
    val isComplete: Boolean
        get() = trainings.size == tests.size
}

/**
 * F-04 · Estado de una prueba dentro del resumen de un simulacro.
 *
 * - [hasResult] false → todavía no se ha registrado marca ([passed] y [resultValue] null).
 * - [hasResult] true y [passed] true → apto.
 * - [hasResult] true y [passed] false → suspendido.
 *
 * [testName] sale del título del entrenamiento (se creó con el nombre de la prueba
 * física); [resultValue] va en la unidad base de la prueba (segundos, repeticiones,
 * metros, puntos o centímetros).
 *
 * [trainingId] y [measurementUnit] son opcionales para no romper llamadas
 * existentes; [GetFullSimulationSummaryUseCase] los rellena en una sola carga
 * batch para que la presentación pueda enlazar cada prueba con su entrenamiento
 * y formatear el valor sin consultas adicionales.
 */
data class FullSimulationTestSummary(
    val testId: String?,
    val testName: String,
    val resultValue: Double? = null,
    val passed: Boolean? = null,
    val hasResult: Boolean = false,
    val trainingId: String? = null,
    val measurementUnit: TestUnit? = null
)

/**
 * F-04 · Resumen global de un simulacro completo.
 *
 * Solo cuenta aptos, suspendidos y pendientes. **No calcula baremo ni nota
 * global**: eso exige los cortes/coeficientes oficiales de la convocatoria, que
 * hoy no están modelados en `physical_tests`.
 *
 * Los contadores son propiedades derivadas de [tests] para que no puedan quedar
 * incoherentes con la lista.
 */
data class FullSimulationSummary(
    val groupId: String,
    val title: String,
    val scheduledDate: Instant,
    val tests: List<FullSimulationTestSummary>
) {
    /** Número total de pruebas del simulacro. */
    val total: Int
        get() = tests.size

    /** Pruebas con resultado registrado y superado. */
    val passedCount: Int
        get() = tests.count { it.hasResult && it.passed == true }

    /** Pruebas con resultado registrado y no superado. */
    val failedCount: Int
        get() = tests.count { it.hasResult && it.passed == false }

    /** Pruebas sin resultado registrado todavía. */
    val pendingCount: Int
        get() = tests.count { !it.hasResult }

    /** True cuando todas las pruebas tienen resultado. */
    val isCompleted: Boolean
        get() = tests.isNotEmpty() && pendingCount == 0

    /** True cuando todas las pruebas tienen resultado y se han superado. */
    val isAllPassed: Boolean
        get() = tests.isNotEmpty() && passedCount == tests.size
}
