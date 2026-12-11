package com.aidock.design

import android.content.Context
import android.content.res.Configuration
import com.aidock.data.ThemeMode

/**
 * The one colour palette shared by the home-screen widget and the companion app's preview, so
 * both always match. Values are ARGB ints so they can be pushed straight into RemoteViews.
 */
data class DockPalette(
    val background: Int,
    val surface: Int,
    /** Tile colour when the widget background is translucent or hidden, to keep tiles distinct. */
    val surfaceRaised: Int,
    val text: Int,
    val secondaryText: Int,
    val divider: Int,
) {
    companion object {
        val Dark = DockPalette(
            background = 0xFF0B0B0C.toInt(),
            surface = 0xFF1B1B1D.toInt(),
            surfaceRaised = 0xFF26262A.toInt(),
            text = 0xFFF2F1EE.toInt(),
            secondaryText = 0xFF8D8D92.toInt(),
            divider = 0xFF2A2A2D.toInt(),
        )

        val Light = DockPalette(
            background = 0xFFEDECE8.toInt(),
            surface = 0xFFFFFFFF.toInt(),
            surfaceRaised = 0xFFFFFFFF.toInt(),
            text = 0xFF121212.toInt(),
            secondaryText = 0xFF6E6E73.toInt(),
            divider = 0xFFDCDBD6.toInt(),
        )

        fun isSystemDark(context: Context): Boolean =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES

        /** Resolves the palette for an explicit theme, or the current system theme for SYSTEM. */
        fun resolve(theme: ThemeMode, systemDark: Boolean): DockPalette = when (theme) {
            ThemeMode.LIGHT -> Light
            ThemeMode.DARK -> Dark
            ThemeMode.SYSTEM -> if (systemDark) Dark else Light
        }
    }
}
