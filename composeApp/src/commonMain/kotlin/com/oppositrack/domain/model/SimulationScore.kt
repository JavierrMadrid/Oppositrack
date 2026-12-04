package com.oppositrack.domain.model

/**
 * P-14 · Desglose de una prueba dentro de la nota estimada de un simulacro.
 *
 * [points] solo tiene valor cuando la prueba esta [TestScoreStatus.SCORED]: hay
 * marca y baremo aplicable. Puede ser negativo si la marca queda por debajo del
 * corte; el corte son 0 puntos, no un minimo de cero.
 *
 * [rawDistanceToCut] es la distancia en unidades de la prueba (no en puntos):
 * para [TestUnit.TIME] es `corte - marca` (positivo = mas rapido que el corte);
 * para el resto, `marca - corte` (positivo = por encima del corte). Se rellena
 * tambien en el modo sin baremo usando el [PassingCriteria] de la prueba, para
 * que la UI pueda mostrar "te faltan X" sin inventar puntos.
 *
 * [trainingId] permite navegar al entrenamiento desde el resumen.
 */
data class TestScoreBreakdown(
    val physicalTestId: String,
    val trainingId: String? = null,
    val testName: String,
    val unit: TestUnit? = null,
    val rawValue: Double? = null,
    val cutValue: Double? = null,
    val coefficient: Double? = null,
    val maxPoints: Double? = null,
    val points: Double? = null,
    val passed: Boolean = false,
    val rawDistanceToCut: Double? = null,
    val isEliminatory: Boolean = false,
    val status: TestScoreStatus = TestScoreStatus.PENDING
) {
    /**
     * Puntos obtenidos sobre el maximo del baremo, si ambos existen.
     * Es la clave para elegir la prueba que mas penaliza cuando hay maximos.
     */
    val ratio: Double?
        get() {
            val max = maxPoints ?: return null
            val earned = points ?: return null
            if (max <= 0.0) return null
            return earned / max
        }
}

/**
 * Estado de una prueba dentro del simulacro:
 *
 * - [PENDING]: no hay marca registrada todavia.
 * - [UNSCORED]: hay marca, pero no hay baremo aplicable; solo se puede mostrar
 *   apto/no apto y la distancia al corte generico.
 * - [SCORED]: hay marca y baremo; [TestScoreBreakdown.points] esta calculado.
 *
 * Precedencia: PENDING por encima de UNSCORED. Una prueba sin marca esta
 * pendiente aunque tampoco exista baremo.
 */
enum class TestScoreStatus {
    SCORED,
    PENDING,
    UNSCORED
}

/**
 * P-14 · Nota estimada de un simulacro completo.
 *
 * [estimatedGrade] solo se publica cuando el simulacro esta completo (todas las
 * pruebas tienen marca) y todas tienen maximo de puntos en el baremo. No se
 * normaliza una nota parcial: con datos incompletos se muestran [totalPoints],
 * [deltaToCut] y [pointsMissing], que no dependen de un denominador inventado.
 *
 * [deltaToCut] se expresa en puntos: 0 es el corte, positivo esta por encima y
 * negativo por debajo. [pointsMissing] es `max(0, -totalPoints)`, es decir, los
 * puntos que faltan para llegar al corte (0 si ya se esta dentro).
 *
 * [hasScoring] es true cuando al menos una prueba tiene baremo aplicable. Si es
 * false, la UI debe caer al modo apto/no apto y [estimatedGrade] es null.
 *
 * [worstTest] es la prueba puntuada de menor contribucion: menor ratio
 * `points/maxPoints` cuando el baremo define maximo y, si no, menos puntos.
 *
 * [callId] y [callTitle] identifican la convocatoria cuyo baremo se ha usado;
 * son null cuando no hay convocatoria (modo sin baremo).
 */
data class SimulationScore(
    val estimatedGrade: Double? = null,
    val totalPoints: Double = 0.0,
    val totalMaxPoints: Double? = null,
    val deltaToCut: Double = 0.0,
    val pointsMissing: Double = 0.0,
    val worstTest: TestScoreBreakdown? = null,
    val tests: List<TestScoreBreakdown> = emptyList(),
    val hasScoring: Boolean = false,
    val pendingTests: Int = 0,
    val unscoredTests: Int = 0,
    val callId: String? = null,
    val callTitle: String? = null
) {
    /** True cuando todas las pruebas tienen marca registrada. */
    val isComplete: Boolean
        get() = tests.isNotEmpty() && pendingTests == 0

    /** Pruebas con resultado y superadas. */
    val passedCount: Int
        get() = tests.count { it.rawValue != null && it.passed }

    /** Pruebas con resultado y no superadas. */
    val failedCount: Int
        get() = tests.count { it.rawValue != null && !it.passed }
}
