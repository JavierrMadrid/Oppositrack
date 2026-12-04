package com.oppositrack.presentation.share

import com.oppositrack.domain.model.ProgressTrend
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Tests estructurales y de contenido del informe PDF generado en commonMain:
 * cabecera, objetos, xref, EOF, acentos WinAnsi, escapado y paginación.
 */
class ProgressReportPdfTest {

    private val generatedAt = Instant.parse("2026-12-04T10:30:00Z")

    @Test
    fun `starts with a PDF 1_4 header and ends with EOF`() {
        val text = buildSample().decode()

        assertTrue(text.startsWith("%PDF-1.4"))
        assertTrue(text.trimEnd().endsWith("%%EOF"))
    }

    @Test
    fun `declares catalog pages and fonts`() {
        val text = buildSample().decode()

        assertTrue(text.contains("/Type /Catalog"))
        assertTrue(text.contains("/Type /Pages"))
        assertTrue(text.contains("/BaseFont /Helvetica"))
        assertTrue(text.contains("/BaseFont /Helvetica-Bold"))
        assertTrue(text.contains("/Encoding /WinAnsiEncoding"))
        assertTrue(text.contains("/MediaBox [0 0 595 842]"))
    }

    @Test
    fun `xref offsets point to each object and the xref table`() {
        val bytes = buildSample()
        val text = bytes.decode()

        val startXref = text.substringAfterLast("startxref\n")
            .substringBefore("\n")
            .trim()
            .toInt()
        assertEquals("xref", text.substring(startXref, startXref + 4))

        val size = text.substringAfter("trailer\n<< /Size ").substringBefore(" ").toInt()
        val entries = text.substring(startXref)
            .substringAfter("\n")
            .substringAfter("\n")
            .substringBefore("trailer")
            .lineSequence()
            .filter { it.isNotBlank() }
            .map { it.take(10).toInt() }
            .drop(1) // la entrada 0 es la libre
            .toList()

        assertEquals(size - 1, entries.size)
        entries.forEachIndexed { index, offset ->
            val number = index + 1
            assertTrue(
                text.startsWith("$number 0 obj", offset),
                "La entrada $number del xref no apunta a su objeto"
            )
        }
    }

    @Test
    fun `content stream length matches the declared Length`() {
        val text = buildSample().decode()

        val declared = text.substringAfter("/Length ").substringBefore(" ").toInt()
        val from = text.indexOf("stream\n") + "stream\n".length
        val to = text.indexOf("\nendstream", from)

        assertEquals(declared, to - from)
    }

    @Test
    fun `content stream keeps its structural newlines`() {
        val text = buildSample().decode()
        val from = text.indexOf("stream\n") + "stream\n".length
        val stream = text.substring(from, text.indexOf("\nendstream", from))

        assertFalse(stream.contains("?"))
        assertTrue(stream.contains("rg\nBT"))
    }

    @Test
    fun `encodes Spanish accents as WinAnsi single bytes`() {
        val bytes = buildSample()
        val text = bytes.decode()

        assertTrue(text.contains("Oposici\u00F3n Guardia Civil"))
        assertTrue(text.contains("P\u00E1gina 1 de"))
        assertTrue(text.contains("\u00Daltima"))
        // El byte 0xF3 (ó) existe en el archivo, no la secuencia UTF-8.
        assertTrue(bytes.any { it.toInt() and 0xFF == 0xF3 })
        assertTrue(bytes.none { it.toInt() and 0xFF == 0xC3 })
    }

    @Test
    fun `escapes parentheses and backslashes inside strings`() {
        val data = baseData(
            title = "Salto (vertical) final",
            tests = listOf(
                ProgressReportTest(
                    name = "Salto (vertical)",
                    bestMark = "62 cm",
                    latestMark = "60 cm",
                    trend = ProgressTrend.IMPROVING,
                    goalMark = null
                )
            )
        )

        val text = buildProgressReportPdf(data).decode()
        assertTrue(text.contains("Salto \\(vertical\\)"))
    }

    @Test
    fun `replaces unrepresentable characters instead of corrupting the PDF`() {
        val data = baseData(title = "Oposición \uD83C\uDFCB", tests = emptyList())
        val text = buildProgressReportPdf(data).decode()

        assertTrue(text.contains("Oposici\u00F3n ??"))
    }

    @Test
    fun `paginates long tables and repeats the table header`() {
        val tests = (1..80).map { index ->
            ProgressReportTest(
                name = "Prueba física número $index",
                bestMark = "$index cm",
                latestMark = "$index cm",
                trend = if (index % 2 == 0) ProgressTrend.IMPROVING else ProgressTrend.STABLE,
                goalMark = null
            )
        }
        val results = (1..20).map { index ->
            ProgressReportResult(
                date = "04/12/2026",
                testName = "Prueba física número $index",
                value = "$index cm",
                passed = index % 2 == 0
            )
        }

        val text = buildProgressReportPdf(
            baseData(tests = tests, results = results)
        ).decode()

        val pages = Regex("/Type /Page ").findAll(text).count()
        assertTrue(pages > 1, "El informe debería ocupar varias páginas")
        assertTrue(text.contains("/Count $pages"))
        // La cabecera de cada tabla se repite al cambiar de página.
        assertTrue(text.split("Tendencia").size - 1 >= 2)
        assertTrue(text.contains("No apto"))
    }

    @Test
    fun `includes summary and recent results with dates`() {
        val text = buildSample().decode()

        assertTrue(text.contains("Informe de progreso"))
        assertTrue(text.contains("Pruebas con datos"))
        assertTrue(text.contains("Resultados registrados"))
        assertTrue(text.contains("Aprobados"))
        assertTrue(text.contains("Mejorando"))
        assertTrue(text.contains("estables"))
        assertTrue(text.contains("Empeorando"))
        assertTrue(text.contains("04/12/2026"))
        assertTrue(text.contains("Objetivo"))
        assertTrue(text.contains("65 cm"))
        assertTrue(text.contains("Plancha"))
    }

    // =========================================================================
    // FIXTURES
    // =========================================================================

    private fun buildSample(): ByteArray = buildProgressReportPdf(
        baseData(
            tests = listOf(
                ProgressReportTest(
                    name = "Salto vertical",
                    bestMark = "62 cm",
                    latestMark = "62 cm",
                    trend = ProgressTrend.IMPROVING,
                    goalMark = "65 cm"
                ),
                ProgressReportTest(
                    name = "Plancha",
                    bestMark = "90 s",
                    latestMark = "75 s",
                    trend = ProgressTrend.DECLINING,
                    goalMark = null
                )
            ),
            results = listOf(
                ProgressReportResult("04/12/2026", "Salto vertical", "62 cm", passed = true),
                ProgressReportResult("02/12/2026", "Plancha", "75 s", passed = false)
            )
        )
    )

    private fun baseData(
        title: String = "Oposición Guardia Civil",
        tests: List<ProgressReportTest>,
        results: List<ProgressReportResult> = emptyList()
    ) = ProgressReportData(
        title = title,
        generatedOn = "04/12/2026",
        generatedAt = generatedAt,
        testsWithData = tests.size,
        totalResults = maxOf(tests.size, results.size),
        passRatePercent = 50,
        improvingCount = tests.count { it.trend == ProgressTrend.IMPROVING },
        stableCount = tests.count { it.trend == ProgressTrend.STABLE },
        decliningCount = tests.count { it.trend == ProgressTrend.DECLINING },
        tests = tests,
        recentResults = results
    )

    private fun ByteArray.decode(): String = toString(Charsets.ISO_8859_1)
}
