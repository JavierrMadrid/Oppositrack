package com.oppositrack.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * DTO for PhysicalTest from Supabase
 * Maps to physical_tests table
 */
@Serializable
data class PhysicalTestDto(
    @SerialName("id")
    val id: String,

    @SerialName("opposition_type_id")
    val oppositionTypeId: String,

    @SerialName("name")
    val name: String,

    @SerialName("description")
    val description: String? = null,

    @SerialName("measurement_unit")
    val measurementUnit: String,

    /**
     * Passing criteria as JSON
     * Structure: { "male": { "min": 10, "max": null }, "female": { "min": 8, "max": null } }
     */
    @SerialName("passing_criteria")
    val passingCriteria: JsonObject,

    @SerialName("order_index")
    val orderIndex: Int = 0,

    @SerialName("is_eliminatory")
    val isEliminatory: Boolean = false,

    @SerialName("created_at")
    val createdAt: String,

    @SerialName("updated_at")
    val updatedAt: String
)
