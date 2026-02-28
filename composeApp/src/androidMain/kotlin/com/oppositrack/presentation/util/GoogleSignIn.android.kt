package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable
import io.github.jan.supabase.compose.auth.composable.NativeSignInResult
import io.github.jan.supabase.compose.auth.composable.rememberSignInWithGoogle

@Composable
actual fun rememberGoogleSignInLauncher(
    onSuccess: () -> Unit,
    onError: (String) -> Unit
): () -> Unit {
    val action = rememberSignInWithGoogle(
        onResult = { result ->
            when (result) {
                is NativeSignInResult.Success -> onSuccess()
                is NativeSignInResult.ClosedByUser -> { /* el usuario canceló — no hacer nada */ }
                is NativeSignInResult.Error -> onError(result.message)
                is NativeSignInResult.NetworkError -> onError(result.message)
            }
        }
    )
    return { action.startFlow() }
}
