package com.oppositrack.presentation.util

import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Tests puros de la exportación CSV: escape de campos, cabeceras y filas de
 * resultados y entrenamientos.
 */
class CsvExportTest {

    private val utc = TimeZone.UTC

    // =========================================================================
    // ESCAPE DE CAMPOS
    // =========================================================================

    @Test
    fun `plain field is not quoted`() {
        assertEquals("Press banca", escapeCsvField("Press banca"))
    }

    @Test
    fun `comma is kept as is because the separator is semicolon`() {
        assertEquals("Hola, mundo", escapeCsvField("Hola, mundo"))
    }

    @Test
    fun `semicolon inside a field is quoted`() {
        assertEquals("\"Hola; mundo\"", escapeCsvField("Hola; mundo"))
    }

    @Test
    fun `double quotes are doubled and the field is quoted`() {
        assertEquals("\"Dijo \"\"hola\"\"\"", escapeCsvField("Dijo \"hola\""))
    }

    @Test
    fun `line breaks are quoted`() {
        assertEquals("\"primera\nsegunda\"", escapeCsvField("primera\nsegunda"))
        assertEquals("\"primera\r\nsegunda\"", escapeCsvField("primera\r\nsegunda"))
    }

    @Test
    fun `empty field stays empty`() {
        assertEquals("", escapeCsvField(""))
    }

    // =========================================================================
    // CONSTRUCCIÓN GENÉRICA
    // =========================================================================

    @Test
    fun `buildCsv writes header and escaped rows with CRLF`() {
        val csv = buildCsv(
            header = listOf("Nombre", "Notas"),
            rows = listOf(
                listOf("Ana", "Sin incidencias"),
                listOf("Luis", "Dolor; molestia")
            )
        )

        assertEquals(
            "Nombre;Notas\r\n" +
                "Ana;Sin incidencias\r\n" +
                "Luis;\"Dolor; molestia\"",
            csv
        )
    }

    @Test
    fun `buildCsv with no rows still writes the header`() {
        assertEquals("A;B", buildCsv(header = listOf("A", "B"), rows = emptyList()))
    }

    // =========================================================================
    // RESULTADOS
    // =========================================================================

    @Test
    fun `results CSV has Spanish header and one row per result`() {
        val csv = buildResultsCsv(
            results = listOf(
                result(
                    id = "r1",
                    date = "2026-02-24T10:15:00Z",
                    value = 12.5,
                    passed = true,
                    notes = "Buen tiempo"
                ),
                result(
                    id = "r2",
                    date = "2026-02-25T18:05:00Z",
                    value = 60.0,
                    passed = false,
                    notes = null
                )
            ),
            testNames = mapOf("test-1" to "Press banca"),
            zone = utc
        )

        val lines = csv.split("\r\n")
        assertEquals(3, lines.size)
        assertEquals("Fecha;Prueba;Valor;Apto;Notas", lines[0])
        assertEquals("24/02/2026 10:15;Press banca;12,5;Apto;Buen tiempo", lines[1])
        assertEquals("25/02/2026 18:05;Press banca;60;No apto;", lines[2])
    }

    @Test
    fun `results CSV escapes notes with separator and quotes`() {
        val csv = buildResultsCsv(
            results = listOf(
                result(notes = "Serie 1; dijo \"vamos\"")
            ),
            zone = utc
        )

        val dataLine = csv.split("\r\n")[1]
        assertTrue(dataLine.contains("\"Serie 1; dijo \"\"vamos\"\"\""))
    }

    @Test
    fun `results CSV leaves the test name empty when it is unknown`() {
        val csv = buildResultsCsv(results = listOf(result()), zone = utc)

        val dataLine = csv.split("\r\n")[1]
        assertTrue(dataLine.startsWith("24/02/2026 10:15;;"))
    }

    // =========================================================================
    // ENTRENAMIENTOS
    // =========================================================================

    @Test
    fun `trainings CSV has Spanish header and translated type and status`() {
        val csv = buildTrainingsCsv(
            trainings = listOf(
                training(
                    date = "2026-02-24T10:15:00Z",
                    type = TrainingType.TEST_SIMULATION,
                    status = TrainingStatus.COMPLETED,
                    title = "Simulación de salto",
                    groupId = "g1",
                    duration = 45,
                    rpe = 7,
                    description = "Series de 5; descanso 2'"
                )
            ),
            groupNames = mapOf("g1" to "Oposición Guardia Civil"),
            zone = utc
        )

        val lines = csv.split("\r\n")
        assertEquals(
            "Fecha;Título;Tipo;Estado;Grupo;Duración (min);RPE;Descripción",
            lines[0]
        )
        assertEquals(
            "24/02/2026 10:15;Simulación de salto;Simulación;Completado;" +
                "Oposición Guardia Civil;45;7;\"Series de 5; descanso 2'\"",
            lines[1]
        )
    }

    @Test
    fun `trainings CSV leaves optional columns empty`() {
        val csv = buildTrainingsCsv(
            trainings = listOf(training(type = TrainingType.FREE, status = TrainingStatus.SCHEDULED)),
            zone = utc
        )

        val dataLine = csv.split("\r\n")[1]
        assertTrue(dataLine.contains(";Libre;Programado;;;"))
        assertFalse(dataLine.contains("null"))
    }

    // =========================================================================
    // NOMBRES DE ARCHIVO (P-22)
    // =========================================================================

    @Test
    fun `csv file names carry the export date`() {
        val date = LocalDate(2026, 12, 4)

        assertEquals("resultados-oppositrack-2026-12-04.csv", resultsCsvFileName(date))
        assertEquals("entrenamientos-oppositrack-2026-12-04.csv", trainingsCsvFileName(date))
    }

    @Test
    fun `csv file names pad single digit months and days`() {
        assertEquals(
            "resultados-oppositrack-2026-01-09.csv",
            resultsCsvFileName(LocalDate(2026, 1, 9))
        )
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun result(
        id: String = "r1",
        date: String = "2026-02-24T10:15:00Z",
        value: Double = 12.5,
        passed: Boolean = true,
        notes: String? = null
    ) = TestResult(
        id = id,
        clientId = "client-1",
        physicalTestId = "test-1",
        value = value,
        passed = passed,
        recordedDate = Instant.parse(date),
        notes = notes,
        createdAt = Instant.parse(date)
    )

    private fun training(
        id: String = "t1",
        date: String = "2026-02-24T10:15:00Z",
        type: TrainingType = TrainingType.FREE,
        status: TrainingStatus = TrainingStatus.SCHEDULED,
        title: String = "Entrenamiento libre",
        groupId: String? = null,
        duration: Int? = null,
        rpe: Int? = null,
        description: String? = null
    ) = Training(
        id = id,
        clientId = "client-1",
        trainingType = type,
        title = title,
        description = description,
        groupId = groupId,
        estimatedDuration = duration,
        rpe = rpe,
        scheduledDate = Instant.parse(date),
        status = status,
        createdAt = Instant.parse(date),
        updatedAt = Instant.parse(date)
    )
}
