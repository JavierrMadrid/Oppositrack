package com.oppositrack.presentation.trainer

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.User
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.GetMyGroupsUseCase
import com.oppositrack.domain.usecase.trainer.UnlinkFromTrainerUseCase
import com.oppositrack.domain.usecase.user.GetUserByIdUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * ViewModel for TrainerInfo screen
 * Loads trainer information and client's group memberships
 */
class TrainerInfoViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getUserByIdUseCase: GetUserByIdUseCase,
    private val getMyGroupsUseCase: GetMyGroupsUseCase,
    private val unlinkFromTrainerUseCase: UnlinkFromTrainerUseCase
) : BaseViewModel<TrainerInfoState, TrainerInfoEvent>() {

    override fun initialState() = TrainerInfoState()

    // Stored so we can reference them during unlink
    private var currentClientId: String? = null
    private var currentTrainerId: String? = null

    init {
        loadTrainerInfo()
    }

    override fun onEvent(event: TrainerInfoEvent) {
        when (event) {
            TrainerInfoEvent.Refresh -> loadTrainerInfo()
            TrainerInfoEvent.RequestUnlink -> updateState { copy(showUnlinkDialog = true) }
            TrainerInfoEvent.DismissUnlink -> updateState { copy(showUnlinkDialog = false) }
            TrainerInfoEvent.ConfirmUnlink -> unlinkFromTrainer()
        }
    }

    private fun loadTrainerInfo() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            val currentUserResult = getCurrentUserUseCase()
            currentUserResult.handleResult(
                onSuccess = { client ->
                    if (client == null) {
                        updateState { copy(isLoading = false, error = "Usuario no autenticado") }
                        return@handleResult
                    }

                    if (client.trainerId == null) {
                        updateState {
                            copy(isLoading = false, error = "No tienes un entrenador asignado")
                        }
                        return@handleResult
                    }

                    currentClientId = client.id
                    currentTrainerId = client.trainerId

                    coroutineScope {
                        val trainerDeferred = async { getUserByIdUseCase(client.trainerId) }
                        val groupsDeferred = async {
                            getMyGroupsUseCase(
                                GetMyGroupsUseCase.Params(userId = client.id, isTrainer = false)
                            )
                        }

                        val trainerResult = trainerDeferred.await()
                        val groupsResult = groupsDeferred.await()

                        trainerResult.handleResult(
                            onSuccess = { trainer ->
                                updateState {
                                    copy(
                                        trainer = trainer,
                                        clientName = client.name,
                                        clientEmail = client.email,
                                        isLoading = false,
                                        error = null
                                    )
                                }
                            },
                            onError = { _, message ->
                                updateState {
                                    copy(
                                        isLoading = false,
                                        error = message ?: "Error al cargar información del entrenador"
                                    )
                                }
                            }
                        )

                        groupsResult.handleResult(
                            onSuccess = { groups ->
                                updateState { copy(groups = groups) }
                            },
                            onError = { _, _ ->
                                // Silently ignore — groups section simply stays empty
                            }
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(isLoading = false, error = message ?: "Error al obtener usuario actual")
                    }
                }
            )
        }
    }

    private fun unlinkFromTrainer() {
        val clientId = currentClientId ?: return
        val trainerId = currentTrainerId ?: return

        updateState { copy(showUnlinkDialog = false, isUnlinking = true) }

        launch {
            val result = unlinkFromTrainerUseCase(
                UnlinkFromTrainerUseCase.Params(clientId = clientId, trainerId = trainerId)
            )
            result.handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            isUnlinking = false,
                            trainer = null,
                            groups = emptyList(),
                            unlinkSuccess = true
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isUnlinking = false,
                            unlinkError = message ?: "Error al desvincularse del entrenador"
                        )
                    }
                }
            )
        }
    }
}

/**
 * State for TrainerInfo screen
 */
data class TrainerInfoState(
    val trainer: User? = null,
    val clientName: String = "",
    val clientEmail: String = "",
    val groups: List<TrainerGroup> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val showUnlinkDialog: Boolean = false,
    val isUnlinking: Boolean = false,
    val unlinkSuccess: Boolean = false,
    val unlinkError: String? = null
) : UiState

/**
 * Events for TrainerInfo screen
 */
sealed class TrainerInfoEvent : UiEvent {
    data object Refresh : TrainerInfoEvent()
    data object RequestUnlink : TrainerInfoEvent()
    data object DismissUnlink : TrainerInfoEvent()
    data object ConfirmUnlink : TrainerInfoEvent()
}
