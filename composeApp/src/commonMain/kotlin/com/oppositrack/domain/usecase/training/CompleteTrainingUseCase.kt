package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PassingCriteria
import com.oppositrack.domain.model.TestResultInput
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.passes
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.repository.TrainingRepository

/**
 * Use case to mark a training as completed
 * Sets status to COMPLETED and records completion timestamp
 * For TEST_SIMULATION trainings, also records the test result
 */
class CompleteTrainingUseCase(
    private val trainingRepository: TrainingRepository,
    private val testResultRepository: TestResultRepository
) : ParamsUseCase<CompleteTrainingUseCase.Params, Training>() {

    data class Params(
        val trainingId: String,
        val testResult: TestResultInput? = null,
        val passingCriteria: PassingCriteria? = null,
        val notes: String? = null
    )

    override suspend fun execute(params: Params): Result<Training> {
        // Trainings without a result (FREE / TRAINER_ASSIGNED) just complete.
        if (params.testResult == null) {
            return trainingRepository.completeTraining(params.trainingId)
        }

        // Load the training first: if the result cannot be stored, the training
        // must stay pending so the user can retry instead of losing the result.
        val trainingResult = trainingRepository.getTrainingById(params.trainingId)
        if (trainingResult is Result.Error) {
            return trainingResult
        }
        val training = (trainingResult as Result.Success).data

        var recordedResultId: String? = null
        if (training.isTestSimulation && training.physicalTestId != null) {
            val passed = params.passingCriteria?.let { criteria ->
                params.testResult.passes(criteria)
            } ?: false

            val recordResult = testResultRepository.recordTestResult(
                clientId = training.clientId,
                physicalTestId = training.physicalTestId,
                trainingId = training.id,
                value = params.testResult.rawValue,
                passed = passed,
                notes = params.notes
            )

            if (recordResult is Result.Error) {
                return recordResult
            }
            recordedResultId = (recordResult as Result.Success).data.id
        }

        val completionResult = trainingRepository.completeTraining(params.trainingId)

        // Keep both operations consistent: if completion fails, remove the
        // result that was just stored so the user can retry cleanly.
        if (completionResult is Result.Error && recordedResultId != null) {
            testResultRepository.deleteTestResult(recordedResultId)
        }

        return completionResult
    }
}
