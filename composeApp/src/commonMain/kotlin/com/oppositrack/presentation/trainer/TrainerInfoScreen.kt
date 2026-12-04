package com.oppositrack.presentation.trainer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.User
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Screen that shows trainer information to the assigned client.
 * Also shows the client's group memberships and allows joining new groups.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainerInfoScreen(
    viewModel: TrainerInfoViewModel = koinInject(),
    onNavigateBack: (() -> Unit)? = null,
    onNavigateToGroupPreview: ((invitationCode: String) -> Unit)? = null,
    onUnlinkSuccess: (() -> Unit)? = null,
    onNavigateToChat: ((trainerId: String, trainerName: String) -> Unit)? = null,
    onNavigateToGroupPulse: ((groupId: String) -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Dialog state for "join group" code input
    var showJoinGroupDialog by remember { mutableStateOf(false) }
    var groupCodeInput by remember { mutableStateOf("") }
    var groupCodeError by remember { mutableStateOf<String?>(null) }

    // Navigate back when unlink succeeds
    LaunchedEffect(state.unlinkSuccess) {
        if (state.unlinkSuccess) {
            onUnlinkSuccess?.invoke() ?: onNavigateBack?.invoke()
        }
    }

    // Show unlink error as snackbar
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.unlinkError) {
        state.unlinkError?.let {
            snackbarHostState.showSnackbar(it)
        }
    }

    // P-03 · compartir el código del grupo desde la ficha del cliente
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val onCopyGroupCode: (String) -> Unit = { code ->
        clipboardManager.setText(AnnotatedString(code))
        coroutineScope.launch {
            snackbarHostState.showSnackbar("Código copiado")
        }
    }

    if (showJoinGroupDialog) {
        JoinGroupDialog(
            code = groupCodeInput,
            error = groupCodeError,
            onCodeChange = { groupCodeInput = it.uppercase().take(6); groupCodeError = null },
            onConfirm = {
                val code = groupCodeInput.trim().uppercase()
                if (code.length != 6) {
                    groupCodeError = "El código debe tener 6 caracteres"
                } else {
                    showJoinGroupDialog = false
                    groupCodeInput = ""
                    groupCodeError = null
                    onNavigateToGroupPreview?.invoke(code)
                }
            },
            onDismiss = {
                showJoinGroupDialog = false
                groupCodeInput = ""
                groupCodeError = null
            }
        )
    }

    if (state.showUnlinkDialog) {
        UnlinkTrainerDialog(
            trainerName = state.trainer?.name ?: "tu entrenador",
            onConfirm = { viewModel.onEvent(TrainerInfoEvent.ConfirmUnlink) },
            onDismiss = { viewModel.onEvent(TrainerInfoEvent.DismissUnlink) }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Mi Entrenador") },
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack?.invoke() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    if (state.trainer != null && !state.isUnlinking) {
                        if (onNavigateToChat != null) {
                            IconButton(
                                onClick = {
                                    val trainer = state.trainer ?: return@IconButton
                                    onNavigateToChat.invoke(trainer.id, trainer.name)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = "Abrir chat con el entrenador",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = { viewModel.onEvent(TrainerInfoEvent.RequestUnlink) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.LinkOff,
                                contentDescription = "Desvincularse del entrenador",
                                tint = MaterialTheme.colorScheme.error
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
                state.isLoading || state.isUnlinking -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                state.error != null -> {
                    ErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(TrainerInfoEvent.Refresh) }
                    )
                }
                state.trainer != null -> {
                    TrainerInfoContent(
                        trainer = state.trainer!!,
                        groups = state.groups,
                        onJoinGroup = { showJoinGroupDialog = true },
                        onCopyGroupCode = onCopyGroupCode,
                        onOpenGroupPulse = onNavigateToGroupPulse
                    )
                }
            }
        }
    }
}

@Composable
private fun UnlinkTrainerDialog(
    trainerName: String,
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
        title = { Text("Desvincularse del entrenador") },
        text = {
            Text(
                text = "¿Seguro que quieres desvincularte de $trainerName?\n\n" +
                        "Podrás seguir viendo los entrenamientos que te ha asignado, " +
                        "pero ya no aparecerá como tu entrenador.",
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
                Text("Desvincularse")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun TrainerInfoContent(
    trainer: User,
    groups: List<TrainerGroup>,
    onJoinGroup: () -> Unit,
    onCopyGroupCode: (String) -> Unit,
    onOpenGroupPulse: ((String) -> Unit)?
) {
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Trainer Info Card
        ModernCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Información del Entrenador",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                HorizontalDivider()

                InfoRow(icon = Icons.Default.Person, label = "Nombre", value = trainer.name)
                InfoRow(icon = Icons.Default.Email, label = "Email", value = trainer.email)

                trainer.location?.let { location ->
                    HorizontalDivider()
                    InfoRow(icon = Icons.Default.LocationOn, label = "Localidad", value = location)
                }

                trainer.description?.takeIf { it.isNotBlank() }?.let { desc ->
                    HorizontalDivider()
                    InfoRow(icon = Icons.Default.Info, label = "Sobre mí", value = desc)
                }

                if (trainer.socialLinks.isNotEmpty()) {
                    HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Redes sociales",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        trainer.socialLinks.forEach { url ->
                            TextButton(
                                onClick = { runCatching { uriHandler.openUri(url) } },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = url,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }

        // Groups Section
        GroupsSection(
            groups = groups,
            onJoinGroup = onJoinGroup,
            onCopyGroupCode = onCopyGroupCode,
            onOpenGroupPulse = onOpenGroupPulse
        )
    }
}

@Composable
private fun GroupsSection(
    groups: List<TrainerGroup>,
    onJoinGroup: () -> Unit,
    onCopyGroupCode: (String) -> Unit,
    onOpenGroupPulse: ((String) -> Unit)?
) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mis Grupos",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FilledTonalButton(
                    onClick = onJoinGroup,
                    shape = ButtonShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GroupAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Unirme a grupo",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            HorizontalDivider()

            if (groups.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Text(
                        text = "Aún no perteneces a ningún grupo.\nPide a tu entrenador un código de invitación.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                groups.forEach { group ->
                    GroupItem(
                        group = group,
                        onCopyCode = { onCopyGroupCode(group.invitationCode) },
                        onOpenPulse = onOpenGroupPulse?.let { open -> { open(group.id) } }
                    )
                    if (group != groups.last()) {
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupItem(
    group: TrainerGroup,
    onCopyCode: () -> Unit,
    onOpenPulse: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = onOpenPulse != null,
                onClickLabel = "Ver el pulso del grupo"
            ) { onOpenPulse?.invoke() }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Groups,
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = group.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            if (!group.description.isNullOrBlank()) {
                Text(
                    text = group.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }

            // P-03 · código visible y acción de copiar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = ButtonShape
                ) {
                    Text(
                        text = group.invitationCode,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TextButton(
                    onClick = onCopyCode,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Copiar código",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
        if (onOpenPulse != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun JoinGroupDialog(
    code: String,
    error: String?,
    onCodeChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.GroupAdd,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Unirme a un grupo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Introduce el código de invitación de 6 caracteres que te ha proporcionado tu entrenador.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = onCodeChange,
                    label = { Text("Código de grupo") },
                    placeholder = { Text("Ej: ABC123") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { onConfirm() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = ButtonShape,
                enabled = code.isNotBlank()
            ) {
                Text("Ver grupo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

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
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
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

@Composable
private fun ErrorContent(error: String, onRetry: () -> Unit) {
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
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Error al cargar información",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onRetry, shape = ButtonShape) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Reintentar")
        }
    }
}
