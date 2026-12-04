package com.oppositrack.presentation.home

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.widget.WidgetCache
import com.oppositrack.core.widget.WidgetSnapshot
import com.oppositrack.core.widget.currentStreakDays
import com.oppositrack.core.widget.refreshHomeWidget
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.PassingCriteria
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.model.TestResultInput
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainerFeedback
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.WeeklyReview
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.CompleteTrainingUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import com.oppositrack.domain.usecase.training.GetRecentTrainerFeedbackUseCase
import com.oppositrack.domain.usecase.training.UpdateTrainingFeedbackUseCase
import com.oppositrack.domain.usecase.opposition.GetOppositionByIdUseCase
import com.oppositrack.domain.usecase.pinned.GetPinnedMessagesForClientUseCase
import com.oppositrack.domain.usecase.plan.GetPublishedPlanForClientUseCase
import com.oppositrack.domain.usecase.weeklyreview.GetWeekReviewUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import com.oppositrack.domain.util.currentWeekStart
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.UserRepository
import com.oppositrack.domain.repository.TrainingRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.datetime.*
import kotlin.time.Clock

/**
 * ViewModel for Home screen (CLIENT role)
 *
 * Features:
 * - Shows today's training (Hero Section)
 * - Shows 7-day streak widget
 * - Quick actions
 * - Observa cambios de usuario de forma reactiva
 */
class HomeViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getMyTrainingsUseCase: GetMyTrainingsUseCase,
    private val getOppositionByIdUseCase: GetOppositionByIdUseCase,
    private val completeTrainingUseCase: CompleteTrainingUseCase,
    private val updateTrainingFeedbackUseCase: UpdateTrainingFeedbackUseCase,
    private val userRepository: UserRepository,
    private val trainingRepository: TrainingRepository,
    private val oppositionRepository: OppositionRepository,
    // P-05 · aviso de revisión semanal del entrenador
    private val getWeekReviewUseCase: GetWeekReviewUseCase,
    // P-06 · feedback reciente del entrenador anclado a sesiones y marcas
    private val getRecentTrainerFeedbackUseCase: GetRecentTrainerFeedbackUseCase,
    // P-08 · mensaje fijado directo + fijados de los grupos del cliente
    private val getPinnedMessagesForClientUseCase: GetPinnedMessagesForClientUseCase,
    // P-10 · plan publicado por el entrenador y semana en curso
    private val getPublishedPlanForClientUseCase: GetPublishedPlanForClientUseCase,
    // P-20 · caché local que alimenta el widget de inicio
    private val widgetCache: WidgetCache = WidgetCache()
) : BaseViewModel<HomeState, HomeEvent>() {

    /** Token del último feed pedido; descarta respuestas antiguas (P-06). */
    private var feedbackRequestToken = 0

    /** Última lista de entrenamientos cargada; el widget deriva de ella. */
    private var latestTrainings: List<Training> = emptyList()

    override fun initialState() = HomeState()

    init {
        // Obtener el usuario una sola vez y luego iniciar todas las operaciones
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        // Iniciar las 3 operaciones en paralelo, pero reutilizando el user obtenido
                        launch { loadHomeData(user) }
                        launch { observeUserChanges(user) }
                        launch { observeTrainingChanges(user) }
                    } else {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Usuario no autenticado"
                            )
                        }
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al cargar usuario"
                        )
                    }
                }
            )
        }
    }

    override fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.Refresh -> {
                launch {
                    val userResult = getCurrentUserUseCase()
                    userResult.handleResult(
                        onSuccess = { user -> if (user != null) loadHomeData(user) },
                        onError = { _, _ -> }
                    )
                }
            }
            is HomeEvent.StartTraining -> { /* navigation handled by screen */ }
            is HomeEvent.CompleteTraining -> completeTraining(event.trainingId)
            // P-05 · al volver a Inicio se refresca solo el aviso de revisión
            HomeEvent.RefreshWeekReview -> refreshWeekReview()
            // P-06 · y el feedback reciente del entrenador
            HomeEvent.RefreshFeedback -> refreshTrainerFeedback()
            // P-08 · y los mensajes fijados que debe ver el cliente
            HomeEvent.RefreshPinned -> refreshPinnedMessages()
            // P-10 · y el plan publicado (por si el entrenador acaba de publicar)
            HomeEvent.RefreshPublishedPlan -> refreshPublishedPlan()
            HomeEvent.NavigateToCalendar -> { /* navigation handled by screen */ }
            HomeEvent.NavigateToStats -> { /* navigation handled by screen */ }
            HomeEvent.NavigateToRecordResult -> { /* navigation handled by screen */ }
            HomeEvent.ShowResultDialog -> updateState { copy(showResultDialog = true) }
            HomeEvent.DismissResultDialog -> updateState { copy(showResultDialog = false) }
            is HomeEvent.CompleteWithResult -> completeTrainingWithResult(event.result, event.notes)
            is HomeEvent.ChangeStatsFilter -> {
                updateState { copy(trainingStatsFilter = event.filter, isStatsLoading = true) }
                launchRecalculate(event.filter)
            }
            is HomeEvent.ChangeStatsMonth -> {
                updateState { copy(selectedMonth = event.month, trainingStatsFilter = TrainingStatsFilter.MONTHLY, isStatsLoading = true) }
                launchRecalculate(TrainingStatsFilter.MONTHLY)
            }
            is HomeEvent.ChangeStatsYear -> {
                updateState { copy(selectedYear = event.year, isStatsLoading = true) }
                launchRecalculate(state.value.trainingStatsFilter)
            }

            // P-04 · check-in de 3 toques tras completar
            HomeEvent.SkipFeedback -> updateState {
                copy(showFeedbackDialog = false, feedbackError = null)
            }
            is HomeEvent.SaveFeedback -> saveFeedback(
                rpe = event.rpe,
                notes = event.notes,
                sleepQuality = event.sleepQuality,
                painLevel = event.painLevel,
                energyLevel = event.energyLevel
            )
        }
    }

    private fun launchRecalculate(filter: TrainingStatsFilter) {
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) recalculateStats(user.id, filter)
                    else updateState { copy(isStatsLoading = false) }
                },
                onError = { _, _ -> updateState { copy(isStatsLoading = false) } }
            )
        }
    }

    /**
     * Observa cambios en el usuario de forma reactiva
     * Se actualiza automáticamente cuando cambia la oposición u otros datos
     */
    private fun observeUserChanges(user: com.oppositrack.domain.model.User) {
        launch {
            // Observar cambios reactivos del usuario
            userRepository.observeUserProfile(user.id).collectLatest { result ->
                result.handleResult(
                    onSuccess = { updatedUser ->
                        updateState {
                            copy(
                                userId = updatedUser.id,
                                userName = updatedUser.name,
                                oppositionId = updatedUser.oppositionId,
                                userGender = updatedUser.gender,
                                profileImageUrl = updatedUser.profileImageUrl,
                                examDate = updatedUser.examDate
                            )
                        }

                        // P-20 · la fecha de examen también se pinta en el widget
                        syncWidgetCache()

                        // Cargar oposición si cambió
                        updatedUser.oppositionId?.let { oppId ->
                            if (oppId != state.value.oppositionId) {
                                loadOpposition(oppId)
                            }
                        }
                    },
                    onError = { _, _ ->
                        // Ignorar errores de observación
                    }
                )
            }
        }
    }

    /**
     * Observa cambios en entrenamientos de forma reactiva
     * Se actualiza automáticamente cuando se crea/edita/elimina un entrenamiento
     */
    private fun observeTrainingChanges(user: com.oppositrack.domain.model.User) {
        launch {
            // Observar cambios reactivos de entrenamientos
            trainingRepository.observeTrainings(user.id).collectLatest { result ->
                result.handleResult(
                    onSuccess = { trainings ->
                        val today = Clock.System.now()
                        val todayDate = today.toLocalDateTime(TimeZone.currentSystemDefault()).date

                        // Find today's training (not completed, not a note)
                        val todayTraining = trainings.firstOrNull { training ->
                            val trainingDate = training.scheduledDate
                                .toLocalDateTime(TimeZone.currentSystemDefault()).date
                            trainingDate == todayDate &&
                                // F-08: a session in progress still shows up in Home
                                (training.status == TrainingStatus.SCHEDULED ||
                                    training.status == TrainingStatus.IN_PROGRESS) &&
                                training.trainingType != TrainingType.NOTE
                        }

                        // Check if there are completed trainings today
                        val hasCompletedToday = trainings.any { training ->
                            val trainingDate = training.scheduledDate
                                .toLocalDateTime(TimeZone.currentSystemDefault()).date
                            trainingDate == todayDate && training.status == TrainingStatus.COMPLETED
                        }

                        // Calculate 7-day streak
                        val streak = calculateStreak(trainings, todayDate)

                        // Calculate training type counts based on filter
                        val filter = state.value.trainingStatsFilter
                        val typeStats = calculateTrainingTypeStats(trainings, todayDate, filter)
                        val testStats = calculateTestTypeStats(trainings, todayDate, filter)

                        latestTrainings = trainings
                        updateState {
                            copy(
                                entrenamientoHoy = todayTraining,
                                racha = streak,
                                hasCompletedTrainingsToday = hasCompletedToday,
                                trainingTypeCounts = typeStats,
                                testTypeCounts = testStats
                            )
                        }
                        syncWidgetCache()

                        // Load physical test details for TEST_SIMULATION
                        val testId = todayTraining
                            ?.takeIf { it.trainingType == TrainingType.TEST_SIMULATION }
                            ?.physicalTestId
                        if (testId != null) {
                            loadPhysicalTestDetails(testId)
                        } else {
                            updateState { copy(entrenamientoHoyTestName = null, entrenamientoHoyTestUnit = null) }
                        }
                    },
                    onError = { _, _ ->
                        // Ignorar errores de observación
                    }
                )
            }
        }
    }

    private suspend fun loadPhysicalTestDetails(physicalTestId: String) {
        val result = oppositionRepository.getPhysicalTestById(physicalTestId)
        result.handleResult(
            onSuccess = { test ->
                updateState {
                    copy(
                        entrenamientoHoyTestName = test.name,
                        entrenamientoHoyTestUnit = test.measurementUnit.name,
                        physicalTest = test
                    )
                }
            },
            onError = { _, _ -> }
        )
    }

    private fun loadHomeData(user: com.oppositrack.domain.model.User) {
        updateState { copy(isLoading = true, error = null) }
        launch {
            updateState {
                copy(
                    userId = user.id,
                    userName = user.name,
                    oppositionId = user.oppositionId,
                    userGender = user.gender,
                    profileImageUrl = user.profileImageUrl,
                    examDate = user.examDate
                )
            }

            // P-06 · el feedback va en su propia corrutina: es secundario y no
            // debe retrasar el esqueleto ni el entrenamiento de hoy. Aparecerá
            // cuando llegue, sin recargar la pantalla.
            launch { loadTrainerFeedback(user.id) }

            // P-08 · los fijados también son secundarios: se pintan cuando
            // llegan y, si fallan, Inicio sigue funcionando sin tarjeta.
            launch { loadPinnedMessages() }

            // El resto se carga en paralelo. El esqueleto se retira cuando
            // terminan entrenamientos y revisión semanal: así el aviso no
            // aparece a destiempo ni lo pisa una respuesta antigua.
            try {
                coroutineScope {
                    val oppositionDeferred = user.oppositionId?.let { oppId ->
                        async { loadOpposition(oppId) }
                    }
                    val trainingsDeferred = async { loadTrainings(user.id) }
                    // P-05 · el aviso de revisión no bloquea el resto de Inicio.
                    val weekReviewDeferred = async { loadWeekReview(user.id) }
                    // P-10 · el plan publicado es una consulta más; se espera
                    // para que la tarjeta no aparezca un instante después del
                    // resto del contenido (y para que el estado sea
                    // determinista en los tests).
                    val publishedPlanDeferred = async { loadPublishedPlan(user.id) }

                    oppositionDeferred?.await()
                    trainingsDeferred.await()
                    weekReviewDeferred.await()
                    publishedPlanDeferred.await()
                }
            } finally {
                updateState { copy(isLoading = false) }
            }
        }
    }

    private suspend fun loadOpposition(oppositionId: String) {
        val result = getOppositionByIdUseCase(oppositionId)
        result.handleResult(
            onSuccess = { opposition ->
                updateState { copy(oppositionName = opposition.name) }
            },
            onError = { _, _ ->
                // Silently fail, not critical for home screen
            }
        )
    }

    private suspend fun loadTrainings(userId: String) {
        val params = GetMyTrainingsUseCase.Params(
            clientId = userId,
            status = null
        )
        val result = getMyTrainingsUseCase(params)
        result.handleResult(
            onSuccess = { trainings ->
                val today = Clock.System.now()
                val todayDate = today.toLocalDateTime(TimeZone.currentSystemDefault()).date

                // Find today's training (not completed, not a note)
                val todayTraining = trainings.firstOrNull { training ->
                    val trainingDate = training.scheduledDate
                        .toLocalDateTime(TimeZone.currentSystemDefault()).date
                    trainingDate == todayDate &&
                        // F-08: a session in progress still shows up in Home
                        (training.status == TrainingStatus.SCHEDULED ||
                            training.status == TrainingStatus.IN_PROGRESS) &&
                        training.trainingType != TrainingType.NOTE
                }

                // Check if there are completed trainings today
                val hasCompletedToday = trainings.any { training ->
                    val trainingDate = training.scheduledDate
                        .toLocalDateTime(TimeZone.currentSystemDefault()).date
                    trainingDate == todayDate && training.status == TrainingStatus.COMPLETED
                }

                // Calculate 7-day streak
                val streak = calculateStreak(trainings, todayDate)
                val filter = state.value.trainingStatsFilter
                val typeStats = calculateTrainingTypeStats(trainings, todayDate, filter)
                val testStats = calculateTestTypeStats(trainings, todayDate, filter)

                latestTrainings = trainings
                updateState {
                    copy(
                        entrenamientoHoy = todayTraining,
                        racha = streak,
                        hasCompletedTrainingsToday = hasCompletedToday,
                        trainingTypeCounts = typeStats,
                        testTypeCounts = testStats
                    )
                }
                syncWidgetCache()
            },
            onError = { _, message ->
                updateState {
                    copy(
                        error = message ?: "Error al cargar entrenamientos"
                    )
                }
            }
        )
    }

    // =========================================================================
    // P-20 · WIDGET DE INICIO
    // =========================================================================

    /**
     * Publica en la caché local el próximo entrenamiento, la racha y la fecha
     * de examen que ya están en memoria. No hace ninguna petición nueva.
     *
     * Solo avisa al widget si el contenido visible cambió: el observador de
     * entrenamientos puede emitir varias veces con los mismos datos.
     */
    private fun syncWidgetCache() {
        val today = Clock.System.now().toLocalDateTime(APP_TIME_ZONE).date
        val snapshot = WidgetSnapshot.fromTrainings(
            trainings = latestTrainings,
            currentStreak = currentStreakDays(latestTrainings, today),
            examDate = state.value.examDate
        )
        if (widgetCache.save(snapshot)) {
            refreshHomeWidget()
        }
    }

    // =========================================================================
    // P-05 · REVISIÓN SEMANAL
    // =========================================================================

    /**
     * Lee si el entrenador ya revisó la semana en curso. El lunes lo resuelve
     * el dominio (`currentWeekStart`) en Europe/Madrid: Inicio no calcula
     * semanas ni zonas horarias.
     *
     * Si falla no se muestra nada: es un aviso secundario y no debe tapar el
     * error principal de la pantalla ni romper el resto de Inicio.
     */
    private suspend fun loadWeekReview(userId: String) {
        getWeekReviewUseCase(
            GetWeekReviewUseCase.Params(clientId = userId, weekStart = currentWeekStart())
        ).handleResult(
            onSuccess = { review ->
                updateState { copy(weekReview = review) }
            },
            onError = { _, _ -> /* Aviso secundario: se omite en silencio */ }
        )
    }

    /**
     * Refresca solo el aviso al volver a Inicio (cambio de pestaña o vuelta
     * desde otra pantalla), sin volver a mostrar el esqueleto de carga.
     */
    private fun refreshWeekReview() {
        val userId = state.value.userId
        // En la primera composición el usuario aún no está cargado: lo resuelve
        // loadHomeData y así se evita una segunda petición duplicada.
        if (userId.isEmpty()) return

        launch { loadWeekReview(userId) }
    }

    // =========================================================================
    // P-06 · FEED DE FEEDBACK DEL ENTRENADOR
    // =========================================================================

    /**
     * Carga los últimos comentarios del entrenador sobre sesiones y marcas.
     *
     * Es información secundaria: si falla se omite en silencio para no tapar
     * el entrenamiento de hoy ni la revisión semanal.
     */
    private suspend fun loadTrainerFeedback(userId: String) {
        val token = ++feedbackRequestToken
        getRecentTrainerFeedbackUseCase(
            GetRecentTrainerFeedbackUseCase.Params(
                clientId = userId,
                limit = FEEDBACK_LIMIT
            )
        ).handleResult(
            onSuccess = { feedback ->
                // Una respuesta antigua no pisa a una más reciente.
                if (token == feedbackRequestToken) {
                    updateState { copy(recentFeedback = feedback) }
                }
            },
            onError = { _, _ -> /* Feedback secundario: se omite en silencio */ }
        )
    }

    /** Refresca solo el feedback al volver a Inicio, sin recargar la pantalla. */
    private fun refreshTrainerFeedback() {
        val userId = state.value.userId
        if (userId.isEmpty()) return
        launch { loadTrainerFeedback(userId) }
    }

    // =========================================================================
    // P-08 · MENSAJE FIJADO
    // =========================================================================

    /**
     * Carga el fijado directo y los de los grupos del cliente.
     *
     * Es información secundaria: si falla se guarda el error y no se pinta
     * nada, sin tapar la revisión semanal, el feedback ni el entrenamiento de
     * hoy.
     */
    private suspend fun loadPinnedMessages() {
        updateState { copy(isLoadingPinned = true, pinnedError = null) }

        getPinnedMessagesForClientUseCase().handleResult(
            onSuccess = { messages ->
                updateState {
                    copy(
                        pinnedMessages = messages,
                        isLoadingPinned = false,
                        pinnedError = null
                    )
                }
            },
            onError = { _, message ->
                updateState {
                    copy(
                        isLoadingPinned = false,
                        pinnedError = message ?: "No se pudieron cargar los mensajes fijados"
                    )
                }
            }
        )
    }

    /** Refresca solo los fijados al volver a Inicio, sin recargar la pantalla. */
    private fun refreshPinnedMessages() {
        if (state.value.userId.isEmpty()) return
        launch { loadPinnedMessages() }
    }

    // =========================================================================
    // P-10 · PLAN PUBLICADO DEL CLIENTE
    // =========================================================================

    /**
     * Carga el plan PUBLISHED del propio cliente y resuelve la semana en curso.
     *
     * Si no hay plan publicado (o aún está en borrador) el resultado es null y
     * Inicio no pinta tarjeta. Un error también deja la tarjeta oculta: es
     * información secundaria y no debe tapar el entrenamiento de hoy ni la
     * revisión semanal.
     *
     * La fecha de hoy se resuelve una sola vez en la zona de la app y la
     * aritmética de semanas vive en [resolveClientPlanProgress], que solo
     * compara lunes con lunes.
     */
    private suspend fun loadPublishedPlan(userId: String) {
        val today = Clock.System.now().toLocalDateTime(APP_TIME_ZONE).date

        getPublishedPlanForClientUseCase(
            GetPublishedPlanForClientUseCase.Params(clientId = userId)
        ).handleResult(
            onSuccess = { plan ->
                updateState {
                    copy(
                        clientPlan = plan?.let { resolveClientPlanProgress(it, today) }
                    )
                }
            },
            onError = { _, _ ->
                // Sin plan visible: la tarjeta no se pinta. No se pisa un plan
                // ya cargado por un fallo puntual de red.
            }
        )
    }

    /** Refresca solo el plan al volver a Inicio, sin recargar la pantalla. */
    private fun refreshPublishedPlan() {
        val userId = state.value.userId
        if (userId.isEmpty()) return
        launch { loadPublishedPlan(userId) }
    }

    /**
     * Calculate 7-day streak (today and 6 days before)
     */
    private fun calculateStreak(trainings: List<Training>, today: LocalDate): List<DayStreak> {
        val streak = mutableListOf<DayStreak>()

        for (i in 6 downTo 0) {
            val date = today.minus(i, DateTimeUnit.DAY)
            val hasCompletedTraining = trainings.any { training ->
                val trainingDate = training.scheduledDate
                    .toLocalDateTime(TimeZone.currentSystemDefault()).date
                trainingDate == date && training.status == TrainingStatus.COMPLETED
            }

            streak.add(
                DayStreak(
                    date = date,
                    dayOfWeek = getDayOfWeekSpanishInitial(date.dayOfWeek),
                    isCompleted = hasCompletedTraining,
                    isToday = date == today
                )
            )
        }

        return streak
    }

    /**
     * Recalculate stats with a new filter (without reloading everything)
     */
    private suspend fun recalculateStats(userId: String, filter: TrainingStatsFilter) {
        val params = GetMyTrainingsUseCase.Params(clientId = userId, status = null)
        val result = getMyTrainingsUseCase(params)
        result.handleResult(
            onSuccess = { trainings ->
                val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
                val typeStats = calculateTrainingTypeStats(trainings, today, filter)
                val testStats = calculateTestTypeStats(trainings, today, filter)
                updateState { copy(trainingTypeCounts = typeStats, testTypeCounts = testStats, isStatsLoading = false) }
            },
            onError = { _, _ -> updateState { copy(isStatsLoading = false) } }
        )
    }

    /**
     * Filter trainings by selected time range
     */
    private fun filterByRange(trainings: List<Training>, today: LocalDate, filter: TrainingStatsFilter): List<Training> {
        val currentState = state.value
        return when (filter) {
            TrainingStatsFilter.LAST_7_DAYS -> {
                val from = today.minus(6, DateTimeUnit.DAY)
                trainings.filter { training ->
                    val date = training.scheduledDate.toLocalDateTime(TimeZone.currentSystemDefault()).date
                    date in from..today && training.status == TrainingStatus.COMPLETED
                }
            }
            TrainingStatsFilter.MONTHLY -> {
                val month = currentState.selectedMonth
                val year = currentState.selectedYear
                trainings.filter { training ->
                    val date = training.scheduledDate.toLocalDateTime(TimeZone.currentSystemDefault()).date
                    date.month.number == month && date.year == year && training.status == TrainingStatus.COMPLETED
                }
            }
            TrainingStatsFilter.YEARLY -> {
                val year = currentState.selectedYear
                trainings.filter { training ->
                    val date = training.scheduledDate.toLocalDateTime(TimeZone.currentSystemDefault()).date
                    date.year == year && training.status == TrainingStatus.COMPLETED
                }
            }
        }
    }

    private fun calculateTrainingTypeStats(
        trainings: List<Training>,
        today: LocalDate,
        filter: TrainingStatsFilter
    ): Map<TrainingType, Int> {
        val filtered = filterByRange(trainings, today, filter)
        return filtered
            .filter { it.trainingType != TrainingType.NOTE }
            .groupBy { it.trainingType }
            .mapValues { (_, list) -> list.size }
    }

    private fun calculateTestTypeStats(
        trainings: List<Training>,
        today: LocalDate,
        filter: TrainingStatsFilter
    ): Map<String, Int> {
        val filtered = filterByRange(trainings, today, filter)
        return filtered
            .filter { it.trainingType == TrainingType.TEST_SIMULATION }
            .groupBy { it.title }
            .mapValues { (_, list) -> list.size }
    }

    /**
     * Complete a TEST_SIMULATION training with the user's result
     */
    private fun completeTrainingWithResult(result: TestResultInput, notes: String?) {
        val trainingId = state.value.entrenamientoHoy?.id ?: return
        launch {
            updateState { copy(isLoading = true, showResultDialog = false) }

            val physicalTest = state.value.physicalTest
            val passingCriteria: PassingCriteria? = physicalTest?.let { test ->
                when (state.value.userGender) {
                    Gender.MALE -> test.passingCriteriaMale
                    Gender.FEMALE -> test.passingCriteriaFemale
                    null -> test.passingCriteriaMale
                }
            }

            val params = CompleteTrainingUseCase.Params(
                trainingId = trainingId,
                testResult = result,
                passingCriteria = passingCriteria,
                notes = notes
            )
            val useCaseResult = completeTrainingUseCase(params)

            useCaseResult.handleResult(
                onSuccess = { completed ->
                    // P-04 · el check-in se pide después de guardar el resultado
                    openPostCompletionFeedback(completed)
                    reloadHomeData()
                },
                onError = { _, message ->
                    updateState {
                        copy(isLoading = false, error = message ?: "Error al completar entrenamiento")
                    }
                }
            )
        }
    }

    /**
     * Complete a training
     */
    private fun completeTraining(trainingId: String) {
        launch {
            updateState { copy(isLoading = true) }

            val params = CompleteTrainingUseCase.Params(trainingId)
            val result = completeTrainingUseCase(params)

            result.handleResult(
                onSuccess = { completed ->
                    // P-04 · check-in de 3 toques antes de recargar Inicio
                    openPostCompletionFeedback(completed)
                    // Reload home data to update streak and today's training
                    reloadHomeData()
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al completar entrenamiento"
                        )
                    }
                }
            )
        }
    }

    // =========================================================================
    // P-04 · CHECK-IN DE 3 TOQUES
    // =========================================================================

    /**
     * Keeps the freshly completed training and its current feedback so the
     * check-in dialog opens initialized with what is already stored (editing
     * only the RPE must not wipe a previous check-in).
     */
    private fun openPostCompletionFeedback(training: Training) {
        updateState {
            copy(
                showFeedbackDialog = true,
                feedbackTrainingId = training.id,
                feedbackRpe = training.rpe,
                feedbackNotes = training.sessionNotes.orEmpty(),
                feedbackSleepQuality = training.sleepQuality,
                feedbackPainLevel = training.painLevel,
                feedbackEnergyLevel = training.energyLevel,
                feedbackError = null
            )
        }
    }

    private fun saveFeedback(
        rpe: Int?,
        notes: String?,
        sleepQuality: Int?,
        painLevel: Int?,
        energyLevel: Int?
    ) {
        val trainingId = state.value.feedbackTrainingId ?: return
        if (state.value.isSavingFeedback) return

        updateState { copy(isSavingFeedback = true, feedbackError = null) }
        launch {
            val result = updateTrainingFeedbackUseCase(
                UpdateTrainingFeedbackUseCase.Params(
                    trainingId = trainingId,
                    rpe = rpe,
                    sessionNotes = notes,
                    sleepQuality = sleepQuality,
                    painLevel = painLevel,
                    energyLevel = energyLevel
                )
            )
            result.handleResult(
                onSuccess = { updated ->
                    updateState {
                        copy(
                            isSavingFeedback = false,
                            showFeedbackDialog = false,
                            feedbackTrainingId = updated.id,
                            feedbackRpe = updated.rpe,
                            feedbackNotes = updated.sessionNotes.orEmpty(),
                            feedbackSleepQuality = updated.sleepQuality,
                            feedbackPainLevel = updated.painLevel,
                            feedbackEnergyLevel = updated.energyLevel,
                            feedbackError = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSavingFeedback = false,
                            feedbackError = message
                                ?: "No se pudieron guardar tus sensaciones. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    /** Loads the current user and refreshes Inicio without losing the dialog. */
    private suspend fun reloadHomeData() {
        getCurrentUserUseCase().handleResult(
            onSuccess = { user ->
                if (user != null) {
                    loadHomeData(user)
                } else {
                    updateState { copy(isLoading = false) }
                }
            },
            onError = { _, _ -> updateState { copy(isLoading = false) } }
        )
    }
}

/**
 * State for Home screen
 */
data class HomeState(
    val userId: String = "",
    val userName: String = "",
    val profileImageUrl: String? = null,
    val oppositionId: String? = null,
    val oppositionName: String? = null,
    val entrenamientoHoy: Training? = null,
    val entrenamientoHoyTestName: String? = null,   // Only for TEST_SIMULATION
    val entrenamientoHoyTestUnit: String? = null,   // TestUnit.name, only for TEST_SIMULATION
    val physicalTest: PhysicalTest? = null,         // Full PhysicalTest for dialog
    val userGender: Gender? = null,
    val examDate: LocalDate? = null,                // F-01: fecha del examen
    val showResultDialog: Boolean = false,
    // P-04 · check-in de 3 toques tras completar desde Inicio
    val showFeedbackDialog: Boolean = false,
    val feedbackTrainingId: String? = null,
    val feedbackRpe: Int? = null,
    val feedbackNotes: String = "",
    val feedbackSleepQuality: Int? = null,
    val feedbackPainLevel: Int? = null,
    val feedbackEnergyLevel: Int? = null,
    val isSavingFeedback: Boolean = false,
    val feedbackError: String? = null,
    val racha: List<DayStreak> = emptyList(),
    val hasCompletedTrainingsToday: Boolean = false,
    /** P-05 · revisión de la semana en curso; null = sin revisar (o sin cargar). */
    val weekReview: WeeklyReview? = null,
    /** P-06 · últimos comentarios del entrenador (máx. 3). Vacío = sin feedback. */
    val recentFeedback: List<TrainerFeedback> = emptyList(),
    /** P-08 · fijado directo + fijados de los grupos del cliente. */
    val pinnedMessages: List<PinnedMessage> = emptyList(),
    val isLoadingPinned: Boolean = true,
    /** Error al cargar fijados: secundario, la UI no pinta la tarjeta. */
    val pinnedError: String? = null,
    /** P-10 · plan publicado con la semana en curso; null = no hay tarjeta. */
    val clientPlan: ClientPlanProgress? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    // Training type stats
    val trainingStatsFilter: TrainingStatsFilter = TrainingStatsFilter.LAST_7_DAYS,
    val selectedMonth: Int = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).month.number,
    val selectedYear: Int = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).year,
    val isStatsLoading: Boolean = false,
    val trainingTypeCounts: Map<TrainingType, Int> = emptyMap(),
    // Test type stats (from completed TEST_SIMULATION trainings)
    val testTypeCounts: Map<String, Int> = emptyMap()  // physicalTest name -> count
) : UiState {
    val hasOppositionConfigured: Boolean
        get() = oppositionId != null
    val totalTrainingCount: Int
        get() = trainingTypeCounts.values.sum()
    val totalTestCount: Int
        get() = testTypeCounts.values.sum()

    /** P-08 · fijado directo, el que se muestra como principal en Inicio. */
    val directPinnedMessage: PinnedMessage?
        get() = pinnedMessages.firstOrNull { !it.isForGroup }

    /** P-08 · fijados de los grupos del cliente. */
    val groupPinnedMessages: List<PinnedMessage>
        get() = pinnedMessages.filter { it.isForGroup }
}

enum class TrainingStatsFilter { LAST_7_DAYS, MONTHLY, YEARLY }

/** P-06 · máximo de comentarios que pinta el feed de Inicio. */
private const val FEEDBACK_LIMIT = 3

/**
 * Events for Home screen
 */
sealed class HomeEvent : UiEvent {
    data object Refresh : HomeEvent()
    /** P-05 · recarga solo el aviso de revisión semanal al volver a Inicio. */
    data object RefreshWeekReview : HomeEvent()
    /** P-06 · recarga solo el feedback del entrenador al volver a Inicio. */
    data object RefreshFeedback : HomeEvent()
    /** P-08 · recarga solo los mensajes fijados al volver a Inicio. */
    data object RefreshPinned : HomeEvent()
    /** P-10 · recarga solo el plan publicado al volver a Inicio. */
    data object RefreshPublishedPlan : HomeEvent()
    data class StartTraining(val trainingId: String) : HomeEvent()
    data class CompleteTraining(val trainingId: String) : HomeEvent()
    data object NavigateToCalendar : HomeEvent()
    data object NavigateToStats : HomeEvent()
    data object NavigateToRecordResult : HomeEvent()
    data object ShowResultDialog : HomeEvent()
    data object DismissResultDialog : HomeEvent()
    data class CompleteWithResult(val result: TestResultInput, val notes: String?) : HomeEvent()
    // P-04 · check-in de 3 toques
    data object SkipFeedback : HomeEvent()
    data class SaveFeedback(
        val rpe: Int?,
        val notes: String?,
        val sleepQuality: Int? = null,
        val painLevel: Int? = null,
        val energyLevel: Int? = null
    ) : HomeEvent()
    data class ChangeStatsFilter(val filter: TrainingStatsFilter) : HomeEvent()
    data class ChangeStatsMonth(val month: Int) : HomeEvent()
    data class ChangeStatsYear(val year: Int) : HomeEvent()
}

/**
 * Get Spanish initial for day of week
 */
private fun getDayOfWeekSpanishInitial(dayOfWeek: DayOfWeek): String {
    return when (dayOfWeek) {
        DayOfWeek.MONDAY -> "L"      // Lunes
        DayOfWeek.TUESDAY -> "M"     // Martes
        DayOfWeek.WEDNESDAY -> "X"   // Miércoles
        DayOfWeek.THURSDAY -> "J"    // Jueves
        DayOfWeek.FRIDAY -> "V"      // Viernes
        DayOfWeek.SATURDAY -> "S"    // Sábado
        DayOfWeek.SUNDAY -> "D"      // Domingo
    }
}

/**
 * Represents one day in the 7-day streak widget
 */
data class DayStreak(
    val date: LocalDate,
    val dayOfWeek: String, // "L", "M", "X", etc.
    val isCompleted: Boolean,
    val isToday: Boolean
)
