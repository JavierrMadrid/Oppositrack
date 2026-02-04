package com.oppositrack.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.oppositrack.presentation.auth.login.LoginScreen
import com.oppositrack.presentation.auth.login.LoginViewModel
import com.oppositrack.presentation.auth.register.RegisterScreen
import com.oppositrack.presentation.auth.register.RegisterViewModel
import com.oppositrack.presentation.dashboard.ClientDashboardScreen
import com.oppositrack.presentation.dashboard.ClientDashboardViewModel
import com.oppositrack.presentation.home.HomeScreen
import org.koin.compose.viewmodel.koinViewModel

/**
 * Navigation graph for the app
 */
@Composable
fun NavGraph(
    navController: NavHostController,
    startDestination: Screen = Screen.Login
) {
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        // Login Screen
        composable<Screen.Login> {
            val viewModel = koinViewModel<LoginViewModel>()
            val state by viewModel.state.collectAsStateWithLifecycle()

            LaunchedEffect(state.loginSuccess) {
                if (state.loginSuccess) {
                    navController.navigate(Screen.Home) {
                        popUpTo(Screen.Login) { inclusive = true }
                    }
                }
            }

            LoginScreen(
                state = state,
                onEvent = viewModel::onEvent,
                onNavigateToRegister = {
                    navController.navigate(Screen.Register)
                }
            )
        }

        // Register Screen
        composable<Screen.Register> {
            val viewModel = koinViewModel<RegisterViewModel>()
            val state by viewModel.state.collectAsStateWithLifecycle()

            LaunchedEffect(state.registerSuccess) {
                if (state.registerSuccess) {
                    navController.navigate(Screen.Home) {
                        popUpTo(Screen.Login) { inclusive = true }
                    }
                }
            }

            RegisterScreen(
                state = state,
                onEvent = viewModel::onEvent,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // Home Screen
        composable<Screen.Home> {
            HomeScreen(
                onNavigateToProfile = {
                    navController.navigate(Screen.Profile)
                },
                onNavigateToDashboard = {
                    navController.navigate(Screen.ClientDashboard)
                },
                onLogout = {
                    navController.navigate(Screen.Login) {
                        popUpTo(Screen.Home) { inclusive = true }
                    }
                }
            )
        }

        // Client Dashboard Screen
        composable<Screen.ClientDashboard> {
            val viewModel = koinViewModel<ClientDashboardViewModel>()
            val state by viewModel.state.collectAsStateWithLifecycle()

            ClientDashboardScreen(
                state = state,
                onEvent = viewModel::onEvent,
                onNavigateToTrainingDetail = { trainingId ->
                    navController.navigate(Screen.TrainingDetail(trainingId))
                },
                onNavigateToTrainingsList = {
                    navController.navigate(Screen.TrainingsList)
                },
                onNavigateToProgress = {
                    navController.navigate(Screen.Progress)
                },
                onNavigateToRecordResult = {
                    navController.navigate(Screen.RecordResult)
                }
            )
        }

        // Trainings List Screen
        composable<Screen.TrainingsList> {
            // TODO: Implement TrainingsListScreen
        }

        // Profile Screen
        composable<Screen.Profile> {
            // TODO: Implement ProfileScreen
        }

        // Training Detail Screen
        composable<Screen.TrainingDetail> { backStackEntry ->
            // TODO: Implement TrainingDetailScreen
        }

        // Create Training Screen
        composable<Screen.CreateTraining> {
            // TODO: Implement CreateTrainingScreen
        }

        // Record Result Screen
        composable<Screen.RecordResult> {
            // TODO: Implement RecordResultScreen
        }

        // Progress Screen
        composable<Screen.Progress> {
            // TODO: Implement ProgressScreen
        }

        // Groups Screen
        composable<Screen.Groups> {
            // TODO: Implement GroupsScreen
        }
    }
}
