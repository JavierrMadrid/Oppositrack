package com.oppositrack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.oppositrack.core.data.AuthDeepLinkEvents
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
            val deepLinkResult by AuthDeepLinkEvents.result.collectAsStateWithLifecycle()

            LaunchedEffect(deepLinkResult) {
                if (deepLinkResult == true) {
                    navController.navigate(Screen.Main) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                    AuthDeepLinkEvents.consume()
                } else if (deepLinkResult == false) {
                    AuthDeepLinkEvents.consume()
                }
            }

            NavGraph(
                navController = navController,
                startDestination = Screen.Splash
            )
        }
    }
}
