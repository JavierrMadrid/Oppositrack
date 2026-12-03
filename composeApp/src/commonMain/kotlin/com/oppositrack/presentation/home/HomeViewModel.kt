package com.oppositrack.presentation.home

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.PassingCriteria
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TestResultInput
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.CompleteTrainingUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import com.oppositrack.domain.usecase.opposition.GetOppositionByIdUseCase
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.UserRepository
import com.oppositrack.domain.repository.TrainingRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.datetime.*
import kotlin.time.Clock

/**
 * ViewModel for Home screen (CLIENT role)
 *
 * Features:
 * - Shows today's training (Hero Section)
 * - Shows 7-day streak widget
 * - Quick actions
 * - Observa cambios de usuario de forma reactiva
 */
class HomeViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getMyTrainingsUseCase: GetMyTrainingsUseCase,
    private val getOppositionByIdUseCase: GetOppositionByIdUseCase,
    private val completeTrainingUseCase: CompleteTrainingUseCase,
    private val userRepository: UserRepository,
    private val trainingRepository: TrainingRepository,
    private val oppositionRepository: OppositionRepository
) : BaseViewModel<HomeState, HomeEvent>() {

    override fun initialState() = HomeState()

    init {
        // Obtener el usuario una sola vez y luego iniciar todas las operaciones
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        // Iniciar las 3 operaciones en paralelo, pero reutilizando el user obtenido
                        launch { loadHomeData(user) }
                        launch { observeUserChanges(user) }
                        launch { observeTrainingChanges(user) }
                    } else {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Usuario no autenticado"
                            )
                        }
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al cargar usuario"
                        )
                    }
                }
            )
        }
    }

    override fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.Refresh -> {
                launch {
                    val userResult = getCurrentUserUseCase()
                    userResult.handleResult(
                        onSuccess = { user -> if (user != null) loadHomeData(user) },
                        onError = { _, _ -> }
                    )
                }
            }
            is HomeEvent.StartTraining -> { /* navigation handled by screen */ }
            is HomeEvent.CompleteTraining -> completeTraining(event.trainingId)
            HomeEvent.NavigateToCalendar -> { /* navigation handled by screen */ }
            HomeEvent.NavigateToStats -> { /* navigation handled by screen */ }
            HomeEvent.NavigateToRecordResult -> { /* navigation handled by screen */ }
            HomeEvent.ShowResultDialog -> updateState { copy(showResultDialog = true) }
            HomeEvent.DismissResultDialog -> updateState { copy(showResultDialog = false) }
            is HomeEvent.CompleteWithResult -> completeTrainingWithResult(event.result, event.notes)
            is HomeEvent.ChangeStatsFilter -> {
                updateState { copy(trainingStatsFilter = event.filter, isStatsLoading = true) }
                launchRecalculate(event.filter)
            }
            is HomeEvent.ChangeStatsMonth -> {
                updateState { copy(selectedMonth = event.month, trainingStatsFilter = TrainingStatsFilter.MONTHLY, isStatsLoading = true) }
                launchRecalculate(TrainingStatsFilter.MONTHLY)
            }
            is HomeEvent.ChangeStatsYear -> {
                updateState { copy(selectedYear = event.year, isStatsLoading = true) }
                launchRecalculate(state.value.trainingStatsFilter)
            }
        }
    }

    private fun launchRecalculate(filter: TrainingStatsFilter) {
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) recalculateStats(user.id, filter)
                    else updateState { copy(isStatsLoading = false) }
                },
                onError = { _, _ -> updateState { copy(isStatsLoading = false) } }
            )
        }
    }

    /**
     * Observa cambios en el usuario de forma reactiva
     * Se actualiza automáticamente cuando cambia la oposición u otros datos
     */
    private fun observeUserChanges(user: com.oppositrack.domain.model.User) {
        launch {
            // Observar cambios reactivos del usuario
            userRepository.observeUserProfile(user.id).collectLatest { result ->
                result.handleResult(
                    onSuccess = { updatedUser ->
                        updateState {
                            copy(
                                userId = updatedUser.id,
                                userName = updatedUser.name,
                                oppositionId = updatedUser.oppositionId,
                                userGender = updatedUser.gender,
                                profileImageUrl = updatedUser.profileImageUrl,
                                examDate = updatedUser.examDate
                            )
                        }

                        // Cargar oposición si cambió
                        updatedUser.oppositionId?.let { oppId ->
                            if (oppId != state.value.oppositionId) {
                                loadOpposition(oppId)
                            }
                        }
                    },
                    onError = { _, _ ->
                        // Ignorar errores de observación
                    }
                )
            }
        }
    }

    /**
     * Observa cambios en entrenamientos de forma reactiva
     * Se actualiza automáticamente cuando se crea/edita/elimina un entrenamiento
     */
    private fun observeTrainingChanges(user: com.oppositrack.domain.model.User) {
        launch {
            // Observar cambios reactivos de entrenamientos
            trainingRepository.observeTrainings(user.id).collectLatest { result ->
                result.handleResult(
                    onSuccess = { trainings ->
                        val today = Clock.System.now()
                        val todayDate = today.toLocalDateTime(TimeZone.currentSystemDefault()).date

                        // Find today's training (not completed, not a note)
                        val todayTraining = trainings.firstOrNull { training ->
                            val trainingDate = training.scheduledDate
                                .toLocalDateTime(TimeZone.currentSystemDefault()).date
                            trainingDate == todayDate &&
                                // F-08: a session in progress still shows up in Home
                                (training.status == TrainingStatus.SCHEDULED ||
                                    training.status == TrainingStatus.IN_PROGRESS) &&
                                training.trainingType != TrainingType.NOTE
                        }

                        // Check if there are completed trainings today
                        val hasCompletedToday = trainings.any { training ->
                            val trainingDate = training.scheduledDate
                                .toLocalDateTime(TimeZone.currentSystemDefault()).date
                            trainingDate == todayDate && training.status == TrainingStatus.COMPLETED
                        }

                        // Calculate 7-day streak
                        val streak = calculateStreak(trainings, todayDate)

                        // Calculate training type counts based on filter
                        val filter = state.value.trainingStatsFilter
                        val typeStats = calculateTrainingTypeStats(trainings, todayDate, filter)
                        val testStats = calculateTestTypeStats(trainings, todayDate, filter)

                        updateState {
                            copy(
                                entrenamientoHoy = todayTraining,
                                racha = streak,
                                hasCompletedTrainingsToday = hasCompletedToday,
                                trainingTypeCounts = typeStats,
                                testTypeCounts = testStats
                            )
                        }

                        // Load physical test details for TEST_SIMULATION
                        val testId = todayTraining
                            ?.takeIf { it.trainingType == TrainingType.TEST_SIMULATION }
                            ?.physicalTestId
                        if (testId != null) {
                            loadPhysicalTestDetails(testId)
                        } else {
                            updateState { copy(entrenamientoHoyTestName = null, entrenamientoHoyTestUnit = null) }
                        }
                    },
                    onError = { _, _ ->
                        // Ignorar errores de observación
                    }
                )
            }
        }
    }

    private suspend fun loadPhysicalTestDetails(physicalTestId: String) {
        val result = oppositionRepository.getPhysicalTestById(physicalTestId)
        result.handleResult(
            onSuccess = { test ->
                updateState {
                    copy(
                        entrenamientoHoyTestName = test.name,
                        entrenamientoHoyTestUnit = test.measurementUnit.name,
                        physicalTest = test
                    )
                }
            },
            onError = { _, _ -> }
        )
    }

    private fun loadHomeData(user: com.oppositrack.domain.model.User) {
        updateState { copy(isLoading = true, error = null) }
        launch {
            updateState {
                copy(
                    userId = user.id,
                    userName = user.name,
                    oppositionId = user.oppositionId,
                    userGender = user.gender,
                    profileImageUrl = user.profileImageUrl,
                    examDate = user.examDate
                )
            }

            // Load opposition and trainings in parallel for better performance
            coroutineScope {
                val oppositionDeferred = user.oppositionId?.let { oppId ->
                    async { loadOpposition(oppId) }
                }
                val trainingsDeferred = async { loadTrainings(user.id) }

                oppositionDeferred?.await()
                trainingsDeferred.await()
            }
        }
    }

    private suspend fun loadOpposition(oppositionId: String) {
        val result = getOppositionByIdUseCase(oppositionId)
        result.handleResult(
            onSuccess = { opposition ->
                updateState { copy(oppositionName = opposition.name) }
            },
            onError = { _, _ ->
                // Silently fail, not critical for home screen
            }
        )
    }

    private suspend fun loadTrainings(userId: String) {
        val params = GetMyTrainingsUseCase.Params(
            clientId = userId,
            status = null
        )
        val result = getMyTrainingsUseCase(params)
        result.handleResult(
            onSuccess = { trainings ->
                val today = Clock.System.now()
                val todayDate = today.toLocalDateTime(TimeZone.currentSystemDefault()).date

                // Find today's training (not completed, not a note)
                val todayTraining = trainings.firstOrNull { training ->
                    val trainingDate = training.scheduledDate
                        .toLocalDateTime(TimeZone.currentSystemDefault()).date
                    trainingDate == todayDate &&
                        // F-08: a session in progress still shows up in Home
                        (training.status == TrainingStatus.SCHEDULED ||
                            training.status == TrainingStatus.IN_PROGRESS) &&
                        training.trainingType != TrainingType.NOTE
                }

                // Check if there are completed trainings today
                val hasCompletedToday = trainings.any { training ->
                    val trainingDate = training.scheduledDate
                        .toLocalDateTime(TimeZone.currentSystemDefault()).date
                    trainingDate == todayDate && training.status == TrainingStatus.COMPLETED
                }

                // Calculate 7-day streak
                val streak = calculateStreak(trainings, todayDate)
                val filter = state.value.trainingStatsFilter
                val typeStats = calculateTrainingTypeStats(trainings, todayDate, filter)
                val testStats = calculateTestTypeStats(trainings, todayDate, filter)

                updateState {
                    copy(
                        entrenamientoHoy = todayTraining,
                        racha = streak,
                        hasCompletedTrainingsToday = hasCompletedToday,
                        trainingTypeCounts = typeStats,
                        testTypeCounts = testStats,
                        isLoading = false
                    )
                }
            },
            onError = { _, message ->
                updateState {
                    copy(
                        isLoading = false,
                        error = message ?: "Error al cargar entrenamientos"
                    )
                }
            }
        )
    }

    /**
     * Calculate 7-day streak (today and 6 days before)
     */
    private fun calculateStreak(trainings: List<Training>, today: LocalDate): List<DayStreak> {
        val streak = mutableListOf<DayStreak>()

        for (i in 6 downTo 0) {
            val date = today.minus(i, DateTimeUnit.DAY)
            val hasCompletedTraining = trainings.any { training ->
                val trainingDate = training.scheduledDate
                    .toLocalDateTime(TimeZone.currentSystemDefault()).date
                trainingDate == date && training.status == TrainingStatus.COMPLETED
            }

            streak.add(
                DayStreak(
                    date = date,
                    dayOfWeek = getDayOfWeekSpanishInitial(date.dayOfWeek),
                    isCompleted = hasCompletedTraining,
                    isToday = date == today
                )
            )
        }

        return streak
    }

    /**
     * Recalculate stats with a new filter (without reloading everything)
     */
    private suspend fun recalculateStats(userId: String, filter: TrainingStatsFilter) {
        val params = GetMyTrainingsUseCase.Params(clientId = userId, status = null)
        val result = getMyTrainingsUseCase(params)
        result.handleResult(
            onSuccess = { trainings ->
                val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
                val typeStats = calculateTrainingTypeStats(trainings, today, filter)
                val testStats = calculateTestTypeStats(trainings, today, filter)
                updateState { copy(trainingTypeCounts = typeStats, testTypeCounts = testStats, isStatsLoading = false) }
            },
            onError = { _, _ -> updateState { copy(isStatsLoading = false) } }
        )
    }

    /**
     * Filter trainings by selected time range
     */
    private fun filterByRange(trainings: List<Training>, today: LocalDate, filter: TrainingStatsFilter): List<Training> {
        val currentState = state.value
        return when (filter) {
            TrainingStatsFilter.LAST_7_DAYS -> {
                val from = today.minus(6, DateTimeUnit.DAY)
                trainings.filter { training ->
                    val date = training.scheduledDate.toLocalDateTime(TimeZone.currentSystemDefault()).date
                    date in from..today && training.status == TrainingStatus.COMPLETED
                }
            }
            TrainingStatsFilter.MONTHLY -> {
                val month = currentState.selectedMonth
                val year = currentState.selectedYear
                trainings.filter { training ->
                    val date = training.scheduledDate.toLocalDateTime(TimeZone.currentSystemDefault()).date
                    date.month.number == month && date.year == year && training.status == TrainingStatus.COMPLETED
                }
            }
            TrainingStatsFilter.YEARLY -> {
                val year = currentState.selectedYear
                trainings.filter { training ->
                    val date = training.scheduledDate.toLocalDateTime(TimeZone.currentSystemDefault()).date
                    date.year == year && training.status == TrainingStatus.COMPLETED
                }
            }
        }
    }

    private fun calculateTrainingTypeStats(
        trainings: List<Training>,
        today: LocalDate,
        filter: TrainingStatsFilter
    ): Map<TrainingType, Int> {
        val filtered = filterByRange(trainings, today, filter)
        return filtered
            .filter { it.trainingType != TrainingType.NOTE }
            .groupBy { it.trainingType }
            .mapValues { (_, list) -> list.size }
    }

    private fun calculateTestTypeStats(
        trainings: List<Training>,
        today: LocalDate,
        filter: TrainingStatsFilter
    ): Map<String, Int> {
        val filtered = filterByRange(trainings, today, filter)
        return filtered
            .filter { it.trainingType == TrainingType.TEST_SIMULATION }
            .groupBy { it.title }
            .mapValues { (_, list) -> list.size }
    }

    /**
     * Complete a TEST_SIMULATION training with the user's result
     */
    private fun completeTrainingWithResult(result: TestResultInput, notes: String?) {
        val trainingId = state.value.entrenamientoHoy?.id ?: return
        launch {
            updateState { copy(isLoading = true, showResultDialog = false) }

            val physicalTest = state.value.physicalTest
            val passingCriteria: PassingCriteria? = physicalTest?.let { test ->
                when (state.value.userGender) {
                    Gender.MALE -> test.passingCriteriaMale
                    Gender.FEMALE -> test.passingCriteriaFemale
                    null -> test.passingCriteriaMale
                }
            }

            val params = CompleteTrainingUseCase.Params(
                trainingId = trainingId,
                testResult = result,
                passingCriteria = passingCriteria,
                notes = notes
            )
            val useCaseResult = completeTrainingUseCase(params)

            useCaseResult.handleResult(
                onSuccess = {
                    val userResult = getCurrentUserUseCase()
                    userResult.handleResult(
                        onSuccess = { user -> if (user != null) loadHomeData(user) },
                        onError = { _, _ -> updateState { copy(isLoading = false) } }
                    )
                },
                onError = { _, message ->
                    updateState {
                        copy(isLoading = false, error = message ?: "Error al completar entrenamiento")
                    }
                }
            )
        }
    }

    /**
     * Complete a training
     */
    private fun completeTraining(trainingId: String) {
        launch {
            updateState { copy(isLoading = true) }

            val params = CompleteTrainingUseCase.Params(trainingId)
            val result = completeTrainingUseCase(params)

            result.handleResult(
                onSuccess = {
                    // Reload home data to update streak and today's training
                    val userResult = getCurrentUserUseCase()
                    userResult.handleResult(
                        onSuccess = { user ->
                            if (user != null) {
                                loadHomeData(user)
                            }
                        },
                        onError = { _, _ -> }
                    )
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al completar entrenamiento"
                        )
                    }
                }
            )
        }
    }
}

/**
 * State for Home screen
 */
data class HomeState(
    val userId: String = "",
    val userName: String = "",
    val profileImageUrl: String? = null,
    val oppositionId: String? = null,
    val oppositionName: String? = null,
    val entrenamientoHoy: Training? = null,
    val entrenamientoHoyTestName: String? = null,   // Only for TEST_SIMULATION
    val entrenamientoHoyTestUnit: String? = null,   // TestUnit.name, only for TEST_SIMULATION
    val physicalTest: PhysicalTest? = null,         // Full PhysicalTest for dialog
    val userGender: Gender? = null,
    val examDate: LocalDate? = null,                // F-01: fecha del examen
    val showResultDialog: Boolean = false,
    val racha: List<DayStreak> = emptyList(),
    val hasCompletedTrainingsToday: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
    // Training type stats
    val trainingStatsFilter: TrainingStatsFilter = TrainingStatsFilter.LAST_7_DAYS,
    val selectedMonth: Int = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).month.number,
    val selectedYear: Int = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).year,
    val isStatsLoading: Boolean = false,
    val trainingTypeCounts: Map<TrainingType, Int> = emptyMap(),
    // Test type stats (from completed TEST_SIMULATION trainings)
    val testTypeCounts: Map<String, Int> = emptyMap()  // physicalTest name -> count
) : UiState {
    val hasOppositionConfigured: Boolean
        get() = oppositionId != null
    val totalTrainingCount: Int
        get() = trainingTypeCounts.values.sum()
    val totalTestCount: Int
        get() = testTypeCounts.values.sum()
}

enum class TrainingStatsFilter { LAST_7_DAYS, MONTHLY, YEARLY }

/**
 * Events for Home screen
 */
sealed class HomeEvent : UiEvent {
    data object Refresh : HomeEvent()
    data class StartTraining(val trainingId: String) : HomeEvent()
    data class CompleteTraining(val trainingId: String) : HomeEvent()
    data object NavigateToCalendar : HomeEvent()
    data object NavigateToStats : HomeEvent()
    data object NavigateToRecordResult : HomeEvent()
    data object ShowResultDialog : HomeEvent()
    data object DismissResultDialog : HomeEvent()
    data class CompleteWithResult(val result: TestResultInput, val notes: String?) : HomeEvent()
    data class ChangeStatsFilter(val filter: TrainingStatsFilter) : HomeEvent()
    data class ChangeStatsMonth(val month: Int) : HomeEvent()
    data class ChangeStatsYear(val year: Int) : HomeEvent()
}

/**
 * Get Spanish initial for day of week
 */
private fun getDayOfWeekSpanishInitial(dayOfWeek: DayOfWeek): String {
    return when (dayOfWeek) {
        DayOfWeek.MONDAY -> "L"      // Lunes
        DayOfWeek.TUESDAY -> "M"     // Martes
        DayOfWeek.WEDNESDAY -> "X"   // Miércoles
        DayOfWeek.THURSDAY -> "J"    // Jueves
        DayOfWeek.FRIDAY -> "V"      // Viernes
        DayOfWeek.SATURDAY -> "S"    // Sábado
        DayOfWeek.SUNDAY -> "D"      // Domingo
    }
}

/**
 * Represents one day in the 7-day streak widget
 */
data class DayStreak(
    val date: LocalDate,
    val dayOfWeek: String, // "L", "M", "X", etc.
    val isCompleted: Boolean,
    val isToday: Boolean
)
