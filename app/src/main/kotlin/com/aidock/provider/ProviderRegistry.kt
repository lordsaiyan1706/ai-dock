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
        hwButton = R.drawable.hw_button_chatgpt,
        brandColoring = BrandColoring.FOREGROUND,
    )

    val CLAUDE = ProviderSpec(
        id = "claude",
        defaultName = "Claude",
        publisher = "Anthropic",
        packageName = "com.anthropic.claude",
        fallbackUrl = "https://claude.ai/",
        icon = R.drawable.ic_provider_claude,
        hwButton = R.drawable.hw_button_claude,
        brandColoring = BrandColoring.OWN_COLORS,
    )

    val GEMINI = ProviderSpec(
        id = "gemini",
        defaultName = "Gemini",
        publisher = "Google",
        packageName = "com.google.android.apps.bard",
        fallbackUrl = "https://gemini.google.com/",
        icon = R.drawable.ic_provider_gemini,
        hwButton = R.drawable.hw_button_gemini,
        brandColoring = BrandColoring.OWN_COLORS,
    )

    val GROK = ProviderSpec(
        id = "grok",
        defaultName = "Grok",
        publisher = "xAI",
        packageName = "ai.x.grok",
        fallbackUrl = "https://grok.com/",
        icon = R.drawable.ic_provider_grok,
        hwButton = R.drawable.hw_button_grok,
        brandColoring = BrandColoring.FOREGROUND,
    )

    // Hardware LEDs (see tools/generate_hw_tiles.py): ChatGPT lime, Claude orange,
    // Gemini magenta, Grok cyan. The caps themselves are all silver.

    /** Default order: top-left, top-right, bottom-left, bottom-right. */
    val all: List<ProviderSpec> = listOf(CHATGPT, CLAUDE, GEMINI, GROK)

    private val byId = all.associateBy { it.id }

    fun find(id: String): ProviderSpec? = byId[id]
}
