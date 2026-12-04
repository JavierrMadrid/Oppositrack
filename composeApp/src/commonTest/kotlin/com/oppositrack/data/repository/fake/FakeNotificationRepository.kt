package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Notification
import com.oppositrack.domain.model.NotificationType
import com.oppositrack.domain.repository.NotificationRepository
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Fake in-memory de NotificationRepository para tests de casos de uso que
 * notifican (P-07). Registra cada notificación enviada y permite inspeccionarla.
 */
class FakeNotificationRepository : NotificationRepository {

    data class SentNotification(
        val userId: String,
        val type: NotificationType,
        val title: String,
        val message: String,
        val relatedEntityId: String?,
        val createdAt: Instant = Clock.System.now()
    )

    private val sent = mutableListOf<SentNotification>()

    override suspend fun getMyNotifications(
        userId: String,
        limit: Int
    ): Result<List<Notification>> = Result.success(emptyList())

    override suspend fun getUnreadCount(userId: String): Result<Int> = Result.success(0)

    override suspend fun markAsRead(notificationId: String): Result<Unit> = Result.success(Unit)

    override suspend fun markAllAsRead(userId: String): Result<Unit> = Result.success(Unit)

    override suspend fun deleteAllNotifications(userId: String): Result<Unit> =
        Result.success(Unit)

    override suspend fun createNotification(
        userId: String,
        type: NotificationType,
        title: String,
        message: String,
        relatedEntityId: String?
    ): Result<Unit> {
        sent.add(
            SentNotification(
                userId = userId,
                type = type,
                title = title,
                message = message,
                relatedEntityId = relatedEntityId
            )
        )
        return Result.success(Unit)
    }

    override suspend fun existsNotificationSince(
        userId: String,
        type: NotificationType,
        relatedEntityId: String,
        since: Instant
    ): Result<Boolean> {
        val exists = sent.any {
            it.userId == userId &&
                it.type == type &&
                it.relatedEntityId == relatedEntityId &&
                it.createdAt >= since
        }
        return Result.success(exists)
    }

    override suspend fun createNotificationsForClients(
        clientIds: List<String>,
        type: NotificationType,
        title: String,
        message: String,
        relatedEntityId: String?
    ): Result<Unit> {
        clientIds.forEach { clientId ->
            createNotification(clientId, type, title, message, relatedEntityId)
        }
        return Result.success(Unit)
    }

    // =========================================================================
    // HELPERS DE TEST
    // =========================================================================

    fun getAll(): List<SentNotification> = sent.toList()

    fun seed(notification: SentNotification) {
        sent.add(notification)
    }

    fun clear() {
        sent.clear()
    }
}
