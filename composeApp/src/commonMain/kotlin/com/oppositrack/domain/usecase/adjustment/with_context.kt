package com.oppositrack.domain.usecase.adjustment

import com.oppositrack.core.domain.NoParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.AdjustmentRequestContext
import com.oppositrack.domain.model.AdjustmentRequestWithContext
import com.oppositrack.domain.model.LastResultSummary
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.repository.AdjustmentRequestRepository
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.repository.UserRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime

/**
 * Cola de solicitudes PENDING del entrenador con el contexto necesario para
 * decidir sin salir de la pantalla (P-11).
 *
 * Carga en lote por cliente, nunca por solicitud:
 * 1. Solicitudes PENDING del entrenador (una consulta).
 * 2. Perfiles de los clientes implicados: fecha de examen y oposición
 *    ([UserRepository.getUsersByIds]).
 * 3. Todos los entrenamientos de esos clientes
 *    ([TrainingRepository.getTrainingsForClients]): ventana de 14 días y
 *    título/fecha de la sesión ancla.
 * 4. Resultados de esos clientes ([TestResultRepository.getTestResultsForClients]).
 * 5. Catálogo de las pruebas físicas de las últimas marcas
 *    ([OppositionRepository.getPhysicalTestsByIds]).
 *
 * La ventana de adherencia es [hoy-13, hoy] en Europe/Madrid, ambos inclusive.
 * [clock] es inyectable para tests deterministas; en producción usa el reloj
 * del sistema.
 */
class GetPendingAdjustmentsWithContextUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val adjustmentRequestRepository: AdjustmentRequestRepository,
    private val trainingRepository: TrainingRepository,
    private val testResultRepository: TestResultRepository,
    private val userRepository: UserRepository,
    private val oppositionRepository: OppositionRepository,
    private val clock: Clock = Clock.System
) : NoParamsUseCase<List<AdjustmentRequestWithContext>>() {

    override suspend fun execute(): Result<List<AdjustmentRequestWithContext>> {
        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo cargar la cola: inicia sesión de nuevo"
            )
        } ?: return Result.error(
            IllegalStateException("Sin sesión"),
            "No se pudo cargar la cola: inicia sesión de nuevo"
        )

        if (!user.isTrainer) {
            return Result.error(
                IllegalArgumentException("El usuario actual no es entrenador"),
                "Solo un entrenador puede ver la cola de ajustes"
            )
        }

        val requests = when (
            val result = adjustmentRequestRepository.getPendingForTrainer(user.id)
        ) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(
                result.exception,
                result.message ?: "No se pudo cargar la cola de ajustes"
            )
        }

        if (requests.isEmpty()) {
            return Result.success(emptyList())
        }

        val clientIds = requests.map { it.clientId }.distinct()

        val usersById = when (val result = userRepository.getUsersByIds(clientIds)) {
            is Result.Success -> result.data.associateBy { it.id }
            is Result.Error -> return Result.error(
                result.exception,
                CONTEXT_ERROR
            )
        }

        val trainings = when (
            val result = trainingRepository.getTrainingsForClients(clientIds)
        ) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(
                result.exception,
                CONTEXT_ERROR
            )
        }
        val trainingsById = trainings.associateBy { it.id }
        val trainingsByClient = trainings.groupBy { it.clientId }

        val resultsByClient = when (
            val result = testResultRepository.getTestResultsForClients(clientIds)
        ) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(
                result.exception,
                CONTEXT_ERROR
            )
        }

        // Última marca por cliente: una sola pasada sobre los resultados ya
        // agrupados por la capa de datos.
        val latestResultByClient: Map<String, TestResult> = resultsByClient
            .mapValues { (_, results) -> results.maxByOrNull { it.recordedDate } }
            .mapNotNull { (clientId, result) -> result?.let { clientId to it } }
            .toMap()

        val physicalTestIds = latestResultByClient.values
            .map { it.physicalTestId }
            .distinct()

        val physicalTestsById: Map<String, PhysicalTest> = if (physicalTestIds.isEmpty()) {
            emptyMap()
        } else {
            when (val result = oppositionRepository.getPhysicalTestsByIds(physicalTestIds)) {
                is Result.Success -> result.data
                is Result.Error -> return Result.error(
                    result.exception,
                    CONTEXT_ERROR
                )
            }
        }

        val today = clock.now().toLocalDateTime(APP_TIME_ZONE).date
        val windowStart = LocalDate.fromEpochDays(today.toEpochDays() - WINDOW_DAYS + 1)

        val items = requests.map { request ->
            val clientTrainings = trainingsByClient[request.clientId].orEmpty()
            val inWindow = clientTrainings.filter { training ->
                training.trainingType != TrainingType.NOTE &&
                    training.status != TrainingStatus.CANCELLED &&
                    training.isWithinWindow(windowStart, today)
            }
            val completed = inWindow.count { it.status == TrainingStatus.COMPLETED }
            val scheduled = inWindow.size

            val adherencePercent = if (scheduled == 0) {
                null
            } else {
                ((completed.toDouble() / scheduled) * 100).roundToInt()
            }

            val rpes = inWindow
                .filter { it.status == TrainingStatus.COMPLETED }
                .mapNotNull { it.rpe }
            val averageRpe = if (rpes.isEmpty()) {
                null
            } else {
                (rpes.average() * 10).roundToInt() / 10.0
            }

            val client = usersById[request.clientId]
            val daysToExam = client?.examDate?.let { examDate ->
                (examDate.toEpochDays() - today.toEpochDays()).toInt()
            }

            val anchorTraining = request.trainingId?.let { trainingsById[it] }
            val lastResult = latestResultByClient[request.clientId]?.let { result ->
                physicalTestsById[result.physicalTestId]?.let { test ->
                    LastResultSummary(
                        physicalTestName = test.name,
                        value = result.value,
                        unit = test.measurementUnit,
                        passed = result.passed,
                        recordedDate = result.recordedDate
                    )
                }
            }

            AdjustmentRequestWithContext(
                request = request,
                context = AdjustmentRequestContext(
                    adherencePercent = adherencePercent,
                    averageRpe = averageRpe,
                    lastResult = lastResult,
                    daysToExam = daysToExam,
                    trainingTitle = anchorTraining?.title,
                    trainingDate = anchorTraining?.scheduledDate,
                    completedTrainings14d = completed,
                    scheduledTrainings14d = scheduled
                )
            )
        }

        return Result.success(items.sortedByDescending { it.request.createdAt })
    }

    private fun Training.isWithinWindow(windowStart: LocalDate, today: LocalDate): Boolean {
        val date = scheduledDate.toLocalDateTime(APP_TIME_ZONE).date
        return date >= windowStart && date <= today
    }

    private companion object {
        /** Días de la ventana de adherencia, hoy inclusive. */
        const val WINDOW_DAYS = 14L

        const val CONTEXT_ERROR = "No se pudo cargar el contexto de las solicitudes"
    }
}
