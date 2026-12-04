package com.oppositrack.presentation.trainer.groups

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.presentation.components.AppDialog
import com.oppositrack.presentation.components.AppDialogAction
import com.oppositrack.presentation.components.AppTextField
import com.oppositrack.presentation.components.FormError
import com.oppositrack.presentation.components.FormSection
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Spacing
import org.koin.compose.koinInject

/**
 * Screen for trainers to manage their groups
 *
 * Features:
 * - List all trainer groups with member counts
 * - Create new group with dialog
 * - View group details
 * - Empty state when no groups
 *
 * @param viewModel ManageGroupsViewModel
 * @param onNavigateBack Callback to navigate back
 * @param onGroupClick Callback when group is clicked (navigate to detail)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageGroupsScreen(
    viewModel: ManageGroupsViewModel = koinInject(),
    onNavigateBack: (() -> Unit)? = null,
    onGroupClick: ((String) -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Create group dialog
    if (state.showCreateDialog) {
        CreateGroupDialog(
            name = state.createGroupName,
            description = state.createGroupDescription,
            maxMembers = state.createGroupMaxMembers,
            availableOppositions = state.availableOppositions,
            selectedOppositionId = state.createGroupSelectedOppositionId,
            isCreating = state.isCreating,
            error = state.error,
            onNameChange = { viewModel.onEvent(ManageGroupsEvent.CreateGroupNameChanged(it)) },
            onDescriptionChange = { viewModel.onEvent(ManageGroupsEvent.CreateGroupDescriptionChanged(it)) },
            onMaxMembersChange = { viewModel.onEvent(ManageGroupsEvent.CreateGroupMaxMembersChanged(it)) },
            onOppositionChange = { viewModel.onEvent(ManageGroupsEvent.CreateGroupOppositionChanged(it)) },
            onConfirm = { viewModel.onEvent(ManageGroupsEvent.CreateGroup) },
            onDismiss = { viewModel.onEvent(ManageGroupsEvent.HideCreateDialog) }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gestión de Grupos") },
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack?.invoke() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.onEvent(ManageGroupsEvent.ShowCreateDialog) },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Crear grupo"
                )
            }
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
                state.error != null && state.groups.isEmpty() -> {
                    ErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(ManageGroupsEvent.Refresh) }
                    )
                }
                state.groups.isEmpty() -> {
                    EmptyGroupsContent(
                        onCreateGroup = { viewModel.onEvent(ManageGroupsEvent.ShowCreateDialog) }
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Error message at top if present
                        if (state.error != null) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = state.error!!,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }

                        // Group list
                        items(state.groups) { (group, memberCount) ->
                            val oppName = state.availableOppositions.find { it.id == group.oppositionTypeId }?.name
                            GroupCard(
                                group = group,
                                memberCount = memberCount,
                                oppositionName = oppName,
                                onClick = { onGroupClick?.invoke(group.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Individual group card
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupCard(
    group: TrainerGroup,
    memberCount: Int,
    oppositionName: String?,
    onClick: () -> Unit
) {
    val isInactive = !group.isActive

    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.elevatedCardElevation(
            defaultElevation = if (isInactive) 0.dp else 2.dp
        ),
        colors = if (isInactive) {
            CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        } else {
            CardDefaults.elevatedCardColors()
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = group.name,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isInactive) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )

                    if (isInactive) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "Inactivo",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.People,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$memberCount miembro${if (memberCount != 1) "s" else ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (group.maxMembers != null) {
                        Text(
                            text = " / ${group.maxMembers}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Code,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Código: ${group.invitationCode}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Opposition badge
                if (group.oppositionTypeId != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = oppositionName ?: "Oposición asignada",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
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
 * Empty state when no groups exist
 */
@Composable
private fun EmptyGroupsContent(
    onCreateGroup: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Groups,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "No tienes grupos todavía",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Crea tu primer grupo para organizar a tus clientes",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onCreateGroup,
            shape = ButtonShape
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Crear Grupo")
        }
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
            text = "Error al cargar grupos",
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
 * Create group dialog with opposition selection and search
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateGroupDialog(
    name: String,
    description: String,
    maxMembers: String,
    availableOppositions: List<Opposition>,
    selectedOppositionId: String?,
    isCreating: Boolean,
    error: String?,
    onNameChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onMaxMembersChange: (String) -> Unit,
    onOppositionChange: (String?) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var expandedOpposition by remember { mutableStateOf(false) }
    var oppositionSearch by remember { mutableStateOf("") }
    val selectedOpposition = availableOppositions.find { it.id == selectedOppositionId }
    val filteredOppositions = remember(oppositionSearch, availableOppositions) {
        if (oppositionSearch.isBlank()) availableOppositions
        else availableOppositions.filter { it.name.contains(oppositionSearch, ignoreCase = true) }
    }

    AppDialog(
        title = "Crear grupo",
        subtitle = "Agrupa a tus clientes y comparte un único código de invitación.",
        onDismissRequest = { if (!isCreating) onDismiss() },
        dismissible = !isCreating,
        primaryAction = AppDialogAction(
            label = if (isCreating) "Creando…" else "Crear grupo",
            onClick = onConfirm,
            enabled = !isCreating && name.isNotBlank(),
            loading = isCreating
        ),
        secondaryAction = AppDialogAction(
            label = "Cancelar",
            onClick = onDismiss,
            enabled = !isCreating
        )
    ) {
        FormSection(label = "Datos del grupo") {
            AppTextField(
                value = name,
                onValueChange = onNameChange,
                label = "Nombre",
                placeholder = "Ej.: Grupo A",
                supportingText = "Visible para los miembros",
                singleLine = true,
                enabled = !isCreating
            )

            AppTextField(
                value = description,
                onValueChange = onDescriptionChange,
                label = "Descripción",
                placeholder = "Para qué sirve el grupo",
                supportingText = "Opcional",
                enabled = !isCreating,
                minLines = 2,
                maxLines = 3
            )

            AppTextField(
                value = maxMembers,
                onValueChange = onMaxMembersChange,
                label = "Límite de miembros",
                placeholder = "Ej.: 15",
                supportingText = "Opcional",
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                enabled = !isCreating
            )
        }

        ExposedDropdownMenuBox(
            expanded = expandedOpposition && !isCreating,
            onExpandedChange = { if (!isCreating) expandedOpposition = it }
        ) {
            AppTextField(
                value = selectedOpposition?.name ?: "Sin oposición asignada",
                onValueChange = {},
                readOnly = true,
                enabled = !isCreating,
                label = "Oposición",
                supportingText = "Opcional. Si la asignas, solo podrás añadir " +
                    "clientes con esa oposición.",
                trailingContent = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedOpposition)
                },
                modifier = Modifier.menuAnchor(
                    ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                    true
                )
            )

            ExposedDropdownMenu(
                expanded = expandedOpposition,
                onDismissRequest = {
                    expandedOpposition = false
                    oppositionSearch = ""
                }
            ) {
                AppTextField(
                    value = oppositionSearch,
                    onValueChange = { oppositionSearch = it },
                    placeholder = "Buscar oposición…",
                    leadingIcon = Icons.Default.Search,
                    singleLine = true,
                    modifier = Modifier.padding(
                        horizontal = Spacing.sm,
                        vertical = Spacing.xs
                    )
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Sin oposición asignada") },
                    onClick = {
                        onOppositionChange(null)
                        expandedOpposition = false
                        oppositionSearch = ""
                    }
                )
                filteredOppositions.forEach { opposition ->
                    DropdownMenuItem(
                        text = { Text(opposition.name) },
                        onClick = {
                            onOppositionChange(opposition.id)
                            expandedOpposition = false
                            oppositionSearch = ""
                        }
                    )
                }
                if (filteredOppositions.isEmpty()) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                "Sin resultados",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = {},
                        enabled = false
                    )
                }
            }
        }

        error?.let { FormError(text = it) }
    }
}
