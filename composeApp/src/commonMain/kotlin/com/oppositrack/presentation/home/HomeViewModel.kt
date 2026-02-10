package com.oppositrack.presentation.home

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.CompleteTrainingUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import com.oppositrack.domain.usecase.opposition.GetOppositionByIdUseCase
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
    private val trainingRepository: TrainingRepository
) : BaseViewModel<HomeState, HomeEvent>() {

    override fun initialState() = HomeState()

    init {
        loadHomeData()
        observeUserChanges()
        observeTrainingChanges()
    }

    override fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.Refresh -> loadHomeData()
            is HomeEvent.StartTraining -> {
                // Navigation handled by screen
            }
            is HomeEvent.CompleteTraining -> {
                completeTraining(event.trainingId)
            }
            HomeEvent.NavigateToCalendar -> {
                // Navigation handled by screen
            }
            HomeEvent.NavigateToStats -> {
                // Navigation handled by screen
            }
            HomeEvent.NavigateToRecordResult -> {
                // Navigation handled by screen
            }
        }
    }

    /**
     * Observa cambios en el usuario de forma reactiva
     * Se actualiza automáticamente cuando cambia la oposición u otros datos
     */
    private fun observeUserChanges() {
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        // Observar cambios reactivos del usuario
                        userRepository.observeUserProfile(user.id).collectLatest { result ->
                            result.handleResult(
                                onSuccess = { updatedUser ->
                                    updateState {
                                        copy(
                                            userId = updatedUser.id,
                                            userName = updatedUser.name,
                                            oppositionId = updatedUser.oppositionId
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
                },
                onError = { _, _ ->
                    // Error manejado en loadHomeData
                }
            )
        }
    }

    /**
     * Observa cambios en entrenamientos de forma reactiva
     * Se actualiza automáticamente cuando se crea/edita/elimina un entrenamiento
     */
    private fun observeTrainingChanges() {
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        // Observar cambios reactivos de entrenamientos
                        trainingRepository.observeTrainings(user.id).collectLatest { result ->
                            result.handleResult(
                                onSuccess = { trainings ->
                                    val today = Clock.System.now()
                                    val todayDate = today.toLocalDateTime(TimeZone.currentSystemDefault()).date

                                    // Find today's training (not completed)
                                    val todayTraining = trainings.firstOrNull { training ->
                                        val trainingDate = training.scheduledDate
                                            .toLocalDateTime(TimeZone.currentSystemDefault()).date
                                        trainingDate == todayDate && training.status == TrainingStatus.SCHEDULED
                                    }

                                    // Check if there are completed trainings today
                                    val hasCompletedToday = trainings.any { training ->
                                        val trainingDate = training.scheduledDate
                                            .toLocalDateTime(TimeZone.currentSystemDefault()).date
                                        trainingDate == todayDate && training.status == TrainingStatus.COMPLETED
                                    }

                                    // Calculate 7-day streak
                                    val streak = calculateStreak(trainings, todayDate)

                                    updateState {
                                        copy(
                                            entrenamientoHoy = todayTraining,
                                            racha = streak,
                                            hasCompletedTrainingsToday = hasCompletedToday
                                        )
                                    }
                                },
                                onError = { _, _ ->
                                    // Ignorar errores de observación
                                }
                            )
                        }
                    }
                },
                onError = { _, _ ->
                    // Error manejado en loadHomeData
                }
            )
        }
    }

    private fun loadHomeData() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            // Get current user
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        updateState {
                            copy(
                                userId = user.id,
                                userName = user.name,
                                oppositionId = user.oppositionId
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

                // Find today's training (not completed)
                val todayTraining = trainings.firstOrNull { training ->
                    val trainingDate = training.scheduledDate
                        .toLocalDateTime(TimeZone.currentSystemDefault()).date
                    trainingDate == todayDate && training.status == TrainingStatus.SCHEDULED
                }

                // Check if there are completed trainings today
                val hasCompletedToday = trainings.any { training ->
                    val trainingDate = training.scheduledDate
                        .toLocalDateTime(TimeZone.currentSystemDefault()).date
                    trainingDate == todayDate && training.status == TrainingStatus.COMPLETED
                }

                // Calculate 7-day streak
                val streak = calculateStreak(trainings, todayDate)

                updateState {
                    copy(
                        entrenamientoHoy = todayTraining,
                        racha = streak,
                        hasCompletedTrainingsToday = hasCompletedToday,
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
                    loadHomeData()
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
    val oppositionId: String? = null,
    val oppositionName: String? = null,
    val entrenamientoHoy: Training? = null,
    val racha: List<DayStreak> = emptyList(),
    val hasCompletedTrainingsToday: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null
) : UiState {
    val hasOppositionConfigured: Boolean
        get() = oppositionId != null
}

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
