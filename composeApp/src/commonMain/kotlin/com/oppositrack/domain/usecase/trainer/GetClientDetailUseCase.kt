package com.oppositrack.domain.usecase.trainer

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.repository.UserRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.time.Clock

/**
 * Use case to get complete client detail for trainer
 *
 * Returns comprehensive client information including:
 * - User profile
 * - Training statistics (total, completed)
 * - Upcoming trainings
 * - Recent test results
 * - Groups membership
 *
 * All data is loaded in parallel for optimal performance
 */
class GetClientDetailUseCase(
    private val userRepository: UserRepository,
    private val trainingRepository: TrainingRepository,
    private val testResultRepository: TestResultRepository,
    private val groupRepository: GroupRepository
) : ParamsUseCase<String, GetClientDetailUseCase.ClientDetail>() {

    /**
     * Comprehensive client detail data
     */
    data class ClientDetail(
        val user: User,
        val totalTrainings: Int,
        val completedTrainings: Int,
        val upcomingTrainings: List<Training>,
        val recentResults: List<TestResult>,
        val groups: List<TrainerGroup>
    )

    override suspend fun execute(params: String): Result<ClientDetail> {
        // Validation
        if (params.isBlank()) {
            return Result.error(
                IllegalArgumentException("Client ID cannot be blank"),
                "ID del cliente inválido"
            )
        }

        return try {
            coroutineScope {
                // Load all data in parallel for optimal performance
                val userDeferred = async { userRepository.getUserById(params) }
                val trainingsDeferred = async { trainingRepository.getTrainingsForClient(params) }
                val testResultsDeferred = async { testResultRepository.getTestResultsForClient(params) }
                val groupsDeferred = async { groupRepository.getGroupsForClient(params) }

                // Wait for user (required for other operations)
                val userResult = userDeferred.await()
                if (userResult is Result.Error) {
                    return@coroutineScope Result.error(
                        userResult.exception,
                        "Error al cargar datos del cliente"
                    )
                }
                val user = (userResult as Result.Success).data

                // Wait for trainings
                val trainingsResult = trainingsDeferred.await()
                val allTrainings = if (trainingsResult is Result.Success) {
                    trainingsResult.data
                } else {
                    emptyList()
                }

                // Calculate training statistics
                val totalTrainings = allTrainings.size
                val completedTrainings = allTrainings.count { it.status == TrainingStatus.COMPLETED }

                // Get upcoming trainings (scheduled or in progress, ordered by date)
                val now = Clock.System.now()
                val upcomingTrainings = allTrainings
                    .filter {
                        (it.status == TrainingStatus.SCHEDULED || it.status == TrainingStatus.IN_PROGRESS) &&
                        it.scheduledDate >= now
                    }
                    .sortedBy { it.scheduledDate }
                    .take(10) // Limit to next 10 trainings

                // Wait for test results
                val testResultsResult = testResultsDeferred.await()
                val recentResults = if (testResultsResult is Result.Success<List<TestResult>>) {
                    testResultsResult.data
                        .sortedByDescending { it.recordedDate }
                        .take(10) // Last 10 results
                } else {
                    emptyList()
                }

                // Wait for groups
                val groupsResult = groupsDeferred.await()
                val groups = if (groupsResult is Result.Success) {
                    groupsResult.data
                } else {
                    emptyList()
                }

                // Build client detail
                val clientDetail = ClientDetail(
                    user = user,
                    totalTrainings = totalTrainings,
                    completedTrainings = completedTrainings,
                    upcomingTrainings = upcomingTrainings,
                    recentResults = recentResults,
                    groups = groups
                )

                Result.success(clientDetail)
            }
        } catch (e: Exception) {
            Result.error(e, "Error al cargar detalle del cliente")
        }
    }
}
