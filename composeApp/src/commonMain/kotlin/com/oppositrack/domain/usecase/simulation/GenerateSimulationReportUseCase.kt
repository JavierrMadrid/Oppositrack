package com.oppositrack.domain.usecase.simulation

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.SimulationPriority
import com.oppositrack.domain.model.SimulationReport
import com.oppositrack.domain.model.SimulationReportStatus
import com.oppositrack.domain.model.TestScoreBreakdown
import com.oppositrack.domain.model.TestScoreStatus
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.SimulationReportRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.repository.UserRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.util.formatTestMark
import com.oppositrack.domain.util.isTrainerOfClient
import kotlin.math.abs
import kotlin.time.Clock

/**
 * P-15 · Genera el informe post-simulacro con hasta dos prioridades.
 *
 * Reglas:
 *  - la sesion debe ser de un entrenador y el simulacro debe pertenecer a un
 *    cliente suyo (entrenador personal o de alguno de sus grupos);
 *  - si el simulacro ya tiene informe, se devuelve tal cual: generar es
 *    idempotente y nunca duplica prioridades;
 *  - las prioridades salen de la nota P-14 del cliente. Se ordenan de peor a
 *    mejor: primero las pruebas puntuadas por debajo del corte y con menor
 *    ratio puntos/maxPoints, luego las que tienen marca pero no baremo y, por
 *    ultimo, las pendientes. Se toman como maximo dos;
 *  - con menos de dos pruebas puntuadas se completa con pruebas sin baremo o
 *    pendientes, sin inventar marcas ni puntos. [SimulationPriority.targetValue]
 *    solo se rellena con un corte real del baremo o del criterio de aprobado.
 *
 * El informe nace en DRAFT y no se firma solo: la firma es
 * [SignSimulationReportUseCase].
 */
class GenerateSimulationReportUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val simulationReportRepository: SimulationReportRepository,
    private val trainingRepository: TrainingRepository,
    private val userRepository: UserRepository,
    private val groupRepository: GroupRepository,
    private val getSimulationScoreUseCase: GetSimulationScoreUseCase
) : ParamsUseCase<GenerateSimulationReportUseCase.Params, SimulationReport>() {

    data class Params(val simulationGroupId: String)

    override suspend fun execute(params: Params): Result<SimulationReport> {
        val groupId = params.simulationGroupId.trim()
        if (groupId.isEmpty()) {
            return invalid("El simulacro no es válido")
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo generar el informe: inicia sesión de nuevo"
            )
        } ?: return invalid("No se pudo generar el informe: inicia sesión de nuevo")

        if (!user.isTrainer) {
            return invalid("Solo un entrenador puede generar el informe del simulacro")
        }

        // Idempotencia: un simulacro tiene como maximo un informe.
        when (val existingResult = simulationReportRepository.getForSimulation(groupId)) {
            is Result.Success -> existingResult.data?.let { existing ->
                if (!isClientOfTrainer(existing.clientId, user.id)) {
                    return invalid("No puedes generar un informe de un simulacro que no es de un cliente tuyo")
                }
                return Result.success(existing)
            }
            is Result.Error -> return Result.error(
                existingResult.exception,
                existingResult.message ?: "No se pudo comprobar si el informe ya existe"
            )
        }

        val trainings = when (
            val trainingsResult = trainingRepository.getTrainingsForSimulationGroup(groupId)
        ) {
            is Result.Success -> trainingsResult.data
            is Result.Error -> return Result.error(
                trainingsResult.exception,
                trainingsResult.message ?: "No se pudieron cargar los entrenamientos del simulacro"
            )
        }

        if (trainings.isEmpty()) {
            return invalid("No se encontró el simulacro")
        }

        val clientIds = trainings
            .map { it.clientId.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (clientIds.size != 1) {
            return invalid("El simulacro no pertenece a un único cliente")
        }
        val clientId = clientIds.single()

        if (!isClientOfTrainer(clientId, user.id)) {
            return invalid("No puedes generar un informe para un cliente que no es tuyo")
        }

        val client = when (val clientResult = userRepository.getUserById(clientId)) {
            is Result.Success -> clientResult.data
            is Result.Error -> return Result.error(
                clientResult.exception,
                clientResult.message ?: "No se pudo cargar el cliente del simulacro"
            )
        }

        val score = when (
            val scoreResult = getSimulationScoreUseCase.executeForUser(
                simulationGroupId = groupId,
                user = client
            )
        ) {
            is Result.Success -> scoreResult.data
            is Result.Error -> return Result.error(
                scoreResult.exception,
                scoreResult.message ?: "No se pudo calcular la nota del simulacro"
            )
        }

        val priorities = buildPriorities(score.tests)
        if (priorities.isEmpty()) {
            return invalid("El simulacro no tiene pruebas físicas para generar prioridades")
        }

        val report = SimulationReport(
            id = "",
            simulationGroupId = groupId,
            clientId = clientId,
            trainerId = user.id,
            callId = score.callId,
            status = SimulationReportStatus.DRAFT,
            priorities = priorities,
            createdAt = Clock.System.now()
        )

        return simulationReportRepository.create(report)
    }

    // =========================================================================
    // SELECCION Y TEXTOS
    // =========================================================================

    /**
     * Ordena las pruebas de peor a mejor y toma hasta dos.
     *
     * 1. Puntuadas: primero las que estan por debajo del corte y, dentro de
     *    cada grupo, menor ratio puntos/maxPoints o, si no hay maximo, menos
     *    puntos.
     * 2. Con marca pero sin baremo: primero las no superadas y con mayor
     *    distancia negativa al corte generico.
     * 3. Pendientes: sin marca, en el orden estable del simulacro.
     *
     * Se deduplica por prueba para no repetir la misma prioridad.
     */
    private fun buildPriorities(
        tests: List<TestScoreBreakdown>
    ): List<SimulationPriority> {
        val eligible = tests.filter { it.physicalTestId.isNotBlank() }

        val scored = eligible
            .filter { it.status == TestScoreStatus.SCORED && it.points != null }
            .sortedWith(
                compareBy<TestScoreBreakdown> {
                    if ((it.points ?: 0.0) < 0.0) 0 else 1
                }
                    .thenBy { it.ratio ?: it.points ?: 0.0 }
                    .thenBy { it.physicalTestId }
            )

        val unscored = eligible
            .filter { it.status == TestScoreStatus.UNSCORED && it.rawValue != null }
            .sortedWith(
                compareBy<TestScoreBreakdown> { if (it.passed) 1 else 0 }
                    .thenBy { it.rawDistanceToCut ?: Double.MAX_VALUE }
                    .thenBy { it.physicalTestId }
            )

        val pending = eligible.filter { it.status == TestScoreStatus.PENDING }

        return (scored + unscored + pending)
            .distinctBy { it.physicalTestId }
            .take(MAX_PRIORITIES)
            .mapIndexed { index, test ->
                SimulationPriority(
                    id = "",
                    reportId = "",
                    physicalTestId = test.physicalTestId,
                    title = "Mejorar " + test.testName,
                    reason = reasonFor(test),
                    suggestedAction = actionFor(test),
                    targetValue = test.cutValue,
                    sortOrder = index
                )
            }
    }

    private fun reasonFor(test: TestScoreBreakdown): String = when (test.status) {
        TestScoreStatus.SCORED -> {
            val points = test.points ?: 0.0
            val distance = test.rawDistanceToCut?.let { distanceText(test, it) }
            when {
                points < 0.0 && distance != null ->
                    "La marca está " + distance + " por debajo del corte y faltan " +
                        formatTestMark(abs(points), TestUnit.POINTS) + "."
                points < 0.0 ->
                    "Faltan " + formatTestMark(abs(points), TestUnit.POINTS) + " para el corte."
                distance != null ->
                    "La marca está " + distance + " por encima del corte y suma " +
                        formatTestMark(points, TestUnit.POINTS) + "."
                else -> "Suma " + formatTestMark(points, TestUnit.POINTS) + " en el simulacro."
            }
        }

        TestScoreStatus.UNSCORED -> {
            val distance = test.rawDistanceToCut
            when {
                distance == null -> "Sin baremo aplicable: no se pueden calcular puntos."
                distance < 0.0 ->
                    "Sin baremo: la marca está " +
                        formatTestMark(abs(distance), test.unit) + " por debajo del corte."
                else ->
                    "Sin baremo: la marca está " +
                        formatTestMark(distance, test.unit) + " por encima del corte."
            }
        }

        TestScoreStatus.PENDING -> {
            val cut = test.cutValue
            if (cut != null) {
                "Sin marca registrada en el simulacro; el corte es " +
                    formatTestMark(cut, test.unit) + "."
            } else {
                "Sin marca registrada en el simulacro."
            }
        }
    }

    private fun actionFor(test: TestScoreBreakdown): String {
        val objective = when (test.status) {
            TestScoreStatus.SCORED -> {
                val points = test.points ?: 0.0
                if (points < 0.0) {
                    "recuperar " + formatTestMark(abs(points), TestUnit.POINTS) +
                        " para alcanzar el corte"
                } else {
                    "consolidar la marca y mantener el margen sobre el corte"
                }
            }

            TestScoreStatus.UNSCORED -> {
                if (test.passed) {
                    "mejorar la marca manteniendo el corte"
                } else {
                    test.cutValue?.let { cut ->
                        "alcanzar el corte de " + formatTestMark(cut, test.unit)
                    } ?: "registrar una marca de referencia"
                }
            }

            TestScoreStatus.PENDING -> {
                test.cutValue?.let { cut ->
                    "registrar una marca de referencia y alcanzar el corte de " +
                        formatTestMark(cut, test.unit)
                } ?: "registrar una marca de referencia"
            }
        }

        return "Trabajo específico de " + test.testName + ": " + objective
    }

    private fun distanceText(test: TestScoreBreakdown, value: Double): String =
        formatTestMark(abs(value), test.unit)

    private suspend fun isClientOfTrainer(clientId: String, trainerId: String): Boolean =
        isTrainerOfClient(
            clientId = clientId,
            trainerId = trainerId,
            userRepository = userRepository,
            groupRepository = groupRepository
        )

    private fun invalid(message: String): Result<SimulationReport> =
        Result.error(IllegalArgumentException(message), message)

    private companion object {
        const val MAX_PRIORITIES = 2
    }
}
