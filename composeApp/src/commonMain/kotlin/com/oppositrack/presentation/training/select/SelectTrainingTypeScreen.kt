package com.oppositrack.presentation.training.select

import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import org.koin.compose.koinInject

/**
 * Screen to select training type
 *
 * Shows two options:
 * - FREE: Self-managed training (always available)
 * - TEST_SIMULATION: Physical test simulation (requires opposition configured)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectTrainingTypeScreen(
    viewModel: SelectTrainingTypeViewModel = koinInject(),
    onNavigateBack: (() -> Unit)? = null,
    onNavigateToCreateFree: (() -> Unit)? = null,
    onNavigateToCreateTestSimulation: (() -> Unit)? = null,
    onNavigateToSelectOpposition: (() -> Unit)? = null,
    onNavigateToCreateNote: (() -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Recargar datos cuando se muestra la pantalla
    LaunchedEffect(Unit) {
        viewModel.onEvent(SelectTrainingTypeEvent.Refresh)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Crear Entrenamiento") },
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
                state.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                state.error != null -> {
                    ErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(SelectTrainingTypeEvent.Refresh) }
                    )
                }
                else -> {
                    SelectTypeContent(
                        state = state,
                        onSelectFree = { onNavigateToCreateFree?.invoke() },
                        onSelectNote = { onNavigateToCreateNote?.invoke() },
                        onSelectTestSimulation = {
                            if (state.hasOppositionConfigured) {
                                onNavigateToCreateTestSimulation?.invoke()
                            } else {
                                // Navigate to configure opposition
                                onNavigateToSelectOpposition?.invoke()
                            }
                        }
                    )
                }
            }
        }
    }
}

/**
 * Content with training type options
 */
@Composable
private fun SelectTypeContent(
    state: SelectTrainingTypeState,
    onSelectFree: () -> Unit,
    onSelectTestSimulation: () -> Unit,
    onSelectNote: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Instructions
        Text(
            text = "Selecciona el tipo de entrenamiento que deseas crear",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        // FREE Training Card
        TrainingTypeCard(
            icon = Icons.Default.FitnessCenter,
            title = "Entrenamiento Libre",
            description = "Crea un entrenamiento personalizado con título y descripción. " +
                    "Ideal para sesiones de cardio, fuerza o entrenamiento general.",
            enabled = true,
            onClick = onSelectFree
        )

        // TEST_SIMULATION Card
        TrainingTypeCard(
            icon = Icons.AutoMirrored.Filled.Assignment,
            title = "Simulación de Prueba",
            description = if (state.hasOppositionConfigured) {
                "Simula una prueba física de tu oposición. " +
                        "Te permitirá registrar resultados y ver tu progreso."
            } else {
                "Simula una prueba física de tu oposición. " +
                        "⚠️ Necesitas configurar tu oposición primero."
            },
            enabled = true,
            showWarning = !state.hasOppositionConfigured,
            onClick = onSelectTestSimulation,
            warningButtonText = if (state.hasOppositionConfigured) {
                "Continuar"
            } else {
                "Configurar Oposición"
            }
        )

        // NOTE Card
        TrainingTypeCard(
            icon = Icons.Default.EditNote,
            title = "Nota",
            description = "Añade una nota de texto a un día del calendario. " +
                    "Puedes elegir el color para identificarla rápidamente.",
            enabled = true,
            onClick = onSelectNote
        )

        Spacer(modifier = Modifier.weight(1f))
    }
}

/**
 * Card for each training type option
 */
@Composable
private fun TrainingTypeCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    showWarning: Boolean = false,
    warningButtonText: String = "Continuar"
) {
    ModernCard(
        onClick = if (enabled) onClick else null,
        elevation = 4.dp
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Icon and title
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Description
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Warning badge if opposition not configured
            if (showWarning) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "Debes configurar tu oposición para continuar",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Action button
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                shape = ButtonShape,
                enabled = enabled
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = warningButtonText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Error content with retry
 */
@Composable
private fun ErrorContent(
    error: String,
    onRetry: () -> Unit
) {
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
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.error
        )

        Text(
            text = "Error",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Button(
            onClick = onRetry,
            shape = ButtonShape
        ) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Reintentar")
        }
    }
}
