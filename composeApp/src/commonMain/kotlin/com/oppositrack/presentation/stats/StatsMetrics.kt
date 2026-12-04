package com.oppositrack.presentation.stats

import com.oppositrack.domain.model.TestGoal
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.time.Instant

/**
 * Diferencia entre el último registro de una prueba y el anterior.
 *
 * `raw` es la resta directa (actual - anterior). El significado de "mejorar"
 * depende de la unidad: en tiempo, bajar es bueno; en el resto, subir.
 */
data class ResultDelta(
    val raw: Double,
    val isImprovement: Boolean,
    val isFlat: Boolean
)

/**
 * En las pruebas cronometradas, un valor menor es una mejor marca.
 */
fun TestUnit.lowerIsBetter(): Boolean = this == TestUnit.TIME

/**
 * Tolerancia relativa para las pruebas de tiempo.
 *
 * El 2 % del dominio es demasiado grueso en cronómetros: en una prueba de
 * 14 minutos absorbería más de 16 s y mostraría "Sin cambios" aunque el
 * atleta hubiera bajado 10 s. Para tiempos se usa 0,5 %, que sigue ignorando
 * el ruido de décimas pero refleja mejoras reales.
 */
private const val TIME_TOLERANCE = 0.005

/**
 * Calcula la diferencia entre dos registros de la misma prueba.
 *
 * @param tolerance porcentaje relativo por debajo del cual el cambio se
 *   considera estable para las unidades que no son tiempo (2 % por defecto).
 */
fun deltaBetween(
    previous: Double,
    current: Double,
    unit: TestUnit,
    tolerance: Double = 0.02
): ResultDelta {
    val raw = current - previous
    val reference = abs(previous)
    val effectiveTolerance = if (unit == TestUnit.TIME) TIME_TOLERANCE else tolerance
    val flatThreshold = if (reference > 0.0) reference * effectiveTolerance else 1e-9

    if (abs(raw) <= flatThreshold) {
        return ResultDelta(raw = 0.0, isImprovement = false, isFlat = true)
    }

    val isImprovement = if (unit.lowerIsBetter()) raw < 0 else raw > 0
    return ResultDelta(raw = raw, isImprovement = isImprovement, isFlat = false)
}

/**
 * Avance (0..1) hacia el objetivo de la prueba.
 *
 * En tiempo se compara el objetivo contra la marca actual (cuanto menor,
 * mejor); en el resto, la marca actual contra el objetivo.
 */
fun goalProgress(current: Double, threshold: Double, unit: TestUnit): Float {
    if (current <= 0.0 || threshold <= 0.0) return 0f
    val ratio = if (unit.lowerIsBetter()) threshold / current else current / threshold
    return ratio.coerceIn(0.0, 1.0).toFloat()
}

/**
 * Valor con unidad, tal y como se muestra en las tarjetas e históricos.
 */
fun formatStatValue(value: Double, unit: TestUnit?): String = when (unit) {
    TestUnit.TIME -> formatStatTime(value)
    TestUnit.REPETITIONS -> "${value.toInt()} reps"
    TestUnit.DISTANCE -> "${formatStatDecimal(value)} m"
    TestUnit.CENTIMETERS -> "${formatStatDecimal(value)} cm"
    TestUnit.POINTS -> "${formatStatDecimal(value)} pts"
    null -> formatStatDecimal(value)
}

/**
 * Tiempo en segundos con formato compacto: "48s", "1:32" o "1:02:10".
 */
fun formatStatTime(totalSeconds: Double): String {
    val hours = (totalSeconds / 3600).toInt()
    val minutes = ((totalSeconds % 3600) / 60).toInt()
    val seconds = totalSeconds % 60
    val secondsText = if (seconds % 1.0 == 0.0) {
        seconds.toInt().toString()
    } else {
        ((seconds * 10).toInt() / 10.0).toString()
    }

    return when {
        hours > 0 -> "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toInt().toString().padStart(2, '0')}"
        minutes > 0 -> "$minutes:${seconds.toInt().toString().padStart(2, '0')}"
        else -> "${secondsText}s"
    }
}

/**
 * Número con hasta dos decimales y sin ceros sobrantes.
 */
fun formatStatDecimal(value: Double): String {
    val rounded = (value * 100).toInt() / 100.0
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
}

/**
 * Delta con signo y unidad: "+2 reps", "-3s", "Sin cambios".
 */
fun formatStatDelta(delta: ResultDelta, unit: TestUnit): String {
    if (delta.isFlat) return "Sin cambios"
    val sign = if (delta.raw > 0) "+" else "-"
    return sign + formatDeltaMagnitude(abs(delta.raw), unit)
}

private fun formatDeltaMagnitude(value: Double, unit: TestUnit): String = when (unit) {
    TestUnit.TIME -> formatStatTime(value)
    TestUnit.REPETITIONS -> "${value.toInt()} reps"
    TestUnit.DISTANCE -> "${formatStatDecimal(value)} m"
    TestUnit.CENTIMETERS -> "${formatStatDecimal(value)} cm"
    TestUnit.POINTS -> "${formatStatDecimal(value)} pts"
}

/**
 * Fecha legible para el histórico: "2 dic 2026".
 */
fun formatStatDate(instant: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val date = instant.toLocalDateTime(zone).date
    return "${date.day} ${monthAbbreviation(date.month)} ${date.year}"
}

/**
 * Fecha corta para ejes y tooltips: "2 dic".
 */
fun formatStatDayMonth(instant: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val date = instant.toLocalDateTime(zone).date
    return "${date.day} ${monthAbbreviation(date.month)}"
}

/**
 * Abreviatura del mes en minúsculas, como se usa en español.
 */
fun monthAbbreviation(month: Month): String = when (month) {
    Month.JANUARY -> "ene"
    Month.FEBRUARY -> "feb"
    Month.MARCH -> "mar"
    Month.APRIL -> "abr"
    Month.MAY -> "may"
    Month.JUNE -> "jun"
    Month.JULY -> "jul"
    Month.AUGUST -> "ago"
    Month.SEPTEMBER -> "sep"
    Month.OCTOBER -> "oct"
    Month.NOVEMBER -> "nov"
    Month.DECEMBER -> "dic"
}

/**
 * Texto del objetivo listo para volver a editarse: "1:30" en tiempo y el
 * valor decimal en el resto de unidades.
 */
fun formatGoalInput(value: Double, unit: TestUnit): String = when (unit) {
    TestUnit.TIME -> formatGoalTime(value)
    else -> formatStatDecimal(value)
}

/**
 * Tiempo editable que conserva las décimas cuando existen ("1:30.5").
 * [formatStatTime] trunca la fracción al haber minutos, así que el diálogo
 * usa esta variante para no perder el valor al reabrir el objetivo.
 */
private fun formatGoalTime(totalSeconds: Double): String {
    val hours = (totalSeconds / 3600).toInt()
    val minutes = ((totalSeconds % 3600) / 60).toInt()
    val seconds = totalSeconds % 60
    val secondsText = if (seconds % 1.0 == 0.0) {
        seconds.toInt().toString().padStart(2, '0')
    } else {
        val rounded = (seconds * 10).toInt() / 10.0
        if (rounded < 10.0) "0$rounded" else rounded.toString()
    }

    return when {
        hours > 0 -> "$hours:${minutes.toString().padStart(2, '0')}:$secondsText"
        minutes > 0 -> "$minutes:$secondsText"
        seconds % 1.0 == 0.0 -> seconds.toInt().toString()
        else -> ((seconds * 10).toInt() / 10.0).toString()
    }
}

/**
 * Etiqueta de unidad que acompaña al campo del objetivo.
 */
fun goalUnitLabel(unit: TestUnit): String = when (unit) {
    TestUnit.TIME -> "mm:ss"
    TestUnit.REPETITIONS -> "reps"
    TestUnit.DISTANCE -> "m"
    TestUnit.CENTIMETERS -> "cm"
    TestUnit.POINTS -> "pts"
}

/**
 * Convierte lo que escribe el usuario en el diálogo de objetivo a la unidad
 * base que guarda la app.
 *
 * En pruebas de tiempo acepta `mm:ss`, `h:mm:ss` o segundos sueltos
 * ("90"). En el resto acepta un decimal con punto o coma. Devuelve `null`
 * si el texto está vacío, no es un número o no es una marca válida (> 0 y
 * finita).
 */
fun parseGoalInput(text: String, unit: TestUnit): Double? {
    val raw = text.trim()
    if (raw.isEmpty()) return null

    val value = when (unit) {
        TestUnit.TIME -> parseGoalTime(raw)
        else -> parseGoalDecimal(raw)
    }

    return value?.takeIf { it.isFinite() && it > 0.0 }
}

private fun parseGoalDecimal(text: String): Double? {
    if (text.contains(':') || text.contains(' ') || text.contains('/')) return null

    val normalized = when {
        text.contains(',') && text.contains('.') -> return null
        text.contains(',') -> text.replace(',', '.')
        else -> text
    }
    return normalized.toDoubleOrNull()
}

/**
 * "1:30" → 90 s; "1:02:10" → 3730 s; "90" → 90 s. Las partes de minutos y
 * segundos deben ser coherentes (< 60) y, cuando hay horas, ir a dos dígitos
 * para que "1:2:3" no se interprete como un tiempo.
 */
private fun parseGoalTime(text: String): Double? {
    if (text.contains(',')) return null

    val parts = text.split(':')
    if (parts.size > 3 || parts.any { it.isBlank() }) return null

    val values = parts.map { part -> part.trim().toDoubleOrNull() ?: return null }
    if (values.any { !it.isFinite() || it < 0.0 }) return null

    return when (values.size) {
        1 -> values[0]
        2 -> {
            val minutes = values[0]
            val seconds = values[1]
            if (minutes % 1.0 != 0.0 || seconds >= 60.0) return null
            minutes * 60 + seconds
        }
        else -> {
            val hours = values[0]
            val minutes = values[1]
            val seconds = values[2]
            if (hours % 1.0 != 0.0 || minutes % 1.0 != 0.0) return null
            if (minutes >= 60.0 || seconds >= 60.0) return null
            if (parts[1].trim().length != 2 || parts[2].trim().length != 2) return null
            hours * 3600 + minutes * 60 + seconds
        }
    }
}

/**
 * Objetivo personal de una prueba dentro de un mapa indexado por prueba.
 */
fun Map<String, TestGoal>.goalForTest(testId: String): TestGoal? = this[testId]

/**
 * Resultados agrupados por día, en la zona horaria del usuario.
 */
fun countResultsPerDay(
    results: List<TestResult>,
    zone: TimeZone = TimeZone.currentSystemDefault()
): Map<LocalDate, Int> = results.groupingBy { it.recordedDate.toLocalDateTime(zone).date }.eachCount()
