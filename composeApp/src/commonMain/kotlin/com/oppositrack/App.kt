package com.oppositrack

import androidx.compose.runtime.Composable
import androidx.navigation.compose.rememberNavController
import com.oppositrack.di.appModules
import com.oppositrack.presentation.navigation.NavGraph
import com.oppositrack.presentation.navigation.Screen
import com.oppositrack.presentation.theme.OpposiTrackTheme
import org.koin.compose.KoinApplication

/**
 * Main App composable
 * Initializes Koin DI and sets up navigation with OpposiTrack theme
 */
@Composable
fun App() {
    KoinApplication(application = {
        modules(appModules)
    }) {
        OpposiTrackTheme {
            val navController = rememberNavController()
            NavGraph(
                navController = navController,
                startDestination = Screen.Login()
            )
        }
    }
}
