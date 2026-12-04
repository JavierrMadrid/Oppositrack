package com.oppositrack.app.reminder

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.oppositrack.core.widget.TrainingReminderSettings
import com.oppositrack.core.widget.delayUntilNextReminderMillis
import java.util.concurrent.TimeUnit

/**
 * Programa o cancela el recordatorio diario.
 *
 * Usa un único trabajo periódico con nombre fijo: cambiar la hora o apagar el
 * interruptor cancela la cadena anterior, así que nunca se acumulan avisos.
 */
object TrainingReminderScheduler {

    const val UNIQUE_WORK_NAME = "oppositrack_daily_training_reminder"

    fun sync(context: Context, settings: TrainingReminderSettings) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(UNIQUE_WORK_NAME)

        if (!settings.enabled) return

        val initialDelay = delayUntilNextReminderMillis(settings)
        val request = PeriodicWorkRequestBuilder<TrainingReminderWorker>(
            1,
            TimeUnit.DAYS
        )
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .addTag(TAG)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            request
        )
    }

    const val TAG = "training_reminder"
}
