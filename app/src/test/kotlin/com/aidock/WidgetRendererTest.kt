package com.aidock

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.aidock.data.DockSettings
import com.aidock.data.ProviderConfig
import com.aidock.data.ThemeMode
import com.aidock.data.WidgetBackground
import com.aidock.design.DockPalette
import com.aidock.widget.WidgetLayout
import com.aidock.widget.WidgetRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Inflates the real RemoteViews the way a launcher does, then inspects the resulting views. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetRendererTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun inflate(settings: DockSettings, layout: WidgetLayout): View =
        WidgetRenderer.build(context, settings, layout).apply(context, FrameLayout(context))

    private fun View.all(): List<View> =
        listOf(this) + ((this as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { g.getChildAt(it).all() } } ?: emptyList())

    private fun View.cells() = all().filter { it.id == R.id.cell_touch }

    private fun View.labels() = all().filter { it.id == R.id.cell_label && it.visibility == View.VISIBLE }
        .map { (it as TextView).text.toString() }

    @Test fun standardIsTwoByTwoInSpecOrder() {
        val root = inflate(DockSettings.DEFAULT, WidgetLayout.STANDARD)
        val rows = root.all().filter { it.id == R.id.widget_row }
        assertEquals(2, rows.size)
        assertEquals(listOf("ChatGPT", "Claude", "Gemini", "Grok"), root.labels())
        assertEquals(4, root.cells().size)
        assertTrue(root.cells().all { it.hasOnClickListeners() })
        assertEquals("Open Claude", root.cells()[1].contentDescription)
    }

    @Test fun compactIsOneRowOfIcons() {
        val root = inflate(DockSettings.DEFAULT, WidgetLayout.COMPACT)
        assertEquals(1, root.all().count { it.id == R.id.widget_row })
        assertEquals(4, root.cells().size)
        assertTrue(root.labels().isEmpty())
    }

    @Test fun largeShowsPublisher() {
        val root = inflate(DockSettings.DEFAULT, WidgetLayout.LARGE)
        val publishers = root.all().filter { it.id == R.id.cell_publisher }.map { (it as TextView).text.toString() }
        assertEquals(listOf("OpenAI", "Anthropic", "Google", "xAI"), publishers)
    }

    @Test fun disabledProvidersAreOmittedAndRenamesApply() {
        val settings = DockSettings(
            providerConfigs = listOf(
                ProviderConfig("grok", sortOrder = 0, displayName = "X"),
                ProviderConfig("chatgpt", sortOrder = 1, enabled = false),
                ProviderConfig("claude", sortOrder = 2),
                ProviderConfig("gemini", sortOrder = 3),
            ),
        )
        val root = inflate(settings, WidgetLayout.STANDARD)
        assertEquals(listOf("X", "Claude", "Gemini"), root.labels())
    }

    @Test fun labelsCanBeHidden() {
        val root = inflate(DockSettings.DEFAULT.copy(showLabels = false), WidgetLayout.STANDARD)
        assertTrue(root.labels().isEmpty())
        assertEquals(4, root.cells().size)
    }

    @Test fun emptyStateWhenNothingEnabled() {
        val settings = DockSettings(ProviderConfigsAllDisabled)
        val root = inflate(settings, WidgetLayout.STANDARD)
        val empty = root.findViewById<TextView>(R.id.widget_empty)
        assertEquals(View.VISIBLE, empty.visibility)
        assertTrue(empty.hasOnClickListeners())
        assertTrue(root.cells().isEmpty())
    }

    @Test fun forcedDarkThemeColoursLabels() {
        val root = inflate(DockSettings.DEFAULT.copy(theme = ThemeMode.DARK), WidgetLayout.STANDARD)
        val label = root.all().first { it.id == R.id.cell_label } as TextView
        assertEquals(DockPalette.Dark.text, label.currentTextColor)
        val lightRoot = inflate(DockSettings.DEFAULT.copy(theme = ThemeMode.LIGHT), WidgetLayout.STANDARD)
        assertEquals(DockPalette.Light.text, (lightRoot.all().first { it.id == R.id.cell_label } as TextView).currentTextColor)
    }

    @Test fun transparentBackgroundHidesWidgetSurface() {
        val root = inflate(DockSettings.DEFAULT.copy(background = WidgetBackground.NONE), WidgetLayout.STANDARD)
        assertEquals(View.GONE, root.findViewById<View>(R.id.widget_bg).visibility)
    }

    /**
     * Launchers re-apply new RemoteViews onto the existing views when the root layout id matches
     * (resizing between size-mapped layouts, or any settings update). Tiles must be replaced, not
     * appended to the previous ones.
     */
    @Test fun reapplyReplacesTilesInsteadOfAppending() {
        val root = inflate(DockSettings.DEFAULT, WidgetLayout.STANDARD)
        WidgetRenderer.build(context, DockSettings.DEFAULT, WidgetLayout.LARGE).reapply(context, root)
        assertEquals(4, root.cells().size)
        assertEquals(2, root.all().count { it.id == R.id.widget_row })
        WidgetRenderer.build(context, DockSettings.DEFAULT, WidgetLayout.COMPACT).reapply(context, root)
        assertEquals(4, root.cells().size)
        assertEquals(1, root.all().count { it.id == R.id.widget_row })
        WidgetRenderer.build(context, DockSettings(ProviderConfigsAllDisabled), WidgetLayout.STANDARD).reapply(context, root)
        assertTrue(root.cells().isEmpty())
        assertEquals(View.VISIBLE, root.findViewById<View>(R.id.widget_empty).visibility)
        WidgetRenderer.build(context, DockSettings.DEFAULT, WidgetLayout.STANDARD).reapply(context, root)
        assertEquals(View.GONE, root.findViewById<View>(R.id.widget_empty).visibility)
        assertEquals(4, root.cells().size)
    }

    @Test fun responsiveViewsBuildForAllSizes() {
        // Size-mapped RemoteViews (Android 12+) must construct without throwing.
        WidgetRenderer.buildResponsive(context, DockSettings.DEFAULT)
    }

    private companion object {
        val ProviderConfigsAllDisabled = listOf("chatgpt", "claude", "gemini", "grok")
            .mapIndexed { i, id -> ProviderConfig(id, sortOrder = i, enabled = false) }
    }
}
