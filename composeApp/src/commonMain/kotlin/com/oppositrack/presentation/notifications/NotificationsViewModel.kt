package com.oppositrack.presentation.notifications

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Notification
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.notification.DeleteAllNotificationsUseCase
import com.oppositrack.domain.usecase.notification.GetMyNotificationsUseCase
import com.oppositrack.domain.usecase.notification.MarkAllNotificationsReadUseCase
import com.oppositrack.domain.usecase.notification.MarkNotificationReadUseCase

class NotificationsViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getMyNotificationsUseCase: GetMyNotificationsUseCase,
    private val markNotificationReadUseCase: MarkNotificationReadUseCase,
    private val markAllNotificationsReadUseCase: MarkAllNotificationsReadUseCase,
    private val deleteAllNotificationsUseCase: DeleteAllNotificationsUseCase
) : BaseViewModel<NotificationsState, NotificationsEvent>() {

    // Guard para evitar que loadNotifications sobreescriba updates optimistas
    private var isMarking = false

    override fun initialState() = NotificationsState()

    init {
        load()
    }

    override fun onEvent(event: NotificationsEvent) {
        when (event) {
            NotificationsEvent.Refresh -> load()
            is NotificationsEvent.MarkRead -> markRead(event.notificationId)
            NotificationsEvent.MarkAllRead -> markAllRead()
            NotificationsEvent.DeleteAll -> deleteAll()
        }
    }

    private fun load() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user == null) {
                        updateState { copy(isLoading = false, error = "Usuario no encontrado") }
                        return@handleResult
                    }
                    updateState { copy(currentUserId = user.id) }
                    loadNotifications(user.id)
                },
                onError = { _, message ->
                    updateState { copy(isLoading = false, error = message) }
                }
            )
        }
    }

    private suspend fun loadNotifications(userId: String) {
        if (isMarking) return  // no sobreescribir durante un update optimista
        val result = getMyNotificationsUseCase(GetMyNotificationsUseCase.Params(userId))
        result.handleResult(
            onSuccess = { notifications ->
                if (!isMarking) {  // doble check tras await
                    updateState {
                        copy(
                            notifications = notifications,
                            isLoading = false,
                            unreadCount = notifications.count { !it.isRead }
                        )
                    }
                }
            },
            onError = { _, message ->
                updateState { copy(isLoading = false, error = message) }
            }
        )
    }

    private fun markRead(notificationId: String) {
        isMarking = true
        updateState {
            copy(
                notifications = notifications.map {
                    if (it.id == notificationId) it.copy(isRead = true) else it
                },
                unreadCount = (unreadCount - 1).coerceAtLeast(0)
            )
        }
        launch {
            val result = markNotificationReadUseCase(notificationId)
            isMarking = false
            result.handleResult(
                onSuccess = {
                    // Recargar desde servidor para confirmar que se guardó
                    state.value.currentUserId?.let { loadNotifications(it) }
                },
                onError = { _, _ ->
                    state.value.currentUserId?.let { loadNotifications(it) }
                }
            )
        }
    }

    private fun markAllRead() {
        val userId = state.value.currentUserId ?: return
        isMarking = true
        updateState {
            copy(
                notifications = notifications.map { it.copy(isRead = true) },
                unreadCount = 0
            )
        }
        launch {
            val result = markAllNotificationsReadUseCase(userId)
            isMarking = false
            result.handleResult(
                onSuccess = {
                    // Recargar desde servidor para confirmar que se guardó
                    loadNotifications(userId)
                },
                onError = { _, _ ->
                    loadNotifications(userId)
                }
            )
        }
    }

    private fun deleteAll() {
        val userId = state.value.currentUserId ?: return
        // Optimistic update: clear list immediately
        updateState { copy(notifications = emptyList(), unreadCount = 0) }
        launch {
            deleteAllNotificationsUseCase(userId)
        }
    }
}

data class NotificationsState(
    val notifications: List<Notification> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val unreadCount: Int = 0,
    val currentUserId: String? = null
) : UiState

sealed class NotificationsEvent : UiEvent {
    data object Refresh : NotificationsEvent()
    data class MarkRead(val notificationId: String) : NotificationsEvent()
    data object MarkAllRead : NotificationsEvent()
    data object DeleteAll : NotificationsEvent()
}
