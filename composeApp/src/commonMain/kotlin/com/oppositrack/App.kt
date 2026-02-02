package com.oppositrack

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.navigation.compose.rememberNavController
import com.oppositrack.di.appModules
import com.oppositrack.presentation.navigation.NavGraph
import com.oppositrack.presentation.navigation.Screen
import org.koin.compose.KoinApplication

/**
 * Main App composable
 * Initializes Koin DI and sets up navigation
 */
@Composable
fun App() {
    KoinApplication(application = {
        modules(appModules)
    }) {
        MaterialTheme {
            val navController = rememberNavController()
            NavGraph(
                navController = navController,
                startDestination = Screen.Login
            )
        }
    }
}
