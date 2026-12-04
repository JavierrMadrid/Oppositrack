package com.oppositrack.presentation.share

/**
 * Acumulador de bytes mínimo para construir PNG y PDF en commonMain sin
 * depender de `java.io.ByteArrayOutputStream` (que no existe en iOS).
 *
 * Crece al doble cuando falta espacio, así que el coste de copia es el de un
 * buffer dinámico normal.
 */
internal class ByteAccumulator(initialCapacity: Int = 1024) {

    private var buffer = ByteArray(initialCapacity.coerceAtLeast(16))
    private var size = 0

    val length: Int
        get() = size

    fun write(byte: Int) {
        ensureCapacity(1)
        buffer[size++] = byte.toByte()
    }

    fun write(bytes: ByteArray) {
        ensureCapacity(bytes.size)
        bytes.copyInto(buffer, destinationOffset = size)
        size += bytes.size
    }

    fun write(bytes: ByteArray, offset: Int, count: Int) {
        ensureCapacity(count)
        bytes.copyInto(buffer, destinationOffset = size, startIndex = offset, endIndex = offset + count)
        size += count
    }

    fun writeAscii(text: String) {
        ensureCapacity(text.length)
        for (char in text) {
            buffer[size++] = char.code.toByte()
        }
    }

    fun writeInt32BigEndian(value: Int) {
        write((value ushr 24) and 0xFF)
        write((value ushr 16) and 0xFF)
        write((value ushr 8) and 0xFF)
        write(value and 0xFF)
    }

    fun toByteArray(): ByteArray = buffer.copyOf(size)

    private fun ensureCapacity(extra: Int) {
        val needed = size + extra
        if (needed <= buffer.size) return

        var newSize = buffer.size
        while (newSize < needed) newSize *= 2
        buffer = buffer.copyOf(newSize)
    }
}
