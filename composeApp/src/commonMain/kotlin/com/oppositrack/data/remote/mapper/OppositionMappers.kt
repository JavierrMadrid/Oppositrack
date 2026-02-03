package com.oppositrack.data.remote.mapper

import com.oppositrack.data.remote.dto.OppositionTypeDto
import com.oppositrack.data.remote.dto.PhysicalTestDto
import com.oppositrack.domain.model.OppositionCategory
import com.oppositrack.domain.model.OppositionType
import com.oppositrack.domain.model.PassingCriteria
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TestUnit
import kotlinx.datetime.Instant
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Convert OppositionTypeDto to domain OppositionType
 */
fun OppositionTypeDto.toDomain(): OppositionType {
    return OppositionType(
        id = id,
        name = name,
        description = description,
        category = OppositionCategory.valueOf(category),
        imageUrl = imageUrl,
        requirements = requirements,
        physicalTests = emptyList(), // Will be populated separately
        active = active
    )
}

/**
 * Convert list of OppositionTypeDto to domain
 */
fun List<OppositionTypeDto>.toDomain(): List<OppositionType> {
    return map { it.toDomain() }
}

/**
 * Convert PhysicalTestDto to domain PhysicalTest
 */
fun PhysicalTestDto.toDomain(): PhysicalTest {
    val passingCriteriaMap = parsePassingCriteria(passingCriteria)

    return PhysicalTest(
        id = id,
        oppositionTypeId = oppositionTypeId,
        name = name,
        description = description,
        measurementUnit = TestUnit.valueOf(measurementUnit),
        passingCriteriaMale = passingCriteriaMap["male"],
        passingCriteriaFemale = passingCriteriaMap["female"],
        orderIndex = orderIndex,
        isEliminatory = isEliminatory
    )
}

/**
 * Convert list of PhysicalTestDto to domain
 */
fun List<PhysicalTestDto>.toDomain(): List<PhysicalTest> {
    return map { it.toDomain() }
}

/**
 * Parse passing criteria JSON to PassingCriteria objects
 *
 * Expected JSON structure:
 * {
 *   "male": { "min": 10.0, "max": null, "target": 12.0 },
 *   "female": { "min": 8.0, "max": null, "target": 10.0 }
 * }
 */
private fun parsePassingCriteria(json: JsonObject): Map<String, PassingCriteria?> {
    val result = mutableMapOf<String, PassingCriteria?>()

    try {
        // Parse male criteria
        val maleJson = json["male"]?.jsonObject
        if (maleJson != null) {
            result["male"] = PassingCriteria(
                minValue = maleJson["min"]?.jsonPrimitive?.double,
                maxValue = maleJson["max"]?.jsonPrimitive?.double,
                targetValue = maleJson["target"]?.jsonPrimitive?.double
            )
        } else {
            result["male"] = null
        }

        // Parse female criteria
        val femaleJson = json["female"]?.jsonObject
        if (femaleJson != null) {
            result["female"] = PassingCriteria(
                minValue = femaleJson["min"]?.jsonPrimitive?.double,
                maxValue = femaleJson["max"]?.jsonPrimitive?.double,
                targetValue = femaleJson["target"]?.jsonPrimitive?.double
            )
        } else {
            result["female"] = null
        }
    } catch (e: Exception) {
        // If parsing fails, return null criteria
        result["male"] = null
        result["female"] = null
    }

    return result
}
