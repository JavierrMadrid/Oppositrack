package com.oppositrack.presentation.trainer.groupdetail

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupChallengeRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakePinnedMessageRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.GroupChallenge
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.AddClientToGroupUseCase
import com.oppositrack.domain.usecase.group.CreateGroupChallengeUseCase
import com.oppositrack.domain.usecase.group.DeleteGroupChallengeUseCase
import com.oppositrack.domain.usecase.group.DeleteGroupUseCase
import com.oppositrack.domain.usecase.group.GetGroupByIdUseCase
import com.oppositrack.domain.usecase.group.GetGroupMembersUseCase
import com.oppositrack.domain.usecase.group.GetGroupPulseUseCase
import com.oppositrack.domain.usecase.group.RemoveClientFromGroupUseCase
import com.oppositrack.domain.usecase.group.UpdateGroupUseCase
import com.oppositrack.domain.usecase.opposition.GetAllOppositionsUseCase
import com.oppositrack.domain.usecase.pinned.GetPinnedMessageForGroupUseCase
import com.oppositrack.domain.usecase.pinned.PinGroupMessageUseCase
import com.oppositrack.domain.usecase.pinned.UnpinMessageUseCase
import com.oppositrack.domain.usecase.template.DuplicateGroupWeekUseCase
import com.oppositrack.domain.usecase.trainer.GetTrainerClientsUseCase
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
 * P-18 · pulso y retos colectivos en el detalle del grupo del entrenador.
 *
 * Cubre carga del pulso, creación con validación, borrado con confirmación y
 * los errores de cada acción. El reloj está fijo para no depender de la fecha
 * real.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GroupDetailPulseViewModelTest {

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
        userRepository.addUser(trainer(TRAINER_ID))
        userRepository.addUser(client(MEMBER_ID, "Ana"))
        userRepository.addUser(client(OTHER_MEMBER_ID, "Luis"))
        challengeRepository.currentUserId = TRAINER_ID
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
    fun `loads the group pulse for the trainer`() = runTest(dispatcher) {
        groupRepository.addMemberToGroup(GROUP_ID, OTHER_MEMBER_ID)
        trainingRepository.seed(training("t1", MEMBER_ID, TrainingStatus.COMPLETED, TODAY_10))
        trainingRepository.seed(training("t2", OTHER_MEMBER_ID, TrainingStatus.SCHEDULED))
        challengeRepository.seed(challenge(target = 5))

        val viewModel = createViewModel()
        val state = awaitState(viewModel) {
            !it.isLoadingPulse && it.pulse?.activeChallenge != null
        }

        val pulse = assertNotNull(state.pulse)
        assertEquals(2, pulse.memberCount)
        assertEquals(2, pulse.trainingTodayCount)
        assertEquals(1, pulse.completedTodayCount)
        assertEquals("Reto de diciembre", pulse.activeChallenge?.challenge?.title)
        assertEquals(1, pulse.activeChallenge?.currentTrainings)
        assertNull(state.pulseError)
    }

    @Test
    fun `creates a challenge and refreshes the pulse`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPulse }

        viewModel.onEvent(GroupDetailEvent.OpenCreateChallengeDialog)
        assertTrue(viewModel.state.value.showChallengeDialog)

        viewModel.onEvent(
            GroupDetailEvent.CreateChallenge(
                title = "Reto de enero",
                description = "Empezamos el año entrenando",
                targetTrainings = 10,
                startDate = TODAY,
                endDate = TODAY.plusDays(30)
            )
        )

        val state = awaitState(viewModel) {
            !it.isCreatingChallenge && it.pulse?.activeChallenge?.challenge?.title == "Reto de enero"
        }

        assertFalse(state.showChallengeDialog)
        assertEquals(1, challengeRepository.getAll().size)
        val created = challengeRepository.getAll().first()
        assertEquals("Empezamos el año entrenando", created.description)
        assertEquals(10, created.targetTrainings)
        assertEquals(TODAY, created.startDate)
        assertEquals(TODAY.plusDays(30), created.endDate)
    }

    @Test
    fun `empty title is rejected without creating`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPulse }

        viewModel.onEvent(GroupDetailEvent.OpenCreateChallengeDialog)
        viewModel.onEvent(
            GroupDetailEvent.CreateChallenge(
                title = "   ",
                description = null,
                targetTrainings = 5,
                startDate = TODAY,
                endDate = TODAY.plusDays(7)
            )
        )

        val state = awaitState(viewModel) { it.challengeDialogError != null }

        assertTrue(state.showChallengeDialog)
        assertTrue(state.challengeDialogError!!.contains("título"))
        assertTrue(challengeRepository.getAll().isEmpty())
    }

    @Test
    fun `non positive target is rejected without creating`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPulse }

        viewModel.onEvent(GroupDetailEvent.OpenCreateChallengeDialog)
        viewModel.onEvent(
            GroupDetailEvent.CreateChallenge(
                title = "Reto",
                description = null,
                targetTrainings = 0,
                startDate = TODAY,
                endDate = TODAY.plusDays(7)
            )
        )

        val state = awaitState(viewModel) { it.challengeDialogError != null }

        assertTrue(state.challengeDialogError!!.contains("objetivo"))
        assertTrue(challengeRepository.getAll().isEmpty())
    }

    @Test
    fun `end date before start date is rejected without creating`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPulse }

        viewModel.onEvent(GroupDetailEvent.OpenCreateChallengeDialog)
        viewModel.onEvent(
            GroupDetailEvent.CreateChallenge(
                title = "Reto",
                description = null,
                targetTrainings = 5,
                startDate = TODAY.plusDays(7),
                endDate = TODAY
            )
        )

        val state = awaitState(viewModel) { it.challengeDialogError != null }

        assertTrue(state.challengeDialogError!!.contains("fecha"))
        assertTrue(challengeRepository.getAll().isEmpty())
    }

    @Test
    fun `deletes the active challenge after confirmation`() = runTest(dispatcher) {
        challengeRepository.seed(challenge(target = 5))
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPulse && it.pulse?.activeChallenge != null }

        viewModel.onEvent(GroupDetailEvent.RequestDeleteChallenge)
        assertNotNull(viewModel.state.value.challengeToDelete)

        viewModel.onEvent(GroupDetailEvent.ConfirmDeleteChallenge)

        val state = awaitState(viewModel) {
            !it.isDeletingChallenge && it.pulse?.activeChallenge == null
        }

        assertNull(state.challengeToDelete)
        assertTrue(challengeRepository.getAll().isEmpty())
    }

    @Test
    fun `create error keeps the dialog open with the message`() = runTest(dispatcher) {
        challengeRepository.failCreate = IllegalStateException("fallo simulado")
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPulse }

        viewModel.onEvent(GroupDetailEvent.OpenCreateChallengeDialog)
        viewModel.onEvent(
            GroupDetailEvent.CreateChallenge(
                title = "Reto",
                description = null,
                targetTrainings = 5,
                startDate = TODAY,
                endDate = TODAY.plusDays(7)
            )
        )

        val state = awaitState(viewModel) { !it.isCreatingChallenge && it.challengeDialogError != null }

        assertTrue(state.showChallengeDialog)
        assertTrue(state.challengeDialogError!!.isNotBlank())
        assertTrue(challengeRepository.getAll().isEmpty())
    }

    @Test
    fun `delete error is exposed on the card`() = runTest(dispatcher) {
        challengeRepository.seed(challenge(target = 5))
        challengeRepository.failDelete = IllegalStateException("fallo simulado")
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPulse && it.pulse?.activeChallenge != null }

        viewModel.onEvent(GroupDetailEvent.RequestDeleteChallenge)
        viewModel.onEvent(GroupDetailEvent.ConfirmDeleteChallenge)

        val state = awaitState(viewModel) {
            !it.isDeletingChallenge && it.challengeActionError != null
        }

        assertTrue(state.challengeActionError!!.isNotBlank())
        assertEquals(1, challengeRepository.getAll().size)
        assertNotNull(state.pulse?.activeChallenge)
    }

    @Test
    fun `pulse load error is shown in the card`() = runTest(dispatcher) {
        challengeRepository.failGetGroupPulse = IllegalStateException("fallo simulado")

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoadingPulse && it.pulseError != null }

        assertNull(state.pulse)
    }

    private fun createViewModel(): GroupDetailViewModel {
        val currentUser = GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(TRAINER_ID),
            userRepository = userRepository
        )
        return GroupDetailViewModel(
            groupId = GROUP_ID,
            getGroupByIdUseCase = GetGroupByIdUseCase(groupRepository),
            getGroupMembersUseCase = GetGroupMembersUseCase(groupRepository),
            addClientToGroupUseCase = AddClientToGroupUseCase(groupRepository),
            removeClientFromGroupUseCase = RemoveClientFromGroupUseCase(groupRepository),
            updateGroupUseCase = UpdateGroupUseCase(groupRepository),
            deleteGroupUseCase = DeleteGroupUseCase(groupRepository),
            getTrainerClientsUseCase = GetTrainerClientsUseCase(userRepository, groupRepository),
            getCurrentUserUseCase = currentUser,
            getAllOppositionsUseCase = GetAllOppositionsUseCase(FakeOppositionRepository()),
            getPinnedMessageForGroupUseCase = GetPinnedMessageForGroupUseCase(
                getCurrentUserUseCase = currentUser,
                pinnedMessageRepository = pinnedRepository
            ),
            pinGroupMessageUseCase = PinGroupMessageUseCase(
                getCurrentUserUseCase = currentUser,
                pinnedMessageRepository = pinnedRepository
            ),
            unpinMessageUseCase = UnpinMessageUseCase(
                getCurrentUserUseCase = currentUser,
                pinnedMessageRepository = pinnedRepository
            ),
            duplicateGroupWeekUseCase = DuplicateGroupWeekUseCase(
                getCurrentUserUseCase = currentUser,
                groupRepository = groupRepository,
                trainingRepository = trainingRepository
            ),
            getGroupPulseUseCase = GetGroupPulseUseCase(
                getCurrentUserUseCase = currentUser,
                groupRepository = groupRepository,
                groupChallengeRepository = challengeRepository,
                pinnedMessageRepository = pinnedRepository,
                userRepository = userRepository
            ),
            createGroupChallengeUseCase = CreateGroupChallengeUseCase(
                getCurrentUserUseCase = currentUser,
                groupRepository = groupRepository,
                groupChallengeRepository = challengeRepository
            ),
            deleteGroupChallengeUseCase = DeleteGroupChallengeUseCase(
                getCurrentUserUseCase = currentUser,
                groupChallengeRepository = challengeRepository,
                groupRepository = groupRepository
            ),
            todayProvider = { TODAY }
        )
    }

    private fun training(
        id: String,
        clientId: String,
        status: TrainingStatus,
        completedAt: Instant? = null
    ): Training {
        val now = Instant.parse("2026-11-01T10:00:00Z")
        return Training(
            id = id,
            clientId = clientId,
            trainerId = TRAINER_ID,
            trainingType = TrainingType.FREE,
            title = "Sesión $id",
            scheduledDate = TODAY.atStartOfDayIn(APP_TIME_ZONE),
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
        startDate = TODAY.minusDays(3),
        endDate = TODAY.plusDays(3),
        createdBy = TRAINER_ID,
        createdAt = Instant.parse("2026-12-01T09:00:00Z"),
        updatedAt = Instant.parse("2026-12-01T09:00:00Z")
    )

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
        viewModel: GroupDetailViewModel,
        predicate: (GroupDetailState) -> Boolean
    ): GroupDetailState {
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

        val FIXED_NOW: Instant = Instant.parse("2026-12-04T12:00:00Z")
        val TODAY = LocalDate(2026, 12, 4)
        val TODAY_10: Instant = Instant.parse("2026-12-04T10:00:00Z")
    }
}

private fun LocalDate.plusDays(days: Int): LocalDate =
    LocalDate.fromEpochDays(toEpochDays() + days)

private fun LocalDate.minusDays(days: Int): LocalDate =
    LocalDate.fromEpochDays(toEpochDays() - days)
