package com.oppositrack.core.data

/**
 * Platform-specific Supabase credentials.
 * Android reads from BuildConfig (values injected from local.properties at build time).
 * iOS reads from a file generated at build time from local.properties.
 */
expect object SupabaseConfig {
    val url: String
    val key: String
}
