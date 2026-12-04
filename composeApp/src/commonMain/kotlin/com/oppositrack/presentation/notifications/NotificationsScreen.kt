package com.oppositrack.presentation.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.Notification
import com.oppositrack.domain.model.NotificationType
import com.oppositrack.presentation.theme.ButtonShape
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    viewModel: NotificationsViewModel = koinViewModel(),
    onBack: () -> Unit,
    onNotificationClick: (Notification) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showDeleteConfirm by remember { mutableStateOf(false) }


    // Confirmation dialog for delete all
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null) },
            title = { Text("Limpiar notificaciones") },
            text = { Text("Se eliminarán todas las notificaciones de forma permanente. ¿Continuar?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.onEvent(NotificationsEvent.DeleteAll)
                        showDeleteConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    )
                ) {
                    Text("Eliminar todo")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Notificaciones") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    if (state.unreadCount > 0) {
                        IconButton(onClick = { viewModel.onEvent(NotificationsEvent.MarkAllRead) }) {
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = "Marcar todo leído"
                            )
                        }
                    }
                    if (state.notifications.isNotEmpty()) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                imageVector = Icons.Default.DeleteForever,
                                contentDescription = "Limpiar notificaciones"
                            )
                        }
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
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                state.error != null -> {
                    NotificationsError(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(NotificationsEvent.Refresh) }
                    )
                }
                state.notifications.isEmpty() -> {
                    NotificationsEmpty()
                }
                else -> {
                    NotificationsList(
                        notifications = state.notifications,
                        onMarkRead = { id -> viewModel.onEvent(NotificationsEvent.MarkRead(id)) },
                        onNotificationClick = onNotificationClick
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationsList(
    notifications: List<Notification>,
    onMarkRead: (String) -> Unit,
    onNotificationClick: (Notification) -> Unit
) {
    val now = Clock.System.now()

    val grouped = notifications.groupBy { notif ->
        val age = now - notif.createdAt
        when {
            age < 1.days -> "Hoy"
            age < 2.days -> "Ayer"
            age < 7.days -> "Esta semana"
            else -> "Anteriores"
        }
    }

    val sectionOrder = listOf("Hoy", "Ayer", "Esta semana", "Anteriores")

    LazyColumn(
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        sectionOrder.forEach { section ->
            val items = grouped[section] ?: return@forEach

            item {
                Text(
                    text = section,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            items(items, key = { it.id }) { notification ->
                NotificationItem(
                    notification = notification,
                    onMarkRead = onMarkRead,
                    onNotificationClick = onNotificationClick
                )
            }
        }
    }
}

@Composable
private fun NotificationItem(
    notification: Notification,
    onMarkRead: (String) -> Unit,
    onNotificationClick: (Notification) -> Unit
) {
    val containerColor = if (notification.isRead) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
    }

    Surface(
        onClick = {
            // El item siempre avisa del click; si era informativa no habrá navegación.
            if (!notification.isRead) onMarkRead(notification.id)
            onNotificationClick(notification)
        },
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Icon with type color
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(notificationColor(notification.type).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = notificationIcon(notification.type),
                    contentDescription = null,
                    tint = notificationColor(notification.type),
                    modifier = Modifier.size(22.dp)
                )
            }

            // Text content
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notification.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (notification.isRead) FontWeight.Normal else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = notification.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatRelativeTime(notification.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }

            // Unread indicator dot
            if (!notification.isRead) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(top = 4.dp)
                )
            }
        }
    }

    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
private fun NotificationsEmpty() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.NotificationsNone,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Sin notificaciones",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Aquí aparecerán los entrenamientos y novedades de tu entrenador",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun NotificationsError(error: String, onRetry: () -> Unit) {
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
            text = "Error al cargar notificaciones",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = error,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRetry, shape = ButtonShape) {
            Icon(Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Reintentar")
        }
    }
}

// ============================================================================
// Helpers
// ============================================================================

@Composable
private fun notificationIcon(type: NotificationType): ImageVector = when (type) {
    NotificationType.TRAINING_ASSIGNED -> Icons.Default.FitnessCenter
    NotificationType.TRAINING_UPDATED -> Icons.Default.Edit
    NotificationType.TRAINING_COMPLETED -> Icons.Default.CheckCircle
    NotificationType.TRAINING_REMINDER -> Icons.Default.Alarm
    NotificationType.COMMENT_ADDED -> Icons.AutoMirrored.Filled.Comment
    NotificationType.GROUP_INVITATION -> Icons.Default.Group
    NotificationType.PROGRESS_MILESTONE -> Icons.Default.EmojiEvents
    NotificationType.SUBSCRIPTION_EXPIRING -> Icons.Default.Warning
    NotificationType.TEST_RESULT_ADDED -> Icons.Default.Assessment
    NotificationType.ADJUSTMENT_REQUESTED -> Icons.Default.Edit
    NotificationType.ADJUSTMENT_RESOLVED -> Icons.Default.CheckCircle
    NotificationType.CHECKLIST_REMINDER -> Icons.Default.CheckCircle
    NotificationType.CHALLENGE_COMPLETED -> Icons.Default.EmojiEvents
    NotificationType.GENERAL -> Icons.Default.Info
}

@Composable
private fun notificationColor(type: NotificationType) = when (type) {
    NotificationType.TRAINING_ASSIGNED -> MaterialTheme.colorScheme.primary
    NotificationType.TRAINING_UPDATED -> MaterialTheme.colorScheme.tertiary
    NotificationType.TRAINING_COMPLETED -> MaterialTheme.colorScheme.secondary
    NotificationType.TRAINING_REMINDER -> MaterialTheme.colorScheme.primary
    NotificationType.COMMENT_ADDED -> MaterialTheme.colorScheme.tertiary
    NotificationType.GROUP_INVITATION -> MaterialTheme.colorScheme.secondary
    NotificationType.PROGRESS_MILESTONE -> MaterialTheme.colorScheme.secondary
    NotificationType.SUBSCRIPTION_EXPIRING -> MaterialTheme.colorScheme.error
    NotificationType.TEST_RESULT_ADDED -> MaterialTheme.colorScheme.primary
    NotificationType.ADJUSTMENT_REQUESTED -> MaterialTheme.colorScheme.tertiary
    NotificationType.ADJUSTMENT_RESOLVED -> MaterialTheme.colorScheme.secondary
    NotificationType.CHECKLIST_REMINDER -> MaterialTheme.colorScheme.primary
    NotificationType.CHALLENGE_COMPLETED -> MaterialTheme.colorScheme.secondary
    NotificationType.GENERAL -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun formatRelativeTime(instant: Instant): String {
    val now = Clock.System.now()
    val elapsed = now - instant
    return when {
        elapsed < 1.minutes -> "Ahora mismo"
        elapsed < 1.hours -> "${elapsed.inWholeMinutes} min"
        elapsed < 1.days -> "${elapsed.inWholeHours} h"
        elapsed < 7.days -> "${elapsed.inWholeDays} d"
        else -> {
            val dt = instant.toEpochMilliseconds()
            // Fallback: show day/month
            val d = Instant.fromEpochMilliseconds(dt)
                .toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault())
            "${d.day}/${d.month.number}"
        }
    }
}
