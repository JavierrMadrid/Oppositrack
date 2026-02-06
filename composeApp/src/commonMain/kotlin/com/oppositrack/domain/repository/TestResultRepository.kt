package com.oppositrack.domain.repository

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
