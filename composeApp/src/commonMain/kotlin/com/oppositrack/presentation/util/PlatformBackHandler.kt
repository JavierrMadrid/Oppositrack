package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable

/**
 * Intercepta el gesto o botón de volver del sistema mientras [enabled] sea
 * true.
 *
 * En Android delega en el BackHandler de Activity Compose; en iOS es un
 * no-op: el editor ofrece su propio botón de volver y el gesto nativo sigue
 * cerrando la pantalla completa.
 */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)
