package com.aidock.provider

import com.aidock.R

/**
 * The single source of truth for which providers exist and in which default order.
 *
 * To add a provider (Perplexity, DeepSeek, Copilot…): add a [ProviderSpec] here, an icon drawable,
 * and a `<package>` entry in the manifest's `<queries>`. Persistence, ordering, the widget and the
 * companion app pick it up automatically.
 */
object ProviderRegistry {

    val CHATGPT = ProviderSpec(
        id = "chatgpt",
        defaultName = "ChatGPT",
        publisher = "OpenAI",
        packageName = "com.openai.chatgpt",
        fallbackUrl = "https://chatgpt.com/",
        icon = R.drawable.ic_provider_chatgpt,
        key = DeviceKey(R.drawable.dev_cap_light, R.drawable.dev_led_dark, 0xFF1F1F1F.toInt()),
        brandColoring = BrandColoring.FOREGROUND,
    )

    val CLAUDE = ProviderSpec(
        id = "claude",
        defaultName = "Claude",
        publisher = "Anthropic",
        packageName = "com.anthropic.claude",
        fallbackUrl = "https://claude.ai/",
        icon = R.drawable.ic_provider_claude,
        key = DeviceKey(R.drawable.dev_cap_light, R.drawable.dev_led_orange, 0xFFEB5E28.toInt()),
        brandColoring = BrandColoring.OWN_COLORS,
    )

    val GEMINI = ProviderSpec(
        id = "gemini",
        defaultName = "Gemini",
        publisher = "Google",
        packageName = "com.google.android.apps.bard",
        fallbackUrl = "https://gemini.google.com/",
        icon = R.drawable.ic_provider_gemini,
        key = DeviceKey(R.drawable.dev_cap_light, R.drawable.dev_led_blue, 0xFF3D6FE8.toInt()),
        brandColoring = BrandColoring.OWN_COLORS,
    )

    val GROK = ProviderSpec(
        id = "grok",
        defaultName = "Grok",
        publisher = "xAI",
        packageName = "ai.x.grok",
        fallbackUrl = "https://grok.com/",
        icon = R.drawable.ic_provider_grok,
        key = DeviceKey(R.drawable.dev_cap_orange, R.drawable.dev_led_darkorange, 0xFF1F1F1F.toInt()),
        brandColoring = BrandColoring.FOREGROUND,
    )

    // AI-4 keys (see tools/generate_device_art.py): light grey caps with Grok as the orange accent
    // key; LEDs dark / orange / blue / dark; logos printed in charcoal, orange and blue.

    /** Default order: top-left, top-right, bottom-left, bottom-right. */
    val all: List<ProviderSpec> = listOf(CHATGPT, CLAUDE, GEMINI, GROK)

    private val byId = all.associateBy { it.id }

    fun find(id: String): ProviderSpec? = byId[id]
}
