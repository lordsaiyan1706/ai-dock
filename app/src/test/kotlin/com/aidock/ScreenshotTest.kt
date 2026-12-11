package com.aidock

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.aidock.data.CornerStyle
import com.aidock.data.DockSettings
import com.aidock.data.IconSize
import com.aidock.data.IconStyle
import com.aidock.data.ProviderConfig
import com.aidock.data.ThemeMode
import com.aidock.data.WidgetBackground
import com.aidock.widget.WidgetLayout
import com.aidock.widget.WidgetRenderer
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the real widget RemoteViews to PNGs (build/screenshots) for visual review.
 * Opt-in: run with -Pscreenshots (sets the aidock.screenshots system property).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "xxhdpi")
class ScreenshotTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val out = File(System.getProperty("user.dir"), "build/screenshots").apply { mkdirs() }

    private fun shoot(name: String, settings: DockSettings, layout: WidgetLayout, wDp: Int, hDp: Int, wallpaper: Int) {
        val d = context.resources.displayMetrics.density
        val w = (wDp * d).toInt(); val h = (hDp * d).toInt(); val pad = (16 * d).toInt()
        val host = FrameLayout(context)
        val view = WidgetRenderer.build(context, settings, layout).apply(context, host)
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(wallpaper)
        canvas.translate(pad.toFloat(), pad.toFloat())
        view.draw(canvas)
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun renderAll() {
        assumeTrue(System.getProperty("aidock.screenshots") == "true")
        val wpDark = Color.rgb(58, 72, 88); val wpLight = Color.rgb(170, 186, 200)
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            val s = DockSettings.DEFAULT.copy(theme = theme)
            val t = theme.name.lowercase()
            val wp = if (theme == ThemeMode.DARK) wpDark else wpLight
            shoot("standard_$t", s, WidgetLayout.STANDARD, 190, 230, wp)
            shoot("compact_$t", s, WidgetLayout.COMPACT, 190, 90, wp)
            shoot("compact_4x1_$t", s, WidgetLayout.COMPACT, 380, 90, wp)
            shoot("large_$t", s, WidgetLayout.LARGE, 380, 230, wp)
            shoot("large_short_$t", s, WidgetLayout.LARGE, 336, 160, wp)
        }
        val custom = DockSettings(
            providerConfigs = listOf(
                ProviderConfig("claude", sortOrder = 0, iconStyle = IconStyle.MONOCHROME),
                ProviderConfig("gemini", sortOrder = 1, iconStyle = IconStyle.MONOCHROME),
                ProviderConfig("chatgpt", sortOrder = 2, displayName = "GPT"),
                ProviderConfig("grok", sortOrder = 3, enabled = false),
            ),
            theme = ThemeMode.DARK, background = WidgetBackground.TRANSLUCENT,
            corners = CornerStyle.LARGE, iconSize = IconSize.LARGE,
        )
        shoot("custom_three_mono_dark", custom, WidgetLayout.STANDARD, 190, 230, wpDark)
        shoot("custom_nolabels_square_light", DockSettings.DEFAULT.copy(theme = ThemeMode.LIGHT, showLabels = false, corners = CornerStyle.SQUARE, iconSize = IconSize.SMALL), WidgetLayout.STANDARD, 190, 230, wpLight)
        shoot("custom_nobg_dark", DockSettings.DEFAULT.copy(theme = ThemeMode.DARK, background = WidgetBackground.NONE), WidgetLayout.LARGE, 380, 230, wpDark)
    }
}
