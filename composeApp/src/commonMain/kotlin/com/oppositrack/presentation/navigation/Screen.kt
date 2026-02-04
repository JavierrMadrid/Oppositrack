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
    data object TrainingsList : Screen

    @Serializable
    data class TrainingDetail(val trainingId: String) : Screen

    @Serializable
    data object CreateTraining : Screen

    @Serializable
    data object RecordResult : Screen

    @Serializable
    data object Progress : Screen

    @Serializable
    data object Groups : Screen
}
