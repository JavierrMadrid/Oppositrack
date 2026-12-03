package com.oppositrack.presentation.training.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.ChipShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

/** Rest presets offered in the session card (seconds). */
private val RestPresets = listOf(30, 60, 90, 120)

/**
 * F-08 · Session card shown at the top of the detail screen.
 *
 * Two states:
 * - Not started: a short explanation plus the "Empezar sesión" button.
 * - Active: big elapsed timer, exercise progress and an independent rest timer.
 *
 * @param elapsedSeconds seconds since the session was really started.
 * @param isStarting true while the start use case is running.
 */
@Composable
fun SessionCard(
    isActive: Boolean,
    isStarting: Boolean,
    elapsedSeconds: Long,
    completedExercises: Int,
    totalExercises: Int,
    restDurationSeconds: Int,
    restRemainingSeconds: Int,
    isRestRunning: Boolean,
    restFinished: Boolean,
    error: String?,
    onStartSession: () -> Unit,
    onSelectPreset: (Int) -> Unit,
    onStartRest: () -> Unit,
    onPauseRest: () -> Unit,
    onResumeRest: () -> Unit,
    onResetRest: () -> Unit,
    onRestFinishedHandled: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    // The visual "finished" state stays while the timer sits at zero, even after
    // the one-shot notification has been acknowledged (haptic + event).
    val restDone = restFinished || restRemainingSeconds == 0

    // One-shot notification when the rest timer reaches zero.
    LaunchedEffect(restFinished) {
        if (restFinished) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onRestFinishedHandled()
        }
    }

    ModernCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconMedium),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Modo sesión",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (isActive) {
                ActiveSessionContent(
                    elapsedSeconds = elapsedSeconds,
                    completedExercises = completedExercises,
                    totalExercises = totalExercises,
                    restDurationSeconds = restDurationSeconds,
                    restRemainingSeconds = restRemainingSeconds,
                    isRestRunning = isRestRunning,
                    restDone = restDone,
                    onSelectPreset = onSelectPreset,
                    onStartRest = onStartRest,
                    onPauseRest = onPauseRest,
                    onResumeRest = onResumeRest,
                    onResetRest = onResetRest
                )
            } else {
                Text(
                    text = "Marca tus ejercicios y controla el descanso",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = onStartSession,
                    enabled = !isStarting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.buttonMinHeight),
                    shape = ButtonShape
                ) {
                    if (isStarting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Sizes.iconSmall),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconSmall)
                        )
                    }
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Text(
                        text = if (isStarting) "Empezando…" else "Empezar sesión",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (error != null) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun ActiveSessionContent(
    elapsedSeconds: Long,
    completedExercises: Int,
    totalExercises: Int,
    restDurationSeconds: Int,
    restRemainingSeconds: Int,
    isRestRunning: Boolean,
    restDone: Boolean,
    onSelectPreset: (Int) -> Unit,
    onStartRest: () -> Unit,
    onPauseRest: () -> Unit,
    onResumeRest: () -> Unit,
    onResetRest: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            text = formatSessionElapsed(elapsedSeconds),
            style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Tiempo de sesión",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (totalExercises > 0) {
            Text(
                text = "$completedExercises de $totalExercises ejercicios",
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium
            )
            LinearProgressIndicator(
                progress = { sessionProgress(completedExercises, totalExercises) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(ChipShape),
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        } else {
            Text(
                text = "Este entrenamiento no tiene ejercicios",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.xs))

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            text = "Descanso",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )

        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            RestPresets.forEach { preset ->
                FilterChip(
                    selected = restDurationSeconds == preset,
                    onClick = { onSelectPreset(preset) },
                    label = {
                        Text(
                            text = "${preset}s",
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    shape = ChipShape
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = formatSessionElapsed(restRemainingSeconds.toLong()),
                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = if (restDone) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Text(
                    text = when {
                        restDone -> "Descanso terminado"
                        isRestRunning -> "Descanso en marcha"
                        else -> "Listo para descansar"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (restDone) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                val primaryLabel: String
                val primaryIcon = Icons.Default.PlayArrow
                val primaryAction: () -> Unit
                when {
                    isRestRunning -> {
                        primaryLabel = "Pausar"
                        primaryAction = onPauseRest
                    }
                    restRemainingSeconds in 1 until restDurationSeconds -> {
                        primaryLabel = "Reanudar"
                        primaryAction = onResumeRest
                    }
                    else -> {
                        primaryLabel = if (restDone) "Otra vez" else "Iniciar"
                        primaryAction = onStartRest
                    }
                }

                if (isRestRunning) {
                    OutlinedButton(
                        onClick = primaryAction,
                        shape = ButtonShape,
                        modifier = Modifier.heightIn(min = Sizes.touchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconSmall)
                        )
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(primaryLabel)
                    }
                } else {
                    Button(
                        onClick = primaryAction,
                        shape = ButtonShape,
                        modifier = Modifier.heightIn(min = Sizes.touchTarget)
                    ) {
                        Icon(
                            imageVector = primaryIcon,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconSmall)
                        )
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(primaryLabel)
                    }
                }

                IconButton(
                    onClick = onResetRest,
                    modifier = Modifier
                        .size(Sizes.touchTarget)
                        .clip(CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = "Reiniciar descanso",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
