package com.oppositrack.core.data

import io.github.jan.supabase.SupabaseClientBuilder

// iOS: Google Sign-In nativo requiere el pod GoogleSignIn instalado via CocoaPods.
// Ver docs/DEVELOPMENT.md para instrucciones de configuración iOS.
actual fun SupabaseClientBuilder.installPlatformAuth() {
    // no-op — los plugins nativos de Google se configuran via CocoaPods en iosApp
}
