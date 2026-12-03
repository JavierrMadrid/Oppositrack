package com.oppositrack.domain.usecase.simulation

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.FullSimulationSummary
import com.oppositrack.domain.model.FullSimulationTestSummary
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.repository.TrainingRepository

/**
 * F-04 · Resumen global de un simulacro completo.
 *
 * Carga los entrenamientos básicos del cliente (sin ejercicios ni comentarios),
 * filtra por `simulationGroupId == groupId` y resuelve los resultados y las
 * unidades de medida con **dos consultas batch**:
 *
 * 1. [TestResultRepository.getTestResultsByTrainingIds] para todos los
 *    entrenamientos del grupo.
 * 2. [OppositionRepository.getPhysicalTestsByIds] para las pruebas físicas
 *    implicadas, de donde sale [FullSimulationTestSummary.measurementUnit].
 *
 * Antes se hacía una consulta por entrenamiento para el resultado y otra para la
 * prueba física; ahora el número de consultas no depende del tamaño del grupo.
 *
 * Un fallo al leer los resultados **no** invalida el resumen: todas las pruebas
 * quedan pendientes. Un fallo al leer las pruebas físicas deja
 * [FullSimulationTestSummary.measurementUnit] a null, pero mantiene el resto.
 *
 * Contrato de datos:
 * - `testName` = título del entrenamiento (se creó con el nombre de la prueba física).
 * - `testId` = `physicalTestId` del entrenamiento.
 * - `trainingId` = id del entrenamiento, para navegar al detalle.
 * - `title` del resumen = `description` del primer entrenamiento (el nombre del
 *   simulacro); si está vacía, su título.
 *
 * **No calcula baremo ni nota global**: los cortes/coeficientes oficiales de la
 * convocatoria no están modelados. El resumen es aptos / suspendidos / pendientes
 * (ver [FullSimulationSummary]).
 */
class GetFullSimulationSummaryUseCase(
    private val trainingRepository: TrainingRepository,
    private val testResultRepository: TestResultRepository,
    private val oppositionRepository: OppositionRepository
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

        val trainingsResult = trainingRepository.getTrainingsForClientBasic(clientId, null)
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

        val trainingIds = groupTrainings.map { it.id }
        val physicalTestIds = groupTrainings.mapNotNull { it.physicalTestId }.distinct()

        // Un fallo en cualquiera de las dos cargas no invalida el resumen: los
        // resultados ausentes se tratan como pendientes y las unidades como null.
        val resultsByTrainingId: Map<String, TestResult> =
            testResultRepository.getTestResultsByTrainingIds(trainingIds)
                .getOrNull()
                .orEmpty()
                // Orden ascendente + toMap → prevalece el resultado más reciente.
                .mapNotNull { result ->
                    result.trainingId?.let { trainingId -> trainingId to result }
                }
                .toMap()

        val testsById = oppositionRepository.getPhysicalTestsByIds(physicalTestIds)
            .getOrNull()
            .orEmpty()

        val testSummaries = groupTrainings.map { training ->
            val result = resultsByTrainingId[training.id]
            val physicalTest = training.physicalTestId?.let { testsById[it] }

            FullSimulationTestSummary(
                testId = training.physicalTestId,
                testName = training.title,
                resultValue = result?.value,
                passed = result?.passed,
                hasResult = result != null,
                trainingId = training.id,
                measurementUnit = physicalTest?.measurementUnit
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
