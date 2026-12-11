package com.aidock.ui.components

import android.widget.FrameLayout
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.aidock.data.DockSettings
import com.aidock.widget.WidgetLayout
import com.aidock.widget.WidgetRenderer

/**
 * Live preview: the widget's actual RemoteViews, inflated in-app exactly as a launcher would.
 * What you see (and the press effect when you tap) is precisely what lands on the home screen,
 * and the tiles open their providers just like the real widget.
 */
@Composable
fun WidgetPreview(settings: DockSettings, layout: WidgetLayout, modifier: Modifier = Modifier) {
    val (w, h) = when (layout) {
        WidgetLayout.COMPACT -> 300.dp to 84.dp
        WidgetLayout.STANDARD, WidgetLayout.TALL -> 220.dp to 230.dp
        WidgetLayout.LARGE -> 330.dp to 190.dp
    }
    AndroidView(
        factory = { FrameLayout(it) },
        update = { host ->
            host.removeAllViews()
            host.addView(WidgetRenderer.build(host.context, settings, layout).apply(host.context, host))
        },
        modifier = modifier.size(w, h),
    )
}
