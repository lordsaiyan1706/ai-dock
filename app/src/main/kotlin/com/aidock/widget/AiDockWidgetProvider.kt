package com.aidock.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Build
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The home-screen widget. No periodic updates (updatePeriodMillis = 0) and no background work:
 * the widget is re-rendered only when the system asks (placement, reboot, restore, resize) or
 * when the user changes a setting.
 */
class AiDockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        render(context) { AiDockWidget.update(context, manager, ids) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        // Android 12+ swaps size-mapped layouts on its own; older versions need a re-render.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            render(context) { AiDockWidget.update(context, manager, intArrayOf(id)) }
        }
    }

    override fun onRestored(context: Context, oldIds: IntArray, newIds: IntArray) {
        render(context) { AiDockWidget.update(context, AppWidgetManager.getInstance(context), newIds) }
    }

    /** Reads settings off the main thread while keeping the broadcast alive (goAsync). */
    private fun render(context: Context, block: suspend () -> Unit) {
        val pending = goAsync()
        scope.launch {
            try {
                block()
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
