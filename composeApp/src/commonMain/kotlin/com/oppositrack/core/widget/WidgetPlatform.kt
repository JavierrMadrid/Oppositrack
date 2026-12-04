package com.oppositrack.core.widget

/**
 * Contrato entre la UI compartida y la capa Android que mantiene el widget de
 * inicio y el worker del recordatorio.
 *
 * Android: el actual envía un broadcast explícito a la propia app; el
 * `AppWidgetProvider` y el receptor de recordatorios del módulo `androidApp`
 * hacen el trabajo nativo.
 *
 * iOS: implementación vacía. WidgetKit y UNUserNotificationCenter requieren un
 * target de Xcode y una máquina macOS, así que P-20 queda bloqueado en iOS
 * (ver docs/FEATURES.md). No se debe llamar a APIs Android desde commonMain.
 */
expect fun refreshHomeWidget()

expect fun syncReminderSchedule()

/** Acciones que usa el actual de Android para hablar con androidApp. */
object WidgetIntents {
    const val ACTION_REFRESH_WIDGET = "com.oppositrack.app.action.REFRESH_WIDGET"
    const val ACTION_SYNC_REMINDER = "com.oppositrack.app.action.SYNC_REMINDER"
}
