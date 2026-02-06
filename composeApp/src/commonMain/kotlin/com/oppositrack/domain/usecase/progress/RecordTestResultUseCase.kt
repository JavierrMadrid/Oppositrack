package com.oppositrack.domain.usecase.progress

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.repository.TestResultRepository

/**
 * Use case to record a physical test result
 */
class RecordTestResultUseCase(
    private val testResultRepository: TestResultRepository
) : ParamsUseCase<RecordTestResultUseCase.Params, TestResult>() {

    data class Params(
        val clientId: String,
        val physicalTestId: String,
        val trainingId: String?,
        val value: Double,
        val passed: Boolean,
        val notes: String?
    )

    override suspend fun execute(params: Params): Result<TestResult> {
        // Validate value
        if (params.value < 0) {
            return Result.error(
                IllegalArgumentException("Valor no válido"),
                "El valor del resultado debe ser positivo"
            )
        }

        return testResultRepository.recordTestResult(
            clientId = params.clientId,
            physicalTestId = params.physicalTestId,
            trainingId = params.trainingId,
            value = params.value,
            passed = params.passed,
            notes = params.notes
        )
    }
}
