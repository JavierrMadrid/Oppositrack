package com.oppositrack.presentation.profile

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.UserRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.opposition.GetOppositionByIdUseCase
import com.oppositrack.domain.usecase.trainer.CreateTrainerInvitationUseCase
import com.oppositrack.domain.usecase.trainer.JoinTrainerByCodeUseCase
import com.oppositrack.domain.usecase.user.GetUserByIdUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest

/**
 * ViewModel for Profile screen
 *
 * Features:
 * - Shows user profile information and subscription
 * - TRAINER: generates shareable one-time invitation codes via [CreateTrainerInvitationUseCase]
 * - CLIENT: accepts trainer invitation by 8-char code via [JoinTrainerByCodeUseCase]
 * - Opposition name for CLIENT users
 * - Reactive user change observation
 */
class ProfileViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getOppositionByIdUseCase: GetOppositionByIdUseCase,
    private val getUserByIdUseCase: GetUserByIdUseCase,
    private val userRepository: UserRepository,
    private val createTrainerInvitationUseCase: CreateTrainerInvitationUseCase,
    private val joinTrainerByCodeUseCase: JoinTrainerByCodeUseCase
) : BaseViewModel<ProfileState, ProfileEvent>() {

    override fun initialState() = ProfileState()

    init {
        loadProfile()
        observeUserChanges()
    }

    override fun onEvent(event: ProfileEvent) {
        when (event) {
            ProfileEvent.Refresh -> loadProfile()
            ProfileEvent.EditProfile -> { /* Navigation handled by screen */ }
            ProfileEvent.Logout -> { /* Navigation handled by screen */ }
            ProfileEvent.ManageGroups -> { /* Navigation handled by screen */ }
            ProfileEvent.InviteClient -> createInvitation()
            ProfileEvent.SelectOpposition -> { /* Navigation handled by screen */ }
            ProfileEvent.Calls -> { /* Navigation handled by screen */ }
            ProfileEvent.ViewTrainerInfo -> { /* Navigation handled by screen */ }
            ProfileEvent.ClearShareCode -> updateState { copy(pendingShareCode = null) }
            ProfileEvent.ClearShareError -> updateState { copy(shareError = null) }
            ProfileEvent.ShowInvitationDialog -> updateState { copy(showInvitationDialog = true) }
            ProfileEvent.DismissInvitationDialog -> updateState {
                copy(showInvitationDialog = false, invitationCodeInput = "", invitationError = null)
            }
            is ProfileEvent.InvitationCodeChanged -> updateState {
                copy(invitationCodeInput = event.code.uppercase().take(8), invitationError = null)
            }
            ProfileEvent.AcceptInvitation -> acceptInvitation()
            ProfileEvent.ClearInvitationSuccess -> updateState { copy(invitationSuccess = false) }
        }
    }

    private fun observeUserChanges() {
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        userRepository.observeUserProfile(user.id).collectLatest { result ->
                            result.handleResult(
                                onSuccess = { updatedUser ->
                                    updateState { copy(user = updatedUser) }

                                    if (updatedUser.role == UserRole.CLIENT && updatedUser.oppositionId != null) {
                                        loadOpposition(updatedUser.oppositionId)
                                    } else {
                                        updateState { copy(oppositionName = null) }
                                    }

                                    if (updatedUser.role == UserRole.CLIENT && updatedUser.trainerId != null) {
                                        loadTrainerInfo(updatedUser.trainerId)
                                    } else {
                                        updateState { copy(trainer = null) }
                                    }
                                },
                                onError = { _, _ -> }
                            )
                        }
                    }
                },
                onError = { _, _ -> }
            )
        }
    }

    private fun loadProfile() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            val result = getCurrentUserUseCase()
            result.handleResult(
                onSuccess = { user ->
                    updateState { copy(user = user, isLoading = false) }

                    coroutineScope {
                        val oppositionDeferred =
                            if (user?.role == UserRole.CLIENT && user.oppositionId != null) {
                                async { loadOpposition(user.oppositionId) }
                            } else null

                        val trainerDeferred = user?.trainerId?.let { trainerId ->
                            async { loadTrainerInfo(trainerId) }
                        }

                        oppositionDeferred?.await()
                        trainerDeferred?.await()
                    }
                },
                onError = { _, message ->
                    updateState { copy(isLoading = false, error = message ?: "Error al cargar perfil") }
                }
            )
        }
    }

    private suspend fun loadOpposition(oppositionId: String) {
        val result = getOppositionByIdUseCase(oppositionId)
        result.handleResult(
            onSuccess = { opposition -> updateState { copy(oppositionName = opposition.name) } },
            onError = { _, _ -> }
        )
    }

    private suspend fun loadTrainerInfo(trainerId: String) {
        val result = getUserByIdUseCase(trainerId)
        result.handleResult(
            onSuccess = { trainer -> updateState { copy(trainer = trainer) } },
            onError = { _, _ -> }
        )
    }

    /** TRAINER: generate a new one-time shareable invitation code */
    private fun createInvitation() {
        val userId = state.value.user?.id ?: return
        updateState { copy(isCreatingInvitation = true, shareError = null) }
        launch {
            val result = createTrainerInvitationUseCase(userId)
            result.handleResult(
                onSuccess = { invitation ->
                    updateState {
                        copy(isCreatingInvitation = false, pendingShareCode = invitation.invitationCode)
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isCreatingInvitation = false,
                            shareError = message ?: "Error al generar el código de invitación"
                        )
                    }
                }
            )
        }
    }

    /** CLIENT: accept a trainer invitation by entering the 8-char code */
    private fun acceptInvitation() {
        val code = state.value.invitationCodeInput.trim().uppercase()
        if (code.length != 8) {
            updateState { copy(invitationError = "El código debe tener 8 caracteres") }
            return
        }

        updateState { copy(isAcceptingInvitation = true, invitationError = null) }
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user == null) {
                        updateState {
                            copy(isAcceptingInvitation = false, invitationError = "Usuario no autenticado")
                        }
                        return@handleResult
                    }
                    val result = joinTrainerByCodeUseCase(
                        JoinTrainerByCodeUseCase.Params(
                            clientId = user.id,
                            trainerCode = code
                        )
                    )
                    result.handleResult(
                        onSuccess = {
                            updateState {
                                copy(
                                    isAcceptingInvitation = false,
                                    showInvitationDialog = false,
                                    invitationCodeInput = "",
                                    invitationError = null,
                                    invitationSuccess = true
                                )
                            }
                        },
                        onError = { _, message ->
                            updateState {
                                copy(
                                    isAcceptingInvitation = false,
                                    invitationError = message ?: "Código de invitación no válido"
                                )
                            }
                        }
                    )
                },
                onError = { _, message ->
                    updateState {
                        copy(isAcceptingInvitation = false, invitationError = message ?: "Error al obtener usuario")
                    }
                }
            )
        }
    }
}

data class ProfileState(
    val user: User? = null,
    val oppositionName: String? = null,
    val trainer: User? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    // TRAINER: share code flow
    val isCreatingInvitation: Boolean = false,
    val pendingShareCode: String? = null,  // when set, ProfileScreen opens share sheet
    val shareError: String? = null,        // shown as Snackbar when invite creation fails
    // CLIENT: accept trainer invitation
    val showInvitationDialog: Boolean = false,
    val invitationCodeInput: String = "",
    val invitationError: String? = null,
    val isAcceptingInvitation: Boolean = false,
    val invitationSuccess: Boolean = false
) : UiState {
    val userName: String get() = user?.name ?: ""
    val userEmail: String get() = user?.email ?: ""
    val userRole: UserRole get() = user?.role ?: UserRole.CLIENT
    val subscriptionType: SubscriptionType get() = user?.subscriptionType ?: SubscriptionType.FREE
    val isTrainer: Boolean get() = userRole == UserRole.TRAINER
    val hasTrainerAssigned: Boolean get() = user?.hasTrainerAssigned == true
    val trainerName: String get() = trainer?.name ?: "Sin asignar"
}

sealed class ProfileEvent : UiEvent {
    data object Refresh : ProfileEvent()
    data object EditProfile : ProfileEvent()
    data object Logout : ProfileEvent()
    data object ManageGroups : ProfileEvent()
    data object InviteClient : ProfileEvent()
    data object ClearShareCode : ProfileEvent()
    data object ClearShareError : ProfileEvent()
    data object SelectOpposition : ProfileEvent()
    data object Calls : ProfileEvent()
    data object ViewTrainerInfo : ProfileEvent()
    data object ShowInvitationDialog : ProfileEvent()
    data object DismissInvitationDialog : ProfileEvent()
    data class InvitationCodeChanged(val code: String) : ProfileEvent()
    data object AcceptInvitation : ProfileEvent()
    data object ClearInvitationSuccess : ProfileEvent()
}
