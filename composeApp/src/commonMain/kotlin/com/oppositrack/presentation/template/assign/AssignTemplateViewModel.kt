package com.oppositrack.presentation.template.assign

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.template.AssignTemplateForWeeksUseCase
import com.oppositrack.domain.usecase.template.AssignTemplateUseCase
import com.oppositrack.domain.usecase.template.GetTemplateByIdUseCase
import com.oppositrack.domain.usecase.trainer.GetTrainerClientsUseCase
import com.oppositrack.domain.usecase.group.GetMyGroupsUseCase
import com.oppositrack.domain.util.weekStartOf
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * ViewModel for Assign Template screen (TRAINER role)
 *
 * Mantiene dos modos sobre el mismo estado y destinatarios:
 * - [AssignMode.SINGLE_DATE]: la asignación de una fecha de siempre.
 * - [AssignMode.WEEKS]: repite la plantilla N semanas los días elegidos
 *   (P-12), validando el rango y los días antes de llamar al caso de uso.
 */
class AssignTemplateViewModel(
    private val templateId: String,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getTemplateByIdUseCase: GetTemplateByIdUseCase,
    private val getTrainerClientsUseCase: GetTrainerClientsUseCase,
    private val getMyGroupsUseCase: GetMyGroupsUseCase,
    private val assignTemplateUseCase: AssignTemplateUseCase,
    private val assignTemplateForWeeksUseCase: AssignTemplateForWeeksUseCase
) : BaseViewModel<AssignTemplateState, AssignTemplateEvent>() {

    override fun initialState() = AssignTemplateState()

    init {
        loadData()
    }

    override fun onEvent(event: AssignTemplateEvent) {
        when (event) {
            is AssignTemplateEvent.ToggleClient -> {
                updateState {
                    val newSelection = if (selectedClientIds.contains(event.clientId)) {
                        selectedClientIds - event.clientId
                    } else {
                        selectedClientIds + event.clientId
                    }
                    copy(
                        selectedClientIds = newSelection,
                        targetsError = null
                    )
                }
            }
            is AssignTemplateEvent.ToggleGroup -> {
                updateState {
                    val newSelection = if (selectedGroupIds.contains(event.groupId)) {
                        selectedGroupIds - event.groupId
                    } else {
                        selectedGroupIds + event.groupId
                    }
                    copy(
                        selectedGroupIds = newSelection,
                        targetsError = null
                    )
                }
            }
            is AssignTemplateEvent.SelectDate -> {
                updateState { copy(selectedDate = event.date, showDatePicker = false) }
            }
            is AssignTemplateEvent.SelectTime -> {
                updateState { copy(selectedTime = event.time, showTimePicker = false) }
            }
            is AssignTemplateEvent.UpdateNotes -> {
                updateState { copy(notes = event.notes) }
            }
            AssignTemplateEvent.OpenDatePicker -> {
                updateState { copy(showDatePicker = true) }
            }
            AssignTemplateEvent.CloseDatePicker -> {
                updateState { copy(showDatePicker = false) }
            }
            AssignTemplateEvent.OpenTimePicker -> {
                updateState { copy(showTimePicker = true) }
            }
            AssignTemplateEvent.CloseTimePicker -> {
                updateState { copy(showTimePicker = false) }
            }
            AssignTemplateEvent.AssignTemplate -> {
                assignTemplate()
            }

            // P-12 · asignación repetida por semanas
            is AssignTemplateEvent.SelectMode -> {
                updateState {
                    copy(
                        mode = event.mode,
                        error = null,
                        targetsError = null,
                        weeksError = null,
                        daysError = null,
                        weekSummary = null
                    )
                }
            }
            is AssignTemplateEvent.SelectStartDate -> {
                updateState {
                    copy(
                        weekStartDate = event.date,
                        showDatePicker = false,
                        error = null
                    )
                }
            }
            is AssignTemplateEvent.SelectWeekTime -> {
                updateState {
                    copy(
                        weekHour = event.time.hour,
                        weekMinute = event.time.minute,
                        showTimePicker = false
                    )
                }
            }
            is AssignTemplateEvent.SetWeeks -> {
                updateState {
                    copy(
                        weeks = event.weeks,
                        weeksError = null,
                        error = null
                    )
                }
            }
            is AssignTemplateEvent.ToggleWeekDay -> {
                updateState {
                    val newDays = if (selectedDays.contains(event.day)) {
                        selectedDays - event.day
                    } else {
                        selectedDays + event.day
                    }
                    copy(selectedDays = newDays, daysError = null)
                }
            }
            AssignTemplateEvent.AssignWeeks -> {
                assignWeeks()
            }
            AssignTemplateEvent.DismissWeekSummary -> {
                updateState { copy(weekSummary = null) }
            }
        }
    }

    private fun loadData() {
        launch {
            updateState { copy(isLoading = true, error = null) }

            // Load template
            val templateResult = getTemplateByIdUseCase(templateId)
            templateResult.handleResult(
                onSuccess = { template ->
                    updateState { copy(template = template) }
                },
                onError = { _, message ->
                    updateState { copy(error = message, isLoading = false) }
                }
            )

            // Only continue if template loaded successfully
            if (state.value.template == null) return@launch

            // Get current user
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        // Load clients
                        val clientsResult = getTrainerClientsUseCase(user.id)
                        clientsResult.handleResult(
                            onSuccess = { clients ->
                                updateState { copy(clients = clients) }
                            },
                            onError = { _, _ -> }
                        )

                        // Load groups
                        val groupsResult = getMyGroupsUseCase(
                            GetMyGroupsUseCase.Params(
                                userId = user.id,
                                isTrainer = true
                            )
                        )
                        groupsResult.handleResult(
                            onSuccess = { groups ->
                                updateState { copy(groups = groups) }
                            },
                            onError = { _, _ -> }
                        )
                    }
                },
                onError = { _, message ->
                    updateState { copy(error = message) }
                }
            )

            // Set default date and time to now
            val now = kotlin.time.Clock.System.now()
            val localNow = Instant.fromEpochMilliseconds(now.toEpochMilliseconds())
                .toLocalDateTime(TimeZone.currentSystemDefault())
            updateState {
                copy(
                    selectedDate = localNow.date,
                    selectedTime = localNow.time,
                    // P-12: el repaso empieza el lunes de la semana actual
                    weekStartDate = weekStartOf(localNow.date),
                    isLoading = false
                )
            }
        }
    }

    private fun assignTemplate() {
        launch {
            val currentState = state.value

            // Validate
            if (currentState.selectedClientIds.isEmpty() && currentState.selectedGroupIds.isEmpty()) {
                updateState {
                    copy(targetsError = "Debes seleccionar al menos un cliente o grupo")
                }
                return@launch
            }

            if (currentState.selectedDate == null || currentState.selectedTime == null) {
                updateState { copy(error = "Debes seleccionar fecha y hora") }
                return@launch
            }

            updateState { copy(isAssigning = true, error = null, targetsError = null) }

            // Get current user for trainerId
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        // Create scheduled instant
                        val scheduledInstant = currentState.selectedDate
                            .atTime(currentState.selectedTime)
                            .toInstant(TimeZone.currentSystemDefault())

                        // Execute assignment
                        val result = assignTemplateUseCase(
                            AssignTemplateUseCase.Params(
                                templateId = templateId,
                                trainerId = user.id,
                                clientIds = currentState.selectedClientIds.toList().ifEmpty { null },
                                groupIds = currentState.selectedGroupIds.toList().ifEmpty { null },
                                scheduledDate = scheduledInstant,
                                notes = currentState.notes.ifBlank { null }
                            )
                        )

                        result.handleResult(
                            onSuccess = {
                                updateState {
                                    copy(isAssigning = false, singleAssignmentDone = true)
                                }
                            },
                            onError = { _, message ->
                                updateState {
                                    copy(
                                        isAssigning = false,
                                        error = message
                                    )
                                }
                            }
                        )
                    } else {
                        updateState {
                            copy(
                                isAssigning = false,
                                error = "Usuario no encontrado"
                            )
                        }
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isAssigning = false,
                            error = message
                        )
                    }
                }
            )
        }
    }

    /**
     * Asigna la plantilla durante [AssignTemplateState.weeks] semanas en los
     * días elegidos. La validación inline deja el mensaje en el campo que
     * falla y no llama al caso de uso.
     */
    private fun assignWeeks() {
        if (state.value.isAssigningWeeks) return

        launch {
            val currentState = state.value

            val targetsError = if (
                currentState.selectedClientIds.isEmpty() &&
                currentState.selectedGroupIds.isEmpty()
            ) {
                "Debes seleccionar al menos un cliente o grupo"
            } else {
                null
            }
            val weeksError = if (
                currentState.weeks !in AssignTemplateState.MIN_WEEKS..AssignTemplateState.MAX_WEEKS
            ) {
                "Elige entre ${AssignTemplateState.MIN_WEEKS} y " +
                    "${AssignTemplateState.MAX_WEEKS} semanas"
            } else {
                null
            }
            val daysError = if (currentState.selectedDays.isEmpty()) {
                "Selecciona al menos un día de la semana"
            } else {
                null
            }
            val startDate = currentState.weekStartDate

            if (targetsError != null || weeksError != null || daysError != null || startDate == null) {
                updateState {
                    copy(
                        targetsError = targetsError,
                        weeksError = weeksError,
                        daysError = daysError,
                        error = if (startDate == null) "Elige la fecha de inicio" else null
                    )
                }
                return@launch
            }

            val dates = currentState.weekDates
            if (dates.isEmpty()) {
                updateState {
                    copy(
                        isAssigningWeeks = false,
                        error = "No hay fechas que asignar en el rango seleccionado. " +
                            "Prueba con otra fecha de inicio o más semanas."
                    )
                }
                return@launch
            }

            updateState {
                copy(
                    isAssigningWeeks = true,
                    error = null,
                    targetsError = null,
                    weeksError = null,
                    daysError = null,
                    weekSummary = null
                )
            }

            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user == null) {
                        updateState {
                            copy(
                                isAssigningWeeks = false,
                                error = "Usuario no encontrado"
                            )
                        }
                        return@handleResult
                    }

                    val result = assignTemplateForWeeksUseCase(
                        AssignTemplateForWeeksUseCase.Params(
                            templateId = templateId,
                            trainerId = user.id,
                            groupIds = currentState.selectedGroupIds.toList().ifEmpty { null },
                            clientIds = currentState.selectedClientIds.toList().ifEmpty { null },
                            startDate = startDate,
                            weeks = currentState.weeks,
                            daysOfWeek = currentState.selectedDays,
                            hour = currentState.weekHour,
                            minute = currentState.weekMinute,
                            notes = currentState.notes.ifBlank { null }
                        )
                    )

                    result.handleResult(
                        onSuccess = { summary ->
                            updateState {
                                copy(
                                    isAssigningWeeks = false,
                                    weekSummary = WeekAssignSummary(
                                        createdCount = summary.createdCount,
                                        dates = summary.dates,
                                        failedDates = summary.failedDates
                                    )
                                )
                            }
                        },
                        onError = { _, message ->
                            updateState {
                                copy(
                                    isAssigningWeeks = false,
                                    error = message
                                        ?: "No se pudo asignar la plantilla por semanas"
                                )
                            }
                        }
                    )
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isAssigningWeeks = false,
                            error = message ?: "No se pudo obtener el usuario actual"
                        )
                    }
                }
            )
        }
    }
}
