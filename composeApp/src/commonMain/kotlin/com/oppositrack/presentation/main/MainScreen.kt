package com.oppositrack.presentation.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.UserRole
import com.oppositrack.presentation.home.HomeScreen
import com.oppositrack.presentation.calendar.CalendarScreen
import com.oppositrack.presentation.stats.StatsScreen
import com.oppositrack.presentation.profile.ProfileScreen
import com.oppositrack.presentation.trainer.clients.TrainerClientsScreen
import com.oppositrack.presentation.trainer.templates.TrainingTemplatesScreen
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.koin.compose.koinInject

/**
 * Main screen with bottom navigation bar
 * Shows different content based on user role (CLIENT/TRAINER) and selected tab
 *
 * Features:
 * - CLIENT: 4 tabs (Home, Calendar, Stats, Profile)
 * - TRAINER: 4 tabs (Calendar, Clients, Templates, Profile)
 * - Persistent BottomBar
 * - Dynamic content based on user role
 * - Material3 NavigationBar
 *
 * @param viewModel MainViewModel
 * @param onNavigateToSelectOpposition Callback to navigate to opposition selection
 * @param onNavigateToCreateTraining Callback to navigate to create training (CLIENT)
 * @param onNavigateToCreateTrainingForClient Callback to navigate to create training for client (TRAINER)
 * @param onNavigateToTrainingDetail Callback to navigate to training detail
 * @param onNavigateToTrainerInfo Callback to navigate to trainer info
 * @param onNavigateToManageGroups Callback to navigate to manage groups (TRAINER only)
 * @param onNavigateToClientDetail Callback to navigate to client detail (TRAINER only)
 * @param onNavigateToGroupDetail Callback to navigate to group detail (TRAINER only)
 * @param onNavigateToTemplateDetail Callback to navigate to template detail (TRAINER only)
 * @param onNavigateToSelectTemplate Callback to navigate to template selection for client (TRAINER only)
 * @param onLogout Callback when user logs out
 */
@Composable
fun MainScreen(
    viewModel: MainViewModel = koinInject(),
    onNavigateToSelectOpposition: (() -> Unit)? = null,
    onNavigateToCreateTraining: (() -> Unit)? = null,
    onNavigateToCreateTrainingForClient: ((String, String, LocalDateTime) -> Unit)? = null,
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)? = null,
    onNavigateToTrainerInfo: (() -> Unit)? = null,
    onNavigateToManageGroups: (() -> Unit)? = null,
    onNavigateToClientDetail: ((String) -> Unit)? = null,
    onNavigateToGroupDetail: ((String) -> Unit)? = null,
    onNavigateToTemplateDetail: ((String?) -> Unit)? = null,
    onNavigateToSelectTemplate: ((String?, String?, LocalDateTime) -> Unit)? = null,
    onNavigateToMonthlyCalendar: ((Int, Int) -> Unit)? = null,
    onNavigateToResultHistory: ((String?) -> Unit)? = null,
    onNavigateToNoteDetail: ((String) -> Unit)? = null,
    onNavigateToNotifications: (() -> Unit)? = null,
    onNavigateToEditProfile: (() -> Unit)? = null,
    onNavigateToSettings: (() -> Unit)? = null,
    onNavigateToCreateTrainerTraining: ((LocalDate) -> Unit)? = null,
    onNavigateToCreateTrainerNote: ((LocalDate) -> Unit)? = null,
    onNavigateToRecordResult: ((physicalTestId: String, testName: String, testUnit: String, trainingId: String) -> Unit)? = null,
    onLogout: (() -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Get tabs based on user role
    val availableTabs = when (state.userRole) {
        UserRole.TRAINER -> listOf(
            BottomNavTab.CALENDAR,
            BottomNavTab.CLIENTS,
            BottomNavTab.TEMPLATES,
            BottomNavTab.PROFILE
        )
        else -> listOf(
            BottomNavTab.HOME,
            BottomNavTab.CALENDAR,
            BottomNavTab.STATS,
            BottomNavTab.PROFILE
        )
    }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                windowInsets = WindowInsets.navigationBars
            ) {
                availableTabs.forEach { tab ->
                    NavigationBarItem(
                        icon = {
                            if (tab == BottomNavTab.PROFILE && state.unreadNotificationCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge {
                                            Text(
                                                text = if (state.unreadNotificationCount > 9) "9+" else state.unreadNotificationCount.toString()
                                            )
                                        }
                                    }
                                ) {
                                    Icon(tab.icon, contentDescription = tab.title)
                                }
                            } else {
                                Icon(tab.icon, contentDescription = tab.title)
                            }
                        },
                        label = { Text(tab.title) },
                        selected = state.selectedTab == tab,
                        onClick = {
                            viewModel.onEvent(MainEvent.SelectTab(tab))
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (state.isLoading) {
                true -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                false -> {
                    // Render tab content based on selected tab and user role
                    when (state.selectedTab) {
                        BottomNavTab.HOME -> {
                            when (state.userRole) {
                                UserRole.CLIENT -> HomeScreen(
                                    isClient = true,
                                    onNavigateToSelectOpposition = onNavigateToSelectOpposition,
                                    onNavigateToCalendar = {
                                        viewModel.onEvent(MainEvent.SelectTab(BottomNavTab.CALENDAR))
                                    },
                                    onNavigateToStats = {
                                        viewModel.onEvent(MainEvent.SelectTab(BottomNavTab.STATS))
                                    },
                                    onNavigateToCreateTraining = onNavigateToCreateTraining,
                                    onNavigateToTrainingDetail = onNavigateToTrainingDetail,
                                    onNavigateToRecordResult = onNavigateToRecordResult
                                )
                                UserRole.TRAINER -> HomeScreen(isClient = false)
                                else -> PlaceholderContent("Cargando...")
                            }
                        }
                        BottomNavTab.CALENDAR -> {
                            when (state.userRole) {
                                UserRole.CLIENT -> CalendarScreen(
                                    isClient = true,
                                    onNavigateToTrainingDetail = onNavigateToTrainingDetail,
                                    onNavigateToCreateTraining = onNavigateToCreateTraining,
                                    onNavigateToMonthlyCalendar = onNavigateToMonthlyCalendar,
                                    onNavigateToNoteDetail = onNavigateToNoteDetail
                                )
                                UserRole.TRAINER -> CalendarScreen(
                                    isClient = false,
                                    onNavigateToTrainingDetail = onNavigateToTrainingDetail,
                                    onNavigateToCreateTrainingForClient = { clientId, trainingType, selectedDateTime ->
                                        onNavigateToCreateTrainingForClient?.invoke(clientId, trainingType, selectedDateTime)
                                    },
                                    onNavigateToSelectTemplate = { clientId, groupId, selectedDateTime ->
                                        onNavigateToSelectTemplate?.invoke(clientId, groupId, selectedDateTime)
                                    },
                                    onNavigateToMonthlyCalendar = onNavigateToMonthlyCalendar,
                                    onNavigateToNoteDetail = onNavigateToNoteDetail,
                                    onNavigateToCreateTrainerTraining = onNavigateToCreateTrainerTraining,
                                    onNavigateToCreateTrainerNote = onNavigateToCreateTrainerNote
                                )
                                else -> PlaceholderContent("Cargando...")
                            }
                        }
                        BottomNavTab.CLIENTS -> {
                            // TRAINER only tab
                            when (state.userRole) {
                                UserRole.TRAINER -> TrainerClientsScreen(
                                    onNavigateBack = null,
                                    onClientClick = { clientId ->
                                        onNavigateToClientDetail?.invoke(clientId)
                                    }
                                )
                                else -> PlaceholderContent("No disponible")
                            }
                        }
                        BottomNavTab.TEMPLATES -> {
                            // TRAINER only tab - Training templates
                            when (state.userRole) {
                                UserRole.TRAINER -> TrainingTemplatesScreen(
                                    onNavigateToDetail = { templateId ->
                                        onNavigateToTemplateDetail?.invoke(templateId)
                                    }
                                )
                                else -> PlaceholderContent("No disponible")
                            }
                        }
                        BottomNavTab.STATS -> {
                            when (state.userRole) {
                                UserRole.CLIENT -> StatsScreen(
                                    isClient = true,
                                    onNavigateToCreateTraining = onNavigateToCreateTraining,
                                    onNavigateToResultHistory = onNavigateToResultHistory
                                )
                                UserRole.TRAINER -> StatsScreen(isClient = false)
                                else -> PlaceholderContent("Cargando...")
                            }
                        }
                        BottomNavTab.PROFILE -> {
                            ProfileScreen(
                                onSelectOpposition = onNavigateToSelectOpposition,
                                onLogout = onLogout,
                                onViewTrainer = onNavigateToTrainerInfo,
                                onManageGroups = onNavigateToManageGroups,
                                onEditProfile = onNavigateToEditProfile,
                                onSettings = onNavigateToSettings,
                                onNotifications = {
                                    viewModel.refreshUnreadCount()
                                    onNavigateToNotifications?.invoke()
                                }
                            )
                        }
                    }
                }
            }

            // Floating notification button — visible only when there are unread notifications
            AnimatedVisibility(
                visible = state.unreadNotificationCount > 0,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp, end = 16.dp),
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                BadgedBox(
                    badge = {
                        Badge {
                            Text(
                                text = if (state.unreadNotificationCount > 9) "9+"
                                       else state.unreadNotificationCount.toString()
                            )
                        }
                    }
                ) {
                    FloatingActionButton(
                        onClick = {
                            viewModel.refreshUnreadCount()
                            onNavigateToNotifications?.invoke()
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Ver notificaciones"
                        )
                    }
                }
            }
        }
    }
}

/**
 * Placeholder content for screens not yet implemented
 */
@Composable
private fun PlaceholderContent(message: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Bottom navigation tabs enum
 * CLIENT tabs: HOME, CALENDAR, STATS, PROFILE
 * TRAINER tabs: CALENDAR, CLIENTS, TEMPLATES, PROFILE
 */
enum class BottomNavTab(
    val title: String,
    val icon: ImageVector
) {
    HOME("Inicio", Icons.Default.Home),
    CALENDAR("Calendario", Icons.Default.CalendarMonth),
    CLIENTS("Clientes", Icons.Default.People),
    TEMPLATES("Plantillas", Icons.AutoMirrored.Default.LibraryBooks),
    STATS("Estadísticas", Icons.Default.BarChart),
    PROFILE("Perfil", Icons.Default.Person)
}
