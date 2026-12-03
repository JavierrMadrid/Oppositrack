package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.data.SupabaseConfig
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

    val currentOnSuccess by rememberUpdatedState(onSuccess)
    val currentOnError by rememberUpdatedState(onError)

    return {
        scope.launch {
            try {
                val credentialManager = CredentialManager.create(context)

                // Paso 1: obtener el ID token de Google
                // Intenta One Tap (cuentas autorizadas previas) y si no hay,
                // muestra el sheet completo de selección de cuenta
                val idToken: String = try {
                    val result = credentialManager.getCredential(
                        context,
                        GetCredentialRequest.Builder()
                            .addCredentialOption(
                                GetGoogleIdOption.Builder()
                                    .setFilterByAuthorizedAccounts(true)
                                    .setServerClientId(SupabaseConfig.googleWebClientId)
                                    .build()
                            )
                            .build()
                    )
                    GoogleIdTokenCredential.createFrom(result.credential.data).idToken

                } catch (_: NoCredentialException) {
                    val result = credentialManager.getCredential(
                        context,
                        GetCredentialRequest.Builder()
                            .addCredentialOption(
                                GetSignInWithGoogleOption
                                    .Builder(SupabaseConfig.googleWebClientId)
                                    .build()
                            )
                            .build()
                    )
                    GoogleIdTokenCredential.createFrom(result.credential.data).idToken
                }

                // Paso 2: intercambiar el ID token con Supabase Auth
                val auth = SupabaseClientProvider.client.auth
                try {
                    auth.signInWith(IDToken) {
                        this.idToken = idToken
                        provider = Google
                    }
                } catch (e: Exception) {
                    // Si hay sesión previa activa (reauth), cerrarla y reintentar
                    val msg = e.message ?: ""
                    if (msg.contains("reauth", ignoreCase = true) || msg.contains("[16]")) {
                        try { auth.signOut() } catch (_: Exception) { }
                        auth.signInWith(IDToken) {
                            this.idToken = idToken
                            provider = Google
                        }
                    } else {
                        throw e
                    }
                }

                currentOnSuccess()

            } catch (_: GetCredentialCancellationException) {
                // El usuario canceló la selección de cuenta — no es un error
            } catch (e: Exception) {
                currentOnError(e.message ?: "Error al iniciar sesión con Google")
            }
        }
    }
}
