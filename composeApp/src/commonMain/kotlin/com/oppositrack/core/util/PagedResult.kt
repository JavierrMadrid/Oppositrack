package com.oppositrack.core.util

/**
 * Página de resultados con el total de filas del servidor.
 *
 * @property items filas de la página solicitada.
 * @property total total de filas que cumplen el filtro, o null si el backend
 * no lo pudo calcular (por ejemplo, porque no envió la cabecera de conteo).
 */
data class PagedResult<T>(
    val items: List<T>,
    val total: Int?
)
