package com.oppositrack.domain.usecase.call

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.CallChecklistItem
import com.oppositrack.domain.repository.CallChecklistRepository
import com.oppositrack.domain.repository.OppositionCallRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Reemplaza el checklist de inscripcion de una convocatoria (P-16).
 *
 * Solo el entrenador creador de la convocatoria puede guardarlo. Antes de
 * escribir se valida:
 *   - sesion de entrenador y autoria de la convocatoria;
 *   - como maximo [MAX_ITEMS] items;
 *   - titulo obligatorio y descripcion opcional con limites;
 *   - que ningun plazo quede despues de la fecha de la convocatoria;
 *   - orden estable: [CallChecklistItem.sortOrder] se normaliza al indice.
 *
 * La sincronizacion es un diff por id: los items que conservan su id se
 * actualizan sin perder el progreso de los clientes; los nuevos se insertan y
 * solo desaparecen los que ya no estan en la lista.
 */
class SaveCallChecklistUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val oppositionCallRepository: OppositionCallRepository,
    private val callChecklistRepository: CallChecklistRepository
) : ParamsUseCase<SaveCallChecklistUseCase.Params, List<CallChecklistItem>>() {

    data class Params(
        val callId: String,
        val items: List<CallChecklistItem>
    )

    override suspend fun execute(params: Params): Result<List<CallChecklistItem>> {
        val callId = params.callId.trim()
        if (callId.isEmpty()) {
            return invalid("No se pudo guardar el checklist: convocatoria no valida")
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo guardar el checklist: inicia sesion de nuevo"
            )
        } ?: return invalid("No se pudo guardar el checklist: inicia sesion de nuevo")

        if (!user.isTrainer) {
            return invalid("Solo un entrenador puede configurar el checklist")
        }

        val call = when (val result = oppositionCallRepository.getCallById(callId)) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(
                result.exception,
                result.message ?: "No se pudo cargar la convocatoria"
            )
        } ?: return invalid("La convocatoria no existe o no esta disponible")

        if (call.createdBy != user.id) {
            return invalid("Solo el entrenador creador puede configurar el checklist de esta convocatoria")
        }

        if (params.items.size > MAX_ITEMS) {
            return invalid("El checklist no puede superar los $MAX_ITEMS items")
        }

        val normalized = ArrayList<CallChecklistItem>(params.items.size)
        val seenIds = mutableSetOf<String>()

        params.items.forEachIndexed { index, item ->
            val label = "El item " + (index + 1)
            val title = item.title.trim()
            val itemId = item.id.trim()

            if (itemId.isNotEmpty() && !seenIds.add(itemId)) {
                return invalid("Hay dos items del checklist con el mismo identificador")
            }

            if (title.isEmpty()) {
                return invalid("$label debe tener un titulo")
            }
            if (title.length > MAX_TITLE_LENGTH) {
                return invalid("$label no puede superar los $MAX_TITLE_LENGTH caracteres en el titulo")
            }

            val description = item.description?.trim()?.takeIf { it.isNotEmpty() }
            if (description != null && description.length > MAX_DESCRIPTION_LENGTH) {
                return invalid("$label no puede superar los $MAX_DESCRIPTION_LENGTH caracteres en la descripcion")
            }

            if (item.dueDate != null && item.dueDate > call.callDate) {
                return invalid(
                    "El plazo de \"" + title + "\" no puede ser posterior a la fecha de la convocatoria"
                )
            }

            normalized.add(
                item.copy(
                    // Se conserva el id para que el repositorio actualice en
                    // vez de borrar e insertar; un id desconocido se trata como
                    // item nuevo al no pertenecer a esta convocatoria.
                    id = itemId,
                    callId = call.id,
                    title = title,
                    description = description,
                    sortOrder = index
                )
            )
        }

        return callChecklistRepository.replaceItems(call.id, normalized)
    }

    private fun invalid(message: String): Result<List<CallChecklistItem>> =
        Result.error(IllegalArgumentException(message), message)

    companion object {
        const val MAX_ITEMS = 30
        const val MAX_TITLE_LENGTH = 120
        const val MAX_DESCRIPTION_LENGTH = 500
    }
}
