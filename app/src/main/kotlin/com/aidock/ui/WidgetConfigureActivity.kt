package com.aidock.ui

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import com.aidock.widget.AiDockWidget
import kotlinx.coroutines.launch

/**
 * Launched by the home screen when the widget is placed (if the launcher doesn't skip optional
 * configuration) or reconfigured (long-press → Settings on One UI / Pixel).
 *
 * RESULT_OK is set immediately, so backing out never cancels the widget placement, and the widget
 * is rendered right away because the system skips the first onUpdate when a configure activity runs.
 */
class WidgetConfigureActivity : MainActivity() {

    override val onDone: (() -> Unit) = { finish() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        lifecycleScope.launch {
            AiDockWidget.update(this@WidgetConfigureActivity, AppWidgetManager.getInstance(this@WidgetConfigureActivity), intArrayOf(widgetId))
        }
    }
}
