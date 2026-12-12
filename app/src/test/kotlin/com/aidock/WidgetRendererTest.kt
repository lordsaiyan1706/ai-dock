package com.aidock

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.graphics.drawable.AnimatedVectorDrawable
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.ImageView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.aidock.data.DockSettings
import com.aidock.data.ProviderConfig
import com.aidock.data.ThemeMode
import com.aidock.data.WidgetBackground
import com.aidock.data.WidgetStyle
import com.aidock.design.DockPalette
import com.aidock.widget.WidgetLayout
import com.aidock.widget.WidgetRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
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

    /** Visible within the inflated tree (View.isShown needs a window, so walk the parents). */
    private fun View.visibleInTree(): Boolean {
        var v: View? = this
        while (v != null) {
            if (v.visibility != View.VISIBLE) return false
            v = v.parent as? View
        }
        return true
    }

    private fun View.labels() = all().filter { it.id == R.id.cell_label && it.visibleInTree() }
        .map { (it as TextView).text.toString() }

    private fun View.publishers() = all().filter { it.id == R.id.cell_publisher && it.visibleInTree() }
        .map { (it as TextView).text.toString() }

    private val minimal = DockSettings.DEFAULT.copy(style = WidgetStyle.MINIMAL)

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

    @Test fun minimalLargeShowsPublisher() {
        assertEquals(listOf("OpenAI", "Anthropic", "Google", "xAI"), inflate(minimal, WidgetLayout.LARGE).publishers())
    }

    @Test fun deviceChromeFitsEachSize() {
        fun shown(root: View, id: Int) = root.findViewById<View>(id).visibleInTree()
        val large = inflate(DockSettings.DEFAULT, WidgetLayout.LARGE)
        // The 4x2 AI-4: header with LCD, one row of four keys, footer with fader.
        listOf(R.id.device_header, R.id.device_lcd, R.id.device_footer, R.id.device_fader, R.id.device_panel)
            .forEach { assertTrue(shown(large, it)) }
        assertEquals(1, large.all().count { it.id == R.id.widget_row })
        assertEquals(listOf("ChatGPT", "Claude", "Gemini", "Grok"), large.labels())
        // 2x2: header and footer without the LCD and fader, keys in a grid.
        val tall = inflate(DockSettings.DEFAULT, WidgetLayout.TALL)
        assertTrue(shown(tall, R.id.device_header) && shown(tall, R.id.device_footer))
        assertFalse(shown(tall, R.id.device_lcd) || shown(tall, R.id.device_fader))
        assertEquals(2, tall.all().count { it.id == R.id.widget_row })
        // Short 2x2 and the compact row: just the keys in their panel.
        for (l in listOf(WidgetLayout.STANDARD, WidgetLayout.COMPACT)) {
            val r = inflate(DockSettings.DEFAULT, l)
            assertFalse(shown(r, R.id.device_header) || shown(r, R.id.device_footer))
            assertTrue(shown(r, R.id.device_panel))
        }
        // Keys carry names only (no company line) in every size.
        assertTrue(WidgetLayout.entries.all { inflate(DockSettings.DEFAULT, it).publishers().isEmpty() })
        // Minimal has none of the device chrome, and the 4x2 stays a 2x2 grid.
        val plain = inflate(minimal, WidgetLayout.LARGE)
        listOf(R.id.device_header, R.id.device_footer, R.id.device_panel).forEach { assertFalse(shown(plain, it)) }
        assertEquals(2, plain.all().count { it.id == R.id.widget_row })
    }

    @Test fun deviceKeysPressLikeHardware() {
        val root = inflate(DockSettings.DEFAULT, WidgetLayout.LARGE)
        val cell = root.cells().first()
        val cap = cell.findViewById<ImageView>(R.id.cell_bg)
        val led = cell.findViewById<ImageView>(R.id.cell_led)
        val capUp = cap.drawable.current
        val ledIdle = led.drawable.current
        cell.isPressed = true
        // The cap swaps to its pressed render and the LED lights.
        assertNotSame(capUp, cap.drawable.current)
        assertNotSame(ledIdle, led.drawable.current)
        // The print travels with the cap via a state-list animator driven by the press.
        val content = cell.findViewById<View>(R.id.cell_content)
        assertTrue(content.isPressed)
        assertNotNull(content.stateListAnimator)
        assertNotNull(cell.findViewById<ImageView>(R.id.cell_icon).colorFilter)
        assertEquals(4, root.all().count { it.id == R.id.cell_bg })
        // The plate sits behind everything.
        val inset = context.resources.getDimensionPixelSize(R.dimen.dev_plate_inset_v)
        assertEquals(inset, root.findViewById<View>(R.id.widget_frame).paddingTop)
        assertEquals(View.VISIBLE, root.findViewById<View>(R.id.widget_bg).visibility)
    }

    @Test fun spiderRoamsOnlyWhereItFitsAndNeverTakesTouches() {
        val spiders = mapOf(
            WidgetLayout.STANDARD to R.id.spider_standard,
            WidgetLayout.TALL to R.id.spider_tall,
            WidgetLayout.LARGE to R.id.spider_large,
        )
        for (layout in WidgetLayout.entries) {
            val root = inflate(DockSettings.DEFAULT, layout)
            for ((l, id) in spiders) {
                val v = root.findViewById<ProgressBar>(id)
                assertEquals("$layout/$l", if (l == layout) View.VISIBLE else View.GONE, v.visibility)
                assertFalse(v.isClickable)
                assertFalse(v.isFocusable)
            }
            // Drawn above the buttons (last child), so it crawls over them.
            if (layout != WidgetLayout.COMPACT) {
                val g = root as ViewGroup
                assertTrue(g.indexOfChild(root.findViewById(spiders.getValue(layout))) > g.indexOfChild(root.findViewById(R.id.widget_container)))
                assertTrue(root.findViewById<ProgressBar>(spiders.getValue(layout)).indeterminateDrawable is AnimatedVectorDrawable)
            }
        }
        val off = inflate(DockSettings.DEFAULT.copy(showSpider = false), WidgetLayout.TALL)
        assertTrue(spiders.values.all { off.findViewById<View>(it).visibility == View.GONE })
        // Re-applying with the spider switched off hides it again.
        val root = inflate(DockSettings.DEFAULT, WidgetLayout.TALL)
        WidgetRenderer.build(context, DockSettings.DEFAULT.copy(showSpider = false), WidgetLayout.TALL).reapply(context, root)
        assertEquals(View.GONE, root.findViewById<View>(R.id.spider_tall).visibility)
    }

    @Test fun minimalStyleStillRenders() {
        val root = inflate(minimal, WidgetLayout.STANDARD)
        assertEquals(listOf("ChatGPT", "Claude", "Gemini", "Grok"), root.labels())
        assertTrue(root.all().none { it.id == R.id.cell_content })
        assertEquals(0, root.findViewById<View>(R.id.widget_frame).paddingTop)
        val minimalInset = context.resources.getDimensionPixelSize(R.dimen.widget_container_padding)
        assertEquals(minimalInset, root.findViewById<View>(R.id.widget_container).paddingTop)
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
        for (s in listOf(DockSettings.DEFAULT, minimal)) for (l in WidgetLayout.entries) {
            val root = inflate(s.copy(showLabels = false), l)
            assertTrue("${s.style} $l", root.labels().isEmpty())
            assertTrue("${s.style} $l", root.publishers().isEmpty())
            assertEquals(4, root.cells().size)
        }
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
        val root = inflate(minimal.copy(theme = ThemeMode.DARK), WidgetLayout.STANDARD)
        val label = root.all().first { it.id == R.id.cell_label } as TextView
        assertEquals(DockPalette.Dark.text, label.currentTextColor)
        val lightRoot = inflate(minimal.copy(theme = ThemeMode.LIGHT), WidgetLayout.STANDARD)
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
        // Same root layout across styles too, so switching style must also replace tiles.
        val switched = inflate(minimal, WidgetLayout.STANDARD)
        WidgetRenderer.build(context, DockSettings.DEFAULT, WidgetLayout.STANDARD).reapply(context, switched)
        assertEquals(4, switched.cells().size)
        assertEquals(4, switched.all().count { it.id == R.id.cell_content })

        val root = inflate(DockSettings.DEFAULT, WidgetLayout.STANDARD)
        WidgetRenderer.build(context, DockSettings.DEFAULT, WidgetLayout.LARGE).reapply(context, root)
        assertEquals(4, root.cells().size)
        assertEquals(1, root.all().count { it.id == R.id.widget_row }) // the AI-4 row of keys
        WidgetRenderer.build(context, DockSettings.DEFAULT, WidgetLayout.TALL).reapply(context, root)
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
