package com.oppositrack.core.data

import io.github.jan.supabase.SupabaseClientBuilder

actual fun SupabaseClientBuilder.installPlatformAuth() {
    // Google Sign-In se gestiona directamente con Credential Manager
    // en GoogleSignIn.android.kt sin depender del plugin ComposeAuth.
}
