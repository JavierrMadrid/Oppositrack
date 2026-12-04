package com.oppositrack.presentation.share

import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.domain.model.TestProgress
import com.oppositrack.presentation.stats.StatsState
import com.oppositrack.presentation.stats.formatStatValue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * Datos de la tarjeta de progreso compartible (F-24 / P-22).
 *
 * Solo contiene cifras agregadas y marcas deportivas: nunca edad, peso,
 * lesiones, correo ni identificadores de usuario.
 */
data class ProgressShareData(
    /** Nombre de la oposición o el título genérico «Mi progreso». */
    val title: String,
    val testsWithData: Int,
    val totalResults: Int,
    val passRatePercent: Int,
    val improvingCount: Int,
    val stableCount: Int,
    val decliningCount: Int,
    /** Mejores marcas de hasta tres pruebas con datos. */
    val bestTests: List<ProgressShareTest>,
    /** Fecha de generación legible: `dd/MM/yyyy`. */
    val generatedOn: String,
    /** Instante usado para el nombre de archivo y los pies. */
    val generatedAt: Instant
)

data class ProgressShareTest(
    val name: String,
    val bestMark: String,
    val trend: ProgressTrend
)

/**
 * Fila de la tabla por prueba del informe PDF.
 */
data class ProgressReportTest(
    val name: String,
    val bestMark: String,
    val latestMark: String,
    val trend: ProgressTrend,
    val goalMark: String?
)

/**
 * Resultado reciente incluido en el informe PDF.
 */
data class ProgressReportResult(
    val date: String,
    val testName: String,
    val value: String,
    val passed: Boolean
)

/**
 * Datos completos del informe PDF. A diferencia de [ProgressShareData], incluye
 * todas las pruebas con datos y los resultados recientes (máximo 20).
 */
data class ProgressReportData(
    val title: String,
    val generatedOn: String,
    val generatedAt: Instant,
    val testsWithData: Int,
    val totalResults: Int,
    val passRatePercent: Int,
    val improvingCount: Int,
    val stableCount: Int,
    val decliningCount: Int,
    val tests: List<ProgressReportTest>,
    val recentResults: List<ProgressReportResult>
)

/** Número máximo de pruebas destacadas en la tarjeta. */
const val PROGRESS_SHARE_MAX_TESTS = 3

/** Número máximo de resultados recientes en el informe. */
const val PROGRESS_REPORT_MAX_RESULTS = 20

/**
 * Construye los datos de la tarjeta desde el estado de Estadísticas.
 *
 * No accede a red ni a repositorios: solo transforma lo ya cargado en pantalla.
 *
 * @param oppositionName nombre de la oposición si el ViewModel lo ha resuelto.
 * @param generatedAt instante de generación (inyectable en tests).
 */
fun StatsState.toProgressShareData(
    oppositionName: String?,
    generatedAt: Instant,
    zone: TimeZone = TimeZone.currentSystemDefault()
): ProgressShareData {
    val tests = testsWithResults()
        .sortedWith(compareByDescending<TestProgress> { it.totalAttempts }.thenBy { it.testName })
        .take(PROGRESS_SHARE_MAX_TESTS)
        .map { progress ->
            ProgressShareTest(
                name = progress.testName,
                bestMark = formatStatValue(progress.bestValue, progress.measurementUnit),
                trend = progress.trend
            )
        }

    return ProgressShareData(
        title = shareTitle(oppositionName),
        testsWithData = testsWithData,
        totalResults = totalResults,
        passRatePercent = passRatePercent,
        improvingCount = improvingCount,
        stableCount = stableCount,
        decliningCount = decliningCount,
        bestTests = tests,
        generatedOn = formatShareDate(generatedAt, zone),
        generatedAt = generatedAt
    )
}

/**
 * Construye los datos del informe PDF a partir del estado de Estadísticas.
 */
fun StatsState.toProgressReportData(
    oppositionName: String?,
    generatedAt: Instant,
    zone: TimeZone = TimeZone.currentSystemDefault(),
    maxResults: Int = PROGRESS_REPORT_MAX_RESULTS
): ProgressReportData {
    val progressByTest = allProgress.associateBy { it.testId }

    val reportTests = testsWithResults().map { progress ->
        val results = resultsByTestId[progress.testId].orEmpty()
        val latest = results.maxByOrNull { it.recordedDate }
        ProgressReportTest(
            name = progress.testName,
            bestMark = formatStatValue(progress.bestValue, progress.measurementUnit),
            latestMark = latest?.let { formatStatValue(it.value, progress.measurementUnit) }
                ?: formatStatValue(progress.currentValue, progress.measurementUnit),
            trend = progress.trend,
            goalMark = goalsByTestId[progress.testId]
                ?.let { formatStatValue(it.targetValue, progress.measurementUnit) }
        )
    }

    val recentResults = resultsByTestId.values
        .flatten()
        .sortedByDescending { it.recordedDate }
        .take(maxResults)
        .map { result ->
            val progress = progressByTest[result.physicalTestId]
            ProgressReportResult(
                date = formatShareDate(result.recordedDate, zone),
                testName = progress?.testName ?: "Prueba",
                value = formatStatValue(result.value, progress?.measurementUnit),
                passed = result.passed
            )
        }

    return ProgressReportData(
        title = shareTitle(oppositionName),
        generatedOn = formatShareDate(generatedAt, zone),
        generatedAt = generatedAt,
        testsWithData = testsWithData,
        totalResults = totalResults,
        passRatePercent = passRatePercent,
        improvingCount = improvingCount,
        stableCount = stableCount,
        decliningCount = decliningCount,
        tests = reportTests,
        recentResults = recentResults
    )
}

/** Pruebas que tienen al menos un resultado registrado, en orden del catálogo. */
private fun StatsState.testsWithResults(): List<TestProgress> =
    allProgress.filter { progress -> resultsByTestId[progress.testId].orEmpty().isNotEmpty() }

/** Título visible: nombre de la oposición o el genérico. */
fun shareTitle(oppositionName: String?): String =
    oppositionName?.trim()?.takeIf { it.isNotEmpty() } ?: "Mi progreso"

/** Etiqueta en español de la tendencia. */
fun ProgressTrend.shareLabel(): String = when (this) {
    ProgressTrend.IMPROVING -> "Mejorando"
    ProgressTrend.STABLE -> "Estable"
    ProgressTrend.DECLINING -> "Empeorando"
    ProgressTrend.INSUFFICIENT_DATA -> "Sin datos suficientes"
}

/** Fecha `dd/MM/yyyy` en la zona indicada. */
fun formatShareDate(instant: Instant, zone: TimeZone): String {
    val date = instant.toLocalDateTime(zone).date
    return formatShareDate(date)
}

/** Fecha `dd/MM/yyyy`. */
fun formatShareDate(date: LocalDate): String = buildString {
    append(date.day.toString().padStart(2, '0'))
    append('/')
    append(date.month.number.toString().padStart(2, '0'))
    append('/')
    append(date.year)
}

/** Fecha ISO `YYYY-MM-DD`, usada en nombres de archivo. */
fun formatIsoDate(date: LocalDate): String = buildString {
    append(date.year)
    append('-')
    append(date.month.number.toString().padStart(2, '0'))
    append('-')
    append(date.day.toString().padStart(2, '0'))
}

/** `progreso-oppositrack-YYYY-MM-DD.png` */
fun progressImageFileName(date: LocalDate): String =
    "progreso-oppositrack-${formatIsoDate(date)}.png"

/** `informe-progreso-oppositrack-YYYY-MM-DD.pdf` */
fun progressReportFileName(date: LocalDate): String =
    "informe-progreso-oppositrack-${formatIsoDate(date)}.pdf"

/** Fecha local del instante, en la zona indicada. */
fun localDateOf(instant: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): LocalDate =
    instant.toLocalDateTime(zone).date
