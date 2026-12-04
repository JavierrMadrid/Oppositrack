package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Notification
import com.oppositrack.domain.model.NotificationType
import com.oppositrack.domain.repository.NotificationRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Count
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Supabase implementation of NotificationRepository
 *
 * Uses in-app notifications stored in the `notifications` table.
 * Retention: only notifications from the last 30 days are shown.
 *
 * DB schema columns: id, user_id, type, title, message, related_entity_id,
 *                    read, read_at, created_at
 *  NOTE: the boolean column is named "read" (not "is_read")
 */
class NotificationRepositoryImp : NotificationRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

    override suspend fun getMyNotifications(userId: String, limit: Int): Result<List<Notification>> {
        return try {
            val cutoffDate = Clock.System.now().minus(30.days).toString()

            val data = postgrest
                .from("notifications")
                .select {
                    filter {
                        eq("user_id", userId)
                        gte("created_at", cutoffDate)
                    }
                    order("created_at", Order.DESCENDING)
                    limit(limit.toLong())
                }
                .decodeList<NotificationDto>()

            Result.success(data.map { it.toDomain() })
        } catch (e: Exception) {
            Result.error(e, "Error al cargar notificaciones")
        }
    }

    override suspend fun getUnreadCount(userId: String): Result<Int> {
        return try {
            val cutoffDate = Clock.System.now().minus(30.days).toString()

            // HEAD + count=exact: PostgREST devuelve el total en Content-Range
            // sin enviar las filas. Antes se descargaban todas las no leídas
            // solo para contarlas.
            val result = postgrest
                .from("notifications")
                .select {
                    filter {
                        eq("user_id", userId)
                        eq("read", false)          // columna real: "read"
                        gte("created_at", cutoffDate)
                    }
                    count(Count.EXACT)
                    head = true
                }

            Result.success((result.countOrNull() ?: 0L).toInt())
        } catch (e: Exception) {
            Result.error(e, "Error al obtener conteo de notificaciones")
        }
    }

    override suspend fun markAsRead(notificationId: String): Result<Unit> {
        return try {
            withContext(NonCancellable) {
                postgrest
                    .from("notifications")
                    .update(NotificationUpdateDto(isRead = true)) {
                        filter { eq("id", notificationId) }
                    }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            println("ERROR markAsRead: ${e.message}")
            Result.error(e, "Error al marcar notificación como leída")
        }
    }

    override suspend fun markAllAsRead(userId: String): Result<Unit> {
        return try {
            withContext(NonCancellable) {
                postgrest
                    .from("notifications")
                    .update(NotificationUpdateDto(isRead = true)) {
                        filter {
                            eq("user_id", userId)
                            eq("read", false)      // columna real: "read"
                        }
                    }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            println("ERROR markAllAsRead: ${e.message}")
            Result.error(e, "Error al marcar todas las notificaciones como leídas")
        }
    }

    override suspend fun deleteAllNotifications(userId: String): Result<Unit> {
        return try {
            postgrest
                .from("notifications")
                .delete {
                    filter {
                        eq("user_id", userId)
                    }
                }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al eliminar notificaciones")
        }
    }

    override suspend fun createNotification(
        userId: String,
        type: NotificationType,
        title: String,
        message: String,
        relatedEntityId: String?
    ): Result<Unit> {
        return try {
            postgrest
                .from("notifications")
                .insert(
                    NotificationInsertDto(
                        userId = userId,
                        type = type.name,
                        title = title,
                        message = message,
                        relatedEntityId = relatedEntityId
                    )
                )

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al crear la notificación")
        }
    }

    override suspend fun existsNotificationSince(
        userId: String,
        type: NotificationType,
        relatedEntityId: String,
        since: Instant
    ): Result<Boolean> {
        return try {
            val rows = postgrest
                .from("notifications")
                .select {
                    filter {
                        eq("user_id", userId)
                        eq("type", type.name)
                        eq("related_entity_id", relatedEntityId)
                        gte("created_at", since.toString())
                    }
                    limit(1)
                }
                .decodeList<NotificationDto>()

            Result.success(rows.isNotEmpty())
        } catch (e: Exception) {
            Result.error(e, "Error al comprobar el recordatorio")
        }
    }

    override suspend fun createNotificationsForClients(
        clientIds: List<String>,
        type: NotificationType,
        title: String,
        message: String,
        relatedEntityId: String?
    ): Result<Unit> {
        if (clientIds.isEmpty()) return Result.success(Unit)

        return try {
            val notifications = clientIds.map { clientId ->
                NotificationInsertDto(
                    userId = clientId,
                    type = type.name,
                    title = title,
                    message = message,
                    relatedEntityId = relatedEntityId
                )
            }

            postgrest
                .from("notifications")
                .insert(notifications)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al crear notificaciones")
        }
    }

    // =========================================================================
    // DTOs
    // =========================================================================

    @Serializable
    private data class NotificationDto(
        @SerialName("id") val id: String,
        @SerialName("user_id") val userId: String,
        @SerialName("type") val type: String,
        @SerialName("title") val title: String,
        @SerialName("message") val message: String,
        @SerialName("read") val isRead: Boolean = false,          // columna real: "read"
        @SerialName("related_entity_id") val relatedEntityId: String? = null,
        @SerialName("created_at") val createdAt: String
    ) {
        fun toDomain(): Notification = Notification(
            id = id,
            userId = userId,
            type = try {
                NotificationType.valueOf(type)
            } catch (_: IllegalArgumentException) {
                NotificationType.GENERAL
            },
            title = title,
            message = message,
            isRead = isRead,
            relatedEntityId = relatedEntityId,
            readAt = null,
            createdAt = Instant.parse(createdAt)
        )
    }

    @Serializable
    private data class NotificationInsertDto(
        @SerialName("user_id") val userId: String,
        @SerialName("type") val type: String,
        @SerialName("title") val title: String,
        @SerialName("message") val message: String,
        @SerialName("related_entity_id") val relatedEntityId: String? = null
    )

    @Serializable
    private data class NotificationUpdateDto(
        @SerialName("read") val isRead: Boolean          // columna real: "read"
    )
}
