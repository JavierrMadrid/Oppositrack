package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable

// iOS: Google Sign-In nativo requiere el pod GoogleSignIn en iosApp/Podfile.
// Ver docs/DEVELOPMENT.md — sección "iOS — Google Sign-In" para los pasos.
@Composable
actual fun rememberGoogleSignInLauncher(
    onSuccess: () -> Unit,
    onError: (String) -> Unit
): () -> Unit {
    return {
        onError("Google Sign-In no disponible en iOS sin el pod GoogleSignIn. Ver docs/DEVELOPMENT.md.")
    }
}
