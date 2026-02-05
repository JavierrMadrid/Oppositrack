package com.oppositrack.presentation.profile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * Profile screen - common for both CLIENT and TRAINER
 *
 * Shows:
 * - Personal information
 * - Avatar and edit
 * - Settings
 * - Logout button
 *
 * TRAINER additional:
 * - Group management
 * - Subscription management
 */
@Composable
fun ProfileScreen() {
    // TODO: Implement full ProfileScreen
    // - Avatar + Nombre + Email
    // - Editar perfil
    // - Configuración
    // - Cerrar sesión

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Perfil\n\n(Próximamente: Avatar + Info + Configuración)",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
