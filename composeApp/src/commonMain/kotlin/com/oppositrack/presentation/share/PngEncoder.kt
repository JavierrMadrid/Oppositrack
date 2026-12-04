package com.oppositrack.presentation.share

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap

/**
 * Codificador PNG propio, sin dependencias externas, compatible con Android e
 * iOS.
 *
 * Escribe un PNG de 8 bits por canal en RGBA (color type 6) usando bloques
 * deflate «stored» (sin compresión): el archivo es perfectamente válido y se
 * abre en cualquier visor, pero pesa más que uno comprimido. Para una tarjeta
 * de ~1080 px de ancho es un intercambio razonable y evita añadir una librería
 * de compresión que no existe en commonMain.
 */
object PngEncoder {

    private val signature = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )

    /** Máximo de datos en un bloque deflate «stored». */
    private const val MAX_STORED_BLOCK = 65535

    /**
     * Codifica [argb] (colores empaquetados como 0xAARRGGBB, en orden de filas
     * de arriba a abajo) a un PNG.
     */
    fun encodeArgb(width: Int, height: Int, argb: IntArray): ByteArray {
        require(width > 0 && height > 0) { "La imagen debe tener ancho y alto positivos" }
        require(argb.size >= width * height) { "El buffer de píxeles es demasiado pequeño" }

        val out = ByteAccumulator(initialCapacity = height * (width * 4 + 1) + 1024)
        out.write(signature)

        val header = ByteAccumulator(13)
        header.writeInt32BigEndian(width)
        header.writeInt32BigEndian(height)
        header.write(8)  // profundidad de bits
        header.write(6)  // color type: RGBA
        header.write(0)  // compresión deflate
        header.write(0)  // filtro adaptativo
        header.write(0)  // sin entrelazado
        out.writeChunk("IHDR", header.toByteArray())

        out.writeChunk("IDAT", buildZlibStored(buildScanlines(width, height, argb)))
        out.writeChunk("IEND", ByteArray(0))
        return out.toByteArray()
    }

    /**
     * Cada fila lleva delante un byte de filtro 0 (None) y después los píxeles
     * en RGBA.
     */
    private fun buildScanlines(width: Int, height: Int, argb: IntArray): ByteArray {
        val rowSize = 1 + width * 4
        val raw = ByteArray(rowSize * height)
        var index = 0

        for (y in 0 until height) {
            raw[index++] = 0
            val rowStart = y * width
            for (x in 0 until width) {
                val color = argb[rowStart + x]
                raw[index++] = ((color shr 16) and 0xFF).toByte() // R
                raw[index++] = ((color shr 8) and 0xFF).toByte()  // G
                raw[index++] = (color and 0xFF).toByte()          // B
                raw[index++] = ((color ushr 24) and 0xFF).toByte() // A
            }
        }
        return raw
    }

    /**
     * Flujo zlib con bloques «stored»: cabecera 0x78 0x01, bloques de 65 535
     * bytes y Adler-32 al final.
     */
    private fun buildZlibStored(data: ByteArray): ByteArray {
        val out = ByteAccumulator(initialCapacity = data.size + data.size / MAX_STORED_BLOCK * 5 + 64)
        out.write(0x78)
        out.write(0x01)

        var offset = 0
        do {
            val length = minOf(MAX_STORED_BLOCK, data.size - offset)
            val isFinal = offset + length >= data.size
            out.write(if (isFinal) 1 else 0)
            out.write(length and 0xFF)
            out.write((length ushr 8) and 0xFF)
            val complement = length.inv() and 0xFFFF
            out.write(complement and 0xFF)
            out.write((complement ushr 8) and 0xFF)
            out.write(data, offset, length)
            offset += length
        } while (offset < data.size)

        out.writeInt32BigEndian(adler32(data))
        return out.toByteArray()
    }

    private fun ByteAccumulator.writeChunk(type: String, data: ByteArray) {
        writeInt32BigEndian(data.size)
        val typeBytes = ByteArray(4) { index -> type[index].code.toByte() }
        write(typeBytes)
        write(data)
        var crc = crc32Update(-1, typeBytes)
        crc = crc32Update(crc, data)
        writeInt32BigEndian(crc.inv())
    }

    private fun adler32(data: ByteArray): Int {
        var a = 1
        var b = 0
        for (byte in data) {
            a = (a + (byte.toInt() and 0xFF)) % 65521
            b = (b + a) % 65521
        }
        return (b shl 16) or a
    }

    private val crcTable: IntArray = IntArray(256) { value ->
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

    private fun crc32Update(previous: Int, data: ByteArray): Int {
        var crc = previous
        for (byte in data) {
            crc = crcTable[(crc xor byte.toInt()) and 0xFF] xor (crc ushr 8)
        }
        return crc
    }
}

/**
 * Convierte la imagen ya renderizada a PNG RGBA. Suspendida porque Compose
 * rasteriza la capa gráfica de forma asíncrona.
 */
suspend fun ImageBitmap.encodeToPng(): ByteArray {
    val pixels = toPixelMap()
    return PngEncoder.encodeArgb(pixels.width, pixels.height, pixels.buffer)
}
