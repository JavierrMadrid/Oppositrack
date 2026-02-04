package com.oppositrack.domain.model

import kotlinx.serialization.Serializable

/**
 * Represents a type of opposition (e.g., Police, Firefighters, Civil Guard)
 */
@Serializable
data class OppositionType(
    val id: String,
    val name: String,
    val description: String? = null,
    val category: OppositionCategory,
    val imageUrl: String? = null,
    val requirements: String? = null,
    val active: Boolean = true,
    val physicalTests: List<PhysicalTest> = emptyList()
)

@Serializable
enum class OppositionCategory {
    POLICE,
    FIREFIGHTERS,
    CIVIL_GUARD,
    MILITARY,
    PRISON_OFFICER,
    LOCAL_POLICE,
    OTHER
}

/**
 * Represents a physical test within an opposition
 */
@Serializable
data class PhysicalTest(
    val id: String,
    val oppositionTypeId: String,
    val name: String,
    val description: String? = null,
    val measurementUnit: TestUnit,
    val passingCriteriaMale: PassingCriteria? = null,
    val passingCriteriaFemale: PassingCriteria? = null,
    val orderIndex: Int = 0,
    val isEliminatory: Boolean = false
)

@Serializable
enum class TestUnit {
    TIME,              // Tiempo (HH:MM:SS)
    REPETITIONS,       // Repeticiones
    DISTANCE,          // Distancia (metros)
    POINTS,            // Puntos
    CENTIMETERS        // Centímetros (saltos, flexibilidad)
}

/**
 * Criteria to pass a physical test
 */
@Serializable
data class PassingCriteria(
    val minValue: Double? = null,      // Mínimo para aprobar (ej: min tiempo)
    val maxValue: Double? = null,      // Máximo para aprobar (ej: max tiempo)
    val targetValue: Double? = null    // Valor objetivo (ej: 10 puntos)
)

