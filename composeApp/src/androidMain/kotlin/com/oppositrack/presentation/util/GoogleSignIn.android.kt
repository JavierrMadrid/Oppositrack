package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.example.oppositrack.BuildConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.oppositrack.core.data.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.IDToken
import kotlinx.coroutines.launch

@Composable
actual fun rememberGoogleSignInLauncher(
    onSuccess: () -> Unit,
    onError: (String) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    return {
        scope.launch {
            try {
                val credentialManager = CredentialManager.create(context)

                // GetGoogleIdOption: One Tap (fast, for returning users).
                // GetSignInWithGoogleOption: full "Sign in with Google" sheet —
                // used as fallback when One Tap has no available credentials.
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                    .build()

                val signInWithGoogleOption = GetSignInWithGoogleOption
                    .Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                    .build()

                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .addCredentialOption(signInWithGoogleOption)
                    .build()

                val result = credentialManager.getCredential(context, request)
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
                val idToken = googleIdTokenCredential.idToken

                // Exchange the Google ID token with Supabase Auth
                SupabaseClientProvider.client.auth.signInWith(IDToken) {
                    this.idToken = idToken
                    provider = Google
                }

                onSuccess()
            } catch (e: GetCredentialException) {
                onError(e.message ?: "Error al iniciar sesión con Google")
            } catch (e: Exception) {
                onError(e.message ?: "Error inesperado al iniciar sesión con Google")
            }
        }
    }
}
