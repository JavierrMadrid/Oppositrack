package com.oppositrack.core.data

import io.github.jan.supabase.auth.handleDeeplinks
import platform.Foundation.NSURL

/**
 * Procesa el deep link de autenticación que llega desde SwiftUI (`onOpenURL`).
 * Supabase importa la sesión y la UI reacciona mediante [AuthDeepLinkEvents].
 */
fun handleAuthDeepLink(url: String) {
    val nsUrl = NSURL(string = url)
    SupabaseClientProvider.client.handleDeeplinks(
        url = nsUrl,
        onSessionSuccess = { AuthDeepLinkEvents.notifyResult(true) },
        onError = { AuthDeepLinkEvents.notifyResult(false) }
    )
}
