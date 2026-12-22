package com.ramjilive.app

import com.ramjilive.app.streaming.ReconnectBackoff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReconnectBackoffTest {

    @Test
    fun exponentialBackoffStopsAtMaxFiveRetries() {
        val backoff = ReconnectBackoff(
            maxRetries = 5,
            baseDelayMs = 2_000L,
            maxDelayMs = 32_000L,
            jitterFraction = 0.0
        )

        val expected = listOf(2_000L, 4_000L, 8_000L, 16_000L, 32_000L)
        expected.forEach { delay ->
            assertTrue(backoff.canRetry())
            assertEquals(delay, backoff.nextDelayMs())
        }

        assertFalse(backoff.canRetry())
        assertNull(backoff.nextDelayMs())

        backoff.reset()
        assertTrue(backoff.canRetry())
        assertEquals(2_000L, backoff.nextDelayMs())
    }
}
