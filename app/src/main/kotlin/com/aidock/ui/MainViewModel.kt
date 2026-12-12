package com.aidock.ui

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aidock.data.CornerStyle
import com.aidock.data.DockSettings
import com.aidock.data.IconSize
import com.aidock.data.IconStyle
import com.aidock.data.LaunchMode
import com.aidock.data.SettingsRepository
import com.aidock.data.ThemeMode
import com.aidock.data.WidgetBackground
import com.aidock.data.WidgetStyle
import com.aidock.launch.ProviderLauncher
import com.aidock.provider.ProviderRegistry
import com.aidock.widget.AiDockWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(private val app: Application) : AndroidViewModel(app) {

    private val repo = SettingsRepository.get(app)

    /** Null until the first read from disk completes (a few ms), so the UI never flashes defaults. */
    val settings: StateFlow<DockSettings?> = repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _installed = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val installed: StateFlow<Map<String, Boolean>> = _installed.asStateFlow()

    private val _placedWidgets = MutableStateFlow(0)
    val placedWidgets: StateFlow<Int> = _placedWidgets.asStateFlow()

    /** Re-checked on every resume, so installing/uninstalling a provider is reflected at once. */
    fun refreshDeviceState() {
        _installed.value = ProviderRegistry.all.associate { it.id to ProviderLauncher.isInstalled(app, it.packageName) }
        _placedWidgets.value = AppWidgetManager.getInstance(app)
            ?.getAppWidgetIds(ComponentName(app, AiDockWidgetProvider::class.java))?.size ?: 0
    }

    val canPinWidget: Boolean
        get() = AppWidgetManager.getInstance(app)?.isRequestPinAppWidgetSupported == true

    fun pinWidget() {
        AppWidgetManager.getInstance(app)
            ?.requestPinAppWidget(ComponentName(app, AiDockWidgetProvider::class.java), null, null)
    }

    fun setStyle(v: WidgetStyle) = write { setStyle(v) }
    fun setTheme(v: ThemeMode) = write { setTheme(v) }
    fun setBackground(v: WidgetBackground) = write { setBackground(v) }
    fun setCorners(v: CornerStyle) = write { setCorners(v) }
    fun setIconSize(v: IconSize) = write { setIconSize(v) }
    fun setShowLabels(v: Boolean) = write { setShowLabels(v) }
    fun setShowSpider(v: Boolean) = write { setShowSpider(v) }
    fun setKeyClick(v: Boolean) = write { setKeyClick(v) }
    fun setEnabled(id: String, v: Boolean) = write { setEnabled(id, v) }
    fun setDisplayName(id: String, v: String) = write { setDisplayName(id, v) }
    fun setLaunchMode(id: String, v: LaunchMode) = write { setLaunchMode(id, v) }
    fun setIconStyle(id: String, v: IconStyle) = write { setIconStyle(id, v) }
    fun move(id: String, delta: Int) = write { move(id, delta) }
    fun resetToDefaults() = write { resetToDefaults() }

    /** Writes outlive the screen: a change made just before leaving still reaches the widget. */
    private fun write(block: suspend SettingsRepository.() -> Unit) {
        writeScope.launch { repo.block() }
    }

    private companion object {
        val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    }
}
