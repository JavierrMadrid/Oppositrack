package com.oppositrack.presentation.share

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Tests del codificador PNG propio: firma, IHDR, CRC, bloques deflate
 * «stored» y reconstrucción exacta de los píxeles RGBA.
 */
class PngEncoderTest {

    @Test
    fun `writes signature and IHDR for an RGBA image`() {
        val png = PngEncoder.encodeArgb(2, 2, intArrayOf(0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt(), 0xFFFFFFFF.toInt()))
        val chunks = readChunks(png)

        assertEquals(0x89, png[0].toInt() and 0xFF)
        assertEquals("PNG", png.copyOfRange(1, 4).decodeToString())
        assertEquals("IHDR", chunks.first().type)
        assertEquals(13, chunks.first().data.size)
        assertEquals(2, chunks.first().data.u32(0))
        assertEquals(2, chunks.first().data.u32(4))
        assertEquals(8, chunks.first().data[8].toInt() and 0xFF)
        assertEquals(6, chunks.first().data[9].toInt() and 0xFF)
        assertEquals(0, chunks.first().data[10].toInt() and 0xFF)
        assertEquals(0, chunks.first().data[11].toInt() and 0xFF)
        assertEquals(0, chunks.first().data[12].toInt() and 0xFF)
    }

    @Test
    fun `every chunk has a valid CRC`() {
        val png = PngEncoder.encodeArgb(3, 2, IntArray(6) { 0xFF336699.toInt() })
        val chunks = readChunks(png)

        assertEquals(listOf("IHDR", "IDAT", "IEND"), chunks.map { it.type })
        assertTrue(chunks.all { it.crc == crc32(it.type.encodeToByteArray() + it.data) })
    }

    @Test
    fun `pixels round-trip through the stored deflate stream`() {
        val width = 4
        val height = 3
        val pixels = IntArray(width * height) { index ->
            when (index % 4) {
                0 -> 0xFFFF0000.toInt() // rojo opaco
                1 -> 0x8000FF00.toInt() // verde semitransparente
                2 -> 0xFF0000FF.toInt() // azul opaco
                else -> 0x00000000          // transparente
            }
        }

        val png = PngEncoder.encodeArgb(width, height, pixels)
        val raw = decodeStoredZlib(readChunks(png).first { it.type == "IDAT" }.data)

        assertEquals(height * (1 + width * 4), raw.size)
        var offset = 0
        for (y in 0 until height) {
            assertEquals(0, raw[offset++].toInt() and 0xFF)
            for (x in 0 until width) {
                val color = pixels[y * width + x]
                assertEquals((color shr 16) and 0xFF, raw[offset++].toInt() and 0xFF)
                assertEquals((color shr 8) and 0xFF, raw[offset++].toInt() and 0xFF)
                assertEquals(color and 0xFF, raw[offset++].toInt() and 0xFF)
                assertEquals((color ushr 24) and 0xFF, raw[offset++].toInt() and 0xFF)
            }
        }
    }

    @Test
    fun `splits big images into several stored blocks`() {
        // 200 x 100 = 80 000 bytes de píxeles, más de un bloque de 65 535.
        val width = 200
        val height = 100
        val pixels = IntArray(width * height) { 0xFF112233.toInt() }

        val png = PngEncoder.encodeArgb(width, height, pixels)
        val idat = readChunks(png).first { it.type == "IDAT" }.data

        // Cabecera zlib + al menos dos bloques (cada uno 5 bytes de cabecera).
        assertTrue(idat.size > 80_000)
        val raw = decodeStoredZlib(idat)
        assertEquals(height * (1 + width * 4), raw.size)
    }

    @Test
    fun `rejects empty dimensions`() {
        assertFailsWith<IllegalArgumentException> {
            PngEncoder.encodeArgb(0, 10, IntArray(0))
        }
        assertFailsWith<IllegalArgumentException> {
            PngEncoder.encodeArgb(10, 0, IntArray(0))
        }
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private data class Chunk(val type: String, val data: ByteArray, val crc: Int)

    private fun readChunks(png: ByteArray): List<Chunk> {
        val chunks = mutableListOf<Chunk>()
        var offset = 8
        while (offset < png.size) {
            val length = png.u32(offset)
            val type = png.copyOfRange(offset + 4, offset + 8).decodeToString()
            val data = png.copyOfRange(offset + 8, offset + 8 + length)
            val crc = png.u32(offset + 8 + length)
            chunks += Chunk(type, data, crc)
            offset += 12 + length
        }
        return chunks
    }

    private fun decodeStoredZlib(data: ByteArray): ByteArray {
        var offset = 2 // cabecera zlib (0x78 0x01)
        val out = mutableListOf<Byte>()
        while (true) {
            val header = data[offset++].toInt() and 0xFF
            val isFinal = header and 1 == 1
            val length = (data[offset].toInt() and 0xFF) or
                ((data[offset + 1].toInt() and 0xFF) shl 8)
            val complement = (data[offset + 2].toInt() and 0xFF) or
                ((data[offset + 3].toInt() and 0xFF) shl 8)
            assertEquals(length, complement.inv() and 0xFFFF)
            offset += 4
            repeat(length) { out += data[offset++] }
            if (isFinal) break
        }
        // Adler-32 al final.
        assertEquals(data.size - offset, 4)
        return out.toByteArray()
    }

    private fun ByteArray.u32(offset: Int): Int =
        ((this[offset].toInt() and 0xFF) shl 24) or
            ((this[offset + 1].toInt() and 0xFF) shl 16) or
            ((this[offset + 2].toInt() and 0xFF) shl 8) or
            (this[offset + 3].toInt() and 0xFF)

    private val crcTable = IntArray(256) { value ->
        var current = value
        repeat(8) {
            current = if (current and 1 != 0) {
                0xEDB88320.toInt() xor (current ushr 1)
            } else {
                current ushr 1
            }
        }
        current
    }

    private fun crc32(data: ByteArray): Int {
        var crc = -1
        for (byte in data) {
            crc = crcTable[(crc xor byte.toInt()) and 0xFF] xor (crc ushr 8)
        }
        return crc.inv()
    }
}
