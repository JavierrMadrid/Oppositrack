package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.TrainingRepository

/**
 * Borra un adjunto de sesión (P-17).
 *
 * La autorización real vive en la RLS: solo el uploader o el entrenador del
 * training pueden borrarlo. El caso de uso valida el id y delega; el
 * repositorio elimina primero la fila y después el objeto de Storage.
 */
class DeleteSessionMediaUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<DeleteSessionMediaUseCase.Params, Unit>() {

    data class Params(
        val attachmentId: String
    )

    override suspend fun execute(params: Params): Result<Unit> {
        if (params.attachmentId.isBlank()) {
            return Result.error(
                IllegalArgumentException("attachmentId vacío"),
                "No se pudo eliminar el adjunto: identificador no válido"
            )
        }

        return trainingRepository.deleteAttachment(params.attachmentId)
    }
}
