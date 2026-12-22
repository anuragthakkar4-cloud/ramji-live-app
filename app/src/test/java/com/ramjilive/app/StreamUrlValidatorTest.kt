package com.ramjilive.app

import com.ramjilive.app.data.YouTubeServerRoute
import com.ramjilive.app.diagnostics.RedactedLogger
import com.ramjilive.app.streaming.StreamUrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamUrlValidatorTest {

    @Test
    fun youtubePrimaryRtmpsValidatesAndRedactsKey() {
        val result = StreamUrlValidator.validateYouTubeKey(
            streamKey = "abcd-efgh-ijkl-mnop",
            route = YouTubeServerRoute.RTMPS_PRIMARY
        )
        assertTrue(result.isValid)
        assertEquals("rtmps://a.rtmps.youtube.com/live2/abcd-efgh-ijkl-mnop", result.fullUrl)
        assertFalse(result.redactedUrl.contains("abcd-efgh"))
        assertTrue(result.redactedUrl.contains("[REDACTED_KEY]"))
    }

    @Test
    fun youtubeBackupAndPlainRtmpFallbackBuildExpectedUrls() {
        val backup = StreamUrlValidator.validateYouTubeKey("1234-5678-90ab-cdef", YouTubeServerRoute.RTMPS_BACKUP)
        assertTrue(backup.isValid)
        assertTrue(backup.fullUrl.startsWith("rtmps://b.rtmps.youtube.com/live2/"))
        assertTrue(backup.fullUrl.endsWith("?backup=1"))

        val fallback = StreamUrlValidator.validateYouTubeKey("1234-5678-90ab-cdef", YouTubeServerRoute.RTMP_FALLBACK)
        assertTrue(fallback.isValid)
        assertTrue(fallback.fullUrl.startsWith("rtmp://a.rtmp.youtube.com/live2/"))
    }

    @Test
    fun invalidYoutubeKeyIsRejected() {
        assertFalse(StreamUrlValidator.validateYouTubeKey("").isValid)
        assertFalse(StreamUrlValidator.validateYouTubeKey("short").isValid)
        assertFalse(StreamUrlValidator.validateYouTubeKey("bad key with spaces").isValid)
    }

    @Test
    fun customRtmpAndRtmpsValidationWorks() {
        val ok = StreamUrlValidator.validateCustomRtmp("rtmps://live.example.com/app", "my-secret-key")
        assertTrue(ok.isValid)
        assertEquals("rtmps://live.example.com/app/my-secret-key", ok.fullUrl)
        assertFalse(RedactedLogger.redact(ok.fullUrl).contains("my-secret-key"))

        val badScheme = StreamUrlValidator.validateCustomRtmp("https://live.example.com/app", "key")
        assertFalse(badScheme.isValid)
    }
}
