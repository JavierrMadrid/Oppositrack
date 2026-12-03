package com.oppositrack.domain.usecase.simulation

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.FullSimulationGroup
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestsForOppositionUseCase
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
import kotlin.time.Instant
import kotlin.uuid.Uuid

/**
 * F-03 · Crea un **simulacro completo**: un entrenamiento [TrainingType.TEST_SIMULATION]
 * por cada prueba física de la oposición, todos con la misma fecha y unidos por un
 * `simulation_group_id` común.
 *
 * No existe tabla de grupos: el identificador se genera aquí
 * (`Uuid.random().toString()`, `kotlin.uuid.Uuid` es estable desde Kotlin 2.4) y se
 * guarda en cada entrenamiento. El resumen se resuelve filtrando por esa columna.
 *
 * Cada entrenamiento creado lleva:
 * - `title` = nombre de la prueba física.
 * - `description` = nombre del simulacro (el [Params.title] recibido).
 * - `physicalTestId` = id de la prueba.
 * - `simulationGroupId` = id del grupo.
 * - `exercises` vacío (la simulación se registra como resultado, no como ejercicios).
 *
 * **Riesgo de grupo parcial**: la creación es una secuencia de inserts sin
 * transacción (Postgrest no expone transacciones al cliente). Si un insert falla,
 * el caso de uso devuelve error con el número de pruebas ya creadas y **no hace
 * rollback**: esas filas quedan en la base con el mismo `simulation_group_id`. El
 * resumen (F-04) las mostrará como pendientes; el cliente debe poder reintentar o
 * borrarlas. Un RPC transaccional en Postgres sería la solución definitiva.
 */
class CreateFullSimulationUseCase(
    private val getPhysicalTestsForOpposition: GetPhysicalTestsForOppositionUseCase,
    private val createTraining: CreateTrainingUseCase
) : ParamsUseCase<CreateFullSimulationUseCase.Params, FullSimulationGroup>() {

    data class Params(
        val clientId: String,
        val trainerId: String? = null,
        val oppositionId: String,
        val title: String,
        val scheduledDate: Instant
    )

    override suspend fun execute(params: Params): Result<FullSimulationGroup> {
        val clientId = params.clientId.trim()
        val oppositionId = params.oppositionId.trim()
        val title = params.title.trim()

        if (clientId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("clientId requerido"),
                "No se ha identificado el cliente del simulacro"
            )
        }

        if (oppositionId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("oppositionId requerido"),
                "La oposición del simulacro no es válida"
            )
        }

        if (title.isEmpty()) {
            return Result.error(
                IllegalArgumentException("Título vacío"),
                "El simulacro debe tener un título"
            )
        }

        if (title.length > MAX_TITLE_LENGTH) {
            return Result.error(
                IllegalArgumentException("Título demasiado largo"),
                "El título del simulacro no puede superar los $MAX_TITLE_LENGTH caracteres"
            )
        }

        if (params.scheduledDate < MIN_SCHEDULED_DATE || params.scheduledDate > MAX_SCHEDULED_DATE) {
            return Result.error(
                IllegalArgumentException("Fecha fuera de rango"),
                "La fecha del simulacro no es válida"
            )
        }

        val testsResult = getPhysicalTestsForOpposition(oppositionId)
        val tests: List<PhysicalTest> = when (testsResult) {
            is Result.Success -> testsResult.data
            is Result.Error -> return Result.error(
                testsResult.exception,
                testsResult.message ?: "No se pudieron cargar las pruebas físicas de la oposición"
            )
        }

        if (tests.isEmpty()) {
            return Result.error(
                IllegalStateException("Opposition without physical tests"),
                "La oposición no tiene pruebas físicas configuradas"
            )
        }

        val groupId = Uuid.random().toString()
        val trainings = mutableListOf<Training>()

        for (test in tests) {
            val created = createTraining(
                CreateTrainingUseCase.Params(
                    clientId = clientId,
                    trainerId = params.trainerId,
                    groupId = null,
                    trainingType = TrainingType.TEST_SIMULATION,
                    title = test.name,
                    description = title,
                    physicalTestId = test.id,
                    scheduledDate = params.scheduledDate,
                    exercises = emptyList(),
                    simulationGroupId = groupId
                )
            )

            when (created) {
                is Result.Success -> trainings.add(created.data)
                is Result.Error -> {
                    val details = created.message?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
                    return Result.error(
                        created.exception,
                        "No se pudo crear el simulacro completo: " +
                            "${trainings.size} de ${tests.size} pruebas creadas$details"
                    )
                }
            }
        }

        return Result.success(
            FullSimulationGroup(
                groupId = groupId,
                title = title,
                scheduledDate = params.scheduledDate,
                oppositionId = oppositionId,
                tests = tests,
                trainings = trainings
            )
        )
    }

    private companion object {
        /** Coincide con el límite práctico del campo `title` en la UI. */
        const val MAX_TITLE_LENGTH = 100

        /**
         * Rango de fechas aceptado. Descarta valores corruptos sin impedir registrar
         * un simulacro pasado (el cliente puede apuntar una sesión ya realizada).
         */
        val MIN_SCHEDULED_DATE: Instant = Instant.parse("2000-01-01T00:00:00Z")
        val MAX_SCHEDULED_DATE: Instant = Instant.parse("2100-01-01T00:00:00Z")
    }
}
