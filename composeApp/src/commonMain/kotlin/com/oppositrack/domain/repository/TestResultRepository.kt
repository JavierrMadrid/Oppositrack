package com.oppositrack.domain.repository

import com.oppositrack.core.util.PagedResult
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.ClientProgress
import com.oppositrack.domain.model.TestResult
import kotlin.time.Instant

/**
 * Repository for test results and client progress
 */
interface TestResultRepository {

    /**
     * Record a new test result
     */
    suspend fun recordTestResult(
        clientId: String,
        physicalTestId: String,
        trainingId: String?,
        value: Double,
        passed: Boolean,
        notes: String?
    ): Result<TestResult>

    /**
     * Get test results for a client
     */
    suspend fun getTestResultsForClient(clientId: String): Result<List<TestResult>>

    /**
     * Página de resultados de un cliente, ordenada por fecha descendente.
     *
     * [physicalTestId] es opcional: si se indica, filtra por esa prueba.
     * [limit] se normaliza a un mínimo de 1; [offset] a un mínimo de 0.
     * El total lo calcula el servidor (conteo exacto).
     */
    suspend fun getTestResultsForClientPage(
        clientId: String,
        physicalTestId: String? = null,
        limit: Int = 10,
        offset: Int = 0
    ): Result<PagedResult<TestResult>>

    /**
     * IDs de las pruebas físicas con al menos un resultado del cliente.
     * Consulta ligera (solo la columna `physical_test_id`), sin duplicados.
     */
    suspend fun getPhysicalTestIdsForClientResults(
        clientId: String
    ): Result<List<String>>

    /**
     * Carga en lote los resultados de varios clientes en una sola consulta
     * (`client_id IN (...)`), agrupados por cliente y ordenados por fecha
     * descendente dentro de cada grupo.
     *
     * Lista vacía → mapa vacío.
     */
    suspend fun getTestResultsForClients(clientIds: List<String>): Result<Map<String, List<TestResult>>>

    /**
     * Carga en lote los resultados asociados a una lista de entrenamientos
     * (`training_id IN (...)`) en una sola consulta.
     *
     * Lista vacía → lista vacía. Los resultados se devuelven ordenados por
     * fecha ascendente para que, al indexarlos por `trainingId`, prevalezca el
     * más reciente.
     */
    suspend fun getTestResultsByTrainingIds(trainingIds: List<String>): Result<List<TestResult>>

    /**
     * Get test results for a specific physical test
     */
    suspend fun getTestResultsForPhysicalTest(
        clientId: String,
        physicalTestId: String
    ): Result<List<TestResult>>

    /**
     * Get test result by ID
     */
    suspend fun getTestResultById(resultId: String): Result<TestResult>

    /**
     * Get test result by training ID
     */
    suspend fun getTestResultByTrainingId(trainingId: String): Result<TestResult>

    /**
     * Get client progress for a specific opposition
     */
    suspend fun getClientProgressForOpposition(
        clientId: String,
        oppositionTypeId: String
    ): Result<ClientProgress>

    /**
     * Get client progress for a specific physical test
     */
    suspend fun getClientProgressForTest(
        clientId: String,
        physicalTestId: String
    ): Result<ClientProgress>

    /**
     * Get test results within a date range
     */
    suspend fun getTestResultsInRange(
        clientId: String,
        startDate: Instant,
        endDate: Instant
    ): Result<List<TestResult>>

    /**
     * Delete test result
     */
    suspend fun deleteTestResult(resultId: String): Result<Unit>

    /**
     * Update test result
     */
    suspend fun updateTestResult(
        resultId: String,
        value: Double? = null,
        notes: String? = null
    ): Result<TestResult>
}
