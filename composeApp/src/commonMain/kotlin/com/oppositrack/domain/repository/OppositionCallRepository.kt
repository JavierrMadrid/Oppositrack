package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.OppositionCall
import kotlinx.datetime.LocalDate

/**
 * Repositorio del calendario de convocatorias (F-05).
 *
 * La autorización real vive en RLS: cualquier autenticado puede leer, solo los
 * entrenadores crean y solo el entrenador creador modifica o elimina.
 */
interface OppositionCallRepository {

    /**
     * Convocatorias de [oppositionId] con fecha igual o posterior a [from],
     * ordenadas por fecha ascendente.
     */
    suspend fun getUpcomingCalls(
        oppositionId: String,
        from: LocalDate
    ): Result<List<OppositionCall>>

    /**
     * Convocatoria concreta por id, o null si no existe o no es visible para
     * la sesión. La usa el baremo (P-13) para comprobar que el entrenador es
     * el creador antes de escribir.
     */
    suspend fun getCallById(callId: String): Result<OppositionCall?>

    /**
     * Crea una convocatoria y devuelve la fila insertada (id y timestamps los
     * genera la base de datos).
     *
     * Las validaciones de formato viven en [com.oppositrack.domain.usecase.call.CreateOppositionCallUseCase];
     * los checks de la tabla son la última barrera.
     */
    suspend fun createCall(
        oppositionId: String,
        title: String,
        callDate: LocalDate,
        registrationStart: LocalDate?,
        registrationEnd: LocalDate?,
        sourceUrl: String?,
        notes: String?,
        createdBy: String
    ): Result<OppositionCall>

    /**
     * Elimina la convocatoria [callId]. La RLS solo permite al entrenador que
     * la creó.
     */
    suspend fun deleteCall(callId: String): Result<Unit>
}
