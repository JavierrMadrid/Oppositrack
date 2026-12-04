package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.CallChecklistItem
import com.oppositrack.domain.model.ChecklistItemProgress
import com.oppositrack.domain.repository.CallChecklistRepository
import kotlin.time.Clock

/**
 * Fake in-memory de [CallChecklistRepository] (P-16).
 *
 * Reproduce el contrato real sin red: reemplazo completo por convocatoria,
 * ids generados y progreso por cliente con items sin fila como pendientes.
 * La autorizacion (RLS) no se simula; los casos de uso validan la sesion y la
 * autoria. [actingClientId] imita la sesion de Supabase que usa el repositorio
 * real para resolver el cliente del toggle.
 */
class FakeCallChecklistRepository : CallChecklistRepository {

    private val itemsByCall = mutableMapOf<String, MutableList<CallChecklistItem>>()
    private val progressByClientItem =
        mutableMapOf<Pair<String, String>, ChecklistItemProgress>()
    private var nextId = 1

    var actingClientId: String? = "fake-client-1"

    var failGet: Throwable? = null
    var failReplace: Throwable? = null
    var failSetDone: Throwable? = null

    override suspend fun getItemsForCall(callId: String): Result<List<CallChecklistItem>> {
        failGet?.let {
            return Result.error(it, "Error simulado al cargar el checklist")
        }
        return Result.success(itemsByCall[callId].orEmpty().sortedWith(ORDER))
    }

    override suspend fun replaceItems(
        callId: String,
        items: List<CallChecklistItem>
    ): Result<List<CallChecklistItem>> {
        failReplace?.let {
            return Result.error(it, "Error simulado al guardar el checklist")
        }

        // Diff por id como el repositorio real: conserva el id (y el progreso)
        // de los items que ya pertenecen a la convocatoria; los ids vacios o
        // desconocidos se insertan como items nuevos.
        val existingIds = itemsByCall[callId].orEmpty().mapTo(mutableSetOf()) { it.id }
        val result = items.map { item ->
            val id = item.id.trim()
            if (id.isNotEmpty() && id in existingIds) {
                item.copy(id = id, callId = callId)
            } else {
                item.copy(id = "fake-checklist-item-" + nextId++, callId = callId)
            }
        }
        itemsByCall[callId] = result.toMutableList()

        // Solo se pierde el progreso de los items que ya no estan en la lista.
        val validIds = result.mapTo(mutableSetOf()) { it.id }
        progressByClientItem.keys
            .filter { it.second !in validIds }
            .forEach { progressByClientItem.remove(it) }

        return Result.success(result.sortedWith(ORDER))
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
        failSetDone?.let {
            return Result.error(it, "Error simulado al actualizar el checklist")
        }

        val clientId = actingClientId
            ?: return Result.error(
                IllegalStateException("Sesion no disponible"),
                "Inicia sesion para actualizar el checklist"
            )

        val item = itemsByCall.values
            .flatten()
            .firstOrNull { it.id == itemId }

        if (item == null) {
            return Result.error(
                IllegalArgumentException("Item no encontrado"),
                "El item del checklist no existe"
            )
        }

        progressByClientItem[clientId to itemId] = ChecklistItemProgress(
            item = item,
            done = done,
            doneAt = if (done) Clock.System.now() else null
        )

        return Result.success(Unit)
    }

    private fun progressFor(
        clientId: String,
        callId: String
    ): Result<List<ChecklistItemProgress>> {
        failGet?.let {
            return Result.error(it, "Error simulado al cargar el progreso")
        }

        return Result.success(
            itemsByCall[callId].orEmpty()
                .sortedWith(ORDER)
                .map { item ->
                    val stored = progressByClientItem[clientId to item.id]
                    ChecklistItemProgress(
                        item = item,
                        done = stored?.done ?: false,
                        doneAt = stored?.doneAt
                    )
                }
        )
    }

    // =========================================================================
    // HELPERS DE TEST
    // =========================================================================

    fun seedItem(item: CallChecklistItem) {
        itemsByCall.getOrPut(item.callId) { mutableListOf() }.add(item)
    }

    fun seedDone(clientId: String, item: CallChecklistItem, done: Boolean = true) {
        progressByClientItem[clientId to item.id] = ChecklistItemProgress(
            item = item,
            done = done,
            doneAt = if (done) Clock.System.now() else null
        )
    }

    fun getProgress(clientId: String, itemId: String): ChecklistItemProgress? =
        progressByClientItem[clientId to itemId]

    fun getAllFor(callId: String): List<CallChecklistItem> = itemsByCall[callId].orEmpty()

    fun clear() {
        itemsByCall.clear()
        progressByClientItem.clear()
        nextId = 1
        actingClientId = "fake-client-1"
        failGet = null
        failReplace = null
        failSetDone = null
    }

    companion object {
        val ORDER: Comparator<CallChecklistItem> = compareBy<CallChecklistItem> { it.sortOrder }
            .thenBy { it.title }
    }
}
