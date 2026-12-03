package com.oppositrack.core.data

/**
 * Platform-specific Supabase credentials and Google Sign-In client id.
 * Android and iOS actuals are generated at build time from local.properties
 * (see `generateIosSupabaseConfig` / `generateAndroidSupabaseConfig`).
 */
expect object SupabaseConfig {
    val url: String
    val key: String
    val googleWebClientId: String
}
