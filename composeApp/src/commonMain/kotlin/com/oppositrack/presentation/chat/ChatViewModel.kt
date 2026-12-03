package com.oppositrack.presentation.chat

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.ChatMessage
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.chat.GetChatMessagesUseCase
import com.oppositrack.domain.usecase.chat.MarkChatReadUseCase
import com.oppositrack.domain.usecase.chat.ObserveChatMessagesUseCase
import com.oppositrack.domain.usecase.chat.SendChatMessageUseCase
import kotlinx.coroutines.Job
import kotlin.time.Clock

/** Límite de longitud del mensaje, alineado con el contrato de envío (F-16). */
const val CHAT_MESSAGE_MAX_LENGTH: Int = SendChatMessageUseCase.MAX_CONTENT_LENGTH

/**
 * ViewModel del chat directo entrenador-cliente (F-16).
 *
 * La conversación se identifica por el par (trainerId, clientId). El rol del
 * usuario autenticado decide cuál de los dos IDs es el suyo:
 * - TRAINER: trainerId = yo, clientId = [otherUserId].
 * - CLIENT: clientId = yo, trainerId = [otherUserId].
 *
 * La autorización real la impone RLS en Supabase; aquí solo se resuelve el rol
 * y se ofrecen estados controlados para sesión ausente o conversación inválida.
 */
class ChatViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getChatMessagesUseCase: GetChatMessagesUseCase,
    private val sendChatMessageUseCase: SendChatMessageUseCase,
    private val markChatReadUseCase: MarkChatReadUseCase,
    private val observeChatMessagesUseCase: ObserveChatMessagesUseCase,
    private val otherUserId: String,
    private val otherUserName: String
) : BaseViewModel<ChatState, ChatEvent>() {

    private var trainerId: String? = null
    private var clientId: String? = null
    private var realtimeJob: Job? = null

    override fun initialState() = ChatState(otherUserName = otherUserName)

    init {
        openConversation()
    }

    override fun onEvent(event: ChatEvent) {
        when (event) {
            is ChatEvent.InputChanged -> updateState {
                copy(input = event.value.take(CHAT_MESSAGE_MAX_LENGTH))
            }
            ChatEvent.Send -> sendMessage()
            ChatEvent.Refresh -> refresh()
            ChatEvent.ClearError -> updateState { copy(error = null) }
        }
    }

    /**
     * Resuelve el rol y los participantes del hilo, y carga los mensajes.
     * Nunca lanza: cualquier fallo termina en un estado controlado.
     */
    private fun openConversation() {
        if (otherUserId.isBlank()) {
            updateState {
                copy(
                    isLoading = false,
                    otherUserMissing = true,
                    error = "No hay ninguna conversación disponible con este usuario."
                )
            }
            return
        }

        updateState { copy(isLoading = true, error = null) }

        launch {
            when (val result = getCurrentUserUseCase()) {
                is Result.Success -> {
                    val user = result.data
                    if (user == null) {
                        updateState {
                            copy(
                                isLoading = false,
                                otherUserMissing = true,
                                error = "Inicia sesión para usar el chat."
                            )
                        }
                        return@launch
                    }

                    if (user.id == otherUserId) {
                        updateState {
                            copy(
                                isLoading = false,
                                otherUserMissing = true,
                                error = "No puedes abrir un chat contigo mismo."
                            )
                        }
                        return@launch
                    }

                    val resolvedTrainerId: String
                    val resolvedClientId: String

                    when (user.role) {
                        UserRole.TRAINER -> {
                            resolvedTrainerId = user.id
                            resolvedClientId = otherUserId
                        }
                        UserRole.CLIENT -> {
                            if (user.trainerId != otherUserId) {
                                updateState {
                                    copy(
                                        isLoading = false,
                                        otherUserMissing = true,
                                        error = "No tienes una conversación abierta con este entrenador."
                                    )
                                }
                                return@launch
                            }
                            resolvedTrainerId = otherUserId
                            resolvedClientId = user.id
                        }
                    }

                    trainerId = resolvedTrainerId
                    clientId = resolvedClientId
                    updateState {
                        copy(
                            currentUserId = user.id,
                            isTrainer = user.isTrainer
                        )
                    }

                    loadMessages()
                    startObservingMessages()
                }
                is Result.Error -> updateState {
                    copy(
                        isLoading = false,
                        error = result.message ?: "No se pudo cargar tu perfil."
                    )
                }
            }
        }
    }

    private fun loadMessages() {
        val trainer = trainerId ?: return
        val client = clientId ?: return

        updateState { copy(isLoading = true, error = null) }

        launch {
            val result = getChatMessagesUseCase(
                GetChatMessagesUseCase.Params(trainerId = trainer, clientId = client)
            )

            result.handleResult(
                onSuccess = { messages ->
                    updateState {
                        copy(
                            messages = messages.sortedBy { it.createdAt },
                            isLoading = false
                        )
                    }
                    markConversationRead()
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "No se pudieron cargar los mensajes."
                        )
                    }
                }
            )
        }
    }

    private fun sendMessage() {
        val current = state.value
        val content = current.input.trim()
        val trainer = trainerId
        val client = clientId
        val sender = current.currentUserId

        if (content.isEmpty() || current.isSending || trainer == null || client == null || sender == null) {
            return
        }

        // En error de envío se conserva el texto: el usuario no lo repite.
        updateState { copy(isSending = true, error = null) }

        launch {
            val result = sendChatMessageUseCase(
                SendChatMessageUseCase.Params(
                    trainerId = trainer,
                    clientId = client,
                    senderId = sender,
                    content = content
                )
            )

            result.handleResult(
                onSuccess = { message ->
                    updateState {
                        copy(
                            messages = (messages + message).distinctBy { it.id },
                            input = "",
                            isSending = false
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSending = false,
                            error = message ?: "No se pudo enviar el mensaje. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    /**
     * Marca el hilo como leído al abrir o refrescar. Es best-effort: un fallo
     * no debe romper la conversación ni mostrar un error al usuario.
     */
    private fun markConversationRead() {
        val trainer = trainerId ?: return
        val client = clientId ?: return
        val reader = state.value.currentUserId ?: return

        launch {
            markChatReadUseCase(
                MarkChatReadUseCase.Params(
                    trainerId = trainer,
                    clientId = client,
                    readerId = reader
                )
            ).handleResult(
                onSuccess = {
                    val now = Clock.System.now()
                    updateState {
                        copy(
                            messages = messages.map { message ->
                                if (!message.isMine(reader) && message.readAt == null) {
                                    message.copy(readAt = now)
                                } else {
                                    message
                                }
                            }
                        )
                    }
                },
                onError = { _, _ ->
                    // Marcar como leído no bloquea el hilo; se reintenta al refrescar.
                }
            )
        }
    }

    private fun startObservingMessages() {
        val trainer = trainerId ?: return
        val client = clientId ?: return
        if (realtimeJob?.isActive == true) return

        realtimeJob = launch {
            observeChatMessagesUseCase(trainer, client).collect { message ->
                updateState {
                    copy(
                        messages = (messages + message)
                            .distinctBy { it.id }
                            .sortedBy { it.createdAt }
                    )
                }

                // Si el mensaje llega con el chat abierto, se marca leído.
                if (message.senderId != state.value.currentUserId) {
                    markConversationRead()
                }
            }
        }
    }

    private fun refresh() {
        if (trainerId == null || clientId == null) {
            openConversation()
        } else {
            loadMessages()
            startObservingMessages()
        }
    }

    override fun onCleared() {
        realtimeJob?.cancel()
        super.onCleared()
    }
}

/**
 * Estado de la pantalla de chat.
 */
data class ChatState(
    val messages: List<ChatMessage> = emptyList(),
    val currentUserId: String? = null,
    val isTrainer: Boolean = false,
    val otherUserName: String = "",
    val isLoading: Boolean = true,
    val isSending: Boolean = false,
    val input: String = "",
    val error: String? = null,
    val otherUserMissing: Boolean = false
) : UiState {

    /** Hay texto enviable (sin contar espacios). */
    val canSend: Boolean
        get() = input.isNotBlank() && !isSending && !otherUserMissing
}

/**
 * Eventos de usuario del chat.
 */
sealed class ChatEvent : UiEvent {
    data class InputChanged(val value: String) : ChatEvent()
    data object Send : ChatEvent()
    data object Refresh : ChatEvent()
    data object ClearError : ChatEvent()
}
