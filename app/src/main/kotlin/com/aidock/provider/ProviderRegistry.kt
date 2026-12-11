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
        arcadeTile = R.drawable.arcade_tile_chatgpt,
        arcadeSparkle = R.drawable.arcade_sparkle_white,
        brandColoring = BrandColoring.FOREGROUND,
    )

    val CLAUDE = ProviderSpec(
        id = "claude",
        defaultName = "Claude",
        publisher = "Anthropic",
        packageName = "com.anthropic.claude",
        fallbackUrl = "https://claude.ai/",
        icon = R.drawable.ic_provider_claude,
        arcadeTile = R.drawable.arcade_tile_claude,
        arcadeSparkle = R.drawable.arcade_sparkle_white,
        brandColoring = BrandColoring.OWN_COLORS,
    )

    val GEMINI = ProviderSpec(
        id = "gemini",
        defaultName = "Gemini",
        publisher = "Google",
        packageName = "com.google.android.apps.bard",
        fallbackUrl = "https://gemini.google.com/",
        icon = R.drawable.ic_provider_gemini,
        arcadeTile = R.drawable.arcade_tile_gemini,
        arcadeSparkle = R.drawable.arcade_sparkle_gold,
        brandColoring = BrandColoring.OWN_COLORS,
    )

    val GROK = ProviderSpec(
        id = "grok",
        defaultName = "Grok",
        publisher = "xAI",
        packageName = "ai.x.grok",
        fallbackUrl = "https://grok.com/",
        icon = R.drawable.ic_provider_grok,
        arcadeTile = R.drawable.arcade_tile_grok,
        arcadeSparkle = R.drawable.arcade_sparkle_white,
        brandColoring = BrandColoring.FOREGROUND,
    )

    // Arcade colours (see tools/generate_arcade_tiles.py): ChatGPT mint/emerald, Claude coral/burnt
    // orange, Gemini blue-purple-pink with gold sparkle, Grok icy cyan/navy.

    /** Default order: top-left, top-right, bottom-left, bottom-right. */
    val all: List<ProviderSpec> = listOf(CHATGPT, CLAUDE, GEMINI, GROK)

    private val byId = all.associateBy { it.id }

    fun find(id: String): ProviderSpec? = byId[id]
}
