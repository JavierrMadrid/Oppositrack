package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable

/**
 * Devuelve una lambda que cuando se invoca lanza el flujo de Google Sign-In.
 *
 * Android: flujo nativo mediante Credential Manager (sin abrir el navegador).
 * iOS: stub que notifica que Google Sign-In requiere configuración adicional.
 *
 * En ambos casos, si la autenticación es exitosa, el token de sesión ya queda
 * establecido en el cliente de Supabase — el llamador solo necesita consultar
 * la sesión actual ([AuthRepository.signInWithGoogle]).
 */
@Composable
expect fun rememberGoogleSignInLauncher(
    onSuccess: () -> Unit,
    onError: (String) -> Unit
): () -> Unit
