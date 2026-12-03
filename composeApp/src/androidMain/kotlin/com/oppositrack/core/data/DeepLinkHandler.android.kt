package com.oppositrack.core.data

import android.content.Intent
import io.github.jan.supabase.auth.handleDeeplinks

/**
 * Procesa el retorno de Supabase Auth desde el enlace de confirmación o
 * recuperación de contraseña. Vive en el módulo compartido para que
 * `androidApp` no dependa directamente de supabase-kt.
 */
fun handleAuthDeepLinkIntent(intent: Intent?) {
    val data = intent?.data ?: return
    if (data.scheme != AuthDeepLink.SCHEME || data.host != AuthDeepLink.HOST) return

    SupabaseClientProvider.client.handleDeeplinks(
        intent = intent,
        onSessionSuccess = { AuthDeepLinkEvents.notifyResult(true) },
        onError = { AuthDeepLinkEvents.notifyResult(false) }
    )
}
