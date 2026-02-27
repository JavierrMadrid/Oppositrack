package com.oppositrack.domain.usecase.trainer

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.repository.UserRepository

/**
 * Use case for a client to unlink themselves from their assigned trainer.
 *
 * After this operation:
 * - The client's trainer_id is set to NULL (no trainer assigned)
 * - All trainings previously assigned by the trainer have their trainer_id cleared,
 *   making them invisible to the trainer while keeping them accessible to the client
 *   (they become "self-owned" trainings)
 */
class UnlinkFromTrainerUseCase(
    private val userRepository: UserRepository,
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<UnlinkFromTrainerUseCase.Params, Unit>() {

    data class Params(
        val clientId: String,
        val trainerId: String
    )

    override suspend fun execute(params: Params): Result<Unit> {
        // 1. Clear trainer_id from all trainings assigned by this trainer to this client
        val clearResult = trainingRepository.clearTrainerFromClientTrainings(
            clientId = params.clientId,
            trainerId = params.trainerId
        )
        if (clearResult is Result.Error) {
            return Result.error(clearResult.exception, "Error al desvincular los entrenamientos")
        }

        // 2. Remove trainer from client's profile
        val unlinkResult = userRepository.updateTrainer(
            userId = params.clientId,
            trainerId = null
        )
        if (unlinkResult is Result.Error) {
            return Result.error(unlinkResult.exception, "Error al desvincular del entrenador")
        }

        return Result.success(Unit, "Te has desvinculado del entrenador correctamente")
    }
}
