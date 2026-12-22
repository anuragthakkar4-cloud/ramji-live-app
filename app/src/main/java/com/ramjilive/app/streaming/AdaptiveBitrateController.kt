package com.ramjilive.app.streaming

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class AdaptiveBitrateController(
    private val minBitrateBps: Int,
    private val maxBitrateBps: Int,
    initialBitrateBps: Int = maxBitrateBps,
    private val congestionThresholdRatio: Double = 0.78,
    private val recoveryThresholdRatio: Double = 0.94,
    private val consecutiveCongestionSamples: Int = 2,
    private val consecutiveHealthySamples: Int = 4
) {
    var currentTargetBps: Int = initialBitrateBps.coerceIn(minBitrateBps, maxBitrateBps)
        private set

    private var lowSamples = 0
    private var healthySamples = 0

    fun reset(newTargetBps: Int = maxBitrateBps) {
        currentTargetBps = newTargetBps.coerceIn(minBitrateBps, maxBitrateBps)
        lowSamples = 0
        healthySamples = 0
    }

    /**
     * Feeds a measured outbound bitrate sample (bits/sec) from RootEncoder onNewBitrate.
     * Returns a new video bitrate (bits/sec) when an adjustment should be applied on the fly,
     * or null when the current target should be kept unchanged.
     */
    fun onBitrateSample(measuredBps: Long): Int? {
        if (measuredBps <= 0L) return null

        val ratio = measuredBps.toDouble() / currentTargetBps.toDouble()
        if (ratio < congestionThresholdRatio) {
            lowSamples++
            healthySamples = 0
            if (lowSamples >= consecutiveCongestionSamples) {
                lowSamples = 0
                val steppedDown = max(
                    minBitrateBps,
                    (currentTargetBps * 0.80).roundToInt()
                )
                if (steppedDown < currentTargetBps) {
                    currentTargetBps = steppedDown
                    return currentTargetBps
                }
            }
            return null
        }

        if (ratio >= recoveryThresholdRatio) {
            healthySamples++
            lowSamples = 0
            if (healthySamples >= consecutiveHealthySamples && currentTargetBps < maxBitrateBps) {
                healthySamples = 0
                val steppedUp = min(
                    maxBitrateBps,
                    (currentTargetBps * 1.12).roundToInt()
                )
                if (steppedUp > currentTargetBps) {
                    currentTargetBps = steppedUp
                    return currentTargetBps
                }
            }
            return null
        }

        lowSamples = 0
        healthySamples = 0
        return null
    }
}
