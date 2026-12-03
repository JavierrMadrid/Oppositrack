package com.oppositrack.domain

import com.oppositrack.core.platform.PushTokenProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PushPlatform
import com.oppositrack.domain.model.PushTokenInfo
import com.oppositrack.domain.repository.PushTokenRepository
import com.oppositrack.domain.usecase.notification.RegisterPushTokenUseCase
import com.oppositrack.domain.usecase.notification.UnregisterPushTokenUseCase
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests de registro/borrado del token de push con fakes in-memory.
 */
class PushTokenUseCaseTest {

    private class FakeProvider(private val token: PushTokenInfo?) : PushTokenProvider {
        override suspend fun getToken(): PushTokenInfo? = token
    }

    private class FakeRepository(
        private val registerResult: Result<Unit> = Result.success(Unit),
        private val unregisterResult: Result<Unit> = Result.success(Unit)
    ) : PushTokenRepository {
        var registered: PushTokenInfo? = null
        var unregistered: String? = null

        override suspend fun register(token: PushTokenInfo): Result<Unit> {
            registered = token
            return registerResult
        }

        override suspend fun unregister(token: String): Result<Unit> {
            unregistered = token
            return unregisterResult
        }
    }

    private val token = PushTokenInfo("fcm-token", PushPlatform.ANDROID)

    @Test
    fun `register stores the current device token`() = runBlocking {
        val repository = FakeRepository()

        val result = RegisterPushTokenUseCase(FakeProvider(token), repository)()

        assertTrue(result.isSuccess)
        assertEquals(token, repository.registered)
    }

    @Test
    fun `register is a no-op when the platform has no token`() = runBlocking {
        val repository = FakeRepository()

        val result = RegisterPushTokenUseCase(FakeProvider(null), repository)()

        assertTrue(result.isSuccess)
        assertNull(repository.registered)
    }

    @Test
    fun `register propagates repository errors`() = runBlocking {
        val error = IllegalStateException("network")
        val repository = FakeRepository(registerResult = Result.error(error, "fallo"))

        val result = RegisterPushTokenUseCase(FakeProvider(token), repository)()

        assertTrue(result.isError)
        assertEquals(error, result.exceptionOrNull())
    }

    @Test
    fun `unregister deletes the current device token`() = runBlocking {
        val repository = FakeRepository()

        val result = UnregisterPushTokenUseCase(FakeProvider(token), repository)()

        assertTrue(result.isSuccess)
        assertEquals("fcm-token", repository.unregistered)
    }
}
