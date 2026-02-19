package com.oppositrack.presentation.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe navigation screens using kotlinx.serialization
 */
sealed interface Screen {
    @Serializable
    data object Login : Screen

    @Serializable
    data object Register : Screen

    @Serializable
    data object Home : Screen

    @Serializable
    data object ClientDashboard : Screen

    @Serializable
    data object Profile : Screen

    @Serializable
    data object SelectOpposition : Screen

    @Serializable
    data object TrainingsList : Screen

    @Serializable
    data class TrainingDetail(
        val trainingId: String,
        val isEditMode: Boolean = false
    ) : Screen

    @Serializable
    data class EditTraining(
        val trainingId: String
    ) : Screen

    @Serializable
    data class EditTestSimulation(
        val trainingId: String
    ) : Screen

    @Serializable
    data object CreateTraining : Screen  // Legacy - redirects to SelectTrainingType

    @Serializable
    data object SelectTrainingType : Screen

    @Serializable
    data class CreateFreeTraining(
        val clientId: String? = null,
        val selectedDate: String? = null
    ) : Screen

    @Serializable
    data class CreateTestSimulation(
        val clientId: String? = null,
        val selectedDate: String? = null
    ) : Screen

    @Serializable
    data class CreateGroupTestSimulation(
        val groupId: String,
        val selectedDate: String? = null
    ) : Screen

    @Serializable
    data class RecordResult(
        val physicalTestId: String,
        val testName: String,
        val testUnit: String,  // TestUnit serialized as string
        val trainingId: String? = null
    ) : Screen

    @Serializable
    data object Progress : Screen

    @Serializable
    data object Groups : Screen

    @Serializable
    data object TrainerInfo : Screen

    @Serializable
    data class ClientDetail(
        val clientId: String
    ) : Screen

    @Serializable
    data class GroupDetail(
        val groupId: String
    ) : Screen

    // Template screens (TRAINER role)
    @Serializable
    data class TemplateList(
        val clientId: String? = null,       // For individual client context
        val groupId: String? = null,        // For group context
        val selectedDate: String? = null    // ISO format - context for creating training from template
    ) : Screen

    @Serializable
    data class TemplateDetail(
        val templateId: String? = null
    ) : Screen

    @Serializable
    data class AssignTemplate(
        val templateId: String
    ) : Screen

    // Create training directly for client or group (TRAINER role)
    @Serializable
    data class CreateTrainingForClient(
        val clientId: String? = null,       // For individual client
        val groupId: String? = null,        // For group (creates for all members)
        val selectedDate: String,           // ISO format
        val templateId: String? = null      // Optional template to base training on
    ) : Screen

    // Main navigation tabs (with BottomBar)
    @Serializable
    data object Main : Screen  // Main container with BottomBar

    @Serializable
    data object HomeTab : Screen  // Home tab in BottomBar

    @Serializable
    data object CalendarTab : Screen  // Calendar tab in BottomBar

    @Serializable
    data object StatsTab : Screen  // Statistics tab in BottomBar

    @Serializable
    data object ProfileTab : Screen  // Profile tab in BottomBar
}
