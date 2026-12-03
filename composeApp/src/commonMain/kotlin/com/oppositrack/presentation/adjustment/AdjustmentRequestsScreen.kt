package com.oppositrack.presentation.adjustment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.AdjustmentRequest
import com.oppositrack.domain.model.AdjustmentStatus
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import org.koin.compose.viewmodel.koinViewModel

/**
 * P-07 · solicitudes de ajuste.
 *
 * Una sola ruta para los dos roles. El entrenador ve la cola de solicitudes
 * pendientes y puede resolverlas o descartarlas; el cliente ve su historial y
 * puede cancelar las que siguen pendientes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdjustmentRequestsScreen(
    viewModel: AdjustmentRequestsViewModel = koinViewModel(),
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val message = state.feedbackMessage ?: state.actionError
    LaunchedEffect(message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.onEvent(AdjustmentRequestsEvent.MessageShown)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(if (state.isTrainer) "Solicitudes de ajuste" else "Mis solicitudes")
                },
                windowInsets = WindowInsets(0),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .semantics { contentDescription = "Cargando solicitudes" }
                    )
                }

                state.error != null -> {
                    ErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(AdjustmentRequestsEvent.Refresh) },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                state.isTrainer && state.pending.isEmpty() -> {
                    EmptyContent(
                        title = "No hay solicitudes pendientes",
                        subtitle = "Cuando un cliente pida un ajuste, aparecerá aquí para que puedas responderle.",
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                state.isClient && state.history.isEmpty() -> {
                    EmptyContent(
                        title = "Todavía no has pedido ningún ajuste",
                        subtitle = "Si no puedes entrenar algún día o necesitas cambiar la carga, avisa a tu entrenador desde el detalle del entrenamiento.",
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                state.isTrainer -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        item(key = "queue-heading") {
                            Text(
                                text = if (state.pendingCount == 1) {
                                    "1 solicitud sin responder"
                                } else {
                                    "${state.pendingCount} solicitudes sin responder"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(state.pending, key = { it.id }) { request ->
                            PendingAdjustmentCard(
                                request = request,
                                onResolve = {
                                    viewModel.onEvent(
                                        AdjustmentRequestsEvent.StartResolve(
                                            request = request,
                                            status = AdjustmentStatus.RESOLVED
                                        )
                                    )
                                },
                                onDismissRequest = {
                                    viewModel.onEvent(
                                        AdjustmentRequestsEvent.StartResolve(
                                            request = request,
                                            status = AdjustmentStatus.DISMISSED
                                        )
                                    )
                                }
                            )
                        }
                    }
                }

                state.isClient -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        items(state.history, key = { it.id }) { request ->
                            HistoryAdjustmentCard(
                                request = request,
                                onCancel = {
                                    viewModel.onEvent(AdjustmentRequestsEvent.StartCancel(request))
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Diálogo de respuesta del entrenador (resolver o descartar)
    state.resolveRequest?.let { request ->
        val status = state.resolveStatus ?: return@let
        ResolveAdjustmentDialog(
            request = request,
            status = status,
            note = state.resolutionNote,
            isSubmitting = state.isResponding,
            error = state.resolveError,
            onNoteChange = {
                viewModel.onEvent(AdjustmentRequestsEvent.ResolutionNoteChanged(it))
            },
            onConfirm = { viewModel.onEvent(AdjustmentRequestsEvent.ConfirmResolve) },
            onDismiss = { viewModel.onEvent(AdjustmentRequestsEvent.DismissResolveDialog) }
        )
    }

    // Confirmación de cancelación del cliente
    state.cancelRequest?.let { request ->
        CancelAdjustmentDialog(
            request = request,
            isCancelling = state.isCancelling,
            onConfirm = { viewModel.onEvent(AdjustmentRequestsEvent.ConfirmCancel) },
            onDismiss = { viewModel.onEvent(AdjustmentRequestsEvent.DismissCancelDialog) }
        )
    }
}

// =============================================================================
// TARJETAS
// =============================================================================

/** Solicitud pendiente en la cola del entrenador, con sus dos acciones. */
@Composable
private fun PendingAdjustmentCard(
    request: AdjustmentRequest,
    onResolve: () -> Unit,
    onDismissRequest: () -> Unit
) {
    ModernCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(Sizes.iconLarge)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = request.clientName ?: "Tu cliente",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatAdjustmentDateTime(request.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ReasonChip(reason = request.reason.label)
        }

        request.message?.takeIf { it.isNotBlank() }?.let { message ->
            Spacer(modifier = Modifier.height(Spacing.sm))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (request.trainingId != null) {
            Spacer(modifier = Modifier.height(Spacing.sm))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(Sizes.iconSmall)
                )
                Text(
                    text = "Sobre una sesión concreta",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(Spacing.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onDismissRequest,
                modifier = Modifier.heightIn(min = Sizes.touchTarget)
            ) {
                Text("Descartar")
            }

            Button(
                onClick = onResolve,
                shape = ButtonShape,
                modifier = Modifier.heightIn(min = Sizes.touchTarget)
            ) {
                Text("Resolver")
            }
        }
    }
}

/** Solicitud del historial del cliente, con estado y nota de resolución. */
@Composable
private fun HistoryAdjustmentCard(
    request: AdjustmentRequest,
    onCancel: () -> Unit
) {
    ModernCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = request.reason.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = formatAdjustmentDateTime(request.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            StatusChip(status = request.status)
        }

        request.message?.takeIf { it.isNotBlank() }?.let { message ->
            Spacer(modifier = Modifier.height(Spacing.sm))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val resolutionNote = request.resolutionNote?.takeIf { it.isNotBlank() }
        if (resolutionNote != null) {
            Spacer(modifier = Modifier.height(Spacing.md))
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(Spacing.md)) {
                    Text(
                        text = "Respuesta de tu entrenador",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(Spacing.xs))
                    Text(
                        text = resolutionNote,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        request.resolvedAt?.let { resolvedAt ->
            Spacer(modifier = Modifier.height(Spacing.sm))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(Sizes.iconSmall)
                )
                Text(
                    text = "${request.status.label()} el ${formatAdjustmentDateTime(resolvedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (request.status == AdjustmentStatus.PENDING) {
            Spacer(modifier = Modifier.height(Spacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.heightIn(min = Sizes.touchTarget),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Cancelar solicitud")
                }
            }
        }
    }
}

// =============================================================================
// DIÁLOGOS
// =============================================================================

@Composable
private fun ResolveAdjustmentDialog(
    request: AdjustmentRequest,
    status: AdjustmentStatus,
    note: String,
    isSubmitting: Boolean,
    error: String?,
    onNoteChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isResolving = status == AdjustmentStatus.RESOLVED

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        icon = {
            Icon(
                imageVector = if (isResolving) Icons.Default.Schedule else Icons.Default.WarningAmber,
                contentDescription = null
            )
        },
        title = {
            Text(if (isResolving) "Resolver solicitud" else "Descartar solicitud")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(
                    text = (request.clientName ?: "Tu cliente") + " · " + request.reason.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!isResolving) {
                    Text(
                        text = "Tu cliente verá que la solicitud se ha descartado. Puedes explicarle el motivo en la nota.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = onNoteChange,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSubmitting,
                    label = { Text("Nota para tu cliente (opcional)") },
                    supportingText = {
                        Text("${note.length}/${AdjustmentRequestsViewModel.MAX_NOTE_LENGTH}")
                    },
                    minLines = 3,
                    maxLines = 6
                )

                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isSubmitting,
                shape = ButtonShape,
                colors = if (isResolving) {
                    ButtonDefaults.buttonColors()
                } else {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                }
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconSmall),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(if (isResolving) "Resolver" else "Descartar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun CancelAdjustmentDialog(
    request: AdjustmentRequest,
    isCancelling: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isCancelling) onDismiss() },
        icon = { Icon(Icons.Default.WarningAmber, contentDescription = null) },
        title = { Text("¿Cancelar esta solicitud?") },
        text = {
            Text(
                "Tu entrenador dejará de ver la solicitud de «${request.reason.label}». " +
                    "Podrás volver a pedir un ajuste cuando lo necesites."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isCancelling,
                shape = ButtonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                if (isCancelling) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconSmall),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError
                    )
                } else {
                    Text("Sí, cancelar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isCancelling) {
                Text("Volver")
            }
        }
    )
}

// =============================================================================
// CHIPS Y ESTADOS
// =============================================================================

@Composable
private fun ReasonChip(reason: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = reason,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)
        )
    }
}

@Composable
private fun StatusChip(status: AdjustmentStatus) {
    val container = when (status) {
        AdjustmentStatus.PENDING -> MaterialTheme.colorScheme.secondaryContainer
        AdjustmentStatus.RESOLVED -> MaterialTheme.colorScheme.primaryContainer
        AdjustmentStatus.DISMISSED,
        AdjustmentStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val content = when (status) {
        AdjustmentStatus.PENDING -> MaterialTheme.colorScheme.onSecondaryContainer
        AdjustmentStatus.RESOLVED -> MaterialTheme.colorScheme.onPrimaryContainer
        AdjustmentStatus.DISMISSED,
        AdjustmentStatus.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(color = container, contentColor = content, shape = MaterialTheme.shapes.small) {
        Text(
            text = status.label(),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)
        )
    }
}

@Composable
private fun EmptyContent(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Icon(
            imageVector = Icons.Default.Inbox,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(Sizes.iconExtraLarge)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ErrorContent(
    error: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Icon(
            imageVector = Icons.Default.WarningAmber,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(Sizes.iconExtraLarge)
        )
        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(onClick = onRetry, shape = ButtonShape) {
            Text("Reintentar")
        }
    }
}
