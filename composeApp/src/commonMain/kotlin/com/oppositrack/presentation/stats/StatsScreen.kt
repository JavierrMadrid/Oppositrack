package com.oppositrack.presentation.stats

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * Statistics screen - different content based on user role
 *
 * CLIENT: Progress graphs, trends, historical results
 * TRAINER: Client selector dropdown + comparative/individual graphs
 *
 * @param isClient True if user is CLIENT, false if TRAINER
 */
@Composable
fun StatsScreen(isClient: Boolean) {
    // TODO: Implement full StatsScreen
    // CLIENT: Gráficos de evolución por prueba, tendencias
    // TRAINER: Dropdown selector + Gráficos comparativos/individuales

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (isClient) {
                "Estadísticas Cliente\n\n(Próximamente: Gráficos + Tendencias)"
            } else {
                "Estadísticas Entrenador\n\n(Próximamente: Dropdown + Gráficos Comparativos)"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
