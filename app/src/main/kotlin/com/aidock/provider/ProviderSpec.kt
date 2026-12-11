package com.aidock.provider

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
    /**
     * Hardware style: the provider's push-button module (selector of released/pressed
     * nine-patches). Caps are identical silver; the module's indicator LED carries the colour.
     */
    @DrawableRes val hwButton: Int,
)

enum class BrandColoring {
    /** The drawable carries the brand's own colours (Claude, Gemini). */
    OWN_COLORS,

    /** The brand mark is monochrome and follows the foreground colour (OpenAI, Grok). */
    FOREGROUND,
}
