package com.oppositrack.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.oppositrack.core.widget.WidgetIntents

/**
 * P-20 · widget de inicio.
 *
 * Se actualiza:
 * - al colocarlo o redimensionarlo (ciclo normal de AppWidgetProvider);
 * - al cambiar la caché, mediante el broadcast explícito que envía
 *   `refreshHomeWidget()` desde HomeViewModel.
 */
class HomeWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, HomeWidgetRenderer.render(context))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == WidgetIntents.ACTION_REFRESH_WIDGET) {
            updateAll(context)
        }
    }

    private fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(
            ComponentName(context, HomeWidgetProvider::class.java)
        )
        if (ids.isNotEmpty()) onUpdate(context, manager, ids)
    }
}
