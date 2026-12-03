package com.oppositrack.domain.util

import com.oppositrack.domain.model.TestUnit

/**
 * Formatea una marca de prueba con su unidad para textos de dominio
 * (por ejemplo, la etiqueta del ancla de un comentario).
 *
 * Multiplataforma: no usa APIs de JVM ni [String.format].
 */
fun formatTestMark(value: Double, unit: TestUnit?): String = when (unit) {
    TestUnit.TIME -> formatMarkTime(value)
    TestUnit.REPETITIONS -> "${value.toInt()} reps"
    TestUnit.DISTANCE -> "${formatMarkNumber(value)} m"
    TestUnit.CENTIMETERS -> "${formatMarkNumber(value)} cm"
    TestUnit.POINTS -> "${formatMarkNumber(value)} pts"
    null -> formatMarkNumber(value)
}

private fun formatMarkNumber(value: Double): String {
    val rounded = (value * 100).toInt() / 100.0
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
}

private fun formatMarkTime(totalSeconds: Double): String {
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
