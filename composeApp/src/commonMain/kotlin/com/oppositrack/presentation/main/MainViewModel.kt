package com.oppositrack.presentation.main

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * ViewModel for Main screen with bottom navigation
 *
 * Responsibilities:
 * - Load current user to determine role (CLIENT/TRAINER)
 * - Track selected tab
 * - Provide user role to child screens
 */
class MainViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase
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
                    } else {
                        updateState { copy(isLoading = false) }
                        // TODO: Handle null user - navigate to login
                    }
                },
                onError = { _, _ ->
                    updateState { copy(isLoading = false) }
                    // TODO: Handle error - maybe navigate to login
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
    val isLoading: Boolean = true
) : UiState

/**
 * Events for Main screen
 */
sealed class MainEvent : UiEvent {
    data class SelectTab(val tab: BottomNavTab) : MainEvent()
    data object Refresh : MainEvent()
}
