package com.oppositrack.presentation.trainer.groupdetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.User
import com.oppositrack.presentation.components.AppDialog
import com.oppositrack.presentation.components.AppDialogAction
import com.oppositrack.presentation.components.AppTextField
import com.oppositrack.presentation.components.FormError
import com.oppositrack.presentation.components.FormSection
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.group.pulse.TrainerGroupPulseCard
import com.oppositrack.presentation.pinned.PinMessageDialog
import com.oppositrack.presentation.pinned.TrainerPinnedMessageCard
import com.oppositrack.presentation.pinned.UnpinPinnedMessageDialog
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.util.formatDayMonthShort
import com.oppositrack.presentation.util.formatWeekRange
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.LocalDate
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Group Detail screen for TRAINER role
 *
 * Shows:
 * - Group information (name, description, invitation code, member count)
 * - List of members with option to remove
 * - Actions: Edit, Delete, Add members
 */
@Composable
fun GroupDetailScreen(
    groupId: String,
    onNavigateBack: () -> Unit,
    onNavigateToGroupSimulation: ((String) -> Unit)? = null
) {
    val viewModel = koinViewModel<GroupDetailViewModel> {
        parametersOf(groupId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.groupDeleted) {
        if (state.groupDeleted) {
            onNavigateBack()
        }
    }

    // P-12 · resultado de duplicar la semana anterior
    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.onEvent(GroupDetailEvent.FeedbackShown)
        }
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
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                    Text(
                        text = if (state.group != null) "Grupo: ${state.group!!.name}" else "Grupo",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    IconButton(
                        onClick = { viewModel.onEvent(GroupDetailEvent.OpenEditDialog) },
                        enabled = !state.isLoading
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Editar grupo"
                        )
                    }
                    IconButton(
                        onClick = { viewModel.onEvent(GroupDetailEvent.OpenDeleteDialog) },
                        enabled = !state.isLoading
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Eliminar grupo"
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (!state.isLoading && state.group != null) {
                FloatingActionButton(
                    onClick = { viewModel.onEvent(GroupDetailEvent.OpenAddMemberDialog) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    shape = ButtonShape
                ) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = "Añadir miembro"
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
            when {
                state.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                state.error != null -> {
                    ErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(GroupDetailEvent.Refresh) }
                    )
                }

                state.group != null -> {
                    GroupDetailContent(
                        state = state,
                        onRemoveMember = { userId ->
                            viewModel.onEvent(GroupDetailEvent.RemoveMember(userId))
                        },
                        onRefreshPinned = {
                            viewModel.onEvent(GroupDetailEvent.RefreshPinned)
                        },
                        onOpenPinDialog = {
                            viewModel.onEvent(GroupDetailEvent.OpenPinDialog)
                        },
                        onRequestUnpinPinned = {
                            viewModel.onEvent(GroupDetailEvent.RequestUnpinPinned)
                        },
                        onNavigateToGroupSimulation = onNavigateToGroupSimulation,
                        onOpenDuplicateWeek = {
                            viewModel.onEvent(GroupDetailEvent.OpenDuplicateWeekDialog)
                        },
                        onRefreshPulse = {
                            viewModel.onEvent(GroupDetailEvent.RefreshPulse)
                        },
                        onCreateChallenge = {
                            viewModel.onEvent(GroupDetailEvent.OpenCreateChallengeDialog)
                        },
                        onDeleteChallenge = {
                            viewModel.onEvent(GroupDetailEvent.RequestDeleteChallenge)
                        }
                    )
                }
            }

            // Loading overlay when operating
            if (state.isOperating) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }

    // P-08 · fijar/editar el mensaje del grupo
    if (state.showPinDialog) {
        PinMessageDialog(
            title = if (state.pinnedMessage == null) {
                "Fijar mensaje del grupo"
            } else {
                "Editar mensaje del grupo"
            },
            initialContent = state.pinnedMessage?.content.orEmpty(),
            isSaving = state.isSavingPinned,
            error = state.pinDialogError,
            onDismiss = { viewModel.onEvent(GroupDetailEvent.DismissPinDialog) },
            onSave = { content -> viewModel.onEvent(GroupDetailEvent.SavePinned(content)) }
        )
    }

    // P-08 · desfijar pide confirmación
    if (state.showUnpinPinnedDialog) {
        UnpinPinnedMessageDialog(
            onConfirm = { viewModel.onEvent(GroupDetailEvent.ConfirmUnpinPinned) },
            onDismiss = { viewModel.onEvent(GroupDetailEvent.DismissUnpinPinned) }
        )
    }

    // P-18 · crear reto colectivo
    if (state.showChallengeDialog) {
        CreateChallengeDialog(
            today = state.today,
            isSaving = state.isCreatingChallenge,
            error = state.challengeDialogError,
            onDismiss = { viewModel.onEvent(GroupDetailEvent.DismissCreateChallengeDialog) },
            onConfirm = { title, description, target, startDate, endDate ->
                viewModel.onEvent(
                    GroupDetailEvent.CreateChallenge(
                        title = title,
                        description = description,
                        targetTrainings = target,
                        startDate = startDate,
                        endDate = endDate
                    )
                )
            }
        )
    }

    // P-18 · borrar el reto pide confirmación
    state.challengeToDelete?.let { challenge ->
        AlertDialog(
            onDismissRequest = { viewModel.onEvent(GroupDetailEvent.DismissDeleteChallenge) },
            icon = {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Eliminar reto") },
            text = {
                Text(
                    "¿Seguro que quieres eliminar el reto \"${challenge.title}\"?\n\n" +
                        "El progreso del grupo dejará de mostrarse, pero los entrenamientos ya completados no se borran."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.onEvent(GroupDetailEvent.ConfirmDeleteChallenge) },
                    enabled = !state.isDeletingChallenge,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.onEvent(GroupDetailEvent.DismissDeleteChallenge) }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    // P-12 · duplicar la semana anterior pide confirmación
    if (state.showDuplicateWeekDialog) {
        DuplicateWeekDialog(
            previousWeekStart = state.previousWeekStart,
            currentWeekStart = state.currentWeekStart,
            isDuplicating = state.isDuplicatingWeek,
            error = state.duplicateWeekError,
            onConfirm = { viewModel.onEvent(GroupDetailEvent.ConfirmDuplicateWeek) },
            onDismiss = { viewModel.onEvent(GroupDetailEvent.DismissDuplicateWeekDialog) }
        )
    }

    // Edit dialog
    if (state.showEditDialog && state.group != null) {
        EditGroupDialog(
            group = state.group!!,
            availableOppositions = state.availableOppositions,
            initialOppositionId = state.editOppositionId,
            canChangeOpposition = state.canChangeOpposition,
            onDismiss = { viewModel.onEvent(GroupDetailEvent.CloseEditDialog) },
            onConfirm = { name, description, maxMembers, oppositionId, clearOpp ->
                viewModel.onEvent(
                    GroupDetailEvent.UpdateGroup(
                        name = name,
                        description = description,
                        maxMembers = maxMembers,
                        oppositionTypeId = oppositionId,
                        clearOpposition = clearOpp
                    )
                )
            }
        )
    }

    // Delete confirmation dialog
    if (state.showDeleteDialog && state.group != null) {
        AlertDialog(
            onDismissRequest = { viewModel.onEvent(GroupDetailEvent.CloseDeleteDialog) },
            title = { Text("Eliminar grupo") },
            text = {
                Text(
                    "¿Estás seguro de que quieres eliminar el grupo \"${state.group!!.name}\"?\n\n" +
                            "Esta acción no se puede deshacer. Los miembros perderán acceso al grupo."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.onEvent(GroupDetailEvent.DeleteGroup) },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.onEvent(GroupDetailEvent.CloseDeleteDialog) }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Add member dialog
    if (state.showAddMemberDialog) {
        AddMemberDialog(
            availableClients = state.availableClients,
            isLoading = state.isLoadingClients,
            groupOppositionName = state.oppositionName,
            onDismiss = { viewModel.onEvent(GroupDetailEvent.CloseAddMemberDialog) },
            onAddMember = { userId ->
                viewModel.onEvent(GroupDetailEvent.AddMember(userId))
            }
        )
    }
}

/**
 * Main content showing group details and members
 */
@Composable
private fun GroupDetailContent(
    state: GroupDetailState,
    onRemoveMember: (String) -> Unit,
    onRefreshPinned: () -> Unit,
    onOpenPinDialog: () -> Unit,
    onRequestUnpinPinned: () -> Unit,
    onNavigateToGroupSimulation: ((String) -> Unit)?,
    onOpenDuplicateWeek: () -> Unit,
    onRefreshPulse: () -> Unit,
    onCreateChallenge: () -> Unit,
    onDeleteChallenge: () -> Unit
) {
    val group = state.group!!
    val hasOpposition = group.oppositionTypeId != null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Group info card
        item {
            GroupInfoCard(group = group, oppositionName = state.oppositionName)
        }

        // P-18 · pulso del grupo y reto colectivo
        item {
            TrainerGroupPulseCard(
                pulse = state.pulse,
                isLoading = state.isLoadingPulse,
                error = state.pulseError,
                actionError = state.challengeActionError,
                isDeleting = state.isDeletingChallenge,
                onRetry = onRefreshPulse,
                onCreateChallenge = onCreateChallenge,
                onDeleteChallenge = onDeleteChallenge
            )
        }

        // P-08 · mensaje fijado del grupo
        item {
            TrainerPinnedMessageCard(
                message = state.pinnedMessage,
                isLoading = state.isLoadingPinned,
                error = state.pinnedError,
                actionError = state.pinnedActionError,
                onRetry = onRefreshPinned,
                onPin = onOpenPinDialog,
                onEdit = onOpenPinDialog,
                onUnpin = onRequestUnpinPinned,
                emptyDescription = "Fija un mensaje para todo el grupo: lo verán " +
                    "destacado en su Inicio. Puedes cambiarlo o quitarlo cuando quieras."
            )
        }

        // Simulation section
        item {
            ModernCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Simulación de Pruebas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    if (!hasOpposition) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Para crear simulaciones de prueba para el grupo, primero debes asociar una oposición al grupo (edita el grupo).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = { onNavigateToGroupSimulation?.invoke(group.id) },
                        enabled = hasOpposition && onNavigateToGroupSimulation != null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = ButtonShape
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Assignment,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Crear Simulación de Prueba")
                    }
                }
            }
        }

        // P-12 · duplicar la semana anterior
        item {
            DuplicateWeekCard(
                previousWeekStart = state.previousWeekStart,
                currentWeekStart = state.currentWeekStart,
                isDuplicating = state.isDuplicatingWeek,
                enabled = !state.isOperating,
                onDuplicate = onOpenDuplicateWeek
            )
        }

        // Members section header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Miembros (${state.members.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                state.group.maxMembers?.let { max ->
                    Text(
                        text = "${state.members.size}/$max",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Members list
        if (state.members.isEmpty()) {
            item {
                EmptyMembersContent()
            }
        } else {
            items(state.members) { member ->
                MemberCard(
                    member = member,
                    onRemove = { onRemoveMember(member.id) }
                )
            }
        }
    }
}

/**
 * Card showing group information
 */
@Composable
private fun GroupInfoCard(
    group: com.oppositrack.domain.model.TrainerGroup,
    oppositionName: String?
) {
    val clipboardManager = LocalClipboardManager.current
    var showCopiedSnackbar by remember { mutableStateOf(false) }

    ModernCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Información del Grupo",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Estado",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = if (group.isActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = if (group.isActive) "Activo" else "Inactivo",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = if (group.isActive) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            // Description
            group.description?.let { description ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Descripción",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // Opposition
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Oposición",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (group.oppositionTypeId != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = oppositionName ?: "Oposición asignada",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Sin oposición asignada",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider()

            // Invitation code
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Código de Invitación",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = ButtonShape
                    ) {
                        Text(
                            text = group.invitationCode,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(group.invitationCode))
                            showCopiedSnackbar = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copiar código"
                        )
                    }
                }

                if (showCopiedSnackbar) {
                    LaunchedEffect(Unit) {
                        kotlinx.coroutines.delay(2000)
                        showCopiedSnackbar = false
                    }
                    Text(
                        text = "✓ Código copiado",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

/**
 * Card for individual member
 */
@Composable
private fun MemberCard(
    member: User,
    onRemove: () -> Unit
) {
    var showRemoveDialog by remember { mutableStateOf(false) }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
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
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = member.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = member.email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = { showRemoveDialog = true }) {
                Icon(
                    imageVector = Icons.Default.RemoveCircle,
                    contentDescription = "Eliminar del grupo",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    // Remove confirmation dialog
    if (showRemoveDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveDialog = false },
            title = { Text("Eliminar miembro") },
            text = {
                Text("¿Eliminar a ${member.name} del grupo?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemove()
                        showRemoveDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

/**
 * Empty state when no members
 */
@Composable
private fun EmptyMembersContent() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.People,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            Text(
                text = "Sin miembros todavía",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Añade clientes al grupo para empezar",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
            text = "Error",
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
 * Dialog to edit group with opposition selector and search
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditGroupDialog(
    group: com.oppositrack.domain.model.TrainerGroup,
    availableOppositions: List<Opposition>,
    initialOppositionId: String?,
    canChangeOpposition: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String?, Int?, String?, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(group.name) }
    var description by remember { mutableStateOf(group.description ?: "") }
    var maxMembers by remember { mutableStateOf(group.maxMembers?.toString() ?: "") }
    var selectedOppositionId by remember { mutableStateOf(initialOppositionId) }
    var expandedOpposition by remember { mutableStateOf(false) }
    var oppositionSearch by remember { mutableStateOf("") }

    val selectedOpposition = availableOppositions.find { it.id == selectedOppositionId }
    val filteredOppositions = remember(oppositionSearch, availableOppositions) {
        if (oppositionSearch.isBlank()) availableOppositions
        else availableOppositions.filter { it.name.contains(oppositionSearch, ignoreCase = true) }
    }

    AppDialog(
        title = "Editar grupo",
        subtitle = "Cambia el nombre, el aforo o la oposición del grupo.",
        onDismissRequest = onDismiss,
        primaryAction = AppDialogAction(
            label = "Guardar cambios",
            onClick = {
                if (name.isNotBlank()) {
                    val clearOpp = canChangeOpposition &&
                        initialOppositionId != null &&
                        selectedOppositionId == null
                    onConfirm(
                        name,
                        description.ifBlank { null },
                        maxMembers.toIntOrNull(),
                        if (canChangeOpposition) selectedOppositionId else initialOppositionId,
                        clearOpp
                    )
                }
            },
            enabled = name.isNotBlank()
        ),
        secondaryAction = AppDialogAction(
            label = "Cancelar",
            onClick = onDismiss
        )
    ) {
        FormSection(label = "Datos del grupo") {
            AppTextField(
                value = name,
                onValueChange = { name = it },
                label = "Nombre",
                singleLine = true
            )

            AppTextField(
                value = description,
                onValueChange = { description = it },
                label = "Descripción",
                supportingText = "Opcional",
                minLines = 2,
                maxLines = 4
            )

            AppTextField(
                value = maxMembers,
                onValueChange = { if (it.isEmpty() || it.toIntOrNull() != null) maxMembers = it },
                label = "Máximo de miembros",
                supportingText = "Opcional",
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }

        if (!canChangeOpposition) {
            // Con miembros dentro, la oposición queda bloqueada.
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = MaterialTheme.shapes.small
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconSmall),
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = "No se puede cambiar la oposición mientras el grupo tenga miembros.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        ExposedDropdownMenuBox(
            expanded = expandedOpposition && canChangeOpposition,
            onExpandedChange = { if (canChangeOpposition) expandedOpposition = it }
        ) {
            AppTextField(
                value = selectedOpposition?.name ?: "Sin oposición asignada",
                onValueChange = {},
                readOnly = true,
                enabled = canChangeOpposition,
                label = "Oposición",
                supportingText = if (canChangeOpposition) {
                    "Si la asignas, solo podrás añadir clientes con esa misma oposición."
                } else {
                    null
                },
                trailingContent = {
                    if (canChangeOpposition) {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedOpposition)
                    } else {
                        Icon(imageVector = Icons.Default.Lock, contentDescription = null)
                    }
                },
                modifier = Modifier.menuAnchor(
                    ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                    canChangeOpposition
                )
            )
            if (canChangeOpposition) {
                ExposedDropdownMenu(
                    expanded = expandedOpposition,
                    onDismissRequest = {
                        expandedOpposition = false
                        oppositionSearch = ""
                    }
                ) {
                    // Búsqueda dentro del desplegable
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
                            selectedOppositionId = null
                            expandedOpposition = false
                            oppositionSearch = ""
                        }
                    )
                    filteredOppositions.forEach { opposition ->
                        DropdownMenuItem(
                            text = { Text(opposition.name) },
                            onClick = {
                                selectedOppositionId = opposition.id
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
        }
    }
}

/**
 * Dialog to add members
 */
@Composable
private fun AddMemberDialog(
    availableClients: List<User>,
    isLoading: Boolean,
    groupOppositionName: String?,
    onDismiss: () -> Unit,
    onAddMember: (String) -> Unit
) {
    AppDialog(
        title = "Añadir miembros",
        subtitle = if (groupOppositionName != null) {
            "Solo aparecen clientes con la oposición $groupOppositionName. Toca uno para sumarlo al grupo."
        } else {
            "Toca un cliente para sumarlo al grupo."
        },
        onDismissRequest = onDismiss,
        primaryAction = AppDialogAction(
            label = "Listo",
            onClick = onDismiss
        )
    ) {
        when {
            isLoading -> Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Sizes.iconSmall),
                    strokeWidth = 2.dp
                )
                Text(
                    text = "Cargando clientes…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            availableClients.isEmpty() -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Spacing.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Icon(
                    imageVector = Icons.Default.People,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.touchTarget),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (groupOppositionName != null) {
                        "No hay clientes con la oposición \"$groupOppositionName\" disponibles"
                    } else {
                        "Todos tus clientes ya son miembros"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            else -> FormSection(
                label = "Clientes disponibles",
                helpingText = "${availableClients.size} sin añadir"
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(Sizes.hairline, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    LazyColumn(modifier = Modifier.height(280.dp)) {
                        items(availableClients) { client ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Button) { onAddMember(client.id) }
                                    .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                                ) {
                                    Text(
                                        text = client.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = client.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Añadir a ${client.name}",
                                    tint = MaterialTheme.colorScheme.primary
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
 * P-12 · tarjeta para copiar la semana anterior del grupo en la actual.
 * Muestra el rango origen → destino para que el entrenador no confunda la
 * semana que se duplica.
 */
@Composable
internal fun DuplicateWeekCard(
    previousWeekStart: LocalDate?,
    currentWeekStart: LocalDate?,
    isDuplicating: Boolean,
    enabled: Boolean,
    onDuplicate: () -> Unit
) {
    val hasWeek = previousWeekStart != null && currentWeekStart != null
    ModernCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Duplicar la semana anterior",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = "Copia en la semana actual los entrenamientos de la semana " +
                    "pasada, con sus ejercicios y la misma hora. Las notas no se copian.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (previousWeekStart != null && currentWeekStart != null) {
                Text(
                    text = "De la semana del ${formatWeekRange(previousWeekStart)} " +
                        "a la del ${formatWeekRange(currentWeekStart)}",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            OutlinedButton(
                onClick = onDuplicate,
                modifier = Modifier.fillMaxWidth(),
                enabled = hasWeek && enabled && !isDuplicating
            ) {
                if (isDuplicating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                } else {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    if (isDuplicating) {
                        "Duplicando..."
                    } else {
                        "Duplicar semana anterior"
                    }
                )
            }
        }
    }
}

/**
 * P-12 · confirmación explícita del sentido de la copia (semana anterior →
 * semana actual), con el error del caso de uso dentro del diálogo.
 */
@Composable
private fun DuplicateWeekDialog(
    previousWeekStart: LocalDate?,
    currentWeekStart: LocalDate?,
    isDuplicating: Boolean,
    error: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isDuplicating) onDismiss() },
        icon = {
            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null)
        },
        title = { Text("Duplicar la semana anterior") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (previousWeekStart != null && currentWeekStart != null) {
                        "Se copiarán los entrenamientos de la semana del " +
                            "${formatWeekRange(previousWeekStart)} en la semana del " +
                            "${formatWeekRange(currentWeekStart)}."
                    } else {
                        "Se copiarán los entrenamientos de la semana anterior en la " +
                            "semana actual."
                    }
                )
                Text(
                    text = "Se mantienen la hora y los ejercicios. Las copias nacen " +
                        "como programadas y sin resultados.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                error?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isDuplicating) {
                if (isDuplicating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Duplicar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDuplicating) {
                Text("Cancelar")
            }
        }
    )
}


/**
 * P-18 · diálogo para crear un reto colectivo.
 *
 * Pide título, descripción opcional, objetivo de entrenamientos y ventana de
 * fechas. La validación se muestra dentro del propio diálogo y el error del
 * caso de uso (permisos, red) se pinta en el mismo sitio, sin cerrar.
 */
@Composable
private fun CreateChallengeDialog(
    today: LocalDate,
    isSaving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (title: String, description: String?, target: Int, start: LocalDate, end: LocalDate) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf(today) }
    var endDate by remember {
        mutableStateOf(LocalDate.fromEpochDays(today.toEpochDays() + 6))
    }
    var localError by remember { mutableStateOf<String?>(null) }
    var dateField by remember { mutableStateOf<ChallengeDateField?>(null) }

    val titleError = localError?.takeIf { it.contains("título", ignoreCase = true) }
    val targetError = localError?.takeIf { it.contains("objetivo", ignoreCase = true) }
    val datesError = localError?.takeIf { it.contains("fecha", ignoreCase = true) }
    val otherError = localError?.takeIf {
        it !== titleError && it !== targetError && it !== datesError
    }

    AppDialog(
        title = "Nuevo reto del grupo",
        eyebrow = "Reto colectivo",
        subtitle = "Cuenta los entrenamientos completados por el grupo durante los " +
            "7 días del reto. No compara marcas.",
        onDismissRequest = { if (!isSaving) onDismiss() },
        dismissible = !isSaving,
        primaryAction = AppDialogAction(
            label = "Crear reto",
            onClick = {
                val target = targetText.toIntOrNull()
                localError = when {
                    title.isBlank() -> "El título del reto es obligatorio"
                    target == null || target <= 0 ->
                        "El objetivo debe ser mayor que cero"
                    endDate.toEpochDays() - startDate.toEpochDays() != 6L ->
                        "El reto debe durar 7 días: la fecha de fin debe ser " +
                            "6 días después del inicio"
                    else -> null
                }
                if (localError == null) {
                    onConfirm(
                        title.trim(),
                        description.trim().takeIf { it.isNotEmpty() },
                        target!!,
                        startDate,
                        endDate
                    )
                }
            },
            enabled = !isSaving,
            loading = isSaving
        ),
        secondaryAction = AppDialogAction(
            label = "Cancelar",
            onClick = onDismiss,
            enabled = !isSaving
        )
    ) {
        FormSection(label = "Reto") {
            AppTextField(
                value = title,
                onValueChange = {
                    title = it.take(120)
                    localError = null
                },
                label = "Título",
                placeholder = "Ej.: 30 días sin fallar",
                supportingText = titleError,
                counter = "${title.length}/120",
                isError = titleError != null,
                singleLine = true,
                enabled = !isSaving
            )

            AppTextField(
                value = description,
                onValueChange = {
                    description = it.take(500)
                    localError = null
                },
                label = "Descripción",
                supportingText = "Opcional",
                counter = "${description.length}/500",
                enabled = !isSaving,
                minLines = 2,
                maxLines = 4
            )

            AppTextField(
                value = targetText,
                onValueChange = {
                    targetText = it.filter(Char::isDigit).take(5)
                    localError = null
                },
                label = "Objetivo de entrenamientos",
                placeholder = "Ej.: 30",
                supportingText = targetError ?: "Entrenamientos que debe completar el grupo",
                isError = targetError != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                enabled = !isSaving
            )
        }

        FormSection(
            label = "Fechas",
            helpingText = "El reto dura 7 días. Al cambiar el inicio, el fin se ajusta solo."
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                DateFieldButton(
                    label = "Inicio",
                    date = startDate,
                    enabled = !isSaving,
                    modifier = Modifier.weight(1f),
                    onClick = { dateField = ChallengeDateField.START }
                )
                DateFieldButton(
                    label = "Fin",
                    date = endDate,
                    enabled = !isSaving,
                    modifier = Modifier.weight(1f),
                    onClick = { dateField = ChallengeDateField.END }
                )
            }

            datesError?.let { FormError(text = it) }
        }

        otherError?.let { FormError(text = it) }
        error?.let { FormError(text = it) }
    }

    dateField?.let { field ->
        ChallengeDatePickerDialog(
            initialDate = if (field == ChallengeDateField.START) startDate else endDate,
            onDateSelected = { picked ->
                if (field == ChallengeDateField.START) {
                    startDate = picked
                    // Reto semanal: el fin sigue al inicio a 7 días.
                    endDate = LocalDate.fromEpochDays(picked.toEpochDays() + 6)
                } else {
                    endDate = picked
                }
                localError = null
            },
            onDismiss = { dateField = null }
        )
    }
}

private enum class ChallengeDateField { START, END }

@Composable
private fun DateFieldButton(
    label: String,
    date: LocalDate,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape,
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Default.CalendarMonth,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "$label: ${formatDayMonthShort(date)}",
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChallengeDatePickerDialog(
    initialDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDate
            .atStartOfDayIn(TimeZone.UTC)
            .toEpochMilliseconds()
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val picked = Instant.fromEpochMilliseconds(millis)
                            .toLocalDateTime(TimeZone.UTC)
                            .date
                        onDateSelected(picked)
                        onDismiss()
                    }
                },
                enabled = datePickerState.selectedDateMillis != null
            ) {
                Text("Aceptar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}
