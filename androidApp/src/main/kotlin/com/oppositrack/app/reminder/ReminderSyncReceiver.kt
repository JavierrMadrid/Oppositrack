package com.oppositrack.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.oppositrack.core.widget.TrainingReminderStore
import com.oppositrack.core.widget.WidgetIntents

/**
 * Recibe el aviso de "ha cambiado el ajuste" desde la UI compartida.
 *
 * Es un receptor explícito de la propia app (`exported=false`): solo puede
 * activarlo el código de Oppositrack.
 */
class ReminderSyncReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != WidgetIntents.ACTION_SYNC_REMINDER) return
        TrainingReminderScheduler.sync(context, TrainingReminderStore().load())
    }
}
