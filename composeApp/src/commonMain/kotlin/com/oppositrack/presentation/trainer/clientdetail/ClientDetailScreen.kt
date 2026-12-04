package com.oppositrack.presentation.trainer.clientdetail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.EventNote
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
import com.oppositrack.presentation.pinned.GroupPinnedInfoCard
import com.oppositrack.presentation.pinned.PinMessageDialog
import com.oppositrack.presentation.pinned.UnpinPinnedMessageDialog
import com.oppositrack.presentation.stats.EmptyStateContent
import com.oppositrack.presentation.stats.StatsContent
import com.oppositrack.presentation.stats.StatsErrorContent
import com.oppositrack.presentation.stats.StatsViewModel
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.trainer.plan.GeneratePlanDialog
import com.oppositrack.presentation.util.clientDetailViewModelKey
import com.oppositrack.presentation.util.clientStatsViewModelKey
import com.oppositrack.presentation.util.formatReviewDate
import com.oppositrack.presentation.util.formatReviewWeekLabel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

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

        // Esta semana: progreso y revisión semanal en un solo bloque compacto.
        item {
            ModernCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Esta semana",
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
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Text(
                                text = "${state.completedTrainings} / ${state.totalTrainings}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "entrenamientos completados",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        CircularProgressIndicator(
                            progress = { state.progressPercentage / 100f },
                            modifier = Modifier.size(56.dp),
                            strokeWidth = 6.dp
                        )
                    }
                }
            }
        }

        // Plan, revisión y mensaje fijado: tres acciones de gestión en una
        // sola tarjeta, con filas compactas en lugar de tres tarjetas grandes.
        item {
            ClientManagementCard(
                state = state,
                onOpenPlan = onOpenPlan,
                onGeneratePlan = onGeneratePlan,
                onRetryPlan = onRetryPlan,
                onMarkWeekReviewed = onMarkWeekReviewed,
                onRequestUnmarkReview = onRequestUnmarkReview,
                onRetryWeekReview = onRetryWeekReview,
                onOpenPinDialog = onOpenPinDialog,
                onRefreshPinned = onRefreshPinned,
                onRequestUnpinPinned = onRequestUnpinPinned
            )
        }

        // Fijados de grupo: solo lectura, se gestionan en el detalle del grupo.
        if (state.groupPinnedMessages.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    state.groupPinnedMessages.forEach { groupMessage ->
                        GroupPinnedInfoCard(message = groupMessage)
                    }
                }
            }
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
 * P-05/P-08/P-09 · tarjeta única de gestión del cliente.
 *
 * Agrupa plan, revisión semanal y mensaje fijado en filas compactas para que
 * la pestaña Información no acumule tres tarjetas grandes con botones
 * primarios a ancho completo. Cada fila mantiene su estado y su acción.
 */
@Composable
private fun ClientManagementCard(
    state: ClientDetailState,
    onOpenPlan: () -> Unit,
    onGeneratePlan: () -> Unit,
    onRetryPlan: () -> Unit,
    onMarkWeekReviewed: () -> Unit,
    onRequestUnmarkReview: () -> Unit,
    onRetryWeekReview: () -> Unit,
    onOpenPinDialog: () -> Unit,
    onRefreshPinned: () -> Unit,
    onRequestUnpinPinned: () -> Unit
) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(
                text = "Gestión del cliente",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            PlanManagementRow(
                state = state,
                onOpen = onOpenPlan,
                onGenerate = onGeneratePlan,
                onRetry = onRetryPlan
            )

            HorizontalDivider()

            WeeklyReviewManagementRow(
                state = state,
                onMarkReviewed = onMarkWeekReviewed,
                onRequestUnmark = onRequestUnmarkReview,
                onRetry = onRetryWeekReview
            )

            HorizontalDivider()

            PinnedMessageManagementRow(
                state = state,
                onEdit = onOpenPinDialog,
                onUnpin = onRequestUnpinPinned,
                onRetry = onRefreshPinned
            )
        }
    }
}

@Composable
private fun PlanManagementRow(
    state: ClientDetailState,
    onOpen: () -> Unit,
    onGenerate: () -> Unit,
    onRetry: () -> Unit
) {
    val plan = state.plan
    val error = state.planError
    val subtitle = when {
        state.isLoadingPlan -> "Comprobando…"
        error != null && plan == null -> "No se pudo comprobar el plan"
        plan == null -> "Sin plan · genera un borrador desde su examen"
        else -> buildString {
            append(plan.name)
            append(" · ")
            append(plan.totalWeeks)
            append(" semanas · ")
            append(
                when {
                    plan.isPublished -> "Publicado"
                    plan.isDraft -> "Borrador"
                    else -> "Archivado"
                }
            )
        }
    }

    ManagementRow(
        icon = Icons.AutoMirrored.Filled.EventNote,
        title = "Plan de entrenamiento",
        subtitle = subtitle,
        subtitleColor = if (error != null && plan == null) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    ) {
        when {
            state.isLoadingPlan -> ManagementProgress()
            error != null && plan == null -> TextButton(onClick = onRetry) {
                Text("Reintentar")
            }
            plan == null -> TextButton(onClick = onGenerate) {
                Text("Generar")
            }
            else -> TextButton(onClick = onOpen) {
                Text("Abrir")
            }
        }
    }
}

@Composable
private fun WeeklyReviewManagementRow(
    state: ClientDetailState,
    onMarkReviewed: () -> Unit,
    onRequestUnmark: () -> Unit,
    onRetry: () -> Unit
) {
    val review = state.weekReview
    val subtitle = when {
        state.isLoadingReview -> "Comprobando…"
        state.reviewError != null -> state.reviewError!!
        review != null -> "Revisada el ${formatReviewDate(review.reviewedAt)}"
        else -> buildString {
            state.weekStart?.let { append(formatReviewWeekLabel(it)) }
            if (isNotEmpty()) append(" · ")
            append("pendiente")
        }
    }

    ManagementRow(
        icon = Icons.Default.Verified,
        title = "Revisión semanal",
        subtitle = subtitle,
        subtitleColor = if (state.reviewError != null) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    ) {
        when {
            state.isSavingReview -> ManagementProgress()
            state.reviewError != null -> TextButton(onClick = onRetry) {
                Text("Reintentar")
            }
            review != null -> TextButton(onClick = onRequestUnmark) {
                Text("Desmarcar")
            }
            else -> TextButton(onClick = onMarkReviewed) {
                Text("Marcar")
            }
        }
    }
}

@Composable
private fun PinnedMessageManagementRow(
    state: ClientDetailState,
    onEdit: () -> Unit,
    onUnpin: () -> Unit,
    onRetry: () -> Unit
) {
    val message = state.directPinnedMessage
    val error = state.pinnedError
    val actionError = state.pinnedActionError
    val subtitle = when {
        state.isLoadingPinned -> "Comprobando…"
        actionError != null -> actionError
        error != null && message == null -> "No se pudo comprobar el mensaje"
        message != null -> message.content
        else -> "Sin mensaje fijado"
    }

    ManagementRow(
        icon = Icons.Default.PushPin,
        title = "Mensaje fijado",
        subtitle = subtitle,
        subtitleColor = if (actionError != null || (error != null && message == null)) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    ) {
        when {
            state.isLoadingPinned -> ManagementProgress()
            error != null && message == null -> TextButton(onClick = onRetry) {
                Text("Reintentar")
            }
            message != null -> Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onEdit) {
                    Text("Editar")
                }
                IconButton(
                    onClick = onUnpin,
                    modifier = Modifier.size(Sizes.touchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Default.LinkOff,
                        contentDescription = "Desfijar mensaje",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            else -> TextButton(onClick = onEdit) {
                Text("Fijar")
            }
        }
    }
}

/**
 * Fila compacta de gestión: icono, título, estado y una acción de texto.
 */
@Composable
private fun ManagementRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    subtitleColor: androidx.compose.ui.graphics.Color,
    action: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconMedium),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.width(Spacing.md))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(Spacing.sm))

        action()
    }
}

@Composable
private fun ManagementProgress() {
    CircularProgressIndicator(
        modifier = Modifier.size(Sizes.iconMedium),
        strokeWidth = 2.dp
    )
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
