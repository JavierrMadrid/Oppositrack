package com.oppositrack.presentation.components

import com.oppositrack.domain.model.Training

/**
 * P-04 · Check-in de 3 toques (sueño, dolor y energía).
 *
 * Escala 1-5 en la que cada pregunta tiene su propia dirección:
 * - Sueño: 1 = muy malo, 5 = muy bueno.
 * - Dolor: 1 = sin dolor, 5 = mucho dolor.
 * - Energía: 1 = agotado, 5 = con mucha energía.
 *
 * Todos los campos son opcionales: `null` significa "sin registrar".
 * Los textos viven aquí (y no dentro de los composables) para poder
 * reutilizarlos en el diálogo, la tarjeta de sensaciones y la vista del
 * entrenador, y para poder testearlos sin Compose.
 */
object CheckInScale {
    const val MIN = 1
    const val MAX = 5
    val VALUES: IntRange = MIN..MAX
}

/** "Muy malo" .. "Muy bueno" (sueño). */
fun sleepQualityLabel(value: Int?): String? =
    scaleLabel(value, "Muy malo", "Malo", "Normal", "Bueno", "Muy bueno")

/** "Sin dolor" .. "Mucho dolor" (dolor). */
fun painLevelLabel(value: Int?): String? =
    scaleLabel(value, "Sin dolor", "Leve", "Moderado", "Bastante", "Mucho")

/** "Agotado" .. "A tope" (energía). */
fun energyLevelLabel(value: Int?): String? =
    scaleLabel(value, "Agotado", "Bajo", "Normal", "Con energía", "A tope")

private fun scaleLabel(value: Int?, vararg labels: String): String? =
    value?.let { labels.getOrNull(it - CheckInScale.MIN) }

/** True cuando al menos uno de los tres valores está registrado. */
fun hasCheckIn(
    sleepQuality: Int?,
    painLevel: Int?,
    energyLevel: Int?
): Boolean = sleepQuality != null || painLevel != null || energyLevel != null

/** Un par etiqueta/valor del resumen compacto del check-in. */
data class CheckInItem(val label: String, val value: Int)

/** Solo los valores registrados, en el orden sueño → dolor → energía. */
fun checkInItems(
    sleepQuality: Int?,
    painLevel: Int?,
    energyLevel: Int?
): List<CheckInItem> = buildList {
    sleepQuality?.let { add(CheckInItem("Sueño", it)) }
    painLevel?.let { add(CheckInItem("Dolor", it)) }
    energyLevel?.let { add(CheckInItem("Energía", it)) }
}

/** True cuando el entrenamiento tiene algún valor de check-in guardado. */
fun Training.hasCheckIn(): Boolean =
    hasCheckIn(sleepQuality, painLevel, energyLevel)

/**
 * Resumen de una línea para la vista del entrenador:
 * "Sueño 4/5 · Dolor 2/5 · Energía 3/5". Null si no hay datos.
 */
fun Training.checkInSummary(): String? {
    val items = checkInItems(sleepQuality, painLevel, energyLevel)
    if (items.isEmpty()) return null
    return items.joinToString(" · ") { "${it.label} ${it.value}/5" }
}

/**
 * El dolor alto es la única señal que merece un aviso visual en la vista del
 * entrenador (4-5 = bastante/mucho).
 */
fun isHighPain(painLevel: Int?): Boolean = painLevel != null && painLevel >= 4
