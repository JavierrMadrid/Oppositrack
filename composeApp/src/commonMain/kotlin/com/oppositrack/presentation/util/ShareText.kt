package com.oppositrack.presentation.util

/**
 * Texto compartible del resumen de progreso (F-24).
 *
 * Es deliberadamente sobrio: solo cifras agregadas y la mejor marca, sin datos
 * personales sensibles (edad, peso, lesiones) ni identificadores de usuario.
 *
 * @param oppositionName nombre de la oposición si está disponible; si es null
 *   o está en blanco se usa el título genérico.
 */
fun buildProgressShareText(
    oppositionName: String?,
    testsWithData: Int,
    totalResults: Int,
    passRatePercent: Int,
    bestTestName: String?,
    bestMark: String?
): String {
    val title = oppositionName?.takeIf { it.isNotBlank() }
        ?: "Mi progreso en Oppositrack"

    val testsLine = if (testsWithData == 1) {
        "1 prueba con datos"
    } else {
        "$testsWithData pruebas con datos"
    }
    val resultsLine = if (totalResults == 1) {
        "1 resultado registrado"
    } else {
        "$totalResults resultados registrados"
    }

    return buildString {
        appendLine(title)
        appendLine()
        appendLine("• $testsLine")
        appendLine("• $resultsLine")
        appendLine("• $passRatePercent % de aprobados")
        if (!bestTestName.isNullOrBlank() && !bestMark.isNullOrBlank()) {
            appendLine("• Mejor marca en $bestTestName: $bestMark")
        }
        appendLine()
        append("Entrenando para mi oposición con Oppositrack")
    }
}
