package com.aidock

import com.aidock.data.DockSettings
import com.aidock.data.IconStyle
import com.aidock.data.Ordering
import com.aidock.data.ProviderConfig
import com.aidock.provider.ProviderRegistry
import com.aidock.widget.WidgetLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {

    private val ids = ProviderRegistry.all.map { it.id }

    @Test fun defaultOrderMatchesSpecGrid() {
        assertEquals(listOf("chatgpt", "claude", "gemini", "grok"), DockSettings.DEFAULT.providers.map { it.id })
    }

    @Test fun normalizeDropsUnknownAndAppendsNew() {
        assertEquals(listOf("grok", "claude", "chatgpt", "gemini"), Ordering.normalize(listOf("grok", "bogus", "claude", "grok"), ids))
        assertEquals(ids, Ordering.normalize(emptyList(), ids))
    }

    @Test fun moveIsClamped() {
        assertEquals(listOf("claude", "chatgpt", "gemini", "grok"), Ordering.move(ids, "chatgpt", +1))
        assertEquals(ids, Ordering.move(ids, "chatgpt", -1))
        assertEquals(ids, Ordering.move(ids, "grok", +1))
        assertEquals(listOf("grok", "chatgpt", "claude", "gemini"), Ordering.move(ids, "grok", -10))
    }

    @Test fun layoutBreakpoints() {
        assertEquals(WidgetLayout.COMPACT, WidgetLayout.forSize(180f, 90f))   // 2x1
        assertEquals(WidgetLayout.COMPACT, WidgetLayout.forSize(190f, 130f))  // One UI 2x1 (tall rows)
        assertEquals(WidgetLayout.COMPACT, WidgetLayout.forSize(380f, 100f))  // 4x1
        assertEquals(WidgetLayout.STANDARD, WidgetLayout.forSize(190f, 170f)) // short 2x2
        assertEquals(WidgetLayout.TALL, WidgetLayout.forSize(190f, 260f))     // 2x2
        assertEquals(WidgetLayout.LARGE, WidgetLayout.forSize(380f, 260f))    // 4x2
    }

    @Test fun rowSplit() {
        assertEquals(listOf(4), WidgetLayout.rowsFor(WidgetLayout.COMPACT, 4))
        assertEquals(listOf(2, 2), WidgetLayout.rowsFor(WidgetLayout.STANDARD, 4))
        assertEquals(listOf(2, 2), WidgetLayout.rowsFor(WidgetLayout.TALL, 4))
        assertEquals(listOf(2, 1), WidgetLayout.rowsFor(WidgetLayout.STANDARD, 3))
        assertEquals(listOf(2), WidgetLayout.rowsFor(WidgetLayout.LARGE, 2))
        assertEquals(listOf(1), WidgetLayout.rowsFor(WidgetLayout.STANDARD, 1))
        assertEquals(emptyList<Int>(), WidgetLayout.rowsFor(WidgetLayout.STANDARD, 0))
        assertEquals(listOf(3, 3), WidgetLayout.rowsFor(WidgetLayout.STANDARD, 6)) // future providers
    }

    @Test fun providerResolution() {
        val s = DockSettings(
            providerConfigs = listOf(
                ProviderConfig("claude", displayName = "  Work  ", sortOrder = 0, iconStyle = IconStyle.MONOCHROME),
                ProviderConfig("chatgpt", displayName = " ", sortOrder = 1, enabled = false),
            ),
        )
        val claude = s.providers.first()
        assertEquals("Work", claude.name)
        assertTrue(claude.tintIcon)
        assertEquals("ChatGPT", s.providers.first { it.id == "chatgpt" }.name)
        assertFalse(s.enabledProviders.any { it.id == "chatgpt" })
        // Brand-coloured Claude keeps its colour; monochrome-brand OpenAI follows the foreground.
        assertFalse(DockSettings.DEFAULT.providers.first { it.id == "claude" }.tintIcon)
        assertTrue(DockSettings.DEFAULT.providers.first { it.id == "chatgpt" }.tintIcon)
    }
}
