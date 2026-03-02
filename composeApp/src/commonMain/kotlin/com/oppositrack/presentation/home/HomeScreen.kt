package com.oppositrack.presentation.home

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
