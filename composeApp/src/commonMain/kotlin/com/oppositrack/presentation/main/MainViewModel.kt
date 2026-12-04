package com.oppositrack.presentation.main

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.widget.WidgetCache
import com.oppositrack.core.widget.refreshHomeWidget
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.AcceptLegalConsentUseCase
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.auth.GetLegalConsentStatusUseCase
import com.oppositrack.domain.usecase.auth.LogoutUseCase
import com.oppositrack.domain.usecase.invitation.PendingInvitationHandler
import com.oppositrack.domain.usecase.notification.GetUnreadNotificationCountUseCase
import com.oppositrack.domain.usecase.notification.RegisterPushTokenUseCase
import com.oppositrack.domain.usecase.notification.UnregisterPushTokenUseCase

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
    private val logoutUseCase: LogoutUseCase,
    private val registerPushTokenUseCase: RegisterPushTokenUseCase,
    private val unregisterPushTokenUseCase: UnregisterPushTokenUseCase,
    private val getLegalConsentStatusUseCase: GetLegalConsentStatusUseCase,
    private val acceptLegalConsentUseCase: AcceptLegalConsentUseCase,
    private val pendingInvitationHandler: PendingInvitationHandler,
    // P-20 · la caché del widget no debe sobrevivir al cierre de sesión
    private val widgetCache: WidgetCache = WidgetCache()
) : BaseViewModel<MainState, MainEvent>() {

    private var pendingInvitationProcessed = false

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
            MainEvent.AcceptLegalConsent -> acceptLegalConsent()
            MainEvent.ClearInvitationMessage -> updateState { copy(invitationMessage = null) }
        }
    }

    private fun logout() {
        launch {
            // Intentar borrar el token antes de invalidar la sesión. Si falla,
            // el logout continúa igualmente.
            unregisterPushTokenUseCase()
            logoutUseCase()
            // P-20 · el widget no debe seguir mostrando datos de la sesión cerrada.
            widgetCache.clear()
            refreshHomeWidget()
            // Navigate to Login even if the network call failed: the local
            // session is cleared and the user must be able to log in again.
            updateState { copy(navigateToLogin = true) }
        }
    }

    private fun registerPushToken() {
        launch {
            registerPushTokenUseCase()
        }
    }

    private fun checkLegalConsent() {
        launch {
            val accepted = getLegalConsentStatusUseCase().getOrNull() ?: false
            updateState { copy(needsLegalConsent = !accepted) }
            if (accepted) processPendingInvitation()
        }
    }

    private fun processPendingInvitation() {
        if (pendingInvitationProcessed) return
        pendingInvitationProcessed = true

        launch {
            val code = pendingInvitationHandler.getPendingCode().getOrNull()
            if (code.isNullOrBlank()) return@launch

            pendingInvitationHandler.joinCurrentUser(code).handleResult(
                onSuccess = { message ->
                    pendingInvitationHandler.clearPendingCode()
                    updateState { copy(invitationMessage = message) }
                },
                onError = { _, message ->
                    pendingInvitationHandler.clearPendingCode()
                    updateState {
                        copy(
                            invitationMessage = message
                                ?: "No se pudo usar el código de invitación"
                        )
                    }
                }
            )
        }
    }

    private fun acceptLegalConsent() {
        if (state.value.isAcceptingLegal) return

        updateState { copy(isAcceptingLegal = true, legalConsentError = null) }
        launch {
            acceptLegalConsentUseCase().handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            isAcceptingLegal = false,
                            needsLegalConsent = false,
                            legalConsentError = null
                        )
                    }
                    processPendingInvitation()
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isAcceptingLegal = false,
                            legalConsentError = message
                                ?: "No se pudo guardar el consentimiento"
                        )
                    }
                }
            )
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
                        registerPushToken()
                        checkLegalConsent()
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
    val unreadNotificationCount: Int = 0,
    val needsLegalConsent: Boolean = false,
    val isAcceptingLegal: Boolean = false,
    val legalConsentError: String? = null,
    val invitationMessage: String? = null
) : UiState

/**
 * Events for Main screen
 */
sealed class MainEvent : UiEvent {
    data class SelectTab(val tab: BottomNavTab) : MainEvent()
    data object Refresh : MainEvent()
    data object Logout : MainEvent()
    data object AcceptLegalConsent : MainEvent()
    data object ClearInvitationMessage : MainEvent()
}
