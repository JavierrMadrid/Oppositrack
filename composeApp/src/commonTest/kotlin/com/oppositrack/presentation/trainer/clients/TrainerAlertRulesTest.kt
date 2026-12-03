package com.oppositrack.presentation.trainer.clients

import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Tests puros de las reglas del panel de alertas del entrenador (F-15).
 *
 * Sin corrutinas ni repositorios: las reglas reciben los datos ya cargados
 * y una referencia temporal fija.
 */
class TrainerAlertRulesTest {

    private val now: Instant = Instant.parse("2026-12-02T10:00:00Z")

    // =========================================================================
    // REGLA 1 · INACTIVO
    // =========================================================================

    @Test
    fun `client without completed training in seven days is inactive`() {
        val alert = TrainerAlertRules.alertForClient(
            client = client(),
            trainings = listOf(training(completedAt = now - 10.days)),
            results = emptyList(),
            now = now
        )

        assertNotNull(alert)
        assertEquals(TrainerAlertType.INACTIVE, alert.type)
        assertEquals(TrainerAlertSeverity.WARNING, alert.severity)
        assertTrue(alert.message.contains("10 días"), alert.message)
    }

    @Test
    fun `client that completed a training two days ago is not inactive`() {
        val alert = TrainerAlertRules.alertForClient(
            client = client(),
            trainings = listOf(training(completedAt = now - 2.days)),
            results = emptyList(),
            now = now
        )

        assertNull(alert)
    }

    @Test
    fun `old client without any completed training is inactive`() {
        val alert = TrainerAlertRules.alertForClient(
            client = client(createdAt = now - 30.days),
            trainings = emptyList(),
            results = emptyList(),
            now = now
        )

        assertNotNull(alert)
        assertEquals(TrainerAlertType.INACTIVE, alert.type)
        assertTrue(alert.message.contains("Aún no ha completado"), alert.message)
    }

    @Test
    fun `new client without trainings does not get an inactivity alert`() {
        val alert = TrainerAlertRules.alertForClient(
            client = client(createdAt = now - 3.days),
            trainings = emptyList(),
            results = emptyList(),
            now = now
        )

        assertNull(alert)
    }

    @Test
    fun `assigning a training does not hide a real inactivity`() {
        // El entrenador le asignó una sesión ayer, pero el cliente no ha
        // hecho nada desde hace 12 días: la alerta sigue siendo válida.
        val assignedYesterday = training(
            completedAt = null,
            status = TrainingStatus.SCHEDULED,
            createdAt = now - 1.days
        )

        val alert = TrainerAlertRules.alertForClient(
            client = client(createdAt = now - 60.days),
            trainings = listOf(training(completedAt = now - 12.days), assignedYesterday),
            results = emptyList(),
            now = now
        )

        assertNotNull(alert)
        assertEquals(TrainerAlertType.INACTIVE, alert.type)
    }

    @Test
    fun `a session started recently keeps the client active`() {
        val startedSession = training(
            completedAt = null,
            status = TrainingStatus.IN_PROGRESS,
            createdAt = now - 8.days,
            startedAt = now - 2.days
        )

        val alert = TrainerAlertRules.alertForClient(
            client = client(createdAt = now - 60.days),
            trainings = listOf(startedSession),
            results = emptyList(),
            now = now
        )

        assertNull(alert)
    }

    // =========================================================================
    // REGLA 2 · RACHA ROTA
    // =========================================================================

    @Test
    fun `three days without completing breaks the streak`() {
        val alert = TrainerAlertRules.alertForClient(
            client = client(createdAt = now - 60.days),
            trainings = listOf(training(completedAt = now - 4.days)),
            results = emptyList(),
            now = now
        )

        assertNotNull(alert)
        assertEquals(TrainerAlertType.STREAK_BROKEN, alert.type)
        assertEquals(TrainerAlertSeverity.INFO, alert.severity)
        assertTrue(alert.message.contains("4 días"), alert.message)
    }

    @Test
    fun `streak is not broken before three days`() {
        val alert = TrainerAlertRules.alertForClient(
            client = client(createdAt = now - 60.days),
            trainings = listOf(training(completedAt = now - 2.days)),
            results = emptyList(),
            now = now
        )

        assertNull(alert)
    }

    @Test
    fun `streak does not apply to a client with no history`() {
        val alert = TrainerAlertRules.streakBrokenAlert(
            client = client(createdAt = now - 60.days),
            trainings = emptyList(),
            now = now
        )

        assertNull(alert)
    }

    // =========================================================================
    // REGLA 3 · DOS SUSPENSOS
    // =========================================================================

    @Test
    fun `two latest failed results on the same test raise a warning`() {
        val alert = TrainerAlertRules.alertForClient(
            client = client(),
            trainings = listOf(training(completedAt = now - 1.days)),
            results = listOf(
                result(id = "r1", testId = "speed", value = 12.0, passed = false, recordedAt = now - 10.days),
                result(id = "r2", testId = "speed", value = 13.0, passed = false, recordedAt = now - 2.days)
            ),
            physicalTests = mapOf("speed" to physicalTest(id = "speed", name = "Velocidad", unit = TestUnit.TIME)),
            now = now
        )

        assertNotNull(alert)
        assertEquals(TrainerAlertType.TWO_FAILS, alert.type)
        assertEquals(TrainerAlertSeverity.WARNING, alert.severity)
        assertTrue(alert.message.contains("Velocidad"), alert.message)
    }

    @Test
    fun `one passed result breaks the two-fail streak`() {
        val alert = TrainerAlertRules.twoFailsAlert(
            client = client(),
            results = listOf(
                result(id = "r1", testId = "speed", value = 12.0, passed = false, recordedAt = now - 10.days),
                result(id = "r2", testId = "speed", value = 11.0, passed = true, recordedAt = now - 2.days)
            ),
            physicalTests = mapOf("speed" to physicalTest(id = "speed", name = "Velocidad", unit = TestUnit.TIME))
        )

        assertNull(alert)
    }

    @Test
    fun `two fails on different tests are not consecutive`() {
        val alert = TrainerAlertRules.twoFailsAlert(
            client = client(),
            results = listOf(
                result(id = "r1", testId = "speed", value = 12.0, passed = false, recordedAt = now - 10.days),
                result(id = "r2", testId = "jump", value = 200.0, passed = false, recordedAt = now - 2.days)
            ),
            physicalTests = emptyMap()
        )

        assertNull(alert)
    }

    @Test
    fun `two fails without test metadata still use a generic message`() {
        val alert = TrainerAlertRules.twoFailsAlert(
            client = client(),
            results = listOf(
                result(id = "r1", testId = "unknown", value = 12.0, passed = false, recordedAt = now - 10.days),
                result(id = "r2", testId = "unknown", value = 13.0, passed = false, recordedAt = now - 2.days)
            ),
            physicalTests = emptyMap()
        )

        assertNotNull(alert)
        assertTrue(alert.message.contains("una de sus pruebas"), alert.message)
    }

    // =========================================================================
    // REGLA 4 · MARCA ESTANCADA
    // =========================================================================

    @Test
    fun `three time results without improvement are stagnant`() {
        val alert = TrainerAlertRules.alertForClient(
            client = client(),
            trainings = listOf(training(completedAt = now - 1.days)),
            results = listOf(
                result(id = "r1", testId = "speed", value = 101.0, passed = true, recordedAt = now - 20.days),
                result(id = "r2", testId = "speed", value = 102.0, passed = true, recordedAt = now - 10.days),
                result(id = "r3", testId = "speed", value = 103.0, passed = true, recordedAt = now - 2.days)
            ),
            physicalTests = mapOf("speed" to physicalTest(id = "speed", name = "Velocidad", unit = TestUnit.TIME)),
            now = now
        )

        assertNotNull(alert)
        assertEquals(TrainerAlertType.STAGNANT, alert.type)
        assertEquals(TrainerAlertSeverity.INFO, alert.severity)
        assertTrue(alert.message.contains("Velocidad"), alert.message)
    }

    @Test
    fun `improving repetitions are not stagnant`() {
        val alert = TrainerAlertRules.stagnantAlert(
            client = client(),
            results = listOf(
                result(id = "r1", testId = "pullups", value = 10.0, passed = true, recordedAt = now - 20.days),
                result(id = "r2", testId = "pullups", value = 12.0, passed = true, recordedAt = now - 10.days),
                result(id = "r3", testId = "pullups", value = 14.0, passed = true, recordedAt = now - 2.days)
            ),
            physicalTests = mapOf("pullups" to physicalTest(id = "pullups", name = "Dominadas", unit = TestUnit.REPETITIONS))
        )

        assertNull(alert)
    }

    @Test
    fun `a change within the two percent tolerance is still stagnant`() {
        val alert = TrainerAlertRules.stagnantAlert(
            client = client(),
            results = listOf(
                result(id = "r1", testId = "speed", value = 100.0, passed = true, recordedAt = now - 20.days),
                result(id = "r2", testId = "speed", value = 100.5, passed = true, recordedAt = now - 10.days),
                result(id = "r3", testId = "speed", value = 101.0, passed = true, recordedAt = now - 2.days)
            ),
            physicalTests = mapOf("speed" to physicalTest(id = "speed", name = "Velocidad", unit = TestUnit.TIME))
        )

        assertNotNull(alert)
    }

    @Test
    fun `stagnation needs three results and a known unit`() {
        val twoResults = listOf(
            result(id = "r1", testId = "speed", value = 100.0, passed = true, recordedAt = now - 10.days),
            result(id = "r2", testId = "speed", value = 100.0, passed = true, recordedAt = now - 2.days)
        )

        assertNull(
            TrainerAlertRules.stagnantAlert(
                client = client(),
                results = twoResults,
                physicalTests = mapOf("speed" to physicalTest(id = "speed", name = "Velocidad", unit = TestUnit.TIME))
            )
        )

        val threeResults = twoResults + result(
            id = "r3", testId = "speed", value = 100.0, passed = true, recordedAt = now
        )
        assertNull(
            TrainerAlertRules.stagnantAlert(
                client = client(),
                results = threeResults,
                physicalTests = emptyMap()
            )
        )
    }

    // =========================================================================
    // SIN DUPLICADOS Y ORDEN
    // =========================================================================

    @Test
    fun `a client qualifying for several rules gets a single alert`() {
        val ana = client(id = "c1", name = "Ana López", createdAt = now - 60.days)
        val trainings = listOf(training(id = "t1", completedAt = now - 20.days))
        val results = listOf(
            result(id = "r1", testId = "speed", value = 12.0, passed = false, recordedAt = now - 18.days),
            result(id = "r2", testId = "speed", value = 12.5, passed = false, recordedAt = now - 17.days),
            result(id = "r3", testId = "speed", value = 13.0, passed = false, recordedAt = now - 16.days)
        )
        val tests = mapOf("speed" to physicalTest(id = "speed", name = "Velocidad", unit = TestUnit.TIME))

        val candidates = TrainerAlertRules.alertsForClient(ana, trainings, results, tests, now)
        assertTrue(candidates.size >= 3, "Debe cumplir varias reglas: " + candidates.map { it.type })

        val selected = TrainerAlertRules.alertForClient(ana, trainings, results, tests, now)
        assertNotNull(selected)
        assertEquals(TrainerAlertType.TWO_FAILS, selected.type)

        val panel = TrainerAlertRules.buildAlerts(
            clients = listOf(ana),
            trainingsByClient = mapOf(ana.id to trainings),
            resultsByClient = mapOf(ana.id to results),
            physicalTests = tests,
            now = now
        )
        assertEquals(1, panel.size)
    }

    @Test
    fun `panel orders by severity and then by client name`() {
        val zoe = client(id = "zoe", name = "Zoe Ruiz", createdAt = now - 60.days)
        val bea = client(id = "bea", name = "Bea Gil", createdAt = now - 60.days)
        val ana = client(id = "ana", name = "Ana Paz", createdAt = now - 60.days)

        val trainings = mapOf(
            zoe.id to listOf(training(id = "t1", clientId = zoe.id, completedAt = now - 10.days)),
            bea.id to listOf(training(id = "t2", clientId = bea.id, completedAt = now - 12.days)),
            ana.id to listOf(training(id = "t3", clientId = ana.id, completedAt = now - 1.days))
        )
        val results = mapOf(
            ana.id to listOf(
                result(id = "r1", testId = "speed", value = 100.0, passed = true, recordedAt = now - 20.days),
                result(id = "r2", testId = "speed", value = 100.0, passed = true, recordedAt = now - 10.days),
                result(id = "r3", testId = "speed", value = 100.0, passed = true, recordedAt = now - 2.days)
            )
        )
        val tests = mapOf("speed" to physicalTest(id = "speed", name = "Velocidad", unit = TestUnit.TIME))

        val panel = TrainerAlertRules.buildAlerts(listOf(zoe, bea, ana), trainings, results, tests, now)

        assertEquals(listOf("Bea Gil", "Zoe Ruiz", "Ana Paz"), panel.map { it.clientName })
        assertEquals(TrainerAlertType.INACTIVE, panel[0].type)
        assertEquals(TrainerAlertType.STAGNANT, panel[2].type)
    }

    @Test
    fun `panel works when a client has no data at all`() {
        val fresh = client(id = "fresh", name = "Nuevo Cliente", createdAt = now - 1.days)

        val panel = TrainerAlertRules.buildAlerts(
            clients = listOf(fresh),
            trainingsByClient = emptyMap(),
            resultsByClient = emptyMap(),
            physicalTests = emptyMap(),
            now = now
        )

        assertTrue(panel.isEmpty())
    }

    // =========================================================================
    // BUILDERS
    // =========================================================================

    private fun client(
        id: String = "client-1",
        name: String = "Ana López",
        createdAt: Instant = now - 60.days
    ) = User(
        id = id,
        email = id + "@test.com",
        name = name,
        role = UserRole.CLIENT,
        subscriptionType = SubscriptionType.FREE,
        createdAt = createdAt,
        updatedAt = createdAt
    )

    private fun training(
        id: String = "training-1",
        clientId: String = "client-1",
        completedAt: Instant?,
        status: TrainingStatus = if (completedAt != null) {
            TrainingStatus.COMPLETED
        } else {
            TrainingStatus.SCHEDULED
        },
        createdAt: Instant = completedAt ?: now,
        startedAt: Instant? = null
    ) = Training(
        id = id,
        clientId = clientId,
        trainingType = TrainingType.FREE,
        title = "Sesión",
        scheduledDate = completedAt ?: createdAt,
        status = status,
        createdAt = createdAt,
        updatedAt = completedAt ?: createdAt,
        completedAt = completedAt,
        startedAt = startedAt
    )

    private fun result(
        id: String,
        testId: String,
        value: Double,
        passed: Boolean,
        recordedAt: Instant
    ) = TestResult(
        id = id,
        clientId = "client-1",
        physicalTestId = testId,
        value = value,
        passed = passed,
        recordedDate = recordedAt,
        createdAt = recordedAt
    )

    private fun physicalTest(
        id: String,
        name: String,
        unit: TestUnit
    ) = PhysicalTest(
        id = id,
        oppositionTypeId = "opposition-1",
        name = name,
        measurementUnit = unit
    )
}
