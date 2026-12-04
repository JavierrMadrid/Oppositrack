package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.CallChecklistItem
import com.oppositrack.domain.model.ChecklistItemProgress

/**
 * Repositorio del checklist de inscripcion de una convocatoria (P-16).
 *
 * La autorizacion real la impone RLS:
 *   - los items los lee cualquier autenticado; solo el entrenador creador de
 *     la convocatoria los crea, edita o borra;
 *   - el progreso lo lee y lo escribe el cliente propietario; su entrenador
 *     (personal o de grupo) tambien puede leerlo.
 *
 * Las reglas de negocio (validacion y limites) viven en los casos de uso.
 */
interface CallChecklistRepository {

    /**
     * Items del checklist de [callId], ordenados por [CallChecklistItem.sortOrder].
     * Lista vacia si la convocatoria aun no tiene checklist.
     */
    suspend fun getItemsForCall(callId: String): Result<List<CallChecklistItem>>

    /**
     * Sincroniza el checklist de [callId] con [items] mediante un diff por id:
     *
     *   - un item con id no vacio que pertenece a la convocatoria se **actualiza**
     *     (titulo, descripcion, tipo, plazo, obligatoriedad y orden) conservando
     *     su id y, por tanto, el progreso de los clientes;
     *   - un item nuevo (id vacio o desconocido) se inserta con id generado;
     *   - solo se borran los items actuales cuyo id ya no aparece en [items];
     *     su progreso desaparece por el cascade de la base.
     *
     * Devuelve la lista resultante con ids reales. No hay transaccion entre las
     * escrituras; el caso de uso valida todo antes de llamar, de modo que el
     * fallo esperable es de red o de RLS.
     */
    suspend fun replaceItems(
        callId: String,
        items: List<CallChecklistItem>
    ): Result<List<CallChecklistItem>>

    /**
     * Checklist de [callId] con el progreso de [clientId]. Incluye todos los
     * items: los que no tienen fila de progreso aparecen con done = false.
     * Pensado para el cliente propietario y para su entrenador.
     */
    suspend fun getProgressForClient(
        clientId: String,
        callId: String
    ): Result<List<ChecklistItemProgress>>

    /**
     * Igual que [getProgressForClient] pero explicito para la vista del
     * entrenador. Se separa para que el contrato deje claro quien consulta y
     * para poder cambiar la autorizacion sin tocar la UI del cliente.
     */
    suspend fun getProgressForTrainer(
        clientId: String,
        callId: String
    ): Result<List<ChecklistItemProgress>>

    /**
     * Marca o desmarca el item [itemId] para el cliente de la sesion. Es un
     * upsert sobre (client_id, item_id): tocar dos veces no duplica filas.
     */
    suspend fun setDone(itemId: String, done: Boolean): Result<Unit>
}
