package com.oppositrack.domain

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeCallScoringRepository
import com.oppositrack.data.repository.fake.FakeOppositionCallRepository
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.OppositionCall
import com.oppositrack.domain.model.ScoreGender
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.call.GetApplicableCallScoreUseCase
import com.oppositrack.domain.usecase.call.GetCallScoringUseCase
import com.oppositrack.domain.usecase.call.SaveCallScoringUseCase
import com.oppositrack.domain.util.resolveScoreFor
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
 * Tests de dominio del baremo de convocatoria (P-13) con fakes in-memory:
 * sin red ni Supabase. La autorización real de RLS no es testeable aquí; se
 * validan la sesión, la autoría de la convocatoria y las reglas de resolución.
 */
class CallScoringUseCaseTest {

    private lateinit var callRepository: FakeOppositionCallRepository
    private lateinit var scoringRepository: FakeCallScoringRepository
    private lateinit var oppositionRepository: FakeOppositionRepository
    private lateinit var userRepository: FakeUserRepository

    @BeforeTest
    fun setup() {
        callRepository = FakeOppositionCallRepository()
        scoringRepository = FakeCallScoringRepository()
        oppositionRepository = FakeOppositionRepository()
        userRepository = FakeUserRepository()
    }

    @AfterTest
    fun teardown() {
        callRepository.clear()
        scoringRepository.clear()
        oppositionRepository.clear()
        userRepository.clear()
    }

    // =========================================================================
    // GUARDAR / REEMPLAZAR
    // =========================================================================

    @Test
    fun saveStoresTheScoresForTheCall() = runBlocking {
        val call = seedCall()
        val testId = physicalTestId()

        val result = saveUseCase()(
            SaveCallScoringUseCase.Params(
                callId = call.id,
                scores = listOf(
                    score(
                        physicalTestId = testId,
                        gender = ScoreGender.MALE,
                        ageMin = 18,
                        ageMax = 25,
                        cutValue = 220.0,
                        coefficient = 2.0,
                        maxPoints = 20.0,
                        source = "  BOE  ",
                        sourceDate = LocalDate(2026, 11, 30)
                    )
                )
            )
        )

        assertTrue(result.isSuccess)
        val saved = result.getOrNull()!!
        assertEquals(1, saved.size)
        assertEquals(call.id, saved.first().callId)
        assertEquals(testId, saved.first().physicalTestId)
        assertEquals(ScoreGender.MALE, saved.first().gender)
        assertEquals(18, saved.first().ageMin)
        assertEquals(25, saved.first().ageMax)
        assertEquals(220.0, saved.first().cutValue)
        assertEquals(2.0, saved.first().coefficient)
        assertEquals(20.0, saved.first().maxPoints)
        assertEquals("BOE", saved.first().source)
        assertEquals(LocalDate(2026, 11, 30), saved.first().sourceDate)
        assertEquals(1, scoringRepository.getAllFor(call.id).size)
    }

    @Test
    fun saveReplacesThePreviousConfiguration() = runBlocking {
        val call = seedCall()
        val testId = physicalTestId()

        saveUseCase()(
            SaveCallScoringUseCase.Params(
                callId = call.id,
                scores = listOf(score(physicalTestId = testId, cutValue = 10.0))
            )
        )

        val result = saveUseCase()(
            SaveCallScoringUseCase.Params(
                callId = call.id,
                scores = listOf(
                    score(physicalTestId = testId, gender = ScoreGender.MALE, cutValue = 11.0),
                    score(physicalTestId = testId, gender = ScoreGender.FEMALE, cutValue = 12.0)
                )
            )
        )

        assertTrue(result.isSuccess)
        assertEquals(2, scoringRepository.getAllFor(call.id).size)
        assertTrue(
            scoringRepository.getAllFor(call.id).none { it.cutValue == 10.0 }
        )
    }

    @Test
    fun saveAcceptsAnEmptyConfigurationAndClearsTheCall() = runBlocking {
        val call = seedCall()
        scoringRepository.seed(score(callId = call.id, physicalTestId = physicalTestId()))

        val result = saveUseCase()(
            SaveCallScoringUseCase.Params(callId = call.id, scores = emptyList())
        )

        assertTrue(result.isSuccess)
        assertTrue(result.getOrNull()!!.isEmpty())
        assertTrue(scoringRepository.getAllFor(call.id).isEmpty())
    }

    @Test
    fun saveRejectsAClientSession() = runBlocking {
        val call = seedCall()

        val result = saveUseCase(sessionUserId = CLIENT_ID)(
            SaveCallScoringUseCase.Params(call.id, listOf(score(physicalTestId = physicalTestId())))
        )

        assertTrue(result.isError)
        assertTrue(scoringRepository.getAllFor(call.id).isEmpty())
    }

    @Test
    fun saveRejectsAMissingSession() = runBlocking {
        val call = seedCall()

        val result = saveUseCase(sessionUserId = null)(
            SaveCallScoringUseCase.Params(call.id, listOf(score(physicalTestId = physicalTestId())))
        )

        assertTrue(result.isError)
        assertTrue(scoringRepository.getAllFor(call.id).isEmpty())
    }

    @Test
    fun saveRejectsATrainerWhoDidNotCreateTheCall() = runBlocking {
        val call = seedCall()
        userRepository.addUser(user(OTHER_TRAINER_ID, UserRole.TRAINER))

        val result = saveUseCase(sessionUserId = OTHER_TRAINER_ID)(
            SaveCallScoringUseCase.Params(call.id, listOf(score(physicalTestId = physicalTestId())))
        )

        assertTrue(result.isError)
        assertTrue(scoringRepository.getAllFor(call.id).isEmpty())
    }

    @Test
    fun saveRejectsAnUnknownCall() = runBlocking {
        val result = saveUseCase()(
            SaveCallScoringUseCase.Params("missing-call", listOf(score(physicalTestId = physicalTestId())))
        )

        assertTrue(result.isError)
    }

    @Test
    fun saveRejectsBlankCallId() = runBlocking {
        val result = saveUseCase()(
            SaveCallScoringUseCase.Params("   ", listOf(score(physicalTestId = physicalTestId())))
        )

        assertTrue(result.isError)
    }

    @Test
    fun saveRejectsAPhysicalTestFromAnotherOpposition() = runBlocking {
        val call = seedCall()

        val result = saveUseCase()(
            SaveCallScoringUseCase.Params(
                call.id,
                listOf(score(physicalTestId = "test-de-otra-oposicion"))
            )
        )

        assertTrue(result.isError)
        assertTrue(scoringRepository.getAllFor(call.id).isEmpty())
    }

    @Test
    fun saveRejectsABlankPhysicalTestId() = runBlocking {
        val call = seedCall()

        val result = saveUseCase()(
            SaveCallScoringUseCase.Params(call.id, listOf(score(physicalTestId = "  ")))
        )

        assertTrue(result.isError)
    }

    @Test
    fun saveRejectsADuplicatedScore() = runBlocking {
        val call = seedCall()
        val testId = physicalTestId()

        val result = saveUseCase()(
            SaveCallScoringUseCase.Params(
                call.id,
                listOf(
                    score(physicalTestId = testId, gender = ScoreGender.MALE, ageMin = 18, ageMax = 30),
                    score(physicalTestId = testId, gender = ScoreGender.MALE, ageMin = 18, ageMax = 30)
                )
            )
        )

        assertTrue(result.isError)
        assertTrue(scoringRepository.getAllFor(call.id).isEmpty())
    }

    @Test
    fun saveRejectsAnInvertedAgeRange() = runBlocking {
        val call = seedCall()

        val result = saveUseCase()(
            SaveCallScoringUseCase.Params(
                call.id,
                listOf(score(physicalTestId = physicalTestId(), ageMin = 30, ageMax = 18))
            )
        )

        assertTrue(result.isError)
    }

    @Test
    fun saveRejectsANegativeCut() = runBlocking {
        val call = seedCall()

        val result = saveUseCase()(
            SaveCallScoringUseCase.Params(
                call.id,
                listOf(score(physicalTestId = physicalTestId(), cutValue = -1.0))
            )
        )

        assertTrue(result.isError)
    }

    @Test
    fun saveRejectsANegativeCoefficient() = runBlocking {
        val call = seedCall()

        val result = saveUseCase()(
            SaveCallScoringUseCase.Params(
                call.id,
                listOf(score(physicalTestId = physicalTestId(), coefficient = -0.5))
            )
        )

        assertTrue(result.isError)
    }

    @Test
    fun saveRejectsNonPositiveMaxPoints() = runBlocking {
        val call = seedCall()

        val result = saveUseCase()(
            SaveCallScoringUseCase.Params(
                call.id,
                listOf(score(physicalTestId = physicalTestId(), maxPoints = 0.0))
            )
        )

        assertTrue(result.isError)
    }

    @Test
    fun saveRejectsMoreThanTwoHundredRows() = runBlocking {
        val call = seedCall()

        val result = saveUseCase()(
            SaveCallScoringUseCase.Params(
                call.id,
                List(SaveCallScoringUseCase.MAX_ROWS + 1) {
                    score(physicalTestId = physicalTestId())
                }
            )
        )

        assertTrue(result.isError)
        assertTrue(scoringRepository.getAllFor(call.id).isEmpty())
    }

    @Test
    fun savePropagatesRepositoryErrors() = runBlocking {
        val call = seedCall()
        scoringRepository.failReplace = IllegalStateException("fallo simulado")

        val result = saveUseCase()(
            SaveCallScoringUseCase.Params(call.id, listOf(score(physicalTestId = physicalTestId())))
        )

        assertTrue(result.isError)
    }

    // =========================================================================
    // LEER
    // =========================================================================

    @Test
    fun getReturnsTheConfiguredScores() = runBlocking {
        val call = seedCall()
        scoringRepository.seed(
            score(callId = call.id, physicalTestId = physicalTestId(), cutValue = 15.0)
        )

        val result = getUseCase()(GetCallScoringUseCase.Params(call.id))

        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull()!!.size)
        assertEquals(15.0, result.getOrNull()!!.first().cutValue)
    }

    @Test
    fun getAllowsAClientSession() = runBlocking {
        val call = seedCall()
        scoringRepository.seed(score(callId = call.id, physicalTestId = physicalTestId()))

        val result = getUseCase(sessionUserId = CLIENT_ID)(
            GetCallScoringUseCase.Params(call.id)
        )

        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull()!!.size)
    }

    @Test
    fun getRejectsAMissingSession() = runBlocking {
        val call = seedCall()

        assertTrue(
            getUseCase(sessionUserId = null)(GetCallScoringUseCase.Params(call.id)).isError
        )
    }

    @Test
    fun getRejectsABlankCallId() = runBlocking {
        assertTrue(
            getUseCase()(GetCallScoringUseCase.Params("   ")).isError
        )
    }

    @Test
    fun getForCallsGroupsByIdAndIncludesEmptyCalls() = runBlocking {
        val callA = seedCall()
        val callB = seedCall()
        scoringRepository.seed(score(callId = callA.id, physicalTestId = physicalTestId()))

        val result = scoringRepository.getForCalls(listOf(callA.id, callB.id))

        assertTrue(result.isSuccess)
        val map = result.getOrNull()!!
        assertEquals(2, map.size)
        assertEquals(1, map.getValue(callA.id).size)
        assertTrue(map.getValue(callB.id).isEmpty())
    }

    // =========================================================================
    // RESOLUCIÓN DE BANDA Y GÉNERO
    // =========================================================================

    @Test
    fun exactGenderWinsOverAllEvenWithASpecificBand() {
        val testId = physicalTestId()
        val scores = listOf(
            score(physicalTestId = testId, gender = ScoreGender.MALE, cutValue = 10.0),
            score(
                physicalTestId = testId,
                gender = ScoreGender.ALL,
                ageMin = 25,
                ageMax = 30,
                cutValue = 20.0
            )
        )

        val resolved = resolveScoreFor(scores, testId, ScoreGender.MALE, 27)

        assertEquals(10.0, resolved?.cutValue)
        assertEquals(ScoreGender.MALE, resolved?.gender)
    }

    @Test
    fun allGenderIsUsedWhenThereIsNoExactGender() {
        val testId = physicalTestId()
        val scores = listOf(
            score(physicalTestId = testId, gender = ScoreGender.MALE, cutValue = 10.0),
            score(physicalTestId = testId, gender = ScoreGender.ALL, cutValue = 20.0)
        )

        val resolved = resolveScoreFor(scores, testId, ScoreGender.FEMALE, 27)

        assertEquals(20.0, resolved?.cutValue)
        assertEquals(ScoreGender.ALL, resolved?.gender)
    }

    @Test
    fun theMostSpecificAgeBandWins() {
        val testId = physicalTestId()
        val scores = listOf(
            score(
                physicalTestId = testId,
                gender = ScoreGender.MALE,
                ageMin = 18,
                ageMax = 40,
                cutValue = 18.0
            ),
            score(
                physicalTestId = testId,
                gender = ScoreGender.MALE,
                ageMin = 28,
                ageMax = 30,
                cutValue = 28.0
            ),
            score(physicalTestId = testId, gender = ScoreGender.MALE, cutValue = 99.0)
        )

        val resolved = resolveScoreFor(scores, testId, ScoreGender.MALE, 29)

        assertEquals(28.0, resolved?.cutValue)
        assertEquals(28, resolved?.ageMin)
        assertEquals(30, resolved?.ageMax)
    }

    @Test
    fun openEndedBandMatchesAndIsMoreSpecificThanNoBand() {
        val testId = physicalTestId()
        val scores = listOf(
            score(
                physicalTestId = testId,
                gender = ScoreGender.MALE,
                ageMin = 35,
                cutValue = 35.0
            ),
            score(physicalTestId = testId, gender = ScoreGender.MALE, cutValue = 99.0)
        )

        val resolved = resolveScoreFor(scores, testId, ScoreGender.MALE, 50)

        assertEquals(35.0, resolved?.cutValue)
    }

    @Test
    fun fallsBackToTheAllAgesRowWhenNoBandContainsTheAge() {
        val testId = physicalTestId()
        val scores = listOf(
            score(
                physicalTestId = testId,
                gender = ScoreGender.MALE,
                ageMin = 18,
                ageMax = 30,
                cutValue = 18.0
            ),
            score(physicalTestId = testId, gender = ScoreGender.MALE, cutValue = 99.0)
        )

        val resolved = resolveScoreFor(scores, testId, ScoreGender.MALE, 50)

        assertEquals(99.0, resolved?.cutValue)
    }

    @Test
    fun returnsNullWhenNoRowMatchesTheTestGenderOrAge() {
        val testId = physicalTestId()
        val scores = listOf(
            score(
                physicalTestId = testId,
                gender = ScoreGender.MALE,
                ageMin = 18,
                ageMax = 30,
                cutValue = 18.0
            )
        )

        assertNull(resolveScoreFor(scores, testId, ScoreGender.MALE, 50))
        assertNull(resolveScoreFor(scores, "otra-prueba", ScoreGender.MALE, 20))
        assertNull(resolveScoreFor(scores, testId, ScoreGender.FEMALE, 20))
        assertNull(resolveScoreFor(emptyList(), testId, ScoreGender.MALE, 20))
    }

    @Test
    fun unknownAgeOnlyUsesRowsWithoutAgeRestriction() {
        val testId = physicalTestId()
        val scores = listOf(
            score(
                physicalTestId = testId,
                gender = ScoreGender.MALE,
                ageMin = 18,
                ageMax = 30,
                cutValue = 18.0
            ),
            score(physicalTestId = testId, gender = ScoreGender.MALE, cutValue = 99.0)
        )

        assertEquals(99.0, resolveScoreFor(scores, testId, ScoreGender.MALE, null)?.cutValue)
        assertNull(
            resolveScoreFor(
                listOf(
                    score(
                        physicalTestId = testId,
                        gender = ScoreGender.MALE,
                        ageMin = 18,
                        ageMax = 30,
                        cutValue = 18.0
                    )
                ),
                testId,
                ScoreGender.MALE,
                null
            )
        )
    }

    @Test
    fun getApplicableUsesTheResolver() = runBlocking {
        val call = seedCall()
        val testId = physicalTestId()
        scoringRepository.seed(
            score(
                callId = call.id,
                physicalTestId = testId,
                gender = ScoreGender.ALL,
                cutValue = 50.0
            )
        )
        scoringRepository.seed(
            score(
                callId = call.id,
                physicalTestId = testId,
                gender = ScoreGender.MALE,
                ageMin = 18,
                ageMax = 30,
                cutValue = 40.0
            )
        )

        val result = GetApplicableCallScoreUseCase(scoringRepository)(
            GetApplicableCallScoreUseCase.Params(
                callId = call.id,
                physicalTestId = testId,
                gender = ScoreGender.MALE,
                age = 25
            )
        )

        assertTrue(result.isSuccess)
        assertEquals(40.0, result.getOrNull()!!.cutValue)
    }

    @Test
    fun getApplicableReturnsNullWithoutAMatch() = runBlocking {
        val call = seedCall()

        val result = GetApplicableCallScoreUseCase(scoringRepository)(
            GetApplicableCallScoreUseCase.Params(
                callId = call.id,
                physicalTestId = physicalTestId(),
                gender = ScoreGender.FEMALE,
                age = 25
            )
        )

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull())
    }

    @Test
    fun getApplicableRejectsBlankParameters() = runBlocking {
        val useCase = GetApplicableCallScoreUseCase(scoringRepository)

        assertTrue(
            useCase(
                GetApplicableCallScoreUseCase.Params(" ", physicalTestId(), ScoreGender.MALE)
            ).isError
        )
        assertTrue(
            useCase(
                GetApplicableCallScoreUseCase.Params("call", " ", ScoreGender.MALE)
            ).isError
        )
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun currentUser(userId: String?): GetCurrentUserUseCase =
        GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(userId),
            userRepository = userRepository
        )

    private fun saveUseCase(sessionUserId: String? = TRAINER_ID): SaveCallScoringUseCase =
        SaveCallScoringUseCase(
            getCurrentUserUseCase = currentUser(sessionUserId),
            oppositionCallRepository = callRepository,
            oppositionRepository = oppositionRepository,
            callScoringRepository = scoringRepository
        )

    private fun getUseCase(sessionUserId: String? = TRAINER_ID): GetCallScoringUseCase =
        GetCallScoringUseCase(
            getCurrentUserUseCase = currentUser(sessionUserId),
            callScoringRepository = scoringRepository
        )

    private suspend fun seedCall(
        createdBy: String = TRAINER_ID,
        oppositionId: String = OPPOSITION_ID
    ): OppositionCall {
        val result = callRepository.createCall(
            oppositionId = oppositionId,
            title = "Convocatoria de prueba",
            callDate = LocalDate(2027, 6, 1),
            registrationStart = null,
            registrationEnd = null,
            sourceUrl = null,
            notes = null,
            createdBy = createdBy
        )
        return result.getOrNull()!!
    }

    private fun physicalTestId(): String =
        oppositionRepository.getAllPhysicalTests().first().id

    private fun score(
        physicalTestId: String,
        callId: String = "",
        gender: ScoreGender = ScoreGender.ALL,
        ageMin: Int? = null,
        ageMax: Int? = null,
        cutValue: Double = 10.0,
        coefficient: Double = 1.0,
        maxPoints: Double? = null,
        source: String? = null,
        sourceDate: LocalDate? = null
    ): CallScore = CallScore(
        id = "",
        callId = callId,
        physicalTestId = physicalTestId,
        gender = gender,
        ageMin = ageMin,
        ageMax = ageMax,
        cutValue = cutValue,
        coefficient = coefficient,
        maxPoints = maxPoints,
        source = source,
        sourceDate = sourceDate,
        createdAt = NOW,
        updatedAt = NOW
    )

    private fun user(id: String, role: UserRole): User = User(
        id = id,
        email = id + "@test.com",
        name = id,
        role = role,
        subscriptionType = if (role == UserRole.TRAINER) {
            SubscriptionType.TRAINER_PRO
        } else {
            SubscriptionType.FREE
        },
        createdAt = NOW,
        updatedAt = NOW
    )

    private companion object {
        const val OPPOSITION_ID = "fake-opposition-1"
        const val TRAINER_ID = "fake-trainer-1"
        const val OTHER_TRAINER_ID = "otro-entrenador"
        const val CLIENT_ID = "fake-client-1"
        val NOW: Instant = Instant.parse("2026-12-04T10:00:00Z")
    }
}
