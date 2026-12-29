package com.notifybridge.app.ui

import com.notifybridge.app.ui.liquid.dockProgressToPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DockPagerTest {

    @Test
    fun offsetStaysWithinPagerLimits_andPositionIsPreserved() {
        for (step in 0..3000) {
            val progress = step / 1000f
            val (page, offset) = dockProgressToPage(progress, lastIndex = 3)
            assertTrue("$progress -> $page, $offset", page in 0..3 && offset in -0.5f..0.5f)
            assertEquals(progress, page + offset, 0.0001f)
        }
    }
}
