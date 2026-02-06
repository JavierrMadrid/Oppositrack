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
        println("=== CompleteTrainingUseCase START ===")
        println("TrainingId: ${params.trainingId}")
        println("TestResult: ${params.testResult}")
        println("PassingCriteria: ${params.passingCriteria}")
        println("Notes: ${params.notes}")

        // First, complete the training
        val completionResult = trainingRepository.completeTraining(params.trainingId)

        if (completionResult is Result.Error) {
            println("ERROR: Failed to complete training: ${completionResult.message}")
            return completionResult
        }

        val training = (completionResult as Result.Success).data
        println("Training completed successfully")
        println("Training.isTestSimulation: ${training.isTestSimulation}")
        println("Training.physicalTestId: ${training.physicalTestId}")
        println("Training.clientId: ${training.clientId}")

        // If this is a TEST_SIMULATION with a result, record it
        if (training.isTestSimulation && params.testResult != null && training.physicalTestId != null) {
            println("Recording test result...")

            // Calculate if the result passes the criteria
            val passed = params.passingCriteria?.let { criteria ->
                params.testResult.passes(criteria)
            } ?: false

            println("Result value: ${params.testResult.rawValue}")
            println("Passed: $passed")

            val testResultCreation = testResultRepository.recordTestResult(
                clientId = training.clientId,
                physicalTestId = training.physicalTestId,
                trainingId = training.id,
                value = params.testResult.rawValue,
                passed = passed,
                notes = params.notes
            )

            // Log error but don't fail the training completion if test result recording fails
            when (testResultCreation) {
                is Result.Success -> {
                    println("SUCCESS: Test result recorded with ID: ${testResultCreation.data.id}")
                }
                is Result.Error -> {
                    println("ERROR: Failed to record test result")
                    println("Error type: ${testResultCreation.error}")
                    println("Error message: ${testResultCreation.message}")
                }
            }
        } else {
            println("NOT recording test result:")
            println("  - isTestSimulation: ${training.isTestSimulation}")
            println("  - testResult != null: ${params.testResult != null}")
            println("  - physicalTestId != null: ${training.physicalTestId != null}")
        }

        println("=== CompleteTrainingUseCase END ===")
        return completionResult
    }
}
