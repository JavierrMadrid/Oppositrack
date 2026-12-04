package com.oppositrack.domain.model

import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * Baremo de una convocatoria para una prueba fisica (P-13).
 *
 * Una fila describe el corte y el coeficiente de una prueba para un genero y
 * una banda de edad. [gender] puede ser [ScoreGender.ALL] como respaldo cuando
 * no existe una fila exacta para el genero del cliente; [ageMin] y [ageMax]
 * son inclusivos y null significa "sin limite" en ese extremo.
 *
 * [source] y [sourceDate] documentan de donde sale el baremo; no se inventan
 * valores: si el entrenador no los aporta, quedan null.
 */
data class CallScore(
    val id: String,
    val callId: String,
    val physicalTestId: String,
    val gender: ScoreGender = ScoreGender.ALL,
    val ageMin: Int? = null,
    val ageMax: Int? = null,
    val cutValue: Double,
    val coefficient: Double,
    val maxPoints: Double? = null,
    val source: String? = null,
    val sourceDate: LocalDate? = null,
    val createdAt: Instant,
    val updatedAt: Instant
) {
    /** true si la fila no restringe por edad. */
    val isAllAges: Boolean
        get() = ageMin == null && ageMax == null
}

/**
 * Genero al que aplica un [CallScore]. [ALL] solo se usa como respaldo: el
 * resolutor prefiere siempre la fila del genero exacto cuando existe.
 */
enum class ScoreGender {
    MALE,
    FEMALE,
    ALL
}
