package com.oppositrack.presentation.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import com.oppositrack.domain.model.Training

/**
 * Client Dashboard screen UI
 * Shows upcoming trainings, progress, and quick actions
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
                        text = if (state.userName.isNotEmpty()) {
                            "Hola, ${state.userName}"
                        } else {
                            "Dashboard"
                        }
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
            FloatingActionButton(
                onClick = { onNavigateToRecordResult() }
            ) {
                Icon(Icons.Default.Add, contentDescription = "Registrar resultado")
            }
        }
    ) { paddingValues ->
        if (state.isRefreshing && !state.hasUpcomingTrainings) {
            // Show loading on first load
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { Spacer(modifier = Modifier.height(8.dp)) }

                // Quick Actions Card
                item {
                    QuickActionsCard(
                        onNavigateToTrainingsList = onNavigateToTrainingsList,
                        onNavigateToProgress = onNavigateToProgress,
                        onNavigateToRecordResult = onNavigateToRecordResult
                    )
                }

                // Upcoming Trainings Card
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

                // Progress Card (if available)
                if (state.hasProgress) {
                    item {
                        ProgressCard(
                            progressData = state.progress.data!!,
                            onNavigateToProgress = onNavigateToProgress
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(80.dp)) } // Space for FAB
            }
        }
    }
}

@Composable
private fun QuickActionsCard(
    onNavigateToTrainingsList: () -> Unit,
    onNavigateToProgress: () -> Unit,
    onNavigateToRecordResult: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "Acciones Rápidas",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                QuickActionButton(
                    icon = Icons.AutoMirrored.Filled.List,
                    label = "Entrenamientos",
                    onClick = onNavigateToTrainingsList
                )
                QuickActionButton(
                    icon = Icons.Default.Add,
                    label = "Registrar",
                    onClick = onNavigateToRecordResult
                )
                QuickActionButton(
                    icon = Icons.Default.Star,
                    label = "Progreso",
                    onClick = onNavigateToProgress
                )
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.width(100.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(24.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun UpcomingTrainingsCard(
    loadingState: com.oppositrack.core.presentation.LoadingState<List<Training>>,
    onTrainingClick: (String) -> Unit,
    onSeeAllClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Próximos Entrenamientos",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onSeeAllClick) {
                    Text("Ver todos")
                }
            }

            when {
                loadingState.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No tienes entrenamientos programados",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        loadingState.data.forEach { training ->
                            TrainingListItem(
                                training = training,
                                onClick = { onTrainingClick(training.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainingListItem(
    training: Training,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = training.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                if (training.description != null) {
                    Text(
                        text = training.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Text(
                    text = "${training.exercises.size} ejercicios",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Ver detalle",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProgressCard(
    progressData: com.oppositrack.domain.model.ClientProgress,
    onNavigateToProgress: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onNavigateToProgress
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tu Progreso",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Ver más",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                ProgressStat(
                    label = "Total Tests",
                    value = progressData.statistics.totalTests.toString()
                )
                ProgressStat(
                    label = "Aprobados",
                    value = progressData.statistics.passedTests.toString()
                )
                ProgressStat(
                    label = "Tendencia",
                    value = when (progressData.statistics.trend) {
                        com.oppositrack.domain.model.ProgressTrend.IMPROVING -> "↑ Mejorando"
                        com.oppositrack.domain.model.ProgressTrend.STABLE -> "→ Estable"
                        com.oppositrack.domain.model.ProgressTrend.DECLINING -> "↓ Bajando"
                        com.oppositrack.domain.model.ProgressTrend.INSUFFICIENT_DATA -> "📊 Sin datos"
                    }
                )
            }
        }
    }
}

@Composable
private fun ProgressStat(
    label: String,
    value: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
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
