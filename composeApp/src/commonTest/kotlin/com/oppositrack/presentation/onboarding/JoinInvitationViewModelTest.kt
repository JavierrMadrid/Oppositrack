package com.oppositrack.presentation.onboarding

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.InvitationKind
import com.oppositrack.domain.model.invitationKindFor
import com.oppositrack.domain.model.normalizeInvitationCode
import com.oppositrack.domain.usecase.invitation.PendingInvitationHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * P-01: flujo del código de invitación post-registro.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class JoinInvitationViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeHandler(
        private val code: String?,
        private val joinResult: Result<String> = Result.success("Te has unido a tu entrenador")
    ) : PendingInvitationHandler {
        var cleared = false
        var joinCalls = 0

        override suspend fun getPendingCode(): Result<String?> = Result.success(code)

        override suspend fun joinCurrentUser(code: String): Result<String> {
            joinCalls++
            return joinResult
        }

        override suspend fun clearPendingCode(): Result<Unit> {
            cleared = true
            return Result.success(Unit)
        }
    }

    @Test
    fun `normalizes and classifies invitation codes`() {
        assertEquals("ABCD1234", normalizeInvitationCode(" abcd-1234 "))
        assertEquals(InvitationKind.TRAINER, invitationKindFor("ABCD1234"))
        assertEquals(InvitationKind.GROUP, invitationKindFor("ABC123"))
        assertNull(invitationKindFor("ABC12"))
    }

    @Test
    fun `applies a pending trainer code and clears it`() = runTest(dispatcher) {
        val handler = FakeHandler("ABCD1234")

        val viewModel = JoinInvitationViewModel(handler)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isSuccess)
        assertEquals(InvitationKind.TRAINER, viewModel.state.value.kind)
        assertTrue(handler.cleared)
        assertEquals(1, handler.joinCalls)
    }

    @Test
    fun `applies a pending group code`() = runTest(dispatcher) {
        val handler = FakeHandler(
            code = "ABC123",
            joinResult = Result.success("Te has unido a tu grupo")
        )

        val viewModel = JoinInvitationViewModel(handler)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isSuccess)
        assertEquals(InvitationKind.GROUP, viewModel.state.value.kind)
        assertEquals("Te has unido a tu grupo", viewModel.state.value.message)
    }

    @Test
    fun `keeps the code for retry when joining fails`() = runTest(dispatcher) {
        val handler = FakeHandler(
            code = "ABCD1234",
            joinResult = Result.error(IllegalStateException("expired"), "El código ha expirado")
        )

        val viewModel = JoinInvitationViewModel(handler)
        advanceUntilIdle()

        assertNull(viewModel.state.value.message)
        assertNotNull(viewModel.state.value.error)
        assertTrue(!handler.cleared)
        assertEquals("ABCD1234", viewModel.state.value.code)
    }

    @Test
    fun `skip clears the code and finishes`() = runTest(dispatcher) {
        val handler = FakeHandler("ABCD1234")
        val viewModel = JoinInvitationViewModel(handler)

        viewModel.onEvent(JoinInvitationEvent.Skip)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.finished)
        assertTrue(handler.cleared)
    }

    @Test
    fun `finishes immediately when there is no pending code`() = runTest(dispatcher) {
        val handler = FakeHandler(null)

        val viewModel = JoinInvitationViewModel(handler)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.finished)
        assertEquals(0, handler.joinCalls)
    }
}
