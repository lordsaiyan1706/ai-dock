package com.aidock.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aidock.data.CornerStyle
import com.aidock.data.DockSettings
import com.aidock.data.IconSize
import com.aidock.data.ThemeMode
import com.aidock.data.WidgetBackground
import com.aidock.data.WidgetStyle
import com.aidock.ui.MainViewModel
import com.aidock.ui.components.ChoiceRow
import com.aidock.ui.components.ProviderIcon
import com.aidock.ui.components.SectionHeader
import com.aidock.ui.components.SettingRow

@Composable
fun SettingsScreen(settings: DockSettings, vm: MainViewModel, onBack: () -> Unit) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Text("Settings", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp))
            }
        }

        item {
            SectionHeader("Appearance")
            Group {
                ChoiceRow(
                    label = "Theme",
                    options = ThemeMode.entries,
                    selected = settings.theme,
                    optionLabel = { it.label() },
                    onSelect = vm::setTheme,
                )
            }
        }

        item {
            SectionHeader("Widget")
            Group {
                ChoiceRow("Style", WidgetStyle.entries, settings.style, { it.label() }, vm::setStyle)
                ChoiceRow("Background", WidgetBackground.entries, settings.background, { it.label() }, vm::setBackground)
                // Hardware modules have fixed, machined corners.
                if (settings.style == WidgetStyle.MINIMAL) {
                    ChoiceRow("Corners", CornerStyle.entries, settings.corners, { it.label() }, vm::setCorners)
                }
                ChoiceRow("Icon size", IconSize.entries, settings.iconSize, { it.label() }, vm::setIconSize)
                SettingRow(title = "Show labels", subtitle = "Names under or beside each icon") {
                    Switch(checked = settings.showLabels, onCheckedChange = vm::setShowLabels)
                }
                SettingRow(
                    title = "Pixel spider",
                    subtitle = "A tiny 8-bit spider that roams the 2×2 and 4×2 widget. It animates only while the widget is on screen.",
                ) {
                    Switch(checked = settings.showSpider, onCheckedChange = vm::setShowSpider)
                }
                SettingRow(
                    title = "Key click",
                    subtitle = "A short vibration when a key opens an assistant. Follows your phone's touch feedback setting.",
                ) {
                    Switch(checked = settings.keyClick, onCheckedChange = vm::setKeyClick)
                }
            }
        }

        item {
            SectionHeader("Order")
            Group(spacing = 0.dp) {
                val providers = settings.providers
                providers.forEachIndexed { i, p ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProviderIcon(p, 22.dp, MaterialTheme.colorScheme.onSurface)
                        Text(
                            p.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (p.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(start = 14.dp),
                        )
                        IconButton(onClick = { vm.move(p.id, -1) }, enabled = i > 0) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move ${p.name} up")
                        }
                        IconButton(onClick = { vm.move(p.id, +1) }, enabled = i < providers.lastIndex) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move ${p.name} down")
                        }
                    }
                }
            }
            Text(
                "First two fill the top row of the widget, left to right.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp),
            )
        }

        item {
            SectionHeader("Reset")
            TextButton(onClick = { confirmReset = true }) {
                Text("Reset to defaults", color = MaterialTheme.colorScheme.error)
            }
        }

        item {
            Text(
                "AI Dock works offline. No account, no tracking, no permissions.\n\n" +
                    "ChatGPT and OpenAI, Claude and Anthropic, Gemini and Google, Grok and xAI are trademarks of " +
                    "their respective owners. AI Dock is an independent launcher and is not affiliated with them.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 24.dp, bottom = 24.dp),
            )
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset to defaults?") },
            text = { Text("Names, order, launch behaviour and widget appearance return to their original settings.") },
            confirmButton = {
                TextButton(onClick = { vm.resetToDefaults(); confirmReset = false }) {
                    Text("Reset", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Group(spacing: androidx.compose.ui.unit.Dp = 20.dp, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (spacing == 0.dp) 4.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) { content() }
    }
}

private fun WidgetStyle.label() = when (this) {
    WidgetStyle.HARDWARE -> "Hardware"
    WidgetStyle.MINIMAL -> "Minimal"
}

private fun ThemeMode.label() = when (this) {
    ThemeMode.SYSTEM -> "System"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
}

private fun WidgetBackground.label() = when (this) {
    WidgetBackground.SOLID -> "Solid"
    WidgetBackground.TRANSLUCENT -> "Translucent"
    WidgetBackground.NONE -> "None"
}

private fun CornerStyle.label() = when (this) {
    CornerStyle.SQUARE -> "Square"
    CornerStyle.SMALL -> "Small"
    CornerStyle.MEDIUM -> "Medium"
    CornerStyle.LARGE -> "Large"
}

private fun IconSize.label() = when (this) {
    IconSize.SMALL -> "Small"
    IconSize.MEDIUM -> "Medium"
    IconSize.LARGE -> "Large"
}
