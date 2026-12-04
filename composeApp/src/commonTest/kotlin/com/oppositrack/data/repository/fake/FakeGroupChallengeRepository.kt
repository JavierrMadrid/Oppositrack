package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.GroupChallenge
import com.oppositrack.domain.model.GroupChallengeProgress
import com.oppositrack.domain.model.GroupPulseAggregate
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.repository.GroupChallengeRepository
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.util.APP_TIME_ZONE
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime

/**
 * Fake in-memory de GroupChallengeRepository (P-18), sin red ni Supabase.
 *
 * Reproduce la RPC `get_group_pulse` de dos formas:
 * - con [pulseOverride], devuelve exactamente los agregados del test;
 * - sin override, calcula el agregado desde [groupRepository] y
 *   [trainingRepository], que representan el cálculo SECURITY DEFINER del
 *   servidor (el fake sí ve a todos los miembros).
 *
 * La autorización se simula con [currentUserId]: si no es el entrenador ni un
 * miembro ACTIVE, devuelve "No perteneces a este grupo". [today] fija el día
 * del cálculo para tests deterministas.
 */
class FakeGroupChallengeRepository(
    private val groupRepository: GroupRepository? = null,
    private val trainingRepository: TrainingRepository? = null,
    var today: LocalDate? = null
) : GroupChallengeRepository {

    private val challenges = mutableListOf<GroupChallenge>()
    private var nextId = 1

    /** Usuario de la sesión simulada para la autorización de la RPC. */
    var currentUserId: String? = null

    /** Si se informa, se devuelve tal cual como agregado de la RPC. */
    var pulseOverride: GroupPulseAggregate? = null

    var getGroupPulseCalls = 0
    var failGetGroupPulse: Throwable? = null
    var failGetActiveForGroup: Throwable? = null
    var failGetById: Throwable? = null
    var failCreate: Throwable? = null
    var failDelete: Throwable? = null

    override suspend fun getGroupPulse(groupId: String): Result<GroupPulseAggregate> {
        getGroupPulseCalls++
        failGetGroupPulse?.let {
            return Result.error(it, "No se pudo cargar el pulso del grupo")
        }
        pulseOverride?.let { return Result.success(it) }

        val group = groupRepository
            ?.getGroupById(groupId)
            ?.getOrNull()
            ?: return Result.error(
                NoSuchElementException("Grupo no encontrado"),
                "No se pudo cargar el pulso del grupo"
            )

        val members = groupRepository
            .getGroupMembers(groupId)
            .getOrNull()
            .orEmpty()

        val requesterId = currentUserId
        if (requesterId != null &&
            requesterId != group.trainerId &&
            members.none { it.id == requesterId }
        ) {
            return Result.error(
                IllegalStateException("No perteneces al grupo"),
                "No perteneces a este grupo"
            )
        }

        val day = today ?: Clock.System.now().toLocalDateTime(APP_TIME_ZONE).date
        val memberIds = members.map { it.id }.toSet()
        val trainings = trainingRepository
            ?.getTrainingsForClientsBasic(memberIds.toList())
            ?.getOrNull()
            .orEmpty()

        val challengeProgress = challenges
            .filter { it.groupId == groupId && it.isActiveOn(day) }
            .sortedByDescending { it.createdAt }
            .firstOrNull()
            ?.let { challenge ->
                GroupChallengeProgress(
                    challenge = challenge,
                    currentTrainings = trainings
                        .filter { it.isCompletedWithin(challenge.startDate, challenge.endDate) }
                        .map { it.clientId }
                        .filter { it in memberIds }
                        .toSet()
                        .size
                )
            }

        return Result.success(
            GroupPulseAggregate(
                memberCount = members.size,
                trainingTodayCount = trainings
                    .filter { it.isScheduledOn(day) }
                    .map { it.clientId }
                    .filter { it in memberIds }
                    .toSet()
                    .size,
                completedTodayCount = trainings
                    .filter { it.isCompletedOn(day) }
                    .map { it.clientId }
                    .filter { it in memberIds }
                    .toSet()
                    .size,
                activeChallenge = challengeProgress
            )
        )
    }

    override suspend fun getActiveForGroup(
        groupId: String,
        onDate: LocalDate
    ): Result<GroupChallenge?> {
        failGetActiveForGroup?.let {
            return Result.error(it, "Error simulado al cargar el reto del grupo")
        }
        val active = challenges
            .filter { it.groupId == groupId && it.isActiveOn(onDate) }
            .sortedByDescending { it.createdAt }
            .firstOrNull()
        return Result.success(active)
    }

    override suspend fun getById(challengeId: String): Result<GroupChallenge?> {
        failGetById?.let {
            return Result.error(it, "Error simulado al cargar el reto")
        }
        return Result.success(challenges.firstOrNull { it.id == challengeId })
    }

    override suspend fun create(
        groupId: String,
        title: String,
        description: String?,
        targetTrainings: Int,
        startDate: LocalDate,
        endDate: LocalDate,
        createdBy: String
    ): Result<GroupChallenge> {
        failCreate?.let {
            return Result.error(it, "Error simulado al crear el reto")
        }
        val now = Clock.System.now()
        val challenge = GroupChallenge(
            id = "fake-challenge-${nextId++}",
            groupId = groupId,
            title = title,
            description = description,
            targetTrainings = targetTrainings,
            startDate = startDate,
            endDate = endDate,
            createdBy = createdBy,
            createdAt = now,
            updatedAt = now
        )
        challenges.add(challenge)
        return Result.success(challenge)
    }

    override suspend fun delete(challengeId: String): Result<Unit> {
        failDelete?.let {
            return Result.error(it, "Error simulado al borrar el reto")
        }
        val removed = challenges.removeAll { it.id == challengeId }
        return if (removed) {
            Result.success(Unit)
        } else {
            Result.error(NoSuchElementException("Reto no encontrado"), "El reto no existe")
        }
    }

    // =========================================================================
    // HELPERS DE TEST
    // =========================================================================

    private fun Training.isScheduledOn(date: LocalDate): Boolean =
        trainingType != TrainingType.NOTE &&
            status != TrainingStatus.CANCELLED &&
            scheduledDate.toLocalDateTime(APP_TIME_ZONE).date == date

    private fun Training.isCompletedOn(date: LocalDate): Boolean =
        trainingType != TrainingType.NOTE &&
            status == TrainingStatus.COMPLETED &&
            completedAt?.toLocalDateTime(APP_TIME_ZONE)?.date == date

    private fun Training.isCompletedWithin(start: LocalDate, end: LocalDate): Boolean {
        if (trainingType == TrainingType.NOTE || status != TrainingStatus.COMPLETED) {
            return false
        }
        val date = completedAt?.toLocalDateTime(APP_TIME_ZONE)?.date ?: return false
        return date >= start && date <= end
    }

    fun seed(challenge: GroupChallenge) {
        challenges.add(challenge)
    }

    fun getAll(): List<GroupChallenge> = challenges.toList()

    fun clear() {
        challenges.clear()
        nextId = 1
        currentUserId = null
        pulseOverride = null
        today = null
        getGroupPulseCalls = 0
        failGetGroupPulse = null
        failGetActiveForGroup = null
        failGetById = null
        failCreate = null
        failDelete = null
    }
}
