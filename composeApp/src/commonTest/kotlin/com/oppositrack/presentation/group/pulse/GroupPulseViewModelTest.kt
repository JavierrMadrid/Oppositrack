package com.oppositrack.presentation.group.pulse

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupChallengeRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakePinnedMessageRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.GroupChallenge
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.GetGroupPulseUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn

/**
 * P-18 · pulso del grupo visto por el cliente.
 *
 * El reloj del caso de uso está fijo en el 4 dic 2026 para que "hoy", la
 * ventana del reto y los completados sean deterministas.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GroupPulseViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var groupRepository: FakeGroupRepository
    private lateinit var challengeRepository: FakeGroupChallengeRepository
    private lateinit var trainingRepository: FakeTrainingRepository
    private lateinit var pinnedRepository: FakePinnedMessageRepository
    private lateinit var userRepository: FakeUserRepository

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        groupRepository = FakeGroupRepository()
        trainingRepository = FakeTrainingRepository()
        challengeRepository = FakeGroupChallengeRepository(
            groupRepository = groupRepository,
            trainingRepository = trainingRepository,
            today = TODAY
        )
        pinnedRepository = FakePinnedMessageRepository(groupRepository)
        userRepository = FakeUserRepository()
        trainingRepository.clear()
        userRepository.clear()
        userRepository.addUser(client(MEMBER_ID, "Ana"))
        userRepository.addUser(client(OTHER_MEMBER_ID, "Luis"))
        userRepository.addUser(trainer(TRAINER_ID))
        userRepository.addUser(client(OUTSIDER_ID, "Marta"))
        challengeRepository.currentUserId = MEMBER_ID
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        groupRepository.clear()
        challengeRepository.clear()
        trainingRepository.clear()
        pinnedRepository.clear()
        userRepository.clear()
    }

    @Test
    fun `member sees today's pulse with challenge and pinned message`() = runTest(dispatcher) {
        groupRepository.addMemberToGroup(GROUP_ID, OTHER_MEMBER_ID)
        trainingRepository.seed(training("t1", MEMBER_ID, TODAY, TrainingStatus.SCHEDULED))
        trainingRepository.seed(
            training(
                id = "t2",
                clientId = MEMBER_ID,
                scheduledDate = TODAY,
                status = TrainingStatus.COMPLETED,
                completedAt = TODAY_10
            )
        )
        trainingRepository.seed(
            training(
                id = "t3",
                clientId = OTHER_MEMBER_ID,
                scheduledDate = TODAY,
                status = TrainingStatus.SCHEDULED
            )
        )
        challengeRepository.seed(challenge(target = 5))
        pinnedRepository.seed(pinnedMessage("Traed agua al entreno del sábado"))

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading && it.pulse != null }

        val pulse = assertNotNull(state.pulse)
        assertEquals(GROUP_ID, pulse.groupId)
        assertEquals("Police Training Group", pulse.groupName)
        assertEquals("Test Trainer", pulse.trainerName)
        assertEquals(2, pulse.memberCount)
        assertEquals(2, pulse.trainingTodayCount)
        assertEquals(1, pulse.completedTodayCount)
        assertEquals("Reto de diciembre", pulse.activeChallenge?.challenge?.title)
        assertEquals(1, pulse.activeChallenge?.currentTrainings)
        assertEquals("Traed agua al entreno del sábado", pulse.pinnedMessage?.content)
        assertNull(state.error)
    }

    @Test
    fun `pulse works without challenge or pinned message`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading && it.pulse != null }

        val pulse = assertNotNull(state.pulse)
        assertEquals(1, pulse.memberCount)
        assertEquals(0, pulse.trainingTodayCount)
        assertEquals(0, pulse.completedTodayCount)
        assertNull(pulse.activeChallenge)
        assertNull(pulse.pinnedMessage)
        assertFalse(state.hasChallenge)
    }

    @Test
    fun `challenge is marked as reached when the goal is met`() = runTest(dispatcher) {
        trainingRepository.seed(
            training(
                id = "t1",
                clientId = MEMBER_ID,
                scheduledDate = TODAY,
                status = TrainingStatus.COMPLETED,
                completedAt = TODAY_10
            )
        )
        challengeRepository.seed(challenge(target = 1))

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading && it.pulse?.activeChallenge != null }

        val progress = assertNotNull(state.pulse?.activeChallenge)
        assertTrue(progress.isTargetReached)
        assertEquals(1f, progress.fraction)
        assertEquals(1, progress.currentTrainings)
        assertEquals(1, progress.targetTrainings)
    }

    @Test
    fun `load error is exposed and refresh recovers`() = runTest(dispatcher) {
        challengeRepository.failGetGroupPulse = IllegalStateException("fallo simulado")

        val viewModel = createViewModel()
        val errorState = awaitState(viewModel) { !it.isLoading && it.error != null }
        assertNull(errorState.pulse)
        assertNotNull(errorState.error)

        challengeRepository.failGetGroupPulse = null
        viewModel.onEvent(GroupPulseEvent.Refresh)

        val recovered = awaitState(viewModel) {
            !it.isLoading && !it.isRefreshing && it.pulse != null
        }
        assertNull(recovered.error)
        assertNotNull(recovered.pulse)
    }

    private fun createViewModel(sessionUserId: String = MEMBER_ID): GroupPulseViewModel {
        challengeRepository.currentUserId = sessionUserId
        val currentUser = GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(sessionUserId),
            userRepository = userRepository
        )
        return GroupPulseViewModel(
            groupId = GROUP_ID,
            getGroupPulseUseCase = GetGroupPulseUseCase(
                getCurrentUserUseCase = currentUser,
                groupRepository = groupRepository,
                groupChallengeRepository = challengeRepository,
                pinnedMessageRepository = pinnedRepository,
                userRepository = userRepository
            )
        )
    }

    @Test
    fun `user outside the group sees a clear error`() = runTest(dispatcher) {
        val viewModel = createViewModel(sessionUserId = OUTSIDER_ID)
        val state = awaitState(viewModel) { !it.isLoading && it.error != null }

        assertNull(state.pulse)
        assertTrue(state.error!!.contains("perteneces", ignoreCase = true))
    }

    private fun training(
        id: String,
        clientId: String,
        scheduledDate: LocalDate,
        status: TrainingStatus,
        type: TrainingType = TrainingType.FREE,
        completedAt: Instant? = null
    ): Training {
        val now = Instant.parse("2026-11-01T10:00:00Z")
        return Training(
            id = id,
            clientId = clientId,
            trainerId = TRAINER_ID,
            trainingType = type,
            title = "Sesión $id",
            scheduledDate = scheduledDate.atStartOfDayIn(APP_TIME_ZONE),
            status = status,
            createdAt = now,
            updatedAt = now,
            completedAt = completedAt
        )
    }

    private fun challenge(target: Int): GroupChallenge = GroupChallenge(
        id = "challenge-1",
        groupId = GROUP_ID,
        title = "Reto de diciembre",
        description = "Completad entrenamientos entre todos",
        targetTrainings = target,
        startDate = CHALLENGE_START,
        endDate = CHALLENGE_END,
        createdBy = TRAINER_ID,
        createdAt = Instant.parse("2026-12-01T09:00:00Z"),
        updatedAt = Instant.parse("2026-12-01T09:00:00Z")
    )

    private fun pinnedMessage(content: String): PinnedMessage {
        val now = Instant.parse("2026-12-02T09:00:00Z")
        return PinnedMessage(
            id = "pinned-group",
            trainerId = TRAINER_ID,
            groupId = GROUP_ID,
            content = content,
            createdAt = now,
            updatedAt = now,
            trainerName = "Test Trainer"
        )
    }

    private fun trainer(id: String) = com.oppositrack.domain.model.User(
        id = id,
        email = "$id@test.com",
        name = "Test Trainer",
        role = com.oppositrack.domain.model.UserRole.TRAINER,
        subscriptionType = com.oppositrack.domain.model.SubscriptionType.TRAINER_PRO,
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T00:00:00Z")
    )

    private fun client(id: String, name: String) = com.oppositrack.domain.model.User(
        id = id,
        email = "$id@test.com",
        name = name,
        role = com.oppositrack.domain.model.UserRole.CLIENT,
        subscriptionType = com.oppositrack.domain.model.SubscriptionType.FREE,
        trainerId = TRAINER_ID,
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T00:00:00Z")
    )

    private class FixedClock(private val instant: Instant) : Clock {
        override fun now(): Instant = instant
    }

    private suspend fun awaitState(
        viewModel: GroupPulseViewModel,
        predicate: (GroupPulseState) -> Boolean
    ): GroupPulseState {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (TimeSource.Monotonic.markNow() < deadline) {
            val state = viewModel.state.value
            if (predicate(state)) return state
            withContext(Dispatchers.Default) { delay(2) }
        }
        throw AssertionError("Timeout esperando el estado del ViewModel: ${viewModel.state.value}")
    }

    private companion object {
        const val GROUP_ID = "fake-group-1"
        const val TRAINER_ID = "fake-trainer-1"
        const val MEMBER_ID = "fake-client-1"
        const val OTHER_MEMBER_ID = "fake-client-2"
        const val OUTSIDER_ID = "outsider-client"

        val FIXED_NOW: Instant = Instant.parse("2026-12-04T12:00:00Z")
        val TODAY = LocalDate(2026, 12, 4)
        val CHALLENGE_START = LocalDate(2026, 12, 1)
        val CHALLENGE_END = LocalDate(2026, 12, 7)
        val TODAY_10: Instant = Instant.parse("2026-12-04T10:00:00Z")
    }
}
