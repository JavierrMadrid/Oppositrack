package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.CallScore

/**
 * Repositorio del baremo de una convocatoria (P-13).
 *
 * La autorizacion real la impone RLS: cualquier autenticado lee; solo el
 * entrenador creador de la convocatoria escribe. El caso de uso valida ademas
 * la sesion y la pertenencia de las pruebas a la oposicion de la convocatoria.
 */
interface CallScoringRepository {

    /**
     * Baremo completo de [callId], ordenado por prueba, genero y banda de edad.
     * Lista vacia si la convocatoria aun no tiene cortes configurados.
     */
    suspend fun getForCall(callId: String): Result<List<CallScore>>

    /**
     * Reemplaza por completo el baremo de [callId]: borra las filas actuales e
     * inserta [scores] en lote. Devuelve las filas insertadas con sus ids y
     * timestamps.
     *
     * No hay transaccion entre el delete y el insert; si el insert falla, el
     * baremo anterior ya se ha borrado. El caso de uso valida todo antes de
     * llamar, de modo que el fallo esperable es de red o de RLS.
     */
    suspend fun replaceForCall(callId: String, scores: List<CallScore>): Result<List<CallScore>>

    /**
     * Baremo de varias convocatorias en una sola consulta, agrupado por
     * callId. Pensado para P-14 cuando hay que resolver varias notas sin N+1.
     * Cada id solicitado aparece en el mapa, con lista vacia si no tiene filas.
     */
    suspend fun getForCalls(callIds: List<String>): Result<Map<String, List<CallScore>>>
}
