package com.oppositrack.presentation.trainer.groupdetail

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupChallengeRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakePinnedMessageRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.PinnedMessage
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
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

/**
 * P-08 · mensaje fijado del grupo en el detalle del entrenador.
 *
 * Solo se comprueba el estado que consume la tarjeta: carga, fijar, editar,
 * desfijar con confirmación, validación de contenido y error de carga.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GroupDetailPinnedViewModelTest {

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
        trainingRepository = FakeTrainingRepository()
        challengeRepository = FakeGroupChallengeRepository(
            groupRepository = groupRepository,
            trainingRepository = trainingRepository
        )
        challengeRepository.currentUserId = TRAINER_ID
        pinnedRepository = FakePinnedMessageRepository(groupRepository)
        pinnedRepository.currentTrainerId = TRAINER_ID
        pinnedRepository.trainerNames[TRAINER_ID] = "Test Trainer"
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        groupRepository.clear()
        challengeRepository.clear()
        userRepository.clear()
        pinnedRepository.clear()
    }

    @Test
    fun `loads the pinned message of the group`() = runTest(dispatcher) {
        seedPinned("Mensaje del grupo")

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoadingPinned && it.pinnedMessage != null }

        assertEquals("Mensaje del grupo", state.pinnedMessage?.content)
        assertEquals(GROUP_ID, state.pinnedMessage?.groupId)
        assertNull(state.pinnedError)
    }

    @Test
    fun `pins a message when the group has none`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPinned && it.pinnedMessage == null }

        viewModel.onEvent(GroupDetailEvent.OpenPinDialog)
        assertTrue(viewModel.state.value.showPinDialog)

        viewModel.onEvent(GroupDetailEvent.SavePinned("Nuevo mensaje del grupo"))
        val state = awaitState(viewModel) {
            !it.isSavingPinned && it.pinnedMessage != null
        }

        assertFalse(state.showPinDialog)
        assertEquals("Nuevo mensaje del grupo", state.pinnedMessage?.content)
        assertEquals(1, pinnedRepository.getAll().size)
    }

    @Test
    fun `editing replaces the existing group message`() = runTest(dispatcher) {
        seedPinned("Mensaje antiguo")
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPinned && it.pinnedMessage != null }

        viewModel.onEvent(GroupDetailEvent.OpenPinDialog)
        viewModel.onEvent(GroupDetailEvent.SavePinned("Mensaje actualizado"))

        val state = awaitState(viewModel) {
            !it.isSavingPinned && it.pinnedMessage?.content == "Mensaje actualizado"
        }

        assertFalse(state.showPinDialog)
        assertEquals(1, pinnedRepository.getAll().size)
        assertEquals("Mensaje actualizado", pinnedRepository.getAll().first().content)
    }

    @Test
    fun `unpin asks for confirmation and removes the group message`() = runTest(dispatcher) {
        seedPinned("Mensaje del grupo")
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPinned && it.pinnedMessage != null }

        viewModel.onEvent(GroupDetailEvent.RequestUnpinPinned)
        assertTrue(viewModel.state.value.showUnpinPinnedDialog)

        viewModel.onEvent(GroupDetailEvent.ConfirmUnpinPinned)
        val state = awaitState(viewModel) {
            !it.isSavingPinned && it.pinnedMessage == null
        }

        assertFalse(state.showUnpinPinnedDialog)
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    @Test
    fun `empty content is rejected without saving`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPinned }

        viewModel.onEvent(GroupDetailEvent.OpenPinDialog)
        viewModel.onEvent(GroupDetailEvent.SavePinned("   "))

        val state = awaitState(viewModel) { it.pinDialogError != null }

        assertTrue(state.showPinDialog)
        assertTrue(state.pinDialogError!!.contains("vacío"))
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    @Test
    fun `content over 500 characters is rejected without saving`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPinned }

        viewModel.onEvent(GroupDetailEvent.OpenPinDialog)
        viewModel.onEvent(GroupDetailEvent.SavePinned("x".repeat(501)))

        val state = awaitState(viewModel) { it.pinDialogError != null }

        assertTrue(state.showPinDialog)
        assertTrue(state.pinDialogError!!.contains("500"))
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    @Test
    fun `load error keeps the card in error state`() = runTest(dispatcher) {
        pinnedRepository.failGet = IllegalStateException("fallo simulado")

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoadingPinned && it.pinnedError != null }

        assertNull(state.pinnedMessage)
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
            )
        )
    }

    private fun seedPinned(content: String) {
        val now = Clock.System.now()
        pinnedRepository.seed(
            PinnedMessage(
                id = "pinned-group",
                trainerId = TRAINER_ID,
                groupId = GROUP_ID,
                content = content,
                createdAt = now,
                updatedAt = now,
                trainerName = "Test Trainer"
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
        const val GROUP_ID = "fake-group-1"
    }
}
