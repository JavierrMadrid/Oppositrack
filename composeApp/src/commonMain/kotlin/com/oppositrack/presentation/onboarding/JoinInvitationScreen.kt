package com.oppositrack.presentation.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.InvitationKind
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import org.koin.compose.viewmodel.koinViewModel

private val JoinInvitationMaxWidth = 480.dp

/**
 * Post-registro: aplica el código de invitación opcional y explica si el
 * usuario se une a un entrenador o a un grupo.
 */
@Composable
fun JoinInvitationScreen(
    onFinish: () -> Unit,
    viewModel: JoinInvitationViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.finished) {
        if (state.finished) onFinish()
    }

    val title = when (state.kind) {
        InvitationKind.TRAINER -> "Tu entrenador te espera"
        InvitationKind.GROUP -> "Tu grupo te espera"
        null -> "Invitación"
    }

    Scaffold(contentWindowInsets = WindowInsets(0)) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = JoinInvitationMaxWidth)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.lg)
            ) {
                when {
                    state.isLoading -> {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        CircularProgressIndicator(modifier = Modifier.size(56.dp))
                        Text(
                            text = "Vinculando tu invitación…",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Estamos aplicando el código ${state.code}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    state.isSuccess -> {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(72.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "¡Ya estás dentro!",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = state.message ?: title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = { viewModel.onEvent(JoinInvitationEvent.Continue) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Sizes.buttonMinHeight),
                            shape = ButtonShape
                        ) {
                            Text("Continuar")
                        }
                    }

                    else -> {
                        Icon(
                            imageVector = when (state.kind) {
                                InvitationKind.TRAINER -> Icons.Rounded.Person
                                InvitationKind.GROUP -> Icons.Rounded.Groups
                                null -> Icons.Rounded.ErrorOutline
                            },
                            contentDescription = null,
                            modifier = Modifier.size(72.dp),
                            tint = if (state.error != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        ModernCard {
                            Text(
                                text = state.error
                                    ?: "Hemos recibido el código ${state.code}. Puedes continuar y aplicarlo ahora.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (state.error != null) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (state.error != null && state.code.isNotBlank()) {
                            Button(
                                onClick = { viewModel.onEvent(JoinInvitationEvent.Retry) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Sizes.buttonMinHeight),
                                shape = ButtonShape
                            ) {
                                Text("Reintentar")
                            }
                        }
                        TextButton(
                            onClick = { viewModel.onEvent(JoinInvitationEvent.Skip) }
                        ) {
                            Text("Omitir por ahora")
                        }
                    }
                }
            }

            Spacer(Modifier.height(Spacing.lg))
        }
    }
}
