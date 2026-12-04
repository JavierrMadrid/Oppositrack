package com.oppositrack.domain.usecase.simulation

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.OppositionCall
import com.oppositrack.domain.model.PassingCriteria
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.ScoreGender
import com.oppositrack.domain.model.SimulationScore
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestScoreBreakdown
import com.oppositrack.domain.model.TestScoreStatus
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.getPassingCriteria
import com.oppositrack.domain.repository.CallScoringRepository
import com.oppositrack.domain.repository.OppositionCallRepository
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.util.resolveScoreFor
import kotlin.math.round
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * P-14 · Nota estimada y puntos que faltan de un simulacro completo.
 *
 * Carga los entrenamientos del grupo `simulationGroupId` del usuario en sesion,
 * sus resultados en lote y las pruebas fisicas implicadas. Si se indica
 * [Params.callId] usa ese baremo; si no, toma la primera convocatoria futura de
 * la oposicion del cliente. Sin convocatoria o sin filas de baremo aplicables,
 * cae al modo apto/no apto sin inventar puntos.
 *
 * Reglas de calculo (por prueba con baremo):
 *
 * - [TestUnit.TIME] (menor es mejor): `points = (cutValue - value) * coefficient`.
 * - Resto de unidades (mayor es mejor): `points = (value - cutValue) * coefficient`.
 * - Si el baremo define [CallScore.maxPoints], los puntos se recortan por
 *   arriba: `points = min(points, maxPoints)`. Los negativos se conservan.
 * - `estimatedGrade = sum(points) / sum(maxPoints) * 10`, redondeada a 1
 *   decimal y limitada a 0..10. **Solo se publica con el simulacro completo**
 *   (sin pendientes ni pruebas sin baremo) y con maximo en todas las pruebas:
 *   normalizar sobre datos parciales daria una nota que no existe.
 * - `deltaToCut = totalPoints`; `pointsMissing = max(0, -totalPoints)`.
 * - `worstTest` = menor ratio `points/maxPoints` cuando hay maximo; si no,
 *   menos puntos.
 *
 * Estados por prueba: sin marca -> [TestScoreStatus.PENDING]; con marca pero
 * sin baremo -> [TestScoreStatus.UNSCORED]; con marca y baremo ->
 * [TestScoreStatus.SCORED]. En el modo sin baremo, [rawDistanceToCut] se calcula
 * con el [PassingCriteria] existente (genero y tramo de edad) y [passed] sale
 * del [TestResult] ya registrado.
 *
 * Por defecto el calculo se hace sobre el usuario de la sesion. P-15 usa
 * [executeForUser] para calcular la nota de un cliente explicito al generar su
 * informe post-simulacro: el caso de uso llamador valida la relacion
 * entrenador-cliente y pasa el cliente ya resuelto. El calculo usa los datos
 * del cliente (oposicion, genero, edad y entrenamientos), no los del
 * entrenador.
 */
class GetSimulationScoreUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val trainingRepository: TrainingRepository,
    private val testResultRepository: TestResultRepository,
    private val oppositionRepository: OppositionRepository,
    private val oppositionCallRepository: OppositionCallRepository,
    private val callScoringRepository: CallScoringRepository
) : ParamsUseCase<GetSimulationScoreUseCase.Params, SimulationScore>() {

    data class Params(
        val simulationGroupId: String,
        val callId: String? = null
    )

    override suspend fun execute(params: Params): Result<SimulationScore> {
        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo cargar la nota: inicia sesion de nuevo"
            )
        } ?: return invalid("No se pudo cargar la nota: inicia sesion de nuevo")

        return executeForUser(
            simulationGroupId = params.simulationGroupId,
            user = user,
            callId = params.callId
        )
    }

    /**
     * P-15 · Calcula la nota de [user] sin resolver la sesion.
     *
     * Pensado para que un caso de uso que ya ha validado la relacion
     * entrenador-cliente (el informe post-simulacro) calcule la nota del
     * cliente. No valida permisos por si mismo.
     */
    suspend fun executeForUser(
        simulationGroupId: String,
        user: User,
        callId: String? = null
    ): Result<SimulationScore> {
        val groupId = simulationGroupId.trim()
        if (groupId.isEmpty()) {
            return invalid("El simulacro no es valido")
        }

        val trainings = when (
            val trainingsResult = trainingRepository.getTrainingsForClientBasic(user.id, null)
        ) {
            is Result.Success -> trainingsResult.data
            is Result.Error -> return Result.error(
                trainingsResult.exception,
                trainingsResult.message ?: "No se pudieron cargar los entrenamientos del simulacro"
            )
        }

        // Mismo orden estable que el resumen F-04: fecha, creacion e id.
        val groupTrainings = trainings
            .filter { it.simulationGroupId == groupId }
            .sortedWith(compareBy({ it.scheduledDate }, { it.createdAt }, { it.id }))

        if (groupTrainings.isEmpty()) {
            return invalid("No se encontro el simulacro")
        }

        val trainingIds = groupTrainings.map { it.id }
        val physicalTestIds = groupTrainings.mapNotNull { it.physicalTestId }.distinct()

        val resultsByTrainingId: Map<String, TestResult> = when (
            val resultsResult = testResultRepository.getTestResultsByTrainingIds(trainingIds)
        ) {
            is Result.Success -> resultsResult.data
                // La consulta llega ordenada por fecha ascendente; al indexar,
                // prevalece el resultado mas reciente de cada entrenamiento.
                .mapNotNull { result -> result.trainingId?.let { it to result } }
                .toMap()
            is Result.Error -> return Result.error(
                resultsResult.exception,
                resultsResult.message ?: "No se pudieron cargar los resultados del simulacro"
            )
        }

        val testsById: Map<String, PhysicalTest> = when (
            val testsResult = oppositionRepository.getPhysicalTestsByIds(physicalTestIds)
        ) {
            is Result.Success -> testsResult.data
            is Result.Error -> return Result.error(
                testsResult.exception,
                testsResult.message ?: "No se pudieron cargar las pruebas fisicas del simulacro"
            )
        }

        val callResolution = resolveCall(callId, user)
        if (callResolution is CallResolution.Error) {
            return Result.error(callResolution.exception, callResolution.message)
        }
        val call = (callResolution as CallResolution.Resolved).call

        val scores: List<CallScore> = if (call == null) {
            emptyList()
        } else {
            when (val scoresResult = callScoringRepository.getForCall(call.id)) {
                is Result.Success -> scoresResult.data
                is Result.Error -> return Result.error(
                    scoresResult.exception,
                    scoresResult.message ?: "No se pudo cargar el baremo de la convocatoria"
                )
            }
        }

        val scoreGender = when (user.gender) {
            Gender.MALE -> ScoreGender.MALE
            Gender.FEMALE -> ScoreGender.FEMALE
            null -> ScoreGender.ALL
        }

        val breakdowns = groupTrainings.map { training ->
            val result = resultsByTrainingId[training.id]
            val physicalTestId = training.physicalTestId
            val physicalTest = physicalTestId?.let { testsById[it] }
            val score = physicalTestId?.let {
                resolveScoreFor(
                    scores = scores,
                    physicalTestId = it,
                    gender = scoreGender,
                    age = user.age
                )
            }

            buildBreakdown(
                trainingId = training.id,
                physicalTestId = physicalTestId,
                testName = physicalTest?.name ?: training.title,
                physicalTest = physicalTest,
                result = result,
                score = score,
                user = user
            )
        }

        val scoredTests = breakdowns.filter {
            it.status == TestScoreStatus.SCORED && it.points != null
        }
        val hasScoring = breakdowns.any { it.coefficient != null }

        val totalPoints = roundTo(scoredTests.sumOf { it.points ?: 0.0 }, 2)
        val totalMaxPoints = if (
            scoredTests.isNotEmpty() && scoredTests.all { (it.maxPoints ?: 0.0) > 0.0 }
        ) {
            roundTo(scoredTests.sumOf { it.maxPoints!! }, 2)
        } else {
            null
        }

        val isFullyScored = breakdowns.isNotEmpty() &&
            breakdowns.all { it.status == TestScoreStatus.SCORED }
        val allHaveMaxPoints = breakdowns.all { (it.maxPoints ?: 0.0) > 0.0 }

        val estimatedGrade = if (
            hasScoring && isFullyScored && allHaveMaxPoints && (totalMaxPoints ?: 0.0) > 0.0
        ) {
            roundTo(
                (totalPoints / totalMaxPoints!! * 10.0).coerceIn(0.0, 10.0),
                1
            )
        } else {
            null
        }

        val worstTest = scoredTests.minWithOrNull(
            compareBy<TestScoreBreakdown> { it.ratio ?: it.points ?: 0.0 }
        )

        return Result.success(
            SimulationScore(
                estimatedGrade = estimatedGrade,
                totalPoints = totalPoints,
                totalMaxPoints = totalMaxPoints,
                deltaToCut = totalPoints,
                pointsMissing = roundTo(maxOf(0.0, -totalPoints), 2),
                worstTest = worstTest,
                tests = breakdowns,
                hasScoring = hasScoring,
                pendingTests = breakdowns.count { it.status == TestScoreStatus.PENDING },
                unscoredTests = breakdowns.count { it.status == TestScoreStatus.UNSCORED },
                callId = call?.id,
                callTitle = call?.title
            )
        )
    }

    private fun buildBreakdown(
        trainingId: String,
        physicalTestId: String?,
        testName: String,
        physicalTest: PhysicalTest?,
        result: TestResult?,
        score: CallScore?,
        user: User
    ): TestScoreBreakdown {
        val unit = physicalTest?.measurementUnit
        val passingCriteria = physicalTest?.let { test ->
            user.gender?.let { gender -> test.getPassingCriteria(gender, user.age) }
        }
        val fallbackCut = fallbackCut(passingCriteria, unit)

        val cutValue = score?.cutValue ?: fallbackCut
        val rawValue = result?.value
        val rawDistance = if (rawValue != null && cutValue != null) {
            rawDistanceToCut(rawValue, cutValue, unit)
        } else {
            null
        }

        val points = if (result != null && score != null) {
            val rawPoints = when (unit) {
                TestUnit.TIME -> (score.cutValue - result.value) * score.coefficient
                else -> (result.value - score.cutValue) * score.coefficient
            }
            val capped = score.maxPoints?.let { minOf(rawPoints, it) } ?: rawPoints
            roundTo(capped, 2)
        } else {
            null
        }

        val status = when {
            result == null -> TestScoreStatus.PENDING
            score == null -> TestScoreStatus.UNSCORED
            else -> TestScoreStatus.SCORED
        }

        return TestScoreBreakdown(
            physicalTestId = physicalTestId.orEmpty(),
            trainingId = trainingId,
            testName = testName,
            unit = unit,
            rawValue = rawValue,
            cutValue = cutValue,
            coefficient = score?.coefficient,
            maxPoints = score?.maxPoints,
            points = points,
            passed = result?.passed ?: false,
            rawDistanceToCut = rawDistance?.let { roundTo(it, 2) },
            isEliminatory = physicalTest?.isEliminatory ?: false,
            status = status
        )
    }

    /**
     * Resuelve la convocatoria de dos formas:
     * - [requestedCallId] explicito: debe existir; si no, es un error.
     * - sin id: primera convocatoria futura de la oposicion del cliente, o null
     *   (convocatoria desconocida u oposicion sin convocatorias) -> sin baremo.
     */
    private suspend fun resolveCall(
        requestedCallId: String?,
        user: User
    ): CallResolution {
        val explicitCallId = requestedCallId?.trim()
        if (!explicitCallId.isNullOrEmpty()) {
            return when (val callResult = oppositionCallRepository.getCallById(explicitCallId)) {
                is Result.Success -> callResult.data
                    ?.let { CallResolution.Resolved(it) }
                    ?: CallResolution.Error(
                        IllegalStateException("Call not found"),
                        "No se encontro la convocatoria solicitada"
                    )
                is Result.Error -> CallResolution.Error(
                    callResult.exception,
                    callResult.message ?: "No se pudo cargar la convocatoria"
                )
            }
        }

        val oppositionId = user.oppositionId
        if (oppositionId.isNullOrBlank()) {
            return CallResolution.Resolved(null)
        }

        val today = Clock.System.now()
            .toLocalDateTime(TimeZone.currentSystemDefault())
            .date

        return when (
            val callsResult = oppositionCallRepository.getUpcomingCalls(oppositionId, today)
        ) {
            is Result.Success -> CallResolution.Resolved(callsResult.data.firstOrNull())
            is Result.Error -> CallResolution.Error(
                callsResult.exception,
                callsResult.message ?: "No se pudieron cargar las convocatorias de la oposicion"
            )
        }
    }

    private fun fallbackCut(criteria: PassingCriteria?, unit: TestUnit?): Double? {
        if (criteria == null) return null
        return if (unit == TestUnit.TIME) {
            criteria.maxValue ?: criteria.minValue
        } else {
            criteria.minValue ?: criteria.maxValue
        }
    }

    private fun rawDistanceToCut(value: Double, cut: Double, unit: TestUnit?): Double =
        if (unit == TestUnit.TIME) cut - value else value - cut

    private fun roundTo(value: Double, decimals: Int): Double {
        val factor = if (decimals <= 0) 1.0 else MathFactors[decimals]
        return round(value * factor) / factor
    }

    private fun invalid(message: String): Result<SimulationScore> =
        Result.error(IllegalArgumentException(message), message)

    private sealed interface CallResolution {
        data class Resolved(val call: OppositionCall?) : CallResolution
        data class Error(val exception: Throwable, val message: String) : CallResolution
    }

    private companion object {
        /** Potencias de 10 sin `pow` para no depender de APIs JVM. */
        val MathFactors = doubleArrayOf(1.0, 10.0, 100.0, 1000.0)
    }
}
