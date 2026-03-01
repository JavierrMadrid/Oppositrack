package com.oppositrack.presentation.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.components.ResultInputDialog
import com.oppositrack.presentation.components.StreakWidget
import com.oppositrack.presentation.components.TrainingHeroCard
import org.koin.compose.viewmodel.koinViewModel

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
 */
@Composable
fun HomeScreen(
    isClient: Boolean,
    onNavigateToSelectOpposition: (() -> Unit)? = null,
    onNavigateToCalendar: (() -> Unit)? = null,
    onNavigateToStats: (() -> Unit)? = null,
    onNavigateToCreateTraining: (() -> Unit)? = null,
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)? = null,
    onNavigateToRecordResult: ((physicalTestId: String, testName: String, testUnit: String, trainingId: String) -> Unit)? = null
) {
    if (isClient) {
        HomeScreenClient(
            onNavigateToSelectOpposition = onNavigateToSelectOpposition,
            onNavigateToCalendar = onNavigateToCalendar,
            onNavigateToStats = onNavigateToStats,
            onNavigateToCreateTraining = onNavigateToCreateTraining,
            onNavigateToTrainingDetail = onNavigateToTrainingDetail,
            onNavigateToRecordResult = onNavigateToRecordResult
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
    onNavigateToRecordResult: ((physicalTestId: String, testName: String, testUnit: String, trainingId: String) -> Unit)?
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()


    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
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
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "¡Hola, ${state.userName.split(" ").firstOrNull() ?: state.userName}!",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Listo para entrenar hoy?",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Profile avatar (photo or initials)
                Box(
                    modifier = Modifier
                        .size(48.dp)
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }

        // Loading state
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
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
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        // Content (when not loading)
        if (!state.isLoading) {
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
                isStatsLoading = state.isStatsLoading,
                onFilterChange = { viewModel.onEvent(HomeEvent.ChangeStatsFilter(it)) }
            )

            // Quick Actions
            Text(
                text = "Acciones Rápidas",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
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
            Spacer(modifier = Modifier.height(16.dp))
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
}

/**
 * Quick action button — filled tonal tile with rounded corners.
 * Visible in both light and dark mode without needing an outline.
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
        modifier = modifier.height(80.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Unified stats section — training type donut + test simulation donut in a single card.
 * The Semana/Mes/Año filter applies to BOTH charts.
 *
 * Colors are visually distinct: blue (Libre), amber (Entrenador), emerald (Simulación).
 */
@Composable
private fun TrainingStatsSection(
    typeCounts: Map<TrainingType, Int>,
    totalTrainingCount: Int,
    testCounts: Map<String, Int>,
    totalTestCount: Int,
    selectedFilter: TrainingStatsFilter,
    isStatsLoading: Boolean = false,
    onFilterChange: (TrainingStatsFilter) -> Unit
) {
    // 3 visually distinct colors — no greens repeated
    val colorFree      = MaterialTheme.colorScheme.primary         // blue
    val colorTrainer   = Color(0xFFF59E0B)                         // amber
    val colorSim       = MaterialTheme.colorScheme.secondary       // emerald

    val trainingSegments = listOf(
        Triple(colorFree,    typeCounts[TrainingType.FREE]             ?: 0, "Libre"),
        Triple(colorTrainer, typeCounts[TrainingType.TRAINER_ASSIGNED] ?: 0, "Entrenador"),
        Triple(colorSim,     typeCounts[TrainingType.TEST_SIMULATION]  ?: 0, "Simulación")
    )

    // Test palette: blue, emerald, amber, red, purple — no duplicates
    val testPalette = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        Color(0xFFF59E0B),
        MaterialTheme.colorScheme.error,
        Color(0xFF8B5CF6)
    )
    val testSegments = testCounts.entries.mapIndexed { idx, (name, count) ->
        Triple(testPalette[idx % testPalette.size], count, name)
    }

    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {

            // ── Header + filter (compartido para ambas gráficas) ──────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Estadísticas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TrainingStatsFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = filter == selectedFilter,
                            onClick = { onFilterChange(filter) },
                            label = {
                                Text(
                                    text = when (filter) {
                                        TrainingStatsFilter.WEEKLY  -> "Semana"
                                        TrainingStatsFilter.MONTHLY -> "Mes"
                                        TrainingStatsFilter.YEARLY  -> "Año"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }

            // ── Loading state ─────────────────────────────────────────────
            if (isStatsLoading) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {

            // ── Gráfica 1: Entrenamientos por tipo ───────────────────────
            Text(
                text = "Entrenamientos completados",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                DonutChart(
                    segments = trainingSegments,
                    totalCount = totalTrainingCount,
                    modifier = Modifier.size(140.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    trainingSegments.forEach { (color, count, label) ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(modifier = Modifier.size(10.dp), shape = CircleShape, color = color) {}
                            Text(
                                text = "$label: $count",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // ── Gráfica 2: Simulaciones por prueba ───────────────────────
            Text(
                text = "Simulaciones completadas",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                DonutChart(
                    segments = testSegments,
                    totalCount = totalTestCount,
                    modifier = Modifier.size(140.dp)
                )
                if (testSegments.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        testSegments.forEach { (color, count, label) ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(modifier = Modifier.size(10.dp), shape = CircleShape, color = color) {}
                                Text(
                                    text = "${if (label.length > 14) label.take(14) + "…" else label}: $count",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Sin simulaciones completadas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            } // end else isStatsLoading
        }
    }
}

/**
 * Donut / pie chart drawn with Canvas.
 * Segments are rendered from -90° (top) clockwise.
 * When totalCount == 0, draws an empty circle using surfaceVariant color.
 */
@Composable
private fun DonutChart(
    segments: List<Triple<Color, Int, String>>,
    totalCount: Int,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 900),
        label = "donut_fill"
    )
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 38.dp.toPx()
            val diameter = minOf(size.width, size.height)
            val arcSz = Size(diameter - strokePx, diameter - strokePx)
            val topLeft = Offset(
                x = (size.width - arcSz.width) / 2f,
                y = (size.height - arcSz.height) / 2f
            )

            if (totalCount == 0 || segments.isEmpty()) {
                drawArc(
                    color = emptyColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSz,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
            } else {
                var startAngle = -90f
                segments.forEach { (color, value, _) ->
                    val fraction = value.toFloat() / totalCount
                    val sweep = fraction * 360f * animatedProgress
                    if (sweep > 0f) {
                        drawArc(
                            color = color,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSz,
                            style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                        )
                    }
                    startAngle += fraction * 360f * animatedProgress
                }
            }
        }

        // Center label
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$totalCount",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "total",
                style = MaterialTheme.typography.labelSmall,
                color = onSurfaceVariant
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
