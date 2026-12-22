package com.ramjilive.app

import com.ramjilive.app.streaming.AdaptiveBitrateController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveBitrateControllerTest {

    @Test
    fun stepsDownOnSustainedCongestionAndClampsToFloor() {
        val abr = AdaptiveBitrateController(
            minBitrateBps = 2_000_000,
            maxBitrateBps = 6_000_000,
            initialBitrateBps = 6_000_000
        )

        assertNull(abr.onBitrateSample(3_000_000L))
        val firstDrop = abr.onBitrateSample(3_000_000L)
        assertNotNull(firstDrop)
        assertEquals(4_800_000, firstDrop)

        repeat(20) { abr.onBitrateSample(500_000L) }
        assertEquals(2_000_000, abr.currentTargetBps)
    }

    @Test
    fun recoversGraduallyWhenNetworkStabilizes() {
        val abr = AdaptiveBitrateController(
            minBitrateBps = 1_500_000,
            maxBitrateBps = 5_000_000,
            initialBitrateBps = 3_000_000
        )

        assertNull(abr.onBitrateSample(3_000_000L))
        assertNull(abr.onBitrateSample(3_000_000L))
        assertNull(abr.onBitrateSample(3_000_000L))
        val steppedUp = abr.onBitrateSample(3_000_000L)
        assertNotNull(steppedUp)
        assertTrue(steppedUp!! > 3_000_000)
        assertTrue(steppedUp <= 5_000_000)
    }
}
