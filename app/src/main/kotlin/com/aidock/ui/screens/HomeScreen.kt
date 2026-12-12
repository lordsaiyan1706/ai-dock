package com.aidock.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aidock.data.DockSettings
import com.aidock.data.IconStyle
import com.aidock.data.LaunchMode
import com.aidock.data.SettingsRepository
import com.aidock.data.WidgetStyle
import com.aidock.provider.BrandColoring
import com.aidock.provider.Provider
import com.aidock.ui.MainViewModel
import com.aidock.ui.components.ChoiceRow
import com.aidock.ui.components.ProviderIcon
import com.aidock.ui.components.SectionHeader
import com.aidock.ui.components.WidgetPreview
import com.aidock.widget.WidgetLayout

@Composable
fun HomeScreen(
    settings: DockSettings,
    installed: Map<String, Boolean>,
    placedWidgets: Int,
    canPinWidget: Boolean,
    vm: MainViewModel,
    onOpenSettings: () -> Unit,
    onDone: (() -> Unit)?,
) {
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    val providers = settings.providers

    LazyColumn(
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("AI Dock", style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f))
                IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, contentDescription = "Settings") }
                if (onDone != null) TextButton(onClick = onDone) { Text("Done") }
            }
            Text(
                "Your assistants, one tap from the home screen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        item { PreviewSection(settings, placedWidgets, canPinWidget && onDone == null, vm::pinWidget) }

        item { SectionHeader("Assistants") }

        items(providers, key = { it.id }) { provider ->
            val index = providers.indexOf(provider)
            ProviderCard(
                provider = provider,
                installed = installed[provider.id],
                expanded = expanded == provider.id,
                onToggleExpanded = { expanded = if (expanded == provider.id) null else provider.id },
                canMoveUp = index > 0,
                canMoveDown = index < providers.lastIndex,
                showIconStyle = settings.style == WidgetStyle.MINIMAL,
                vm = vm,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        item {
            Text(
                "Tap an assistant to rename it, change how it opens, or reorder it. " +
                    "Changes appear on the widget immediately.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun PreviewSection(settings: DockSettings, placedWidgets: Int, showPin: Boolean, onPin: () -> Unit) {
    var layout by rememberSaveable { mutableStateOf(WidgetLayout.LARGE) }
    Column(Modifier.padding(top = 24.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            WidgetPreview(settings, layout)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            listOf(WidgetLayout.COMPACT to "2×1", WidgetLayout.TALL to "2×2", WidgetLayout.LARGE to "4×2").forEach { (l, label) ->
                FilterChip(
                    selected = layout == l,
                    onClick = { layout = l },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                )
            }
        }
        if (showPin) {
            Button(
                onClick = onPin,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (placedWidgets > 0) "Add another widget" else "Add widget to home screen")
            }
        }
        if (placedWidgets > 0) {
            Text(
                if (placedWidgets == 1) "1 widget on your home screen" else "$placedWidgets widgets on your home screen",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ProviderCard(
    provider: Provider,
    installed: Boolean?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    showIconStyle: Boolean,
    vm: MainViewModel,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.animateContentSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = "Edit ${provider.name}", onClick = onToggleExpanded)
                    .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    ProviderIcon(provider, 26.dp, MaterialTheme.colorScheme.onSurface)
                }
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(provider.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        statusText(provider, installed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = provider.enabled,
                    onCheckedChange = { vm.setEnabled(provider.id, it) },
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NameField(provider, vm)
                    ChoiceRow(
                        label = "Opens",
                        options = LaunchMode.entries,
                        selected = provider.launchMode,
                        optionLabel = {
                            when (it) {
                                LaunchMode.APP_THEN_WEB -> "App · Web"
                                LaunchMode.APP_THEN_STORE -> "App · Store"
                                LaunchMode.WEB_ONLY -> "Web"
                            }
                        },
                        onSelect = { vm.setLaunchMode(provider.id, it) },
                    )
                    Text(
                        launchModeHelp(provider.launchMode),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (showIconStyle) ChoiceRow(
                        label = "Icon",
                        options = IconStyle.entries,
                        selected = provider.iconStyle,
                        optionLabel = {
                            when (it) {
                                IconStyle.BRAND -> if (provider.spec.brandColoring == BrandColoring.FOREGROUND) "Brand (mono)" else "Brand colour"
                                IconStyle.MONOCHROME -> "Monochrome"
                            }
                        },
                        onSelect = { vm.setIconStyle(provider.id, it) },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Position", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { vm.move(provider.id, -1) }, enabled = canMoveUp) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move ${provider.name} up")
                        }
                        IconButton(onClick = { vm.move(provider.id, +1) }, enabled = canMoveDown) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move ${provider.name} down")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NameField(provider: Provider, vm: MainViewModel) {
    // Local state keeps typing smooth; every change is persisted (and reaches the widget) at once.
    var text by remember(provider.id) { mutableStateOf(provider.config.displayName ?: "") }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it.take(SettingsRepository.MAX_NAME_LENGTH)
            vm.setDisplayName(provider.id, text)
        },
        label = { Text("Display name") },
        placeholder = { Text(provider.spec.defaultName) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun statusText(provider: Provider, installed: Boolean?): String {
    if (!provider.enabled) return "Hidden from widget"
    return when {
        provider.launchMode == LaunchMode.WEB_ONLY -> "Opens ${host(provider)}"
        installed == true -> "App installed"
        installed == null -> ""
        provider.launchMode == LaunchMode.APP_THEN_STORE -> "Not installed · opens Play Store"
        else -> "Not installed · opens website"
    }
}

private fun host(provider: Provider) = provider.fallbackUrl.removePrefix("https://").trimEnd('/')

private fun launchModeHelp(mode: LaunchMode) = when (mode) {
    LaunchMode.APP_THEN_WEB -> "Opens the app. If it isn't installed, opens the website."
    LaunchMode.APP_THEN_STORE -> "Opens the app. If it isn't installed, opens its Play Store page."
    LaunchMode.WEB_ONLY -> "Always opens the website in your default browser."
}
