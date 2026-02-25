package com.oppositrack.presentation.trainer.groups

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.CreateGroupUseCase
import com.oppositrack.domain.usecase.group.DeleteGroupUseCase
import com.oppositrack.domain.usecase.group.GetGroupMembersUseCase
import com.oppositrack.domain.usecase.group.GetMyGroupsUseCase
import com.oppositrack.domain.usecase.opposition.GetAllOppositionsUseCase

/**
 * ViewModel for ManageGroups screen (TRAINER only)
 *
 * Features:
 * - List all trainer's groups
 * - Create new group
 * - Show member count for each group
 * - Navigate to group detail
 */
class ManageGroupsViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getMyGroupsUseCase: GetMyGroupsUseCase,
    private val createGroupUseCase: CreateGroupUseCase,
    private val deleteGroupUseCase: DeleteGroupUseCase,
    private val getGroupMembersUseCase: GetGroupMembersUseCase,
    private val getAllOppositionsUseCase: GetAllOppositionsUseCase
) : BaseViewModel<ManageGroupsState, ManageGroupsEvent>() {

    override fun initialState() = ManageGroupsState()

    init {
        loadGroups()
    }

    override fun onEvent(event: ManageGroupsEvent) {
        when (event) {
            ManageGroupsEvent.Refresh -> loadGroups()
            ManageGroupsEvent.ShowCreateDialog -> {
                updateState {
                    copy(
                        showCreateDialog = true,
                        createGroupName = "",
                        createGroupDescription = "",
                        createGroupMaxMembers = "",
                        createGroupSelectedOppositionId = null,
                        error = null
                    )
                }
                loadOppositions()
            }
            ManageGroupsEvent.HideCreateDialog -> {
                updateState { copy(showCreateDialog = false) }
            }
            is ManageGroupsEvent.CreateGroupNameChanged -> {
                updateState { copy(createGroupName = event.name, error = null) }
            }
            is ManageGroupsEvent.CreateGroupDescriptionChanged -> {
                updateState { copy(createGroupDescription = event.description, error = null) }
            }
            is ManageGroupsEvent.CreateGroupMaxMembersChanged -> {
                updateState { copy(createGroupMaxMembers = event.maxMembers, error = null) }
            }
            is ManageGroupsEvent.CreateGroupOppositionChanged -> {
                updateState { copy(createGroupSelectedOppositionId = event.oppositionId, error = null) }
            }
            ManageGroupsEvent.CreateGroup -> createGroup()
            is ManageGroupsEvent.DeleteGroup -> deleteGroup(event.groupId)
        }
    }

    private fun loadOppositions() {
        launch {
            val result = getAllOppositionsUseCase(Unit)
            result.handleResult(
                onSuccess = { oppositions ->
                    updateState { copy(availableOppositions = oppositions) }
                },
                onError = { _, _ -> /* non-critical, ignore */ }
            )
        }
    }

    private fun loadGroups() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        val params = GetMyGroupsUseCase.Params(
                            userId = user.id,
                            isTrainer = true
                        )
                        val groupsResult = getMyGroupsUseCase(params)
                        groupsResult.handleResult(
                            onSuccess = { groups ->
                                // Load member counts for each group
                                val groupsWithCounts = groups.map { group ->
                                    val membersResult = getGroupMembersUseCase(group.id)
                                    val memberCount = when (membersResult) {
                                        is com.oppositrack.core.util.Result.Success -> membersResult.data.size
                                        is com.oppositrack.core.util.Result.Error -> 0
                                    }
                                    group to memberCount
                                }

                                updateState {
                                    copy(
                                        groups = groupsWithCounts,
                                        isLoading = false
                                    )
                                }
                            },
                            onError = { _, message ->
                                updateState {
                                    copy(
                                        isLoading = false,
                                        error = message ?: "Error al cargar grupos"
                                    )
                                }
                            }
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al obtener usuario"
                        )
                    }
                }
            )
        }
    }

    private fun createGroup() {
        val currentState = state.value

        // Validation
        if (currentState.createGroupName.isBlank()) {
            updateState { copy(error = "El nombre del grupo es obligatorio") }
            return
        }

        updateState { copy(isCreating = true, error = null) }

        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        val maxMembers = currentState.createGroupMaxMembers.toIntOrNull()

                        val params = CreateGroupUseCase.Params(
                            trainerId = user.id,
                            name = currentState.createGroupName,
                            description = currentState.createGroupDescription.ifBlank { null },
                            maxMembers = maxMembers,
                            oppositionTypeId = currentState.createGroupSelectedOppositionId
                        )

                        val result = createGroupUseCase(params)
                        result.handleResult(
                            onSuccess = { newGroup ->
                                updateState {
                                    copy(
                                        isCreating = false,
                                        showCreateDialog = false,
                                        groups = groups + (newGroup to 0),
                                        createGroupName = "",
                                        createGroupDescription = "",
                                        createGroupMaxMembers = ""
                                    )
                                }
                            },
                            onError = { _, message ->
                                updateState {
                                    copy(
                                        isCreating = false,
                                        error = message ?: "Error al crear grupo"
                                    )
                                }
                            }
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isCreating = false,
                            error = message ?: "Error al obtener usuario"
                        )
                    }
                }
            )
        }
    }

    private fun deleteGroup(groupId: String) {
        launch {
            val result = deleteGroupUseCase(groupId)
            result.handleResult(
                onSuccess = {
                    updateState {
                        copy(groups = groups.filter { it.first.id != groupId })
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(error = message ?: "Error al eliminar grupo")
                    }
                }
            )
        }
    }
}

/**
 * State for ManageGroups screen
 */
data class ManageGroupsState(
    val groups: List<Pair<TrainerGroup, Int>> = emptyList(),
    val availableOppositions: List<Opposition> = emptyList(),
    val isLoading: Boolean = false,
    val showCreateDialog: Boolean = false,
    val isCreating: Boolean = false,
    val createGroupName: String = "",
    val createGroupDescription: String = "",
    val createGroupMaxMembers: String = "",
    val createGroupSelectedOppositionId: String? = null,
    val error: String? = null
) : UiState

sealed class ManageGroupsEvent : UiEvent {
    data object Refresh : ManageGroupsEvent()
    data object ShowCreateDialog : ManageGroupsEvent()
    data object HideCreateDialog : ManageGroupsEvent()
    data class CreateGroupNameChanged(val name: String) : ManageGroupsEvent()
    data class CreateGroupDescriptionChanged(val description: String) : ManageGroupsEvent()
    data class CreateGroupMaxMembersChanged(val maxMembers: String) : ManageGroupsEvent()
    data class CreateGroupOppositionChanged(val oppositionId: String?) : ManageGroupsEvent()
    data object CreateGroup : ManageGroupsEvent()
    data class DeleteGroup(val groupId: String) : ManageGroupsEvent()
}
