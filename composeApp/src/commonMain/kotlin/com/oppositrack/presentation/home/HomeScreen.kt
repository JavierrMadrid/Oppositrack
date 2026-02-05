package com.oppositrack.presentation.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * Home screen - different content based on user role
 *
 * CLIENT: Hero Section + Streak Widget + Quick Actions
 * TRAINER: CRM view with client list
 *
 * @param isClient True if user is CLIENT, false if TRAINER
 */
@Composable
fun HomeScreen(isClient: Boolean) {
    // TODO: Implement full HomeScreen in next steps
    // CLIENT: Hero card "Entrenamiento de Hoy" + Racha (7 días) + Acciones rápidas
    // TRAINER: CRM lista de clientes con filtros y acciones

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (isClient) {
                "Home Cliente\n\n(Próximamente: Hero + Racha + Acciones)"
            } else {
                "Home Entrenador\n\n(Próximamente: CRM + Lista Clientes)"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
