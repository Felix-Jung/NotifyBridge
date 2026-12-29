package com.notifybridge.app.ui.liquid

import kotlin.math.roundToInt

/**
 * Maps a continuous dock position (e.g. 1.7) to the nearest page plus a signed offset (page 2, -0.3).
 * PagerState.scrollToPage throws when the offset is outside -0.5..0.5.
 */
internal fun dockProgressToPage(progress: Float, lastIndex: Int): Pair<Int, Float> {
    val clamped = progress.coerceIn(0f, lastIndex.toFloat())
    val page = clamped.roundToInt().coerceIn(0, lastIndex)
    return page to (clamped - page).coerceIn(-0.5f, 0.5f)
}
