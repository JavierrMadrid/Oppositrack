package com.oppositrack.presentation.trainer.clientdetail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.components.TrainingCard
import com.oppositrack.presentation.components.TrainingStatsSection
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.stats.StatsViewModel
import com.oppositrack.presentation.stats.StatsContent
import com.oppositrack.presentation.stats.StatsErrorContent
import com.oppositrack.presentation.stats.EmptyStateContent
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Client Detail screen for TRAINER role
 *
 * Shows complete information about a client with 3 tabs:
 * - Info: Personal data, groups, opposition, recent trainings
 * - Payments: Placeholder for future payment management
 * - Stats: Client's statistics (reuses StatsScreen)
 */
@Composable
fun ClientDetailScreen(
    clientId: String,
    onNavigateBack: (() -> Unit)? = null,
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)? = null,
    onNavigateToTrainingHistory: ((clientId: String) -> Unit)? = null,
    onNavigateToResultHistory: ((clientId: String?) -> Unit)? = null,
    onNavigateToChat: ((clientId: String, clientName: String) -> Unit)? = null
) {
    val viewModel = koinViewModel<ClientDetailViewModel> {
        parametersOf(clientId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height(64.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onNavigateBack?.invoke() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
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
                        onNavigateToTrainingDetail = onNavigateToTrainingDetail,
                        onNavigateToTrainingHistory = onNavigateToTrainingHistory,
                        onNavigateToResultHistory = onNavigateToResultHistory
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
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)?,
    onNavigateToTrainingHistory: ((clientId: String) -> Unit)? = null,
    onNavigateToResultHistory: ((clientId: String?) -> Unit)? = null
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
                onNavigateToTrainingDetail = onNavigateToTrainingDetail,
                onNavigateToTrainingHistory = onNavigateToTrainingHistory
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
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)?,
    onNavigateToTrainingHistory: ((clientId: String) -> Unit)? = null
) {
    val statsViewModel = koinViewModel<ClientStatsViewModel> {
        parametersOf(state.clientId)
    }
    val statsState by statsViewModel.state.collectAsStateWithLifecycle()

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

        // Training stats charts
        item {
            TrainingStatsSection(
                typeCounts = statsState.trainingTypeCounts,
                totalTrainingCount = statsState.totalTrainingCount,
                testCounts = statsState.testTypeCounts,
                totalTestCount = statsState.totalTestCount,
                selectedFilter = statsState.selectedFilter,
                selectedMonth = statsState.selectedMonth,
                selectedYear = statsState.selectedYear,
                isStatsLoading = statsState.isLoading,
                onFilterChange = { filter -> statsViewModel.onEvent(ClientStatsEvent.ChangeFilter(filter)) },
                onMonthChange = { month -> statsViewModel.onEvent(ClientStatsEvent.ChangeMonth(month)) },
                onYearChange = { year -> statsViewModel.onEvent(ClientStatsEvent.ChangeYear(year)) }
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
                    showDate = true,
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
    // Get StatsViewModel for this specific client
    val statsViewModel = koinViewModel<StatsViewModel> {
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
