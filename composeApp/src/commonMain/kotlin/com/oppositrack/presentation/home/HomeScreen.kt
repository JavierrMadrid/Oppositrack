package com.oppositrack.presentation.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.displayName
import com.oppositrack.presentation.components.ExamCountdownCard
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.components.ResultInputDialog
import com.oppositrack.presentation.components.SkeletonCard
import com.oppositrack.presentation.components.SkeletonCircle
import com.oppositrack.presentation.components.SkeletonText
import com.oppositrack.presentation.components.StreakWidget
import com.oppositrack.presentation.components.TrainingHeroCard
import com.oppositrack.presentation.pinned.ClientPinnedMessagesSection
import com.oppositrack.presentation.training.detail.SessionFeedbackDialog
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.theme.tabular
import com.oppositrack.presentation.util.formatExamDateShort
import com.oppositrack.presentation.util.formatReviewDate
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Instant

/** Alto del saludo simulado en el esqueleto de carga. */
private val SkeletonHeadingHeight = 28.dp

/** Lado del tile de acción rápida. */
private val QuickActionMinHeight = 88.dp

/**
 * Home screen - different content based on user role
 *
 * CLIENT: Hero Section + Streak Widget + Quick Actions
 * TRAINER: CRM view with client list
 *
 * @param isClient True if user is CLIENT, false if TRAINER
 * @param onNavigateToSelectOpposition Optional navigation to select opposition
 * @param onNavigateToCalendar Optional navigation to calendar (for client quick actions)
 * @param onNavigateToStats Optional navigation to stats (for client quick actions)
 * @param onNavigateToCreateTraining Optional navigation to record result (for client quick actions)
 * @param onNavigateToTrainingDetail Optional navigation to training detail
 * @param onNavigateToEditProfile Optional navigation to edit profile (exam date card, F-01)
 */
@Composable
fun HomeScreen(
    isClient: Boolean,
    onNavigateToSelectOpposition: (() -> Unit)? = null,
    onNavigateToCalendar: (() -> Unit)? = null,
    onNavigateToStats: (() -> Unit)? = null,
    onNavigateToCreateTraining: (() -> Unit)? = null,
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)? = null,
    onNavigateToRecordResult: ((physicalTestId: String, testName: String, testUnit: String, trainingId: String) -> Unit)? = null,
    onNavigateToEditProfile: (() -> Unit)? = null
) {
    if (isClient) {
        HomeScreenClient(
            onNavigateToSelectOpposition = onNavigateToSelectOpposition,
            onNavigateToCalendar = onNavigateToCalendar,
            onNavigateToStats = onNavigateToStats,
            onNavigateToCreateTraining = onNavigateToCreateTraining,
            onNavigateToTrainingDetail = onNavigateToTrainingDetail,
            onNavigateToRecordResult = onNavigateToRecordResult,
            onNavigateToEditProfile = onNavigateToEditProfile
        )
    } else {
        HomeScreenTrainer()
    }
}

/**
 * Home screen for CLIENT role
 *
 * Usa observeUserChanges() en el ViewModel para actualizaciones automáticas.
 * No necesita triggers manuales - los cambios se propagan vía StateFlow.
 */
@Composable
private fun HomeScreenClient(
    viewModel: HomeViewModel = koinViewModel(),
    onNavigateToSelectOpposition: (() -> Unit)?,
    onNavigateToCalendar: (() -> Unit)?,
    onNavigateToStats: (() -> Unit)?,
    onNavigateToCreateTraining: (() -> Unit)?,
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)?,
    onNavigateToRecordResult: ((physicalTestId: String, testName: String, testUnit: String, trainingId: String) -> Unit)?,
    onNavigateToEditProfile: (() -> Unit)?
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    // P-05 · al volver a Inicio se comprueba si el entrenador revisó la semana
    // mientras el cliente estaba en otra pestaña o pantalla. El ViewModel no
    // repite la petición en la primera carga, que ya la hace loadHomeData().
    LaunchedEffect(Unit) {
        viewModel.onEvent(HomeEvent.RefreshWeekReview)
        // P-06 · y el feedback reciente del entrenador, sin recargar Inicio.
        viewModel.onEvent(HomeEvent.RefreshFeedback)
        // P-08 · y los mensajes fijados de su entrenador o de sus grupos.
        viewModel.onEvent(HomeEvent.RefreshPinned)
        // P-10 · y el plan publicado, por si el entrenador acaba de publicarlo.
        viewModel.onEvent(HomeEvent.RefreshPublishedPlan)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        // Greeting with profile avatar
        if (!state.isLoading && state.userName.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Text(
                        text = "¡Hola, ${state.userName.split(" ").firstOrNull() ?: state.userName}!",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        // V-06 · encabezado de pantalla para lectores de pantalla.
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "¿Listo para entrenar hoy?",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Profile avatar (photo or initials)
                Box(
                    modifier = Modifier
                        .size(Sizes.touchTarget)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.profileImageUrl != null) {
                        AsyncImage(
                            model = state.profileImageUrl,
                            contentDescription = "Foto de perfil",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val initials = state.userName.split(" ")
                            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                            .take(2)
                            .joinToString("")
                        if (initials.isNotEmpty()) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Opposition indicator
        if (!state.isLoading) {
            if (!state.hasOppositionConfigured) {
                // Show configuration prompt
                ModernCard(
                    onClick = { onNavigateToSelectOpposition?.invoke() }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                        ) {
                            Text(
                                text = "Configura tu oposición",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Necesitas configurar tu oposición para crear simulaciones de pruebas",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (state.oppositionName != null) {
                // Show current opposition
                AssistChip(
                    onClick = { onNavigateToSelectOpposition?.invoke() },
                    label = {
                        Text(
                            text = "${state.oppositionName}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconSmall)
                        )
                    }
                )
            }
        }

        // Loading state
        if (state.isLoading) {
            HomeLoadingSkeleton()
        }

        // Error state
        state.error?.let { error ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Text(
                    text = error,
                    modifier = Modifier.padding(Spacing.lg),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        // Content (when not loading)
        if (!state.isLoading) {
            // F-01: cuenta atrás hasta la fecha del examen
            ExamCountdownCard(
                examDate = state.examDate,
                onSetExamDate = onNavigateToEditProfile,
                onChangeExamDate = onNavigateToEditProfile
            )

            // P-05 · aviso de revisión semanal: solo si el entrenador ya la marcó
            state.weekReview?.let { review ->
                WeekReviewBanner(reviewedAt = review.reviewedAt)
            }

            // Hero Section: Today's Training
            TrainingHeroCard(
                training = state.entrenamientoHoy,
                onClick = { trainingId ->
                    // Navigate to training detail
                    onNavigateToTrainingDetail?.invoke(trainingId, false)
                },
                onEditClick = null, // No mostrar botón de editar en Home
                onCompleteClick = { trainingId ->
                    val training = state.entrenamientoHoy
                    if (training?.trainingType == TrainingType.TEST_SIMULATION && state.physicalTest != null) {
                        viewModel.onEvent(HomeEvent.ShowResultDialog)
                    } else {
                        viewModel.onEvent(HomeEvent.CompleteTraining(trainingId))
                    }
                },
                hasCompletedTrainings = state.hasCompletedTrainingsToday
            )

            // P-06 · feedback reciente del entrenador (sesiones y marcas).
            // Va después del entrenamiento de hoy para no taparlo.
            TrainerFeedbackSection(
                feedback = state.recentFeedback,
                onOpenTraining = { trainingId ->
                    onNavigateToTrainingDetail?.invoke(trainingId, false)
                }
            )

            // P-08 · mensaje fijado del entrenador (directo como principal y,
            // si lo hay, el del grupo). Va después del feedback y del
            // entrenamiento de hoy para no tapar ninguna acción principal.
            ClientPinnedMessagesSection(
                directMessage = state.directPinnedMessage,
                groupMessages = state.groupPinnedMessages
            )

            // P-10 · plan de entrenamiento publicado. Va después de la revisión
            // semanal, el entrenamiento de hoy, el feedback y el mensaje fijado
            // para no tapar ninguna de esas acciones.
            state.clientPlan?.let { progress ->
                ClientPlanCard(progress = progress)
            }

            // Streak Widget
            if (state.racha.isNotEmpty()) {
                StreakWidget(streak = state.racha)
            }

            // === Sección de estadísticas (entrenamientos + simulaciones, filtro compartido) ===
            com.oppositrack.presentation.components.TrainingStatsSection(
                typeCounts = state.trainingTypeCounts,
                totalTrainingCount = state.totalTrainingCount,
                testCounts = state.testTypeCounts,
                totalTestCount = state.totalTestCount,
                selectedFilter = state.trainingStatsFilter,
                selectedMonth = state.selectedMonth,
                selectedYear = state.selectedYear,
                isStatsLoading = state.isStatsLoading,
                onFilterChange = { viewModel.onEvent(HomeEvent.ChangeStatsFilter(it)) },
                onMonthChange = { viewModel.onEvent(HomeEvent.ChangeStatsMonth(it)) },
                onYearChange = { viewModel.onEvent(HomeEvent.ChangeStatsYear(it)) }
            )

            // Quick Actions
            Text(
                text = "Acciones Rápidas",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                // Calendar
                QuickActionButton(
                    text = "Calendario",
                    icon = Icons.Default.CalendarToday,
                    onClick = { onNavigateToCalendar?.invoke() },
                    modifier = Modifier.weight(1f)
                )

                // Stats
                QuickActionButton(
                    text = "Estadísticas",
                    icon = Icons.Default.BarChart,
                    onClick = { onNavigateToStats?.invoke() },
                    modifier = Modifier.weight(1f)
                )

                // Record Result
                QuickActionButton(
                    text = "Registrar",
                    icon = Icons.Default.Add,
                    onClick = { onNavigateToCreateTraining?.invoke() },
                    modifier = Modifier.weight(1f)
                )
            }

            // Spacer at bottom for scroll
            Spacer(modifier = Modifier.height(Spacing.lg))
        }
    }

    // TEST_SIMULATION result dialog
    state.physicalTest?.let { physicalTest ->
        if (state.showResultDialog) {
            ResultInputDialog(
                testName = physicalTest.name,
                testUnit = physicalTest.measurementUnit,
                physicalTest = physicalTest,
                userGender = state.userGender,
                onDismiss = { viewModel.onEvent(HomeEvent.DismissResultDialog) },
                onConfirm = { result, notes ->
                    viewModel.onEvent(HomeEvent.CompleteWithResult(result, notes))
                }
            )
        }
    }

    // P-04 · check-in de 3 toques al completar el entrenamiento de hoy.
    // Reutiliza el mismo diálogo del detalle: RPE + sueño/dolor/energía + notas.
    if (state.showFeedbackDialog) {
        SessionFeedbackDialog(
            initialRpe = state.feedbackRpe,
            initialNotes = state.feedbackNotes,
            initialSleepQuality = state.feedbackSleepQuality,
            initialPainLevel = state.feedbackPainLevel,
            initialEnergyLevel = state.feedbackEnergyLevel,
            isSaving = state.isSavingFeedback,
            isPostCompletion = true,
            error = state.feedbackError,
            onSave = { rpe, notes, sleepQuality, painLevel, energyLevel ->
                viewModel.onEvent(
                    HomeEvent.SaveFeedback(
                        rpe = rpe,
                        notes = notes,
                        sleepQuality = sleepQuality,
                        painLevel = painLevel,
                        energyLevel = energyLevel
                    )
                )
            },
            onSkip = { viewModel.onEvent(HomeEvent.SkipFeedback) }
        )
    }
}

/**
 * P-05 · aviso discreto de que el entrenador ya revisó la semana en curso.
 *
 * Solo se pinta cuando existe revisión: sin ella, Inicio no añade nada. El
 * mensaje se anuncia como un único bloque con lector de pantalla y no depende
 * del color (texto e icono lo dicen todo, en claro y en oscuro).
 */
@Composable
private fun WeekReviewBanner(reviewedAt: Instant) {
    ModernCard(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        containerColor = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Verified,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconLarge),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = "Tu entrenador ha revisado tu semana",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "Revisado el ${formatReviewDate(reviewedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

/**
 * P-10 · tarjeta del plan de entrenamiento publicado en Inicio del cliente.
 *
 * El encabezado activo es exactamente "Semana X de Y · preparada por
 * [entrenador]". Antes del inicio se muestra "Empieza el …" y después del
 * examen "Plan finalizado". La semana actual y el número de sesiones los
 * resuelve el ViewModel con weekStartOf sobre los weekStart de las semanas;
 * aquí solo se pinta. La tarjeta se anuncia como un único bloque para el
 * lector de pantalla y no depende del color.
 */
@Composable
internal fun ClientPlanCard(progress: ClientPlanProgress) {
    val plan = progress.plan
    val trainer = progress.trainerName?.trim()?.takeIf { it.isNotEmpty() }

    val headline = when (progress.phase) {
        ClientPlanPhase.ACTIVE -> {
            val week = progress.weekNumber
            when {
                week == null -> "Plan de ${progress.totalWeeks} semanas"
                trainer != null ->
                    "Semana $week de ${progress.totalWeeks} · preparada por $trainer"
                else -> "Semana $week de ${progress.totalWeeks}"
            }
        }
        ClientPlanPhase.NOT_STARTED ->
            "Empieza el ${formatExamDateShort(plan.startDate)}"
        ClientPlanPhase.FINISHED -> "Plan finalizado"
    }

    ModernCard(
        modifier = Modifier.semantics(mergeDescendants = true) {}
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.EventNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(Sizes.iconMedium)
            )
            Text(
                text = "Plan de entrenamiento",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(Spacing.sm))

        Text(
            text = headline,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        val currentWeek = progress.currentWeek
        when (progress.phase) {
            ClientPlanPhase.ACTIVE -> {
                if (currentWeek != null) {
                    Spacer(modifier = Modifier.height(Spacing.xs))
                    Text(
                        text = "Semana del ${formatExamDateShort(currentWeek.weekStart)} · " +
                            currentWeek.block.displayName(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val focus = currentWeek.focus?.trim()?.takeIf { it.isNotEmpty() }
                    if (focus != null) {
                        Spacer(modifier = Modifier.height(Spacing.xs))
                        Text(
                            text = focus,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(Spacing.sm))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FitnessCenter,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconSmall),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = sessionCountLabel(progress.sessionsThisWeek),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(Spacing.xs))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconSmall),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${progress.totalWeeks} semanas en total",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            ClientPlanPhase.NOT_STARTED -> {
                if (trainer != null) {
                    Spacer(modifier = Modifier.height(Spacing.xs))
                    Text(
                        text = "Preparada por $trainer para ${progress.totalWeeks} semanas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = "Examen: ${formatExamDateShort(plan.examDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ClientPlanPhase.FINISHED -> {
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = "El examen fue el ${formatExamDateShort(plan.examDate)}. " +
                        "Habla con tu entrenador para el siguiente plan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** "3 sesiones esta semana" / "1 sesión esta semana" / "Sin sesiones". */
private fun sessionCountLabel(count: Int): String = when (count) {
    0 -> "Sin sesiones esta semana"
    1 -> "1 sesión esta semana"
    else -> "$count sesiones esta semana"
}

/**
 * Esqueleto de la primera carga: saludo, entrenamiento de hoy, racha y
 * estadísticas. Mantiene el mismo ritmo vertical que el contenido real para que
 * no haya saltos cuando llegan los datos.
 */
@Composable
private fun HomeLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Cargando" },
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        // Saludo + avatar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                SkeletonText(widthFraction = 0.65f, height = SkeletonHeadingHeight)
                SkeletonText(widthFraction = 0.45f)
            }
            SkeletonCircle(size = Sizes.touchTarget)
        }

        // Entrenamiento de hoy
        SkeletonCard(lines = 3)

        // Racha: título y siete días
        ModernCard {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SkeletonText(widthFraction = 0.3f, height = SkeletonHeadingHeight)
                    SkeletonText(widthFraction = 0.2f)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    repeat(7) {
                        SkeletonCircle()
                    }
                }
            }
        }

        // Estadísticas
        SkeletonCard(lines = 2)
    }
}

/**
 * Quick action tile: a soft surface with a cobalt icon capsule.
 * Keeps the three actions aligned and readable without competing with the
 * primary content of the screen.
 */
@Composable
private fun QuickActionButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = QuickActionMinHeight),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.sm, vertical = Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconMedium),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.height(Spacing.sm))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

/**
 * Home screen for TRAINER role
 * TODO: Implement CRM view with client list
 */
@Composable
private fun HomeScreenTrainer() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Home Entrenador\n\n(Próximamente: CRM + Lista Clientes)",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
