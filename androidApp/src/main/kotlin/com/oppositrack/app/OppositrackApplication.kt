package com.oppositrack.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.oppositrack.core.platform.AndroidAppContext

class OppositrackApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        // P-20 · contexto para el widget y el worker de recordatorios
        AndroidAppContext.initialize(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = getSystemService(NotificationManager::class.java)

        val general = NotificationChannel(
            CHANNEL_ID,
            "Oppositrack",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avisos de entrenamientos, chat y convocatorias"
        }

        val reminders = NotificationChannel(
            REMINDER_CHANNEL_ID,
            getString(R.string.notification_channel_reminders),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.notification_channel_reminders_description)
        }

        manager.createNotificationChannels(listOf(general, reminders))
    }

    companion object {
        const val CHANNEL_ID = "oppositrack_notifications"

        /** P-20 · canal independiente para poder silenciar solo los recordatorios. */
        const val REMINDER_CHANNEL_ID = "oppositrack_training_reminders"
    }
}
