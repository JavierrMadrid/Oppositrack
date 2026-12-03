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
import kotlinx.datetime.*
import kotlin.time.Clock

/**
 * Use case to get complete client detail for trainer
 *
 * Returns comprehensive client information including:
 * - User profile
 * - Training statistics (weekly: current week Monday-Sunday)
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
        val totalTrainings: Int, // Total trainings THIS WEEK
        val completedTrainings: Int, // Completed trainings THIS WEEK
        val upcomingTrainings: List<Training>,
        val recentAssignedTrainings: List<Training>, // Last 10 assigned trainings
        val recentResults: List<TestResult>,
        val groups: List<TrainerGroup>,
        /**
         * Todos los entrenamientos del cliente, sin recortar. Se reutiliza la
         * misma lista que ya carga el caso de uso para calcular estadísticas y
         * listados, sin consultas extra.
         */
        val allTrainings: List<Training> = emptyList()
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
                val user = (userResult as Result.Success<User>).data

                // Wait for trainings
                val trainingsResult = trainingsDeferred.await()
                val allTrainings = if (trainingsResult is Result.Success<List<Training>>) {
                    trainingsResult.data
                } else {
                    emptyList<Training>()
                }

                // Get current week range (Monday to Sunday)
                val currentTime = Clock.System.now()
                val localNow = currentTime.toLocalDateTime(TimeZone.currentSystemDefault())
                val today = localNow.date

                // Calculate the start of the week (Monday)
                val dayOfWeek = today.dayOfWeek
                val daysFromMonday = when (dayOfWeek) {
                    DayOfWeek.MONDAY -> 0
                    DayOfWeek.TUESDAY -> 1
                    DayOfWeek.WEDNESDAY -> 2
                    DayOfWeek.THURSDAY -> 3
                    DayOfWeek.FRIDAY -> 4
                    DayOfWeek.SATURDAY -> 5
                    DayOfWeek.SUNDAY -> 6
                }

                val weekStartDate = today.minus(daysFromMonday, DateTimeUnit.DAY)
                val weekEndDate = weekStartDate.plus(6, DateTimeUnit.DAY)

                // Convert to Instant for comparison
                val weekStart = weekStartDate.atStartOfDayIn(TimeZone.currentSystemDefault())
                val weekEnd = weekEndDate.plus(1, DateTimeUnit.DAY).atStartOfDayIn(TimeZone.currentSystemDefault())

                // Filter trainings for current week (Monday to Sunday)
                val weekTrainings = allTrainings.filter { training ->
                    training.scheduledDate >= weekStart && training.scheduledDate < weekEnd
                }

                // Calculate weekly training statistics
                val totalTrainings = weekTrainings.size
                val completedTrainings = weekTrainings.count { it.status == TrainingStatus.COMPLETED }

                // Get upcoming trainings (scheduled or in progress, ordered by date)
                val now = Clock.System.now()
                val upcomingTrainings = allTrainings
                    .filter {
                        (it.status == TrainingStatus.SCHEDULED || it.status == TrainingStatus.IN_PROGRESS) &&
                        it.scheduledDate >= now
                    }
                    .sortedBy { it.scheduledDate }
                    .take(10) // Limit to next 10 trainings

                // Get recent assigned trainings (all statuses, ordered by date desc)
                val recentAssignedTrainings = allTrainings
                    .sortedByDescending { it.scheduledDate }
                    .take(10) // Last 10 assigned trainings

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
                val groups = if (groupsResult is Result.Success<List<TrainerGroup>>) {
                    groupsResult.data
                } else {
                    emptyList<TrainerGroup>()
                }

                // Build client detail
                val clientDetail = ClientDetail(
                    user = user,
                    totalTrainings = totalTrainings,
                    completedTrainings = completedTrainings,
                    upcomingTrainings = upcomingTrainings,
                    recentAssignedTrainings = recentAssignedTrainings,
                    recentResults = recentResults,
                    groups = groups,
                    allTrainings = allTrainings
                )

                Result.success(clientDetail)
            }
        } catch (e: Exception) {
            Result.error(e, "Error al cargar detalle del cliente")
        }
    }
}
