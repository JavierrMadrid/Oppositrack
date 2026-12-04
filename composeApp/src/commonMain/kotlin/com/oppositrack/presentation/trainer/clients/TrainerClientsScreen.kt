package com.oppositrack.presentation.trainer.clients

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.oppositrack.presentation.adjustment.AdjustmentRequestsSummaryCard
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.User
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Spacing
import org.koin.compose.viewmodel.koinViewModel

/**
 * Screen for trainers to view and manage their clients
 *
 * Features:
 * - List all clients (direct + from groups)
 * - Search by name or email
 * - Filter by group (TODO)
 * - Navigate to client detail
 *
 * @param viewModel TrainerClientsViewModel
 * @param onNavigateBack Callback to navigate back
 * @param onClientClick Callback when client is clicked
 * @param selectedClientId V-05 · cliente abierto en el panel derecho del
 *   maestro-detalle de tablet. Se resalta su tarjeta; en móvil se deja a null.
 * @param refreshToken V-05 · al desvincular un cliente desde el panel de detalle
 *   no hay navegación que refresque la lista; MainScreen incrementa este valor
 *   para que el maestro vuelva a cargar los clientes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainerClientsScreen(
    viewModel: TrainerClientsViewModel = koinViewModel(),
    onNavigateBack: (() -> Unit)? = null,
    onClientClick: ((String) -> Unit)? = null,
    onNavigateToAdjustments: (() -> Unit)? = null,
    selectedClientId: String? = null,
    refreshToken: Int = 0
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // El valor inicial (0) no relanza la carga: el ViewModel ya carga en su init.
    LaunchedEffect(refreshToken) {
        if (refreshToken > 0) {
            viewModel.onEvent(TrainerClientsEvent.Refresh)
        }
    }

    // P-07 · al volver de la pantalla de solicitudes el contador puede haber
    // cambiado; se refresca sin recargar la lista de clientes.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onEvent(TrainerClientsEvent.RefreshAdjustments)
    }

    // Filter dialog
    if (state.showFilterDialog) {
        FilterDialog(
            selectedGroup = state.selectedGroup,
            selectedOpposition = state.selectedOpposition,
            availableGroups = state.availableGroups,
            availableOppositions = state.availableOppositions,
            onGroupSelected = { viewModel.onEvent(TrainerClientsEvent.FilterByGroup(it)) },
            onOppositionSelected = { viewModel.onEvent(TrainerClientsEvent.FilterByOpposition(it)) },
            onDismiss = { viewModel.onEvent(TrainerClientsEvent.CloseFilterDialog) }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Mis Clientes",
                        modifier = Modifier.semantics { heading() }
                    )
                },
                windowInsets = WindowInsets(0),
                navigationIcon = {
                    onNavigateBack?.let {
                        IconButton(onClick = it) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver"
                            )
                        }
                    }
                },
                actions = {
                    // Filter button with badge
                    BadgedBox(
                        badge = {
                            val activeFiltersCount = listOfNotNull(
                                state.selectedGroup,
                                state.selectedOpposition
                            ).size
                            if (activeFiltersCount > 0) {
                                Badge {
                                    Text("$activeFiltersCount")
                                }
                            }
                        }
                    ) {
                        IconButton(
                            onClick = { viewModel.onEvent(TrainerClientsEvent.OpenFilterDialog) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = "Filtrar"
                            )
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                state.error != null -> {
                    ErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(TrainerClientsEvent.Refresh) }
                    )
                }
                state.clients.isEmpty() -> {
                    EmptyClientsContent()
                }
                else -> {
                    Column(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Search bar
                        SearchBar(
                            query = state.searchQuery,
                            onQueryChange = { viewModel.onEvent(TrainerClientsEvent.SearchQueryChanged(it)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        )

                        // Attention panel (F-15): clientes que conviene revisar.
                        // La lista de clientes de abajo no espera a este cálculo.
                        if (state.alertsLoading || state.visibleAlerts.isNotEmpty()) {
                            TrainerAlertsCard(
                                alerts = state.visibleAlerts,
                                isLoading = state.alertsLoading,
                                onAlertClick = { alert -> onClientClick?.invoke(alert.clientId) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Spacing.lg)
                                    .padding(bottom = Spacing.sm)
                            )
                        }


                        // Filter chips (if any filters active)
                        val hasFilters = state.selectedGroup != null || state.selectedOpposition != null
                        if (hasFilters) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Group filter chip
                                state.selectedGroup?.let { group ->
                                    FilterChip(
                                        selected = true,
                                        onClick = { viewModel.onEvent(TrainerClientsEvent.FilterByGroup(null)) },
                                        label = { Text(group.name) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Groups,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Quitar filtro",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    )
                                }

                                // Opposition filter chip
                                state.selectedOpposition?.let { opposition ->
                                    FilterChip(
                                        selected = true,
                                        onClick = { viewModel.onEvent(TrainerClientsEvent.FilterByOpposition(null)) },
                                        label = { Text(opposition.name) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.School,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Quitar filtro",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    )
                                }

                                // Clear all filters chip
                                if (hasFilters) {
                                    FilterChip(
                                        selected = false,
                                        onClick = { viewModel.onEvent(TrainerClientsEvent.ClearFilters) },
                                        label = { Text("Limpiar filtros") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Clear,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        // Clients count
                        Text(
                            text = "${state.filteredClients.size} cliente${if (state.filteredClients.size != 1) "s" else ""} totales",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )

                        // Clients list
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // P-07 · solicitudes de ajuste pendientes. Va dentro
                            // de la lista para que, con muchas alertas, el
                            // contenido siga siendo desplazable en móviles.
                            if (onNavigateToAdjustments != null) {
                                item(key = "adjustment-summary") {
                                    AdjustmentRequestsSummaryCard(
                                        pendingCount = state.adjustmentPendingCount,
                                        isLoading = state.adjustmentsLoading,
                                        error = state.adjustmentsError,
                                        onOpen = { onNavigateToAdjustments.invoke() },
                                        onRetry = {
                                            viewModel.onEvent(TrainerClientsEvent.RefreshAdjustments)
                                        }
                                    )
                                }
                            }

                            items(state.filteredClients) { client ->
                                ClientCard(
                                    client = client,
                                    isSelected = client.id == selectedClientId,
                                    onClick = { onClientClick?.invoke(client.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Search bar component
 */
@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier,
        placeholder = { Text("Buscar cliente...") },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null
            )
        },
        trailingIcon = {
            if (query.isNotBlank()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = "Limpiar búsqueda"
                    )
                }
            }
        },
        singleLine = true
    )
}

/**
 * Individual client card
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClientCard(
    client: User,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            // El resaltado no depende solo del color: borde con token y
            // semántica de "seleccionado" para el lector de pantalla.
            .then(
                if (isSelected) {
                    Modifier.border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = CardDefaults.elevatedShape
                    )
                } else {
                    Modifier
                }
            )
            .semantics { selected = isSelected },
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Profile avatar
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (client.profileImageUrl != null) {
                    AsyncImage(
                        model = client.profileImageUrl,
                        contentDescription = "Foto de ${client.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val initials = client.name.split(" ")
                        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                        .take(2)
                        .joinToString("")
                    Text(
                        text = initials.ifEmpty { "?" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Client name
                Text(
                    text = client.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                // Email
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = client.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Opposition (if available)
                client.oppositionId?.let {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = client.oppositionName ?: "Oposición configurada",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Empty state when no clients exist
 */
@Composable
private fun EmptyClientsContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.People,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "No tienes clientes todavía",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Invita a tus primeros clientes desde el perfil para empezar a gestionarlos",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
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
            text = "Error al cargar clientes",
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

/**
 * Filter dialog for clients
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun FilterDialog(
    selectedGroup: TrainerGroup?,
    selectedOpposition: Opposition?,
    availableGroups: List<TrainerGroup>,
    availableOppositions: List<Opposition>,
    onGroupSelected: (TrainerGroup?) -> Unit,
    onOppositionSelected: (Opposition?) -> Unit,
    onDismiss: () -> Unit
) {
    var groupExpanded by remember { mutableStateOf(false) }
    var oppositionExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Filtrar clientes")
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Group filter dropdown
                Text(
                    text = "Por Grupo",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                ExposedDropdownMenuBox(
                    expanded = groupExpanded,
                    onExpandedChange = { groupExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedGroup?.name ?: "Todos los grupos",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Grupo") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = groupExpanded)
                        },
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                    )

                    ExposedDropdownMenu(
                        expanded = groupExpanded,
                        onDismissRequest = { groupExpanded = false }
                    ) {
                        // "Todos" option
                        DropdownMenuItem(
                            text = { Text("Todos los grupos") },
                            onClick = {
                                onGroupSelected(null)
                                groupExpanded = false
                            },
                            leadingIcon = {
                                if (selectedGroup == null) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        )

                        HorizontalDivider()

                        // Group options
                        availableGroups.forEach { group ->
                            DropdownMenuItem(
                                text = { Text(group.name) },
                                onClick = {
                                    onGroupSelected(group)
                                    groupExpanded = false
                                },
                                leadingIcon = {
                                    if (selectedGroup?.id == group.id) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            )
                        }
                    }
                }

                // Opposition filter dropdown
                Text(
                    text = "Por Oposición",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp)
                )

                ExposedDropdownMenuBox(
                    expanded = oppositionExpanded,
                    onExpandedChange = { oppositionExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedOpposition?.name ?: "Todas las oposiciones",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Oposición") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = oppositionExpanded)
                        },
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                    )

                    ExposedDropdownMenu(
                        expanded = oppositionExpanded,
                        onDismissRequest = { oppositionExpanded = false }
                    ) {
                        // "Todas" option
                        DropdownMenuItem(
                            text = { Text("Todas las oposiciones") },
                            onClick = {
                                onOppositionSelected(null)
                                oppositionExpanded = false
                            },
                            leadingIcon = {
                                if (selectedOpposition == null) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        )

                        HorizontalDivider()

                        // Opposition options
                        availableOppositions.forEach { opposition ->
                            DropdownMenuItem(
                                text = { Text(opposition.name) },
                                onClick = {
                                    onOppositionSelected(opposition)
                                    oppositionExpanded = false
                                },
                                leadingIcon = {
                                    if (selectedOpposition?.id == opposition.id) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}
