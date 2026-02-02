package com.oppositrack.domain.model

import kotlinx.serialization.Serializable

/**
 * Represents a type of opposition (e.g., Police, Firefighters, Civil Guard)
 */
@Serializable
data class OppositionType(
    val id: String,
    val name: String,
    val description: String,
    val category: OppositionCategory,
    val physicalTests: List<PhysicalTest>,
    val iconUrl: String? = null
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
    val description: String,
    val testType: PhysicalTestType,
    val unit: TestUnit,
    val passingCriteria: PassingCriteria,
    val instructions: String? = null
)

@Serializable
enum class PhysicalTestType {
    RUNNING,           // Carreras (e.g., 1000m, 2000m)
    SWIMMING,          // Natación
    STRENGTH,          // Fuerza (dominadas, press banca)
    AGILITY,           // Agilidad (circuitos)
    ENDURANCE,         // Resistencia
    FLEXIBILITY,       // Flexibilidad
    MIXED              // Prueba mixta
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
    val targetValue: Double? = null,   // Valor objetivo (ej: 10 puntos)
    val maleRequirement: Double? = null,
    val femaleRequirement: Double? = null,
    val description: String
)

/**
 * Predefined oppositions in Spain
 */
object SpanishOppositions {
    val POLICIA_NACIONAL = OppositionType(
        id = "policia-nacional",
        name = "Policía Nacional",
        description = "Cuerpo Nacional de Policía",
        category = OppositionCategory.POLICE,
        physicalTests = listOf(
            PhysicalTest(
                id = "pn-carrera",
                oppositionTypeId = "policia-nacional",
                name = "Carrera 1000m",
                description = "Carrera de 1000 metros",
                testType = PhysicalTestType.RUNNING,
                unit = TestUnit.TIME,
                passingCriteria = PassingCriteria(
                    maleRequirement = 240.0,  // 4:00 min
                    femaleRequirement = 270.0, // 4:30 min
                    description = "Hombres: 4:00 / Mujeres: 4:30"
                )
            ),
            PhysicalTest(
                id = "pn-dominadas",
                oppositionTypeId = "policia-nacional",
                name = "Dominadas",
                description = "Dominadas en barra",
                testType = PhysicalTestType.STRENGTH,
                unit = TestUnit.REPETITIONS,
                passingCriteria = PassingCriteria(
                    minValue = 5.0,
                    description = "Mínimo 5 dominadas"
                )
            )
        )
    )

    val BOMBEROS = OppositionType(
        id = "bomberos",
        name = "Bomberos",
        description = "Bomberos - Servicios de Extinción",
        category = OppositionCategory.FIREFIGHTERS,
        physicalTests = listOf(
            PhysicalTest(
                id = "bomb-carrera",
                oppositionTypeId = "bomberos",
                name = "Carrera 2000m",
                description = "Carrera de 2000 metros",
                testType = PhysicalTestType.RUNNING,
                unit = TestUnit.TIME,
                passingCriteria = PassingCriteria(
                    maxValue = 480.0,  // 8:00 max
                    description = "Máximo 8:00 minutos"
                )
            ),
            PhysicalTest(
                id = "bomb-press",
                oppositionTypeId = "bomberos",
                name = "Press de banca",
                description = "Press de banca (peso corporal)",
                testType = PhysicalTestType.STRENGTH,
                unit = TestUnit.REPETITIONS,
                passingCriteria = PassingCriteria(
                    minValue = 10.0,
                    description = "Mínimo 10 repeticiones"
                )
            )
        )
    )

    val GUARDIA_CIVIL = OppositionType(
        id = "guardia-civil",
        name = "Guardia Civil",
        description = "Cuerpo de la Guardia Civil",
        category = OppositionCategory.CIVIL_GUARD,
        physicalTests = listOf(
            PhysicalTest(
                id = "gc-carrera",
                oppositionTypeId = "guardia-civil",
                name = "Carrera 1000m",
                description = "Carrera de 1000 metros",
                testType = PhysicalTestType.RUNNING,
                unit = TestUnit.TIME,
                passingCriteria = PassingCriteria(
                    maleRequirement = 240.0,
                    femaleRequirement = 270.0,
                    description = "Hombres: 4:00 / Mujeres: 4:30"
                )
            )
        )
    )

    fun getAll(): List<OppositionType> = listOf(
        POLICIA_NACIONAL,
        BOMBEROS,
        GUARDIA_CIVIL
    )
}
