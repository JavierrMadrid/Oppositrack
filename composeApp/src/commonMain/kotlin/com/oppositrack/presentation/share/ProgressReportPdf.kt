package com.oppositrack.presentation.share

/**
 * Generador de informes PDF 1.4 en commonMain, sin dependencias externas.
 *
 * Soporta texto con Helvetica (y Helvetica-Bold), codificación WinAnsi para
 * acentos y signos españoles, varias páginas A4 con salto automático, tabla por
 * prueba y lista de resultados recientes. Escribe un xref correcto y termina
 * con `%%EOF`.
 */
fun buildProgressReportPdf(data: ProgressReportData): ByteArray =
    PdfReportWriter().apply { render(data) }.toByteArray()

// ── Constantes de página (A4 en puntos PostScript) ───────────────────────
private const val PAGE_WIDTH = 595
private const val PAGE_HEIGHT = 842
private const val MARGIN = 40
private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2
private const val BOTTOM_MARGIN = 40

// ── Paleta del informe (RGB 0..1) ────────────────────────────────────────
private const val COLOR_INK = "0.05 0.06 0.09"
private const val COLOR_BODY = "0.20 0.23 0.26"
private const val COLOR_MUTED = "0.42 0.46 0.50"
private const val COLOR_COBALT = "0.36 0.55 1"
private const val COLOR_RULE = "0.78 0.81 0.84"

private class PdfReportWriter {

    private val pages = mutableListOf<StringBuilder>()
    private var current = StringBuilder().also { pages += it }
    private var baseline = PAGE_HEIGHT - MARGIN

    // =====================================================================
    // COMPOSICIÓN DEL DOCUMENTO
    // =====================================================================

    fun render(data: ProgressReportData) {
        brandHeader(data)

        sectionTitle("RESUMEN")
        keyValue("Pruebas con datos", data.testsWithData.toString())
        keyValue("Resultados registrados", data.totalResults.toString())
        keyValue("Aprobados", "${data.passRatePercent} %")
        keyValue(
            "Tendencia",
            "${data.improvingCount} mejorando · ${data.stableCount} estables · " +
                "${data.decliningCount} empeorando"
        )

        sectionTitle("PROGRESO POR PRUEBA")
        if (data.tests.isEmpty()) {
            paragraph("Todavía no hay marcas registradas.", size = 10, color = COLOR_MUTED)
        } else {
            renderTestsTable(data.tests)
        }

        sectionTitle("RESULTADOS RECIENTES")
        if (data.recentResults.isEmpty()) {
            paragraph("No hay resultados registrados.", size = 10, color = COLOR_MUTED)
        } else {
            renderResultsTable(data.recentResults)
        }

        note(
            "Este informe solo incluye datos de progreso deportivo. " +
                "No contiene datos personales sensibles."
        )

        addFooters(data.generatedOn)
    }

    private fun brandHeader(data: ProgressReportData) {
        paragraph("OPPOSITRACK", size = 8, bold = true, color = COLOR_COBALT, gap = 2)
        paragraph("Informe de progreso", size = 20, bold = true, color = COLOR_INK, gap = 2)
        paragraph(data.title, size = 13, color = COLOR_BODY, gap = 2)
        paragraph("Generado el ${data.generatedOn}", size = 9, color = COLOR_MUTED, gap = 2)
        rule()
    }

    private fun renderTestsTable(tests: List<ProgressReportTest>) {
        val headers = listOf("Prueba", "Mejor", "Última", "Tendencia", "Objetivo")
        val widths = intArrayOf(190, 70, 70, 85, 100)
        drawTableHeader(headers = headers, widths = widths)

        for (test in tests) {
            ensureTableSpace(headers, widths)
            drawRow(
                cells = listOf(
                    test.name,
                    test.bestMark,
                    test.latestMark,
                    test.trend.shareLabel(),
                    test.goalMark ?: "—"
                ),
                widths = widths
            )
        }
        baseline -= 6
    }

    private fun renderResultsTable(results: List<ProgressReportResult>) {
        val headers = listOf("Fecha", "Prueba", "Valor", "Resultado")
        val widths = intArrayOf(70, 250, 105, 90)
        drawTableHeader(headers = headers, widths = widths)

        for (result in results) {
            ensureTableSpace(headers, widths)
            drawRow(
                cells = listOf(
                    result.date,
                    result.testName,
                    result.value,
                    if (result.passed) "Apto" else "No apto"
                ),
                widths = widths,
                tinted = !result.passed
            )
        }
        baseline -= 6
    }

    // =====================================================================
    // PRIMITIVAS DE DIBUJO
    // =====================================================================

    private fun sectionTitle(text: String) {
        ensureSpace(34)
        baseline -= 16
        drawText(text, size = 10, bold = true, color = COLOR_COBALT, x = MARGIN)
        baseline -= 6
        drawRule()
        baseline -= 4
    }

    private fun keyValue(label: String, value: String) {
        ensureSpace(16)
        baseline -= 12
        drawText(label, size = 10, color = COLOR_MUTED, x = MARGIN)
        drawText(value, size = 10, bold = true, color = COLOR_INK, x = MARGIN + 190)
        baseline -= 3
    }

    private fun paragraph(
        text: String,
        size: Int,
        bold: Boolean = false,
        color: String = COLOR_BODY,
        gap: Int = 5
    ) {
        for (line in wrap(text, CONTENT_WIDTH, size, bold)) {
            ensureSpace(size + gap)
            baseline -= size
            drawText(line, size = size, bold = bold, color = color, x = MARGIN)
            baseline -= gap
        }
    }

    private fun note(text: String) {
        ensureSpace(30)
        baseline -= 8
        drawRule()
        baseline -= 4
        paragraph(text, size = 8, color = COLOR_MUTED, gap = 3)
    }

    private fun rule() {
        ensureSpace(8)
        baseline -= 4
        current.append("q ${COLOR_RULE} RG 0.6 w $MARGIN $baseline m ")
            .append("${PAGE_WIDTH - MARGIN} $baseline l S Q\n")
        baseline -= 4
    }

    private fun drawRule() {
        current.append("q ${COLOR_RULE} RG 0.6 w $MARGIN $baseline m ")
            .append("${PAGE_WIDTH - MARGIN} $baseline l S Q\n")
    }

    private fun drawTableHeader(headers: List<String>, widths: IntArray) {
        ensureSpace(20)
        baseline -= 11
        var x = MARGIN
        headers.forEachIndexed { index, header ->
            drawText(
                text = header,
                size = 9,
                bold = true,
                color = COLOR_MUTED,
                x = x
            )
            x += widths[index]
        }
        baseline -= 5
        drawRule()
        baseline -= 4
    }

    /**
     * Si no cabe una fila, abre página nueva y repite la cabecera de la tabla.
     */
    private fun ensureTableSpace(headers: List<String>, widths: IntArray) {
        if (baseline - 16 < BOTTOM_MARGIN) {
            newPage()
            drawTableHeader(headers = headers, widths = widths)
        }
    }

    private fun drawRow(cells: List<String>, widths: IntArray, tinted: Boolean = false) {
        baseline -= 12
        var x = MARGIN
        val color = if (tinted) "0.70 0.16 0.12" else COLOR_BODY
        cells.forEachIndexed { index, cell ->
            val text = truncateToWidth(cell, widths[index] - 6, 9, bold = false)
            drawText(text, size = 9, color = color, x = x)
            x += widths[index]
        }
        baseline -= 4
    }

    private fun drawText(
        text: String,
        size: Int,
        bold: Boolean = false,
        color: String = COLOR_BODY,
        x: Int
    ) {
        val font = if (bold) "F2" else "F1"
        current.append("$color rg\n")
        current.append("BT /$font $size Tf 1 0 0 1 $x $baseline Tm (")
        current.append(escapePdfText(text))
        current.append(") Tj ET\n")
    }

    private fun ensureSpace(needed: Int) {
        if (baseline - needed < BOTTOM_MARGIN) newPage()
    }

    private fun newPage() {
        current = StringBuilder()
        pages += current
        baseline = PAGE_HEIGHT - MARGIN
    }

    private fun addFooters(generatedOn: String) {
        pages.forEachIndexed { index, page ->
            val left = "Oppositrack · $generatedOn"
            val right = "Página ${index + 1} de ${pages.size}"
            val rightX = PAGE_WIDTH - MARGIN - measureText(right, 8, bold = false)
            page.append("${COLOR_MUTED} rg\n")
                .append("BT /F1 8 Tf 1 0 0 1 $MARGIN 26 Tm (")
                .append(escapePdfText(left))
                .append(") Tj ET\n")
            page.append("${COLOR_MUTED} rg\n")
                .append("BT /F1 8 Tf 1 0 0 1 $rightX 26 Tm (")
                .append(escapePdfText(right))
                .append(") Tj ET\n")
        }
    }

    // =====================================================================
    // ENSAMBLADO DEL PDF
    // =====================================================================

    fun toByteArray(): ByteArray = assemblePdf(pages.map { it.toString() })
}

// =========================================================================
// MEDIDAS Y TEXTO
// =========================================================================

/**
 * Envuelve un texto en líneas que caben en [maxWidth] puntos. Respeta las
 * palabras y parte las que por sí solas no caben.
 */
internal fun wrap(text: String, maxWidth: Int, size: Int, bold: Boolean): List<String> {
    val words = text.trim().split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return listOf("")

    val lines = mutableListOf<String>()
    val line = StringBuilder()

    fun flush() {
        if (line.isNotEmpty()) {
            lines += line.toString()
            line.clear()
        }
    }

    for (word in words) {
        val candidate = if (line.isEmpty()) word else "$line $word"
        if (measureText(candidate, size, bold) <= maxWidth) {
            line.clear()
            line.append(candidate)
            continue
        }

        flush()
        if (measureText(word, size, bold) <= maxWidth) {
            line.append(word)
        } else {
            var chunk = StringBuilder()
            for (char in word) {
                val attempt = "$chunk$char"
                if (measureText(attempt, size, bold) > maxWidth && chunk.isNotEmpty()) {
                    lines += chunk.toString()
                    chunk = StringBuilder().append(char)
                } else {
                    chunk.append(char)
                }
            }
            if (chunk.isNotEmpty()) line.append(chunk)
        }
    }
    flush()
    return if (lines.isEmpty()) listOf("") else lines
}

/** Recorta con puntos suspensivos si el texto no cabe en [maxWidth]. */
internal fun truncateToWidth(text: String, maxWidth: Int, size: Int, bold: Boolean): String {
    if (maxWidth <= 0) return ""
    if (measureText(text, size, bold) <= maxWidth) return text

    val suffix = "..."
    val suffixWidth = measureText(suffix, size, bold)
    val target = maxWidth - suffixWidth
    if (target <= 0) return suffix

    val builder = StringBuilder()
    var width = 0
    for (char in text) {
        val charWidth = charWidth(char, size, bold)
        if (width + charWidth > target) break
        builder.append(char)
        width += charWidth
    }
    return builder.toString().trimEnd() + suffix
}

/** Ancho aproximado del texto en puntos. */
internal fun measureText(text: String, size: Int, bold: Boolean): Int {
    var total = 0
    for (char in text) total += charWidth(char, size, bold)
    return total
}

private fun charWidth(char: Char, size: Int, bold: Boolean): Int {
    val units = widthUnits(char, bold)
    return (units * size + 999) / 1000
}

private fun widthUnits(char: Char, bold: Boolean): Int {
    val code = winAnsiByte(char) ?: return 556
    if (code in 32..126) {
        val index = code - 32
        val table = if (bold) HELVETICA_BOLD else HELVETICA
        return table.getOrElse(index) { 556 }
    }
    // Los acentos heredan el ancho de su letra base en Helvetica.
    return when (char) {
        'á', 'à', 'â', 'ä', 'ã', 'å', 'Á', 'À', 'Â', 'Ä', 'Ã', 'Å' -> widthUnits('a', bold)
        'é', 'è', 'ê', 'ë', 'É', 'È', 'Ê', 'Ë' -> widthUnits('e', bold)
        'í', 'ì', 'î', 'ï', 'Í', 'Ì', 'Î', 'Ï' -> widthUnits('i', bold)
        'ó', 'ò', 'ô', 'ö', 'õ', 'Ó', 'Ò', 'Ô', 'Ö', 'Õ' -> widthUnits('o', bold)
        'ú', 'ù', 'û', 'ü', 'Ú', 'Ù', 'Û', 'Ü' -> widthUnits('u', bold)
        'ñ', 'Ñ' -> widthUnits('n', bold)
        'ç', 'Ç' -> widthUnits('c', bold)
        '—', '–' -> 556
        else -> 556
    }
}

/**
 * Unidades de ancho AFM de Helvetica para ASCII imprimible (32..126).
 * Se cargan desde texto para que la tabla sea fácil de revisar.
 */
private val HELVETICA: IntArray = parseWidths(
    "278 278 355 556 556 889 667 191 333 333 389 584 278 333 278 278 " +
        "556 556 556 556 556 556 556 556 556 556 278 278 584 584 584 556 " +
        "1015 667 667 722 722 667 611 778 722 278 500 667 556 833 722 778 " +
        "667 778 722 667 611 722 667 944 667 667 611 278 278 278 469 556 " +
        "333 556 556 500 556 556 278 556 556 222 222 500 222 833 556 556 " +
        "556 556 333 500 278 556 500 722 500 500 500 334 260 334 584"
)

private val HELVETICA_BOLD: IntArray = parseWidths(
    "278 333 474 556 556 889 722 238 333 333 389 584 278 333 278 278 " +
        "556 556 556 556 556 556 556 556 556 556 333 333 584 584 584 611 " +
        "975 722 722 722 722 667 611 778 722 278 556 722 611 833 722 778 " +
        "667 778 722 667 611 722 667 944 667 667 611 333 278 333 584 556 " +
        "333 556 611 556 611 556 333 611 611 278 278 556 278 889 611 611 " +
        "611 611 389 556 333 611 556 778 556 556 500 389 280 389 584"
)

private fun parseWidths(spec: String): IntArray =
    spec.split(' ').filter { it.isNotEmpty() }.map { it.toInt() }.toIntArray()

// =========================================================================
// CODIFICACIÓN WinAnsi
// =========================================================================

/** Escapa paréntesis y barras, y sustituye caracteres no representables. */
internal fun escapePdfText(text: String): String = buildString(text.length + 8) {
    for (char in text) {
        when {
            char == '(' || char == ')' || char == '\\' -> {
                append('\\')
                append(char)
            }
            char == '\n' || char == '\r' || char == '\t' -> append(' ')
            winAnsiByte(char) != null -> append(char)
            else -> append('?')
        }
    }
}

/** Byte WinAnsi (CP1252) de un carácter, o null si no es representable. */
internal fun winAnsiByte(char: Char): Int? {
    val code = char.code
    return when {
        code in 0x20..0x7E -> code
        code in 0xA0..0xFF -> code
        else -> when (char) {
            '\u20AC' -> 0x80
            '\u201A' -> 0x82
            '\u0192' -> 0x83
            '\u201E' -> 0x84
            '\u2026' -> 0x85
            '\u2020' -> 0x86
            '\u2021' -> 0x87
            '\u02C6' -> 0x88
            '\u2030' -> 0x89
            '\u0160' -> 0x8A
            '\u2039' -> 0x8B
            '\u0152' -> 0x8C
            '\u017D' -> 0x8E
            '\u2018' -> 0x91
            '\u2019' -> 0x92
            '\u201C' -> 0x93
            '\u201D' -> 0x94
            '\u2022' -> 0x95
            '\u2013' -> 0x96
            '\u2014' -> 0x97
            '\u02DC' -> 0x98
            '\u2122' -> 0x99
            '\u0161' -> 0x9A
            '\u203A' -> 0x9B
            '\u0153' -> 0x9C
            '\u017E' -> 0x9E
            '\u0178' -> 0x9F
            else -> null
        }
    }
}

private fun encodeWinAnsi(text: String): ByteArray {
    val bytes = ByteArray(text.length)
    var size = 0
    for (char in text) {
        // Los saltos de línea del flujo de contenido son separadores de
        // operadores: no deben pasar por la tabla WinAnsi.
        val code = when (char) {
            '\n' -> 0x0A
            '\r' -> 0x0D
            '\t' -> 0x20
            else -> winAnsiByte(char) ?: '?'.code
        }
        bytes[size++] = code.toByte()
    }
    return if (size == bytes.size) bytes else bytes.copyOf(size)
}

// =========================================================================
// ESTRUCTURA DEL ARCHIVO PDF
// =========================================================================

private fun assemblePdf(pageContents: List<String>): ByteArray {
    val pageCount = pageContents.size
    val objectCount = 4 + pageCount * 2
    val pageObjectNumbers = List(pageCount) { index -> 5 + index * 2 }

    val out = ByteAccumulator(initialCapacity = pageContents.sumOf { it.length } + 4096)
    val offsets = IntArray(objectCount + 1)

    fun begin(number: Int) {
        offsets[number] = out.length
        out.writeAscii("$number 0 obj\n")
    }

    fun end() {
        out.writeAscii("\nendobj\n")
    }

    out.writeAscii("%PDF-1.4\n")
    // Comentario binario: marca el archivo como no textual.
    out.write(byteArrayOf(0x25, 0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte(), 0x0A))

    begin(1)
    out.writeAscii("<< /Type /Catalog /Pages 2 0 R >>")
    end()

    begin(2)
    out.writeAscii("<< /Type /Pages /Kids [")
    out.writeAscii(pageObjectNumbers.joinToString(" ") { "$it 0 R" })
    out.writeAscii("] /Count $pageCount >>")
    end()

    begin(3)
    out.writeAscii(
        "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica " +
            "/Encoding /WinAnsiEncoding >>"
    )
    end()

    begin(4)
    out.writeAscii(
        "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold " +
            "/Encoding /WinAnsiEncoding >>"
    )
    end()

    pageContents.forEachIndexed { index, content ->
        val pageObject = pageObjectNumbers[index]
        val contentObject = pageObject + 1

        begin(pageObject)
        out.writeAscii(
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PAGE_WIDTH $PAGE_HEIGHT] " +
                "/Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> " +
                "/Contents $contentObject 0 R >>"
        )
        end()

        val stream = encodeWinAnsi(content)
        begin(contentObject)
        out.writeAscii("<< /Length ${stream.size} >>\nstream\n")
        out.write(stream)
        out.writeAscii("\nendstream")
        end()
    }

    val xrefOffset = out.length
    out.writeAscii("xref\n0 ${objectCount + 1}\n")
    out.writeAscii("0000000000 65535 f \n")
    for (number in 1..objectCount) {
        out.writeAscii(offsets[number].toString().padStart(10, '0') + " 00000 n \n")
    }
    out.writeAscii("trailer\n<< /Size ${objectCount + 1} /Root 1 0 R >>\n")
    out.writeAscii("startxref\n$xrefOffset\n%%EOF\n")

    return out.toByteArray()
}
