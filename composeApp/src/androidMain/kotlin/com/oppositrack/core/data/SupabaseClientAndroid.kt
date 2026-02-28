package com.oppositrack.core.data

import com.example.oppositrack.BuildConfig
import io.github.jan.supabase.SupabaseClientBuilder
import io.github.jan.supabase.compose.auth.ComposeAuth
import io.github.jan.supabase.compose.auth.googleNativeAuth

actual fun SupabaseClientBuilder.installPlatformAuth() {
    install(ComposeAuth) {
        googleNativeAuth(serverClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID)
    }
}
