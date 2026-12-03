package com.oppositrack.presentation.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.presentation.components.TrainerSeal
import com.oppositrack.presentation.components.trainerSealText
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

/**
 * Client Dashboard screen UI.
 * Shows upcoming trainings, progress, and quick actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientDashboardScreen(
    state: ClientDashboardState,
    onEvent: (ClientDashboardEvent) -> Unit,
    onNavigateToTrainingDetail: (String, Boolean) -> Unit,
    onNavigateToTrainingsList: () -> Unit,
    onNavigateToProgress: () -> Unit,
    onNavigateToRecordResult: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (state.userName.isNotEmpty()) "Hola, ${state.userName}" else "Inicio"
                    )
                },
                actions = {
                    IconButton(onClick = { onEvent(ClientDashboardEvent.Refresh) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onNavigateToRecordResult) {
                Icon(Icons.Default.Add, contentDescription = "Registrar resultado")
            }
        }
    ) { paddingValues ->
        if (state.isRefreshing && !state.hasUpcomingTrainings) {
            Box(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { Spacer(modifier = Modifier.height(8.dp)) }

                item {
                    QuickActionsCard(
                        onNavigateToTrainingsList = onNavigateToTrainingsList,
                        onNavigateToProgress = onNavigateToProgress,
                        onNavigateToRecordResult = onNavigateToRecordResult
                    )
                }

                item {
                    UpcomingTrainingsCard(
                        loadingState = state.upcomingTrainings,
                        onTrainingClick = { trainingId ->
                            onEvent(ClientDashboardEvent.NavigateToTrainingDetail(trainingId))
                            onNavigateToTrainingDetail(trainingId, false)
                        },
                        onSeeAllClick = onNavigateToTrainingsList
                    )
                }

                if (state.hasProgress) {
                    item {
                        ProgressCard(
                            progressData = state.progress.data!!,
                            onNavigateToProgress = onNavigateToProgress
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }
}

// ─── Quick actions ────────────────────────────────────────────────────────────

@Composable
private fun QuickActionsCard(
    onNavigateToTrainingsList: () -> Unit,
    onNavigateToProgress: () -> Unit,
    onNavigateToRecordResult: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Acciones rápidas",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.AutoMirrored.Filled.List,
                    label = "Entrenamientos",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = onNavigateToTrainingsList,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Default.Add,
                    label = "Registrar",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onNavigateToRecordResult,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Default.BarChart,
                    label = "Progreso",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = onNavigateToProgress,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = containerColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(22.dp),
                tint = contentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = contentColor
            )
        }
    }
}

// ─── Upcoming trainings ───────────────────────────────────────────────────────

@Composable
private fun UpcomingTrainingsCard(
    loadingState: com.oppositrack.core.presentation.LoadingState<List<Training>>,
    onTrainingClick: (String) -> Unit,
    onSeeAllClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Próximos entrenamientos",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onSeeAllClick) {
                    Text("Ver todos", style = MaterialTheme.typography.labelMedium)
                }
            }

            when {
                loadingState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }
                }
                loadingState.hasError -> {
                    Text(
                        text = loadingState.error ?: "Error al cargar entrenamientos",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
                loadingState.data.isNullOrEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.outlineVariant
                        )
                        Text(
                            text = "Sin entrenamientos programados",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    Spacer(modifier = Modifier.height(4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        loadingState.data.forEach { training ->
                            TrainingListItem(training = training, onClick = { onTrainingClick(training.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainingListItem(training: Training, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Type icon badge
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(trainingTypeColor(training.trainingType).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = trainingTypeIcon(training.trainingType),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = trainingTypeColor(training.trainingType)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = training.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = formatTrainingDate(training.scheduledDate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                // P-02 · sello del entrenador (dashboard del cliente)
                trainerSealText(training, isTrainerView = false)?.let { sealText ->
                    TrainerSeal(
                        text = sealText,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ─── Progress ─────────────────────────────────────────────────────────────────

@Composable
private fun ProgressCard(
    progressData: com.oppositrack.domain.model.ClientProgress,
    onNavigateToProgress: () -> Unit
) {
    ElevatedCard(
        onClick = onNavigateToProgress,
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tu progreso",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                ProgressStat(label = "Pruebas", value = progressData.statistics.totalTests.toString())
                ProgressStat(label = "Aprobadas", value = progressData.statistics.passedTests.toString())
                ProgressStat(
                    label = "Tendencia",
                    value = when (progressData.statistics.trend) {
                        com.oppositrack.domain.model.ProgressTrend.IMPROVING -> "↑ Sube"
                        com.oppositrack.domain.model.ProgressTrend.STABLE -> "→ Estable"
                        com.oppositrack.domain.model.ProgressTrend.DECLINING -> "↓ Baja"
                        com.oppositrack.domain.model.ProgressTrend.INSUFFICIENT_DATA -> "Sin datos"
                    }
                )
            }
        }
    }
}

@Composable
private fun ProgressStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ─── Helpers ──────────────────────────────────────────────────────────────────

@Composable
private fun trainingTypeColor(type: TrainingType): Color = when (type) {
    TrainingType.FREE -> MaterialTheme.colorScheme.primary
    TrainingType.TEST_SIMULATION -> MaterialTheme.colorScheme.secondary
    TrainingType.TRAINER_ASSIGNED -> MaterialTheme.colorScheme.tertiary
    TrainingType.NOTE -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun trainingTypeIcon(type: TrainingType) = when (type) {
    TrainingType.FREE -> Icons.Default.FitnessCenter
    TrainingType.TEST_SIMULATION -> Icons.AutoMirrored.Filled.Assignment
    TrainingType.TRAINER_ASSIGNED -> Icons.Default.Person
    TrainingType.NOTE -> Icons.Default.EditNote
}

private fun formatTrainingDate(instant: kotlin.time.Instant): String {
    val ldt = instant.toLocalDateTime(TimeZone.currentSystemDefault())
    val day = ldt.day.toString().padStart(2, '0')
    val month = ldt.month.number.toString().padStart(2, '0')
    val hour = ldt.hour.toString().padStart(2, '0')
    val min = ldt.minute.toString().padStart(2, '0')
    return "$day/$month  $hour:$min"
}
