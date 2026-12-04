package com.oppositrack.presentation.training.full_simulation

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.FullSimulationSummary
import com.oppositrack.domain.model.SimulationReport
import com.oppositrack.domain.model.SimulationScore
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.repository.UserRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.simulation.ConvertPriorityToTrainingUseCase
import com.oppositrack.domain.usecase.simulation.GenerateSimulationReportUseCase
import com.oppositrack.domain.usecase.simulation.GetFullSimulationSummaryUseCase
import com.oppositrack.domain.usecase.simulation.GetSimulationReportUseCase
import com.oppositrack.domain.usecase.simulation.GetSimulationScoreUseCase
import com.oppositrack.domain.usecase.simulation.SignSimulationReportUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE

/**
 * ViewModel de F-04 · resumen global de un simulacro completo, P-14 · nota
 * estimada y P-15 · informe post-simulacro.
 *
 * Al abrir la pantalla se resuelve primero el contexto:
 *
 * 1. la sesión actual ([GetCurrentUserUseCase]) para saber si quien mira es el
 *    entrenador o el cliente;
 * 2. el cliente del simulacro, a partir del primer entrenamiento del grupo
 *    ([TrainingRepository.getTrainingsForSimulationGroup]). La ruta trae un
 *    `clientId`, pero se prefiere el dueño real de los entrenamientos y solo se
 *    usa el de la ruta como respaldo. Así el resumen y la nota nunca se piden
 *    para un cliente distinto del que hizo el simulacro;
 * 3. si es el entrenador, su [User] para poder calcular la nota con
 *    [GetSimulationScoreUseCase.executeForUser]. El cliente calcula la suya con
 *    el usuario de la sesión.
 *
 * Después se cargan tres bloques **independientes**, cada uno con su propio
 * estado de carga y error, para que un fallo no tumbe a los demás:
 *
 * - [GetFullSimulationSummaryUseCase] (F-04): aptos, suspensos y pendientes.
 * - [GetSimulationScoreUseCase] (P-14): nota, delta al corte y desglose.
 * - [GetSimulationReportUseCase] (P-15): informe y prioridades. Al cliente la
 *   RLS solo le devuelve el informe firmado; además el estado esconde
 *   cualquier borrador por si la consulta devolviera uno.
 *
 * El entrenador puede generar el informe, firmarlo y convertir cada prioridad
 * en un entrenamiento. Cada acción tiene su propio indicador de progreso y sus
 * errores se muestran aislados en la tarjeta del informe.
 */
class FullSimulationSummaryViewModel(
    private val clientId: String,
    private val groupId: String,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val trainingRepository: TrainingRepository,
    private val userRepository: UserRepository,
    private val getFullSimulationSummaryUseCase: GetFullSimulationSummaryUseCase,
    private val getSimulationScoreUseCase: GetSimulationScoreUseCase,
    private val getSimulationReportUseCase: GetSimulationReportUseCase,
    private val generateSimulationReportUseCase: GenerateSimulationReportUseCase,
    private val signSimulationReportUseCase: SignSimulationReportUseCase,
    private val convertPriorityToTrainingUseCase: ConvertPriorityToTrainingUseCase
) : BaseViewModel<FullSimulationSummaryState, FullSimulationSummaryEvent>() {

    override fun initialState() = FullSimulationSummaryState(clientId = clientId)

    init {
        load()
    }

    override fun onEvent(event: FullSimulationSummaryEvent) {
        when (event) {
            // La primera carga la lanza init; al volver del detalle de una prueba
            // el ViewModel sigue vivo y este evento actualiza marcas, nota e informe.
            FullSimulationSummaryEvent.Refresh -> {
                val current = state.value
                val isBusy = current.isGenerating || current.isSigning ||
                    current.convertingPriorityId != null
                if (!current.isLoading && !current.isScoreLoading &&
                    !current.isReportLoading && !isBusy
                ) {
                    load()
                }
            }
            FullSimulationSummaryEvent.RetryReport -> loadReport()
            FullSimulationSummaryEvent.GenerateReport -> generateReport()
            FullSimulationSummaryEvent.SignReport -> signReport()
            is FullSimulationSummaryEvent.ConvertPriority -> convertPriority(event.priorityId)
            FullSimulationSummaryEvent.ClearFeedback -> updateState { copy(feedback = null) }
        }
    }

    // =========================================================================
    // CARGA
    // =========================================================================

    private fun load() {
        updateState {
            copy(
                isLoading = true,
                error = null,
                isScoreLoading = true,
                scoreError = null,
                isReportLoading = true,
                reportError = null,
                generateError = null,
                actionError = null
            )
        }
        launch { loadContext() }
    }

    /**
     * Resuelve sesión, rol y cliente del simulacro antes de pedir los datos.
     *
     * El cliente sale del primer entrenamiento del grupo. Si esa consulta
     * falla o no devuelve nada, se usa el `clientId` de la ruta: el resumen
     * mostrará su propio error y la nota el suyo, sin bloquear la pantalla.
     */
    private suspend fun loadContext() {
        val viewer = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> null
        }
        val isTrainer = viewer?.isTrainer == true

        val groupTrainings = trainingRepository
            .getTrainingsForSimulationGroup(groupId)
            .getOrNull()
            .orEmpty()
        val resolvedClientId = groupTrainings
            .firstOrNull { it.clientId.isNotBlank() }
            ?.clientId
            ?: clientId.trim()

        // Solo el entrenador necesita el perfil del cliente (nombre y nota con
        // executeForUser). Si falla, el resumen sigue y la tarjeta de nota
        // explica que no se pudo cargar el cliente.
        val client: User? = if (isTrainer && resolvedClientId.isNotBlank()) {
            userRepository.getUserById(resolvedClientId).getOrNull()
        } else {
            null
        }

        updateState {
            copy(
                isTrainer = isTrainer,
                clientId = resolvedClientId,
                clientName = client?.name
            )
        }

        loadSummary(resolvedClientId)
        loadScore(client = client, isTrainer = isTrainer)
        loadReport()
    }

    private fun loadSummary(clientId: String) {
        launch {
            val summaryResult = getFullSimulationSummaryUseCase(
                GetFullSimulationSummaryUseCase.Params(
                    clientId = clientId,
                    groupId = groupId
                )
            )

            when (summaryResult) {
                is Result.Success -> updateState {
                    copy(
                        isLoading = false,
                        summary = summaryResult.data,
                        error = null
                    )
                }
                is Result.Error -> updateState {
                    copy(
                        isLoading = false,
                        error = summaryResult.message
                            ?: "No pudimos cargar el resumen del simulacro. Inténtalo de nuevo."
                    )
                }
            }
        }
    }

    /**
     * Nota P-14. El entrenador la calcula sobre el cliente ya resuelto
     * ([GetSimulationScoreUseCase.executeForUser]); el cliente, sobre su propia
     * sesión.
     */
    private fun loadScore(client: User?, isTrainer: Boolean) {
        launch {
            val scoreResult = when {
                !isTrainer -> getSimulationScoreUseCase(
                    GetSimulationScoreUseCase.Params(simulationGroupId = groupId)
                )
                client == null -> Result.error(
                    IllegalStateException("Client not found"),
                    "No pudimos cargar el cliente del simulacro. Inténtalo de nuevo."
                )
                else -> getSimulationScoreUseCase.executeForUser(
                    simulationGroupId = groupId,
                    user = client
                )
            }

            when (scoreResult) {
                is Result.Success -> updateState {
                    copy(
                        isScoreLoading = false,
                        score = scoreResult.data,
                        scoreError = null
                    )
                }
                is Result.Error -> updateState {
                    copy(
                        isScoreLoading = false,
                        score = null,
                        scoreError = scoreResult.message
                            ?: "No pudimos calcular la nota estimada. Inténtalo de nuevo."
                    )
                }
            }
        }
    }

    private fun loadReport() {
        updateState { copy(isReportLoading = true, reportError = null) }

        launch {
            when (
                val reportResult = getSimulationReportUseCase(
                    GetSimulationReportUseCase.Params(simulationGroupId = groupId)
                )
            ) {
                is Result.Success -> updateState {
                    copy(
                        isReportLoading = false,
                        report = reportResult.data,
                        reportError = null
                    )
                }
                is Result.Error -> updateState {
                    copy(
                        isReportLoading = false,
                        reportError = reportResult.message
                            ?: "No pudimos cargar el informe del simulacro. Inténtalo de nuevo."
                    )
                }
            }
        }
    }

    // =========================================================================
    // P-15 · ACCIONES DEL ENTRENADOR
    // =========================================================================

    private fun generateReport() {
        val current = state.value
        if (!current.isTrainer || current.isBusy || current.report != null) return

        updateState { copy(isGenerating = true, generateError = null, actionError = null) }

        launch {
            generateSimulationReportUseCase(
                GenerateSimulationReportUseCase.Params(simulationGroupId = groupId)
            ).handleResult(
                onSuccess = { report ->
                    updateState {
                        copy(
                            isGenerating = false,
                            report = report,
                            reportError = null,
                            generateError = null,
                            actionError = null,
                            feedback = "Informe creado. Revísalo y fírmalo para que tu cliente pueda verlo."
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isGenerating = false,
                            generateError = message
                                ?: "No pudimos generar el informe. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    private fun signReport() {
        val current = state.value
        val report = current.report ?: return
        if (!current.isTrainer || current.isBusy || report.isSigned) return

        updateState { copy(isSigning = true, actionError = null) }

        launch {
            signSimulationReportUseCase(
                SignSimulationReportUseCase.Params(reportId = report.id)
            ).handleResult(
                onSuccess = { signed ->
                    updateState {
                        copy(
                            isSigning = false,
                            report = signed,
                            actionError = null,
                            feedback = "Informe firmado. Tu cliente ya puede ver las prioridades."
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSigning = false,
                            actionError = message
                                ?: "No pudimos firmar el informe. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    /**
     * Convierte una prioridad en un entrenamiento con los valores por defecto
     * del caso de uso (próximo lunes a las 18:00). La tarjeta marca la
     * prioridad como convertida sin recargar el informe: el caso de uso devuelve
     * el entrenamiento creado y conocemos su id.
     */
    private fun convertPriority(priorityId: String) {
        val current = state.value
        val report = current.report ?: return
        val priority = report.priorities.firstOrNull { it.id == priorityId } ?: return
        if (!current.isTrainer || current.convertingPriorityId != null || priority.isConverted) {
            return
        }

        updateState { copy(convertingPriorityId = priorityId, actionError = null) }

        launch {
            convertPriorityToTrainingUseCase(
                ConvertPriorityToTrainingUseCase.Params(priorityId = priorityId)
            ).handleResult(
                onSuccess = { training ->
                    updateState {
                        val base = this.report ?: report
                        copy(
                            convertingPriorityId = null,
                            report = base.copy(
                                priorities = base.priorities.map { item ->
                                    if (item.id == priorityId) {
                                        item.copy(convertedTrainingId = training.id)
                                    } else {
                                        item
                                    }
                                }
                            ),
                            actionError = null,
                            feedback = conversionFeedback(
                                title = priority.title,
                                training = training
                            )
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            convertingPriorityId = null,
                            actionError = message
                                ?: "No pudimos convertir la prioridad. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }
}

/**
 * Texto del snackbar al convertir una prioridad: incluye la fecha programada.
 *
 * La fecha se formatea en la zona del dominio (Europe/Madrid), la misma con la
 * que `ConvertPriorityToTrainingUseCase` programa el próximo lunes a las
 * 18:00, para que el mensaje no cambie según la zona del dispositivo.
 */
internal fun conversionFeedback(title: String, training: Training): String =
    "«" + title + "» programado para el " +
        simulationDateLabel(training.scheduledDate, APP_TIME_ZONE)

/**
 * Estado del resumen global, la nota y el informe.
 *
 * Cada bloque tiene su propia carga y su propio error. [score] puede ser null
 * mientras carga o si el cálculo falla sin afectar a [summary]; lo mismo pasa
 * con [report]. Los errores de las acciones del informe viven en
 * [generateError] y [actionError] para no mezclarse con el error de lectura.
 */
data class FullSimulationSummaryState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val summary: FullSimulationSummary? = null,
    val isScoreLoading: Boolean = true,
    val scoreError: String? = null,
    val score: SimulationScore? = null,
    val isTrainer: Boolean = false,
    val clientId: String = "",
    val clientName: String? = null,
    val isReportLoading: Boolean = false,
    val reportError: String? = null,
    val report: SimulationReport? = null,
    val isGenerating: Boolean = false,
    val generateError: String? = null,
    val isSigning: Boolean = false,
    val convertingPriorityId: String? = null,
    val actionError: String? = null,
    val feedback: String? = null
) : UiState {

    /** Hay una acción del informe en curso: no se refresca ni se encadenan. */
    val isBusy: Boolean
        get() = isGenerating || isSigning || convertingPriorityId != null

    /**
     * Informe que puede pintarse. El entrenador ve borradores y firmados; el
     * cliente solo el firmado, aunque la consulta devolviera un borrador.
     */
    val visibleReport: SimulationReport?
        get() = report?.takeIf { isTrainer || it.isSigned }
}

sealed class FullSimulationSummaryEvent : UiEvent {
    data object Refresh : FullSimulationSummaryEvent()
    data object RetryReport : FullSimulationSummaryEvent()
    data object GenerateReport : FullSimulationSummaryEvent()
    data object SignReport : FullSimulationSummaryEvent()
    data class ConvertPriority(val priorityId: String) : FullSimulationSummaryEvent()
    data object ClearFeedback : FullSimulationSummaryEvent()
}
