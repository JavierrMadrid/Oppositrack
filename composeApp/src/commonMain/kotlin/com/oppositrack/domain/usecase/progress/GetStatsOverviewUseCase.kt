package com.oppositrack.domain.usecase.progress

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TestProgress
import com.oppositrack.domain.model.TestProgressOverview
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.repository.UserRepository
import com.oppositrack.domain.util.ProgressCalculator
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.time.Clock

/**
 * Obtiene el progreso de todas las pruebas de una oposición y todos los
 * resultados del cliente con un número fijo de consultas (usuario + catálogo +
 * resultados), en lugar de una consulta por prueba.
 *
 * El resultado incluye `resultsByTestId` para que la presentación pueda pintar
 * gráficas históricas sin volver a consultar cada prueba.
 *
 * La semántica de cada [TestProgress] es la del cálculo de progreso original:
 * - [TestProgress.currentValue] = último resultado por fecha.
 * - [TestProgress.bestValue] y [TestProgress.trend] según la unidad de medida.
 * - [TestProgress.totalAttempts] = número de resultados.
 * - [TestProgress.passingThreshold] según el género del cliente; si no está
 *   configurado o la prueba no tiene criterios, queda null.
 *
 * Si falla la lectura del usuario se continúa con género null (igual que el
 * caso de uso antiguo). Si falla la lectura de resultados se devuelve error.
 */
class GetStatsOverviewUseCase(
    private val testResultRepository: TestResultRepository,
    private val oppositionRepository: OppositionRepository,
    private val userRepository: UserRepository
) : ParamsUseCase<GetStatsOverviewUseCase.Params, TestProgressOverview>() {

    data class Params(
        val clientId: String,
        val oppositionId: String
    )

    override suspend fun execute(params: Params): Result<TestProgressOverview> {
        if (params.clientId.isBlank() || params.oppositionId.isBlank()) {
            return Result.error(
                IllegalArgumentException("clientId y oppositionId requeridos"),
                "No se ha podido identificar al cliente o su oposición"
            )
        }

        return coroutineScope {
            val userGenderDeferred = async {
                userRepository.getUserById(params.clientId).getOrNull()?.gender
            }
            val testsDeferred = async {
                oppositionRepository.getPhysicalTestsForOpposition(params.oppositionId)
            }
            val resultsDeferred = async {
                testResultRepository.getTestResultsForClient(params.clientId)
            }

            // El género es opcional: un fallo no invalida las estadísticas.
            val userGender = userGenderDeferred.await()

            val tests = when (val testsResult = testsDeferred.await()) {
                is Result.Success -> testsResult.data
                is Result.Error -> return@coroutineScope Result.error(
                    testsResult.exception,
                    testsResult.message ?: "Error al cargar las pruebas físicas"
                )
            }

            val results = when (val resultsResult = resultsDeferred.await()) {
                is Result.Success -> resultsResult.data
                is Result.Error -> return@coroutineScope Result.error(
                    resultsResult.exception,
                    resultsResult.message ?: "Error al cargar los resultados del cliente"
                )
            }

            // Solo interesan los resultados de las pruebas de la oposición actual:
            // el histórico de una oposición anterior no debe contaminar las
            // gráficas ni los contadores de esta pantalla.
            val oppositionTestIds = tests.map { it.id }.toSet()

            // Agrupamos una sola vez y ordenamos cada serie de más antigua a más
            // reciente para que la regresión y el "último valor" sean estables.
            val resultsByTestId = results
                .filter { it.physicalTestId in oppositionTestIds }
                .groupBy { it.physicalTestId }
                .mapValues { (_, testResults) -> testResults.sortedBy { it.recordedDate } }

            val progress = tests.mapNotNull { test ->
                val testResults = resultsByTestId[test.id] ?: return@mapNotNull null
                test.toProgress(testResults, userGender)
            }

            Result.success(
                TestProgressOverview(
                    progress = progress,
                    resultsByTestId = resultsByTestId
                )
            )
        }
    }

    private fun PhysicalTest.toProgress(
        results: List<TestResult>,
        gender: Gender?
    ): TestProgress {
        val statistics = ProgressCalculator.calculateStatistics(
            results = results,
            measurementUnit = measurementUnit,
            lastUpdated = Clock.System.now()
        )

        return TestProgress(
            testId = id,
            testName = name,
            measurementUnit = measurementUnit,
            currentValue = results.last().value,
            bestValue = statistics.bestValue,
            totalAttempts = statistics.totalTests,
            trend = statistics.trend,
            passingThreshold = passingThresholdFor(gender)
        )
    }

    private fun PhysicalTest.passingThresholdFor(gender: Gender?): Double? = when (gender) {
        Gender.MALE -> passingCriteriaMale?.minValue ?: passingCriteriaMale?.maxValue
        Gender.FEMALE -> passingCriteriaFemale?.minValue ?: passingCriteriaFemale?.maxValue
        null -> null
    }
}
