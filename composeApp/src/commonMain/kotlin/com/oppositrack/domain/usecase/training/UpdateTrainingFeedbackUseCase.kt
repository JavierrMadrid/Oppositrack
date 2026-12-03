package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.repository.TrainingRepository

/**
 * Use case to save the post-session feedback of a training (F-09).
 *
 * Rules:
 * - rpe is null (not registered / cleared) or between 1 and 10.
 * - sessionNotes is trimmed, limited to 500 characters and stored as null
 *   when blank.
 * - Both fields can be cleared by passing null.
 */
class UpdateTrainingFeedbackUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<UpdateTrainingFeedbackUseCase.Params, Training>() {

    data class Params(
        val trainingId: String,
        val rpe: Int? = null,
        val sessionNotes: String? = null
    )

    override suspend fun execute(params: Params): Result<Training> {
        val trainingId = params.trainingId.trim()
        if (trainingId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("trainingId requerido"),
                "El ID del entrenamiento es requerido"
            )
        }

        val rpe = params.rpe
        if (rpe != null && rpe !in MIN_RPE..MAX_RPE) {
            return Result.error(
                IllegalArgumentException("rpe fuera de rango"),
                "El RPE debe estar entre 1 y 10"
            )
        }

        val notes = params.sessionNotes
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

        if (notes != null && notes.length > MAX_NOTES_LENGTH) {
            return Result.error(
                IllegalArgumentException("sessionNotes demasiado largo"),
                "Las notas de sesión no pueden superar los $MAX_NOTES_LENGTH caracteres"
            )
        }

        return trainingRepository.updateTrainingFeedback(
            trainingId = trainingId,
            rpe = rpe,
            sessionNotes = notes
        )
    }

    companion object {
        const val MIN_RPE = 1
        const val MAX_RPE = 10
        const val MAX_NOTES_LENGTH = 500
    }
}
