package com.oppositrack.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.oppositrack.presentation.achievements.AchievementsScreen
import com.oppositrack.presentation.adjustment.AdjustmentRequestsScreen
import com.oppositrack.presentation.auth.login.LoginScreen
import com.oppositrack.presentation.calls.OppositionCallDetailScreen
import com.oppositrack.presentation.calls.OppositionCallsScreen
import com.oppositrack.presentation.chat.ChatScreen
import com.oppositrack.presentation.auth.login.LoginViewModel
import com.oppositrack.presentation.auth.register.RegisterScreen
import com.oppositrack.presentation.auth.register.RegisterViewModel
import com.oppositrack.presentation.notifications.NotificationsScreen
import com.oppositrack.presentation.notifications.toNavigationScreen
import com.oppositrack.presentation.onboarding.JoinInvitationScreen
import com.oppositrack.presentation.onboarding.OnboardingScreen
import com.oppositrack.presentation.profile.edit.EditProfileScreen
import com.oppositrack.presentation.settings.ChangePasswordScreen
import com.oppositrack.presentation.settings.ContactScreen
import com.oppositrack.presentation.settings.PrivacyScreen
import com.oppositrack.presentation.settings.SettingsScreen
import com.oppositrack.presentation.settings.TermsScreen
import com.oppositrack.presentation.splash.SplashDestination
import com.oppositrack.presentation.splash.SplashScreen
import com.oppositrack.presentation.splash.SplashViewModel
import com.oppositrack.presentation.dashboard.ClientDashboardScreen
import com.oppositrack.presentation.dashboard.ClientDashboardViewModel
import com.oppositrack.presentation.main.MainScreen
import com.oppositrack.presentation.main.MainViewModel
import com.oppositrack.presentation.opposition.SelectOppositionScreen
import com.oppositrack.presentation.opposition.SelectOppositionViewModel
import com.oppositrack.presentation.training.select.SelectTrainingTypeScreen
import com.oppositrack.presentation.training.select.SelectTrainingTypeViewModel
import com.oppositrack.presentation.training.create_free.CreateFreeTrainingScreen
import com.oppositrack.presentation.training.create_free.CreateFreeTrainingViewModel
import com.oppositrack.presentation.training.create_test.CreateGroupTestSimulationScreen
import com.oppositrack.presentation.training.create_test.CreateGroupTestSimulationViewModel
import com.oppositrack.presentation.training.create_test.CreateTestSimulationScreen
import com.oppositrack.presentation.training.create_test.CreateTestSimulationViewModel
import com.oppositrack.presentation.training.create_test.EditTestSimulationScreen
import com.oppositrack.presentation.training.create_test.EditTestSimulationViewModel
import com.oppositrack.presentation.training.full_simulation.CreateFullSimulationScreen
import com.oppositrack.presentation.training.full_simulation.CreateFullSimulationViewModel
import com.oppositrack.presentation.training.full_simulation.FullSimulationSummaryScreen
import com.oppositrack.presentation.training.full_simulation.FullSimulationSummaryViewModel
import com.oppositrack.presentation.training.detail.TrainingDetailScreen
import com.oppositrack.presentation.training.edit.EditTrainingScreen
import com.oppositrack.presentation.group.preview.GroupPreviewScreen
import com.oppositrack.presentation.group.pulse.GroupPulseScreen
import com.oppositrack.presentation.group.preview.GroupPreviewViewModel
import com.oppositrack.presentation.trainer.TrainerInfoScreen
import com.oppositrack.presentation.trainer.clientdetail.ClientDetailScreen
import com.oppositrack.presentation.trainer.plan.TrainingPlanScreen
import com.oppositrack.presentation.trainer.groupdetail.GroupDetailScreen
import com.oppositrack.presentation.trainer.groups.ManageGroupsScreen
import com.oppositrack.presentation.result.RecordResultScreen
import com.oppositrack.presentation.result.RecordResultViewModel
import com.oppositrack.presentation.trainings.TrainingsListScreen
import com.oppositrack.presentation.trainings.TrainingsListViewModel
import com.oppositrack.presentation.calendar.CalendarEvent
import com.oppositrack.presentation.calendar.CalendarViewModel
import com.oppositrack.presentation.calendar.MonthlyCalendarScreen
import com.oppositrack.presentation.note.CreateNoteScreen
import com.oppositrack.presentation.note.NoteDetailScreen
import com.oppositrack.presentation.history.TrainingHistoryScreen
import com.oppositrack.presentation.history.ResultHistoryScreen
import com.oppositrack.presentation.trainer.training.CreateTrainerTrainingScreen
import com.oppositrack.domain.model.TestUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Instant

/**
 * Navigation graph for the app
 */
@Composable
fun NavGraph(
    navController: NavHostController,
    startDestination: Screen = Screen.Splash
) {
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        // Splash / gate de sesión: decide si hay sesión persistida (Main) o no (Login)
        composable<Screen.Splash> {
            val viewModel = koinViewModel<SplashViewModel>()
            val state by viewModel.state.collectAsStateWithLifecycle()

            SplashScreen()

            LaunchedEffect(state.destination) {
                when (state.destination) {
                    SplashDestination.MAIN -> navController.navigate(Screen.Main) {
                        popUpTo(Screen.Splash) { inclusive = true }
                    }
                    SplashDestination.LOGIN -> navController.navigate(Screen.Login) {
                        popUpTo(Screen.Splash) { inclusive = true }
                    }
                    null -> Unit
                }
            }
        }

        // Login Screen
        composable<Screen.Login> {
            val viewModel = koinViewModel<LoginViewModel>()
            val state by viewModel.state.collectAsStateWithLifecycle()

            LaunchedEffect(state.loginSuccess) {
                if (state.loginSuccess) {
                    navController.navigate(Screen.Main) {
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
                    // P-01 · si hay código, primero se aplica la invitación.
                    val next = if (state.registeredWithInvitation) {
                        Screen.JoinInvitation
                    } else {
                        Screen.Onboarding
                    }
                    navController.navigate(next) {
                        popUpTo(Screen.Login) { inclusive = true }
                    }
                }
            }

            RegisterScreen(
                state = state,
                onEvent = viewModel::onEvent,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToTerms = {
                    navController.navigate(Screen.TermsAndConditions)
                },
                onNavigateToPrivacy = {
                    navController.navigate(Screen.Privacy)
                }
            )
        }

        // P-01 · invitación post-registro
        composable<Screen.JoinInvitation> {
            JoinInvitationScreen(
                onFinish = {
                    navController.navigate(Screen.Onboarding) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                }
            )
        }

        // Onboarding de primer registro (F-22)
        composable<Screen.Onboarding> {
            OnboardingScreen(
                onFinish = {
                    navController.navigate(Screen.Main) {
                        popUpTo(Screen.Onboarding) { inclusive = true }
                    }
                },
                onSkip = {
                    navController.navigate(Screen.Main) {
                        popUpTo(Screen.Onboarding) { inclusive = true }
                    }
                }
            )
        }

        // Main Screen with BottomBar (NEW NAVIGATION)
        composable<Screen.Main> {
            val viewModel = koinViewModel<MainViewModel>()
            val mainState by viewModel.state.collectAsStateWithLifecycle()

            LaunchedEffect(mainState.navigateToLogin) {
                if (mainState.navigateToLogin) {
                    navController.navigate(Screen.Login) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            }

            // Observe date selected from MonthlyCalendarScreen and forward it to CalendarViewModel
            val calendarViewModel = koinViewModel<CalendarViewModel>()
            val trainerCalendarViewModel = koinViewModel<com.oppositrack.presentation.trainer.calendar.TrainerCalendarViewModel>()
            val savedStateHandle = it.savedStateHandle
            LaunchedEffect(Unit) {
                savedStateHandle.getStateFlow("calendar_selected_date", null as String?).collect { dateStr ->
                    if (dateStr != null) {
                        val date = LocalDate.parse(dateStr)
                        calendarViewModel.onEvent(CalendarEvent.SelectDate(date))
                        trainerCalendarViewModel.onEvent(
                            com.oppositrack.presentation.trainer.calendar.TrainerCalendarEvent.SelectDate(date)
                        )
                        savedStateHandle.remove<String>("calendar_selected_date")
                    }
                }
            }

            MainScreen(
                viewModel = viewModel,
                onNavigateToSelectOpposition = {
                    navController.navigate(Screen.SelectOpposition)
                },
                // Sin fecha: desde Inicio se abre el formulario en el día de hoy.
                onNavigateToCreateTraining = {
                    navController.navigate(Screen.SelectTrainingType())
                },
                // Con fecha: desde el calendario del cliente se conserva el día elegido.
                onNavigateToCreateTrainingForDate = { selectedDate ->
                    val instant = selectedDate
                        .atTime(12, 0)
                        .toInstant(TimeZone.currentSystemDefault())
                        .toString()
                    navController.navigate(Screen.SelectTrainingType(selectedDate = instant))
                },
                onNavigateToCreateTrainingForClient = { clientId, _, selectedDateTime ->
                    // Convert LocalDateTime to Instant with selected time
                    val instant = selectedDateTime.toInstant(TimeZone.currentSystemDefault())
                    val dateString = instant.toString()

                    // Navigate to unified training creation screen (uses template screen in TRAINING mode)
                    navController.navigate(
                        Screen.CreateTrainingForClient(
                            clientId = clientId,
                            groupId = null,
                            selectedDate = dateString,
                            templateId = null
                        )
                    )
                },
                onNavigateToTrainingDetail = { trainingId, isEditMode ->
                    navController.navigate(Screen.TrainingDetail(trainingId, isEditMode))
                },
                onNavigateToTrainerInfo = {
                    navController.navigate(Screen.TrainerInfo)
                },
                onNavigateToManageGroups = {
                    navController.navigate(Screen.Groups)
                },
                onNavigateToClientDetail = { clientId ->
                    navController.navigate(Screen.ClientDetail(clientId))
                },
                // V-05 · callbacks que usa el detalle embebido del maestro-detalle
                // de tablet; en móvil el detalle sigue siendo su propia ruta.
                onNavigateToTrainingHistory = { clientId ->
                    navController.navigate(Screen.TrainingHistory(clientId))
                },
                onNavigateToChat = { chatClientId, clientName ->
                    navController.navigate(Screen.Chat(chatClientId, clientName))
                },
                onNavigateToTrainingPlan = { planClientId ->
                    navController.navigate(Screen.TrainingPlan(planClientId))
                },
                onNavigateToGroupDetail = { groupId ->
                    navController.navigate(Screen.GroupDetail(groupId))
                },
                onNavigateToTemplateDetail = { templateId ->
                    navController.navigate(Screen.TemplateDetail(templateId))
                },
                onNavigateToAssignTemplate = { templateId ->
                    navController.navigate(Screen.AssignTemplate(templateId))
                },
                onNavigateToSelectTemplate = { clientId, groupId, selectedDateTime ->
                    // Convert LocalDateTime to ISO string with selected time
                    val instant = selectedDateTime.toInstant(TimeZone.currentSystemDefault())
                    val dateString = instant.toString()

                    navController.navigate(Screen.TemplateList(clientId, groupId, dateString))
                },
                onNavigateToMonthlyCalendar = { year, month ->
                    if (mainState.userRole == com.oppositrack.domain.model.UserRole.TRAINER) {
                        navController.navigate(Screen.TrainerMonthlyCalendar(year, month))
                    } else {
                        navController.navigate(Screen.MonthlyCalendar(year, month))
                    }
                },
                onNavigateToResultHistory = { clientId ->
                    navController.navigate(Screen.ResultHistory(clientId))
                },
                onNavigateToNoteDetail = { trainingId ->
                    navController.navigate(Screen.NoteDetail(trainingId))
                },
                onNavigateToNotifications = {
                    navController.navigate(Screen.Notifications)
                },
                onNavigateToEditProfile = {
                    navController.navigate(Screen.EditProfile)
                },
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings)
                },
                onNavigateToAchievements = {
                    navController.navigate(Screen.Achievements)
                },
                onNavigateToCalls = {
                    navController.navigate(Screen.OppositionCalls)
                },
                onNavigateToAdjustmentRequests = {
                    navController.navigate(Screen.AdjustmentRequests)
                },
                onNavigateToCreateTrainerTraining = { localDate: LocalDate ->
                    navController.navigate(Screen.CreateTrainerTraining(localDate.toString()))
                },
                onNavigateToCreateTrainerNote = { localDate: LocalDate ->
                    navController.navigate(Screen.CreateNote(localDate.toString()))
                },
                onNavigateToTerms = {
                    navController.navigate(Screen.TermsAndConditions)
                },
                onNavigateToPrivacy = {
                    navController.navigate(Screen.Privacy)
                },
                onNavigateToRecordResult = { physicalTestId, testName, testUnit, trainingId ->
                    navController.navigate(
                        Screen.RecordResult(
                            physicalTestId = physicalTestId,
                            testName = testName,
                            testUnit = testUnit,
                            trainingId = trainingId
                        )
                    )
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
                onNavigateToTrainingDetail = { trainingId, isEditMode ->
                    navController.navigate(Screen.TrainingDetail(trainingId, isEditMode))
                },
                onNavigateToTrainingsList = {
                    navController.navigate(Screen.TrainingsList)
                },
                onNavigateToProgress = {
                    navController.navigate(Screen.Progress)
                },
                onNavigateToRecordResult = {
                    // TODO: Implement physical test selector dialog before navigating
                    // navController.navigate(Screen.RecordResult(...))
                    // For now, this navigation is disabled until we add a selector
                }
            )
        }

        // Trainings List Screen
        composable<Screen.TrainingsList> {
            val viewModel = koinViewModel<TrainingsListViewModel>()

            TrainingsListScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToTrainingDetail = { trainingId, isEditMode ->
                    navController.navigate(Screen.TrainingDetail(trainingId, isEditMode))
                },
                onNavigateToCreateTraining = {
                    navController.navigate(Screen.SelectTrainingType())
                },
                viewModel = viewModel
            )
        }

        // Profile Screen
        // NOTE: ProfileScreen is now embedded in MainScreen as a BottomNavBar tab
        // This route is kept for backwards compatibility but redirects to Main
        composable<Screen.Profile> {
            LaunchedEffect(Unit) {
                navController.navigate(Screen.Main) {
                    popUpTo(Screen.Profile) { inclusive = true }
                }
            }
        }

        // Logros del cliente (F-23)
        composable<Screen.Achievements> {
            AchievementsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Calendario de convocatorias (F-05)
        composable<Screen.OppositionCalls> {
            OppositionCallsScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenCall = { callId ->
                    navController.navigate(Screen.OppositionCallDetail(callId))
                }
            )
        }

        // Detalle de convocatoria y baremo (P-13)
        composable<Screen.OppositionCallDetail> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.OppositionCallDetail>()
            OppositionCallDetailScreen(
                callId = args.callId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Select Opposition Screen
        composable<Screen.SelectOpposition> {
            val viewModel = koinViewModel<SelectOppositionViewModel>()
            SelectOppositionScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // Training Detail Screen
        composable<Screen.TrainingDetail> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.TrainingDetail>()
            TrainingDetailScreen(
                trainingId = args.trainingId,
                isEditMode = args.isEditMode,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToEdit = {
                    navController.navigate(Screen.EditTraining(args.trainingId))
                },
                onNavigateToEditSimulation = {
                    navController.navigate(Screen.EditTestSimulation(args.trainingId))
                },
                onNavigateToRecordResult = { physicalTestId, testName, testUnit, trainingId ->
                    navController.navigate(
                        Screen.RecordResult(
                            physicalTestId = physicalTestId,
                            testName = testName,
                            testUnit = testUnit,
                            trainingId = trainingId
                        )
                    )
                },
                // F-14: open the detail of the duplicated training
                onNavigateToTrainingDetail = { newTrainingId ->
                    navController.navigate(Screen.TrainingDetail(newTrainingId, false))
                },
                // F-03/F-04: open the global summary of the simulation this test belongs to
                onNavigateToFullSimulationSummary = { groupId, clientId ->
                    navController.navigate(Screen.FullSimulationSummary(groupId, clientId))
                }
            )
        }

        // Edit Training Screen
        composable<Screen.EditTraining> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.EditTraining>()
            EditTrainingScreen(
                trainingId = args.trainingId,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // Create Training Screen (Legacy - redirects to SelectTrainingType)
        composable<Screen.CreateTraining> {
            LaunchedEffect(Unit) {
                navController.navigate(Screen.SelectTrainingType()) {
                    popUpTo(Screen.CreateTraining) { inclusive = true }
                }
            }
        }

        // Select Training Type Screen
        composable<Screen.SelectTrainingType> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.SelectTrainingType>()
            val viewModel = koinViewModel<SelectTrainingTypeViewModel>()
            SelectTrainingTypeScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                // La fecha elegida en el calendario se propaga a cada formulario.
                onNavigateToCreateFree = {
                    navController.navigate(Screen.CreateFreeTraining(selectedDate = args.selectedDate))
                },
                onNavigateToCreateTestSimulation = {
                    navController.navigate(Screen.CreateTestSimulation(selectedDate = args.selectedDate))
                },
                onNavigateToCreateFullSimulation = {
                    navController.navigate(Screen.CreateFullSimulation(selectedDate = args.selectedDate))
                },
                onNavigateToSelectOpposition = {
                    navController.navigate(Screen.SelectOpposition)
                },
                onNavigateToCreateNote = {
                    navController.navigate(Screen.CreateNote(selectedDate = args.selectedDate))
                }
            )
        }

        // Create Free Training Screen
        composable<Screen.CreateFreeTraining> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.CreateFreeTraining>()
            val viewModel = koinViewModel<CreateFreeTrainingViewModel>(
                parameters = { org.koin.core.parameter.parametersOf(args.clientId, args.selectedDate) }
            )
            CreateFreeTrainingScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onTrainingCreated = { _ ->
                    // Pop back stack to main screen
                    navController.popBackStack(Screen.Main, inclusive = false)
                }
            )
        }

        // Create Test Simulation Screen
        composable<Screen.CreateTestSimulation> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.CreateTestSimulation>()
            val viewModel = koinViewModel<CreateTestSimulationViewModel>(
                parameters = { org.koin.core.parameter.parametersOf(args.clientId, args.selectedDate) }
            )
            CreateTestSimulationScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onTrainingCreated = { _ ->
                    // Pop back stack to main screen
                    navController.popBackStack(Screen.Main, inclusive = false)
                }
            )
        }

        // Create Full Simulation Screen (F-03)
        composable<Screen.CreateFullSimulation> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.CreateFullSimulation>()
            val viewModel = koinViewModel<CreateFullSimulationViewModel>(
                parameters = { org.koin.core.parameter.parametersOf(args.selectedDate) }
            )
            CreateFullSimulationScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToSelectOpposition = {
                    navController.navigate(Screen.SelectOpposition)
                },
                onSimulationCreated = { groupId, clientId ->
                    // El formulario y el selector de tipo ya no aportan: al resumen se va
                    // directamente y "atrás" devuelve al calendario/inicio.
                    navController.navigate(Screen.FullSimulationSummary(groupId, clientId)) {
                        // Con argumentos la ruta ya no es un object: hay que
                        // referirse a la clase para limpiar el back stack.
                        popUpTo<Screen.SelectTrainingType> { inclusive = true }
                    }
                }
            )
        }

        // Full Simulation Summary Screen (F-04)
        composable<Screen.FullSimulationSummary> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.FullSimulationSummary>()
            val viewModel = koinViewModel<FullSimulationSummaryViewModel>(
                parameters = {
                    org.koin.core.parameter.parametersOf(args.clientId, args.groupId)
                }
            )
            FullSimulationSummaryScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToTrainingDetail = { trainingId ->
                    navController.navigate(Screen.TrainingDetail(trainingId, false))
                }
            )
        }

        // Create Group Test Simulation Screen
        composable<Screen.CreateGroupTestSimulation> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.CreateGroupTestSimulation>()
            val viewModel = koinViewModel<CreateGroupTestSimulationViewModel>(
                parameters = { org.koin.core.parameter.parametersOf(args.groupId, args.selectedDate) }
            )
            CreateGroupTestSimulationScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onTrainingCreated = { _ ->
                    navController.popBackStack(Screen.Main, inclusive = false)
                }
            )
        }

        // Edit Test Simulation Screen
        composable<Screen.EditTestSimulation> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.EditTestSimulation>()
            val viewModel = koinViewModel<EditTestSimulationViewModel>(
                parameters = { org.koin.core.parameter.parametersOf(args.trainingId) }
            )
            EditTestSimulationScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onTrainingSaved = {
                    navController.popBackStack()
                }
            )
        }

        // Record Result Screen
        composable<Screen.RecordResult> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.RecordResult>()
            val testUnit = TestUnit.valueOf(args.testUnit)

            val viewModel = koinViewModel<RecordResultViewModel>(
                parameters = {
                    org.koin.core.parameter.parametersOf(
                        args.physicalTestId,
                        args.testName,
                        testUnit,
                        args.trainingId
                    )
                }
            )
            val state by viewModel.state.collectAsStateWithLifecycle()

            RecordResultScreen(
                state = state,
                onEvent = viewModel::onEvent,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // Progress Screen
        composable<Screen.Progress> {
            // TODO: Implement ProgressScreen
        }

        // Groups Screen (Manage Groups for Trainers)
        composable<Screen.Groups> {
            ManageGroupsScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onGroupClick = { groupId ->
                    navController.navigate(Screen.GroupDetail(groupId))
                }
            )
        }

        // Trainer Info Screen
        composable<Screen.TrainerInfo> {
            TrainerInfoScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToGroupPreview = { invitationCode ->
                    navController.navigate(Screen.GroupPreview(invitationCode))
                },
                onNavigateToChat = { trainerId, trainerName ->
                    navController.navigate(Screen.Chat(trainerId, trainerName))
                },
                onNavigateToGroupPulse = { groupId ->
                    navController.navigate(Screen.GroupPulse(groupId))
                }
            )
        }

        // P-18 · pulso del grupo (cliente): participación, reto y mensaje fijado
        composable<Screen.GroupPulse> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.GroupPulse>()
            GroupPulseScreen(
                groupId = args.groupId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Chat entrenador-cliente (F-16)
        composable<Screen.Chat> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.Chat>()
            ChatScreen(
                otherUserId = args.otherUserId,
                otherUserName = args.otherUserName,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Group Preview Screen (CLIENT role — preview before joining via invitation code)
        composable<Screen.GroupPreview> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.GroupPreview>()
            val viewModel = koinViewModel<GroupPreviewViewModel>(
                parameters = { org.koin.core.parameter.parametersOf(args.invitationCode) }
            )
            GroupPreviewScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onJoined = { navController.popBackStack() }
            )
        }

        // Client Detail Screen
        composable<Screen.ClientDetail> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.ClientDetail>()
            ClientDetailScreen(
                clientId = args.clientId,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToTrainingDetail = { trainingId, isEditMode ->
                    navController.navigate(Screen.TrainingDetail(trainingId, isEditMode))
                },
                onNavigateToTrainingHistory = { clientId ->
                    navController.navigate(Screen.TrainingHistory(clientId))
                },
                onNavigateToResultHistory = { clientId ->
                    navController.navigate(Screen.ResultHistory(clientId))
                },
                onNavigateToChat = { chatClientId, clientName ->
                    navController.navigate(Screen.Chat(chatClientId, clientName))
                },
                // P-09 · editor del plan de entrenamiento
                onNavigateToTrainingPlan = { planClientId ->
                    navController.navigate(Screen.TrainingPlan(planClientId))
                }
            )
        }

        // P-09 · editor del plan de entrenamiento (entrenador)
        composable<Screen.TrainingPlan> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.TrainingPlan>()
            TrainingPlanScreen(
                clientId = args.clientId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Group Detail Screen
        composable<Screen.GroupDetail> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.GroupDetail>()
            GroupDetailScreen(
                groupId = args.groupId,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToGroupSimulation = { groupId ->
                    navController.navigate(Screen.CreateGroupTestSimulation(groupId = groupId))
                }
            )
        }

        // Template List Screen (TRAINER)
        composable<Screen.TemplateList> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.TemplateList>()
            val viewModel = koinViewModel<com.oppositrack.presentation.template.list.TemplateListViewModel>()

            com.oppositrack.presentation.template.list.TemplateListScreen(
                viewModel = viewModel,
                onNavigateToCreateTemplate = {
                    navController.navigate(Screen.TemplateDetail(null))
                },
                onNavigateToTemplateDetail = { templateId ->
                    // If we have client or group context, navigate to edit training (based on template)
                    // Otherwise, just view/edit the template itself
                    if ((args.clientId != null || args.groupId != null) && args.selectedDate != null) {
                        navController.navigate(
                            Screen.CreateTrainingForClient(
                                clientId = args.clientId,
                                groupId = args.groupId,
                                selectedDate = args.selectedDate,
                                templateId = templateId
                            )
                        )
                    } else {
                        navController.navigate(Screen.TemplateDetail(templateId))
                    }
                },
                onNavigateToAssignTemplate = { templateId ->
                    navController.navigate(Screen.AssignTemplate(templateId))
                },
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // Template Detail Screen (TRAINER) - Create/Edit Template
        composable<Screen.TemplateDetail> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.TemplateDetail>()
            val viewModel = koinViewModel<com.oppositrack.presentation.trainer.templates.detail.TemplateDetailViewModel>(
                parameters = {
                    org.koin.core.parameter.parametersOf(
                        args.templateId,
                        com.oppositrack.presentation.trainer.templates.detail.DetailMode.TEMPLATE,
                        null,  // clientId
                        null,  // groupId
                        null   // scheduledDate
                    )
                }
            )
            com.oppositrack.presentation.trainer.templates.detail.TemplateDetailScreen(
                templateId = args.templateId,
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onAssignTemplate = { templateId ->
                    navController.navigate(Screen.AssignTemplate(templateId))
                }
            )
        }

        // Assign Template Screen (TRAINER)
        composable<Screen.AssignTemplate> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.AssignTemplate>()
            val viewModel = koinViewModel<com.oppositrack.presentation.template.assign.AssignTemplateViewModel>(
                parameters = { org.koin.core.parameter.parametersOf(args.templateId) }
            )
            com.oppositrack.presentation.template.assign.AssignTemplateScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onAssignmentSuccess = {
                    navController.popBackStack()
                }
            )
        }

        // Create Training Directly for Client or Group (TRAINER)
        // Uses the template screen in TRAINING mode
        // Can optionally load a template as base (templateId)
        // Supports both individual clients and groups (creates for all members)
        composable<Screen.CreateTrainingForClient> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.CreateTrainingForClient>()
            val scheduledDate = Instant.parse(args.selectedDate)
            val viewModel = koinViewModel<com.oppositrack.presentation.trainer.templates.detail.TemplateDetailViewModel>(
                parameters = {
                    org.koin.core.parameter.parametersOf(
                        args.templateId,  // templateId (can be null for blank training)
                        com.oppositrack.presentation.trainer.templates.detail.DetailMode.TRAINING,
                        args.clientId,    // clientId (for individual client)
                        args.groupId,     // groupId (for group - creates for all members)
                        scheduledDate
                    )
                }
            )
            com.oppositrack.presentation.trainer.templates.detail.TemplateDetailScreen(
                templateId = args.templateId,
                viewModel = viewModel,
                onNavigateBack = {
                    // For training creation, navigate back to calendar (Main screen)
                    // Clear back stack up to Main to avoid going through template list
                    navController.navigate(Screen.Main) {
                        popUpTo(Screen.Main) {
                            inclusive = false
                        }
                    }
                }
            )
        }

        // Monthly Calendar Screen (CLIENT role — full-screen month grid)
        composable<Screen.MonthlyCalendar> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.MonthlyCalendar>()
            MonthlyCalendarScreen(
                year = args.year,
                month = args.month,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onDaySelected = { localDate ->
                    // Store the selected date in the Main screen's savedStateHandle so
                    // CalendarViewModel can pick it up when we return to the calendar tab.
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set("calendar_selected_date", localDate.toString())
                    navController.popBackStack()
                }
            )
        }

        // Trainer Monthly Calendar Screen
        composable<Screen.TrainerMonthlyCalendar> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.TrainerMonthlyCalendar>()
            val trainerMonthlyVM = koinViewModel<com.oppositrack.presentation.trainer.calendar.TrainerMonthlyCalendarViewModel>(
                parameters = { org.koin.core.parameter.parametersOf(args.year, args.month) }
            )
            MonthlyCalendarScreen(
                year = args.year,
                month = args.month,
                onNavigateBack = { navController.popBackStack() },
                onDaySelected = { localDate ->
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set("calendar_selected_date", localDate.toString())
                    navController.popBackStack()
                },
                viewModel = trainerMonthlyVM
            )
        }

        // Create Note Screen
        composable<Screen.CreateNote> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.CreateNote>()
            CreateNoteScreen(
                selectedDate = args.selectedDate,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNoteSaved = {
                    navController.popBackStack(Screen.Main, inclusive = false)
                }
            )
        }

        // Note Detail Screen (view / edit an existing NOTE-type entry)
        composable<Screen.NoteDetail> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.NoteDetail>()
            NoteDetailScreen(
                trainingId = args.trainingId,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // Training History Screen (TRAINER view of a specific client's trainings)
        composable<Screen.TrainingHistory> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.TrainingHistory>()
            TrainingHistoryScreen(
                clientId = args.clientId,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToTrainingDetail = { trainingId, isEditMode ->
                    navController.navigate(Screen.TrainingDetail(trainingId, isEditMode))
                }
            )
        }

        // Result History Screen (paginated test results for a client)
        composable<Screen.ResultHistory> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.ResultHistory>()
            ResultHistoryScreen(
                clientId = args.clientId,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // P-07 · solicitudes de ajuste (cola del entrenador o historial del cliente)
        composable<Screen.AdjustmentRequests> {
            AdjustmentRequestsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Notifications Screen
        composable<Screen.Notifications> {
            NotificationsScreen(
                onBack = { navController.popBackStack() },
                onNotificationClick = { notification ->
                    notification.toNavigationScreen()?.let { destination ->
                        navController.navigate(destination)
                    }
                }
            )
        }

        // Edit Profile Screen
        composable<Screen.EditProfile> {
            EditProfileScreen(
                onBack = { navController.popBackStack() }
            )
        }

        // Settings Screen
        composable<Screen.Settings> {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToChangePassword = { navController.navigate(Screen.ChangePassword) },
                onNavigateToTerms = { navController.navigate(Screen.TermsAndConditions) },
                onNavigateToPrivacy = { navController.navigate(Screen.Privacy) },
                onNavigateToContact = { navController.navigate(Screen.Contact) },
                onAccountDeleted = {
                    navController.navigate(Screen.Login) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                }
            )
        }

        // Change Password Screen
        composable<Screen.ChangePassword> {
            ChangePasswordScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Terms and Conditions Screen
        composable<Screen.TermsAndConditions> {
            TermsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToPrivacy = { navController.navigate(Screen.Privacy) }
            )
        }

        // Política de privacidad (RGPD)
        composable<Screen.Privacy> {
            PrivacyScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Contact Screen
        composable<Screen.Contact> {
            ContactScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Create Trainer Training Screen (TRAINER role — replaces AlertDialog in calendar)
        composable<Screen.CreateTrainerTraining> { backStackEntry ->
            val args = backStackEntry.toRoute<Screen.CreateTrainerTraining>()
            val selectedDate = LocalDate.parse(args.selectedDate)

            // Obtain trainer state from TrainerCalendarViewModel (already in scope)
            val trainerCalendarViewModel = koinViewModel<com.oppositrack.presentation.trainer.calendar.TrainerCalendarViewModel>()
            val trainerCalendarState by trainerCalendarViewModel.state.collectAsStateWithLifecycle()

            CreateTrainerTrainingScreen(
                selectedDate = selectedDate,
                clients = trainerCalendarState.availableClients,
                groups = trainerCalendarState.availableGroups,
                emptyGroupIds = trainerCalendarState.emptyGroupIds,
                onNavigateBack = { navController.popBackStack() },
                onTemplateSelected = { clientId ->
                    val dateString = selectedDate.atTime(12, 0)
                        .toInstant(TimeZone.currentSystemDefault()).toString()
                    navController.navigate(Screen.TemplateList(clientId = clientId, groupId = null, selectedDate = dateString))
                },
                onGroupTemplateSelected = { groupId ->
                    val dateString = selectedDate.atTime(12, 0)
                        .toInstant(TimeZone.currentSystemDefault()).toString()
                    navController.navigate(Screen.TemplateList(clientId = null, groupId = groupId, selectedDate = dateString))
                },
                onBlankSelected = { clientId ->
                    val dateString = selectedDate.atTime(12, 0)
                        .toInstant(TimeZone.currentSystemDefault()).toString()
                    navController.navigate(Screen.CreateTrainingForClient(clientId = clientId, groupId = null, selectedDate = dateString, templateId = null))
                },
                onGroupBlankSelected = { groupId ->
                    val dateString = selectedDate.atTime(12, 0)
                        .toInstant(TimeZone.currentSystemDefault()).toString()
                    navController.navigate(Screen.CreateTrainingForClient(clientId = null, groupId = groupId, selectedDate = dateString, templateId = null))
                },
                onTestSimulationSelected = { clientId ->
                    val dateString = selectedDate.atTime(12, 0)
                        .toInstant(TimeZone.currentSystemDefault()).toString()
                    navController.navigate(Screen.CreateTestSimulation(clientId = clientId, selectedDate = dateString))
                },
                onGroupTestSimulationSelected = { groupId ->
                    val dateString = selectedDate.atTime(12, 0)
                        .toInstant(TimeZone.currentSystemDefault()).toString()
                    navController.navigate(Screen.CreateGroupTestSimulation(groupId = groupId, selectedDate = dateString))
                }
            )
        }
    }
}
