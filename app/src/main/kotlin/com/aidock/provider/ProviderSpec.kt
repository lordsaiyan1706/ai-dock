package com.aidock.provider

import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes

/**
 * Static, build-time description of an AI provider. Everything provider-specific lives here;
 * the widget, launcher and companion UI only ever read from this model.
 */
data class ProviderSpec(
    /** Stable id, used as the persistence key. Never change once shipped. */
    val id: String,
    val defaultName: String,
    /** Company shown as secondary text in the large widget layout. */
    val publisher: String,
    /** Android package of the official app. Must also be listed in AndroidManifest <queries>. */
    val packageName: String,
    val fallbackUrl: String,
    @DrawableRes val icon: Int,
    /** How the brand mark is coloured when the "Brand" icon style is selected. */
    val brandColoring: BrandColoring,
    /** Hardware (AI-4 device) style: how this provider's key looks. */
    val key: DeviceKey,
)

/** One key on the AI-4 device: its cap, the LED above it and the colour its logo is printed in. */
data class DeviceKey(
    @DrawableRes val cap: Int,
    @DrawableRes val led: Int,
    @ColorInt val ink: Int,
)

enum class BrandColoring {
    /** The drawable carries the brand's own colours (Claude, Gemini). */
    OWN_COLORS,

    /** The brand mark is monochrome and follows the foreground colour (OpenAI, Grok). */
    FOREGROUND,
}
