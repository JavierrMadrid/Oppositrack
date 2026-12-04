package com.oppositrack.core.widget

import android.content.Intent
import com.oppositrack.core.platform.AndroidAppContext

/**
 * El trabajo nativo vive en `androidApp` (widget, WorkManager, notificación).
 * Aquí solo se envía un broadcast explícito a la propia app; si el proceso
 * aún no tiene contexto (tests, arranque incompleto) no se hace nada.
 */
actual fun refreshHomeWidget() {
    val app = AndroidAppContext.application ?: return
    runCatching {
        app.sendBroadcast(
            Intent(WidgetIntents.ACTION_REFRESH_WIDGET).setPackage(app.packageName)
        )
    }
}

actual fun syncReminderSchedule() {
    val app = AndroidAppContext.application ?: return
    runCatching {
        app.sendBroadcast(
            Intent(WidgetIntents.ACTION_SYNC_REMINDER).setPackage(app.packageName)
        )
    }
}
