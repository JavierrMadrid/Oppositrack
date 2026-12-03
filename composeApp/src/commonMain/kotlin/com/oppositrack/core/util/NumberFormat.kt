package com.oppositrack.core.util

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.round

/**
 * Formatea un [Double] con un número fijo de decimales (redondeo "half away from zero").
 *
 * Es el equivalente multiplataforma de `String.format("%.2f", valor)`, que no existe en
 * Kotlin/Native. No usa ninguna API de JVM (`java.*`), por lo que compila en Android e iOS.
 *
 * Ejemplos:
 * - `12.345.formatDecimals(2)` -> `"12.35"`
 * - `7.0.formatDecimals(1)`    -> `"7.0"`
 * - `3.4.formatDecimals(0)`    -> `"3"`
 * - `-0.004.formatDecimals(2)` -> `"0.00"`
 *
 * @param decimals número de decimales a mostrar (0..9).
 */
fun Double.formatDecimals(decimals: Int): String {
    require(decimals in 0..9) { "decimals debe estar entre 0 y 9 (recibido: $decimals)" }

    if (isNaN()) return "NaN"
    if (isInfinite()) return if (this > 0) "Infinity" else "-Infinity"

    val factor = 10.0.pow(decimals).toLong()
    val scaled = round(abs(this) * factor).toLong()
    val integerPart = scaled / factor
    val decimalPart = scaled % factor

    return buildString {
        if (this@formatDecimals < 0 && scaled != 0L) append('-')
        append(integerPart)
        if (decimals > 0) {
            append('.')
            append(decimalPart.toString().padStart(decimals, '0'))
        }
    }
}
