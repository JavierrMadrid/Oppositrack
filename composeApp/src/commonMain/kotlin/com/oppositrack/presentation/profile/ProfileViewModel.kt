package com.oppositrack.presentation.profile

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.opposition.GetOppositionByIdUseCase
import com.oppositrack.domain.usecase.user.GetUserByIdUseCase
import com.oppositrack.domain.repository.UserRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest

/**
 * ViewModel for Profile screen
 *
 * Features:
 * - Shows user profile information
 * - Avatar, name, email, role
 * - Subscription information
 * - Opposition name for CLIENT users
 * - Logout functionality
 * - Observa cambios de usuario de forma reactiva
 */
class ProfileViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getOppositionByIdUseCase: GetOppositionByIdUseCase,
    private val getUserByIdUseCase: GetUserByIdUseCase,
    private val userRepository: UserRepository
) : BaseViewModel<ProfileState, ProfileEvent>() {

    override fun initialState() = ProfileState()

    init {
        loadProfile()
        observeUserChanges()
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
            ProfileEvent.InviteClient -> {
                // Navigation handled by screen (TRAINER only)
            }
            ProfileEvent.SelectOpposition -> {
                // Navigation handled by screen (CLIENT only)
            }
            ProfileEvent.ViewTrainerInfo -> {
                // Navigation handled by screen (CLIENT only)
            }
        }
    }

    /**
     * Observa cambios en el usuario de forma reactiva
     * Se actualiza automáticamente cuando cambia la oposición o el entrenador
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
                                    updateState { copy(user = updatedUser) }

                                    // Cargar nombre de oposición si cambió
                                    if (updatedUser.role == UserRole.CLIENT && updatedUser.oppositionId != null) {
                                        loadOpposition(updatedUser.oppositionId)
                                    } else {
                                        updateState { copy(oppositionName = null) }
                                    }

                                    // Cargar info del entrenador si cambió
                                    if (updatedUser.role == UserRole.CLIENT && updatedUser.trainerId != null) {
                                        loadTrainerInfo(updatedUser.trainerId)
                                    } else {
                                        updateState { copy(trainer = null) }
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
                    // Error manejado en loadProfile
                }
            )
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

                    // Load opposition and trainer in parallel for better performance
                    coroutineScope {
                        val oppositionDeferred = if (user?.role == UserRole.CLIENT && user.oppositionId != null) {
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

    private suspend fun loadOpposition(oppositionId: String) {
        val result = getOppositionByIdUseCase(oppositionId)
        result.handleResult(
            onSuccess = { opposition ->
                updateState { copy(oppositionName = opposition.name) }
            },
            onError = { _, _ ->
                // No mostramos error aquí, solo no se muestra el nombre
            }
        )
    }

    /**
     * Load trainer information
     */
    private suspend fun loadTrainerInfo(trainerId: String) {
        val result = getUserByIdUseCase(trainerId)
        result.handleResult(
            onSuccess = { trainer ->
                updateState { copy(trainer = trainer) }
            },
            onError = { _, _ ->
                // Silently fail, not critical for profile screen
            }
        )
    }
}

/**
 * State for Profile screen
 */
data class ProfileState(
    val user: User? = null,
    val oppositionName: String? = null,
    val trainer: User? = null,  // Assigned trainer (for CLIENTs)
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

    val hasTrainerAssigned: Boolean
        get() = user?.hasTrainerAssigned == true

    val trainerName: String
        get() = trainer?.name ?: "Sin asignar"
}

/**
 * Events for Profile screen
 */
sealed class ProfileEvent : UiEvent {
    data object Refresh : ProfileEvent()
    data object EditProfile : ProfileEvent()
    data object Logout : ProfileEvent()
    data object ManageGroups : ProfileEvent()  // TRAINER only
    data object InviteClient : ProfileEvent()  // TRAINER only
    data object SelectOpposition : ProfileEvent()  // CLIENT only
    data object ViewTrainerInfo : ProfileEvent()  // CLIENT only - view assigned trainer
}
