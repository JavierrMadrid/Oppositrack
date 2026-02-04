package com.oppositrack.core.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage

/**
 * Supabase client configuration
 * Provides a singleton instance of SupabaseClient configured with Auth, Postgrest, and Storage
 */
object SupabaseClientProvider {

    private const val SUPABASE_URL = "https://frdcxiimlaefxcmnpoli.supabase.co"
    private const val SUPABASE_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImZyZGN4aWltbGFlZnhjbW5wb2xpIiwicm9sZSI6ImFub24iLCJpYXQiOjE3Njk4ODEzMDUsImV4cCI6MjA4NTQ1NzMwNX0.k3vDo5kGYo0capaKgHDPcpMnSgiFzA8hzegoofT7Z1s"

    val client: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = SUPABASE_URL,
            supabaseKey = SUPABASE_KEY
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
