package com.oppositrack.core.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage

/**
 * Supabase client configuration
 * Provides a singleton instance of SupabaseClient configured with Auth, Postgrest, and Storage.
 * Credentials are injected at build time from local.properties (not committed to version control).
 */
object SupabaseClientProvider {

    val client: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = SupabaseConfig.url,
            supabaseKey = SupabaseConfig.key
        ) {
            install(Auth) {
                // Deshabilitar la confirmación automática de email en el cliente
                // para permitir el registro sin verificación inmediata
                autoLoadFromStorage = true
                autoSaveToStorage = true
            }
            install(Postgrest)
            install(Storage)
        }
    }
}
