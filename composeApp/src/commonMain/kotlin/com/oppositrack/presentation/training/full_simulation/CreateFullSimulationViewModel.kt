package com.oppositrack.presentation.training.full_simulation

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestsForOppositionUseCase
import com.oppositrack.domain.usecase.simulation.CreateFullSimulationUseCase
import kotlin.time.Instant

/**
 * ViewModel de F-03 · crear un simulacro completo.
 *
 * Solo trabaja para el cliente autenticado: carga su oposición y las pruebas
 * físicas para previsualizarlas. La creación de un TEST_SIMULATION por prueba
 * vive en [CreateFullSimulationUseCase]; aquí no se duplica esa lógica.
 */
class CreateFullSimulationViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getPhysicalTestsForOppositionUseCase: GetPhysicalTestsForOppositionUseCase,
    private val createFullSimulationUseCase: CreateFullSimulationUseCase
) : BaseViewModel<CreateFullSimulationState, CreateFullSimulationEvent>() {

    override fun initialState() = CreateFullSimulationState()

    init {
        loadData()
    }

    override fun onEvent(event: CreateFullSimulationEvent) {
        when (event) {
            is CreateFullSimulationEvent.TitleChanged -> {
                val sanitized = event.title.take(MAX_FULL_SIMULATION_TITLE_LENGTH)
                updateState {
                    copy(
                        title = sanitized,
                        titleError = if (sanitized.isBlank()) {
                            "Ponle un nombre al simulacro"
                        } else {
                            null
                        },
                        error = null
                    )
                }
            }
            is CreateFullSimulationEvent.DateChanged -> {
                updateState { copy(scheduledDate = event.date) }
            }
            CreateFullSimulationEvent.Create -> createSimulation()
            CreateFullSimulationEvent.Refresh -> {
                // La primera carga la lanza init; así evitamos duplicarla al entrar.
                if (!state.value.isLoading) loadData()
            }
        }
    }

    private fun loadData() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            getCurrentUserUseCase().handleResult(
                onSuccess = { user ->
                    when {
                        user == null -> updateState {
                            copy(
                                isLoading = false,
                                error = "No hemos podido identificar tu cuenta. Vuelve a iniciar sesión."
                            )
                        }
                        !user.isClient -> updateState {
                            copy(
                                isLoading = false,
                                error = "Solo la cuenta del opositor puede crear un simulacro completo."
                            )
                        }
                        !user.hasOppositionConfigured || user.oppositionId == null -> updateState {
                            copy(
                                isLoading = false,
                                clientId = user.id,
                                hasOpposition = false
                            )
                        }
                        else -> {
                            val oppositionId = user.oppositionId
                            updateState {
                                copy(
                                    clientId = user.id,
                                    oppositionId = oppositionId,
                                    hasOpposition = true
                                )
                            }
                            loadPhysicalTests(oppositionId)
                        }
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "No pudimos cargar tu cuenta. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    private suspend fun loadPhysicalTests(oppositionId: String) {
        getPhysicalTestsForOppositionUseCase(oppositionId).handleResult(
            onSuccess = { tests ->
                updateState {
                    copy(
                        physicalTests = tests,
                        isLoading = false,
                        error = if (tests.isEmpty()) {
                            "Tu oposición todavía no tiene pruebas físicas configuradas"
                        } else {
                            null
                        }
                    )
                }
            },
            onError = { _, message ->
                updateState {
                    copy(
                        isLoading = false,
                        error = message ?: "No pudimos cargar las pruebas de tu oposición"
                    )
                }
            }
        )
    }

    private fun createSimulation() {
        val current = state.value

        if (current.isSaving) return

        if (current.title.isBlank()) {
            updateState { copy(titleError = "Ponle un nombre al simulacro") }
            return
        }

        if (!current.hasOpposition || current.oppositionId.isEmpty()) {
            updateState { copy(error = "Configura tu oposición antes de crear un simulacro") }
            return
        }

        if (current.physicalTests.isEmpty()) {
            updateState { copy(error = "Tu oposición no tiene pruebas físicas configuradas") }
            return
        }

        if (current.clientId.isEmpty()) {
            updateState { copy(error = "No hemos podido identificar tu cuenta. Vuelve a iniciar sesión.") }
            return
        }

        updateState { copy(isSaving = true, error = null, titleError = null) }

        launch {
            val params = CreateFullSimulationUseCase.Params(
                clientId = current.clientId,
                trainerId = null,
                oppositionId = current.oppositionId,
                title = current.title.trim(),
                scheduledDate = current.scheduledDate
            )

            createFullSimulationUseCase(params).handleResult(
                onSuccess = { group ->
                    updateState {
                        copy(
                            isSaving = false,
                            createdGroupId = group.groupId,
                            createdClientId = current.clientId
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSaving = false,
                            error = message
                                ?: "No pudimos crear el simulacro. Revisa tu conexión e inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }
}

/**
 * Estado del formulario de simulacro completo.
 */
data class CreateFullSimulationState(
    val clientId: String = "",
    val oppositionId: String = "",
    val hasOpposition: Boolean = false,
    val title: String = DEFAULT_FULL_SIMULATION_TITLE,
    val titleError: String? = null,
    val scheduledDate: Instant = defaultFullSimulationDate(),
    val physicalTests: List<PhysicalTest> = emptyList(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null,
    /** Non-null cuando el simulacro se ha creado: dispara la navegación al resumen. */
    val createdGroupId: String? = null,
    val createdClientId: String? = null
) : UiState {
    val canCreate: Boolean
        get() = hasOpposition &&
            physicalTests.isNotEmpty() &&
            title.isNotBlank() &&
            clientId.isNotEmpty() &&
            !isSaving
}

sealed class CreateFullSimulationEvent : UiEvent {
    data class TitleChanged(val title: String) : CreateFullSimulationEvent()
    data class DateChanged(val date: Instant) : CreateFullSimulationEvent()
    data object Create : CreateFullSimulationEvent()
    data object Refresh : CreateFullSimulationEvent()
}
