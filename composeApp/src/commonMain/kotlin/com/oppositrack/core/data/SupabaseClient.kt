package com.oppositrack.core.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.SupabaseClientBuilder
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage

/**
 * Instala plugins adicionales específicos de plataforma en el cliente de Supabase.
 * Android: no-op; Google Sign-In se gestiona con Credential Manager directamente.
 * iOS: no-op (Google Sign-In requiere el SDK nativo — ver docs/DEVELOPMENT.md).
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
                scheme = AuthDeepLink.SCHEME
                host = AuthDeepLink.HOST
                autoLoadFromStorage = true
                autoSaveToStorage = true
            }
            install(Postgrest)
            install(Storage)
            install(Realtime)
            install(Functions)
            installPlatformAuth()
        }
    }
}
