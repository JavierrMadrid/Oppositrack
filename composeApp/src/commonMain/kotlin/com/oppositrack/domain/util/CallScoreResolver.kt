package com.oppositrack.domain.util

import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.ScoreGender

/**
 * Resuelve el baremo aplicable a una prueba, genero y edad (P-13/P-14).
 *
 * Reglas, en orden:
 *   1. Solo compiten las filas de [physicalTestId].
 *   2. Si hay alguna fila del genero exacto, las filas [ScoreGender.ALL] se
 *      ignoran por completo. Solo si no hay coincidencia exacta se usan las
 *      filas ALL.
 *   3. Con edad conocida, se prefieren las bandas que contienen la edad. Entre
 *      varias, gana la mas especifica: menor amplitud (los extremos abiertos
 *      cuentan como infinito) y, en empate, la que tenga mas limites
 *      definidos. Si ninguna banda contiene la edad, se usa la fila sin
 *      restriccion de edad.
 *   4. Con edad desconocida, solo se usan las filas sin restriccion de edad.
 *
 * Devuelve null si no hay ninguna fila aplicable. El desempate final es
 * estable: conserva el orden de entrada de [scores].
 */
fun resolveScoreFor(
    scores: List<CallScore>,
    physicalTestId: String,
    gender: ScoreGender,
    age: Int?
): CallScore? {
    val forTest = scores.filter { it.physicalTestId == physicalTestId }
    if (forTest.isEmpty()) return null

    val exactGender = forTest.filter { it.gender == gender }
    val candidates = if (exactGender.isNotEmpty()) {
        exactGender
    } else {
        forTest.filter { it.gender == ScoreGender.ALL }
    }
    if (candidates.isEmpty()) return null

    if (age == null) {
        return candidates.firstOrNull { it.isAllAges }
    }

    val matchingBands = candidates.filter { containsAge(it, age) }
    if (matchingBands.isNotEmpty()) {
        return matchingBands.minWithOrNull(compareBy({ width(it) }, { -definedBounds(it) }))
    }

    return candidates.firstOrNull { it.isAllAges }
}

private fun containsAge(score: CallScore, age: Int): Boolean {
    val min = score.ageMin
    val max = score.ageMax
    return (min == null || age >= min) && (max == null || age <= max)
}

private fun width(score: CallScore): Long {
    val min = score.ageMin?.toLong() ?: Long.MIN_VALUE / 4
    val max = score.ageMax?.toLong() ?: Long.MAX_VALUE / 4
    return max - min
}

private fun definedBounds(score: CallScore): Int =
    (if (score.ageMin != null) 1 else 0) + (if (score.ageMax != null) 1 else 0)
