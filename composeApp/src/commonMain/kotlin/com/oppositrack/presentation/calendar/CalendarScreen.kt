package com.oppositrack.presentation.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * Calendar screen - different content based on user role
 *
 * CLIENT: WeekStrip + Trainings for selected day + FAB to create
 * TRAINER: WeekStrip + Trainings grouped by client + FAB to assign
 *
 * @param isClient True if user is CLIENT, false if TRAINER
 */
@Composable
fun CalendarScreen(isClient: Boolean) {
    // TODO: Implement full CalendarScreen
    // - WeekStrip (7 días scrollable)
    // - Month picker modal
    // - Lista de entrenamientos del día
    // - FAB para crear/asignar entrenamiento

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (isClient) {
                "Calendario Cliente\n\n(Próximamente: WeekStrip + Lista + FAB)"
            } else {
                "Calendario Entrenador\n\n(Próximamente: WeekStrip + Lista agrupada + FAB)"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
