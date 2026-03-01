package com.oppositrack.domain.model

import kotlinx.serialization.Serializable

/**
 * Represents a type of opposition (e.g., Police, Firefighters, Civil Guard)
 */
@Serializable
data class Opposition(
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
    val ageCriteriaMale: List<AgeSpecificCriteria> = emptyList(),
    val ageCriteriaFemale: List<AgeSpecificCriteria> = emptyList(),
    val orderIndex: Int = 0,
    val isEliminatory: Boolean = false
)

/**
 * Criteria for a specific age range within a physical test
 */
@Serializable
data class AgeSpecificCriteria(
    val fromAge: Int,
    val toAge: Int?,       // null = "fromAge and above"
    val criteria: PassingCriteria
)

/**
 * Returns the most specific passing criteria for the given gender and age.
 * If age-range criteria exist and the user's age matches one, it takes precedence
 * over the default gender-only criteria.
 */
fun PhysicalTest.getPassingCriteria(gender: Gender, age: Int?): PassingCriteria? {
    val ageSpecificList = when (gender) {
        Gender.MALE -> ageCriteriaMale
        Gender.FEMALE -> ageCriteriaFemale
    }
    if (age != null && ageSpecificList.isNotEmpty()) {
        val match = ageSpecificList.find { entry ->
            age >= entry.fromAge && (entry.toAge == null || age <= entry.toAge)
        }
        if (match != null) return match.criteria
    }
    return when (gender) {
        Gender.MALE -> passingCriteriaMale
        Gender.FEMALE -> passingCriteriaFemale
    }
}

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

