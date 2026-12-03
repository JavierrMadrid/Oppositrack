package com.oppositrack.domain.model

/**
 * Vista agregada de progreso de todas las pruebas físicas de una oposición.
 *
 * Se construye con una sola carga de resultados por cliente para que la capa de
 * presentación no tenga que lanzar una consulta por prueba (N+1).
 *
 * @property progress progreso por prueba, en el orden del catálogo. Solo
 * incluye pruebas con al menos un resultado registrado.
 * @property resultsByTestId todos los resultados del cliente agrupados por
 * `physicalTestId` y ordenados por fecha ascendente.
 */
data class TestProgressOverview(
    val progress: List<TestProgress>,
    val resultsByTestId: Map<String, List<TestResult>>
)
