package com.oppositrack.presentation.trainer.groupdetail

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.GroupChallenge
import com.oppositrack.domain.model.GroupPulse
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.User
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.AddClientToGroupUseCase
import com.oppositrack.domain.usecase.group.CreateGroupChallengeUseCase
import com.oppositrack.domain.usecase.group.DeleteGroupChallengeUseCase
import com.oppositrack.domain.usecase.group.DeleteGroupUseCase
import com.oppositrack.domain.usecase.group.GetGroupPulseUseCase
import com.oppositrack.domain.usecase.group.GetGroupMembersUseCase
import com.oppositrack.domain.usecase.group.GetGroupByIdUseCase
import com.oppositrack.domain.usecase.group.RemoveClientFromGroupUseCase
import com.oppositrack.domain.usecase.group.UpdateGroupUseCase
import com.oppositrack.domain.usecase.opposition.GetAllOppositionsUseCase
import com.oppositrack.domain.usecase.pinned.GetPinnedMessageForGroupUseCase
import com.oppositrack.domain.usecase.pinned.PinGroupMessageUseCase
import com.oppositrack.domain.usecase.pinned.UnpinMessageUseCase
import com.oppositrack.domain.usecase.template.DuplicateGroupWeekUseCase
import com.oppositrack.domain.usecase.trainer.GetTrainerClientsUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import com.oppositrack.domain.util.currentWeekStart
import com.oppositrack.presentation.util.formatWeekRange
import kotlinx.coroutines.coroutineScope
import kotlin.time.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/**
 * ViewModel for Group Detail screen
 *
 * Allows trainers to:
 * - View group details and members
 * - Add/remove members
 * - Edit group information
 * - Delete group
 * - Copy invitation code
 * - Duplicar la semana anterior del grupo (P-12)
 */
class GroupDetailViewModel(
    private val groupId: String,
    private val getGroupByIdUseCase: GetGroupByIdUseCase,
    private val getGroupMembersUseCase: GetGroupMembersUseCase,
    private val addClientToGroupUseCase: AddClientToGroupUseCase,
    private val removeClientFromGroupUseCase: RemoveClientFromGroupUseCase,
    private val updateGroupUseCase: UpdateGroupUseCase,
    private val deleteGroupUseCase: DeleteGroupUseCase,
    private val getTrainerClientsUseCase: GetTrainerClientsUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getAllOppositionsUseCase: GetAllOppositionsUseCase,
    // P-08 · mensaje fijado del grupo
    private val getPinnedMessageForGroupUseCase: GetPinnedMessageForGroupUseCase,
    private val pinGroupMessageUseCase: PinGroupMessageUseCase,
    private val unpinMessageUseCase: UnpinMessageUseCase,
    // P-12 · duplicar la semana anterior del grupo
    private val duplicateGroupWeekUseCase: DuplicateGroupWeekUseCase,
    // P-18 · pulso del grupo y retos colectivos
    private val getGroupPulseUseCase: GetGroupPulseUseCase,
    private val createGroupChallengeUseCase: CreateGroupChallengeUseCase,
    private val deleteGroupChallengeUseCase: DeleteGroupChallengeUseCase,
    /**
     * Origen de la semana actual. Inyectable para que los tests no dependan
     * del reloj real: la app usa [currentWeekStart] (Europe/Madrid).
     */
    private val currentWeekStartProvider: () -> LocalDate = { currentWeekStart() },
    /**
     * "Hoy" para las fechas por defecto del reto. Inyectable por el mismo
     * motivo: los tests fijan un día concreto.
     */
    private val todayProvider: () -> LocalDate = {
        Clock.System.now().toLocalDateTime(APP_TIME_ZONE).date
    }
) : BaseViewModel<GroupDetailState, GroupDetailEvent>() {

    override fun initialState() = GroupDetailState(
        groupId = groupId,
        currentWeekStart = currentWeekStartProvider(),
        today = todayProvider()
    )

    init {
        loadGroupDetails()
        loadOppositions()
        loadPinnedMessage()
        loadGroupPulse()
    }

    override fun onEvent(event: GroupDetailEvent) {
        when (event) {
            is GroupDetailEvent.RemoveMember -> removeMember(event.userId)
            GroupDetailEvent.OpenEditDialog -> {
                updateState {
                    copy(
                        showEditDialog = true,
                        editOppositionId = group?.oppositionTypeId
                    )
                }
                loadOppositions()
            }
            GroupDetailEvent.CloseEditDialog -> {
                updateState { copy(showEditDialog = false) }
            }
            is GroupDetailEvent.UpdateGroup -> updateGroup(
                event.name, event.description, event.maxMembers, event.oppositionTypeId, event.clearOpposition
            )
            GroupDetailEvent.OpenDeleteDialog -> {
                updateState { copy(showDeleteDialog = true) }
            }
            GroupDetailEvent.CloseDeleteDialog -> {
                updateState { copy(showDeleteDialog = false) }
            }
            GroupDetailEvent.DeleteGroup -> deleteGroup()
            GroupDetailEvent.OpenAddMemberDialog -> loadAvailableClients()
            GroupDetailEvent.CloseAddMemberDialog -> {
                updateState { copy(showAddMemberDialog = false) }
            }
            is GroupDetailEvent.AddMember -> addMember(event.userId)
            GroupDetailEvent.Refresh -> {
                loadGroupDetails()
                loadPinnedMessage()
                loadGroupPulse(showLoading = false)
            }

            // P-08 · mensaje fijado del grupo
            GroupDetailEvent.RefreshPinned -> loadPinnedMessage()
            GroupDetailEvent.OpenPinDialog -> updateState {
                copy(showPinDialog = true, pinDialogError = null)
            }
            GroupDetailEvent.DismissPinDialog -> updateState {
                copy(showPinDialog = false, pinDialogError = null)
            }
            is GroupDetailEvent.SavePinned -> savePinned(event.content)
            GroupDetailEvent.RequestUnpinPinned -> updateState {
                copy(showUnpinPinnedDialog = true, pinnedActionError = null)
            }
            GroupDetailEvent.DismissUnpinPinned -> updateState {
                copy(showUnpinPinnedDialog = false)
            }
            GroupDetailEvent.ConfirmUnpinPinned -> unpinPinnedMessage()

            // P-12 · duplicar la semana anterior
            GroupDetailEvent.OpenDuplicateWeekDialog -> updateState {
                copy(showDuplicateWeekDialog = true, duplicateWeekError = null)
            }
            GroupDetailEvent.DismissDuplicateWeekDialog -> updateState {
                copy(showDuplicateWeekDialog = false, duplicateWeekError = null)
            }
            GroupDetailEvent.ConfirmDuplicateWeek -> duplicatePreviousWeek()
            GroupDetailEvent.FeedbackShown -> updateState { copy(feedbackMessage = null) }

            // P-18 · pulso del grupo y retos colectivos
            GroupDetailEvent.RefreshPulse -> loadGroupPulse(showLoading = false)
            GroupDetailEvent.OpenCreateChallengeDialog -> updateState {
                copy(
                    showChallengeDialog = true,
                    challengeDialogError = null,
                    challengeActionError = null
                )
            }
            GroupDetailEvent.DismissCreateChallengeDialog -> updateState {
                copy(
                    showChallengeDialog = false,
                    challengeDialogError = null,
                    isCreatingChallenge = false
                )
            }
            is GroupDetailEvent.CreateChallenge -> createChallenge(event)
            GroupDetailEvent.RequestDeleteChallenge -> updateState {
                copy(
                    challengeToDelete = pulse?.activeChallenge?.challenge,
                    challengeActionError = null
                )
            }
            GroupDetailEvent.DismissDeleteChallenge -> updateState {
                copy(challengeToDelete = null)
            }
            GroupDetailEvent.ConfirmDeleteChallenge -> deleteChallenge()
        }
    }

    private fun loadOppositions() {
        launch {
            val result = getAllOppositionsUseCase(Unit)
            result.handleResult(
                onSuccess = { oppositions ->
                    updateState { copy(availableOppositions = oppositions) }
                },
                onError = { _, _ -> /* non-critical */ }
            )
        }
    }

    private fun loadGroupDetails(showLoading: Boolean = true) {
        if (showLoading) {
            updateState { copy(isLoading = true, error = null) }
        } else {
            updateState { copy(error = null) }
        }

        launch {
            // Load group information
            val groupResult = getGroupByIdUseCase(groupId)
            groupResult.handleResult(
                onSuccess = { group ->
                    // Load group members
                    val membersResult = getGroupMembersUseCase(groupId)
                    membersResult.handleResult(
                        onSuccess = { members ->
                            updateState {
                                copy(
                                    group = group,
                                    members = members,
                                    isLoading = false
                                )
                            }
                        },
                        onError = { _, message ->
                            updateState {
                                copy(
                                    isLoading = false,
                                    error = message ?: "Error al cargar miembros del grupo"
                                )
                            }
                        }
                    )
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al cargar información del grupo"
                        )
                    }
                }
            )
        }
    }

    // =========================================================================
    // P-08 · MENSAJE FIJADO DEL GRUPO
    // =========================================================================

    private fun loadPinnedMessage() {
        updateState { copy(isLoadingPinned = true, pinnedError = null) }

        launch {
            getPinnedMessageForGroupUseCase(
                GetPinnedMessageForGroupUseCase.Params(groupId = groupId)
            ).handleResult(
                onSuccess = { pinned ->
                    updateState {
                        copy(
                            pinnedMessage = pinned,
                            isLoadingPinned = false,
                            pinnedError = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoadingPinned = false,
                            pinnedError = message
                                ?: "No se pudo cargar el mensaje fijado del grupo"
                        )
                    }
                }
            )
        }
    }

    /**
     * Fija o reemplaza el mensaje del grupo. La validación se repite aquí
     * (vacío y máximo) para no depender solo del formulario.
     */
    private fun savePinned(rawContent: String) {
        if (state.value.isSavingPinned) return

        val content = rawContent.trim()
        when {
            content.isEmpty() -> {
                updateState {
                    copy(pinDialogError = "El mensaje fijado no puede estar vacío")
                }
                return
            }
            content.length > PinnedMessage.MAX_CONTENT_LENGTH -> {
                updateState {
                    copy(
                        pinDialogError = "El mensaje fijado no puede superar los " +
                            PinnedMessage.MAX_CONTENT_LENGTH + " caracteres"
                    )
                }
                return
            }
        }

        updateState { copy(isSavingPinned = true, pinDialogError = null) }

        launch {
            pinGroupMessageUseCase(
                PinGroupMessageUseCase.Params(groupId = groupId, content = content)
            ).handleResult(
                onSuccess = { pinned ->
                    updateState {
                        copy(
                            pinnedMessage = pinned,
                            isSavingPinned = false,
                            showPinDialog = false,
                            pinDialogError = null,
                            pinnedActionError = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSavingPinned = false,
                            pinDialogError = message
                                ?: "No se pudo guardar el mensaje fijado"
                        )
                    }
                }
            )
        }
    }

    private fun unpinPinnedMessage() {
        val message = state.value.pinnedMessage ?: return
        if (state.value.isSavingPinned) return

        updateState {
            copy(
                showUnpinPinnedDialog = false,
                isSavingPinned = true,
                pinnedActionError = null
            )
        }

        launch {
            unpinMessageUseCase(UnpinMessageUseCase.Params(id = message.id)).handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            pinnedMessage = null,
                            isSavingPinned = false,
                            pinnedActionError = null
                        )
                    }
                },
                onError = { _, messageText ->
                    updateState {
                        copy(
                            isSavingPinned = false,
                            pinnedActionError = messageText
                                ?: "No se pudo desfijar el mensaje"
                        )
                    }
                }
            )
        }
    }

    // =========================================================================
    // P-12 · DUPLICAR LA SEMANA ANTERIOR DEL GRUPO
    // =========================================================================

    /**
     * Copia los entrenamientos de la semana pasada en la semana actual
     * conservando la hora local y los ejercicios. Una semana vacía no es un
     * error: se avisa con un mensaje y no se crea nada.
     */
    private fun duplicatePreviousWeek() {
        if (state.value.isDuplicatingWeek) return

        val currentWeek = state.value.currentWeekStart
            ?: currentWeekStartProvider()
        val sourceWeek = currentWeek.plus(-7, DateTimeUnit.DAY)

        updateState {
            copy(isDuplicatingWeek = true, duplicateWeekError = null)
        }

        launch {
            duplicateGroupWeekUseCase(
                DuplicateGroupWeekUseCase.Params(
                    groupId = groupId,
                    sourceWeekStart = sourceWeek,
                    targetWeekStart = currentWeek
                )
            ).handleResult(
                onSuccess = { duplicatedCount ->
                    updateState {
                        copy(
                            showDuplicateWeekDialog = false,
                            isDuplicatingWeek = false,
                            duplicateWeekError = null,
                            feedbackMessage = duplicatedWeekMessage(
                                duplicatedCount = duplicatedCount,
                                targetWeekStart = currentWeek
                            )
                        )
                    }
                    // Refresca la vista sin tapar el contenido con el loader
                    loadGroupDetails(showLoading = false)
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isDuplicatingWeek = false,
                            duplicateWeekError = message
                                ?: "No se pudo duplicar la semana del grupo"
                        )
                    }
                }
            )
        }
    }

    private fun duplicatedWeekMessage(
        duplicatedCount: Int,
        targetWeekStart: LocalDate
    ): String {
        val week = formatWeekRange(targetWeekStart)
        return when (duplicatedCount) {
            0 -> "No había entrenamientos que duplicar en la semana anterior."
            1 -> "Se ha duplicado 1 entrenamiento en la semana del $week."
            else -> "Se han duplicado $duplicatedCount entrenamientos en la semana del $week."
        }
    }

    // =========================================================================
    // P-18 · PULSO DEL GRUPO Y RETOS COLECTIVOS
    // =========================================================================

    private fun loadGroupPulse(showLoading: Boolean = true) {
        updateState {
            copy(
                isLoadingPulse = showLoading,
                pulseError = null
            )
        }

        launch {
            getGroupPulseUseCase(
                GetGroupPulseUseCase.Params(groupId = groupId)
            ).handleResult(
                onSuccess = { pulse ->
                    updateState {
                        copy(
                            pulse = pulse,
                            isLoadingPulse = false,
                            pulseError = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoadingPulse = false,
                            pulseError = message
                                ?: "No se pudo cargar el pulso del grupo"
                        )
                    }
                }
            )
        }
    }

    /**
     * Crea un reto colectivo. La validación se repite aquí —además de la del
     * caso de uso— para que el diálogo dé feedback inmediato y no cierre.
     */
    private fun createChallenge(event: GroupDetailEvent.CreateChallenge) {
        if (state.value.isCreatingChallenge) return

        val title = event.title.trim()
        val description = event.description?.trim()?.takeIf { it.isNotEmpty() }
        val error = when {
            title.isEmpty() -> "El título del reto es obligatorio"
            title.length > GroupChallenge.MAX_TITLE_LENGTH ->
                "El título no puede superar los ${GroupChallenge.MAX_TITLE_LENGTH} caracteres"
            description != null && description.length > GroupChallenge.MAX_DESCRIPTION_LENGTH ->
                "La descripción no puede superar los " +
                    "${GroupChallenge.MAX_DESCRIPTION_LENGTH} caracteres"
            event.targetTrainings <= 0 -> "El objetivo debe ser mayor que cero"
            event.endDate < event.startDate ->
                "La fecha de fin no puede ser anterior a la de inicio"
            else -> null
        }
        if (error != null) {
            updateState {
                copy(showChallengeDialog = true, challengeDialogError = error)
            }
            return
        }

        updateState {
            copy(
                isCreatingChallenge = true,
                challengeDialogError = null,
                challengeActionError = null
            )
        }

        launch {
            createGroupChallengeUseCase(
                CreateGroupChallengeUseCase.Params(
                    groupId = groupId,
                    title = title,
                    description = description,
                    targetTrainings = event.targetTrainings,
                    startDate = event.startDate,
                    endDate = event.endDate
                )
            ).handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            isCreatingChallenge = false,
                            showChallengeDialog = false,
                            challengeDialogError = null
                        )
                    }
                    loadGroupPulse(showLoading = false)
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isCreatingChallenge = false,
                            challengeDialogError = message
                                ?: "No se pudo crear el reto"
                        )
                    }
                }
            )
        }
    }

    private fun deleteChallenge() {
        val challenge = state.value.challengeToDelete ?: return
        if (state.value.isDeletingChallenge) return

        updateState {
            copy(challengeToDelete = null, isDeletingChallenge = true)
        }

        launch {
            deleteGroupChallengeUseCase(
                DeleteGroupChallengeUseCase.Params(challengeId = challenge.id)
            ).handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            isDeletingChallenge = false,
                            challengeActionError = null
                        )
                    }
                    loadGroupPulse(showLoading = false)
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isDeletingChallenge = false,
                            challengeActionError = message
                                ?: "No se pudo eliminar el reto"
                        )
                    }
                }
            )
        }
    }

    private fun loadAvailableClients() {
        updateState { copy(showAddMemberDialog = true, isLoadingClients = true) }

        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user == null) {
                        updateState {
                            copy(
                                showAddMemberDialog = false,
                                isLoadingClients = false,
                                error = "Usuario no autenticado"
                            )
                        }
                        return@handleResult
                    }

                    coroutineScope {
                        // Load all trainer's clients
                        val clientsResult = getTrainerClientsUseCase(user.id)
                        clientsResult.handleResult(
                            onSuccess = { allClients ->
                                // Filter out clients already in the group
                                val currentMemberIds = state.value.members.map { it.id }.toSet()
                                val groupOppositionId = state.value.group?.oppositionTypeId

                                // If group has an opposition assigned, only show clients with that same opposition
                                val eligibleClients = if (groupOppositionId != null) {
                                    allClients.filter { client ->
                                        client.oppositionId == groupOppositionId && client.id !in currentMemberIds
                                    }
                                } else {
                                    allClients.filter { it.id !in currentMemberIds }
                                }

                                updateState {
                                    copy(
                                        availableClients = eligibleClients,
                                        isLoadingClients = false
                                    )
                                }
                            },
                            onError = { _, message ->
                                updateState {
                                    copy(
                                        isLoadingClients = false,
                                        error = message ?: "Error al cargar clientes"
                                    )
                                }
                            }
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            showAddMemberDialog = false,
                            isLoadingClients = false,
                            error = message ?: "Error al obtener usuario"
                        )
                    }
                }
            )
        }
    }

    private fun addMember(userId: String) {
        updateState { copy(isOperating = true) }

        launch {
            val result = addClientToGroupUseCase(
                AddClientToGroupUseCase.Params(
                    groupId = groupId,
                    clientId = userId
                )
            )
            result.handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            isOperating = false,
                            showAddMemberDialog = false
                        )
                    }
                    loadGroupDetails()
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isOperating = false,
                            error = message ?: "Error al añadir miembro"
                        )
                    }
                }
            )
        }
    }

    private fun removeMember(userId: String) {
        updateState { copy(isOperating = true) }

        launch {
            val result = removeClientFromGroupUseCase(
                RemoveClientFromGroupUseCase.Params(
                    groupId = groupId,
                    clientId = userId
                )
            )
            result.handleResult(
                onSuccess = {
                    updateState { copy(isOperating = false) }
                    loadGroupDetails()
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isOperating = false,
                            error = message ?: "Error al eliminar miembro"
                        )
                    }
                }
            )
        }
    }

    private fun updateGroup(name: String, description: String?, maxMembers: Int?, oppositionTypeId: String?, clearOpposition: Boolean) {
        if (name.isBlank()) {
            updateState { copy(error = "El nombre no puede estar vacío") }
            return
        }

        updateState { copy(isOperating = true) }

        launch {
            val result = updateGroupUseCase(
                UpdateGroupUseCase.Params(
                    groupId = groupId,
                    name = name,
                    description = description,
                    maxMembers = maxMembers,
                    oppositionTypeId = oppositionTypeId,
                    clearOpposition = clearOpposition
                )
            )
            result.handleResult(
                onSuccess = { updatedGroup ->
                    updateState {
                        copy(
                            group = updatedGroup,
                            isOperating = false,
                            showEditDialog = false
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isOperating = false,
                            error = message ?: "Error al actualizar grupo"
                        )
                    }
                }
            )
        }
    }

    private fun deleteGroup() {
        updateState { copy(isOperating = true) }

        launch {
            val result = deleteGroupUseCase(groupId)
            result.handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            isOperating = false,
                            groupDeleted = true
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isOperating = false,
                            showDeleteDialog = false,
                            error = message ?: "Error al eliminar grupo"
                        )
                    }
                }
            )
        }
    }
}

data class GroupDetailState(
    val groupId: String,
    val group: TrainerGroup? = null,
    val members: List<User> = emptyList(),
    val availableClients: List<User> = emptyList(),
    val availableOppositions: List<Opposition> = emptyList(),
    val editOppositionId: String? = null,
    val showEditDialog: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val showAddMemberDialog: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingClients: Boolean = false,
    val isOperating: Boolean = false,
    val groupDeleted: Boolean = false,
    val error: String? = null,
    // P-08 · mensaje fijado del grupo
    val pinnedMessage: PinnedMessage? = null,
    val isLoadingPinned: Boolean = true,
    val pinnedError: String? = null,
    val pinnedActionError: String? = null,
    val showPinDialog: Boolean = false,
    val isSavingPinned: Boolean = false,
    val pinDialogError: String? = null,
    val showUnpinPinnedDialog: Boolean = false,
    // P-12 · duplicar la semana anterior
    val currentWeekStart: LocalDate? = null,
    val showDuplicateWeekDialog: Boolean = false,
    val isDuplicatingWeek: Boolean = false,
    val duplicateWeekError: String? = null,
    val feedbackMessage: String? = null,
    // P-18 · pulso del grupo y retos colectivos
    val pulse: GroupPulse? = null,
    val isLoadingPulse: Boolean = true,
    val pulseError: String? = null,
    val challengeActionError: String? = null,
    val showChallengeDialog: Boolean = false,
    val isCreatingChallenge: Boolean = false,
    val challengeDialogError: String? = null,
    val challengeToDelete: GroupChallenge? = null,
    val isDeletingChallenge: Boolean = false,
    /** Hoy en Europe/Madrid; fechas por defecto del diálogo de reto. */
    val today: LocalDate
) : UiState {
    /** Lunes de la semana anterior del grupo (semana que se copia). */
    val previousWeekStart: LocalDate?
        get() = currentWeekStart?.plus(-7, DateTimeUnit.DAY)

    val oppositionName: String?
        get() = availableOppositions.find { it.id == group?.oppositionTypeId }?.name

    /** Only allow changing the opposition when the group has no members yet */
    val canChangeOpposition: Boolean
        get() = members.isEmpty()
}

sealed class GroupDetailEvent : UiEvent {
    data class RemoveMember(val userId: String) : GroupDetailEvent()
    data class AddMember(val userId: String) : GroupDetailEvent()
    data object OpenEditDialog : GroupDetailEvent()
    data object CloseEditDialog : GroupDetailEvent()
    data class UpdateGroup(
        val name: String,
        val description: String?,
        val maxMembers: Int?,
        val oppositionTypeId: String? = null,
        val clearOpposition: Boolean = false
    ) : GroupDetailEvent()
    data object OpenDeleteDialog : GroupDetailEvent()
    data object CloseDeleteDialog : GroupDetailEvent()
    data object DeleteGroup : GroupDetailEvent()
    data object OpenAddMemberDialog : GroupDetailEvent()
    data object CloseAddMemberDialog : GroupDetailEvent()
    data object Refresh : GroupDetailEvent()

    // P-08 · mensaje fijado del grupo
    data object RefreshPinned : GroupDetailEvent()
    data object OpenPinDialog : GroupDetailEvent()
    data object DismissPinDialog : GroupDetailEvent()
    data class SavePinned(val content: String) : GroupDetailEvent()
    data object RequestUnpinPinned : GroupDetailEvent()
    data object DismissUnpinPinned : GroupDetailEvent()
    data object ConfirmUnpinPinned : GroupDetailEvent()

    // P-12 · duplicar la semana anterior
    data object OpenDuplicateWeekDialog : GroupDetailEvent()
    data object DismissDuplicateWeekDialog : GroupDetailEvent()
    data object ConfirmDuplicateWeek : GroupDetailEvent()
    data object FeedbackShown : GroupDetailEvent()

    // P-18 · pulso del grupo y retos colectivos
    data object RefreshPulse : GroupDetailEvent()
    data object OpenCreateChallengeDialog : GroupDetailEvent()
    data object DismissCreateChallengeDialog : GroupDetailEvent()
    data class CreateChallenge(
        val title: String,
        val description: String?,
        val targetTrainings: Int,
        val startDate: LocalDate,
        val endDate: LocalDate
    ) : GroupDetailEvent()
    data object RequestDeleteChallenge : GroupDetailEvent()
    data object DismissDeleteChallenge : GroupDetailEvent()
    data object ConfirmDeleteChallenge : GroupDetailEvent()
}
