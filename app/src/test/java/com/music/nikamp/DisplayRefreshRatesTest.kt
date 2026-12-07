package com.music.nikamp

import com.music.nikamp.ui.performance.RefreshModeCandidate
import com.music.nikamp.ui.performance.resolvePreferredDisplayModeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisplayRefreshRatesTest {

    @Test
    fun resolvePreferredDisplayModeId_picks120HzAtActiveResolution() {
        val modes = listOf(
            RefreshModeCandidate(modeId = 1, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 60f),
            RefreshModeCandidate(modeId = 2, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 90f),
            RefreshModeCandidate(modeId = 3, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 120f),
            RefreshModeCandidate(modeId = 4, physicalWidth = 1440, physicalHeight = 3200, refreshRate = 120f),
        )
        assertEquals(
            3,
            resolvePreferredDisplayModeId(modes, activeWidth = 1080, activeHeight = 2400, targetHz = 120),
        )
        assertEquals(
            4,
            resolvePreferredDisplayModeId(modes, activeWidth = 1440, activeHeight = 3200, targetHz = 120),
        )
    }

    @Test
    fun resolvePreferredDisplayModeId_ignoresUnsupportedLowRates() {
        val modes = listOf(
            RefreshModeCandidate(modeId = 1, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 24f),
        )
        assertNull(resolvePreferredDisplayModeId(modes, 1080, 2400, targetHz = 120))
    }
}
