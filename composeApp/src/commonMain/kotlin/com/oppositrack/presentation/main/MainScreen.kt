package com.oppositrack.presentation.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.UserRole
import com.oppositrack.presentation.calendar.CalendarScreen
import com.oppositrack.presentation.components.AppDialog
import com.oppositrack.presentation.components.AppDialogAction
import com.oppositrack.presentation.components.FormError
import com.oppositrack.presentation.components.FormLink
import com.oppositrack.presentation.components.FormLinkGroup
import com.oppositrack.presentation.components.SkeletonCard
import com.oppositrack.presentation.components.SkeletonCircle
import com.oppositrack.presentation.components.SkeletonText
import com.oppositrack.presentation.components.TwoPaneLayout
import com.oppositrack.presentation.components.shouldUseTwoPane
import com.oppositrack.presentation.home.HomeScreen
import com.oppositrack.presentation.motion.TabTransitionMillis
import com.oppositrack.presentation.motion.motionDurationMillis
import com.oppositrack.presentation.motion.rememberReduceMotionEnabled
import com.oppositrack.presentation.motion.tabSlideDirection
import com.oppositrack.presentation.profile.ProfileScreen
import com.oppositrack.presentation.stats.StatsScreen
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.trainer.clientdetail.ClientDetailScreen
import com.oppositrack.presentation.trainer.clients.TrainerClientsScreen
import com.oppositrack.presentation.trainer.templates.TrainingTemplatesScreen
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.koin.compose.koinInject

/** A partir de este ancho se usa un rail de navegación lateral (tablet, foldable abierto). */
private val RailWidthBreakpoint = 600.dp

/** Ancho máximo de lectura del contenido en pantallas muy anchas. */
private val MaxContentWidth = 900.dp

/**
 * V-05 · en maestro-detalle hay que dejar sitio a dos paneles, así que el
 * contenido puede crecer más que el límite de lectura de una columna.
 */
private val TwoPaneContentMaxWidth = 1200.dp

/** Alto del saludo simulado en el esqueleto de carga. */
private val SkeletonHeadingHeight = 28.dp

/**
 * Main screen with adaptive navigation
 * Shows different content based on user role (CLIENT/TRAINER) and selected tab
 *
 * Features:
 * - CLIENT: 4 tabs (Home, Calendar, Stats, Profile)
 * - TRAINER: 4 tabs (Calendar, Clients, Templates, Profile)
 * - NavigationBar en móvil y NavigationRail en tablet (>= 600 dp)
 * - Dynamic content based on user role
 *
 * @param viewModel MainViewModel
 * @param onNavigateToSelectOpposition Callback to navigate to opposition selection
 * @param onNavigateToCreateTraining Callback to navigate to create training on today (CLIENT).
 *   Se usa desde Inicio y Estadísticas, donde no hay un día elegido.
 * @param onNavigateToCreateTrainingForDate Callback to navigate to create training on the
 *   given day (CLIENT, calendario). Mantiene la fecha que el usuario está viendo.
 * @param onNavigateToCreateTrainingForClient Callback to navigate to create training for client (TRAINER)
 * @param onNavigateToTrainingDetail Callback to navigate to training detail
 * @param onNavigateToTrainerInfo Callback to navigate to trainer info
 * @param onNavigateToManageGroups Callback to navigate to manage groups (TRAINER only)
 * @param onNavigateToClientDetail Callback to navigate to client detail (TRAINER only)
 * @param onNavigateToTrainingHistory Callback to open a client's training history (TRAINER only).
 *   V-05 · lo usa el detalle embebido del maestro-detalle de tablet.
 * @param onNavigateToChat Callback to open a chat with a client (TRAINER only, V-05).
 * @param onNavigateToTrainingPlan Callback to open a client's training plan (TRAINER only, V-05).
 * @param onNavigateToGroupDetail Callback to navigate to group detail (TRAINER only)
 * @param onNavigateToTemplateDetail Callback to navigate to template detail (TRAINER only)
 * @param onNavigateToAssignTemplate Callback to assign a template to clients/groups (TRAINER only)
 * @param onNavigateToSelectTemplate Callback to navigate to template selection for client (TRAINER only)
 */
@Composable
fun MainScreen(
    viewModel: MainViewModel = koinInject(),
    onNavigateToSelectOpposition: (() -> Unit)? = null,
    onNavigateToCreateTraining: (() -> Unit)? = null,
    onNavigateToCreateTrainingForDate: ((LocalDate) -> Unit)? = null,
    onNavigateToCreateTrainingForClient: ((String, String, LocalDateTime) -> Unit)? = null,
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)? = null,
    onNavigateToTrainerInfo: (() -> Unit)? = null,
    onNavigateToManageGroups: (() -> Unit)? = null,
    onNavigateToClientDetail: ((String) -> Unit)? = null,
    onNavigateToTrainingHistory: ((clientId: String) -> Unit)? = null,
    onNavigateToChat: ((clientId: String, clientName: String) -> Unit)? = null,
    onNavigateToTrainingPlan: ((clientId: String) -> Unit)? = null,
    onNavigateToGroupDetail: ((String) -> Unit)? = null,
    onNavigateToTemplateDetail: ((String?) -> Unit)? = null,
    onNavigateToAssignTemplate: ((String) -> Unit)? = null,
    onNavigateToSelectTemplate: ((String?, String?, LocalDateTime) -> Unit)? = null,
    onNavigateToMonthlyCalendar: ((Int, Int) -> Unit)? = null,
    onNavigateToResultHistory: ((String?) -> Unit)? = null,
    onNavigateToNoteDetail: ((String) -> Unit)? = null,
    onNavigateToNotifications: (() -> Unit)? = null,
    onNavigateToEditProfile: (() -> Unit)? = null,
    onNavigateToSettings: (() -> Unit)? = null,
    onNavigateToAchievements: (() -> Unit)? = null,
    onNavigateToCalls: (() -> Unit)? = null,
    // P-07 · solicitudes de ajuste (cliente y entrenador, misma pantalla)
    onNavigateToAdjustmentRequests: (() -> Unit)? = null,
    onNavigateToCreateTrainerTraining: ((LocalDate) -> Unit)? = null,
    onNavigateToCreateTrainerNote: ((LocalDate) -> Unit)? = null,
    onNavigateToRecordResult: ((physicalTestId: String, testName: String, testUnit: String, trainingId: String) -> Unit)? = null,
    onNavigateToTerms: (() -> Unit)? = null,
    onNavigateToPrivacy: (() -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // V-07 · movimiento: si el sistema pide reducir el movimiento, el cambio de
    // pestaña se aplica sin animación (duración 0).
    val reduceMotion = rememberReduceMotionEnabled()
    val tabTransitionMillis = motionDurationMillis(TabTransitionMillis, reduceMotion)

    // V-05 · cliente abierto en el panel derecho de Clientes (solo tablet). Se
    // guarda con rememberSaveable para sobrevivir a rotaciones/fold y se limpia
    // al salir de la pestaña.
    var selectedClientId by rememberSaveable { mutableStateOf<String?>(null) }

    // V-05 · tras desvincular en el panel derecho no hay navegación que refresque
    // la lista: este contador se lo pide al maestro.
    var clientsRefreshToken by remember { mutableStateOf(0) }

    LaunchedEffect(state.selectedTab) {
        if (state.selectedTab != BottomNavTab.CLIENTS) {
            // V-07 · la pestaña saliente sigue compuesta durante la transición:
            // se espera a que termine antes de limpiar el cliente elegido para
            // que el panel derecho no parpadee al estado vacío.
            delay(tabTransitionMillis.toLong())
            selectedClientId = null
        }
    }

    LaunchedEffect(state.invitationMessage) {
        state.invitationMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.onEvent(MainEvent.ClearInvitationMessage)
        }
    }

    // Refresh the unread badge whenever this destination resumes, e.g. after
    // returning from the notifications screen where they were marked read.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshUnreadCount()
    }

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

    val onSelectTab: (BottomNavTab) -> Unit = { tab ->
        viewModel.onEvent(MainEvent.SelectTab(tab))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= RailWidthBreakpoint
        // La decisión se toma con el ancho de la ventana: es la referencia que
        // comparten el calendario y la pestaña de clientes.
        val useTwoPane = shouldUseTwoPane(maxWidth.value)
        val contentMaxWidth = if (useTwoPane) TwoPaneContentMaxWidth else MaxContentWidth

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    MainNavigationBar(
                        tabs = availableTabs,
                        selectedTab = state.selectedTab,
                        unreadNotificationCount = state.unreadNotificationCount,
                        onSelectTab = onSelectTab
                    )
                }
            }
        ) { paddingValues ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                if (useNavigationRail) {
                    MainNavigationRail(
                        tabs = availableTabs,
                        selectedTab = state.selectedTab,
                        unreadNotificationCount = state.unreadNotificationCount,
                        onSelectTab = onSelectTab
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    // En pantallas muy anchas el contenido se centra y no pasa de
                    // un ancho de lectura cómodo; en móvil ocupa todo el ancho.
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxHeight()
                            .widthIn(max = contentMaxWidth)
                            .fillMaxWidth()
                    ) {
                        if (state.isLoading) {
                            MainLoadingSkeleton()
                        } else {
                            // V-07 · el cambio de pestaña entra y sale con un fundido
                            // corto y un deslizamiento horizontal; si el sistema pide
                            // reducir el movimiento, el cambio es instantáneo.
                            AnimatedContent(
                                targetState = state.selectedTab,
                                modifier = Modifier.fillMaxSize(),
                                contentKey = { it },
                                transitionSpec = {
                                    val direction = tabSlideDirection(
                                        fromIndex = availableTabs.indexOf(initialState),
                                        toIndex = availableTabs.indexOf(targetState)
                                    )
                                    if (tabTransitionMillis == 0) {
                                        EnterTransition.None togetherWith ExitTransition.None
                                    } else {
                                        val offsetSpec = tween<IntOffset>(
                                            durationMillis = tabTransitionMillis,
                                            easing = FastOutSlowInEasing
                                        )
                                        val alphaSpec = tween<Float>(
                                            durationMillis = tabTransitionMillis,
                                            easing = FastOutSlowInEasing
                                        )
                                        val enter = slideInHorizontally(offsetSpec) { width ->
                                            if (direction >= 0) width else -width
                                        } + fadeIn(alphaSpec)
                                        val exit = slideOutHorizontally(offsetSpec) { width ->
                                            if (direction >= 0) -width else width
                                        } + fadeOut(alphaSpec)
                                        (enter togetherWith exit).using(SizeTransform(clip = false))
                                    }
                                },
                                label = "mainTabTransition"
                            ) { tab ->
                                when (tab) {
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
                                                onNavigateToRecordResult = onNavigateToRecordResult,
                                                onNavigateToEditProfile = onNavigateToEditProfile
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
                                                // El calendario sí conoce el día elegido; si no se
                                                // ha proporcionado, cae al comportamiento de hoy.
                                                onNavigateToCreateTraining = { date ->
                                                    if (onNavigateToCreateTrainingForDate != null) {
                                                        onNavigateToCreateTrainingForDate.invoke(date)
                                                    } else {
                                                        onNavigateToCreateTraining?.invoke()
                                                    }
                                                },
                                                onNavigateToMonthlyCalendar = onNavigateToMonthlyCalendar,
                                                onNavigateToNoteDetail = onNavigateToNoteDetail,
                                                useTwoPane = useTwoPane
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
                                                onNavigateToCreateTrainerNote = onNavigateToCreateTrainerNote,
                                                useTwoPane = useTwoPane
                                            )
                                            else -> PlaceholderContent("Cargando...")
                                        }
                                    }
                                    BottomNavTab.CLIENTS -> {
                                        // TRAINER only tab
                                        when (state.userRole) {
                                            UserRole.TRAINER -> {
                                                if (useTwoPane) {
                                                    // V-05 · en tablet la lista y el detalle
                                                    // conviven: seleccionar no navega.
                                                    TwoPaneLayout(
                                                        useTwoPane = true,
                                                        master = {
                                                            TrainerClientsScreen(
                                                                onNavigateBack = null,
                                                                onClientClick = { clientId ->
                                                                    selectedClientId = clientId
                                                                },
                                                                onNavigateToAdjustments = onNavigateToAdjustmentRequests,
                                                                selectedClientId = selectedClientId,
                                                                refreshToken = clientsRefreshToken
                                                            )
                                                        },
                                                        detail = {
                                                            val clientId = selectedClientId
                                                            if (clientId == null) {
                                                                SelectClientEmptyState()
                                                            } else {
                                                                ClientDetailScreen(
                                                                    clientId = clientId,
                                                                    embedded = true,
                                                                    // Desvincular (o volver) limpia la
                                                                    // selección sin salir de la pestaña.
                                                                    onNavigateBack = {
                                                                        selectedClientId = null
                                                                        clientsRefreshToken++
                                                                    },
                                                                    onNavigateToTrainingDetail = onNavigateToTrainingDetail,
                                                                    onNavigateToTrainingHistory = onNavigateToTrainingHistory,
                                                                    onNavigateToResultHistory = onNavigateToResultHistory,
                                                                    onNavigateToChat = onNavigateToChat,
                                                                    onNavigateToTrainingPlan = onNavigateToTrainingPlan
                                                                )
                                                            }
                                                        }
                                                    )
                                                } else {
                                                    // Móvil / ventana estrecha: se mantiene la
                                                    // navegación a la ruta de detalle de siempre.
                                                    TrainerClientsScreen(
                                                        onNavigateBack = null,
                                                        onClientClick = { clientId ->
                                                            onNavigateToClientDetail?.invoke(clientId)
                                                        },
                                                        onNavigateToAdjustments = onNavigateToAdjustmentRequests
                                                    )
                                                }
                                            }
                                            else -> PlaceholderContent("No disponible")
                                        }
                                    }
                                    BottomNavTab.TEMPLATES -> {
                                        // TRAINER only tab - Training templates
                                        when (state.userRole) {
                                            UserRole.TRAINER -> TrainingTemplatesScreen(
                                                onNavigateToDetail = { templateId ->
                                                    onNavigateToTemplateDetail?.invoke(templateId)
                                                },
                                                onAssignTemplate = { templateId ->
                                                    onNavigateToAssignTemplate?.invoke(templateId)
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
                                            onLogout = { viewModel.onEvent(MainEvent.Logout) },
                                            onViewTrainer = onNavigateToTrainerInfo,
                                            onManageGroups = onNavigateToManageGroups,
                                            onEditProfile = onNavigateToEditProfile,
                                            onSettings = onNavigateToSettings,
                                            onAchievements = onNavigateToAchievements,
                                            onCalls = onNavigateToCalls,
                                            onAdjustmentRequests = onNavigateToAdjustmentRequests,
                                            onNotifications = {
                                                viewModel.refreshUnreadCount()
                                                onNavigateToNotifications?.invoke()
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Floating notification button — visible only when there are unread notifications.
                        // Se oculta donde taparía acciones de la cabecera o del detalle:
                        // Clientes en tablet (chat/desvincular), Estadísticas (compartir)
                        // y Calendario (selector de mes). El badge de Perfil sigue
                        // mostrando el aviso y da acceso a las notificaciones.
                        val hideNotificationFab =
                            (useTwoPane && state.selectedTab == BottomNavTab.CLIENTS) ||
                                state.selectedTab == BottomNavTab.STATS ||
                                state.selectedTab == BottomNavTab.CALENDAR
                        if (!hideNotificationFab) {
                            NotificationFab(
                                unreadNotificationCount = state.unreadNotificationCount,
                                onClick = {
                                    viewModel.refreshUnreadCount()
                                    onNavigateToNotifications?.invoke()
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = Spacing.lg, end = Spacing.lg)
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.needsLegalConsent) {
        LegalConsentDialog(
            isAccepting = state.isAcceptingLegal,
            errorMessage = state.legalConsentError,
            onAccept = { viewModel.onEvent(MainEvent.AcceptLegalConsent) },
            onNavigateToTerms = onNavigateToTerms,
            onNavigateToPrivacy = onNavigateToPrivacy,
            onLogout = { viewModel.onEvent(MainEvent.Logout) }
        )
    }
}

@Composable
private fun LegalConsentDialog(
    isAccepting: Boolean,
    errorMessage: String?,
    onAccept: () -> Unit,
    onNavigateToTerms: (() -> Unit)?,
    onNavigateToPrivacy: (() -> Unit)?,
    onLogout: () -> Unit
) {
    val links = buildList {
        onNavigateToTerms?.let {
            add(
                FormLink(
                    title = "Términos del servicio",
                    supportingText = "Condiciones de uso de Oppositrack",
                    onClick = it
                )
            )
        }
        onNavigateToPrivacy?.let {
            add(
                FormLink(
                    title = "Política de privacidad",
                    supportingText = "Cómo tratamos tus datos físicos",
                    onClick = it
                )
            )
        }
    }

    AppDialog(
        title = "Términos y privacidad",
        subtitle = "Un último paso antes de empezar a entrenar.",
        icon = Icons.Outlined.Policy,
        onDismissRequest = { /* Obligatorio aceptar o cerrar sesión. */ },
        dismissible = false,
        primaryAction = AppDialogAction(
            label = if (isAccepting) "Aceptando…" else "Acepto y continúo",
            onClick = onAccept,
            enabled = !isAccepting,
            loading = isAccepting
        ),
        secondaryAction = AppDialogAction(
            label = "Cerrar sesión",
            onClick = onLogout,
            enabled = !isAccepting
        )
    ) {
        Text(
            text = "Confirma que has leído y aceptas los términos y la política de " +
                "privacidad, incluido el tratamiento de tus datos físicos para el " +
                "seguimiento de tu entrenamiento.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        FormLinkGroup(links = links)

        errorMessage?.let { FormError(text = it) }
    }
}

/**
 * Barra inferior para móvil. Comparte el contenido de cada tab con el rail.
 */
@Composable
private fun MainNavigationBar(
    tabs: List<BottomNavTab>,
    selectedTab: BottomNavTab,
    unreadNotificationCount: Int,
    onSelectTab: (BottomNavTab) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        windowInsets = WindowInsets.navigationBars
    ) {
        tabs.forEach { tab ->
            NavigationBarItem(
                icon = {
                    TabIcon(tab = tab, unreadNotificationCount = unreadNotificationCount)
                },
                label = { Text(tab.title) },
                selected = selectedTab == tab,
                onClick = { onSelectTab(tab) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

/**
 * Rail lateral para tablet y foldables abiertos. Los insets los aplica el
 * Scaffold, así que el rail no vuelve a consumirlos.
 */
@Composable
private fun MainNavigationRail(
    tabs: List<BottomNavTab>,
    selectedTab: BottomNavTab,
    unreadNotificationCount: Int,
    onSelectTab: (BottomNavTab) -> Unit
) {
    Row(modifier = Modifier.fillMaxHeight()) {
        NavigationRail(
            modifier = Modifier.fillMaxHeight(),
            containerColor = MaterialTheme.colorScheme.surface,
            windowInsets = WindowInsets(0)
        ) {
            tabs.forEach { tab ->
                NavigationRailItem(
                    icon = {
                        TabIcon(tab = tab, unreadNotificationCount = unreadNotificationCount)
                    },
                    label = { Text(tab.title) },
                    selected = selectedTab == tab,
                    onClick = { onSelectTab(tab) },
                    alwaysShowLabel = true,
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
        VerticalDivider(
            modifier = Modifier.fillMaxHeight(),
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

/**
 * Icono de un tab, con el badge de notificaciones en Perfil.
 *
 * La descripción del icono se deja a null porque el label del item ya anuncia
 * el destino: repetirla haría que el lector de pantalla dijera el nombre dos
 * veces.
 */
@Composable
private fun TabIcon(
    tab: BottomNavTab,
    unreadNotificationCount: Int
) {
    val showBadge = tab == BottomNavTab.PROFILE && unreadNotificationCount > 0
    if (showBadge) {
        BadgedBox(
            badge = {
                Badge {
                    Text(text = unreadBadgeText(unreadNotificationCount))
                }
            }
        ) {
            Icon(imageVector = tab.icon, contentDescription = null)
        }
    } else {
        Icon(imageVector = tab.icon, contentDescription = null)
    }
}

private fun unreadBadgeText(unreadCount: Int): String =
    if (unreadCount > 9) "9+" else unreadCount.toString()

/**
 * Botón flotante de notificaciones. Vive en un composable propio para que
 * `AnimatedVisibility` no herede el receptor de fila del layout que lo contiene.
 */
@Composable
private fun NotificationFab(
    unreadNotificationCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = unreadNotificationCount > 0,
        modifier = modifier,
        enter = scaleIn() + fadeIn(),
        exit = scaleOut() + fadeOut()
    ) {
        BadgedBox(
            badge = {
                Badge {
                    Text(text = unreadBadgeText(unreadNotificationCount))
                }
            }
        ) {
            FloatingActionButton(
                onClick = onClick,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = "Ver notificaciones"
                )
            }
        }
    }
}

/**
 * Esqueleto de carga de la pantalla principal: cabecera con avatar y un par de
 * bloques, con el mismo ritmo vertical que el contenido real.
 */
@Composable
private fun MainLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Spacing.lg, vertical = Spacing.lg)
            .semantics { contentDescription = "Cargando" },
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                SkeletonText(widthFraction = 0.5f, height = SkeletonHeadingHeight)
                SkeletonText(widthFraction = 0.35f)
            }
            SkeletonCircle(size = Sizes.touchTarget)
        }
        SkeletonCard(lines = 3)
        SkeletonCard(lines = 2, showHeader = false)
    }
}

/**
 * V-05 · estado vacío del panel derecho del maestro-detalle de Clientes, antes
 * de elegir a nadie. Texto e icono, sin acciones: la lista del maestro es la
 * que invita a seleccionar.
 */
@Composable
private fun SelectClientEmptyState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(Spacing.xxxl),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Icon(
                imageVector = Icons.Rounded.People,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconExtraLarge),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            Text(
                text = "Selecciona un cliente",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Elige un cliente de la lista para ver su información, " +
                    "entrenamientos y estadísticas sin salir de esta pantalla.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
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
    HOME("Inicio", Icons.Rounded.Home),
    CALENDAR("Calendario", Icons.Rounded.CalendarMonth),
    CLIENTS("Clientes", Icons.Rounded.People),
    TEMPLATES("Plantillas", Icons.AutoMirrored.Rounded.LibraryBooks),
    STATS("Estadísticas", Icons.Rounded.BarChart),
    PROFILE("Perfil", Icons.Rounded.Person)
}
