package com.aidock.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aidock.provider.ProviderRegistry
import com.aidock.widget.AiDockWidget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dockDataStore: DataStore<Preferences> by preferencesDataStore(name = "ai_dock_settings")

/**
 * Persists [DockSettings] in Preferences DataStore (app-private storage, survives reboots and
 * app updates). Every write refreshes all placed widgets, so the home screen always reflects
 * the current configuration.
 */
class SettingsRepository private constructor(private val context: Context) {

    private val store get() = context.dockDataStore

    val settings: Flow<DockSettings> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map(::decode)
        .distinctUntilChanged()

    suspend fun current(): DockSettings = settings.first()

    suspend fun setStyle(value: WidgetStyle) = write { it[Keys.STYLE] = value.name }
    suspend fun setTheme(value: ThemeMode) = write { it[Keys.THEME] = value.name }
    suspend fun setBackground(value: WidgetBackground) = write { it[Keys.BACKGROUND] = value.name }
    suspend fun setCorners(value: CornerStyle) = write { it[Keys.CORNERS] = value.name }
    suspend fun setIconSize(value: IconSize) = write { it[Keys.ICON_SIZE] = value.name }
    suspend fun setShowLabels(value: Boolean) = write { it[Keys.LABELS] = value }
    suspend fun setShowSpider(value: Boolean) = write { it[Keys.SPIDER] = value }
    suspend fun setKeyClick(value: Boolean) = write { it[Keys.KEY_CLICK] = value }

    suspend fun setEnabled(id: String, value: Boolean) = write { it[Keys.enabled(id)] = value }
    suspend fun setLaunchMode(id: String, value: LaunchMode) = write { it[Keys.launch(id)] = value.name }
    suspend fun setIconStyle(id: String, value: IconStyle) = write { it[Keys.iconStyle(id)] = value.name }

    suspend fun setDisplayName(id: String, value: String) = write {
        val trimmed = value.trim()
        if (trimmed.isEmpty() || trimmed == ProviderRegistry.find(id)?.defaultName) it.remove(Keys.name(id))
        else it[Keys.name(id)] = trimmed.take(MAX_NAME_LENGTH)
    }

    suspend fun move(id: String, delta: Int) = write {
        it[Keys.ORDER] = Ordering.move(readOrder(it), id, delta).joinToString(",")
    }

    suspend fun resetToDefaults() = write { it.clear() }

    private suspend fun write(block: (MutablePreferences) -> Unit) {
        store.edit(block)
        AiDockWidget.updateAll(context)
    }

    private fun decode(p: Preferences): DockSettings {
        val order = readOrder(p)
        val configs = order.mapIndexed { index, id ->
            ProviderConfig(
                id = id,
                displayName = p[Keys.name(id)],
                enabled = p[Keys.enabled(id)] ?: true,
                sortOrder = index,
                launchMode = enumOr(p[Keys.launch(id)], LaunchMode.APP_THEN_WEB),
                iconStyle = enumOr(p[Keys.iconStyle(id)], IconStyle.BRAND),
            )
        }
        return DockSettings(
            providerConfigs = configs,
            style = enumOr(p[Keys.STYLE], WidgetStyle.HARDWARE),
            theme = enumOr(p[Keys.THEME], ThemeMode.SYSTEM),
            background = enumOr(p[Keys.BACKGROUND], WidgetBackground.SOLID),
            corners = enumOr(p[Keys.CORNERS], CornerStyle.MEDIUM),
            iconSize = enumOr(p[Keys.ICON_SIZE], IconSize.MEDIUM),
            showLabels = p[Keys.LABELS] ?: true,
            showSpider = p[Keys.SPIDER] ?: true,
            keyClick = p[Keys.KEY_CLICK] ?: true,
        )
    }

    private fun readOrder(p: Preferences): List<String> = Ordering.normalize(
        saved = p[Keys.ORDER]?.split(',')?.filter { it.isNotBlank() }.orEmpty(),
        known = ProviderRegistry.all.map { it.id },
    )

    private inline fun <reified T : Enum<T>> enumOr(raw: String?, default: T): T =
        raw?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default

    private object Keys {
        val STYLE = stringPreferencesKey("widget_style")
        val THEME = stringPreferencesKey("theme")
        val BACKGROUND = stringPreferencesKey("widget_background")
        val CORNERS = stringPreferencesKey("corner_style")
        val ICON_SIZE = stringPreferencesKey("icon_size")
        val LABELS = booleanPreferencesKey("show_labels")
        val SPIDER = booleanPreferencesKey("show_spider")
        val KEY_CLICK = booleanPreferencesKey("key_click")
        val ORDER = stringPreferencesKey("provider_order")
        fun enabled(id: String) = booleanPreferencesKey("provider.$id.enabled")
        fun name(id: String) = stringPreferencesKey("provider.$id.name")
        fun launch(id: String) = stringPreferencesKey("provider.$id.launch")
        fun iconStyle(id: String) = stringPreferencesKey("provider.$id.icon_style")
    }

    companion object {
        const val MAX_NAME_LENGTH = 24

        @Volatile private var instance: SettingsRepository? = null

        fun get(context: Context): SettingsRepository =
            instance ?: synchronized(this) {
                instance ?: SettingsRepository(context.applicationContext).also { instance = it }
            }
    }
}
