package com.oppositrack.presentation.group.pulse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.GroupPulse
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * P-18 · pulso diario del grupo para el cliente que pertenece a él.
 *
 * Muestra participación agregada (cuántos entrenan hoy, cuántos han
 * completado), el reto colectivo activo con su progreso y el mensaje fijado
 * del grupo. Nunca muestra marcas ni ranking.
 *
 * Se abre tocando un grupo en "Mi entrenador → Mis Grupos".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupPulseScreen(
    groupId: String,
    onNavigateBack: () -> Unit
) {
    val viewModel = koinViewModel<GroupPulseViewModel> {
        parametersOf(groupId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Un fallo al refrescar con contenido ya visible no debe tapar la
    // pantalla: se avisa con un snackbar y se limpia el error.
    LaunchedEffect(state.error, state.pulse) {
        val message = state.error
        if (message != null && state.pulse != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.onEvent(GroupPulseEvent.ErrorShown)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.pulse?.groupName ?: "Mi grupo",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                actions = {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = Spacing.lg)
                                .size(Sizes.iconMedium),
                            strokeWidth = 2.dp
                        )
                    } else {
                        IconButton(onClick = { viewModel.onEvent(GroupPulseEvent.Refresh) }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Actualizar el pulso del grupo"
                            )
                        }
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
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                state.error != null && state.pulse == null -> {
                    GroupPulseError(
                        message = state.error!!,
                        onRetry = { viewModel.onEvent(GroupPulseEvent.Refresh) }
                    )
                }

                state.pulse != null -> {
                    GroupPulseContent(pulse = state.pulse!!)
                }
            }
        }
    }
}

@Composable
private fun GroupPulseContent(pulse: GroupPulse) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        item {
            ClientGroupPulseCard(pulse = pulse)
        }

        item {
            ClientChallengeCard(progress = pulse.activeChallenge)
        }

        pulse.pinnedMessage?.let { pinned ->
            item {
                GroupPulsePinnedCard(message = pinned)
            }
        }

        item {
            Text(
                text = "El pulso muestra solo la participación del grupo: " +
                    "no se comparan marcas ni resultados individuales.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.xs)
            )
        }
    }
}

@Composable
private fun GroupPulseError(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Error,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconExtraLarge),
            tint = MaterialTheme.colorScheme.error
        )
        Spacer(Modifier.height(Spacing.lg))
        Text(
            text = "No pudimos cargar el pulso",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(Spacing.sm))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(Spacing.xxl))
        Button(onClick = onRetry, shape = ButtonShape) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconMedium)
            )
            Spacer(Modifier.width(Spacing.sm))
            Text("Reintentar")
        }
    }
}
