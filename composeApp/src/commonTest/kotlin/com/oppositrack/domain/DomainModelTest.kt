package com.oppositrack.domain

import com.oppositrack.domain.model.*
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/**
 * Tests for domain model computed properties.
 * Validates business logic embedded in data classes.
 *
 * ✅ Pure unit tests — no coroutines, no repositories, no I/O.
 */
class DomainModelTest {

    // =========================================================================
    // USER MODEL
    // =========================================================================

    @Test
    fun `User isTrainer returns true for TRAINER role`() {
        val user = buildUser(role = UserRole.TRAINER)
        assertTrue(user.isTrainer)
        assertFalse(user.isClient)
    }

    @Test
    fun `User isClient returns true for CLIENT role`() {
        val user = buildUser(role = UserRole.CLIENT)
        assertTrue(user.isClient)
        assertFalse(user.isTrainer)
    }

    @Test
    fun `User hasActiveSubscription is false when expiresAt is null`() {
        val user = buildUser(subscriptionExpiresAt = null)
        assertFalse(user.hasActiveSubscription)
    }

    @Test
    fun `User hasActiveSubscription is true when expiresAt is in the future`() {
        val user = buildUser(subscriptionExpiresAt = Clock.System.now() + 30.days)
        assertTrue(user.hasActiveSubscription)
    }

    @Test
    fun `User hasActiveSubscription is false when expiresAt is in the past`() {
        val user = buildUser(subscriptionExpiresAt = Clock.System.now() - 1.hours)
        assertFalse(user.hasActiveSubscription)
    }

    @Test
    fun `User canManageGroups requires TRAINER role and non-FREE subscription`() {
        val freeTrainer = buildUser(role = UserRole.TRAINER, subscriptionType = SubscriptionType.FREE)
        assertFalse(freeTrainer.canManageGroups)

        val proTrainer = buildUser(role = UserRole.TRAINER, subscriptionType = SubscriptionType.TRAINER_PRO)
        assertTrue(proTrainer.canManageGroups)

        val client = buildUser(role = UserRole.CLIENT, subscriptionType = SubscriptionType.TRAINER_PRO)
        assertFalse(client.canManageGroups, "Clients cannot manage groups even with PRO subscription")
    }

    @Test
    fun `User hasOppositionConfigured reflects oppositionId`() {
        val withOpposition = buildUser(oppositionId = "some-opposition-id")
        assertTrue(withOpposition.hasOppositionConfigured)

        val withoutOpposition = buildUser(oppositionId = null)
        assertFalse(withoutOpposition.hasOppositionConfigured)
    }

    @Test
    fun `User hasTrainerAssigned reflects trainerId`() {
        val withTrainer = buildUser(trainerId = "trainer-id")
        assertTrue(withTrainer.hasTrainerAssigned)

        val withoutTrainer = buildUser(trainerId = null)
        assertFalse(withoutTrainer.hasTrainerAssigned)
    }

    // =========================================================================
    // TRAINING MODEL
    // =========================================================================

    @Test
    fun `Training isCompleted returns true only for COMPLETED status`() {
        val scheduled = buildTraining(status = TrainingStatus.SCHEDULED)
        val completed = buildTraining(status = TrainingStatus.COMPLETED)
        val missed = buildTraining(status = TrainingStatus.MISSED)

        assertFalse(scheduled.isCompleted)
        assertTrue(completed.isCompleted)
        assertFalse(missed.isCompleted)
    }

    @Test
    fun `Training isMissed returns true only for MISSED status`() {
        val missed = buildTraining(status = TrainingStatus.MISSED)
        val scheduled = buildTraining(status = TrainingStatus.SCHEDULED)

        assertTrue(missed.isMissed)
        assertFalse(scheduled.isMissed)
    }

    @Test
    fun `Training canBeEdited returns true for SCHEDULED and IN_PROGRESS`() {
        val scheduled = buildTraining(status = TrainingStatus.SCHEDULED)
        val inProgress = buildTraining(status = TrainingStatus.IN_PROGRESS)
        val completed = buildTraining(status = TrainingStatus.COMPLETED)
        val missed = buildTraining(status = TrainingStatus.MISSED)
        val cancelled = buildTraining(status = TrainingStatus.CANCELLED)

        assertTrue(scheduled.canBeEdited)
        assertTrue(inProgress.canBeEdited)
        assertFalse(completed.canBeEdited)
        assertFalse(missed.canBeEdited)
        assertFalse(cancelled.canBeEdited)
    }

    @Test
    fun `Training type helpers return correct values`() {
        val free = buildTraining(type = TrainingType.FREE)
        val testSim = buildTraining(type = TrainingType.TEST_SIMULATION)
        val trainerAssigned = buildTraining(type = TrainingType.TRAINER_ASSIGNED)
        val note = buildTraining(type = TrainingType.NOTE)

        assertTrue(free.isFreeTraining)
        assertFalse(free.isTestSimulation)
        assertFalse(free.isNote)

        assertTrue(testSim.isTestSimulation)
        assertFalse(testSim.isFreeTraining)

        assertTrue(trainerAssigned.isTrainerAssigned)
        assertFalse(trainerAssigned.isFreeTraining)

        assertTrue(note.isNote)
        assertFalse(note.isFreeTraining)
    }

    // =========================================================================
    // CLIENT PROGRESS MODEL
    // =========================================================================

    @Test
    fun `ClientProgress latestResult returns most recent result`() {
        val now = Clock.System.now()
        val old = buildTestResult(id = "old", date = now - 30.days, value = 250.0)
        val recent = buildTestResult(id = "recent", date = now - 5.days, value = 220.0)

        val progress = buildClientProgress(listOf(old, recent))
        assertEquals("recent", progress.latestResult?.id)
    }

    @Test
    fun `ClientProgress bestResult returns lowest value`() {
        val now = Clock.System.now()
        val worst = buildTestResult(id = "worst", date = now - 30.days, value = 260.0)
        val best = buildTestResult(id = "best", date = now - 5.days, value = 210.0)
        val middle = buildTestResult(id = "middle", date = now - 15.days, value = 235.0)

        val progress = buildClientProgress(listOf(worst, best, middle))
        assertEquals("best", progress.bestResult?.id, "Best result should have lowest value")
    }

    @Test
    fun `ClientProgress improvementPercentage is null with fewer than 2 results`() {
        val progress = buildClientProgress(
            listOf(buildTestResult(id = "only", date = Clock.System.now(), value = 240.0))
        )
        assertNull(progress.improvementPercentage)
    }

    @Test
    fun `ClientProgress improvementPercentage calculates correctly when improving`() {
        val now = Clock.System.now()
        val first = buildTestResult(id = "first", date = now - 30.days, value = 260.0)
        val latest = buildTestResult(id = "latest", date = now - 1.days, value = 234.0)

        val progress = buildClientProgress(listOf(first, latest))
        val improvement = progress.improvementPercentage

        assertNotNull(improvement)
        // improvement = (260 - 234) / 260 * 100 = 10.0%
        assertTrue(improvement > 0, "Improvement should be positive when values decreased")
    }

    // =========================================================================
    // PROGRESS STATISTICS
    // =========================================================================

    @Test
    fun `ProgressStatistics passRate is 0 when no tests`() {
        val stats = ProgressStatistics(
            totalTests = 0,
            passedTests = 0,
            failedTests = 0,
            averageValue = 0.0,
            bestValue = 0.0,
            worstValue = 0.0,
            trend = ProgressTrend.INSUFFICIENT_DATA,
            lastUpdated = Clock.System.now()
        )
        assertEquals(0.0, stats.passRate)
    }

    @Test
    fun `ProgressStatistics passRate calculates correctly`() {
        val stats = ProgressStatistics(
            totalTests = 4,
            passedTests = 3,
            failedTests = 1,
            averageValue = 230.0,
            bestValue = 215.0,
            worstValue = 250.0,
            trend = ProgressTrend.IMPROVING,
            lastUpdated = Clock.System.now()
        )
        assertEquals(75.0, stats.passRate, "3/4 = 75%")
    }

    // =========================================================================
    // PHYSICAL TEST — getPassingCriteria
    // =========================================================================

    @Test
    fun `getPassingCriteria returns gender-specific default when no age criteria`() {
        val test = PhysicalTest(
            id = "test-1",
            oppositionTypeId = "op-1",
            name = "1000m",
            measurementUnit = TestUnit.TIME,
            passingCriteriaMale = PassingCriteria(maxValue = 240.0),
            passingCriteriaFemale = PassingCriteria(maxValue = 270.0)
        )

        val maleCriteria = test.getPassingCriteria(Gender.MALE, age = null)
        assertEquals(240.0, maleCriteria?.maxValue)

        val femaleCriteria = test.getPassingCriteria(Gender.FEMALE, age = null)
        assertEquals(270.0, femaleCriteria?.maxValue)
    }

    @Test
    fun `getPassingCriteria returns age-specific criteria when age matches`() {
        val test = PhysicalTest(
            id = "test-1",
            oppositionTypeId = "op-1",
            name = "1000m",
            measurementUnit = TestUnit.TIME,
            passingCriteriaMale = PassingCriteria(maxValue = 240.0),
            ageCriteriaMale = listOf(
                AgeSpecificCriteria(fromAge = 30, toAge = 39, criteria = PassingCriteria(maxValue = 250.0)),
                AgeSpecificCriteria(fromAge = 40, toAge = null, criteria = PassingCriteria(maxValue = 260.0))
            )
        )

        // Under-30 uses default
        val under30 = test.getPassingCriteria(Gender.MALE, age = 28)
        assertEquals(240.0, under30?.maxValue, "Should use default criteria for age 28")

        // 30-39 uses age-specific
        val thirties = test.getPassingCriteria(Gender.MALE, age = 35)
        assertEquals(250.0, thirties?.maxValue, "Should use 30-39 age criteria")

        // 40+ uses age-specific (open-ended)
        val fortyPlus = test.getPassingCriteria(Gender.MALE, age = 45)
        assertEquals(260.0, fortyPlus?.maxValue, "Should use 40+ age criteria")
    }

    @Test
    fun `getPassingCriteria returns null when no criteria defined for gender`() {
        val test = PhysicalTest(
            id = "test-1",
            oppositionTypeId = "op-1",
            name = "1000m",
            measurementUnit = TestUnit.TIME,
            passingCriteriaMale = PassingCriteria(maxValue = 240.0)
            // No female criteria
        )

        val femaleCriteria = test.getPassingCriteria(Gender.FEMALE, age = 25)
        assertNull(femaleCriteria, "Female criteria should be null when not defined")
    }

    // =========================================================================
    // TRAINER GROUP MODEL
    // =========================================================================

    @Test
    fun `TrainerGroup canAcceptMoreMembers returns true when below max`() {
        val group = TrainerGroup(
            id = "g1",
            trainerId = "t1",
            name = "Group",
            invitationCode = "ABC123",
            maxMembers = 10,
            isActive = true,
            createdAt = Clock.System.now(),
            updatedAt = Clock.System.now()
        )

        assertTrue(group.canAcceptMoreMembers(9))
        assertFalse(group.canAcceptMoreMembers(10))
        assertFalse(group.canAcceptMoreMembers(11))
    }

    @Test
    fun `TrainerGroup canAcceptMoreMembers always true when maxMembers is null`() {
        val group = TrainerGroup(
            id = "g1",
            trainerId = "t1",
            name = "Group",
            invitationCode = "ABC123",
            maxMembers = null,
            isActive = true,
            createdAt = Clock.System.now(),
            updatedAt = Clock.System.now()
        )

        assertTrue(group.canAcceptMoreMembers(0))
        assertTrue(group.canAcceptMoreMembers(100))
        assertTrue(group.canAcceptMoreMembers(1000))
    }

    // =========================================================================
    // TRAINING TEMPLATE MODEL
    // =========================================================================

    @Test
    fun `TrainingTemplate exerciseCount returns number of exercises`() {
        val now = Clock.System.now()
        val template = TrainingTemplate(
            id = "t1",
            trainerId = "trainer1",
            name = "My Template",
            description = "Test",
            category = TemplateCategory.CARDIO,
            difficulty = TemplateDifficulty.INTERMEDIATE,
            estimatedDuration = 60,
            exercises = listOf(
                TemplateExercise(id = "e1", templateId = "t1", exerciseName = "Press banca"),
                TemplateExercise(id = "e2", templateId = "t1", exerciseName = "Sentadillas")
            ),
            createdAt = now,
            updatedAt = now
        )

        assertEquals(2, template.exerciseCount)
    }

    @Test
    fun `TemplateDifficulty displayName returns Spanish label`() {
        assertEquals("Principiante", TemplateDifficulty.BEGINNER.displayName())
        assertEquals("Intermedio", TemplateDifficulty.INTERMEDIATE.displayName())
        assertEquals("Avanzado", TemplateDifficulty.ADVANCED.displayName())
    }

    @Test
    fun `TemplateCategory displayName returns Spanish label`() {
        assertEquals("Cardio", TemplateCategory.CARDIO.displayName())
        assertEquals("Fuerza", TemplateCategory.STRENGTH.displayName())
        assertEquals("Flexibilidad", TemplateCategory.FLEXIBILITY.displayName())
        assertEquals("Simulación de Prueba", TemplateCategory.TEST_SIMULATION.displayName())
        assertEquals("Mixto", TemplateCategory.MIXED.displayName())
    }

    // =========================================================================
    // BUILDERS
    // =========================================================================

    private fun buildUser(
        role: UserRole = UserRole.CLIENT,
        subscriptionType: SubscriptionType = SubscriptionType.FREE,
        subscriptionExpiresAt: kotlin.time.Instant? = null,
        oppositionId: String? = null,
        trainerId: String? = null
    ): User {
        val now = Clock.System.now()
        return User(
            id = "test-user",
            email = "test@test.com",
            name = "Test User",
            role = role,
            subscriptionType = subscriptionType,
            subscriptionExpiresAt = subscriptionExpiresAt,
            oppositionId = oppositionId,
            trainerId = trainerId,
            createdAt = now,
            updatedAt = now
        )
    }

    private fun buildTraining(
        status: TrainingStatus = TrainingStatus.SCHEDULED,
        type: TrainingType = TrainingType.FREE
    ): Training {
        val now = Clock.System.now()
        return Training(
            id = "test-training",
            clientId = "test-client",
            trainingType = type,
            title = "Test Training",
            scheduledDate = now,
            status = status,
            createdAt = now,
            updatedAt = now
        )
    }

    private fun buildTestResult(
        id: String,
        date: kotlin.time.Instant,
        value: Double,
        passed: Boolean = true
    ): TestResult {
        return TestResult(
            id = id,
            clientId = "test-client",
            physicalTestId = "test-physical-test",
            value = value,
            passed = passed,
            recordedDate = date,
            createdAt = date
        )
    }

    private fun buildClientProgress(results: List<TestResult>): ClientProgress {
        val totalTests = results.size
        val passedTests = results.count { it.passed }
        val values = results.map { it.value }
        return ClientProgress(
            clientId = "test-client",
            physicalTestId = "test-physical-test",
            oppositionTypeId = "test-opposition",
            testResults = results,
            statistics = ProgressStatistics(
                totalTests = totalTests,
                passedTests = passedTests,
                failedTests = totalTests - passedTests,
                averageValue = if (values.isEmpty()) 0.0 else values.average(),
                bestValue = values.minOrNull() ?: 0.0,
                worstValue = values.maxOrNull() ?: 0.0,
                trend = if (totalTests < 3) ProgressTrend.INSUFFICIENT_DATA else ProgressTrend.STABLE,
                lastUpdated = Clock.System.now()
            )
        )
    }
}
