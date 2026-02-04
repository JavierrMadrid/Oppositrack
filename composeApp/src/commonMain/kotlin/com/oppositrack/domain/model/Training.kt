package com.oppositrack.domain.model

import kotlin.time.Instant
import kotlinx.serialization.Serializable

/**
 * Represents a scheduled training session
 */
@Serializable
data class Training(
    val id: String,
    val clientId: String,
    val trainerId: String? = null,  // Null if self-managed by client
    val groupId: String? = null,
    val title: String,
    val description: String? = null,
    val scheduledDate: Instant,
    val status: TrainingStatus,
    val exercises: List<TrainingExercise>,
    val comments: List<Comment> = emptyList(),
    val attachments: List<Attachment> = emptyList(),
    val createdAt: Instant,
    val updatedAt: Instant,
    val completedAt: Instant? = null
) {
    val isCompleted: Boolean
        get() = status == TrainingStatus.COMPLETED

    val isMissed: Boolean
        get() = status == TrainingStatus.MISSED

    val canBeEdited: Boolean
        get() = status == TrainingStatus.SCHEDULED || status == TrainingStatus.IN_PROGRESS
}

@Serializable
enum class TrainingStatus {
    SCHEDULED,
    IN_PROGRESS,
    COMPLETED,
    MISSED,
    CANCELLED
}

/**
 * Individual exercise within a training session
 */
@Serializable
data class TrainingExercise(
    val id: String,
    val trainingId: String,
    val physicalTestId: String,  // References PhysicalTest
    val targetValue: Double? = null,
    val sets: Int? = null,
    val repetitions: Int? = null,
    val notes: String? = null,
    val orderIndex: Int = 0
)

/**
 * Comment on a training session
 */
@Serializable
data class Comment(
    val id: String,
    val trainingId: String,
    val authorId: String,
    val authorName: String,
    val content: String,
    val createdAt: Instant
)

/**
 * File attachment (images, videos, PDFs)
 */
@Serializable
data class Attachment(
    val id: String,
    val trainingId: String? = null,
    val testResultId: String? = null,
    val uploadedBy: String,
    val fileName: String,
    val fileUrl: String,
    val fileType: AttachmentType,
    val fileSize: Long? = null,  // en bytes
    val mimeType: String? = null,
    val createdAt: Instant
)

@Serializable
enum class AttachmentType {
    IMAGE,
    VIDEO,
    PDF,
    OTHER
}
