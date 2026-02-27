package com.oppositrack.presentation.calendar

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import com.oppositrack.domain.repository.TrainingRepository
import kotlinx.coroutines.flow.collectLatest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * ViewModel for Calendar screen (CLIENT role)
 *
 * Features:
 * - Shows trainings for selected date
 * - Week strip navigation (7 days)
 * - Month picker modal
 * - FAB to create training
 * - Observa cambios de entrenamientos de forma reactiva
 */
class CalendarViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getMyTrainingsUseCase: GetMyTrainingsUseCase,
    private val trainingRepository: TrainingRepository
) : BaseViewModel<CalendarState, CalendarEvent>() {

    override fun initialState() = CalendarState(
        selectedDate = Clock.System.now()
            .toEpochMilliseconds()
            .let { Instant.fromEpochMilliseconds(it) }
            .toLocalDateTime(TimeZone.currentSystemDefault()).date
    )

    init {
        loadTrainings()
        observeTrainingChanges()
    }

    override fun onEvent(event: CalendarEvent) {
        when (event) {
            is CalendarEvent.SelectDate -> {
                // Refiltrar entrenamientos para la nueva fecha seleccionada
                updateState {
                    val trainingsForDate = allTrainings
                        .filter { training ->
                            val trainingDate = training.scheduledDate
                                .toLocalDateTime(TimeZone.currentSystemDefault()).date
                            trainingDate == event.date
                        }
                        .sortedForDisplay()
                    copy(
                        selectedDate = event.date,
                        trainings = trainingsForDate,
                        showMonthPicker = false
                    )
                }
            }
            CalendarEvent.OpenMonthPicker -> {
                updateState { copy(showMonthPicker = true) }
            }
            CalendarEvent.CloseMonthPicker -> {
                updateState { copy(showMonthPicker = false) }
            }
            is CalendarEvent.CreateTraining -> {
                // Navigation handled by screen
            }
            is CalendarEvent.NavigateToTrainingDetail -> {
                // Navigation handled by screen
            }
            CalendarEvent.Refresh -> {
                loadTrainings()
            }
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
                                onSuccess = { allTrainings ->
                                    // Notes are strictly private to their creator.
                                    // If a NOTE has a trainerId set, it belongs to the trainer, not the client.
                                    val clientTrainings = allTrainings.filter { training ->
                                        training.trainingType != TrainingType.NOTE || training.trainerId == null
                                    }
                                    // Guardar todos los entrenamientos y filtrar según la fecha actual
                                    updateState {
                                        val currentSelectedDate = selectedDate
                                        val trainingsForDate = clientTrainings
                                            .filter { training ->
                                                val trainingDate = training.scheduledDate
                                                    .toLocalDateTime(TimeZone.currentSystemDefault()).date
                                                trainingDate == currentSelectedDate
                                            }
                                            .sortedForDisplay()
                                        copy(
                                            allTrainings = clientTrainings,
                                            trainings = trainingsForDate,
                                            isLoading = false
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
                    // Error manejado en loadTrainings
                }
            )
        }
    }

    private fun loadTrainings() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            // Get current user first
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user == null) {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Usuario no autenticado"
                            )
                        }
                        return@handleResult
                    }

                    // Get trainings for the user
                    val params = GetMyTrainingsUseCase.Params(
                        clientId = user.id,
                        status = null // Get all trainings regardless of status
                    )
                    val result = getMyTrainingsUseCase(params)
                    result.handleResult(
                        onSuccess = { allTrainings ->
                            // Notes are strictly private to their creator.
                            // If a NOTE has a trainerId set, it belongs to the trainer, not the client.
                            val clientTrainings = allTrainings.filter { training ->
                                training.trainingType != TrainingType.NOTE || training.trainerId == null
                            }
                            // Filter trainings for selected date, notes first then by date desc
                            val trainingsForDate = clientTrainings
                                .filter { training ->
                                    val trainingDate = training.scheduledDate
                                        .toLocalDateTime(TimeZone.currentSystemDefault()).date
                                    trainingDate == state.value.selectedDate
                                }
                                .sortedForDisplay()

                            updateState {
                                copy(
                                    allTrainings = clientTrainings,
                                    trainings = trainingsForDate,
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
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al obtener usuario"
                        )
                    }
                }
            )
        }
    }
}

/** Notes first, then trainings sorted by scheduledDate descending */
private fun List<Training>.sortedForDisplay(): List<Training> =
    sortedWith(compareByDescending<Training> { it.isNote }.thenByDescending { it.scheduledDate })

/**
 * State for Calendar screen
 */
data class CalendarState(
    val selectedDate: LocalDate,
    val allTrainings: List<Training> = emptyList(), // Todos los entrenamientos
    val trainings: List<Training> = emptyList(), // Entrenamientos filtrados por fecha
    val showMonthPicker: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null
) : UiState

/**
 * Events for Calendar screen
 */
sealed class CalendarEvent : UiEvent {
    data class SelectDate(val date: LocalDate) : CalendarEvent()
    data object OpenMonthPicker : CalendarEvent()
    data object CloseMonthPicker : CalendarEvent()
    data class CreateTraining(val date: LocalDate) : CalendarEvent()
    data class NavigateToTrainingDetail(val trainingId: String) : CalendarEvent()
    data object Refresh : CalendarEvent()
}
