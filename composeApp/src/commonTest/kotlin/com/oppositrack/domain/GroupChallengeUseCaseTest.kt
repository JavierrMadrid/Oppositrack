package com.oppositrack.domain

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupChallengeRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.GroupChallenge
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.CreateGroupChallengeUseCase
import com.oppositrack.domain.usecase.group.DeleteGroupChallengeUseCase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate

/**
 * Tests de los casos de uso de retos colectivos (P-18) con fakes in-memory:
 * validaciones, autoría del grupo y borrado.
 */
class GroupChallengeUseCaseTest {

    private lateinit var groupRepository: FakeGroupRepository
    private lateinit var challengeRepository: FakeGroupChallengeRepository
    private lateinit var userRepository: FakeUserRepository

    private fun createUseCase(
        sessionUserId: String? = TRAINER_ID
    ): CreateGroupChallengeUseCase = CreateGroupChallengeUseCase(
        getCurrentUserUseCase = GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(sessionUserId),
            userRepository = userRepository
        ),
        groupRepository = groupRepository,
        groupChallengeRepository = challengeRepository
    )

    private fun deleteUseCase(
        sessionUserId: String? = TRAINER_ID
    ): DeleteGroupChallengeUseCase = DeleteGroupChallengeUseCase(
        getCurrentUserUseCase = GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(sessionUserId),
            userRepository = userRepository
        ),
        groupChallengeRepository = challengeRepository,
        groupRepository = groupRepository
    )

    @BeforeTest
    fun setup() {
        groupRepository = FakeGroupRepository()
        challengeRepository = FakeGroupChallengeRepository()
        userRepository = FakeUserRepository()
        userRepository.clear()
        userRepository.addUser(trainer(TRAINER_ID))
        userRepository.addUser(trainer(OTHER_TRAINER_ID))
        userRepository.addUser(client(CLIENT_ID))
    }

    @AfterTest
    fun teardown() {
        groupRepository.clear()
        challengeRepository.clear()
        userRepository.clear()
    }

    // =========================================================================
    // CREAR
    // =========================================================================

    @Test
    fun trainerCreatesATrimmedChallenge() = runBlocking {
        val result = createUseCase()(
            CreateGroupChallengeUseCase.Params(
                groupId = GROUP_ID,
                title = "  Reto de diciembre  ",
                description = "  Completad 10 entrenamientos  ",
                targetTrainings = 10,
                startDate = START,
                endDate = END
            )
        )

        assertTrue(result.isSuccess)
        val challenge = result.getOrNull()!!
        assertEquals(GROUP_ID, challenge.groupId)
        assertEquals("Reto de diciembre", challenge.title)
        assertEquals("Completad 10 entrenamientos", challenge.description)
        assertEquals(10, challenge.targetTrainings)
        assertEquals(START, challenge.startDate)
        assertEquals(END, challenge.endDate)
        assertEquals(TRAINER_ID, challenge.createdBy)
        assertEquals(1, challengeRepository.getAll().size)
    }

    @Test
    fun blankDescriptionBecomesNull() = runBlocking {
        val challenge = createUseCase()(
            CreateGroupChallengeUseCase.Params(
                groupId = GROUP_ID,
                title = "Reto",
                description = "   ",
                targetTrainings = 5,
                startDate = START,
                endDate = END
            )
        ).getOrNull()!!

        assertNull(challenge.description)
    }

    @Test
    fun sevenDayChallengeIsValid() = runBlocking {
        val result = createUseCase()(
            CreateGroupChallengeUseCase.Params(
                groupId = GROUP_ID,
                title = "Reto semanal",
                targetTrainings = 1,
                startDate = START,
                endDate = END
            )
        )

        assertTrue(result.isSuccess)
    }

    @Test
    fun shorterThanAWeekIsRejected() = runBlocking {
        assertCreateError(targetTrainings = 5, endDate = START.plusDays(5))
    }

    @Test
    fun longerThanAWeekIsRejected() = runBlocking {
        assertCreateError(targetTrainings = 5, endDate = START.plusDays(7))
    }

    @Test
    fun overlappingChallengeIsRejected() = runBlocking {
        challengeRepository.seed(challenge(start = START, end = END))

        val result = createUseCase()(
            defaultParams().copy(
                startDate = START.plusDays(3),
                endDate = START.plusDays(9)
            )
        )

        assertTrue(result.isError)
        val error = result as com.oppositrack.core.util.Result.Error
        assertTrue(error.message!!.contains("reto", ignoreCase = true))
        assertEquals(1, challengeRepository.getAll().size)
    }

    @Test
    fun adjacentWeekIsAllowed() = runBlocking {
        challengeRepository.seed(challenge(start = START, end = END))

        val result = createUseCase()(
            defaultParams().copy(
                startDate = END.plusDays(1),
                endDate = END.plusDays(7)
            )
        )

        assertTrue(result.isSuccess)
        assertEquals(2, challengeRepository.getAll().size)
    }

    @Test
    fun blankTitleIsRejected() = runBlocking {
        assertCreateError(targetTrainings = 5, title = "   ")
    }

    @Test
    fun tooLongTitleIsRejected() = runBlocking {
        assertCreateError(
            targetTrainings = 5,
            title = "x".repeat(GroupChallenge.MAX_TITLE_LENGTH + 1)
        )
    }

    @Test
    fun tooLongDescriptionIsRejected() = runBlocking {
        assertCreateError(
            targetTrainings = 5,
            description = "x".repeat(GroupChallenge.MAX_DESCRIPTION_LENGTH + 1)
        )
    }

    @Test
    fun nonPositiveTargetIsRejected() = runBlocking {
        assertCreateError(targetTrainings = 0)
        assertCreateError(targetTrainings = -2)
    }

    @Test
    fun endDateBeforeStartIsRejected() = runBlocking {
        assertCreateError(targetTrainings = 5, endDate = START.minusDaysOne())
    }

    @Test
    fun blankGroupIdIsRejected() = runBlocking {
        assertCreateError(targetTrainings = 5, groupId = "   ")
    }

    @Test
    fun clientCannotCreateAChallenge() = runBlocking {
        val result = createUseCase(sessionUserId = CLIENT_ID)(
            defaultParams()
        )

        assertTrue(result.isError)
        assertTrue(challengeRepository.getAll().isEmpty())
    }

    @Test
    fun missingSessionIsRejected() = runBlocking {
        val result = createUseCase(sessionUserId = null)(defaultParams())

        assertTrue(result.isError)
        assertTrue(challengeRepository.getAll().isEmpty())
    }

    @Test
    fun trainerOfAnotherGroupCannotCreateAChallenge() = runBlocking {
        val result = createUseCase(sessionUserId = OTHER_TRAINER_ID)(defaultParams())

        assertTrue(result.isError)
        assertTrue(challengeRepository.getAll().isEmpty())
    }

    @Test
    fun missingGroupIsRejected() = runBlocking {
        val result = createUseCase()(defaultParams(groupId = "missing-group"))

        assertTrue(result.isError)
        assertTrue(challengeRepository.getAll().isEmpty())
    }

    @Test
    fun createPropagatesRepositoryErrors() = runBlocking {
        challengeRepository.failCreate = IllegalStateException("fallo simulado")

        assertTrue(createUseCase()(defaultParams()).isError)
        assertTrue(challengeRepository.getAll().isEmpty())
    }

    // =========================================================================
    // BORRAR
    // =========================================================================

    @Test
    fun trainerDeletesAChallenge() = runBlocking {
        challengeRepository.seed(challenge())

        val result = deleteUseCase()(DeleteGroupChallengeUseCase.Params("challenge-1"))

        assertTrue(result.isSuccess)
        assertTrue(challengeRepository.getAll().isEmpty())
    }

    @Test
    fun missingChallengeIsRejected() = runBlocking {
        val result = deleteUseCase()(DeleteGroupChallengeUseCase.Params("missing"))

        assertTrue(result.isError)
    }

    @Test
    fun blankChallengeIdIsRejected() = runBlocking {
        assertTrue(deleteUseCase()(DeleteGroupChallengeUseCase.Params("   ")).isError)
    }

    @Test
    fun clientCannotDeleteAChallenge() = runBlocking {
        challengeRepository.seed(challenge())

        val result = deleteUseCase(sessionUserId = CLIENT_ID)(
            DeleteGroupChallengeUseCase.Params("challenge-1")
        )

        assertTrue(result.isError)
        assertEquals(1, challengeRepository.getAll().size)
    }

    @Test
    fun trainerOfAnotherGroupCannotDeleteAChallenge() = runBlocking {
        challengeRepository.seed(challenge())

        val result = deleteUseCase(sessionUserId = OTHER_TRAINER_ID)(
            DeleteGroupChallengeUseCase.Params("challenge-1")
        )

        assertTrue(result.isError)
        assertEquals(1, challengeRepository.getAll().size)
    }

    @Test
    fun missingSessionCannotDeleteAChallenge() = runBlocking {
        challengeRepository.seed(challenge())

        val result = deleteUseCase(sessionUserId = null)(
            DeleteGroupChallengeUseCase.Params("challenge-1")
        )

        assertTrue(result.isError)
        assertEquals(1, challengeRepository.getAll().size)
    }

    @Test
    fun deletePropagatesRepositoryErrors() = runBlocking {
        challengeRepository.seed(challenge())
        challengeRepository.failDelete = IllegalStateException("fallo simulado")

        assertTrue(
            deleteUseCase()(DeleteGroupChallengeUseCase.Params("challenge-1")).isError
        )
        assertEquals(1, challengeRepository.getAll().size)
    }

    @Test
    fun deletePropagatesReadErrors() = runBlocking {
        challengeRepository.failGetById = IllegalStateException("fallo simulado")

        assertTrue(
            deleteUseCase()(DeleteGroupChallengeUseCase.Params("challenge-1")).isError
        )
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private suspend fun assertCreateError(
        groupId: String = GROUP_ID,
        title: String = "Reto",
        description: String? = null,
        targetTrainings: Int = 5,
        startDate: LocalDate = START,
        endDate: LocalDate = END
    ) {
        val result = createUseCase()(
            CreateGroupChallengeUseCase.Params(
                groupId = groupId,
                title = title,
                description = description,
                targetTrainings = targetTrainings,
                startDate = startDate,
                endDate = endDate
            )
        )

        assertTrue(result.isError)
        assertTrue(challengeRepository.getAll().isEmpty())
    }

    private fun LocalDate.plusDays(days: Int): LocalDate =
        LocalDate.fromEpochDays(toEpochDays() + days)

    private fun defaultParams(groupId: String = GROUP_ID) = CreateGroupChallengeUseCase.Params(
        groupId = groupId,
        title = "Reto",
        targetTrainings = 5,
        startDate = START,
        endDate = END
    )

    private fun challenge(
        id: String = "challenge-1",
        groupId: String = GROUP_ID,
        createdBy: String = TRAINER_ID,
        start: LocalDate = START,
        end: LocalDate = END
    ): GroupChallenge = GroupChallenge(
        id = id,
        groupId = groupId,
        title = "Reto",
        targetTrainings = 5,
        startDate = start,
        endDate = end,
        createdBy = createdBy,
        createdAt = Instant.parse("2026-12-01T09:00:00Z"),
        updatedAt = Instant.parse("2026-12-01T09:00:00Z")
    )

    private fun trainer(id: String): User = User(
        id = id,
        email = id + "@test.com",
        name = "Entrenador",
        role = UserRole.TRAINER,
        subscriptionType = SubscriptionType.TRAINER_PRO,
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T00:00:00Z")
    )

    private fun client(id: String): User = User(
        id = id,
        email = id + "@test.com",
        name = "Cliente",
        role = UserRole.CLIENT,
        subscriptionType = SubscriptionType.FREE,
        trainerId = TRAINER_ID,
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T00:00:00Z")
    )

    private fun LocalDate.minusDaysOne(): LocalDate =
        LocalDate.fromEpochDays(toEpochDays() - 1)

    private companion object {
        const val GROUP_ID = "fake-group-1"
        const val TRAINER_ID = "fake-trainer-1"
        const val OTHER_TRAINER_ID = "other-trainer"
        const val CLIENT_ID = "fake-client-1"

        val START = LocalDate(2026, 12, 1)
        val END = LocalDate(2026, 12, 7)
    }
}
