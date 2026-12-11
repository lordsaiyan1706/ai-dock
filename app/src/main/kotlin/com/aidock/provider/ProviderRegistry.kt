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
        gelTile = R.drawable.gel_tile_chatgpt,
        brandColoring = BrandColoring.FOREGROUND,
    )

    val CLAUDE = ProviderSpec(
        id = "claude",
        defaultName = "Claude",
        publisher = "Anthropic",
        packageName = "com.anthropic.claude",
        fallbackUrl = "https://claude.ai/",
        icon = R.drawable.ic_provider_claude,
        gelTile = R.drawable.gel_tile_claude,
        brandColoring = BrandColoring.OWN_COLORS,
    )

    val GEMINI = ProviderSpec(
        id = "gemini",
        defaultName = "Gemini",
        publisher = "Google",
        packageName = "com.google.android.apps.bard",
        fallbackUrl = "https://gemini.google.com/",
        icon = R.drawable.ic_provider_gemini,
        gelTile = R.drawable.gel_tile_gemini,
        brandColoring = BrandColoring.OWN_COLORS,
    )

    val GROK = ProviderSpec(
        id = "grok",
        defaultName = "Grok",
        publisher = "xAI",
        packageName = "ai.x.grok",
        fallbackUrl = "https://grok.com/",
        icon = R.drawable.ic_provider_grok,
        gelTile = R.drawable.gel_tile_grok,
        brandColoring = BrandColoring.FOREGROUND,
    )

    // Gel colours (see tools/generate_gel_tiles.py): ChatGPT emerald, Claude coral,
    // Gemini purple to pink, Grok cyan to blue.

    /** Default order: top-left, top-right, bottom-left, bottom-right. */
    val all: List<ProviderSpec> = listOf(CHATGPT, CLAUDE, GEMINI, GROK)

    private val byId = all.associateBy { it.id }

    fun find(id: String): ProviderSpec? = byId[id]
}
