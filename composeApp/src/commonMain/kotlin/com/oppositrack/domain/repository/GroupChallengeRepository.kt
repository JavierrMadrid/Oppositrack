package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.GroupChallenge
import com.oppositrack.domain.model.GroupPulseAggregate
import kotlinx.datetime.LocalDate

/**
 * Repositorio de retos colectivos de grupo (P-18).
 *
 * La autorización real la impone RLS: los miembros activos y el entrenador del
 * grupo leen; solo el entrenador del grupo crea, actualiza y borra.
 *
 * Un grupo puede tener varios retos en su historia, pero el pulso solo
 * consume el vigente en una fecha: el más reciente que incluya esa fecha.
 */
interface GroupChallengeRepository {

    /**
     * Agregados del pulso de [groupId] calculados en servidor con la RPC
     * `get_group_pulse` (P-18).
     *
     * Es la lectura que debe usar la app: la RLS de membresías, perfiles y
     * entrenamientos oculta al cliente los datos de los demás miembros. La RPC
     * valida que el usuario sea miembro ACTIVE o entrenador del grupo y
     * devuelve solo contadores, sin nombres ni ids de otros miembros.
     */
    suspend fun getGroupPulse(groupId: String): Result<GroupPulseAggregate>

    /**
     * Reto vigente de [groupId] en [onDate], o null si el grupo no tiene
     * ninguno activo ese día. Si hay varios solapados, gana el más reciente.
     */
    suspend fun getActiveForGroup(groupId: String, onDate: LocalDate): Result<GroupChallenge?>

    /**
     * Reto por id, o null si no existe o no es visible para la sesión.
     * Se usa para validar la autoría antes de borrar.
     */
    suspend fun getById(challengeId: String): Result<GroupChallenge?>

    /**
     * Crea un reto. [createdBy] debe ser el entrenador del grupo; RLS lo
     * comprueba de nuevo.
     */
    suspend fun create(
        groupId: String,
        title: String,
        description: String?,
        targetTrainings: Int,
        startDate: LocalDate,
        endDate: LocalDate,
        createdBy: String
    ): Result<GroupChallenge>

    /**
     * Borra el reto [challengeId]. Solo el entrenador del grupo puede hacerlo.
     */
    suspend fun delete(challengeId: String): Result<Unit>
}
