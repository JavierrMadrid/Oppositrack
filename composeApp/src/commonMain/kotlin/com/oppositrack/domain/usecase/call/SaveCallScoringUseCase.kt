package com.oppositrack.domain.usecase.call

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.ScoreGender
import com.oppositrack.domain.repository.CallScoringRepository
import com.oppositrack.domain.repository.OppositionCallRepository
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Reemplaza el baremo de una convocatoria (P-13).
 *
 * Solo el entrenador creador de la convocatoria puede guardarlo. Antes de
 * escribir se valida, en este orden:
 *   - sesion de entrenador y autoria de la convocatoria;
 *   - como maximo [MAX_ROWS] filas;
 *   - que cada prueba pertenezca a la oposicion de la convocatoria;
 *   - genero valido, banda de edad coherente, corte y coeficiente no
 *     negativos y max_points > 0 cuando existe;
 *   - sin duplicados por (prueba, genero, ageMin, ageMax).
 *
 * El reemplazo es completo: se borran las filas anteriores y se insertan las
 * nuevas en lote. El caso de uso no accede a la base directamente; RLS vuelve
 * a comprobar la autoria.
 */
class SaveCallScoringUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val oppositionCallRepository: OppositionCallRepository,
    private val oppositionRepository: OppositionRepository,
    private val callScoringRepository: CallScoringRepository
) : ParamsUseCase<SaveCallScoringUseCase.Params, List<CallScore>>() {

    data class Params(
        val callId: String,
        val scores: List<CallScore>
    )

    override suspend fun execute(params: Params): Result<List<CallScore>> {
        val callId = params.callId.trim()
        if (callId.isEmpty()) {
            return invalid("No se pudo guardar el baremo: convocatoria no valida")
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo guardar el baremo: inicia sesion de nuevo"
            )
        } ?: return invalid("No se pudo guardar el baremo: inicia sesion de nuevo")

        if (!user.isTrainer) {
            return invalid("Solo un entrenador puede configurar el baremo")
        }

        val call = when (val result = oppositionCallRepository.getCallById(callId)) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(
                result.exception,
                result.message ?: "No se pudo cargar la convocatoria"
            )
        } ?: return invalid("La convocatoria no existe o no esta disponible")

        if (call.createdBy != user.id) {
            return invalid("Solo el entrenador creador puede configurar el baremo de esta convocatoria")
        }

        if (params.scores.size > MAX_ROWS) {
            return invalid("El baremo no puede superar las $MAX_ROWS filas")
        }

        val tests = when (
            val result = oppositionRepository.getPhysicalTestsForOpposition(call.oppositionId)
        ) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(
                result.exception,
                result.message ?: "No se pudieron cargar las pruebas de la oposicion"
            )
        }
        val allowedTestIds = tests.mapTo(mutableSetOf()) { it.id }

        val seen = mutableSetOf<ScoreKey>()
        val normalized = ArrayList<CallScore>(params.scores.size)

        for ((index, score) in params.scores.withIndex()) {
            val rowLabel = "fila " + (index + 1)
            val physicalTestId = score.physicalTestId.trim()

            if (physicalTestId.isEmpty()) {
                return invalid("La $rowLabel no indica una prueba fisica")
            }
            if (physicalTestId !in allowedTestIds) {
                return invalid("La $rowLabel usa una prueba que no pertenece a la oposicion de la convocatoria")
            }

            if (score.ageMin != null && score.ageMin < 0) {
                return invalid("La $rowLabel tiene una edad minima negativa")
            }
            if (score.ageMax != null && score.ageMax < 0) {
                return invalid("La $rowLabel tiene una edad maxima negativa")
            }
            if (
                score.ageMin != null &&
                score.ageMax != null &&
                score.ageMin > score.ageMax
            ) {
                return invalid("La $rowLabel tiene una edad minima mayor que la maxima")
            }

            if (score.cutValue < 0.0) {
                return invalid("La $rowLabel tiene un corte negativo")
            }
            if (score.coefficient < 0.0) {
                return invalid("La $rowLabel tiene un coeficiente negativo")
            }
            if (score.maxPoints != null && score.maxPoints <= 0.0) {
                return invalid("La $rowLabel debe tener un maximo de puntos mayor que cero")
            }

            val key = ScoreKey(
                physicalTestId = physicalTestId,
                gender = score.gender,
                ageMin = score.ageMin,
                ageMax = score.ageMax
            )
            if (!seen.add(key)) {
                return invalid("Hay dos filas para la misma prueba, genero y banda de edad")
            }

            normalized.add(
                score.copy(
                    id = "",
                    callId = callId,
                    physicalTestId = physicalTestId,
                    source = score.source?.trim()?.takeIf { it.isNotEmpty() }
                )
            )
        }

        return callScoringRepository.replaceForCall(callId, normalized)
    }

    private fun invalid(message: String): Result<List<CallScore>> =
        Result.error(IllegalArgumentException(message), message)

    private data class ScoreKey(
        val physicalTestId: String,
        val gender: ScoreGender,
        val ageMin: Int?,
        val ageMax: Int?
    )

    companion object {
        const val MAX_ROWS = 200
    }
}
