package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.CallChecklistItem
import com.oppositrack.domain.model.ChecklistItemProgress
import com.oppositrack.domain.model.ChecklistKind
import com.oppositrack.domain.repository.CallChecklistRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Implementacion Supabase (PostgREST) del checklist de inscripcion (P-16).
 *
 * Tablas:
 *   public.call_checklist_items
 *     id, call_id, title, description, kind, due_date, is_required,
 *     sort_order, created_at, updated_at
 *   public.client_checklist_progress
 *     id, client_id, item_id, done, done_at, updated_at
 *
 * RLS:
 *   - items: SELECT autenticado; escritura solo del creador de la convocatoria.
 *   - progreso: SELECT del cliente propietario o de su entrenador (personal o
 *     de grupo); INSERT/UPDATE del cliente propietario o de su entrenador.
 *
 * replaceItems hace un diff por id para conservar el progreso: actualiza los
 * items existentes, inserta los nuevos y borra solo los que ya no aparecen.
 */
class CallChecklistRepositoryImp : CallChecklistRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest
    private val auth = supabase.auth

    override suspend fun getItemsForCall(
        callId: String
    ): Result<List<CallChecklistItem>> {
        return try {
            val rows = postgrest
                .from(ITEMS_TABLE)
                .select { filter { eq("call_id", callId) } }
                .decodeList<CallChecklistItemDto>()

            Result.success(rows.map { it.toDomain() }.sortedWith(ITEM_ORDER))
        } catch (e: Exception) {
            Result.error(e, "Error al cargar el checklist de la convocatoria")
        }
    }

    override suspend fun replaceItems(
        callId: String,
        items: List<CallChecklistItem>
    ): Result<List<CallChecklistItem>> {
        return try {
            // Diff por id: actualizar lo que existe, insertar lo nuevo y borrar
            // solo lo que ya no aparece. Asi editar un titulo no destruye el
            // progreso de los demas items. No hay transaccion entre las
            // escrituras; el caso de uso valida antes de llamar.
            val currentResult = getItemsForCall(callId)
            val current = when (currentResult) {
                is Result.Success -> currentResult.data
                is Result.Error -> return currentResult
            }
            val currentById = current.associateBy { it.id }
            val retainedIds = items.mapNotNullTo(mutableSetOf()) { item ->
                item.id.trim().takeIf { it.isNotEmpty() && currentById.containsKey(it) }
            }

            val updated = ArrayList<CallChecklistItem>()
            val newItems = ArrayList<CallChecklistItem>()

            for (item in items) {
                val id = item.id.trim()
                if (id.isNotEmpty() && currentById.containsKey(id)) {
                    val row = postgrest
                        .from(ITEMS_TABLE)
                        .update(
                            CallChecklistItemUpdateDto(
                                title = item.title,
                                description = item.description,
                                kind = item.kind.name,
                                dueDate = item.dueDate?.toString(),
                                isRequired = item.isRequired,
                                sortOrder = item.sortOrder
                            )
                        ) {
                            filter { eq("id", id) }
                            select()
                        }
                        .decodeSingle<CallChecklistItemDto>()

                    updated.add(row.toDomain())
                } else {
                    newItems.add(item)
                }
            }

            val inserted = if (newItems.isEmpty()) {
                emptyList()
            } else {
                val payload = newItems.map { item ->
                    CallChecklistItemInsertDto(
                        callId = callId,
                        title = item.title,
                        description = item.description,
                        kind = item.kind.name,
                        dueDate = item.dueDate?.toString(),
                        isRequired = item.isRequired,
                        sortOrder = item.sortOrder
                    )
                }

                postgrest
                    .from(ITEMS_TABLE)
                    .insert(payload) {
                        select()
                    }
                    .decodeList<CallChecklistItemDto>()
                    .map { it.toDomain() }
            }

            // Borrar al final: si una escritura anterior falla, los items que
            // iban a desaparecer siguen intactos y su progreso no se pierde.
            val toDelete = currentById.keys - retainedIds
            if (toDelete.isNotEmpty()) {
                postgrest
                    .from(ITEMS_TABLE)
                    .delete { filter { isIn("id", toDelete.toList()) } }
            }

            Result.success((updated + inserted).sortedWith(ITEM_ORDER))
        } catch (e: Exception) {
            Result.error(e, "Error al guardar el checklist de la convocatoria")
        }
    }

    override suspend fun getProgressForClient(
        clientId: String,
        callId: String
    ): Result<List<ChecklistItemProgress>> = progressFor(clientId, callId)

    override suspend fun getProgressForTrainer(
        clientId: String,
        callId: String
    ): Result<List<ChecklistItemProgress>> = progressFor(clientId, callId)

    override suspend fun setDone(itemId: String, done: Boolean): Result<Unit> {
        return try {
            val clientId = auth.currentSessionOrNull()?.user?.id
                ?: return Result.error(
                    IllegalStateException("Sesion no disponible"),
                    "Inicia sesion para actualizar el checklist"
                )

            // done_at se envia explicitamente (null al desmarcar) para que un
            // upsert limpie la fecha anterior; no hay valor por defecto.
            val payload = ChecklistProgressUpsertDto(
                clientId = clientId,
                itemId = itemId,
                done = done,
                doneAt = if (done) Clock.System.now().toString() else null
            )

            postgrest
                .from(PROGRESS_TABLE)
                .upsert(payload) {
                    onConflict = "client_id,item_id"
                }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar el checklist")
        }
    }

    /**
     * Carga items + progreso en dos consultas. El batch de progreso evita una
     * consulta por item y garantiza que los items sin fila salgan como
     * pendientes.
     */
    private suspend fun progressFor(
        clientId: String,
        callId: String
    ): Result<List<ChecklistItemProgress>> {
        val itemsResult = getItemsForCall(callId)
        val items = when (itemsResult) {
            is Result.Success -> itemsResult.data
            is Result.Error -> return Result.error(
                itemsResult.exception,
                itemsResult.message ?: "Error al cargar el checklist de la convocatoria"
            )
        }

        if (items.isEmpty()) return Result.success(emptyList())

        return try {
            val rows = postgrest
                .from(PROGRESS_TABLE)
                .select {
                    filter {
                        eq("client_id", clientId)
                        isIn("item_id", items.map { it.id })
                    }
                }
                .decodeList<ChecklistProgressDto>()

            val progressByItem = rows.associateBy { it.itemId }

            Result.success(
                items.map { item ->
                    val row = progressByItem[item.id]
                    ChecklistItemProgress(
                        item = item,
                        done = row?.done ?: false,
                        doneAt = row?.doneAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
                    )
                }
            )
        } catch (e: Exception) {
            Result.error(e, "Error al cargar el progreso del checklist")
        }
    }

    private companion object {
        const val ITEMS_TABLE = "call_checklist_items"
        const val PROGRESS_TABLE = "client_checklist_progress"

        val ITEM_ORDER: Comparator<CallChecklistItem> = compareBy<CallChecklistItem> { it.sortOrder }
            .thenBy { it.title }
    }

    // =========================================================================
    // DTOs (solo capa de datos)
    // =========================================================================

    @Serializable
    private data class CallChecklistItemDto(
        @SerialName("id") val id: String,
        @SerialName("call_id") val callId: String,
        @SerialName("title") val title: String,
        @SerialName("description") val description: String? = null,
        @SerialName("kind") val kind: String,
        @SerialName("due_date") val dueDate: String? = null,
        @SerialName("is_required") val isRequired: Boolean = true,
        @SerialName("sort_order") val sortOrder: Int = 0
    ) {
        fun toDomain(): CallChecklistItem = CallChecklistItem(
            id = id,
            callId = callId,
            title = title,
            description = description,
            kind = ChecklistKind.entries.firstOrNull { it.name == kind } ?: ChecklistKind.OTHER,
            dueDate = dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            isRequired = isRequired,
            sortOrder = sortOrder
        )
    }

    // id y timestamps se omiten a proposito: los genera la base de datos.
    @Serializable
    private data class CallChecklistItemInsertDto(
        @SerialName("call_id") val callId: String,
        @SerialName("title") val title: String,
        @SerialName("description") val description: String? = null,
        @SerialName("kind") val kind: String,
        @SerialName("due_date") val dueDate: String? = null,
        @SerialName("is_required") val isRequired: Boolean,
        @SerialName("sort_order") val sortOrder: Int
    )

    // Sin valores por defecto en description y due_date: al actualizar hay que
    // enviar null para poder borrar la descripcion o el plazo anterior.
    @Serializable
    private data class CallChecklistItemUpdateDto(
        @SerialName("title") val title: String,
        @SerialName("description") val description: String?,
        @SerialName("kind") val kind: String,
        @SerialName("due_date") val dueDate: String?,
        @SerialName("is_required") val isRequired: Boolean,
        @SerialName("sort_order") val sortOrder: Int
    )

    @Serializable
    private data class ChecklistProgressDto(
        @SerialName("id") val id: String,
        @SerialName("client_id") val clientId: String,
        @SerialName("item_id") val itemId: String,
        @SerialName("done") val done: Boolean = false,
        @SerialName("done_at") val doneAt: String? = null
    )

    @Serializable
    private data class ChecklistProgressUpsertDto(
        @SerialName("client_id") val clientId: String,
        @SerialName("item_id") val itemId: String,
        @SerialName("done") val done: Boolean,
        // Sin valor por defecto a proposito: al desmarcar hay que enviar null
        // para limpiar la fecha anterior.
        @SerialName("done_at") val doneAt: String?
    )
}
