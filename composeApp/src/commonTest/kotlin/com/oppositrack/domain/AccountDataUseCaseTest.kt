package com.oppositrack.domain

import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.AccountDataRepository
import com.oppositrack.domain.usecase.account.DeleteAccountUseCase
import com.oppositrack.domain.usecase.account.ExportAccountDataUseCase
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tests de exportación y borrado de cuenta (RGPD) con un repositorio fake.
 */
class AccountDataUseCaseTest {

    private class FakeAccountDataRepository(
        private val exportResult: Result<String> = Result.success("""{"profile":{}}"""),
        private val deleteResult: Result<Unit> = Result.success(Unit)
    ) : AccountDataRepository {
        override suspend fun exportData(): Result<String> = exportResult
        override suspend fun deleteAccount(): Result<Unit> = deleteResult
    }

    @Test
    fun `export returns the JSON from the repository`() = runBlocking {
        val useCase = ExportAccountDataUseCase(FakeAccountDataRepository())

        val result = useCase()

        assertTrue(result.isSuccess)
        assertEquals("""{"profile":{}}""", result.getOrNull())
    }

    @Test
    fun `export propagates repository errors`() = runBlocking {
        val error = IllegalStateException("network")
        val useCase = ExportAccountDataUseCase(
            FakeAccountDataRepository(exportResult = Result.error(error, "fallo"))
        )

        val result = useCase()

        assertTrue(result.isError)
        assertEquals(error, result.exceptionOrNull())
    }

    @Test
    fun `delete succeeds when the repository succeeds`() = runBlocking {
        val useCase = DeleteAccountUseCase(FakeAccountDataRepository())

        val result = useCase()

        assertTrue(result.isSuccess)
    }

    @Test
    fun `delete propagates repository errors`() = runBlocking {
        val error = IllegalStateException("server")
        val useCase = DeleteAccountUseCase(
            FakeAccountDataRepository(deleteResult = Result.error(error, "fallo"))
        )

        val result = useCase()

        assertTrue(result.isError)
        assertEquals(error, result.exceptionOrNull())
    }
}
