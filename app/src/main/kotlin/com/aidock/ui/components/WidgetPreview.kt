package com.aidock.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aidock.data.DockSettings
import com.aidock.data.WidgetBackground
import com.aidock.design.DockPalette
import com.aidock.provider.Provider
import com.aidock.widget.WidgetLayout

/**
 * In-app preview of the widget. It follows the exact same rules as the RemoteViews renderer
 * (palette, row split, radii, icon box sizes), so what you see here is what lands on the home screen.
 * The real widget is [com.aidock.widget.AiDockWidgetProvider]; this is only a mirror of it.
 */
@Composable
fun WidgetPreview(settings: DockSettings, layout: WidgetLayout, systemDark: Boolean, modifier: Modifier = Modifier) {
    val palette = DockPalette.resolve(settings.theme, systemDark)
    val (w, h) = when (layout) {
        WidgetLayout.COMPACT -> 300.dp to 84.dp
        WidgetLayout.STANDARD -> 220.dp to 220.dp
        WidgetLayout.LARGE -> 330.dp to 190.dp
    }
    val outer = RoundedCornerShape(settings.corners.outerDp.dp)
    val inner = RoundedCornerShape(settings.corners.innerDp.dp)
    val bg = Color(palette.background).copy(alpha = settings.background.backgroundAlpha / 255f)
    val cellColor = Color(if (settings.background == WidgetBackground.SOLID) palette.surface else palette.surfaceRaised).copy(alpha = settings.background.cellAlpha / 255f)
    val providers = settings.enabledProviders

    Box(
        modifier
            .width(w)
            .height(h)
            .clip(outer)
            .background(if (settings.background == WidgetBackground.NONE) Color.Transparent else bg)
            .padding(5.dp),
    ) {
        if (providers.isEmpty()) {
            Text(
                "No assistants enabled",
                color = Color(palette.secondaryText),
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.Center),
            )
            return@Box
        }
        Column(Modifier.fillMaxSize()) {
            var index = 0
            WidgetLayout.rowsFor(layout, providers.size).forEach { count ->
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    repeat(count) {
                        val p = providers[index++]
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .padding(3.dp)
                                .clip(inner)
                                .background(cellColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            PreviewCell(p, layout, settings, palette)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewCell(p: Provider, layout: WidgetLayout, settings: DockSettings, palette: DockPalette) {
    val box = when (layout) {
        WidgetLayout.COMPACT -> 34.dp
        WidgetLayout.STANDARD -> 42.dp
        WidgetLayout.LARGE -> 44.dp
    }
    val glyph = box * (1 - 2 * settings.iconSize.paddingFraction)
    val text = Color(palette.text)
    val labels = settings.showLabels && layout != WidgetLayout.COMPACT
    when {
        layout == WidgetLayout.LARGE && labels -> Row(
            Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(box), contentAlignment = Alignment.Center) { ProviderIcon(p, glyph, text) }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(p.name, color = text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(p.spec.publisher, color = Color(palette.secondaryText), fontSize = 12.sp, maxLines = 1)
            }
        }
        else -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(box), contentAlignment = Alignment.Center) { ProviderIcon(p, glyph, text) }
            if (labels) {
                Spacer(Modifier.height(6.dp))
                Text(p.name, color = text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
