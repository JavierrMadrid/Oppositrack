package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Notification
import com.oppositrack.domain.model.NotificationType
import kotlin.time.Instant

/**
 * Repository for in-app notifications
 */
interface NotificationRepository {

    /**
     * Get all notifications for a user, ordered by date (newest first)
     * Only returns notifications from the last 30 days
     */
    suspend fun getMyNotifications(userId: String, limit: Int = 50): Result<List<Notification>>

    /**
     * Get the count of unread notifications for a user
     */
    suspend fun getUnreadCount(userId: String): Result<Int>

    /**
     * Mark a single notification as read
     */
    suspend fun markAsRead(notificationId: String): Result<Unit>

    /**
     * Mark all unread notifications for a user as read (via RPC)
     */
    suspend fun markAllAsRead(userId: String): Result<Unit>

    /**
     * Delete all notifications for a user permanently.
     */
    suspend fun deleteAllNotifications(userId: String): Result<Unit>

    /**
     * Create one notification for a user. Used when a client notifies their
     * trainer (e.g. an adjustment request) or a trainer answers one client.
     */
    suspend fun createNotification(
        userId: String,
        type: NotificationType,
        title: String,
        message: String,
        relatedEntityId: String? = null
    ): Result<Unit>

    /**
     * True si el usuario ya tiene una notificacion de [type] para
     * [relatedEntityId] creada desde [since]. La usa P-16 para no repetir el
     * recordatorio del checklist mas de una vez al dia.
     */
    suspend fun existsNotificationSince(
        userId: String,
        type: NotificationType,
        relatedEntityId: String,
        since: Instant
    ): Result<Boolean>

    /**
     * Create a batch of notifications for multiple clients at once.
     * Used when a trainer assigns a training to multiple clients/groups.
     */
    suspend fun createNotificationsForClients(
        clientIds: List<String>,
        type: NotificationType,
        title: String,
        message: String,
        relatedEntityId: String? = null
    ): Result<Unit>
}
