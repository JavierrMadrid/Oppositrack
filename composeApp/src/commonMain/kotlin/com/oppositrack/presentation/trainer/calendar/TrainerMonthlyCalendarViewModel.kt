package com.oppositrack.presentation.trainer.calendar

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.trainer.GetTrainerClientsUseCase
import com.oppositrack.presentation.calendar.MonthlyCalendarEvent
import com.oppositrack.presentation.calendar.MonthlyCalendarState
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * ViewModel for the trainer's full-screen monthly calendar.
 *
 * Shows all trainings visible to the trainer for the displayed month:
 * - Trainer-assigned trainings (trainer_id = current user)
 * - Client self-created trainings (FREE / TEST_SIMULATION)
 *
 * Cache TTL: 5 minutes.
 */
class TrainerMonthlyCalendarViewModel(
    private val initialYear: Int,
    private val initialMonth: Int,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getTrainerClientsUseCase: GetTrainerClientsUseCase,
    private val trainingRepository: TrainingRepository
) : BaseViewModel<MonthlyCalendarState, MonthlyCalendarEvent>() {

    companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
        private var cachedAt: Instant? = null
        private var cachedTrainerId: String? = null
        private var cachedTrainings: List<Training>? = null

        private fun isCacheValid(trainerId: String): Boolean {
            val at = cachedAt ?: return false
            val ageMs = (Clock.System.now() - at).inWholeMilliseconds
            return cachedTrainerId == trainerId && ageMs < CACHE_TTL_MS
        }

        fun invalidateCache() {
            cachedAt = null
            cachedTrainerId = null
            cachedTrainings = null
        }
    }

    override fun initialState() = MonthlyCalendarState(
        year = initialYear,
        month = initialMonth
    )

    init {
        loadTrainings()
    }

    override fun onEvent(event: MonthlyCalendarEvent) {
        when (event) {
            MonthlyCalendarEvent.PrevMonth -> {
                val newDate = state.value.firstDayOfMonth.plus(-1, DateTimeUnit.MONTH)
                updateState { copy(year = newDate.year, month = newDate.month.number) }
                applyCurrentMonthFilter()
            }
            MonthlyCalendarEvent.NextMonth -> {
                val newDate = state.value.firstDayOfMonth.plus(1, DateTimeUnit.MONTH)
                updateState { copy(year = newDate.year, month = newDate.month.number) }
                applyCurrentMonthFilter()
            }
            MonthlyCalendarEvent.Refresh -> {
                invalidateCache()
                loadTrainings()
            }
        }
    }

    private fun applyCurrentMonthFilter() {
        val cached = cachedTrainings
        val cachedId = cachedTrainerId
        if (cached != null && cachedId != null && isCacheValid(cachedId)) {
            filterAndUpdateState(cached)
        } else {
            loadTrainings()
        }
    }

    private fun loadTrainings() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            val userResult = getCurrentUserUseCase()
            val trainerId = when (userResult) {
                is Result.Success -> userResult.data?.id
                else -> null
            }
            if (trainerId == null) {
                updateState { copy(isLoading = false, error = "Usuario no autenticado") }
                return@launch
            }

            if (isCacheValid(trainerId)) {
                filterAndUpdateState(cachedTrainings!!)
                return@launch
            }

            // Fetch trainer-assigned + client self-created trainings in parallel
            val trainings = try {
                coroutineScope {
                    val trainerDeferred = async { trainingRepository.getTrainingsForTrainer(trainerId) }
                    val clientsDeferred = async { getTrainerClientsUseCase(trainerId) }

                    val trainerTrainings = trainerDeferred.await()
                        .let { if (it is Result.Success) it.data else emptyList() }

                    val clientIds = clientsDeferred.await()
                        .let { if (it is Result.Success) it.data.map { c -> c.id } else emptyList() }

                    val clientTrainings = if (clientIds.isNotEmpty()) {
                        trainingRepository.getTrainingsForClients(clientIds)
                            .let { if (it is Result.Success) it.data else emptyList() }
                            .filter { it.trainingType != TrainingType.NOTE }
                    } else emptyList()

                    val allMerged = (trainerTrainings + clientTrainings).distinctBy { it.id }
                    allMerged
                }
            } catch (_: Exception) {
                updateState { copy(isLoading = false, error = "Error al cargar entrenamientos") }
                return@launch
            }

            cachedAt = Clock.System.now()
            cachedTrainerId = trainerId
            cachedTrainings = trainings
            filterAndUpdateState(trainings)
        }
    }

    private fun filterAndUpdateState(allTrainings: List<Training>) {
        val s = state.value
        val filtered = allTrainings.filter { training ->
            val d = training.scheduledDate.toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault())
            d.year == s.year && d.month.number == s.month
        }
        val byDay = filtered.groupBy { training ->
            training.scheduledDate
                .toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault()).day
        }
        updateState { copy(trainingsByDay = byDay, isLoading = false) }
    }
}
