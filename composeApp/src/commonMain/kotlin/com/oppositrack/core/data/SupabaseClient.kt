package com.oppositrack.core.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.SupabaseClientBuilder
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Instala plugins adicionales específicos de plataforma en el cliente de Supabase.
 * Android: instala ComposeAuth con Google Sign-In nativo (Credential Manager).
 * iOS: no-op (Google Sign-In requiere pod GoogleSignIn — ver docs/SETUP.md).
 */
expect fun SupabaseClientBuilder.installPlatformAuth()

/**
 * Supabase client singleton.
 * Auth, Postgrest, Storage + plugins específicos de plataforma (Google Sign-In en Android).
 * Las credenciales se inyectan en tiempo de compilación desde local.properties (gitignored).
 */
object SupabaseClientProvider {

    val client: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = SupabaseConfig.url,
            supabaseKey = SupabaseConfig.key
        ) {
            install(Auth) {
                autoLoadFromStorage = true
                autoSaveToStorage = true
            }
            install(Postgrest)
            install(Storage)
            installPlatformAuth()
        }
    }

    /**
     * Procesa un deep link PKCE de Supabase (oppositrack://callback?code=...).
     * Usa la API pública estable: auth.exchangeCodeForSession(code).
     * Llamado desde Android (MainActivity) e iOS (iOSApp.swift via KMP).
     */
    fun handleDeepLink(url: String) {
        // Extraer el parámetro "code" del URL: oppositrack://callback?code=XXXX
        val code = url
            .substringAfter("?", "")
            .split("&")
            .map { it.split("=") }
            .firstOrNull { it.size == 2 && it[0] == "code" }
            ?.get(1)
            ?: run {
                println("DeepLink: no se encontró el parámetro 'code' en $url")
                return
            }

        CoroutineScope(Dispatchers.Default).launch {
            try {
                client.auth.exchangeCodeForSession(code)
            } catch (e: Exception) {
                println("DeepLink: error al intercambiar código por sesión: ${e.message}")
            }
        }
    }
}
