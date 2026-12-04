package com.oppositrack.app.reminder

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.oppositrack.app.MainActivity
import com.oppositrack.app.OppositrackApplication
import com.oppositrack.app.R
import com.oppositrack.core.widget.TrainingReminderStore
import com.oppositrack.core.widget.WidgetCache
import com.oppositrack.presentation.widget.buildReminderContent

/**
 * Recordatorio diario local (P-20).
 *
 * Lee la caché del widget (sin red), monta el texto en shared y publica una
 * notificación. Si no hay entrenamiento próximo ni cuenta atrás, no molesta.
 * El permiso POST_NOTIFICATIONS se comprueba en tiempo de ejecución porque el
 * usuario puede haberlo revocado después de activar el aviso.
 */
class TrainingReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = TrainingReminderStore().load()
        if (!settings.enabled) return Result.success()

        val content = buildReminderContent(WidgetCache().load()) ?: return Result.success()
        if (!canPostNotifications(applicationContext)) return Result.success()

        val notification = NotificationCompat.Builder(
            applicationContext,
            OppositrackApplication.REMINDER_CHANNEL_ID
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppIntent(applicationContext))
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext)
                .notify(NOTIFICATION_ID, notification)
        }
        return Result.success()
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private companion object {
        const val NOTIFICATION_ID = 2020
        const val REQUEST_OPEN_APP = 1
    }
}
