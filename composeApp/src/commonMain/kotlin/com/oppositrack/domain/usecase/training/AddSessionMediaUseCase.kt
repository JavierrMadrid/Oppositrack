package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Attachment
import com.oppositrack.domain.model.AttachmentType
import com.oppositrack.domain.repository.TrainingRepository

/**
 * Sube una nota de voz o un vídeo corto a una sesión (P-17).
 *
 * Valida en dominio antes de tocar Storage:
 * - MIME de audio o vídeo (se ignoran parámetros tipo `; codecs=...`);
 * - tamaño máximo de 25 MB y contenido no vacío;
 * - duración 1..60 s cuando se conoce (null = desconocida).
 *
 * El tipo ([AttachmentType.AUDIO] o [AttachmentType.VIDEO]) se deduce del MIME.
 * La ruta, el bucket privado y la URL firmada los resuelve el repositorio.
 */
class AddSessionMediaUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<AddSessionMediaUseCase.Params, Attachment>() {

    data class Params(
        val trainingId: String,
        val uploadedBy: String,
        val fileName: String,
        val mimeType: String,
        val fileData: ByteArray,
        val durationSeconds: Int? = null
    )

    override suspend fun execute(params: Params): Result<Attachment> {
        if (params.trainingId.isBlank()) {
            return Result.error(
                IllegalArgumentException("trainingId vacío"),
                "No se pudo adjuntar el archivo: sesión no válida"
            )
        }

        if (params.uploadedBy.isBlank()) {
            return Result.error(
                IllegalArgumentException("uploadedBy vacío"),
                "No se pudo adjuntar el archivo: usuario no válido"
            )
        }

        if (params.fileName.isBlank()) {
            return Result.error(
                IllegalArgumentException("fileName vacío"),
                "El archivo no tiene nombre"
            )
        }

        if (params.fileData.isEmpty()) {
            return Result.error(
                IllegalArgumentException("Empty file"),
                "El archivo está vacío"
            )
        }

        if (params.fileData.size > MAX_SIZE_BYTES) {
            return Result.error(
                IllegalArgumentException("File too large"),
                "El archivo no puede superar los 25 MB"
            )
        }

        val mimeType = params.mimeType
            .substringBefore(';')
            .trim()
            .lowercase()

        val fileType = when {
            mimeType.startsWith("audio/") -> AttachmentType.AUDIO
            mimeType.startsWith("video/") -> AttachmentType.VIDEO
            else -> return Result.error(
                IllegalArgumentException("Unsupported mime type: $mimeType"),
                "Solo se pueden adjuntar notas de voz o vídeos"
            )
        }

        params.durationSeconds?.let { duration ->
            if (duration !in MIN_DURATION_SECONDS..MAX_DURATION_SECONDS) {
                return Result.error(
                    IllegalArgumentException("Invalid duration: $duration"),
                    "La duración debe estar entre 1 y 60 segundos"
                )
            }
        }

        return trainingRepository.addAttachment(
            trainingId = params.trainingId,
            uploadedBy = params.uploadedBy,
            fileName = params.fileName.trim(),
            fileData = params.fileData,
            fileType = fileType,
            mimeType = mimeType,
            durationSeconds = params.durationSeconds
        )
    }

    companion object {
        const val MAX_SIZE_BYTES: Long = 25L * 1024 * 1024
        const val MIN_DURATION_SECONDS: Int = 1
        const val MAX_DURATION_SECONDS: Int = 60
    }
}
