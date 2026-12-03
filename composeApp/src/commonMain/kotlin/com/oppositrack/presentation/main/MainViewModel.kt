package com.oppositrack.presentation.main

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.auth.LogoutUseCase
import com.oppositrack.domain.usecase.notification.GetUnreadNotificationCountUseCase

/**
 * ViewModel for Main screen with bottom navigation
 *
 * Responsibilities:
 * - Load current user to determine role (CLIENT/TRAINER)
 * - Track selected tab
 * - Provide user role to child screens
 */
class MainViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getUnreadNotificationCountUseCase: GetUnreadNotificationCountUseCase,
    private val logoutUseCase: LogoutUseCase
) : BaseViewModel<MainState, MainEvent>() {

    override fun initialState() = MainState()

    init {
        loadCurrentUser()
    }

    override fun onEvent(event: MainEvent) {
        when (event) {
            is MainEvent.SelectTab -> {
                updateState { copy(selectedTab = event.tab) }
            }
            MainEvent.Refresh -> {
                loadCurrentUser()
            }
            MainEvent.Logout -> logout()
        }
    }

    private fun logout() {
        launch {
            logoutUseCase()
            // Navigate to Login even if the network call failed: the local
            // session is cleared and the user must be able to log in again.
            updateState { copy(navigateToLogin = true) }
        }
    }

    fun refreshUnreadCount() {
        val userId = state.value.userId
        if (userId.isNotBlank()) loadUnreadCount(userId)
    }

    private fun loadUnreadCount(userId: String) {
        launch {
            val result = getUnreadNotificationCountUseCase(userId)
            result.handleResult(
                onSuccess = { count -> updateState { copy(unreadNotificationCount = count) } },
                onError = { _, _ -> }
            )
        }
    }

    private fun loadCurrentUser() {
        updateState { copy(isLoading = true) }
        launch {
            val result = getCurrentUserUseCase()
            result.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        // Set initial tab based on user role
                        val initialTab = when (user.role) {
                            UserRole.TRAINER -> BottomNavTab.CALENDAR
                            UserRole.CLIENT -> BottomNavTab.HOME
                        }

                        updateState {
                            copy(
                                userRole = user.role,
                                userId = user.id,
                                userName = user.name,
                                selectedTab = initialTab,
                                isLoading = false
                            )
                        }

                        // Load unread notification count in background
                        loadUnreadCount(user.id)
                    } else {
                        updateState { copy(isLoading = false, navigateToLogin = true) }
                    }
                },
                onError = { _, _ ->
                    updateState { copy(isLoading = false, navigateToLogin = true) }
                }
            )
        }
    }
}

/**
 * State for Main screen
 * Initial tab is set based on user role:
 * - CLIENT: HOME
 * - TRAINER: CALENDAR
 */
data class MainState(
    val userRole: UserRole? = null,
    val userId: String = "",
    val userName: String = "",
    val selectedTab: BottomNavTab = BottomNavTab.HOME, // Default, will be updated based on role
    val isLoading: Boolean = true,
    val navigateToLogin: Boolean = false,
    val unreadNotificationCount: Int = 0
) : UiState

/**
 * Events for Main screen
 */
sealed class MainEvent : UiEvent {
    data class SelectTab(val tab: BottomNavTab) : MainEvent()
    data object Refresh : MainEvent()
    data object Logout : MainEvent()
}
