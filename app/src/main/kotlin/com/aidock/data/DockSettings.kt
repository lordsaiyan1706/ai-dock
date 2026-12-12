package com.aidock.data

import com.aidock.provider.Provider
import com.aidock.provider.ProviderRegistry

enum class LaunchMode {
    /** Open the installed app; if missing, open the provider's website. */
    APP_THEN_WEB,

    /** Open the installed app; if missing, open its Play Store listing. */
    APP_THEN_STORE,

    /** Always open the provider's website in the default browser. */
    WEB_ONLY,
}

enum class IconStyle { BRAND, MONOCHROME }

/** Overall look of the widget. */
enum class WidgetStyle {
    /** The "AI-4" device: four keys on a light grey plate with an LCD, LEDs and a fader (default). */
    HARDWARE,

    /** Quiet tiles following the light/dark palette. */
    MINIMAL,
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class WidgetBackground(val backgroundAlpha: Int, val cellAlpha: Int) {
    SOLID(255, 255),
    TRANSLUCENT(184, 235),
    NONE(0, 230),
}

/** Outer radius of the widget and the matching (concentric) inner radius of each tile. */
enum class CornerStyle(val outerDp: Int, val innerDp: Int) {
    SQUARE(0, 0),
    SMALL(12, 4),
    MEDIUM(20, 12),
    LARGE(28, 20),
}

/** Fraction of the icon box left as padding: smaller fraction, bigger glyph. */
enum class IconSize(val paddingFraction: Float) {
    SMALL(0.24f),
    MEDIUM(0.14f),
    LARGE(0.04f),
}

data class ProviderConfig(
    val id: String,
    val displayName: String? = null,
    val enabled: Boolean = true,
    val sortOrder: Int = 0,
    val launchMode: LaunchMode = LaunchMode.APP_THEN_WEB,
    val iconStyle: IconStyle = IconStyle.BRAND,
)

data class DockSettings(
    val providerConfigs: List<ProviderConfig>,
    val style: WidgetStyle = WidgetStyle.HARDWARE,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val background: WidgetBackground = WidgetBackground.SOLID,
    val corners: CornerStyle = CornerStyle.MEDIUM,
    val iconSize: IconSize = IconSize.MEDIUM,
    val showLabels: Boolean = true,
    /** The little pixel spider that roams the widget (2×2 and 4×2 layouts). */
    val showSpider: Boolean = true,
    /** A short vibration when a key opens an assistant. */
    val keyClick: Boolean = true,
) {
    /** All registered providers, merged with their config, in the user's order. */
    val providers: List<Provider> by lazy {
        val configs = providerConfigs.associateBy { it.id }
        ProviderRegistry.all
            .mapIndexed { index, spec -> Provider(spec, configs[spec.id] ?: ProviderConfig(spec.id, sortOrder = index)) }
            .sortedBy { it.sortOrder }
    }

    val enabledProviders: List<Provider> get() = providers.filter { it.enabled }

    companion object {
        val DEFAULT = DockSettings(
            providerConfigs = ProviderRegistry.all.mapIndexed { i, spec -> ProviderConfig(spec.id, sortOrder = i) },
        )
    }
}

/** Pure ordering logic, kept separate so it can be unit tested. */
object Ordering {
    /**
     * Normalises a persisted order: keeps known ids in their saved order, drops unknown ones and
     * appends providers added in later releases at the end.
     */
    fun normalize(saved: List<String>, known: List<String>): List<String> {
        val kept = saved.distinct().filter { it in known }
        return kept + known.filterNot { it in kept }
    }

    /** Moves [id] by [delta] positions, clamped to the list bounds. */
    fun move(order: List<String>, id: String, delta: Int): List<String> {
        val from = order.indexOf(id)
        if (from < 0) return order
        val to = (from + delta).coerceIn(0, order.lastIndex)
        if (to == from) return order
        return order.toMutableList().apply { add(to, removeAt(from)) }
    }
}
