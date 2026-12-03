package com.oppositrack.domain.model

import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/**
 * Convocatoria oficial de una oposición (F-05).
 *
 * [callDate] es la fecha de la convocatoria o del examen; [registrationStart]
 * y [registrationEnd] delimitan el plazo de inscripción cuando se conoce.
 * [sourceUrl] apunta a la fuente oficial (BOE, boletín autonómico, web de la
 * oposición). La autorización real la impone RLS en Supabase.
 */
@Serializable
data class OppositionCall(
    val id: String,
    val oppositionId: String,
    val title: String,
    val callDate: LocalDate,
    val registrationStart: LocalDate? = null,
    val registrationEnd: LocalDate? = null,
    val sourceUrl: String? = null,
    val notes: String? = null,
    val createdBy: String,
    val createdAt: Instant,
    val updatedAt: Instant
)
