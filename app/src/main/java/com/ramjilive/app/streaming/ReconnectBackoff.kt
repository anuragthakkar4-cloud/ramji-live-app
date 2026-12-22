package com.ramjilive.app.streaming

import kotlin.math.min

class ReconnectBackoff(
    val maxRetries: Int = 5,
    private val baseDelayMs: Long = 2_000L,
    private val maxDelayMs: Long = 32_000L,
    private val jitterFraction: Double = 0.15,
    private val randomUnit: () -> Double = { Math.random() }
) {
    var attempts: Int = 0
        private set

    fun canRetry(): Boolean = attempts < maxRetries

    fun nextDelayMs(): Long? {
        if (!canRetry()) return null
        val shift = attempts.coerceAtMost(10)
        val rawDelay = min(maxDelayMs, baseDelayMs * (1L shl shift))
        attempts++
        val jitterRange = (rawDelay * jitterFraction).toLong()
        val jitterOffset = if (jitterRange > 0L) {
            ((randomUnit().coerceIn(0.0, 1.0) * 2.0 - 1.0) * jitterRange).toLong()
        } else {
            0L
        }
        return (rawDelay + jitterOffset).coerceAtLeast(500L)
    }

    fun reset() {
        attempts = 0
    }
}
