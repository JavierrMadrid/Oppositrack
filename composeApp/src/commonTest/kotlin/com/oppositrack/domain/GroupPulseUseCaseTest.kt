package com.oppositrack.domain

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupChallengeRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakePinnedMessageRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.GroupChallenge
import com.oppositrack.domain.model.GroupChallengeProgress
import com.oppositrack.domain.model.GroupPulseAggregate
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.GetGroupPulseUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn

/**
 * Tests de [GetGroupPulseUseCase] (P-18) con el fake de la RPC agregada.
 *
 * El caso de uso ya no cuenta miembros ni entrenamientos en cliente: consume
 * [GroupPulseAggregate] del repositorio y solo resuelve nombre del grupo,
 * nombre del entrenador y mensaje fijado por separado. El progreso del reto
 * (P-19) llega ya persistido en la RPC y el fake permite simularlo con
 * `seedProgress`.
 */
class GroupPulseUseCaseTest {

    private lateinit var groupRepository: FakeGroupRepository
    private lateinit var challengeRepository: FakeGroupChallengeRepository
    private lateinit var trainingRepository: FakeTrainingRepository
    private lateinit var pinnedRepository: FakePinnedMessageRepository
    private lateinit var userRepository: FakeUserRepository

    private fun useCase(
        sessionUserId: String? = MEMBER_ID
    ): GetGroupPulseUseCase = GetGroupPulseUseCase(
        getCurrentUserUseCase = GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(sessionUserId),
            userRepository = userRepository
        ),
        groupRepository = groupRepository,
        groupChallengeRepository = challengeRepository,
        pinnedMessageRepository = pinnedRepository,
        userRepository = userRepository
    )

    @BeforeTest
    fun setup() {
        runBlocking {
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
            groupRepository.addMemberToGroup(GROUP_ID, OTHER_MEMBER_ID)
        }
    }

    @AfterTest
    fun teardown() {
        groupRepository.clear()
        challengeRepository.clear()
        trainingRepository.clear()
        pinnedRepository.clear()
        userRepository.clear()
    }

    // =========================================================================
    // AGREGADOS DE LA RPC
    // =========================================================================

    @Test
    fun memberConsumesTheAggregatesFromTheRpc() = runBlocking {
        challengeRepository.pulseOverride = GroupPulseAggregate(
            memberCount = 2,
            trainingTodayCount = 1,
            completedTodayCount = 1,
            activeChallenge = progress(current = 1, target = 5)
        )

        val pulse = useCase()(GetGroupPulseUseCase.Params(GROUP_ID)).getOrNull()!!

        assertEquals(GROUP_ID, pulse.groupId)
        assertEquals("Police Training Group", pulse.groupName)
        assertEquals("Test Trainer", pulse.trainerName)
        assertEquals(2, pulse.memberCount)
        assertEquals(1, pulse.trainingTodayCount)
        assertEquals(1, pulse.completedTodayCount)
        assertEquals(1, assertNotNull(pulse.activeChallenge).currentTrainings)
        assertEquals(1, challengeRepository.getGroupPulseCalls)
    }

    @Test
    fun trainerConsumesTheSameAggregatesFromTheRpc() = runBlocking {
        challengeRepository.pulseOverride = GroupPulseAggregate(
            memberCount = 2,
            trainingTodayCount = 2,
            completedTodayCount = 0,
            activeChallenge = null
        )

        val pulse = useCase(sessionUserId = TRAINER_ID)(
            GetGroupPulseUseCase.Params(GROUP_ID)
        ).getOrNull()!!

        assertEquals(2, pulse.memberCount)
        assertEquals(2, pulse.trainingTodayCount)
        assertEquals(0, pulse.completedTodayCount)
        assertEquals(1, challengeRepository.getGroupPulseCalls)
    }

    @Test
    fun noActiveChallengeIsExposedAsNull() = runBlocking {
        challengeRepository.pulseOverride = GroupPulseAggregate(
            memberCount = 2,
            trainingTodayCount = 0,
            completedTodayCount = 0,
            activeChallenge = null
        )

        val pulse = useCase()(GetGroupPulseUseCase.Params(GROUP_ID)).getOrNull()!!

        assertNull(pulse.activeChallenge)
    }

    @Test
    fun challengeAchievedIsExposedByTheProgressModel() = runBlocking {
        challengeRepository.pulseOverride = GroupPulseAggregate(
            memberCount = 2,
            trainingTodayCount = 1,
            completedTodayCount = 1,
            activeChallenge = progress(current = 5, target = 5)
        )

        val progress = assertNotNull(
            useCase()(GetGroupPulseUseCase.Params(GROUP_ID))
                .getOrNull()!!
                .activeChallenge
        )

        assertTrue(progress.isTargetReached)
        assertEquals(1f, progress.fraction)
        assertEquals(5, progress.targetTrainings)
    }

    @Test
    fun nonMemberIsRejectedByTheRpcAndTheUseCaseSurfacesTheMessage() = runBlocking {
        challengeRepository.currentUserId = OUTSIDER_ID
        challengeRepository.pulseOverride = null

        val result = useCase(sessionUserId = OUTSIDER_ID)(
            GetGroupPulseUseCase.Params(GROUP_ID)
        )

        assertTrue(result.isError)
        assertTrue((result as com.oppositrack.core.util.Result.Error).message!!.contains("perten"))
    }

    @Test
    fun fakeComputesCompletedTrainingsForTheAggregate() = runBlocking {
        trainingRepository.seed(training("a1", MEMBER_ID, TODAY, TrainingStatus.SCHEDULED))
        trainingRepository.seed(training("a2", MEMBER_ID, TODAY, TrainingStatus.COMPLETED, completedAt = TODAY_10))
        trainingRepository.seed(training("b1", OTHER_MEMBER_ID, TODAY, TrainingStatus.SCHEDULED))
        trainingRepository.seed(training("b2", OTHER_MEMBER_ID, TODAY, TrainingStatus.COMPLETED, completedAt = TODAY_11))
        challengeRepository.seed(challenge(start = CHALLENGE_START, end = CHALLENGE_END, target = 5))

        val aggregate = challengeRepository.getGroupPulse(GROUP_ID).getOrNull()!!

        assertEquals(2, aggregate.memberCount)
        assertEquals(2, aggregate.trainingTodayCount)
        assertEquals(2, aggregate.completedTodayCount)
        assertEquals(2, assertNotNull(aggregate.activeChallenge).currentTrainings)
    }

    @Test
    fun fakeCountsTrainingsNotDistinctMembers() = runBlocking {
        trainingRepository.seed(
            training("m1", MEMBER_ID, TODAY, TrainingStatus.COMPLETED, completedAt = TODAY_10)
        )
        trainingRepository.seed(
            training("m2", MEMBER_ID, TODAY, TrainingStatus.COMPLETED, completedAt = TODAY_11)
        )
        challengeRepository.seed(challenge(start = CHALLENGE_START, end = CHALLENGE_END, target = 5))

        val aggregate = challengeRepository.getGroupPulse(GROUP_ID).getOrNull()!!

        assertEquals(1, aggregate.completedTodayCount)
        assertEquals(2, assertNotNull(aggregate.activeChallenge).currentTrainings)
    }

    @Test
    fun pulseReadsPersistedProgressInsteadOfRecountingTrainings() = runBlocking {
        trainingRepository.seed(
            training("m1", MEMBER_ID, TODAY, TrainingStatus.COMPLETED, completedAt = TODAY_10)
        )
        challengeRepository.seed(challenge(start = CHALLENGE_START, end = CHALLENGE_END, target = 10))
        challengeRepository.seedProgress("challenge-1", MEMBER_ID, completedTrainings = 4)

        val aggregate = challengeRepository.getGroupPulse(GROUP_ID).getOrNull()!!

        assertEquals(4, assertNotNull(aggregate.activeChallenge).currentTrainings)
        assertEquals(4, challengeRepository.getProgress("challenge-1").getOrNull())
    }

    // =========================================================================
    // MENSAJE FIJADO Y NOMBRE DEL ENTRENADOR
    // =========================================================================

    @Test
    fun pinnedMessageIsLoadedSeparately() = runBlocking {
        challengeRepository.pulseOverride = emptyAggregate()
        pinnedRepository.seed(
            PinnedMessage(
                id = "pinned",
                trainerId = TRAINER_ID,
                groupId = GROUP_ID,
                content = "Hoy entrenamos todos juntos",
                createdAt = TODAY_10,
                updatedAt = TODAY_10
            )
        )

        val pulse = useCase()(GetGroupPulseUseCase.Params(GROUP_ID)).getOrNull()!!

        assertEquals("Hoy entrenamos todos juntos", assertNotNull(pulse.pinnedMessage).content)
    }

    @Test
    fun pinnedMessageIsNullWhenThereIsNone() = runBlocking {
        challengeRepository.pulseOverride = emptyAggregate()

        val pulse = useCase()(GetGroupPulseUseCase.Params(GROUP_ID)).getOrNull()!!

        assertNull(pulse.pinnedMessage)
    }

    @Test
    fun trainerNameFailureDoesNotBreakThePulse() = runBlocking {
        challengeRepository.pulseOverride = emptyAggregate()
        userRepository.failGetUsersByIds = IllegalStateException("fallo simulado")

        val pulse = useCase()(GetGroupPulseUseCase.Params(GROUP_ID)).getOrNull()!!

        assertNull(pulse.trainerName)
        assertEquals(2, pulse.memberCount)
    }

    // =========================================================================
    // AUTORIZACIÓN Y ERRORES
    // =========================================================================

    @Test
    fun blankGroupIdIsRejected() = runBlocking {
        assertTrue(useCase()(GetGroupPulseUseCase.Params("   ")).isError)
    }

    @Test
    fun missingSessionIsRejected() = runBlocking {
        assertTrue(useCase(sessionUserId = null)(GetGroupPulseUseCase.Params(GROUP_ID)).isError)
    }

    @Test
    fun missingGroupReturnsError() = runBlocking {
        assertTrue(useCase()(GetGroupPulseUseCase.Params("missing-group")).isError)
    }

    @Test
    fun rpcErrorsArePropagated() = runBlocking {
        challengeRepository.failGetGroupPulse = IllegalStateException("fallo simulado")

        assertTrue(useCase()(GetGroupPulseUseCase.Params(GROUP_ID)).isError)
    }

    @Test
    fun pinnedMessageErrorsArePropagated() = runBlocking {
        challengeRepository.pulseOverride = emptyAggregate()
        pinnedRepository.failGet = IllegalStateException("fallo simulado")

        assertTrue(useCase()(GetGroupPulseUseCase.Params(GROUP_ID)).isError)
    }

    @Test
    fun fakeExcludesNotesAndCancelledTrainings() = runBlocking {
        trainingRepository.seed(
            training("note", MEMBER_ID, TODAY, TrainingStatus.COMPLETED, type = TrainingType.NOTE)
        )
        trainingRepository.seed(
            training("cancelled", MEMBER_ID, TODAY, TrainingStatus.CANCELLED)
        )
        trainingRepository.seed(
            training("real", OTHER_MEMBER_ID, TODAY, TrainingStatus.SCHEDULED)
        )

        val aggregate = challengeRepository.getGroupPulse(GROUP_ID).getOrNull()!!

        assertEquals(1, aggregate.trainingTodayCount)
        assertEquals(0, aggregate.completedTodayCount)
    }

    @Test
    fun fakeCountsCompletedTodayByCompletedAtNotScheduledDate() = runBlocking {
        // Completado hoy aunque estuviera programado ayer.
        trainingRepository.seed(
            training("a", MEMBER_ID, YESTERDAY, TrainingStatus.COMPLETED, completedAt = TODAY_10)
        )
        // Programado hoy pero completado ayer.
        trainingRepository.seed(
            training("b", OTHER_MEMBER_ID, TODAY, TrainingStatus.COMPLETED, completedAt = YESTERDAY_10)
        )

        val aggregate = challengeRepository.getGroupPulse(GROUP_ID).getOrNull()!!

        assertEquals(1, aggregate.trainingTodayCount)
        assertEquals(1, aggregate.completedTodayCount)
    }

    @Test
    fun trainerOfAnEmptyGroupSeesZeroMembers() = runBlocking {
        val emptyGroup = groupRepository.createGroup(
            trainerId = TRAINER_ID,
            name = "Grupo vacío",
            description = null,
            maxMembers = null,
            oppositionTypeId = null
        ).getOrNull()!!
        challengeRepository.currentUserId = TRAINER_ID

        val pulse = useCase(sessionUserId = TRAINER_ID)(
            GetGroupPulseUseCase.Params(emptyGroup.id)
        ).getOrNull()!!

        assertEquals(0, pulse.memberCount)
        assertEquals(0, pulse.trainingTodayCount)
        assertEquals(0, pulse.completedTodayCount)
        assertNull(pulse.activeChallenge)
    }

    @Test
    fun blankGroupIdDoesNotCallTheRpc() = runBlocking {
        assertTrue(useCase()(GetGroupPulseUseCase.Params("   ")).isError)
        assertEquals(0, challengeRepository.getGroupPulseCalls)
    }

    @Test
    fun missingSessionDoesNotCallTheRpc() = runBlocking {
        assertTrue(useCase(sessionUserId = null)(GetGroupPulseUseCase.Params(GROUP_ID)).isError)
        assertEquals(0, challengeRepository.getGroupPulseCalls)
    }

    @Test
    fun missingGroupDoesNotCallTheRpc() = runBlocking {
        assertTrue(useCase()(GetGroupPulseUseCase.Params("missing-group")).isError)
        assertEquals(0, challengeRepository.getGroupPulseCalls)
    }

    @Test
    fun trainerNameIsResolvedInOneBatch() = runBlocking {
        challengeRepository.pulseOverride = emptyAggregate()

        val pulse = useCase()(GetGroupPulseUseCase.Params(GROUP_ID)).getOrNull()!!

        assertEquals("Test Trainer", pulse.trainerName)
        assertEquals(1, userRepository.getUsersByIdsCalls)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun emptyAggregate() = GroupPulseAggregate(
        memberCount = 2,
        trainingTodayCount = 0,
        completedTodayCount = 0,
        activeChallenge = null
    )

    private fun progress(current: Int, target: Int): GroupChallengeProgress =
        GroupChallengeProgress(
            challenge = challenge(start = CHALLENGE_START, end = CHALLENGE_END, target = target),
            currentTrainings = current
        )

    private fun challenge(
        start: LocalDate,
        end: LocalDate,
        target: Int
    ): GroupChallenge = GroupChallenge(
        id = "challenge-1",
        groupId = GROUP_ID,
        title = "Reto de diciembre",
        description = "Completad entrenamientos entre todos",
        targetTrainings = target,
        startDate = start,
        endDate = end,
        createdBy = TRAINER_ID,
        createdAt = Instant.parse("2026-12-01T09:00:00Z"),
        updatedAt = Instant.parse("2026-12-01T09:00:00Z")
    )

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

    private fun trainer(id: String): User {
        val now = Instant.parse("2026-01-01T00:00:00Z")
        return User(
            id = id,
            email = id + "@test.com",
            name = "Test Trainer",
            role = UserRole.TRAINER,
            subscriptionType = SubscriptionType.TRAINER_PRO,
            createdAt = now,
            updatedAt = now
        )
    }

    private fun client(id: String, name: String): User {
        val now = Instant.parse("2026-01-01T00:00:00Z")
        return User(
            id = id,
            email = id + "@test.com",
            name = name,
            role = UserRole.CLIENT,
            subscriptionType = SubscriptionType.FREE,
            trainerId = TRAINER_ID,
            createdAt = now,
            updatedAt = now
        )
    }

    private companion object {
        const val GROUP_ID = "fake-group-1"
        const val TRAINER_ID = "fake-trainer-1"
        const val MEMBER_ID = "fake-client-1"
        const val OTHER_MEMBER_ID = "fake-client-2"
        const val OUTSIDER_ID = "outsider-client"

        val TODAY = LocalDate(2026, 12, 4)
        val YESTERDAY = LocalDate(2026, 12, 3)
        val CHALLENGE_START = LocalDate(2026, 12, 1)
        val CHALLENGE_END = LocalDate(2026, 12, 7)
        val TODAY_10: Instant = Instant.parse("2026-12-04T10:00:00Z")
        val TODAY_11: Instant = Instant.parse("2026-12-04T11:00:00Z")
        val YESTERDAY_10: Instant = Instant.parse("2026-12-03T10:00:00Z")
    }
}
