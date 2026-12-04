package com.oppositrack.domain.model

import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * Reto colectivo de un grupo de entrenamiento (P-18).
 *
 * El reto mide cuántos entrenamientos completan los miembros del grupo dentro
 * de [startDate]..[endDate] (ambos inclusive, en Europe/Madrid). El progreso
 * se persiste en `group_challenge_progress` y solo lo escribe el trigger de
 * servidor (P-19); no se recalcula al abrir el pulso.
 *
 * Un reto es semanal: dura exactamente [WEEK_LENGTH_DAYS] días
 * (`endDate = startDate + 6`) y no se solapa con otro reto del grupo.
 * No es un ranking de marcas: solo cuenta participación, sin publicar ni
 * comparar los resultados individuales.
 *
 * Las fechas son días de calendario, no instantes: la UI y la capa de datos
 * las tratan como `date` para que la ventana no dependa de la hora ni del
 * huso horario del dispositivo.
 */
data class GroupChallenge(
    val id: String,
    val groupId: String,
    val title: String,
    val description: String? = null,
    val targetTrainings: Int,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val createdBy: String,
    val createdAt: Instant,
    val updatedAt: Instant
) {
    /** true si [date] cae dentro de la ventana inclusiva del reto. */
    fun isActiveOn(date: LocalDate): Boolean = date >= startDate && date <= endDate

    companion object {
        /** Duración de un reto semanal en días (ventana inclusiva). */
        const val WEEK_LENGTH_DAYS = 7

        /** Longitud máxima del título, alineada con el CHECK de la tabla. */
        const val MAX_TITLE_LENGTH = 120

        /** Longitud máxima de la descripción, alineada con el CHECK de la tabla. */
        const val MAX_DESCRIPTION_LENGTH = 500

        /**
         * Materializa un reto leído desde `get_group_pulse`. La RPC de
         * agregados no devuelve `created_by` ni timestamps para no exponer
         * identidades; la UI del pulso solo usa título, descripción, objetivo
         * y fechas.
         */
        fun forPulse(
            id: String,
            groupId: String,
            title: String,
            description: String?,
            targetTrainings: Int,
            startDate: LocalDate,
            endDate: LocalDate
        ): GroupChallenge = GroupChallenge(
            id = id,
            groupId = groupId,
            title = title,
            description = description,
            targetTrainings = targetTrainings,
            startDate = startDate,
            endDate = endDate,
            createdBy = "",
            createdAt = Instant.fromEpochSeconds(0),
            updatedAt = Instant.fromEpochSeconds(0)
        )
    }
}
