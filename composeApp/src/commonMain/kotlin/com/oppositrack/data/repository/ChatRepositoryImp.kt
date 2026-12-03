package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.ChatMessage
import com.oppositrack.domain.repository.ChatRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Count
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecordOrNull
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Implementación Supabase (Postgrest) del chat entrenador-cliente (F-16).
 *
 * Tabla: public.messages
 *   id, trainer_id, client_id, sender_id, content, created_at, read_at
 *
 * RLS es la que autoriza de verdad:
 *   - SELECT: trainer_id = auth.uid() or client_id = auth.uid()
 *   - INSERT: sender_id = auth.uid() y el par es una relación real
 *   - UPDATE: solo el destinatario (sender_id != auth.uid())
 *   - DELETE: sin política, no se borra desde la app
 */
class ChatRepositoryImp : ChatRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

    override suspend fun getMessages(
        trainerId: String,
        clientId: String,
        limit: Int
    ): Result<List<ChatMessage>> {
        return try {
            val rows = postgrest
                .from("messages")
                .select {
                    filter {
                        eq("trainer_id", trainerId)
                        eq("client_id", clientId)
                    }
                    // Se piden los más recientes y se invierten para que la
                    // UI reciba el hilo en orden cronológico sin perder los
                    // mensajes nuevos cuando el hilo supera `limit`.
                    order("created_at", Order.DESCENDING)
                    limit(limit.toLong())
                }
                .decodeList<ChatMessageDto>()

            Result.success(rows.map { it.toDomain() }.reversed())
        } catch (e: Exception) {
            Result.error(e, "Error al cargar los mensajes")
        }
    }

    override fun observeMessages(
        trainerId: String,
        clientId: String
    ): Flow<ChatMessage> = channelFlow {
        val channel = supabase.channel("chat:$trainerId:$clientId")

        // Un cliente solo tiene un entrenador, así que client_id identifica
        // el hilo completo. Se filtra por una sola columna en el servidor y se
        // comprueba trainer_id en el cliente para no depender de filtros
        // compuestos de Realtime.
        val changes = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "messages"
            filter {
                eq("client_id", clientId)
            }
        }

        channel.subscribe()
        try {
            changes.collect { action ->
                action.decodeRecordOrNull<ChatMessageDto>()
                    ?.toDomain()
                    ?.takeIf { it.trainerId == trainerId }
                    ?.let { send(it) }
            }
        } finally {
            runCatching { channel.unsubscribe() }
        }
    }

    override suspend fun sendMessage(
        trainerId: String,
        clientId: String,
        senderId: String,
        content: String
    ): Result<ChatMessage> {
        return try {
            val payload = ChatMessageInsertDto(
                trainerId = trainerId,
                clientId = clientId,
                senderId = senderId,
                content = content
            )

            // id y created_at los pone la base de datos; select() devuelve la
            // fila insertada para no tener que reconstruirla en el cliente.
            val row = postgrest
                .from("messages")
                .insert(payload) {
                    select()
                }
                .decodeSingle<ChatMessageDto>()

            Result.success(row.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al enviar el mensaje")
        }
    }

    override suspend fun markConversationRead(
        trainerId: String,
        clientId: String,
        readerId: String
    ): Result<Unit> {
        return try {
            val now = Clock.System.now().toString()

            // El filtro sender_id != readerId evita que el lector marque sus
            // propios mensajes; read_at is null evita reescribir una lectura
            // anterior. La política RLS vuelve a comprobar ambas condiciones.
            postgrest
                .from("messages")
                .update({ set("read_at", now) }) {
                    filter {
                        eq("trainer_id", trainerId)
                        eq("client_id", clientId)
                        neq("sender_id", readerId)
                        filter("read_at", FilterOperator.IS, null)
                    }
                }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al marcar los mensajes como leídos")
        }
    }

    override suspend fun getUnreadCount(userId: String): Result<Int> {
        return try {
            // HEAD + count=exact: PostgREST devuelve el total en Content-Range
            // y ningún cuerpo. countOrNull() lo lee de esa cabecera.
            // Alternativa si el SDK no expusiera count: traer solo la columna
            // id (select("id")) de las filas no leídas y contar la lista; más
            // tráfico para hilos largos, por eso se usa el conteo del servidor.
            val result = postgrest
                .from("messages")
                .select {
                    filter {
                        or {
                            eq("trainer_id", userId)
                            eq("client_id", userId)
                        }
                        neq("sender_id", userId)
                        filter("read_at", FilterOperator.IS, null)
                    }
                    count(Count.EXACT)
                    head = true
                }

            Result.success((result.countOrNull() ?: 0L).toInt())
        } catch (e: Exception) {
            Result.error(e, "Error al obtener los mensajes sin leer")
        }
    }

    // =========================================================================
    // DTOs (solo capa de datos)
    // =========================================================================

    @Serializable
    private data class ChatMessageDto(
        @SerialName("id") val id: String,
        @SerialName("trainer_id") val trainerId: String,
        @SerialName("client_id") val clientId: String,
        @SerialName("sender_id") val senderId: String,
        @SerialName("content") val content: String,
        @SerialName("created_at") val createdAt: String,
        @SerialName("read_at") val readAt: String? = null
    ) {
        fun toDomain(): ChatMessage = ChatMessage(
            id = id,
            trainerId = trainerId,
            clientId = clientId,
            senderId = senderId,
            content = content,
            createdAt = Instant.parse(createdAt),
            readAt = readAt?.let { Instant.parse(it) }
        )
    }

    @Serializable
    private data class ChatMessageInsertDto(
        @SerialName("trainer_id") val trainerId: String,
        @SerialName("client_id") val clientId: String,
        @SerialName("sender_id") val senderId: String,
        @SerialName("content") val content: String
    )
}
