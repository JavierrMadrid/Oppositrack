package com.oppositrack.presentation.group.preview

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape

/**
 * Screen that shows group information before the client joins it.
 * Navigation: TrainerInfoScreen (modal with code) → GroupPreviewScreen → back
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupPreviewScreen(
    viewModel: GroupPreviewViewModel,
    onNavigateBack: () -> Unit,
    onJoined: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Navigate back after successful join
    LaunchedEffect(state.joined) {
        if (state.joined) {
            viewModel.onEvent(GroupPreviewEvent.ClearJoinedFlag)
            onJoined()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Vista previa del grupo") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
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
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                state.error != null && state.group == null -> {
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
                            text = state.error!!,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(24.dp))
                        FilledTonalButton(onClick = onNavigateBack, shape = ButtonShape) {
                            Text("Volver")
                        }
                    }
                }

                state.group != null -> {
                    GroupPreviewContent(
                        group = state.group!!,
                        invitationCode = state.invitationCode,
                        isJoining = state.isJoining,
                        error = state.error,
                        onJoin = { viewModel.onEvent(GroupPreviewEvent.JoinGroup) },
                        onCancel = onNavigateBack
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupPreviewContent(
    group: TrainerGroup,
    invitationCode: String,
    isJoining: Boolean,
    error: String?,
    onJoin: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Group info card
        ModernCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Código: $invitationCode",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!group.description.isNullOrBlank()) {
                    HorizontalDivider()
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = group.description,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                group.maxMembers?.let { max ->
                    HorizontalDivider()
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.People,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Máximo $max miembros",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        // Error banner
        if (error != null) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Action buttons
        Button(
            onClick = onJoin,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = ButtonShape,
            enabled = !isJoining
        ) {
            if (isJoining) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(Icons.Default.GroupAdd, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Unirme al grupo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = ButtonShape,
            enabled = !isJoining
        ) {
            Text(
                text = "Cancelar",
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}
