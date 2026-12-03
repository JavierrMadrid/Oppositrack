package com.oppositrack.domain.usecase.call

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.OppositionCall
import com.oppositrack.domain.repository.OppositionCallRepository
import kotlinx.datetime.LocalDate

/**
 * Crea una convocatoria en el calendario (F-05).
 *
 * Valida en el cliente lo mismo que la tabla exige como última barrera:
 * título de 1 a 120 caracteres, fechas de inscripción coherentes y URLs
 * http/https cuando se informa una fuente. El repositorio y la RLS se encargan
 * del resto (autoría y rol de entrenador).
 */
class CreateOppositionCallUseCase(
    private val repository: OppositionCallRepository
) : ParamsUseCase<CreateOppositionCallUseCase.Params, OppositionCall>() {

    data class Params(
        val oppositionId: String,
        val title: String,
        val callDate: LocalDate,
        val registrationStart: LocalDate? = null,
        val registrationEnd: LocalDate? = null,
        val sourceUrl: String? = null,
        val notes: String? = null,
        val createdBy: String
    )

    override suspend fun execute(params: Params): Result<OppositionCall> {
        if (params.oppositionId.isBlank()) {
            return invalid("No se pudo crear la convocatoria: oposición no válida")
        }

        if (params.createdBy.isBlank()) {
            return invalid("No se pudo crear la convocatoria: autor no válido")
        }

        val title = params.title.trim()
        if (title.isEmpty()) {
            return invalid("El título de la convocatoria es obligatorio")
        }
        if (title.length > MAX_TITLE_LENGTH) {
            return invalid("El título no puede superar los $MAX_TITLE_LENGTH caracteres")
        }

        if (
            params.registrationStart != null &&
            params.registrationEnd != null &&
            params.registrationEnd < params.registrationStart
        ) {
            return invalid("El fin de la inscripción no puede ser anterior al inicio")
        }

        val sourceUrl = params.sourceUrl?.trim()?.takeIf { it.isNotEmpty() }
        if (sourceUrl != null && !isHttpUrl(sourceUrl)) {
            return invalid("La fuente debe ser un enlace http o https válido")
        }

        val notes = params.notes?.trim()?.takeIf { it.isNotEmpty() }

        return repository.createCall(
            oppositionId = params.oppositionId,
            title = title,
            callDate = params.callDate,
            registrationStart = params.registrationStart,
            registrationEnd = params.registrationEnd,
            sourceUrl = sourceUrl,
            notes = notes,
            createdBy = params.createdBy
        )
    }

    private fun invalid(message: String): Result<OppositionCall> =
        Result.error(IllegalArgumentException(message), message)

    private fun isHttpUrl(url: String): Boolean {
        val prefix = when {
            url.startsWith("https://", ignoreCase = true) -> "https://"
            url.startsWith("http://", ignoreCase = true) -> "http://"
            else -> return false
        }

        val rest = url.substring(prefix.length)
        return rest.isNotEmpty() && !rest.startsWith("/")
    }

    companion object {
        const val MAX_TITLE_LENGTH = 120
    }
}
