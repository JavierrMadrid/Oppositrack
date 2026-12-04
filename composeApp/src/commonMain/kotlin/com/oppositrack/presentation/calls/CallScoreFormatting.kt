package com.oppositrack.presentation.calls

import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.ScoreGender
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.presentation.training.full_simulation.formatSimulationMark
import kotlin.math.roundToInt
import kotlinx.datetime.LocalDate

/**
 * Helpers puros del baremo de una convocatoria (P-13).
 *
 * Se mantienen fuera de los composables para poder probarlos sin Compose y
 * para que detalle y editor compartan las mismas etiquetas.
 */

/** Texto del género al que aplica una banda. */
fun scoreGenderLabel(gender: ScoreGender): String = when (gender) {
    ScoreGender.ALL -> "Todos"
    ScoreGender.MALE -> "Hombres"
    ScoreGender.FEMALE -> "Mujeres"
}

/**
 * Banda de edad legible: "18–29 años", "Desde 18 años", "Hasta 29 años" o
 * "Todas las edades".
 */
fun ageBandLabel(ageMin: Int?, ageMax: Int?): String = when {
    ageMin != null && ageMax != null -> "$ageMin–$ageMax años"
    ageMin != null -> "Desde $ageMin años"
    ageMax != null -> "Hasta $ageMax años"
    else -> "Todas las edades"
}

/** Unidad en la que se expresa el corte de una prueba. */
fun cutUnitLabel(unit: TestUnit?): String = when (unit) {
    TestUnit.TIME -> "segundos"
    TestUnit.REPETITIONS -> "repeticiones"
    TestUnit.DISTANCE -> "metros"
    TestUnit.CENTIMETERS -> "centímetros"
    TestUnit.POINTS -> "puntos"
    null -> "la unidad de la prueba"
}

/** Número con coma decimal y sin ceros sobrantes: "0,5", "12", "2,25". */
fun formatScoreNumber(value: Double): String {
    val rounded = (value * 100.0).roundToInt() / 100.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toInt().toString()
    } else {
        rounded.toString().replace('.', ',')
    }
}

/** Corte con su unidad natural: "1min 5s", "12 reps", "78 cm". */
fun formatScoreCut(value: Double, unit: TestUnit?): String =
    if (unit == null) formatScoreNumber(value) else formatSimulationMark(value, unit)

/** Puntos máximos de una banda, con sufijo "pts" cuando existen. */
fun formatMaxPoints(value: Double?): String? =
    value?.let { "${formatScoreNumber(it)} pts" }

/**
 * Fuente y fecha del baremo en una sola línea. Devuelve null si no hay ningún
 * dato: no se rellena con texto inventado.
 */
fun scoreSourceLabel(source: String?, sourceDate: LocalDate?): String? {
    val cleanSource = source?.trim()?.takeIf { it.isNotEmpty() }
    return when {
        cleanSource != null && sourceDate != null ->
            "$cleanSource · ${formatCallDateShort(sourceDate)}"
        cleanSource != null -> cleanSource
        sourceDate != null -> "Fuente del ${formatCallDateShort(sourceDate)}"
        else -> null
    }
}

/** Valor de un número para precargar el formulario (acepta coma). */
fun scoreInputText(value: Double): String = formatScoreNumber(value)

/** Deja solo dígitos y un único separador decimal (coma o punto). */
fun sanitizeDecimalInput(raw: String): String {
    val builder = StringBuilder()
    var hasSeparator = false
    for (char in raw) {
        when {
            char.isDigit() -> builder.append(char)
            (char == ',' || char == '.') && !hasSeparator -> {
                builder.append(char)
                hasSeparator = true
            }
        }
    }
    return builder.toString()
}

/** Deja solo dígitos, con un máximo de [maxDigits]. */
fun sanitizeIntegerInput(raw: String, maxDigits: Int = 3): String =
    raw.filter { it.isDigit() }.take(maxDigits)

/** Convierte el texto de un campo decimal; null si está vacío o no es válido. */
fun parseDecimalInput(raw: String): Double? {
    val normalized = raw.trim().replace(',', '.')
    if (normalized.isEmpty()) return null
    return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
}

/** Convierte el texto de un campo de edad; null si está vacío o no es válido. */
fun parseIntegerInput(raw: String): Int? =
    raw.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()

/**
 * Grupo de bandas de una misma prueba, en el orden en que se muestran.
 * [test] es null si el baremo referencia una prueba que ya no está disponible.
 */
data class CallScoreGroup(
    val test: PhysicalTest?,
    val testId: String,
    val scores: List<CallScore>
)

/**
 * Agrupa el baremo por prueba: primero las pruebas en su orden natural y
 * después cualquier prueba desconocida. Dentro de cada grupo, género y edad.
 */
fun groupCallScores(
    tests: List<PhysicalTest>,
    scores: List<CallScore>
): List<CallScoreGroup> {
    if (scores.isEmpty()) return emptyList()

    val testsById = tests.associateBy { it.id }
    val groups = scores
        .groupBy { it.physicalTestId }
        .map { (testId, rows) ->
            CallScoreGroup(
                test = testsById[testId],
                testId = testId,
                scores = rows.sortedWith(SCORE_ORDER)
            )
        }

    val orderByTestId = tests.withIndex().associate { (index, test) -> test.id to index }
    return groups.sortedWith(
        compareBy(
            { it.test == null },
            { orderByTestId[it.testId] ?: Int.MAX_VALUE },
            { it.test?.name.orEmpty() }
        )
    )
}

private val SCORE_ORDER: Comparator<CallScore> =
    compareBy<CallScore> { it.gender.ordinal }
        .thenBy { it.ageMin ?: Int.MIN_VALUE }
        .thenBy { it.ageMax ?: Int.MAX_VALUE }
