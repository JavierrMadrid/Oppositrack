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
 * - sleepQuality, painLevel and energyLevel are null (not registered /
 *   cleared) or between 1 and 5 (P-04 · check-in de 3 toques).
 * - Every field can be cleared by passing null.
 */
class UpdateTrainingFeedbackUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<UpdateTrainingFeedbackUseCase.Params, Training>() {

    data class Params(
        val trainingId: String,
        val rpe: Int? = null,
        val sessionNotes: String? = null,
        val sleepQuality: Int? = null,
        val painLevel: Int? = null,
        val energyLevel: Int? = null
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

        params.sleepQuality?.let { value ->
            if (value !in MIN_CHECKIN..MAX_CHECKIN) {
                return Result.error(
                    IllegalArgumentException("sleepQuality fuera de rango"),
                    "El sueño debe estar entre 1 y 5"
                )
            }
        }

        params.painLevel?.let { value ->
            if (value !in MIN_CHECKIN..MAX_CHECKIN) {
                return Result.error(
                    IllegalArgumentException("painLevel fuera de rango"),
                    "El dolor debe estar entre 1 y 5"
                )
            }
        }

        params.energyLevel?.let { value ->
            if (value !in MIN_CHECKIN..MAX_CHECKIN) {
                return Result.error(
                    IllegalArgumentException("energyLevel fuera de rango"),
                    "La energía debe estar entre 1 y 5"
                )
            }
        }

        return trainingRepository.updateTrainingFeedback(
            trainingId = trainingId,
            rpe = rpe,
            sessionNotes = notes,
            sleepQuality = params.sleepQuality,
            painLevel = params.painLevel,
            energyLevel = params.energyLevel
        )
    }

    companion object {
        const val MIN_RPE = 1
        const val MAX_RPE = 10
        const val MAX_NOTES_LENGTH = 500
        const val MIN_CHECKIN = 1
        const val MAX_CHECKIN = 5
    }
}
