package com.oppositrack.domain.usecase.group

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.GroupChallenge
import com.oppositrack.domain.repository.GroupChallengeRepository
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import kotlinx.datetime.LocalDate

/**
 * Crea un reto colectivo semanal para un grupo (P-18/P-19).
 *
 * Reglas:
 * - sesión de entrenador y grupo del propio entrenador;
 * - título recortado de 1 a 120 caracteres;
 * - descripción opcional de hasta 500 caracteres (vacía -> null);
 * - objetivo de entrenamientos mayor que cero;
 * - fecha de fin igual o posterior a la de inicio;
 * - reto semanal: exactamente 7 días (`endDate = startDate + 6`);
 * - sin solapamiento con otro reto del grupo.
 *
 * El reto cuenta entrenamientos completados dentro de la ventana (progreso
 * persistido por el trigger de servidor, P-19); no compara marcas ni genera
 * ranking.
 */
class CreateGroupChallengeUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val groupRepository: GroupRepository,
    private val groupChallengeRepository: GroupChallengeRepository
) : ParamsUseCase<CreateGroupChallengeUseCase.Params, GroupChallenge>() {

    data class Params(
        val groupId: String,
        val title: String,
        val description: String? = null,
        val targetTrainings: Int,
        val startDate: LocalDate,
        val endDate: LocalDate
    )

    override suspend fun execute(params: Params): Result<GroupChallenge> {
        val groupId = params.groupId.trim()
        if (groupId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("groupId vacío"),
                "No se pudo crear el reto: grupo no válido"
            )
        }

        val title = params.title.trim()
        if (title.isEmpty()) {
            return Result.error(
                IllegalArgumentException("title vacío"),
                "El título del reto es obligatorio"
            )
        }
        if (title.length > GroupChallenge.MAX_TITLE_LENGTH) {
            return Result.error(
                IllegalArgumentException("title demasiado largo"),
                "El título no puede superar los ${GroupChallenge.MAX_TITLE_LENGTH} caracteres"
            )
        }

        val description = params.description?.trim()?.takeIf { it.isNotEmpty() }
        if (description != null && description.length > GroupChallenge.MAX_DESCRIPTION_LENGTH) {
            return Result.error(
                IllegalArgumentException("description demasiado larga"),
                "La descripción no puede superar los ${GroupChallenge.MAX_DESCRIPTION_LENGTH} caracteres"
            )
        }

        if (params.targetTrainings <= 0) {
            return Result.error(
                IllegalArgumentException("targetTrainings no positivo"),
                "El objetivo de entrenamientos debe ser mayor que cero"
            )
        }

        if (params.endDate < params.startDate) {
            return Result.error(
                IllegalArgumentException("Rango de fechas invertido"),
                "La fecha de fin no puede ser anterior a la de inicio"
            )
        }

        val windowDays =
            params.endDate.toEpochDays() - params.startDate.toEpochDays() + 1
        if (windowDays != GroupChallenge.WEEK_LENGTH_DAYS.toLong()) {
            return Result.error(
                IllegalArgumentException("Ventana distinta de ${GroupChallenge.WEEK_LENGTH_DAYS} días"),
                "El reto debe durar 7 días: la fecha de fin debe ser 6 días después del inicio"
            )
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                "No se pudo crear el reto: inicia sesión de nuevo"
            )
        } ?: return Result.error(
            IllegalStateException("Sin sesión"),
            "No se pudo crear el reto: inicia sesión de nuevo"
        )

        if (!user.isTrainer) {
            return Result.error(
                IllegalArgumentException("El usuario actual no es entrenador"),
                "Solo un entrenador puede crear retos de grupo"
            )
        }

        val group = when (val result = groupRepository.getGroupById(groupId)) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(result.exception, "No se pudo crear el reto")
        }

        if (group.trainerId != user.id) {
            return Result.error(
                IllegalArgumentException("El grupo no pertenece al entrenador"),
                "Solo el entrenador del grupo puede crear retos"
            )
        }

        when (
            val existing = groupChallengeRepository.getOverlapping(
                groupId = group.id,
                startDate = params.startDate,
                endDate = params.endDate
            )
        ) {
            is Result.Success -> if (existing.data.isNotEmpty()) {
                return Result.error(
                    IllegalArgumentException("Reto solapado"),
                    "Ya hay un reto del grupo entre esas fechas; elige otra semana"
                )
            }
            is Result.Error -> return Result.error(
                existing.exception,
                "No se pudo crear el reto"
            )
        }

        return groupChallengeRepository.create(
            groupId = group.id,
            title = title,
            description = description,
            targetTrainings = params.targetTrainings,
            startDate = params.startDate,
            endDate = params.endDate,
            createdBy = user.id
        )
    }
}
