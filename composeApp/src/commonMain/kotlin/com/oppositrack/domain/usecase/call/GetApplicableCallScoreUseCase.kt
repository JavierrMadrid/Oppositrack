package com.oppositrack.domain.usecase.call

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.ScoreGender
import com.oppositrack.domain.repository.CallScoringRepository
import com.oppositrack.domain.util.resolveScoreFor

/**
 * Resuelve el corte aplicable a una prueba, genero y edad (P-13, prepara P-14).
 *
 * Carga el baremo de la convocatoria y delega en [resolveScoreFor]: prioriza
 * el genero exacto sobre ALL y la banda de edad mas especifica. Si no hay
 * ninguna fila aplicable devuelve null; no inventa cortes.
 */
class GetApplicableCallScoreUseCase(
    private val callScoringRepository: CallScoringRepository
) : ParamsUseCase<GetApplicableCallScoreUseCase.Params, CallScore?>() {

    data class Params(
        val callId: String,
        val physicalTestId: String,
        val gender: ScoreGender,
        val age: Int? = null
    )

    override suspend fun execute(params: Params): Result<CallScore?> {
        val callId = params.callId.trim()
        if (callId.isEmpty()) {
            return invalid("No se pudo resolver el corte: convocatoria no valida")
        }

        val physicalTestId = params.physicalTestId.trim()
        if (physicalTestId.isEmpty()) {
            return invalid("No se pudo resolver el corte: prueba no valida")
        }

        return when (val result = callScoringRepository.getForCall(callId)) {
            is Result.Success -> Result.success(
                resolveScoreFor(
                    scores = result.data,
                    physicalTestId = physicalTestId,
                    gender = params.gender,
                    age = params.age
                )
            )
            is Result.Error -> Result.error(
                result.exception,
                result.message ?: "No se pudo cargar el baremo de la convocatoria"
            )
        }
    }

    private fun invalid(message: String): Result<CallScore?> =
        Result.error(IllegalArgumentException(message), message)
}
