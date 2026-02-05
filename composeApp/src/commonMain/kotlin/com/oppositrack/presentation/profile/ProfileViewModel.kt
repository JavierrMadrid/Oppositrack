package com.oppositrack.presentation.profile

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * ViewModel for Profile screen
 *
 * Features:
 * - Shows user profile information
 * - Avatar, name, email, role
 * - Subscription information
 * - Logout functionality
 */
class ProfileViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase
) : BaseViewModel<ProfileState, ProfileEvent>() {

    override fun initialState() = ProfileState()

    init {
        loadProfile()
    }

    override fun onEvent(event: ProfileEvent) {
        when (event) {
            ProfileEvent.Refresh -> loadProfile()
            ProfileEvent.EditProfile -> {
                // Navigation handled by screen
            }
            ProfileEvent.Logout -> {
                // Navigation handled by screen
            }
            ProfileEvent.ManageGroups -> {
                // Navigation handled by screen (TRAINER only)
            }
            ProfileEvent.SelectOpposition -> {
                // Navigation handled by screen (CLIENT only)
            }
        }
    }

    private fun loadProfile() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            val result = getCurrentUserUseCase()
            result.handleResult(
                onSuccess = { user ->
                    updateState {
                        copy(
                            user = user,
                            isLoading = false
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al cargar perfil"
                        )
                    }
                }
            )
        }
    }
}

/**
 * State for Profile screen
 */
data class ProfileState(
    val user: User? = null,
    val isLoading: Boolean = true,
    val error: String? = null
) : UiState {
    val userName: String
        get() = user?.name ?: ""

    val userEmail: String
        get() = user?.email ?: ""

    val userRole: UserRole
        get() = user?.role ?: UserRole.CLIENT

    val subscriptionType: SubscriptionType
        get() = user?.subscriptionType ?: SubscriptionType.FREE

    val isTrainer: Boolean
        get() = userRole == UserRole.TRAINER
}

/**
 * Events for Profile screen
 */
sealed class ProfileEvent : UiEvent {
    data object Refresh : ProfileEvent()
    data object EditProfile : ProfileEvent()
    data object Logout : ProfileEvent()
    data object ManageGroups : ProfileEvent()  // TRAINER only
    data object SelectOpposition : ProfileEvent()  // CLIENT only
}
