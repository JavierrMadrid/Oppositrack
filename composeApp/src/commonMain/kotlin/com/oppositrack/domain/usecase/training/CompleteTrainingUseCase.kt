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
        println("🔍 CompleteTrainingUseCase: Iniciando")
        println("   Training ID: ${params.trainingId}")
        println("   Test Result: ${params.testResult}")
        println("   Notes: ${params.notes}")

        // First, complete the training
        val completionResult = trainingRepository.completeTraining(params.trainingId)

        if (completionResult is Result.Error) {
            println("❌ Error al completar training: ${completionResult.message}")
            return completionResult
        }

        val training = (completionResult as Result.Success).data
        println("✅ Training completado: ${training.id}")
        println("   Es TEST_SIMULATION: ${training.isTestSimulation}")
        println("   Physical Test ID: ${training.physicalTestId}")

        // If this is a TEST_SIMULATION with a result, record it
        if (training.isTestSimulation && params.testResult != null && training.physicalTestId != null) {
            println("🔍 Guardando resultado del test...")

            // Calculate if the result passes the criteria
            val passed = params.passingCriteria?.let { criteria ->
                params.testResult.passes(criteria)
            } ?: false

            println("   Valor: ${params.testResult.rawValue}")
            println("   Aprobado: $passed")
            println("   Criterio: ${params.passingCriteria}")

            val testResultCreation = testResultRepository.recordTestResult(
                clientId = training.clientId,
                physicalTestId = training.physicalTestId,
                trainingId = training.id,
                value = params.testResult.rawValue,
                passed = passed,
                notes = params.notes
            )

            // Log error but don't fail the training completion if test result recording fails
            if (testResultCreation is Result.Error) {
                println("❌ Error al guardar resultado: ${testResultCreation.message}")
            } else {
                println("✅ Resultado guardado exitosamente")
            }
        } else {
            println("⚠️ No se guarda resultado:")
            println("   isTestSimulation: ${training.isTestSimulation}")
            println("   testResult != null: ${params.testResult != null}")
            println("   physicalTestId != null: ${training.physicalTestId != null}")
        }

        return completionResult
    }
}
