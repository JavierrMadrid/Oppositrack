package com.oppositrack.presentation.achievements

import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Tests puros del catálogo de logros (F-23).
 *
 * Sin corrutinas ni repositorios: el evaluador recibe entrenamientos,
 * resultados y una referencia temporal fija.
 */
class AchievementRulesTest {

    private val now: Instant = Instant.parse("2026-12-20T12:00:00Z")
    private val madrid: TimeZone = TimeZone.of("Europe/Madrid")

    // =========================================================================
    // SIN ACTIVIDAD
    // =========================================================================

    @Test
    fun `account without activity unlocks nothing and shows zero progress`() {
        val states = AchievementRules.evaluateAchievements(
            trainings = emptyList(),
            results = emptyList(),
            now = now,
            zone = madrid
        )

        assertEquals(6, states.size)
        assertEquals(
            listOf(
                AchievementType.FIRST_TRAINING,
                AchievementType.TEN_TRAININGS,
                AchievementType.FIRST_RESULT,
                AchievementType.FIRST_PASS,
                AchievementType.FIVE_TESTS,
                AchievementType.WEEK_STREAK
            ),
            states.map { it.definition.type }
        )
        assertTrue(states.none { it.unlocked })

        assertEquals("0/1 entrenamiento", progressOf(states, AchievementType.FIRST_TRAINING))
        assertEquals("0/10 entrenamientos", progressOf(states, AchievementType.TEN_TRAININGS))
        assertEquals("0/1 resultado", progressOf(states, AchievementType.FIRST_RESULT))
        assertEquals("0/1 apto", progressOf(states, AchievementType.FIRST_PASS))
        assertEquals("0/5 pruebas", progressOf(states, AchievementType.FIVE_TESTS))
        assertEquals("0/7 días seguidos", progressOf(states, AchievementType.WEEK_STREAK))
    }

    // =========================================================================
    // ENTRENAMIENTOS
    // =========================================================================

    @Test
    fun `first completed training unlocks first step`() {
        val states = AchievementRules.evaluateAchievements(
            trainings = listOf(training(id = "t1", completedAt = completedOn("2026-12-10"))),
            results = emptyList(),
            now = now,
            zone = madrid
        )

        assertTrue(isUnlocked(states, AchievementType.FIRST_TRAINING))
        assertFalse(isUnlocked(states, AchievementType.TEN_TRAININGS))
        assertEquals("1/1 entrenamiento", progressOf(states, AchievementType.FIRST_TRAINING))
        assertEquals("1/10 entrenamientos", progressOf(states, AchievementType.TEN_TRAININGS))
    }

    @Test
    fun `scheduled trainings do not count as completed`() {
        val states = AchievementRules.evaluateAchievements(
            trainings = listOf(
                training(id = "t1", completedAt = completedOn("2026-12-10"), status = TrainingStatus.SCHEDULED)
            ),
            results = emptyList(),
            now = now,
            zone = madrid
        )

        assertFalse(isUnlocked(states, AchievementType.FIRST_TRAINING))
        assertEquals("0/1 entrenamiento", progressOf(states, AchievementType.FIRST_TRAINING))
    }

    @Test
    fun `ten completed trainings unlock consistency`() {
        // Para constancia solo importa el número de sesiones completadas.
        val trainings = (1..10).map { index ->
            training(id = "t$index", completedAt = completedOn("2026-12-01"))
        }

        val states = AchievementRules.evaluateAchievements(trainings, emptyList(), now, madrid)

        assertTrue(isUnlocked(states, AchievementType.FIRST_TRAINING))
        assertTrue(isUnlocked(states, AchievementType.TEN_TRAININGS))
        assertEquals("10/10 entrenamientos", progressOf(states, AchievementType.TEN_TRAININGS))
    }

    @Test
    fun `progress is capped at the target`() {
        val trainings = (1..12).map { index ->
            // Repetimos días: para el logro de constancia solo importa cuántos.
            training(id = "t$index", completedAt = completedOn("2026-12-01"))
        }

        val states = AchievementRules.evaluateAchievements(trainings, emptyList(), now, madrid)

        assertTrue(isUnlocked(states, AchievementType.TEN_TRAININGS))
        assertEquals("10/10 entrenamientos", progressOf(states, AchievementType.TEN_TRAININGS))
        assertEquals("1/7 días seguidos", progressOf(states, AchievementType.WEEK_STREAK))
    }

    // =========================================================================
    // RESULTADOS
    // =========================================================================

    @Test
    fun `first result unlocks first mark but not a pass`() {
        val states = AchievementRules.evaluateAchievements(
            trainings = emptyList(),
            results = listOf(result(id = "r1", testId = "speed", passed = false)),
            now = now,
            zone = madrid
        )

        assertTrue(isUnlocked(states, AchievementType.FIRST_RESULT))
        assertFalse(isUnlocked(states, AchievementType.FIRST_PASS))
        assertEquals("1/1 resultado", progressOf(states, AchievementType.FIRST_RESULT))
        assertEquals("0/1 apto", progressOf(states, AchievementType.FIRST_PASS))
    }

    @Test
    fun `first passed result unlocks apto`() {
        val states = AchievementRules.evaluateAchievements(
            trainings = emptyList(),
            results = listOf(
                result(id = "r1", testId = "speed", passed = false),
                result(id = "r2", testId = "jump", passed = true)
            ),
            now = now,
            zone = madrid
        )

        assertTrue(isUnlocked(states, AchievementType.FIRST_RESULT))
        assertTrue(isUnlocked(states, AchievementType.FIRST_PASS))
        assertEquals("1/1 apto", progressOf(states, AchievementType.FIRST_PASS))
    }

    @Test
    fun `five distinct tests unlock explorer`() {
        val results = listOf("speed", "jump", "pullups", "plank", "run").mapIndexed { index, testId ->
            result(id = "r$index", testId = testId, passed = false)
        }

        val states = AchievementRules.evaluateAchievements(emptyList(), results, now, madrid)

        assertTrue(isUnlocked(states, AchievementType.FIVE_TESTS))
        assertEquals("5/5 pruebas", progressOf(states, AchievementType.FIVE_TESTS))
    }

    @Test
    fun `repeated results on the same test count once`() {
        val results = listOf(
            result(id = "r1", testId = "speed"),
            result(id = "r2", testId = "speed"),
            result(id = "r3", testId = "jump"),
            result(id = "r4", testId = "pullups"),
            result(id = "r5", testId = "plank")
        )

        val states = AchievementRules.evaluateAchievements(emptyList(), results, now, madrid)

        assertFalse(isUnlocked(states, AchievementType.FIVE_TESTS))
        assertEquals("4/5 pruebas", progressOf(states, AchievementType.FIVE_TESTS))
    }

    // =========================================================================
    // RACHA
    // =========================================================================

    @Test
    fun `seven consecutive days unlock the week streak`() {
        val trainings = listOf(
            "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04",
            "2026-12-05", "2026-12-06", "2026-12-07"
        ).mapIndexed { index, date ->
            training(id = "t$index", completedAt = completedOn(date))
        }

        val states = AchievementRules.evaluateAchievements(trainings, emptyList(), now, madrid)

        assertTrue(isUnlocked(states, AchievementType.WEEK_STREAK))
        assertEquals("7/7 días seguidos", progressOf(states, AchievementType.WEEK_STREAK))
    }

    @Test
    fun `a gap breaks the streak but a later run can still reach seven`() {
        val days = listOf(
            "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04",
            // 5 de diciembre en blanco
            "2026-12-06", "2026-12-07", "2026-12-08", "2026-12-09",
            "2026-12-10", "2026-12-11", "2026-12-12"
        )
        val trainings = days.mapIndexed { index, date ->
            training(id = "t$index", completedAt = completedOn(date))
        }

        val states = AchievementRules.evaluateAchievements(trainings, emptyList(), now, madrid)

        assertTrue(isUnlocked(states, AchievementType.WEEK_STREAK))
        assertEquals("7/7 días seguidos", progressOf(states, AchievementType.WEEK_STREAK))
    }

    @Test
    fun `six consecutive days are not enough`() {
        val trainings = listOf(
            "2026-12-01", "2026-12-02", "2026-12-03",
            "2026-12-04", "2026-12-05", "2026-12-06"
        ).mapIndexed { index, date ->
            training(id = "t$index", completedAt = completedOn(date))
        }

        val states = AchievementRules.evaluateAchievements(trainings, emptyList(), now, madrid)

        assertFalse(isUnlocked(states, AchievementType.WEEK_STREAK))
        assertEquals("6/7 días seguidos", progressOf(states, AchievementType.WEEK_STREAK))
    }

    @Test
    fun `two non-consecutive days do not build a streak`() {
        val trainings = listOf(
            training(id = "t1", completedAt = completedOn("2026-12-01")),
            training(id = "t2", completedAt = completedOn("2026-12-03"))
        )

        val states = AchievementRules.evaluateAchievements(trainings, emptyList(), now, madrid)

        assertEquals("1/7 días seguidos", progressOf(states, AchievementType.WEEK_STREAK))
    }

    @Test
    fun `streak groups days by the device time zone, not by UTC`() {
        // 30 nov 23:30 UTC = 1 dic 00:30 en Madrid
        // 1 dic 00:30 UTC  = 1 dic 01:30 en Madrid
        // En UTC son dos días distintos; en Madrid, el mismo día.
        val trainings = listOf(
            training(id = "t1", completedAt = Instant.parse("2026-11-30T23:30:00Z")),
            training(id = "t2", completedAt = Instant.parse("2026-12-01T00:30:00Z"))
        )

        val madridStates = AchievementRules.evaluateAchievements(trainings, emptyList(), now, madrid)
        assertEquals("1/7 días seguidos", progressOf(madridStates, AchievementType.WEEK_STREAK))

        val utcStates = AchievementRules.evaluateAchievements(trainings, emptyList(), now, TimeZone.UTC)
        assertEquals("2/7 días seguidos", progressOf(utcStates, AchievementType.WEEK_STREAK))
    }

    @Test
    fun `future-dated trainings are ignored for the streak`() {
        val trainings = listOf(
            training(id = "t1", completedAt = completedOn("2026-12-10")),
            training(id = "t2", completedAt = Instant.parse("2027-01-02T10:00:00Z"))
        )

        val states = AchievementRules.evaluateAchievements(trainings, emptyList(), now, madrid)

        assertEquals("1/7 días seguidos", progressOf(states, AchievementType.WEEK_STREAK))
    }

    // =========================================================================
    // BUILDERS
    // =========================================================================

    private fun progressOf(states: List<AchievementState>, type: AchievementType): String =
        states.first { it.definition.type == type }.progressText

    private fun isUnlocked(states: List<AchievementState>, type: AchievementType): Boolean =
        states.first { it.definition.type == type }.unlocked

    private fun completedOn(date: String): Instant =
        LocalDate.parse(date).atStartOfDayIn(madrid)

    private fun training(
        id: String,
        completedAt: Instant?,
        status: TrainingStatus = TrainingStatus.COMPLETED
    ) = Training(
        id = id,
        clientId = "client-1",
        trainingType = TrainingType.FREE,
        title = "Sesión",
        scheduledDate = completedAt ?: now,
        status = status,
        createdAt = completedAt ?: now,
        updatedAt = completedAt ?: now,
        completedAt = completedAt
    )

    private fun result(
        id: String,
        testId: String,
        passed: Boolean = false
    ) = TestResult(
        id = id,
        clientId = "client-1",
        physicalTestId = testId,
        value = 10.0,
        passed = passed,
        recordedDate = Instant.parse("2026-12-10T10:00:00Z"),
        createdAt = Instant.parse("2026-12-10T10:00:00Z")
    )
}
