package com.oppositrack.presentation.util

import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.math.floor
import kotlin.math.round
import kotlin.time.Instant

/**
 * Exportación CSV de los datos que ya están cargados en las pantallas de
 * historial. No se realiza ninguna petición adicional: se serializa el estado
 * actual.
 *
 * El separador es el punto y coma (`;`) para que Excel en España lo abra en
 * columnas sin pedir configuración, y las líneas terminan en CRLF. Los números
 * decimales usan coma decimal por el mismo motivo.
 */
const val CSV_SEPARATOR: Char = ';'

private const val CSV_NEWLINE = "\r\n"

/**
 * Escapa un campo según RFC 4180 adaptado al separador `;`:
 * - envuelve entre comillas dobles si contiene el separador, comillas o saltos
 *   de línea;
 * - duplica las comillas dobles interiores.
 *
 * Un campo vacío se serializa como cadena vacía (no como `""`).
 */
fun escapeCsvField(value: String): String {
    val needsQuotes = value.any { char ->
        char == CSV_SEPARATOR || char == '"' || char == '\n' || char == '\r'
    }
    val escaped = value.replace("\"", "\"\"")
    return if (needsQuotes) "\"" + escaped + "\"" else escaped
}

/**
 * Construye un CSV completo a partir de una cabecera y sus filas.
 * No añade salto de línea final.
 */
fun buildCsv(header: List<String>, rows: List<List<String>>): String =
    (listOf(header) + rows).joinToString(CSV_NEWLINE) { cells ->
        cells.joinToString(CSV_SEPARATOR.toString()) { cell -> escapeCsvField(cell) }
    }

/**
 * CSV del historial de resultados.
 *
 * Columnas: Fecha;Prueba;Valor;Apto;Notas
 *
 * @param results resultados en el orden en que se exportan (normalmente ya
 *   vienen ordenados del más reciente al más antiguo).
 * @param testNames nombre visible de cada prueba por id; si falta, la columna
 *   queda vacía.
 * @param zone zona horaria usada para las fechas (por defecto, la del sistema).
 */
fun buildResultsCsv(
    results: List<TestResult>,
    testNames: Map<String, String> = emptyMap(),
    zone: TimeZone = TimeZone.currentSystemDefault()
): String {
    val header = listOf("Fecha", "Prueba", "Valor", "Apto", "Notas")
    val rows = results.map { result ->
        listOf(
            formatCsvDateTime(result.recordedDate, zone),
            testNames[result.physicalTestId].orEmpty(),
            formatCsvNumber(result.value),
            if (result.passed) "Apto" else "No apto",
            result.notes.orEmpty()
        )
    }
    return buildCsv(header, rows)
}

/**
 * CSV del historial de entrenamientos.
 *
 * Columnas: Fecha;Título;Tipo;Estado;Grupo;Duración (min);RPE;Descripción
 */
fun buildTrainingsCsv(
    trainings: List<Training>,
    groupNames: Map<String, String> = emptyMap(),
    zone: TimeZone = TimeZone.currentSystemDefault()
): String {
    val header = listOf(
        "Fecha",
        "Título",
        "Tipo",
        "Estado",
        "Grupo",
        "Duración (min)",
        "RPE",
        "Descripción"
    )
    val rows = trainings.map { training ->
        listOf(
            formatCsvDateTime(training.scheduledDate, zone),
            training.title,
            trainingTypeLabel(training.trainingType),
            trainingStatusLabel(training.status),
            training.groupId?.let { groupNames[it] }.orEmpty(),
            training.estimatedDuration?.toString().orEmpty(),
            training.rpe?.toString().orEmpty(),
            training.description.orEmpty()
        )
    }
    return buildCsv(header, rows)
}

/**
 * Nombre del archivo CSV de resultados: `resultados-oppositrack-YYYY-MM-DD.csv`.
 *
 * La fecha es la del día de la exportación, en la zona local del usuario.
 */
fun resultsCsvFileName(date: LocalDate): String =
    "resultados-oppositrack-${formatFileDate(date)}.csv"

/**
 * Nombre del archivo CSV de entrenamientos:
 * `entrenamientos-oppositrack-YYYY-MM-DD.csv`.
 */
fun trainingsCsvFileName(date: LocalDate): String =
    "entrenamientos-oppositrack-${formatFileDate(date)}.csv"

/** Fecha ISO `YYYY-MM-DD` para nombres de archivo. */
private fun formatFileDate(date: LocalDate): String = buildString {
    append(date.year)
    append('-')
    append(date.month.number.toString().padStart(2, '0'))
    append('-')
    append(date.day.toString().padStart(2, '0'))
}

/** Fecha y hora locales en formato `dd/MM/yyyy HH:mm`. */
fun formatCsvDateTime(instant: Instant, zone: TimeZone): String {
    val local: LocalDateTime = instant.toLocalDateTime(zone)
    return buildString {
        append(local.day.toString().padStart(2, '0'))
        append('/')
        append(local.month.number.toString().padStart(2, '0'))
        append('/')
        append(local.year)
        append(' ')
        append(local.hour.toString().padStart(2, '0'))
        append(':')
        append(local.minute.toString().padStart(2, '0'))
    }
}

/**
 * Número para CSV: sin decimales si es entero y con coma decimal (hasta dos
 * decimales) en el resto.
 */
fun formatCsvNumber(value: Double): String {
    val rounded = round(value * 100) / 100
    val text = if (rounded == floor(rounded)) {
        rounded.toInt().toString()
    } else {
        rounded.toString()
    }
    return text.replace('.', ',')
}

private fun trainingTypeLabel(type: TrainingType): String = when (type) {
    TrainingType.FREE -> "Libre"
    TrainingType.TEST_SIMULATION -> "Simulación"
    TrainingType.TRAINER_ASSIGNED -> "Asignado"
    TrainingType.NOTE -> "Nota"
}

private fun trainingStatusLabel(status: TrainingStatus): String = when (status) {
    TrainingStatus.SCHEDULED -> "Programado"
    TrainingStatus.IN_PROGRESS -> "En curso"
    TrainingStatus.COMPLETED -> "Completado"
    TrainingStatus.MISSED -> "No realizado"
    TrainingStatus.CANCELLED -> "Cancelado"
}
