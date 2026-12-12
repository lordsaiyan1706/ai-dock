package com.aidock.widget

import android.util.SizeF

/**
 * The three responsive widget layouts and the breakpoints between them (in dp).
 *
 * On Android 12+ all three are handed to the launcher at once (size-mapped RemoteViews), so the
 * launcher swaps layouts instantly while the user resizes, with no round-trip to the app.
 * On older versions the layout is chosen from the reported widget size.
 */
enum class WidgetLayout(val minWidthDp: Float, val minHeightDp: Float) {
    /** 2×1 / 4×1: one row of icons. */
    COMPACT(0f, 0f),

    /** Short 2×2: grid of tiles, icon over name. */
    STANDARD(100f, 150f),

    /** Roomy 2×2: as STANDARD, with room for the company line in the hardware style. */
    TALL(100f, 200f),

    /** 4×2 and wider: grid of tiles, icon beside name and publisher. */
    LARGE(280f, 150f);

    val size: SizeF get() = SizeF(minWidthDp, minHeightDp)

    companion object {
        /** Largest layout that fits [widthDp] × [heightDp]; mirrors the platform's own choice. */
        fun forSize(widthDp: Float, heightDp: Float): WidgetLayout =
            entries.lastOrNull { widthDp >= it.minWidthDp && heightDp >= it.minHeightDp } ?: COMPACT

        /**
         * How many tiles go in each row for [count] providers. [wideRow]: lay the large layout out
         * as one row of keys (the AI-4 device) instead of a grid.
         */
        fun rowsFor(layout: WidgetLayout, count: Int, wideRow: Boolean = false): List<Int> = when {
            count <= 0 -> emptyList()
            layout == COMPACT || count <= 2 || (wideRow && layout == LARGE) -> listOf(count)
            else -> {
                val top = (count + 1) / 2
                listOf(top, count - top)
            }
        }
    }
}
