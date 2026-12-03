package com.oppositrack.presentation.training.select

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectTrainingTypeScreen(
    viewModel: SelectTrainingTypeViewModel = koinInject(),
    onNavigateBack: (() -> Unit)? = null,
    onNavigateToCreateFree: (() -> Unit)? = null,
    onNavigateToCreateTestSimulation: (() -> Unit)? = null,
    onNavigateToCreateFullSimulation: (() -> Unit)? = null,
    onNavigateToSelectOpposition: (() -> Unit)? = null,
    onNavigateToCreateNote: (() -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.onEvent(SelectTrainingTypeEvent.Refresh)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nueva actividad") },
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack?.invoke() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                state.error != null -> ErrorContent(
                    error = state.error!!,
                    onRetry = { viewModel.onEvent(SelectTrainingTypeEvent.Refresh) }
                )
                else -> SelectTypeContent(
                    state = state,
                    onSelectFree = { onNavigateToCreateFree?.invoke() },
                    onSelectNote = { onNavigateToCreateNote?.invoke() },
                    onSelectTestSimulation = {
                        if (state.hasOppositionConfigured) {
                            onNavigateToCreateTestSimulation?.invoke()
                        } else {
                            onNavigateToSelectOpposition?.invoke()
                        }
                    },
                    onSelectFullSimulation = {
                        if (state.hasOppositionConfigured) {
                            onNavigateToCreateFullSimulation?.invoke()
                        } else {
                            onNavigateToSelectOpposition?.invoke()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SelectTypeContent(
    state: SelectTrainingTypeState,
    onSelectFree: () -> Unit,
    onSelectTestSimulation: () -> Unit,
    onSelectFullSimulation: () -> Unit,
    onSelectNote: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Section header
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "¿Qué quieres añadir?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Elige el tipo de actividad",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Free training
        ActivityTypeCard(
            icon = Icons.Default.FitnessCenter,
            accentColor = MaterialTheme.colorScheme.primary,
            title = "Entrenamiento libre",
            description = "Entreno personalizado con título, descripción y ejercicios.",
            onClick = onSelectFree
        )

        // Test simulation
        ActivityTypeCard(
            icon = Icons.AutoMirrored.Filled.Assignment,
            accentColor = MaterialTheme.colorScheme.secondary,
            title = "Simulación de prueba",
            description = if (state.hasOppositionConfigured)
                "Simula una prueba física de tu oposición y registra tus resultados."
            else
                "Simula una prueba física de tu oposición.",
            badge = if (!state.hasOppositionConfigured) "Configuración requerida" else null,
            onClick = onSelectTestSimulation
        )

        // Full simulation (F-03)
        ActivityTypeCard(
            icon = Icons.Default.Checklist,
            accentColor = MaterialTheme.colorScheme.primary,
            title = "Simulacro completo",
            description = "Todas las pruebas de tu oposición en una sola sesión.",
            badge = if (!state.hasOppositionConfigured) "Configuración requerida" else null,
            onClick = onSelectFullSimulation
        )

        // Note
        ActivityTypeCard(
            icon = Icons.Default.EditNote,
            accentColor = MaterialTheme.colorScheme.tertiary,
            title = "Nota",
            description = "Añade un texto o recordatorio a un día del calendario.",
            onClick = onSelectNote
        )
    }
}

@Composable
private fun ActivityTypeCard(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    description: String,
    onClick: () -> Unit,
    badge: String? = null
) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Colored icon badge
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint = accentColor
                )
            }

            // Title + description + badge
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
                if (badge != null) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Trailing chevron
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ErrorContent(error: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Error,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.error
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        FilledTonalButton(onClick = onRetry) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Reintentar")
        }
    }
}
