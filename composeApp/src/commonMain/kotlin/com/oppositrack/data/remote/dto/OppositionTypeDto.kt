package com.oppositrack.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTO for OppositionType from Supabase
 * Maps to opposition_types table
 */
@Serializable
data class OppositionTypeDto(
    @SerialName("id")
    val id: String,

    @SerialName("name")
    val name: String,

    @SerialName("description")
    val description: String? = null,

    @SerialName("category")
    val category: String,

    @SerialName("image_url")
    val imageUrl: String? = null,

    @SerialName("requirements")
    val requirements: String? = null,

    @SerialName("active")
    val active: Boolean = true,

    @SerialName("created_at")
    val createdAt: String,

    @SerialName("updated_at")
    val updatedAt: String
)
