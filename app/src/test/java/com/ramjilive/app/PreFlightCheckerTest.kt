package com.ramjilive.app

import com.ramjilive.app.data.AudioInputMode
import com.ramjilive.app.data.CheckStatus
import com.ramjilive.app.data.StreamConfig
import com.ramjilive.app.data.StreamMode
import com.ramjilive.app.data.StreamPreset
import com.ramjilive.app.diagnostics.NetworkTransport
import com.ramjilive.app.diagnostics.PreFlightChecker
import com.ramjilive.app.diagnostics.PreFlightInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreFlightCheckerTest {

    @Test
    fun passesWhenAllRequirementsMet() {
        val input = PreFlightInput(
            config = StreamConfig(
                mode = StreamMode.YOUTUBE_STREAM_KEY,
                youtubeStreamKey = "abcd-efgh-ijkl-mnop",
                preset = StreamPreset.LEGION_FS18_PRO,
                audioMode = AudioInputMode.MIX_GAME_AND_MIC
            ),
            transport = NetworkTransport.WIFI,
            estimatedUpstreamKbps = 25_000,
            hasRecordAudioPermission = true,
            hasNotificationPermission = true,
            hasOverlayPermission = true,
            batteryPercent = 82,
            isCharging = true,
            sdkInt = 36
        )

        val report = PreFlightChecker.evaluate(input)
        assertEquals(CheckStatus.PASS, report.overallStatus)
        assertFalse(report.hasFailures)
    }

    @Test
    fun failsWhenOfflineOrMissingMicPermission() {
        val input = PreFlightInput(
            config = StreamConfig(
                mode = StreamMode.YOUTUBE_STREAM_KEY,
                youtubeStreamKey = "",
                audioMode = AudioInputMode.MIX_GAME_AND_MIC
            ),
            transport = NetworkTransport.NONE,
            estimatedUpstreamKbps = 0,
            hasRecordAudioPermission = false,
            hasNotificationPermission = false,
            hasOverlayPermission = false,
            batteryPercent = 10,
            isCharging = false,
            sdkInt = 36
        )

        val report = PreFlightChecker.evaluate(input)
        assertEquals(CheckStatus.FAIL, report.overallStatus)
        assertTrue(report.hasFailures)
    }
}
