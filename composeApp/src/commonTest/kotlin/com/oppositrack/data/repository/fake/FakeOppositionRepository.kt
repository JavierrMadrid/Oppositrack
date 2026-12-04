package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.OppositionCategory
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.repository.OppositionRepository

/**
 * Fake in-memory de [OppositionRepository] para tests de casos de uso.
 *
 * Por defecto expone la oposición `fake-opposition-1` con tres pruebas físicas
 * (tiempo, repeticiones y centímetros). Usa [addPhysicalTest] para montar
 * escenarios con más pruebas (p. ej. simulacros completos).
 */
class FakeOppositionRepository : OppositionRepository {

    val oppositionId: String = "fake-opposition-1"

    private val tests = mutableListOf<PhysicalTest>()
    private var nextTestId = 1

    /** P-11 · llamadas batch y error simulado, para probar la carga sin N+1. */
    var getPhysicalTestsByIdsCalls = 0
    var failGetPhysicalTestsByIds: Throwable? = null

    init {
        setupSampleData()
    }

    // =========================================================================
    // READS
    // =========================================================================

    override suspend fun getAllOppositions(): Result<List<Opposition>> =
        Result.success(listOf(opposition()))

    override suspend fun getOppositionById(oppositionId: String): Result<Opposition> =
        if (oppositionId == this.oppositionId) {
            Result.success(opposition())
        } else {
            Result.error(Exception("Not found"), "Oposición no encontrada")
        }

    override suspend fun getOppositionsByCategory(category: OppositionCategory): Result<List<Opposition>> =
        if (category == OppositionCategory.OTHER) {
            Result.success(listOf(opposition()))
        } else {
            Result.success(emptyList())
        }

    override suspend fun getPhysicalTestsForOpposition(oppositionId: String): Result<List<PhysicalTest>> {
        if (oppositionId != this.oppositionId) {
            return Result.success(emptyList())
        }
        return Result.success(tests.filter { it.oppositionTypeId == oppositionId }.sortedBy { it.orderIndex })
    }

    override suspend fun getPhysicalTestById(testId: String): Result<PhysicalTest> {
        val test = tests.find { it.id == testId }
        return if (test != null) {
            Result.success(test)
        } else {
            Result.error(Exception("Not found"), "Prueba física no encontrada")
        }
    }

    override suspend fun searchOppositions(query: String): Result<List<Opposition>> =
        Result.success(
            listOf(opposition()).filter { it.name.contains(query, ignoreCase = true) }
        )

    override suspend fun getPhysicalTestsByIds(ids: List<String>): Result<Map<String, PhysicalTest>> {
        getPhysicalTestsByIdsCalls++
        failGetPhysicalTestsByIds?.let {
            return Result.error(it, "Error simulado al cargar pruebas físicas")
        }
        return Result.success(tests.filter { it.id in ids }.associateBy { it.id })
    }

    // =========================================================================
    // TEST HELPERS
    // =========================================================================

    /** Añade una prueba a la oposición fake y la devuelve. */
    fun addPhysicalTest(
        name: String,
        measurementUnit: TestUnit = TestUnit.REPETITIONS,
        orderIndex: Int = tests.size + 1,
        isEliminatory: Boolean = false
    ): PhysicalTest {
        val test = PhysicalTest(
            id = "fake-physical-test-${nextTestId++}",
            oppositionTypeId = oppositionId,
            name = name,
            description = null,
            measurementUnit = measurementUnit,
            orderIndex = orderIndex,
            isEliminatory = isEliminatory
        )
        tests.add(test)
        return test
    }

    fun getAllPhysicalTests(): List<PhysicalTest> = tests.toList()

    fun clear() {
        tests.clear()
        nextTestId = 1
        getPhysicalTestsByIdsCalls = 0
        failGetPhysicalTestsByIds = null
    }

    fun reset() {
        clear()
        setupSampleData()
    }

    private fun opposition() = Opposition(
        id = oppositionId,
        name = "Oposición de prueba",
        category = OppositionCategory.OTHER,
        physicalTests = tests.sortedBy { it.orderIndex }
    )

    private fun setupSampleData() {
        addPhysicalTest("1000 metros lisos", TestUnit.TIME, orderIndex = 1, isEliminatory = true)
        addPhysicalTest("Flexiones", TestUnit.REPETITIONS, orderIndex = 2)
        addPhysicalTest("Salto horizontal", TestUnit.CENTIMETERS, orderIndex = 3)
    }
}
