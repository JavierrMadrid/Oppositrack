package com.oppositrack.presentation.trainer.clientdetail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.components.TrainingCard
import com.oppositrack.presentation.components.TrainingStatsSection
import com.oppositrack.presentation.home.TrainingStatsFilter
import com.oppositrack.presentation.pinned.GroupPinnedInfoCard
import com.oppositrack.presentation.pinned.PinMessageDialog
import com.oppositrack.presentation.pinned.TrainerPinnedMessageCard
import com.oppositrack.presentation.pinned.UnpinPinnedMessageDialog
import com.oppositrack.presentation.stats.EmptyStateContent
import com.oppositrack.presentation.stats.StatsContent
import com.oppositrack.presentation.stats.StatsErrorContent
import com.oppositrack.presentation.stats.StatsViewModel
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.trainer.plan.GeneratePlanDialog
import com.oppositrack.presentation.trainer.plan.TrainingPlanSummaryCard
import com.oppositrack.presentation.util.clientDetailViewModelKey
import com.oppositrack.presentation.util.clientStatsViewModelKey
import com.oppositrack.presentation.util.formatReviewDate
import com.oppositrack.presentation.util.formatReviewWeekLabel
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock

/**
 * Client Detail screen for TRAINER role
 *
 * Shows complete information about a client with 3 tabs:
 * - Info: Personal data, groups, opposition, recent trainings
 * - Payments: Placeholder for future payment management
 * - Stats: Client's statistics (reuses StatsScreen)
 *
 * @param embedded V-05 · cuando es true el detalle se muestra en el panel derecho
 *   del maestro-detalle de tablet: no pinta la flecha de volver ni vuelve a
 *   aplicar los insets del sistema (los gestiona el Scaffold de MainScreen).
 */
@Composable
fun ClientDetailScreen(
    clientId: String,
    embedded: Boolean = false,
    onNavigateBack: (() -> Unit)? = null,
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)? = null,
    onNavigateToTrainingHistory: ((clientId: String) -> Unit)? = null,
    onNavigateToResultHistory: ((clientId: String?) -> Unit)? = null,
    onNavigateToChat: ((clientId: String, clientName: String) -> Unit)? = null,
    // P-09 · abre el editor del plan del cliente
    onNavigateToTrainingPlan: ((clientId: String) -> Unit)? = null
) {
    // V-05 · el detalle embebido cambia de cliente sin salir de la composición.
    // Con la key por cliente cada instancia (y sus datos) es independiente; sin
    // ella koin reutilizaría el ViewModel del cliente anterior.
    val viewModel = koinViewModel<ClientDetailViewModel>(
        key = clientDetailViewModelKey(clientId)
    ) {
        parametersOf(clientId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    // P-09 · cada apertura del diálogo estrena ViewModel (ver GeneratePlanDialog).
    var generatePlanSession by remember { mutableStateOf(0) }

    // P-09/P-10 · se refresca al entrar para reflejar cambios hechos en el
    // editor (guardado de semanas, borrado o publicar/despublicar).
    // V-05 · la key es el cliente: al cambiar de cliente dentro del mismo
    // detalle embebido se recrea el efecto y se carga el plan del nuevo.
    LaunchedEffect(clientId) {
        viewModel.onEvent(ClientDetailEvent.RefreshPlan)
    }

    // Navigate back when unlink succeeds
    LaunchedEffect(state.unlinkSuccess) {
        if (state.unlinkSuccess) {
            onNavigateBack?.invoke()
        }
    }

    // Show unlink error as snackbar
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.unlinkError) {
        state.unlinkError?.let {
            snackbarHostState.showSnackbar(it)
        }
    }

    if (state.showUnlinkDialog) {
        RemoveClientDialog(
            clientName = state.client?.name ?: "este cliente",
            onConfirm = { viewModel.onEvent(ClientDetailEvent.ConfirmUnlink) },
            onDismiss = { viewModel.onEvent(ClientDetailEvent.DismissUnlink) }
        )
    }

    // P-05 · desmarcar la semana pide confirmación: el cliente deja de verla
    // como revisada y el entrenador tendría que volver a marcarla.
    if (state.showUnmarkReviewDialog) {
        UnmarkWeekReviewDialog(
            onConfirm = { viewModel.onEvent(ClientDetailEvent.ConfirmUnmarkReview) },
            onDismiss = { viewModel.onEvent(ClientDetailEvent.DismissUnmarkReview) }
        )
    }

    // P-08 · fijar/editar el mensaje directo del cliente
    if (state.showPinDialog) {
        val direct = state.directPinnedMessage
        PinMessageDialog(
            title = if (direct == null) "Fijar mensaje" else "Editar mensaje fijado",
            initialContent = direct?.content.orEmpty(),
            isSaving = state.isSavingPinned,
            error = state.pinDialogError,
            onDismiss = { viewModel.onEvent(ClientDetailEvent.DismissPinDialog) },
            onSave = { content -> viewModel.onEvent(ClientDetailEvent.SavePinned(content)) }
        )
    }

    // P-08 · desfijar pide confirmación
    if (state.showUnpinPinnedDialog) {
        UnpinPinnedMessageDialog(
            onConfirm = { viewModel.onEvent(ClientDetailEvent.ConfirmUnpinPinned) },
            onDismiss = { viewModel.onEvent(ClientDetailEvent.DismissUnpinPinned) }
        )
    }

    // P-09 · generar plan desde la fecha de examen. Al crearse el borrador se
    // refresca la tarjeta y se abre el editor.
    if (state.showGeneratePlanDialog) {
        GeneratePlanDialog(
            clientId = clientId,
            initialExamDate = state.client?.examDate?.toString(),
            sessionKey = generatePlanSession,
            onDismiss = { viewModel.onEvent(ClientDetailEvent.DismissGeneratePlanDialog) },
            onGenerated = {
                viewModel.onEvent(ClientDetailEvent.RefreshPlan)
                viewModel.onEvent(ClientDetailEvent.DismissGeneratePlanDialog)
                onNavigateToTrainingPlan?.invoke(clientId)
            }
        )
    }

    Scaffold(
        // Embebido, el Scaffold de MainScreen ya deja el contenido dentro de los
        // insets: el detalle no debe volver a reservarlos.
        contentWindowInsets = if (embedded) WindowInsets(0) else WindowInsets.systemBars,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (embedded) Modifier
                            else Modifier.windowInsetsPadding(WindowInsets.statusBars)
                        )
                        .height(64.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!embedded) {
                        IconButton(onClick = { onNavigateBack?.invoke() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver"
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Text(
                            text = state.client?.name ?: "Cliente",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        state.client?.email?.let { email ->
                            Text(
                                text = email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!state.isLoading && !state.isUnlinking && state.client != null) {
                        if (onNavigateToChat != null) {
                            IconButton(
                                onClick = {
                                    onNavigateToChat.invoke(
                                        clientId,
                                        state.client?.name ?: "Cliente"
                                    )
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = "Abrir chat con el cliente",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = { viewModel.onEvent(ClientDetailEvent.RequestUnlink) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.LinkOff,
                                contentDescription = "Desvincular cliente",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                state.isLoading || state.isUnlinking -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                state.error != null -> {
                    ErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(ClientDetailEvent.Refresh) }
                    )
                }
                else -> {
                    ClientDetailContent(
                        state = state,
                        onTabSelected = { index ->
                            viewModel.onEvent(ClientDetailEvent.SelectTab(index))
                        },
                        onMarkWeekReviewed = {
                            viewModel.onEvent(ClientDetailEvent.MarkWeekReviewed)
                        },
                        onRequestUnmarkReview = {
                            viewModel.onEvent(ClientDetailEvent.RequestUnmarkReview)
                        },
                        onRetryWeekReview = {
                            viewModel.onEvent(ClientDetailEvent.RefreshWeekReview)
                        },
                        onRefreshPinned = {
                            viewModel.onEvent(ClientDetailEvent.RefreshPinned)
                        },
                        onOpenPinDialog = {
                            viewModel.onEvent(ClientDetailEvent.OpenPinDialog)
                        },
                        onRequestUnpinPinned = {
                            viewModel.onEvent(ClientDetailEvent.RequestUnpinPinned)
                        },
                        onNavigateToTrainingDetail = onNavigateToTrainingDetail,
                        onNavigateToTrainingHistory = onNavigateToTrainingHistory,
                        onNavigateToResultHistory = onNavigateToResultHistory,
                        onOpenPlan = { onNavigateToTrainingPlan?.invoke(clientId) },
                        onGeneratePlan = {
                            generatePlanSession++
                            viewModel.onEvent(ClientDetailEvent.OpenGeneratePlanDialog)
                        },
                        onRetryPlan = { viewModel.onEvent(ClientDetailEvent.RefreshPlan) }
                    )
                }
            }
        }
    }
}

/**
 * Main content with tabs
 */
@Composable
private fun ClientDetailContent(
    state: ClientDetailState,
    onTabSelected: (Int) -> Unit,
    onMarkWeekReviewed: () -> Unit,
    onRequestUnmarkReview: () -> Unit,
    onRetryWeekReview: () -> Unit,
    onRefreshPinned: () -> Unit,
    onOpenPinDialog: () -> Unit,
    onRequestUnpinPinned: () -> Unit,
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)?,
    onNavigateToTrainingHistory: ((clientId: String) -> Unit)? = null,
    onNavigateToResultHistory: ((clientId: String?) -> Unit)? = null,
    onOpenPlan: () -> Unit,
    onGeneratePlan: () -> Unit,
    onRetryPlan: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // Tab row
        PrimaryTabRow(
            selectedTabIndex = state.selectedTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Tab(
                selected = state.selectedTab == 0,
                onClick = { onTabSelected(0) },
                text = { Text("Información") },
                icon = { Icon(Icons.Default.Info, contentDescription = null) }
            )
            Tab(
                selected = state.selectedTab == 1,
                onClick = { onTabSelected(1) },
                text = { Text("Pagos") },
                icon = { Icon(Icons.Default.Payment, contentDescription = null) }
            )
            Tab(
                selected = state.selectedTab == 2,
                onClick = { onTabSelected(2) },
                text = { Text("Estadísticas") },
                icon = { Icon(Icons.Default.BarChart, contentDescription = null) }
            )
        }

        // Tab content
        when (state.selectedTab) {
            0 -> InfoTab(
                state = state,
                onMarkWeekReviewed = onMarkWeekReviewed,
                onRequestUnmarkReview = onRequestUnmarkReview,
                onRetryWeekReview = onRetryWeekReview,
                onRefreshPinned = onRefreshPinned,
                onOpenPinDialog = onOpenPinDialog,
                onRequestUnpinPinned = onRequestUnpinPinned,
                onNavigateToTrainingDetail = onNavigateToTrainingDetail,
                onNavigateToTrainingHistory = onNavigateToTrainingHistory,
                onOpenPlan = onOpenPlan,
                onGeneratePlan = onGeneratePlan,
                onRetryPlan = onRetryPlan
            )
            1 -> PaymentsTab()
            2 -> StatsTab(
                clientId = state.clientId,
                onNavigateToResultHistory = onNavigateToResultHistory
            )
        }
    }
}

/**
 * Tab 1: Personal Information
 */
@Composable
private fun InfoTab(
    state: ClientDetailState,
    onMarkWeekReviewed: () -> Unit,
    onRequestUnmarkReview: () -> Unit,
    onRetryWeekReview: () -> Unit,
    onRefreshPinned: () -> Unit,
    onOpenPinDialog: () -> Unit,
    onRequestUnpinPinned: () -> Unit,
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)?,
    onNavigateToTrainingHistory: ((clientId: String) -> Unit)? = null,
    onOpenPlan: () -> Unit = {},
    onGeneratePlan: () -> Unit = {},
    onRetryPlan: () -> Unit = {}
) {
    // Filtro y rango de las gráficas: estado local de la pantalla, porque los
    // entrenamientos ya vienen cargados en [ClientDetailState.allTrainings].
    val today = remember {
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    }
    var selectedFilter by remember { mutableStateOf(TrainingStatsFilter.LAST_7_DAYS) }
    var selectedMonth by remember { mutableStateOf(today.month.number) }
    var selectedYear by remember { mutableStateOf(today.year) }

    val typeCounts = remember(state.allTrainings, selectedFilter, selectedMonth, selectedYear) {
        calculateTrainingTypeStats(
            trainings = state.allTrainings,
            filter = selectedFilter,
            selectedMonth = selectedMonth,
            selectedYear = selectedYear
        )
    }
    val testCounts = remember(state.allTrainings, selectedFilter, selectedMonth, selectedYear) {
        calculateTestTypeStats(
            trainings = state.allTrainings,
            filter = selectedFilter,
            selectedMonth = selectedMonth,
            selectedYear = selectedYear
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Personal info card
        item {
            ModernCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Información Personal",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    // Email
                    InfoRow(
                        icon = Icons.Default.Email,
                        label = "Email",
                        value = state.client?.email ?: "No especificado"
                    )

                    HorizontalDivider()

                    // Opposition
                    InfoRow(
                        icon = Icons.Default.School,
                        label = "Oposición",
                        value = state.client?.oppositionName ?: "Sin configurar"
                    )

                    HorizontalDivider()

                    // Groups
                    InfoRow(
                        icon = Icons.Default.Groups,
                        label = "Grupo",
                        value = if (state.groups.isEmpty()) {
                            "Sin grupos"
                        } else {
                            state.groups.joinToString(", ") { it.name }
                        }
                    )

                    // Location
                    state.client?.location?.let { location ->
                        HorizontalDivider()
                        InfoRow(
                            icon = Icons.Default.LocationOn,
                            label = "Localidad",
                            value = location
                        )
                    }

                    // Weight & Height — same row
                    val weight = state.client?.weight
                    val height = state.client?.height
                    if (weight != null || height != null) {
                        HorizontalDivider()
                        InfoRow(
                            icon = Icons.Default.Monitor,
                            label = "Físico",
                            value = when {
                                weight != null && height != null ->
                                    "${(weight * 10).toInt() / 10.0} kg · ${height.toInt()} cm"
                                weight != null -> "${(weight * 10).toInt() / 10.0} kg"
                                else -> "${height!!.toInt()} cm"
                            }
                        )
                    }

                    // Additional info
                    state.client?.additionalInfo?.let { additionalInfo ->
                        HorizontalDivider()
                        InfoRow(
                            icon = Icons.Default.Info,
                            label = "Información adicional",
                            value = additionalInfo
                        )
                    }
                }
            }
        }

        // P-09 · plan de entrenamiento del cliente (borrador editable)
        item {
            TrainingPlanSummaryCard(
                plan = state.plan,
                isLoading = state.isLoadingPlan,
                error = state.planError,
                onRetry = onRetryPlan,
                onOpen = onOpenPlan,
                onGenerate = onGeneratePlan
            )
        }

        // Weekly training progress card
        item {
            ModernCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Progreso Semanal",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Lun - Dom",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${state.completedTrainings} / ${state.totalTrainings}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "entrenamientos completados esta semana",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        CircularProgressIndicator(
                            progress = { state.progressPercentage / 100f },
                            modifier = Modifier.size(60.dp),
                            strokeWidth = 6.dp
                        )
                    }
                }
            }
        }

        // P-05 · revisión semanal de la semana en curso
        item {
            WeeklyReviewCard(
                state = state,
                onMarkReviewed = onMarkWeekReviewed,
                onRequestUnmark = onRequestUnmarkReview,
                onRetry = onRetryWeekReview
            )
        }

        // P-08 · mensaje fijado directo (editable) + fijados de grupo (solo
        // lectura: se gestionan en el detalle del grupo).
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                TrainerPinnedMessageCard(
                    message = state.directPinnedMessage,
                    isLoading = state.isLoadingPinned,
                    error = state.pinnedError,
                    actionError = state.pinnedActionError,
                    onRetry = onRefreshPinned,
                    onPin = onOpenPinDialog,
                    onEdit = onOpenPinDialog,
                    onUnpin = onRequestUnpinPinned
                )
                state.groupPinnedMessages.forEach { groupMessage ->
                    GroupPinnedInfoCard(message = groupMessage)
                }
            }
        }

        // Training stats charts
        item {
            TrainingStatsSection(
                typeCounts = typeCounts,
                totalTrainingCount = typeCounts.values.sum(),
                testCounts = testCounts,
                totalTestCount = testCounts.values.sum(),
                selectedFilter = selectedFilter,
                selectedMonth = selectedMonth,
                selectedYear = selectedYear,
                isStatsLoading = false,
                onFilterChange = { filter -> selectedFilter = filter },
                onMonthChange = { month -> selectedMonth = month },
                onYearChange = { year -> selectedYear = year }
            )
        }

        // All upcoming trainings (no limit, shows full history)
        if (state.upcomingTrainings.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Próximos Entrenamientos",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${state.upcomingTrainings.size} total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(state.upcomingTrainings) { training ->
                TrainingCard(
                    training = training,
                    isTrainerView = true,
                    onClick = {
                        onNavigateToTrainingDetail?.invoke(training.id, false)
                    }
                )
            }
        }

        // Recent assigned trainings section — last 5 only
        if (state.recentAssignedTrainings.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Últimos Entrenamientos",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${state.recentAssignedTrainings.size} total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(state.recentAssignedTrainings.take(5)) { training ->
                TrainingCard(
                    training = training,
                    isTrainerView = true,
                    showDate = true,
                    // P-04 · el entrenador ve el check-in del cliente en sus
                    // entrenamientos recientes (solo si hay valores).
                    showCheckIn = true,
                    onClick = {
                        onNavigateToTrainingDetail?.invoke(training.id, false)
                    }
                )
            }

            if (state.recentAssignedTrainings.size > 5) {
                item {
                    OutlinedButton(
                        onClick = { onNavigateToTrainingHistory?.invoke(state.clientId) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = ButtonShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Consultar historial completo (${state.recentAssignedTrainings.size} entrenos)")
                    }
                }
            }
        }

        // Empty state only if neither upcoming nor recent assigned trainings exist
        if (state.upcomingTrainings.isEmpty() && state.recentAssignedTrainings.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay entrenamientos recientes",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Tab 2: Payments (Placeholder for Post-MVP)
 */
@Composable
private fun PaymentsTab() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Payment,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Gestión de Pagos",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Esta funcionalidad estará disponible próximamente.\n\n" +
                        "Aquí podrás gestionar los pagos del cliente, " +
                        "ver historial de transacciones y configurar planes de pago.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Tab 3: Statistics (Reuses Stats logic for specific client)
 */
@Composable
private fun StatsTab(
    clientId: String,
    onNavigateToResultHistory: ((clientId: String?) -> Unit)? = null
) {
    // V-05 · key por cliente: el detalle embebido cambia de cliente y el
    // ViewModel de estadísticas no debe reutilizarse entre ellos.
    val statsViewModel = koinViewModel<StatsViewModel>(
        key = clientStatsViewModelKey(clientId)
    ) {
        parametersOf(clientId)
    }
    val statsState by statsViewModel.state.collectAsStateWithLifecycle()

    // Use the same UI as client's stats screen
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        when {
            statsState.isLoading && !statsState.hasData -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            statsState.error != null && !statsState.hasData -> {
                StatsErrorContent(
                    error = statsState.error!!,
                    onRetry = { statsViewModel.onEvent(com.oppositrack.presentation.stats.StatsEvent.Refresh) }
                )
            }
            !statsState.hasData -> {
                EmptyStateContent()
            }
            else -> {
                StatsContent(
                    state = statsState,
                    onEvent = statsViewModel::onEvent,
                    onNavigateToResultHistory = onNavigateToResultHistory,
                    // El entrenador puede ver el objetivo del cliente, pero
                    // solo el cliente lo define.
                    canEditGoals = false
                )
            }
        }
    }
}

/**
 * P-05 · tarjeta "Revisión semanal" de la ficha del cliente.
 *
 * Muestra la semana en curso y si el entrenador ya la dio por revisada. Cubre
 * los cuatro estados (comprobando, error, revisada y pendiente). El estado se
 * comunica con texto e icono, no solo con color, y los botones conservan 48 dp
 * de alto para que sean cómodos con lector de pantalla y en tableta.
 */
@Composable
private fun WeeklyReviewCard(
    state: ClientDetailState,
    onMarkReviewed: () -> Unit,
    onRequestUnmark: () -> Unit,
    onRetry: () -> Unit
) {
    val review = state.weekReview
    val reviewError = state.reviewError

    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Verified,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconMedium),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Revisión semanal",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            state.weekStart?.let { weekStart ->
                Text(
                    text = formatReviewWeekLabel(weekStart),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when {
                state.isLoadingReview -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Sizes.iconMedium),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Comprobando la revisión de la semana…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                reviewError != null -> {
                    Text(
                        text = reviewError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.touchTarget),
                        shape = ButtonShape
                    ) {
                        Text("Reintentar")
                    }
                }

                review != null -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconLarge),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs / 2)) {
                            Text(
                                text = "Revisado el ${formatReviewDate(review.reviewedAt)}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Tu cliente ya ve que has revisado esta semana",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onRequestUnmark,
                        enabled = !state.isSavingReview,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.touchTarget),
                        shape = ButtonShape
                    ) {
                        Text("Desmarcar semana")
                    }
                }

                else -> {
                    Text(
                        text = "Aún no has revisado esta semana. Márcala cuando la des por " +
                            "cerrada: tu cliente lo verá en Inicio.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onMarkReviewed,
                        enabled = !state.isSavingReview,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.touchTarget),
                        shape = ButtonShape
                    ) {
                        if (state.isSavingReview) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(Sizes.iconSmall),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(Spacing.sm))
                        }
                        Text(
                            if (state.isSavingReview) "Guardando…" else "Marcar semana revisada"
                        )
                    }
                }
            }
        }
    }
}

/**
 * Confirmación antes de desmarcar la semana: el cliente deja de ver el aviso de
 * "Revisado el ..." en su Inicio.
 */
@Composable
private fun UnmarkWeekReviewDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Undo,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text("Desmarcar la semana") },
        text = {
            Text(
                text = "Tu cliente dejará de ver que has revisado esta semana. " +
                    "Podrás volver a marcarla cuando quieras.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = ButtonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Desmarcar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * Info row component
 */
@Composable
private fun InfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Confirmation dialog for removing a client
 */
@Composable
private fun RemoveClientDialog(
    clientName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.LinkOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text("Desvincular cliente") },
        text = {
            Text(
                text = "¿Seguro que quieres desvincular a $clientName?\n\n" +
                        "Ya no podrás ver nada relacionado con este cliente. " +
                        "El cliente podrá seguir viendo los entrenamientos que le has asignado.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = com.oppositrack.presentation.theme.ButtonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Desvincular")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * Error content with retry
 */
@Composable
private fun ErrorContent(
    error: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Error,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.error
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Error al cargar cliente",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onRetry,
            shape = ButtonShape
        ) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Reintentar")
        }
    }
}
