package com.aidock.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import com.aidock.data.SettingsRepository

/** Entry point for pushing fresh RemoteViews to every placed widget. */
object AiDockWidget {

    suspend fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(context, AiDockWidgetProvider::class.java))
        if (ids.isNotEmpty()) update(context, manager, ids)
    }

    suspend fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val settings = SettingsRepository.get(context).current()
        for (id in ids) {
            val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                WidgetRenderer.buildResponsive(context, settings)
            } else {
                WidgetRenderer.build(context, settings, layoutFor(manager.getAppWidgetOptions(id)))
            }
            manager.updateAppWidget(id, views)
        }
    }

    /** Pre-Android 12: portrait size is (min width, max height). */
    private fun layoutFor(options: Bundle?): WidgetLayout {
        if (options == null) return WidgetLayout.STANDARD
        val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        if (w == 0 || h == 0) return WidgetLayout.STANDARD
        return WidgetLayout.forSize(w.toFloat(), h.toFloat())
    }
}
