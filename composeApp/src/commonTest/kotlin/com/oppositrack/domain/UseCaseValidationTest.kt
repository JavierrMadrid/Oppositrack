package com.oppositrack.domain

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.domain.model.*
import com.oppositrack.domain.usecase.group.CreateGroupUseCase
import com.oppositrack.domain.usecase.group.JoinGroupByCodeUseCase
import com.oppositrack.domain.usecase.progress.RecordTestResultUseCase
import com.oppositrack.domain.usecase.training.CompleteTrainingUseCase
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
import com.oppositrack.domain.usecase.training.DeleteTrainingUseCase
import com.oppositrack.domain.usecase.training.GetTrainingDetailUseCase
import kotlinx.coroutines.runBlocking
import kotlin.test.*
import kotlin.time.Clock

/**
 * Tests for Use Case validation logic.
 *
 * Uses Fake Repositories to isolate business rules from infrastructure.
 * Tests focus on input validation, error paths, and correct delegation.
 *
 * ✅ NO DATABASE CONNECTION REQUIRED
 */
class UseCaseValidationTest {

    // =========================================================================
    // CREATE TRAINING USE CASE
    // =========================================================================

    @Test
    fun `CreateTrainingUseCase rejects blank title`() = runBlocking {
        val useCase = CreateTrainingUseCase(FakeTrainingRepository())

        val result = useCase(
            CreateTrainingUseCase.Params(
                clientId = "client-1",
                trainerId = null,
                groupId = null,
                trainingType = TrainingType.FREE,
                title = "   ", // blank
                description = null,
                physicalTestId = null,
                scheduledDate = Clock.System.now(),
                exercises = emptyList()
            )
        )

        assertTrue(result.isError)
        assertNotNull((result as Result.Error).message)
        println("✅ CreateTrainingUseCase: blank title rejected")
    }

    @Test
    fun `CreateTrainingUseCase rejects TEST_SIMULATION without physicalTestId`() = runBlocking {
        val useCase = CreateTrainingUseCase(FakeTrainingRepository())

        val result = useCase(
            CreateTrainingUseCase.Params(
                clientId = "client-1",
                trainerId = null,
                groupId = null,
                trainingType = TrainingType.TEST_SIMULATION,
                title = "Sim Training",
                description = null,
                physicalTestId = null, // missing
                scheduledDate = Clock.System.now(),
                exercises = emptyList()
            )
        )

        assertTrue(result.isError)
        println("✅ CreateTrainingUseCase: TEST_SIMULATION requires physicalTestId")
    }

    @Test
    fun `CreateTrainingUseCase rejects FREE training with physicalTestId`() = runBlocking {
        val useCase = CreateTrainingUseCase(FakeTrainingRepository())

        val result = useCase(
            CreateTrainingUseCase.Params(
                clientId = "client-1",
                trainerId = null,
                groupId = null,
                trainingType = TrainingType.FREE,
                title = "Free Training",
                description = null,
                physicalTestId = "some-physical-test", // not allowed for FREE
                scheduledDate = Clock.System.now(),
                exercises = emptyList()
            )
        )

        assertTrue(result.isError)
        println("✅ CreateTrainingUseCase: FREE training cannot have physicalTestId")
    }

    @Test
    fun `CreateTrainingUseCase creates FREE training successfully`() = runBlocking {
        val useCase = CreateTrainingUseCase(FakeTrainingRepository())

        val result = useCase(
            CreateTrainingUseCase.Params(
                clientId = "new-client",
                trainerId = null,
                groupId = null,
                trainingType = TrainingType.FREE,
                title = "Morning Run",
                description = "5km easy jog",
                physicalTestId = null,
                scheduledDate = Clock.System.now(),
                exercises = emptyList()
            )
        )

        assertTrue(result.isSuccess)
        val training = result.getOrNull()!!
        assertEquals("Morning Run", training.title)
        assertEquals(TrainingType.FREE, training.trainingType)
        assertEquals(TrainingStatus.SCHEDULED, training.status)
        println("✅ CreateTrainingUseCase: FREE training created successfully")
    }

    @Test
    fun `CreateTrainingUseCase creates TEST_SIMULATION with physicalTestId`() = runBlocking {
        val useCase = CreateTrainingUseCase(FakeTrainingRepository())

        val result = useCase(
            CreateTrainingUseCase.Params(
                clientId = "client-1",
                trainerId = null,
                groupId = null,
                trainingType = TrainingType.TEST_SIMULATION,
                title = "1000m Test",
                description = null,
                physicalTestId = "physical-test-1",
                scheduledDate = Clock.System.now(),
                exercises = emptyList()
            )
        )

        assertTrue(result.isSuccess)
        val training = result.getOrNull()!!
        assertEquals(TrainingType.TEST_SIMULATION, training.trainingType)
        assertEquals("physical-test-1", training.physicalTestId)
        println("✅ CreateTrainingUseCase: TEST_SIMULATION created successfully")
    }

    // =========================================================================
    // COMPLETE TRAINING USE CASE
    // =========================================================================

    @Test
    fun `CompleteTrainingUseCase marks training as COMPLETED`() = runBlocking {
        val useCase = CompleteTrainingUseCase(FakeTrainingRepository(), FakeTestResultRepository())

        val result = useCase(CompleteTrainingUseCase.Params(trainingId = "fake-training-1"))

        assertTrue(result.isSuccess)
        val training = result.getOrNull()!!
        assertEquals(TrainingStatus.COMPLETED, training.status)
        assertNotNull(training.completedAt)
        println("✅ CompleteTrainingUseCase: Training marked as completed")
    }

    @Test
    fun `CompleteTrainingUseCase returns error for non-existent training`() = runBlocking {
        val useCase = CompleteTrainingUseCase(FakeTrainingRepository(), FakeTestResultRepository())

        val result = useCase(CompleteTrainingUseCase.Params(trainingId = "non-existent"))

        assertTrue(result.isError)
        println("✅ CompleteTrainingUseCase: Error returned for non-existent training")
    }

    @Test
    fun `CompleteTrainingUseCase records test result for TEST_SIMULATION`() = runBlocking {
        val trainingRepo = FakeTrainingRepository()
        val testResultRepo = FakeTestResultRepository()
        val useCase = CompleteTrainingUseCase(trainingRepo, testResultRepo)

        val timeResult = TestResultInput.TimeResult(minutes = 3, seconds = 50) // 230s

        val result = useCase(
            CompleteTrainingUseCase.Params(
                trainingId = "fake-training-2", // TEST_SIMULATION with physicalTestId
                testResult = timeResult,
                passingCriteria = PassingCriteria(maxValue = 240.0)
            )
        )

        assertTrue(result.isSuccess)
        assertEquals(TrainingStatus.COMPLETED, result.getOrNull()!!.status)
        println("✅ CompleteTrainingUseCase: TEST_SIMULATION records test result")
    }

    // =========================================================================
    // DELETE TRAINING USE CASE
    // =========================================================================

    @Test
    fun `DeleteTrainingUseCase removes training`() = runBlocking {
        val repo = FakeTrainingRepository()
        val deleteUseCase = DeleteTrainingUseCase(repo)
        val getUseCase = GetTrainingDetailUseCase(repo)

        assertTrue(getUseCase(GetTrainingDetailUseCase.Params("fake-training-1")).isSuccess)

        // DeleteTrainingUseCase extends ParamsUseCase<String, Unit>
        val deleteResult = deleteUseCase("fake-training-1")
        assertTrue(deleteResult.isSuccess)

        assertTrue(getUseCase(GetTrainingDetailUseCase.Params("fake-training-1")).isError)
        println("✅ DeleteTrainingUseCase: Training deleted successfully")
    }

    @Test
    fun `DeleteTrainingUseCase rejects blank ID`() = runBlocking {
        val useCase = DeleteTrainingUseCase(FakeTrainingRepository())

        val result = useCase("   ")

        assertTrue(result.isError)
        println("✅ DeleteTrainingUseCase: Blank ID rejected")
    }

    // =========================================================================
    // RECORD TEST RESULT USE CASE
    // =========================================================================

    @Test
    fun `RecordTestResultUseCase rejects negative value`() = runBlocking {
        val useCase = RecordTestResultUseCase(FakeTestResultRepository())

        val result = useCase(
            RecordTestResultUseCase.Params(
                clientId = "client-1",
                physicalTestId = "physical-test-1",
                trainingId = null,
                value = -5.0,
                passed = false,
                notes = null
            )
        )

        assertTrue(result.isError)
        assertNotNull((result as Result.Error).message)
        println("✅ RecordTestResultUseCase: Negative value rejected")
    }

    @Test
    fun `RecordTestResultUseCase accepts zero value`() = runBlocking {
        val useCase = RecordTestResultUseCase(FakeTestResultRepository())

        val result = useCase(
            RecordTestResultUseCase.Params(
                clientId = "client-1",
                physicalTestId = "physical-test-1",
                trainingId = null,
                value = 0.0,
                passed = true,
                notes = null
            )
        )

        assertTrue(result.isSuccess)
        println("✅ RecordTestResultUseCase: Zero value accepted")
    }

    @Test
    fun `RecordTestResultUseCase records result successfully`() = runBlocking {
        val useCase = RecordTestResultUseCase(FakeTestResultRepository())

        val result = useCase(
            RecordTestResultUseCase.Params(
                clientId = "new-client",
                physicalTestId = "fake-physical-test-1",
                trainingId = null,
                value = 235.0,
                passed = true,
                notes = "Good effort"
            )
        )

        assertTrue(result.isSuccess)
        val testResult = result.getOrNull()!!
        assertEquals(235.0, testResult.value)
        assertTrue(testResult.passed)
        assertEquals("new-client", testResult.clientId)
        println("✅ RecordTestResultUseCase: Result recorded successfully")
    }

    // =========================================================================
    // CREATE GROUP USE CASE
    // =========================================================================

    @Test
    fun `CreateGroupUseCase rejects blank name`() = runBlocking {
        val useCase = CreateGroupUseCase(FakeGroupRepository())

        val result = useCase(
            CreateGroupUseCase.Params(
                trainerId = "trainer-1",
                name = "   ",
                maxMembers = 10
            )
        )

        assertTrue(result.isError)
        assertNotNull((result as Result.Error).message)
        println("✅ CreateGroupUseCase: Blank name rejected")
    }

    @Test
    fun `CreateGroupUseCase rejects zero or negative maxMembers`() = runBlocking {
        val useCase = CreateGroupUseCase(FakeGroupRepository())

        assertTrue(
            useCase(CreateGroupUseCase.Params(trainerId = "t1", name = "G1", maxMembers = 0)).isError,
            "Zero maxMembers should fail"
        )
        assertTrue(
            useCase(CreateGroupUseCase.Params(trainerId = "t1", name = "G2", maxMembers = -5)).isError,
            "Negative maxMembers should fail"
        )
        println("✅ CreateGroupUseCase: Zero/negative maxMembers rejected")
    }

    @Test
    fun `CreateGroupUseCase trims name and creates group`() = runBlocking {
        val useCase = CreateGroupUseCase(FakeGroupRepository())

        val result = useCase(
            CreateGroupUseCase.Params(
                trainerId = "trainer-1",
                name = "  Police Training  ",
                description = "For police opposition",
                maxMembers = 20,
                oppositionTypeId = "opposition-1"
            )
        )

        assertTrue(result.isSuccess)
        val group = result.getOrNull()!!
        assertEquals("Police Training", group.name, "Name should be trimmed")
        assertEquals(20, group.maxMembers)
        assertEquals(6, group.invitationCode.length)
        assertTrue(group.isActive)
        println("✅ CreateGroupUseCase: Group created with trimmed name")
    }

    @Test
    fun `CreateGroupUseCase allows null maxMembers`() = runBlocking {
        val result = CreateGroupUseCase(FakeGroupRepository())(
            CreateGroupUseCase.Params(trainerId = "t1", name = "Unlimited", maxMembers = null)
        )

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull()!!.maxMembers)
        println("✅ CreateGroupUseCase: Null maxMembers allowed")
    }

    // =========================================================================
    // JOIN GROUP BY CODE USE CASE
    // =========================================================================

    @Test
    fun `JoinGroupByCodeUseCase joins valid group`() = runBlocking {
        val result = JoinGroupByCodeUseCase(FakeGroupRepository())(
            JoinGroupByCodeUseCase.Params(clientId = "new-client-xyz", invitationCode = "TEST01")
        )

        assertTrue(result.isSuccess)
        val membership = result.getOrNull()!!
        assertEquals("fake-group-1", membership.groupId)
        assertEquals(MembershipStatus.ACTIVE, membership.status)
        println("✅ JoinGroupByCodeUseCase: Group joined successfully")
    }

    @Test
    fun `JoinGroupByCodeUseCase rejects code shorter than 6 characters`() = runBlocking {
        val result = JoinGroupByCodeUseCase(FakeGroupRepository())(
            JoinGroupByCodeUseCase.Params(clientId = "client-1", invitationCode = "AB")
        )

        assertTrue(result.isError)
        println("✅ JoinGroupByCodeUseCase: Short code rejected")
    }

    @Test
    fun `JoinGroupByCodeUseCase rejects blank code`() = runBlocking {
        val result = JoinGroupByCodeUseCase(FakeGroupRepository())(
            JoinGroupByCodeUseCase.Params(clientId = "client-1", invitationCode = "      ")
        )

        assertTrue(result.isError)
        println("✅ JoinGroupByCodeUseCase: Blank code rejected")
    }

    @Test
    fun `JoinGroupByCodeUseCase returns error for non-existing code`() = runBlocking {
        val result = JoinGroupByCodeUseCase(FakeGroupRepository())(
            JoinGroupByCodeUseCase.Params(clientId = "client-1", invitationCode = "BADCOD")
        )

        assertTrue(result.isError)
        println("✅ JoinGroupByCodeUseCase: Non-existing code returns error")
    }

    @Test
    fun `JoinGroupByCodeUseCase prevents duplicate membership`() = runBlocking {
        // fake-client-1 is already a member of TEST01
        val result = JoinGroupByCodeUseCase(FakeGroupRepository())(
            JoinGroupByCodeUseCase.Params(clientId = "fake-client-1", invitationCode = "TEST01")
        )

        assertTrue(result.isError)
        println("✅ JoinGroupByCodeUseCase: Duplicate membership prevented")
    }

    @Test
    fun `JoinGroupByCodeUseCase respects group capacity`() = runBlocking {
        // FULL01 is at max capacity (1/1 members)
        val result = JoinGroupByCodeUseCase(FakeGroupRepository())(
            JoinGroupByCodeUseCase.Params(clientId = "overflow-client", invitationCode = "FULL01")
        )

        assertTrue(result.isError)
        println("✅ JoinGroupByCodeUseCase: Full group capacity respected")
    }

    // =========================================================================
    // TEST RESULT INPUT MODEL
    // =========================================================================

    @Test
    fun `TestResultInput TimeResult rawValue is total seconds`() {
        val result = TestResultInput.TimeResult(hours = 0, minutes = 4, seconds = 5)
        assertEquals(245.0, result.rawValue, "4min 5s = 245 seconds")
    }

    @Test
    fun `TestResultInput TimeResult fromSeconds parses correctly`() {
        val result = TestResultInput.TimeResult.fromSeconds(245.0)
        assertEquals(0, result.hours)
        assertEquals(4, result.minutes)
        assertEquals(5, result.seconds)
    }

    @Test
    fun `TestResultInput passes TIME criteria - lower is better`() {
        val criteria = PassingCriteria(maxValue = 240.0)
        assertTrue(TestResultInput.TimeResult(minutes = 3, seconds = 50).passes(criteria))
        assertFalse(TestResultInput.TimeResult(minutes = 4, seconds = 10).passes(criteria))
    }

    @Test
    fun `TestResultInput passes REPETITIONS criteria - higher is better`() {
        val criteria = PassingCriteria(minValue = 10.0)
        assertTrue(TestResultInput.RepetitionResult(count = 12).passes(criteria))
        assertFalse(TestResultInput.RepetitionResult(count = 8).passes(criteria))
    }

    @Test
    fun `TestResultInput formatResult produces readable strings`() {
        assertTrue(TestResultInput.TimeResult(minutes = 3, seconds = 45).formatResult().isNotBlank())
        assertTrue(TestResultInput.RepetitionResult(count = 15).formatResult().contains("15"))
        assertTrue(TestResultInput.DistanceResult(meters = 4.75).formatResult().isNotBlank())
        assertTrue(TestResultInput.PointsResult(points = 9.5).formatResult().isNotBlank())
        assertTrue(TestResultInput.CentimetersResult(centimeters = 180.0).formatResult().isNotBlank())
    }

    @Test
    fun `TestUnit createEmptyInput returns correct type for each unit`() {
        assertTrue(TestUnit.TIME.createEmptyInput() is TestResultInput.TimeResult)
        assertTrue(TestUnit.REPETITIONS.createEmptyInput() is TestResultInput.RepetitionResult)
        assertTrue(TestUnit.DISTANCE.createEmptyInput() is TestResultInput.DistanceResult)
        assertTrue(TestUnit.POINTS.createEmptyInput() is TestResultInput.PointsResult)
        assertTrue(TestUnit.CENTIMETERS.createEmptyInput() is TestResultInput.CentimetersResult)
        println("✅ TestUnit.createEmptyInput: All unit types create correct input")
    }
}
