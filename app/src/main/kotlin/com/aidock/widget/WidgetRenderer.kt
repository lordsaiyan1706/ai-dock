package com.aidock.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DimenRes
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.annotation.LayoutRes
import com.aidock.R
import com.aidock.data.CornerStyle
import com.aidock.data.DockSettings
import com.aidock.data.ThemeMode
import com.aidock.data.WidgetBackground
import com.aidock.data.WidgetStyle
import com.aidock.design.DockPalette
import com.aidock.launch.LaunchActivity
import com.aidock.provider.Provider
import com.aidock.ui.MainActivity
import kotlin.math.roundToInt

/**
 * Builds the widget's RemoteViews from [DockSettings]. Pure function of its inputs: no I/O.
 *
 * Plain RemoteViews (rather than Glance) are used deliberately: they are what every launcher,
 * including Samsung One UI, renders natively, with the fewest moving parts between the settings
 * and the pixels.
 */
object WidgetRenderer {

    /** Size-mapped views for Android 12+: the launcher picks the layout as the widget is resized. */
    fun buildResponsive(context: Context, settings: DockSettings): RemoteViews =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RemoteViews(WidgetLayout.entries.associate { it.size to build(context, settings, it) })
        } else {
            build(context, settings, WidgetLayout.STANDARD)
        }

    fun build(context: Context, settings: DockSettings, layout: WidgetLayout): RemoteViews {
        val colors = Colors(context, settings.theme)
        val root = RemoteViews(context.packageName, R.layout.widget_root)

        // Launchers may *re-apply* these views onto the ones already on screen (same root layout,
        // e.g. when resizing between size-mapped layouts or after a settings change) instead of
        // inflating afresh. So every root-level property is set explicitly and the tile container
        // is cleared before tiles are added, otherwise tiles from the previous layout would remain.
        root.removeAllViews(R.id.widget_container)
        root.setViewVisibility(R.id.widget_empty, View.GONE)

        // Widget background.
        if (settings.background == WidgetBackground.NONE) {
            root.setViewVisibility(R.id.widget_bg, View.GONE)
        } else {
            root.setViewVisibility(R.id.widget_bg, View.VISIBLE)
            root.setImageViewResource(R.id.widget_bg, shapeFor(settings.corners.outerDp))
            root.setInt(R.id.widget_bg, "setImageAlpha", settings.background.backgroundAlpha)
            colors.apply(root, R.id.widget_bg, "setColorFilter") { it.background }
        }

        val providers = settings.enabledProviders
        if (providers.isEmpty()) {
            root.setViewVisibility(R.id.widget_empty, View.VISIBLE)
            colors.apply(root, R.id.widget_empty, "setTextColor") { it.secondaryText }
            root.setOnClickPendingIntent(R.id.widget_empty, openAppIntent(context))
            return root
        }

        var index = 0
        for (rowSize in WidgetLayout.rowsFor(layout, providers.size)) {
            val row = RemoteViews(context.packageName, R.layout.widget_row)
            repeat(rowSize) { row.addView(R.id.widget_row, cell(context, settings, layout, providers[index++], colors)) }
            root.addView(R.id.widget_container, row)
        }
        return root
    }

    private fun cell(
        context: Context,
        settings: DockSettings,
        layout: WidgetLayout,
        provider: Provider,
        colors: Colors,
    ): RemoteViews {
        val cell = when (settings.style) {
            WidgetStyle.ARCADE -> arcadeCell(context, settings, layout, provider)
            WidgetStyle.MINIMAL -> minimalCell(context, settings, layout, provider, colors)
        }
        cell.setContentDescription(R.id.cell_touch, context.getString(R.string.widget_open, provider.name))
        cell.setOnClickPendingIntent(R.id.cell_touch, launchIntent(context, provider))
        return cell
    }

    private fun minimalCell(
        context: Context,
        settings: DockSettings,
        layout: WidgetLayout,
        provider: Provider,
        colors: Colors,
    ): RemoteViews {
        val cell = RemoteViews(context.packageName, minimalLayout(layout))

        // Tile surface.
        cell.setImageViewResource(R.id.cell_bg, shapeFor(settings.corners.innerDp))
        cell.setInt(R.id.cell_bg, "setImageAlpha", settings.background.cellAlpha)
        val raised = settings.background != WidgetBackground.SOLID
        colors.apply(cell, R.id.cell_bg, "setColorFilter") { if (raised) it.surfaceRaised else it.surface }
        cell.setInt(R.id.cell_touch, "setBackgroundResource", rippleFor(settings.corners))

        // Icon: the box size is fixed per layout; the icon-size setting is expressed as padding.
        cell.setImageViewResource(R.id.cell_icon, provider.icon)
        if (provider.tintIcon) colors.apply(cell, R.id.cell_icon, "setColorFilter") { it.text }
        padIcon(context, cell, settings, minimalIconBox(layout), R.id.cell_icon)

        // Labels.
        if (layout != WidgetLayout.COMPACT) {
            if (settings.showLabels) {
                cell.setTextViewText(R.id.cell_label, provider.name)
                colors.apply(cell, R.id.cell_label, "setTextColor") { it.text }
                if (layout == WidgetLayout.LARGE) {
                    cell.setTextViewText(R.id.cell_publisher, provider.spec.publisher)
                    colors.apply(cell, R.id.cell_publisher, "setTextColor") { it.secondaryText }
                }
            } else {
                cell.setViewVisibility(if (layout == WidgetLayout.LARGE) R.id.cell_text else R.id.cell_label, View.GONE)
                if (layout == WidgetLayout.LARGE) cell.setInt(R.id.cell_touch, "setGravity", Gravity.CENTER)
            }
        }
        return cell
    }

    /**
     * Arcade button. Its look is fixed per provider (brand-coloured nine-patch, white glyph with a
     * hard pixel shadow), so it reads the same on any wallpaper and in either theme. The press
     * effect (face drops onto its edge, content sinks, sparkle bursts) is declared in XML and
     * driven by the framework's pressed state, so no app code or animation runs at rest.
     */
    private fun arcadeCell(
        context: Context,
        settings: DockSettings,
        layout: WidgetLayout,
        provider: Provider,
    ): RemoteViews {
        val cell = RemoteViews(context.packageName, arcadeLayout(layout))
        cell.setImageViewResource(R.id.cell_bg, provider.spec.arcadeTile)

        cell.setImageViewResource(R.id.cell_icon, provider.icon)
        cell.setInt(R.id.cell_icon, "setColorFilter", Color.WHITE)
        cell.setImageViewResource(R.id.cell_icon_shadow, provider.icon)
        cell.setInt(R.id.cell_icon_shadow, "setColorFilter", Color.BLACK)
        cell.setInt(R.id.cell_icon_shadow, "setImageAlpha", ARCADE_SHADOW_ALPHA)
        padIcon(context, cell, settings, arcadeIconBox(layout), R.id.cell_icon, R.id.cell_icon_shadow)

        if (layout != WidgetLayout.COMPACT) {
            cell.setImageViewResource(R.id.cell_sparkle, provider.spec.arcadeSparkle)
            if (settings.showLabels) {
                cell.setTextViewText(R.id.cell_label, provider.name)
                // The company line only where the tile has room for it.
                if (layout == WidgetLayout.STANDARD) {
                    cell.setViewVisibility(R.id.cell_publisher, View.GONE)
                } else {
                    cell.setTextViewText(R.id.cell_publisher, provider.spec.publisher)
                }
            } else {
                cell.setViewVisibility(R.id.cell_text, View.GONE)
                if (layout == WidgetLayout.LARGE) cell.setInt(R.id.cell_content, "setGravity", Gravity.CENTER)
            }
        }
        return cell
    }

    private fun padIcon(context: Context, cell: RemoteViews, settings: DockSettings, @DimenRes box: Int, vararg ids: Int) {
        val pad = (context.resources.getDimension(box) * settings.iconSize.paddingFraction).roundToInt()
        for (id in ids) cell.setViewPadding(id, pad, pad, pad, pad)
    }

    private fun launchIntent(context: Context, provider: Provider): PendingIntent =
        PendingIntent.getActivity(
            context,
            provider.id.hashCode(),
            LaunchActivity.intent(context, provider.id, provider.launchMode),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun openAppIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    @LayoutRes
    private fun minimalLayout(layout: WidgetLayout) = when (layout) {
        WidgetLayout.COMPACT -> R.layout.widget_cell_compact
        WidgetLayout.STANDARD, WidgetLayout.TALL -> R.layout.widget_cell_standard
        WidgetLayout.LARGE -> R.layout.widget_cell_large
    }

    @LayoutRes
    private fun arcadeLayout(layout: WidgetLayout) = when (layout) {
        WidgetLayout.COMPACT -> R.layout.widget_cell_arcade_compact
        WidgetLayout.STANDARD -> R.layout.widget_cell_arcade_short
        WidgetLayout.TALL -> R.layout.widget_cell_arcade_standard
        WidgetLayout.LARGE -> R.layout.widget_cell_arcade_large
    }

    @DimenRes
    private fun minimalIconBox(layout: WidgetLayout) = when (layout) {
        WidgetLayout.COMPACT -> R.dimen.widget_icon_box_compact
        WidgetLayout.STANDARD, WidgetLayout.TALL -> R.dimen.widget_icon_box_standard
        WidgetLayout.LARGE -> R.dimen.widget_icon_box_large
    }

    @DimenRes
    private fun arcadeIconBox(layout: WidgetLayout) = when (layout) {
        WidgetLayout.COMPACT -> R.dimen.arcade_icon_box_compact
        WidgetLayout.STANDARD -> R.dimen.arcade_icon_box_short
        WidgetLayout.TALL -> R.dimen.arcade_icon_box_standard
        WidgetLayout.LARGE -> R.dimen.arcade_icon_box_large
    }

    private const val ARCADE_SHADOW_ALPHA = 80

    @DrawableRes
    private fun shapeFor(radiusDp: Int) = when (radiusDp) {
        0 -> R.drawable.widget_shape_r0
        4 -> R.drawable.widget_shape_r4
        12 -> R.drawable.widget_shape_r12
        20 -> R.drawable.widget_shape_r20
        else -> R.drawable.widget_shape_r28
    }

    @DrawableRes
    private fun rippleFor(corners: CornerStyle) = when (corners) {
        CornerStyle.SQUARE -> R.drawable.widget_ripple_r0
        CornerStyle.SMALL -> R.drawable.widget_ripple_r4
        CornerStyle.MEDIUM -> R.drawable.widget_ripple_r12
        CornerStyle.LARGE -> R.drawable.widget_ripple_r20
    }

    /**
     * Applies palette colours. For the System theme on Android 12+, both light and dark values are
     * sent and the launcher switches between them itself, so the widget follows the system theme
     * instantly with no app process involved.
     */
    private class Colors(context: Context, private val theme: ThemeMode) {
        private val systemDark = DockPalette.isSystemDark(context)
        private val fixed = DockPalette.resolve(theme, systemDark)

        fun apply(views: RemoteViews, @IdRes id: Int, method: String, pick: (DockPalette) -> Int) {
            if (theme == ThemeMode.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                views.setColorInt(id, method, pick(DockPalette.Light), pick(DockPalette.Dark))
            } else {
                views.setInt(id, method, pick(fixed))
            }
        }
    }
}
