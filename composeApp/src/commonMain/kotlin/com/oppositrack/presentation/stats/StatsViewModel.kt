package com.oppositrack.presentation.stats

import com.oppositrack.domain.model.TestGoal
import com.oppositrack.domain.model.TestProgress
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.domain.usecase.goal.DeleteTestGoalUseCase
import com.oppositrack.domain.usecase.goal.GetTestGoalsUseCase
import com.oppositrack.domain.usecase.goal.SetTestGoalUseCase
import com.oppositrack.domain.usecase.progress.GetHistoricalResultsUseCase
import com.oppositrack.domain.usecase.progress.GetAllTestsProgressUseCase
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.user.GetUserByIdUseCase
import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt
import kotlin.time.Clock

/**
 * ViewModel for Statistics screen (CLIENT only)
 *
 * Manages:
 * - Progress data per physical test
 * - Trend analysis (IMPROVING/STABLE/DECLINING)
 * - Historical results
 * - Test filtering
 *
 * Uses:
 * - GetAllTestsProgressUseCase: Progress for all tests
 * - GetProgressForTestUseCase: Detailed progress for specific test
 * - GetHistoricalResultsUseCase: Historical test results
 *
 * @param clientId Optional client ID to show stats for a specific user (used by trainers)
 *                 If null, shows stats for the current logged-in user
 */
class StatsViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getAllTestsProgressUseCase: GetAllTestsProgressUseCase,
    private val getHistoricalResultsUseCase: GetHistoricalResultsUseCase,
    private val getUserByIdUseCase: GetUserByIdUseCase,
    private val getTestGoalsUseCase: GetTestGoalsUseCase,
    private val setTestGoalUseCase: SetTestGoalUseCase,
    private val deleteTestGoalUseCase: DeleteTestGoalUseCase,
    private val clientId: String? = null
) : BaseViewModel<StatsState, StatsEvent>() {

    /**
     * Cliente cuyas estadísticas se están mostrando. Se resuelve al cargar el
     * progreso (el propio usuario o el cliente que abre el entrenador) y es
     * el que se usa para leer y guardar objetivos.
     */
    private var resolvedClientId: String? = null

    override fun initialState() = StatsState(clientId = clientId)

    init {
        loadProgress()
    }

    override fun onEvent(event: StatsEvent) {
        when (event) {
            is StatsEvent.Refresh -> loadProgress()
            is StatsEvent.SelectTest -> selectTest(event.testId)
            is StatsEvent.ClearFilter -> clearFilter()
            is StatsEvent.ChangeChartFilter -> updateState { copy(chartFilter = event.filter) }
            is StatsEvent.ChangeChartMonth -> updateState { copy(selectedMonth = event.month) }
            is StatsEvent.ChangeChartYear -> updateState { copy(selectedYear = event.year) }
            is StatsEvent.ViewTestDetail -> { /* Navigation handled by screen */ }
            is StatsEvent.OpenGoalDialog -> updateState {
                copy(goalDialogTestId = event.testId, goalError = null)
            }
            is StatsEvent.DismissGoalDialog -> updateState {
                copy(goalDialogTestId = null, goalError = null)
            }
            is StatsEvent.SaveGoal -> saveGoal(event.testId, event.value)
            is StatsEvent.DeleteGoal -> deleteGoal(event.testId)
            is StatsEvent.DismissGoalError -> updateState { copy(goalError = null) }
        }
    }

    /**
     * Load all progress data
     *
     * Note: Only shows progress from TEST_SIMULATION trainings.
     * FREE trainings don't have physical tests associated, so they don't appear in statistics.
     */
    private fun loadProgress() {
        launch {
            updateState { copy(isLoading = true, error = null) }

            // If clientId is provided (trainer viewing client), use it directly
            // Otherwise get current user (client viewing own stats)
            if (clientId != null) {
                // Trainer viewing client stats - get client's opposition first
                val clientResult = getUserByIdUseCase(clientId)
                clientResult.handleResult(
                    onSuccess = { client ->
                        loadProgressForClient(client.id, client.oppositionId)
                    },
                    onError = { _, message ->
                        updateState {
                            copy(
                                isLoading = false,
                                error = message ?: "Error al obtener información del cliente"
                            )
                        }
                    }
                )
            } else {
                // Client viewing own stats - get current user
                val userResult = getCurrentUserUseCase()
                userResult.handleResult(
                    onSuccess = { user ->
                        if (user == null) {
                            updateState {
                                copy(
                                    isLoading = false,
                                    error = "Usuario no autenticado"
                                )
                            }
                            return@handleResult
                        }

                        loadProgressForClient(user.id, user.oppositionId)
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
    }

    /**
     * Load progress for a specific client
     */
    private suspend fun loadProgressForClient(userId: String, oppositionId: String? = null) {
        resolvedClientId = userId

        // Check if user has opposition configured
        if (oppositionId == null) {
            updateState {
                copy(
                    allProgress = emptyList(),
                    isLoading = false,
                    error = null,
                    noOppositionConfigured = true
                )
            }
            return
        }

        // Get progress for all tests in user's opposition
        val params = GetAllTestsProgressUseCase.Params(
            clientId = userId,
            oppositionId = oppositionId
        )
        val progressResult = getAllTestsProgressUseCase(params)

        progressResult.handleResult(
            onSuccess = { progressList ->
                // Load historical results for each test
                loadHistoricalResultsForAll(userId, progressList)
            },
            onError = { _, errorMessage ->
                updateState {
                    copy(
                        isLoading = false,
                        error = errorMessage ?: "Error al cargar progreso"
                    )
                }
            }
        )
    }

    /**
     * Load historical results for all tests in parallel
     */
    private fun loadHistoricalResultsForAll(clientId: String, progressList: List<TestProgress>) {
        // Los objetivos personales son opcionales: se cargan en paralelo y un
        // fallo (por ejemplo, si la tabla aún no está aplicada) no bloquea ni
        // rompe las estadísticas.
        launch { loadGoals(clientId) }

        launch {
            // Use coroutineScope to run all fetches in parallel
            val resultsByTest = coroutineScope {
                progressList.map { progress ->
                    // Launch async task for each test
                    async {
                        val params = GetHistoricalResultsUseCase.Params(
                            clientId = clientId,
                            physicalTestId = progress.testId
                        )
                        val result = getHistoricalResultsUseCase(params)

                        // Return pair of testId to results
                        progress.testId to result.getOrNull().orEmpty()
                    }
                }.awaitAll().toMap()
            }

            // Update state with all data
            updateState {
                copy(
                    allProgress = progressList,
                    resultsByTestId = resultsByTest,
                    isLoading = false,
                    error = null
                )
            }
        }
    }

    /**
     * Carga los objetivos de un cliente sin propagar el error. Si la llamada
     * falla se mantiene el mapa vacío y la pantalla sigue funcionando.
     */
    private suspend fun loadGoals(clientId: String) {
        val goals = getTestGoalsUseCase(GetTestGoalsUseCase.Params(clientId))
            .getOrNull()
            ?: return

        updateState {
            copy(goalsByTestId = goals.associateBy { it.physicalTestId })
        }
    }

    /**
     * Guarda el objetivo de una prueba. En éxito actualiza el mapa y cierra el
     * diálogo; en error lo deja abierto con un mensaje accionable.
     */
    private fun saveGoal(testId: String, value: Double) {
        if (state.value.isSavingGoal) return
        val clientId = resolvedClientId ?: return

        launch {
            updateState { copy(isSavingGoal = true, goalError = null) }

            setTestGoalUseCase(
                SetTestGoalUseCase.Params(
                    clientId = clientId,
                    physicalTestId = testId,
                    targetValue = value
                )
            ).handleResult(
                onSuccess = { goal ->
                    updateState {
                        copy(
                            goalsByTestId = goalsByTestId + (goal.physicalTestId to goal),
                            goalDialogTestId = null,
                            isSavingGoal = false,
                            goalError = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSavingGoal = false,
                            goalError = message
                                ?: "No se pudo guardar el objetivo. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    /**
     * Elimina el objetivo de una prueba manteniendo el diálogo abierto si hay
     * error para que el usuario pueda reintentar.
     */
    private fun deleteGoal(testId: String) {
        if (state.value.isSavingGoal) return
        val clientId = resolvedClientId ?: return

        launch {
            updateState { copy(isSavingGoal = true, goalError = null) }

            deleteTestGoalUseCase(
                DeleteTestGoalUseCase.Params(
                    clientId = clientId,
                    physicalTestId = testId
                )
            ).handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            goalsByTestId = goalsByTestId - testId,
                            goalDialogTestId = null,
                            isSavingGoal = false,
                            goalError = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSavingGoal = false,
                            goalError = message
                                ?: "No se pudo eliminar el objetivo. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    /**
     * Select a specific test to view detailed progress
     */
    private fun selectTest(testId: String) {
        // Find the test from allProgress list
        val selectedTest = state.value.allProgress.find { it.testId == testId }

        if (selectedTest != null) {
            // Get historical results for this test from cached data
            val historicalResults = state.value.resultsByTestId[testId].orEmpty()

            updateState {
                copy(
                    selectedTestId = testId,
                    selectedTestProgress = selectedTest,
                    historicalResults = historicalResults,
                    isLoading = false
                )
            }
        } else {
            updateState {
                copy(
                    selectedTestId = null,
                    error = "Test no encontrado"
                )
            }
        }
    }

    /**
     * Clear test filter to show all progress
     */
    private fun clearFilter() {
        updateState {
            copy(
                selectedTestId = null,
                selectedTestProgress = null
            )
        }
    }
}

/**
 * State for Stats screen
 */
enum class StatsChartFilter { LAST_7_DAYS, MONTH, YEAR }

data class StatsState(
    val clientId: String? = null,
    val allProgress: List<TestProgress> = emptyList(),
    val selectedTestId: String? = null,
    val selectedTestProgress: TestProgress? = null,
    val historicalResults: List<TestResult> = emptyList(),
    val resultsByTestId: Map<String, List<TestResult>> = emptyMap(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val noOppositionConfigured: Boolean = false,
    // El año da contexto suficiente al abrir la pantalla; el filtro de 7
    // días suele quedar vacío y deja las tarjetas sin sparkline.
    val chartFilter: StatsChartFilter = StatsChartFilter.YEAR,
    val selectedMonth: Int = Clock.System.now()
        .toLocalDateTime(TimeZone.currentSystemDefault()).month.number,
    val selectedYear: Int = Clock.System.now()
        .toLocalDateTime(TimeZone.currentSystemDefault()).year,
    // Objetivos personales por prueba (F-02). Opcionales: si la carga falla
    // el mapa queda vacío y las estadísticas funcionan igual.
    val goalsByTestId: Map<String, TestGoal> = emptyMap(),
    val goalDialogTestId: String? = null,
    val isSavingGoal: Boolean = false,
    val goalError: String? = null,
) : UiState {
    /**
     * Filter historical results by selected test.
     * When no test selected, returns all results from all tests sorted by date.
     */
    val filteredResults: List<TestResult>
        get() = if (selectedTestId != null) {
            historicalResults
                .filter { it.physicalTestId == selectedTestId }
                .sortedByDescending { it.recordedDate }
        } else {
            resultsByTestId.values.flatten().sortedByDescending { it.recordedDate }
        }

    /**
     * Check if there's any progress data
     */
    val hasData: Boolean
        get() = allProgress.isNotEmpty()

    /**
     * Progress to display (filtered or all)
     */
    val displayProgress: List<TestProgress>
        get() = if (selectedTestProgress != null) {
            listOf(selectedTestProgress)
        } else {
            allProgress
        }

    /**
     * Count of improving tests
     */
    val improvingCount: Int
        get() = allProgress.count { it.trend == ProgressTrend.IMPROVING }

    /**
     * Count of declining tests
     */
    val decliningCount: Int
        get() = allProgress.count { it.trend == ProgressTrend.DECLINING }

    /**
     * Count of stable tests
     */
    val stableCount: Int
        get() = allProgress.count { it.trend == ProgressTrend.STABLE }

    /**
     * Pruebas con al menos un resultado registrado.
     */
    val testsWithData: Int
        get() = resultsByTestId.count { (_, results) -> results.isNotEmpty() }

    /**
     * Total de resultados registrados en todas las pruebas.
     */
    val totalResults: Int
        get() = resultsByTestId.values.sumOf { it.size }

    /**
     * Prueba sobre la que está abierto el diálogo de objetivo, si la hay.
     */
    val goalDialogProgress: TestProgress?
        get() = goalDialogTestId?.let { id -> allProgress.find { it.testId == id } }

    /**
     * Resultados registrados como aptos.
     */
    val passedResults: Int
        get() = resultsByTestId.values.sumOf { results -> results.count { it.passed } }

    /**
     * Tasa de aprobado (0-100) redondeada sobre todos los resultados.
     */
    val passRatePercent: Int
        get() = if (totalResults == 0) 0 else (passedResults * 100.0 / totalResults).roundToInt()
}

/**
 * Events for Stats screen
 */
sealed class StatsEvent : UiEvent {
    data object Refresh : StatsEvent()
    data class SelectTest(val testId: String) : StatsEvent()
    data object ClearFilter : StatsEvent()
    data class ChangeChartFilter(val filter: StatsChartFilter) : StatsEvent()
    data class ChangeChartMonth(val month: Int) : StatsEvent()
    data class ChangeChartYear(val year: Int) : StatsEvent()
    data class ViewTestDetail(val testId: String) : StatsEvent()
    data class OpenGoalDialog(val testId: String) : StatsEvent()
    data object DismissGoalDialog : StatsEvent()
    data class SaveGoal(val testId: String, val value: Double) : StatsEvent()
    data class DeleteGoal(val testId: String) : StatsEvent()
    data object DismissGoalError : StatsEvent()
}
