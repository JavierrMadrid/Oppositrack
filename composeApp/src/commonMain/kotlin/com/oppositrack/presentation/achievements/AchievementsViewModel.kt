package com.oppositrack.presentation.achievements

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import kotlinx.coroutines.async
import kotlin.time.Clock

/**
 * ViewModel de la pantalla de logros (F-23).
 *
 * Carga el usuario actual y, en paralelo, sus entrenamientos y resultados.
 * Después delega el cálculo en [AchievementRules], que es puro y testeable.
 */
class AchievementsViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getMyTrainingsUseCase: GetMyTrainingsUseCase,
    private val testResultRepository: TestResultRepository
) : BaseViewModel<AchievementsState, AchievementsEvent>() {

    override fun initialState() = AchievementsState()

    init {
        load()
    }

    override fun onEvent(event: AchievementsEvent) {
        when (event) {
            AchievementsEvent.Refresh -> load()
        }
    }

    private fun load() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            val user = getCurrentUserUseCase().getOrNull()
            if (user == null) {
                updateState {
                    copy(
                        isLoading = false,
                        error = "No hemos podido identificar tu cuenta. Vuelve a iniciar sesión."
                    )
                }
                return@launch
            }

            val trainingsRequest = async {
                getMyTrainingsUseCase(GetMyTrainingsUseCase.Params(clientId = user.id))
            }
            val resultsRequest = async {
                testResultRepository.getTestResultsForClient(user.id)
            }

            val trainingsResult = trainingsRequest.await()
            val resultsResult = resultsRequest.await()

            val trainings = trainingsResult.getOrNull()
            val results = resultsResult.getOrNull()

            if (trainings == null || results == null) {
                val message = (trainingsResult as? Result.Error)?.message
                    ?: (resultsResult as? Result.Error)?.message
                    ?: "No hemos podido cargar tus logros. Inténtalo de nuevo."
                updateState { copy(isLoading = false, error = message) }
                return@launch
            }

            val achievements = AchievementRules.evaluateAchievements(
                trainings = trainings,
                results = results,
                now = Clock.System.now()
            )

            updateState {
                copy(
                    achievements = achievements,
                    unlockedCount = achievements.count { it.unlocked },
                    isLoading = false,
                    error = null
                )
            }
        }
    }
}

/**
 * UI State de la pantalla de logros.
 */
data class AchievementsState(
    val achievements: List<AchievementState> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val unlockedCount: Int = 0
) : UiState {
    val totalCount: Int get() = AchievementRules.definitions.size
}

/**
 * Eventos de la pantalla de logros.
 */
sealed class AchievementsEvent : UiEvent {
    data object Refresh : AchievementsEvent()
}
