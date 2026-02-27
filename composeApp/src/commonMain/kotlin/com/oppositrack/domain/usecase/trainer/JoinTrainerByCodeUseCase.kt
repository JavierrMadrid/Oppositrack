package com.oppositrack.domain.usecase.trainer

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.UserRepository

/**
 * Use case for a client to join a trainer using the trainer's personal invitation code.
 *
 * The trainer's personal code is the first 8 characters of their UUID (case-insensitive).
 * Unlike the email-based invitation system, this code is not email-specific —
 * any client without a trainer can use it to become that trainer's client.
 *
 * Workflow:
 * 1. Validate the 8-character code
 * 2. Find trainer by UUID prefix (getTrainerByCode)
 * 3. Verify client doesn't already have a trainer
 * 4. Verify client is not the trainer themselves
 * 5. Link client to trainer (updateTrainer)
 */
class JoinTrainerByCodeUseCase(
    private val userRepository: UserRepository
) : ParamsUseCase<JoinTrainerByCodeUseCase.Params, Unit>() {

    data class Params(
        val clientId: String,
        val trainerCode: String
    )

    override suspend fun execute(params: Params): Result<Unit> {
        val code = params.trainerCode.trim()
        if (code.length != 8) {
            return Result.error(
                IllegalArgumentException("Code must be 8 characters"),
                "El código debe tener 8 caracteres"
            )
        }

        // Find trainer by their personal code (UUID prefix)
        val trainerResult = userRepository.getTrainerByCode(code)
        if (trainerResult is Result.Error) {
            return Result.error(
                trainerResult.exception,
                "Código de invitación no encontrado"
            )
        }
        val trainer = (trainerResult as Result.Success).data

        // Get client info to validate
        val clientResult = userRepository.getUserById(params.clientId)
        if (clientResult is Result.Success) {
            val client = clientResult.data
            if (client.trainerId != null) {
                return Result.error(
                    IllegalStateException("Client already has a trainer"),
                    "Ya tienes un entrenador asignado"
                )
            }
            if (client.id == trainer.id) {
                return Result.error(
                    IllegalArgumentException("Trainer cannot join themselves"),
                    "No puedes ser tu propio entrenador"
                )
            }
        }

        // Link client to trainer
        val updateResult = userRepository.updateTrainer(
            userId = params.clientId,
            trainerId = trainer.id
        )

        return if (updateResult is Result.Success) {
            Result.success(Unit, "¡Ahora eres cliente de ${trainer.name}!")
        } else {
            Result.error(
                (updateResult as Result.Error).exception,
                "Error al vincular con el entrenador"
            )
        }
    }
}
