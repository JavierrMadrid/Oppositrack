package com.oppositrack.app.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.oppositrack.app.MainActivity
import com.oppositrack.app.R
import com.oppositrack.core.widget.WidgetCache
import com.oppositrack.presentation.widget.HomeWidgetText
import com.oppositrack.presentation.widget.buildHomeWidgetText

/**
 * Convierte la caché local en las vistas del widget. No usa Compose ni Glance:
 * solo RemoteViews, para no añadir dependencias al módulo Android.
 *
 * El estado vacío también es accionable: pulsar abre la app.
 */
internal object HomeWidgetRenderer {

    fun render(context: Context): RemoteViews {
        val text = buildHomeWidgetText(WidgetCache().load())

        return RemoteViews(context.packageName, R.layout.widget_home).apply {
            setTextViewText(R.id.widget_label, text.appLabel)
            setTextViewText(R.id.widget_streak, text.streakLabel)
            setTextViewText(R.id.widget_training_title, text.trainingTitle)
            setTextViewText(R.id.widget_training_when, text.trainingWhen)
            setTextViewText(R.id.widget_countdown, text.countdownLabel)

            setViewVisibility(
                R.id.widget_training_when,
                if (text.trainingWhen.isBlank()) View.GONE else View.VISIBLE
            )
            val showCountdown = text.countdownLabel.isNotBlank()
            setViewVisibility(R.id.widget_divider, if (showCountdown) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.widget_countdown, if (showCountdown) View.VISIBLE else View.GONE)

            setContentDescription(R.id.widget_root, accessibilitySummary(text))
            setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
        }
    }

    private fun accessibilitySummary(text: HomeWidgetText): String = listOf(
        text.trainingTitle,
        text.trainingWhen,
        text.streakLabel,
        text.countdownLabel
    ).filter { it.isNotBlank() }.joinToString(". ")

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

    private const val REQUEST_OPEN_APP = 0
}
