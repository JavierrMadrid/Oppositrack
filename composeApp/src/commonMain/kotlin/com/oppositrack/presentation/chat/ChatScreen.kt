package com.oppositrack.presentation.chat

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.ChatMessage
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.theme.TextFieldShape
import kotlinx.datetime.TimeZone
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock

/**
 * Chat directo entrenador-cliente (F-16).
 *
 * El hilo se identifica por el otro participante: si el usuario es entrenador,
 * [otherUserId] es el cliente; si es cliente, es su entrenador. El ViewModel
 * resuelve el rol y ambos IDs.
 *
 * @param otherUserId Id del otro participante de la conversación.
 * @param otherUserName Nombre visible del otro participante (para la top bar).
 * @param onNavigateBack Vuelve a la pantalla anterior (perfil del cliente o
 *   ficha del entrenador).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    otherUserId: String,
    otherUserName: String,
    onNavigateBack: () -> Unit,
    viewModel: ChatViewModel = koinViewModel {
        parametersOf(otherUserId, otherUserName)
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ChatScreenContent(
        state = state,
        onEvent = viewModel::onEvent,
        onNavigateBack = onNavigateBack
    )
}

/**
 * Contenido sin ViewModel: útil para previews y pruebas visuales de estados.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreenContent(
    state: ChatState,
    onEvent: (ChatEvent) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }

    // Los errores de envío no deben tapar el hilo: snackbar discreto. En una
    // carga inicial fallida no hay hilo que tapar y se muestra el aviso inline.
    LaunchedEffect(state.error) {
        val error = state.error ?: return@LaunchedEffect
        if (state.messages.isNotEmpty() || state.canSend) {
            snackbarHostState.showSnackbar(error)
            onEvent(ChatEvent.ClearError)
        }
    }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            ChatTopBar(
                title = state.otherUserName.ifBlank { "Chat" },
                subtitle = when {
                    state.otherUserMissing -> "Conversación no disponible"
                    state.isLoading && state.messages.isEmpty() -> "Cargando conversación"
                    state.isTrainer -> "Chat con tu cliente"
                    else -> "Chat con tu entrenador"
                },
                isLoading = state.isLoading,
                onNavigateBack = onNavigateBack,
                onRefresh = { onEvent(ChatEvent.Refresh) }
            )
        },
        bottomBar = {
            // Sin conversación válida no se ofrece escribir: evita un campo muerto.
            if (!state.otherUserMissing) {
                ChatInputBar(
                    input = state.input,
                    isSending = state.isSending,
                    enabled = !state.isLoading,
                    canSend = state.canSend,
                    onInputChanged = { onEvent(ChatEvent.InputChanged(it)) },
                    onSend = { onEvent(ChatEvent.Send) }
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
                state.isLoading && state.messages.isEmpty() -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                state.otherUserMissing -> {
                    ChatNotice(
                        icon = Icons.AutoMirrored.Filled.Chat,
                        title = "No hay conversación",
                        description = state.error
                            ?: "No hay ninguna conversación disponible con este usuario.",
                        onRetry = null
                    )
                }

                state.messages.isEmpty() && state.error != null && !state.canSend -> {
                    ChatNotice(
                        icon = Icons.Default.ErrorOutline,
                        title = "No se pudo cargar el chat",
                        description = state.error,
                        onRetry = { onEvent(ChatEvent.Refresh) }
                    )
                }

                state.messages.isEmpty() -> {
                    EmptyChatState(otherUserName = state.otherUserName)
                }

                else -> {
                    ChatMessageList(state = state)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatTopBar(
    title: String,
    subtitle: String,
    isLoading: Boolean,
    onNavigateBack: () -> Unit,
    onRefresh: () -> Unit
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver"
                )
            }
        },
        actions = {
            IconButton(onClick = onRefresh, enabled = !isLoading) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Actualizar mensajes"
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    )
}

@Composable
private fun ChatMessageList(
    state: ChatState,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val zone = remember { TimeZone.currentSystemDefault() }
    val now = remember(state.messages.size) { Clock.System.now() }
    val dayGroups = remember(state.messages, now) {
        groupChatMessagesByDay(state.messages, now, zone)
    }
    val itemCount = dayGroups.size + state.messages.size

    // Auto-scroll al último mensaje al abrir el hilo y al enviar uno nuevo.
    LaunchedEffect(itemCount) {
        if (itemCount > 0) {
            listState.scrollToItem(itemCount - 1)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = Spacing.lg,
            vertical = Spacing.md
        ),
        // Hilos cortos se apoyan abajo, como en cualquier app de mensajería.
        verticalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.Bottom)
    ) {
        dayGroups.forEach { group ->
            item(key = "day-${group.date}") {
                DaySeparator(label = group.label)
            }
            items(group.messages, key = { it.id }) { message ->
                MessageBubble(
                    message = message,
                    isMine = message.isMine(state.currentUserId.orEmpty()),
                    otherUserName = state.otherUserName,
                    zone = zone
                )
            }
        }
    }
}

@Composable
private fun DaySeparator(label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Text(
                text = label,
                modifier = Modifier.padding(
                    horizontal = Spacing.md,
                    vertical = Spacing.xs
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    otherUserName: String,
    zone: TimeZone
) {
    val bubbleColor = if (isMine) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (isMine) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    val time = formatChatTime(message.createdAt, zone)
    val sender = if (isMine) "Tú" else otherUserName.ifBlank { "La otra persona" }
    val readState = when {
        !isMine -> ""
        message.isRead -> ", leído"
        else -> ", enviado"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        // La burbuja nunca ocupa toda la línea: deja aire para leer el hilo.
        val maxBubbleWidth = maxWidth * 0.82f

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = maxBubbleWidth)
                    .clearAndSetSemantics {
                        contentDescription = "$sender: ${message.content}. $time$readState"
                    },
                shape = MaterialTheme.shapes.medium,
                color = bubbleColor,
                contentColor = contentColor
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = Spacing.md,
                        vertical = Spacing.sm
                    ),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = time,
                            style = MaterialTheme.typography.labelSmall,
                            // V-06 · opaco: sobre burbuja primaria el alpha 0.7
                            // dejaba el contraste en ~3.3:1. El tamaño labelSmall
                            // ya mantiene el tono secundario.
                            color = contentColor
                        )
                        if (isMine) {
                            Icon(
                                imageVector = if (message.isRead) {
                                    Icons.Default.DoneAll
                                } else {
                                    Icons.Default.Done
                                },
                                contentDescription = null,
                                modifier = Modifier.size(Sizes.iconSmall),
                                tint = contentColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChatState(otherUserName: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Chat,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconExtraLarge),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(Spacing.lg))
        Text(
            text = "Aún no hay mensajes. Escribe el primero.",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(Spacing.sm))
        Text(
            text = if (otherUserName.isBlank()) {
                "Solo tú y la otra persona podéis ver esta conversación."
            } else {
                "Solo tú y $otherUserName podéis ver esta conversación."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ChatNotice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onRetry: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconExtraLarge),
            tint = MaterialTheme.colorScheme.error
        )
        Spacer(modifier = Modifier.height(Spacing.lg))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(Spacing.sm))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (onRetry != null) {
            Spacer(modifier = Modifier.height(Spacing.xxl))
            Button(onClick = onRetry, shape = ButtonShape) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(Spacing.sm))
                Text("Reintentar")
            }
        }
    }
}

@Composable
private fun ChatInputBar(
    input: String,
    isSending: Boolean,
    enabled: Boolean,
    canSend: Boolean,
    onInputChanged: (String) -> Unit,
    onSend: () -> Unit
) {
    // IME y barra de navegación se combinan sin sumar dos veces el mismo hueco.
    val insets = WindowInsets.ime.union(WindowInsets.navigationBars)

    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(insets)
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = Spacing.md,
                        vertical = Spacing.sm
                    ),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.Bottom
            ) {
                val showCounter = input.length >= CHAT_MESSAGE_MAX_LENGTH - 100
                val counter: (@Composable () -> Unit)? = if (showCounter) {
                    {
                        Text(
                            text = "${input.length}/$CHAT_MESSAGE_MAX_LENGTH",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End
                        )
                    }
                } else {
                    null
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChanged,
                    modifier = Modifier.weight(1f),
                    enabled = enabled,
                    placeholder = { Text("Escribe un mensaje…") },
                    shape = TextFieldShape,
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    supportingText = counter
                )

                FilledIconButton(
                    onClick = onSend,
                    enabled = canSend,
                    modifier = Modifier.size(Sizes.touchTarget),
                    shape = ButtonShape
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(Sizes.iconMedium)
                                .clearAndSetSemantics {
                                    contentDescription = "Enviando mensaje"
                                },
                            strokeWidth = Sizes.hairline * 2,
                            color = LocalContentColor.current
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Enviar mensaje"
                        )
                    }
                }
            }
        }
    }
}
