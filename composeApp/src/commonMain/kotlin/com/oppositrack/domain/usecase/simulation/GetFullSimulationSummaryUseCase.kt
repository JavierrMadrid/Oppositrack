package com.oppositrack.domain.usecase.simulation

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.FullSimulationSummary
import com.oppositrack.domain.model.FullSimulationTestSummary
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.repository.TrainingRepository

/**
 * F-04 · Resumen global de un simulacro completo.
 *
 * Carga los entrenamientos del cliente, filtra por `simulationGroupId == groupId` y
 * resuelve el resultado de cada uno con [TestResultRepository.getTestResultByTrainingId].
 * Un fallo al leer un resultado **no** invalida el resumen: esa prueba queda pendiente.
 *
 * Contrato de datos (sin consultas extra):
 * - `testName` = título del entrenamiento (se creó con el nombre de la prueba física).
 * - `testId` = `physicalTestId` del entrenamiento.
 * - `title` del resumen = `description` del primer entrenamiento (el nombre del
 *   simulacro); si está vacía, su título.
 *
 * **No calcula baremo ni nota global**: los cortes/coeficientes oficiales de la
 * convocatoria no están modelados. El resumen es aptos / suspendidos / pendientes
 * (ver [FullSimulationSummary]).
 *
 * Los resultados se piden en secuencia: el grupo tiene pocas pruebas (una por prueba
 * física de la oposición) y así se evita saturar Postgrest.
 */
class GetFullSimulationSummaryUseCase(
    private val trainingRepository: TrainingRepository,
    private val testResultRepository: TestResultRepository
) : ParamsUseCase<GetFullSimulationSummaryUseCase.Params, FullSimulationSummary>() {

    data class Params(
        val clientId: String,
        val groupId: String
    )

    override suspend fun execute(params: Params): Result<FullSimulationSummary> {
        val clientId = params.clientId.trim()
        val groupId = params.groupId.trim()

        if (clientId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("clientId requerido"),
                "No se ha identificado el cliente del simulacro"
            )
        }

        if (groupId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("groupId requerido"),
                "El simulacro no es válido"
            )
        }

        val trainingsResult = trainingRepository.getTrainingsForClient(clientId)
        val trainings = when (trainingsResult) {
            is Result.Success -> trainingsResult.data
            is Result.Error -> return Result.error(
                trainingsResult.exception,
                trainingsResult.message ?: "No se pudieron cargar los entrenamientos del simulacro"
            )
        }

        // Orden estable: fecha, luego momento de creación y, por último, id. Así las
        // pruebas aparecen en el mismo orden en que se creó el simulacro.
        val groupTrainings = trainings
            .filter { it.simulationGroupId == groupId }
            .sortedWith(compareBy({ it.scheduledDate }, { it.createdAt }, { it.id }))

        if (groupTrainings.isEmpty()) {
            return Result.error(
                IllegalStateException("Simulation group not found"),
                "No se encontró el simulacro"
            )
        }

        val testSummaries = groupTrainings.map { training ->
            val result = testResultRepository.getTestResultByTrainingId(training.id).getOrNull()
            FullSimulationTestSummary(
                testId = training.physicalTestId,
                testName = training.title,
                resultValue = result?.value,
                passed = result?.passed,
                hasResult = result != null
            )
        }

        val first = groupTrainings.first()
        val title = first.description?.takeIf { it.isNotBlank() } ?: first.title

        return Result.success(
            FullSimulationSummary(
                groupId = groupId,
                title = title,
                scheduledDate = first.scheduledDate,
                tests = testSummaries
            )
        )
    }
}
