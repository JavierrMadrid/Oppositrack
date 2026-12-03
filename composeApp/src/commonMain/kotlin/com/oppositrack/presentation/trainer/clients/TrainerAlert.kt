package com.oppositrack.presentation.trainer.clients

import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.User
import com.oppositrack.presentation.stats.deltaBetween
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Motivo de una alerta del panel del entrenador.
 *
 * Cada cliente recibe como mucho una alerta: si cumple varias reglas se
 * muestra la más relevante, para que la tarjeta no repita al mismo cliente.
 */
enum class TrainerAlertType {
    /** Sin entrenamientos completados en los últimos 7 días. */
    INACTIVE,

    /** Sin entrenamientos completados en los últimos 3 días, pero con historial. */
    STREAK_BROKEN,

    /** Los dos resultados más recientes de una misma prueba están suspensos. */
    TWO_FAILS,

    /** Los últimos 3 resultados de una prueba no mejoran su marca. */
    STAGNANT
}

/**
 * Urgencia con la que se presenta la alerta. No implica navegación distinta:
 * solo cambia el color del chip y el orden de la lista.
 */
enum class TrainerAlertSeverity {
    INFO,
    WARNING
}

/**
 * Alerta accionable de un cliente concreto.
 *
 * @param message texto corto orientado a la acción; el nombre del cliente se
 *   muestra aparte, así que no se repite dentro del mensaje.
 */
data class TrainerAlert(
    val clientId: String,
    val clientName: String,
    val type: TrainerAlertType,
    val message: String,
    val severity: TrainerAlertSeverity
)

/**
 * Reglas puras del panel de alertas (F-15).
 *
 * No consultan repositorios ni dependen de Compose: reciben los datos ya
 * cargados y una referencia de tiempo, lo que permite testearlas sin
 * corrutinas ni base de datos.
 *
 * Decisiones de negocio:
 * - Un cliente **nuevo** (sin actividad y con la cuenta creada hace menos de
 *   7 días) no se marca como inactivo: todavía no ha tenido tiempo de arrancar.
 * - La inactividad se mide desde la última actividad real del cliente
 *   (alta, sesión iniciada o completada), nunca desde la fecha en que el
 *   entrenador le asignó un entrenamiento, para no ocultar abandonos.
 * - Una sola alerta por cliente; prioridad TWO_FAILS > INACTIVE >
 *   STREAK_BROKEN > STAGNANT.
 */
object TrainerAlertRules {

    /** Días sin actividad tras los que el cliente se considera inactivo. */
    const val INACTIVE_AFTER_DAYS = 7

    /** Días sin completar un entrenamiento tras los que se rompe la racha. */
    const val STREAK_BROKEN_AFTER_DAYS = 3

    /** Número de resultados consecutivos que se miran para detectar estancamiento. */
    const val STAGNANT_WINDOW = 3

    /** Mejora mínima (2 %) para considerar que una marca se ha movido. */
    const val STAGNANT_TOLERANCE = 0.02

    /** Máximo de alertas visibles en la tarjeta antes de resumir el resto. */
    const val MAX_ALERTS_IN_CARD = 5

    private val TYPE_PRIORITY = mapOf(
        TrainerAlertType.TWO_FAILS to 3,
        TrainerAlertType.INACTIVE to 2,
        TrainerAlertType.STREAK_BROKEN to 1,
        TrainerAlertType.STAGNANT to 0
    )

    /**
     * Construye el panel completo: una alerta por cliente como máximo, ya
     * ordenado por severidad y relevancia. Devuelve también las que no caben
     * en la tarjeta para que la UI pueda resumirlas.
     */
    fun buildAlerts(
        clients: List<User>,
        trainingsByClient: Map<String, List<Training>>,
        resultsByClient: Map<String, List<TestResult>>,
        physicalTests: Map<String, PhysicalTest> = emptyMap(),
        now: Instant
    ): List<TrainerAlert> = clients
        .mapNotNull { client ->
            alertForClient(
                client = client,
                trainings = trainingsByClient[client.id].orEmpty(),
                results = resultsByClient[client.id].orEmpty(),
                physicalTests = physicalTests,
                now = now
            )
        }
        .sortedWith(alertComparator())

    /** Alerta más relevante del cliente, o `null` si no necesita atención. */
    fun alertForClient(
        client: User,
        trainings: List<Training>,
        results: List<TestResult>,
        physicalTests: Map<String, PhysicalTest> = emptyMap(),
        now: Instant
    ): TrainerAlert? = alertsForClient(client, trainings, results, physicalTests, now)
        .maxWithOrNull(
            compareBy<TrainerAlert> { severityRank(it.severity) }
                .thenBy { TYPE_PRIORITY[it.type] ?: 0 }
        )

    /**
     * Todas las reglas que cumple un cliente, sin ordenar. Se expone para
     * poder testear cada regla por separado.
     */
    fun alertsForClient(
        client: User,
        trainings: List<Training>,
        results: List<TestResult>,
        physicalTests: Map<String, PhysicalTest> = emptyMap(),
        now: Instant
    ): List<TrainerAlert> = buildList {
        inactiveAlert(client, trainings, now)?.let { add(it) }
        streakBrokenAlert(client, trainings, now)?.let { add(it) }
        twoFailsAlert(client, results, physicalTests)?.let { add(it) }
        stagnantAlert(client, results, physicalTests)?.let { add(it) }
    }

    // =========================================================================
    // REGLAS
    // =========================================================================

    /**
     * Regla 1 — inactivo: sin ningún entrenamiento completado en 7 días.
     *
     * La referencia es la última actividad real del cliente (alta, inicio o
     * fin de una sesión). Así un cliente recién registrado, o que acaba de
     * empezar a usar la app, no recibe la alerta el primer día.
     */
    fun inactiveAlert(
        client: User,
        trainings: List<Training>,
        now: Instant
    ): TrainerAlert? {
        val lastCompleted = lastCompletedAt(trainings)
        val lastActivity = lastActivityAt(client, trainings)

        if (lastActivity > now - INACTIVE_AFTER_DAYS.days) return null

        val message = if (lastCompleted == null) {
            "Aún no ha completado ningún entrenamiento"
        } else {
            val days = (now - lastCompleted).inWholeDays.coerceAtLeast(1L)
            "Lleva $days días sin completar un entrenamiento"
        }

        return TrainerAlert(
            clientId = client.id,
            clientName = client.name,
            type = TrainerAlertType.INACTIVE,
            message = message,
            severity = TrainerAlertSeverity.WARNING
        )
    }

    /**
     * Regla 2 — racha rota: con historial, lleva 3 días sin completar nada.
     * No aplica a clientes que nunca han completado un entrenamiento (esos
     * caen en INACTIVE pasado el umbral de 7 días).
     */
    fun streakBrokenAlert(
        client: User,
        trainings: List<Training>,
        now: Instant
    ): TrainerAlert? {
        val lastCompleted = lastCompletedAt(trainings) ?: return null
        val days = (now - lastCompleted).inWholeDays
        if (days < STREAK_BROKEN_AFTER_DAYS) return null

        return TrainerAlert(
            clientId = client.id,
            clientName = client.name,
            type = TrainerAlertType.STREAK_BROKEN,
            message = "Lleva $days días sin entrenar. Propónle una sesión corta",
            severity = TrainerAlertSeverity.INFO
        )
    }

    /**
     * Regla 3 — dos suspensos consecutivos: los dos últimos resultados de una
     * misma prueba están suspensos. Si hay varias pruebas en esa situación se
     * elige la del último resultado más reciente.
     */
    fun twoFailsAlert(
        client: User,
        results: List<TestResult>,
        physicalTests: Map<String, PhysicalTest>
    ): TrainerAlert? {
        val failingTestId = results
            .groupBy { it.physicalTestId }
            .mapNotNull { (testId, testResults) ->
                val recent = testResults.sortedByDescending { it.recordedDate }
                if (recent.size < 2) return@mapNotNull null
                if (recent[0].passed || recent[1].passed) return@mapNotNull null
                testId to recent[0].recordedDate
            }
            .maxByOrNull { it.second }
            ?.first
            ?: return null

        val testName = physicalTests[failingTestId]?.name

        return TrainerAlert(
            clientId = client.id,
            clientName = client.name,
            type = TrainerAlertType.TWO_FAILS,
            message = if (testName != null) {
                "Dos suspensos seguidos en «$testName»"
            } else {
                "Dos suspensos seguidos en una de sus pruebas"
            },
            severity = TrainerAlertSeverity.WARNING
        )
    }

    /**
     * Regla 4 (opcional) — marca estancada: los últimos 3 resultados de una
     * prueba no mejoran. Se compara el primero y el último de la ventana con
     * la tolerancia del 2 % y el sentido de la unidad (en tiempo, bajar es
     * mejorar). Si no se conoce la unidad de la prueba no se puede juzgar y
     * la regla no se aplica.
     */
    fun stagnantAlert(
        client: User,
        results: List<TestResult>,
        physicalTests: Map<String, PhysicalTest>
    ): TrainerAlert? {
        val stagnant = results
            .groupBy { it.physicalTestId }
            .mapNotNull { (testId, testResults) ->
                if (testResults.size < STAGNANT_WINDOW) return@mapNotNull null
                val unit = physicalTests[testId]?.measurementUnit ?: return@mapNotNull null

                val window = testResults
                    .sortedBy { it.recordedDate }
                    .takeLast(STAGNANT_WINDOW)
                val delta = deltaBetween(
                    previous = window.first().value,
                    current = window.last().value,
                    unit = unit,
                    tolerance = STAGNANT_TOLERANCE
                )
                if (delta.isImprovement) return@mapNotNull null

                testId to window.last().recordedDate
            }
            .maxByOrNull { it.second }
            ?: return null

        val testName = physicalTests[stagnant.first]?.name

        return TrainerAlert(
            clientId = client.id,
            clientName = client.name,
            type = TrainerAlertType.STAGNANT,
            message = if (testName != null) {
                "Su marca en «$testName» lleva $STAGNANT_WINDOW pruebas sin mejorar"
            } else {
                "Una de sus pruebas lleva $STAGNANT_WINDOW marcas sin mejorar"
            },
            severity = TrainerAlertSeverity.INFO
        )
    }

    // =========================================================================
    // UTILIDADES
    // =========================================================================

    private fun lastCompletedAt(trainings: List<Training>): Instant? = trainings
        .filter { it.status == TrainingStatus.COMPLETED }
        .mapNotNull { it.completedAt ?: it.updatedAt }
        .maxOrNull()

    private fun lastActivityAt(client: User, trainings: List<Training>): Instant {
        var last = client.createdAt
        trainings.forEach { training ->
            training.completedAt?.let { if (it > last) last = it }
            training.startedAt?.let { if (it > last) last = it }
            // Solo como respaldo cuando el dato de fin no vino relleno:
            // una edición posterior de la fila no significa actividad real.
            if (training.status == TrainingStatus.COMPLETED &&
                training.completedAt == null &&
                training.updatedAt > last
            ) {
                last = training.updatedAt
            }
        }
        return last
    }

    private fun severityRank(severity: TrainerAlertSeverity): Int = when (severity) {
        TrainerAlertSeverity.WARNING -> 1
        TrainerAlertSeverity.INFO -> 0
    }

    private fun alertComparator(): Comparator<TrainerAlert> =
        compareByDescending<TrainerAlert> { severityRank(it.severity) }
            .thenByDescending { TYPE_PRIORITY[it.type] ?: 0 }
            .thenBy { it.clientName.lowercase() }
}
