package com.oppositrack.presentation.trainer.groupdetail

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupChallengeRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakePinnedMessageRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.AddClientToGroupUseCase
import com.oppositrack.domain.usecase.group.CreateGroupChallengeUseCase
import com.oppositrack.domain.usecase.group.DeleteGroupChallengeUseCase
import com.oppositrack.domain.usecase.group.DeleteGroupUseCase
import com.oppositrack.domain.usecase.group.GetGroupPulseUseCase
import com.oppositrack.domain.usecase.group.GetGroupByIdUseCase
import com.oppositrack.domain.usecase.group.GetGroupMembersUseCase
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
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toInstant

/**
 * P-12 · duplicar la semana anterior del grupo desde el detalle del entrenador.
 *
 * La semana actual se inyecta con un reloj fijo para no depender de la fecha
 * real: origen = 30 nov 2026, destino = 7 dic 2026.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GroupDetailDuplicateWeekViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var groupRepository: FakeGroupRepository
    private lateinit var challengeRepository: FakeGroupChallengeRepository
    private lateinit var userRepository: FakeUserRepository
    private lateinit var pinnedRepository: FakePinnedMessageRepository
    private lateinit var trainingRepository: FakeTrainingRepository

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        groupRepository = FakeGroupRepository()
        userRepository = FakeUserRepository()
        pinnedRepository = FakePinnedMessageRepository(groupRepository)
        trainingRepository = FakeTrainingRepository()
        challengeRepository = FakeGroupChallengeRepository(
            groupRepository = groupRepository,
            trainingRepository = trainingRepository
        )
        challengeRepository.currentUserId = TRAINER_ID
        trainingRepository.clear() // sin entrenamientos de ejemplo: cada test siembra
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        groupRepository.clear()
        challengeRepository.clear()
        userRepository.clear()
        pinnedRepository.clear()
        trainingRepository.clear()
    }

    @Test
    fun `duplicates the previous week and reports how many trainings were copied`() = runTest(dispatcher) {
        seedTraining("source-1", "Fuerza A", LocalDate(2026, 11, 30), LocalTime(18, 0))
        seedTraining("source-2", "Fuerza B", LocalDate(2026, 12, 2), LocalTime(19, 0))

        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading && it.group != null }
        assertEquals(LocalDate(2026, 12, 7), viewModel.state.value.currentWeekStart)
        assertEquals(LocalDate(2026, 11, 30), viewModel.state.value.previousWeekStart)

        viewModel.onEvent(GroupDetailEvent.OpenDuplicateWeekDialog)
        assertTrue(viewModel.state.value.showDuplicateWeekDialog)

        viewModel.onEvent(GroupDetailEvent.ConfirmDuplicateWeek)
        val state = awaitState(viewModel) {
            !it.isDuplicatingWeek && it.feedbackMessage != null
        }

        assertFalse(state.showDuplicateWeekDialog)
        val feedback = state.feedbackMessage!!
        assertTrue(feedback.contains("2 entrenamientos"))
        assertTrue(feedback.contains("7"))
        assertEquals(1, trainingRepository.createTrainingsBatchCalls)

        val copies = trainingRepository.getAllTrainings()
            .filter { it.title in setOf("Fuerza A", "Fuerza B") && it.id !in setOf("source-1", "source-2") }
        assertEquals(2, copies.size)
    }

    @Test
    fun `an empty previous week is not an error and creates nothing`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading && it.group != null }

        viewModel.onEvent(GroupDetailEvent.OpenDuplicateWeekDialog)
        viewModel.onEvent(GroupDetailEvent.ConfirmDuplicateWeek)

        val state = awaitState(viewModel) {
            !it.isDuplicatingWeek && it.feedbackMessage != null
        }

        assertFalse(state.showDuplicateWeekDialog)
        assertNull(state.duplicateWeekError)
        assertTrue(state.feedbackMessage!!.contains("No había entrenamientos"))
        assertEquals(0, trainingRepository.createTrainingsBatchCalls)
        assertTrue(trainingRepository.getAllTrainings().isEmpty())
    }

    @Test
    fun `a batch error keeps the dialog open with the message`() = runTest(dispatcher) {
        seedTraining("source-1", "Fuerza A", LocalDate(2026, 11, 30), LocalTime(18, 0))
        trainingRepository.failCreateTrainingsBatch =
            IllegalStateException("fallo simulado del lote")

        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading && it.group != null }

        viewModel.onEvent(GroupDetailEvent.OpenDuplicateWeekDialog)
        viewModel.onEvent(GroupDetailEvent.ConfirmDuplicateWeek)

        val state = awaitState(viewModel) {
            !it.isDuplicatingWeek && it.duplicateWeekError != null
        }

        assertTrue(state.showDuplicateWeekDialog)
        assertTrue(state.duplicateWeekError!!.contains("Error simulado"))
        assertNull(state.feedbackMessage)
        assertEquals(1, trainingRepository.createTrainingsBatchCalls)
        assertEquals(1, trainingRepository.getAllTrainings().size)
    }

    @Test
    fun `dismissing the dialog clears the pending error`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading && it.group != null }

        viewModel.onEvent(GroupDetailEvent.OpenDuplicateWeekDialog)
        viewModel.onEvent(GroupDetailEvent.DismissDuplicateWeekDialog)

        val state = viewModel.state.value
        assertFalse(state.showDuplicateWeekDialog)
        assertNull(state.duplicateWeekError)
    }

    private fun createViewModel(): GroupDetailViewModel = createViewModel(currentWeek = LocalDate(2026, 12, 7))

    private fun createViewModel(currentWeek: LocalDate): GroupDetailViewModel {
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
            currentWeekStartProvider = { currentWeek }
        )
    }

    private fun seedTraining(id: String, title: String, date: LocalDate, time: LocalTime) {
        val instant = LocalDateTime(date, time).toInstant(APP_TIME_ZONE)
        val now = Clock.System.now()
        trainingRepository.seed(
            Training(
                id = id,
                clientId = CLIENT_ID,
                trainerId = TRAINER_ID,
                groupId = GROUP_ID,
                trainingType = TrainingType.TRAINER_ASSIGNED,
                title = title,
                description = "Descripción de " + title,
                estimatedDuration = 45,
                scheduledDate = instant,
                status = TrainingStatus.COMPLETED,
                createdAt = now,
                updatedAt = now
            )
        )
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
        const val TRAINER_ID = "fake-trainer-1"
        const val CLIENT_ID = "fake-client-1"
        const val GROUP_ID = "fake-group-1"
    }
}
