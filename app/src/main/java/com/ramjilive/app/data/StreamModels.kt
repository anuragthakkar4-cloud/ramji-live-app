package com.ramjilive.app.data

import android.graphics.drawable.Drawable

enum class AppLanguage(val code: String) {
    EN("en"),
    HI("hi")
}

enum class StreamMode {
    YOUTUBE_STREAM_KEY,
    YOUTUBE_OAUTH,
    CUSTOM_RTMP
}

enum class YouTubeServerRoute {
    RTMPS_PRIMARY,
    RTMPS_BACKUP,
    RTMP_FALLBACK
}

enum class AudioInputMode {
    MIX_GAME_AND_MIC,
    INTERNAL_GAME_ONLY,
    MICROPHONE_ONLY
}

enum class StreamPreset(
    val id: String,
    val labelEn: String,
    val labelHi: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val videoBitrateBps: Int,
    val minBitrateBps: Int,
    val audioBitrateBps: Int,
    val sampleRate: Int,
    val landscapeLocked: Boolean
) {
    LEGION_FS18_PRO(
        id = "legion_fs18_pro",
        labelEn = "Pro Gaming (1080p60)",
        labelHi = "प्रो गेमिंग (1080p60)",
        width = 1920,
        height = 1080,
        fps = 60,
        videoBitrateBps = 6_500_000,
        minBitrateBps = 2_000_000,
        audioBitrateBps = 128_000,
        sampleRate = 44_100,
        landscapeLocked = true
    ),
    FS18_BALANCED(
        id = "fs18_balanced",
        labelEn = "Balanced (720p60)",
        labelHi = "बैलेंस्ड (720p60)",
        width = 1280,
        height = 720,
        fps = 60,
        videoBitrateBps = 4_500_000,
        minBitrateBps = 1_500_000,
        audioBitrateBps = 128_000,
        sampleRate = 44_100,
        landscapeLocked = true
    ),
    CRISP_1080P30(
        id = "crisp_1080p30",
        labelEn = "Full HD Crisp (1080p30)",
        labelHi = "फुल HD क्रिस्प (1080p30)",
        width = 1920,
        height = 1080,
        fps = 30,
        videoBitrateBps = 5_000_000,
        minBitrateBps = 1_800_000,
        audioBitrateBps = 128_000,
        sampleRate = 44_100,
        landscapeLocked = true
    ),
    MOBILE_DATA_SAVER(
        id = "mobile_data_saver",
        labelEn = "Data Saver (720p30)",
        labelHi = "डेटा सेवर (720p30)",
        width = 1280,
        height = 720,
        fps = 30,
        videoBitrateBps = 2_500_000,
        minBitrateBps = 900_000,
        audioBitrateBps = 96_000,
        sampleRate = 44_100,
        landscapeLocked = false
    );

    companion object {
        fun fromId(id: String?): StreamPreset =
            entries.firstOrNull { it.id == id } ?: LEGION_FS18_PRO
    }
}

data class StreamConfig(
    val language: AppLanguage = AppLanguage.EN,
    val onboardingDone: Boolean = false,
    val isSignedIn: Boolean = false,
    val userEmail: String = "",
    val userDisplayName: String = "",
    val isNewUserAccount: Boolean = false,
    val mode: StreamMode = StreamMode.YOUTUBE_STREAM_KEY,
    val youtubeRoute: YouTubeServerRoute = YouTubeServerRoute.RTMPS_PRIMARY,
    val youtubeStreamKey: String = "",
    val customServerUrl: String = "",
    val customStreamKey: String = "",
    val preset: StreamPreset = StreamPreset.LEGION_FS18_PRO,
    val audioMode: AudioInputMode = AudioInputMode.MIX_GAME_AND_MIC,
    val adaptiveBitrateEnabled: Boolean = true,
    val autoReconnectEnabled: Boolean = true,
    val floatingBubbleEnabled: Boolean = true,
    val forceLandscapeGaming: Boolean = true,
    val oauthAccessToken: String = "",
    val oauthChannelTitle: String = "",
    val oauthStreamTitle: String = "Live Stream — Apni Stream",
    val oauthStreamDescription: String = "Streaming live with Apni Stream (2026 Version).",
    val thumbnailUri: String = ""
)

enum class StreamPhase {
    IDLE,
    PREPARING,
    CONNECTING,
    LIVE,
    PRIVACY_PAUSED,
    RECONNECTING,
    STOPPING,
    ERROR
}

data class StreamTelemetry(
    val phase: StreamPhase = StreamPhase.IDLE,
    val elapsedSeconds: Long = 0L,
    val currentBitrateBps: Long = 0L,
    val targetBitrateBps: Int = StreamPreset.LEGION_FS18_PRO.videoBitrateBps,
    val isAudioMuted: Boolean = false,
    val isPrivacyPaused: Boolean = false,
    val reconnectAttempt: Int = 0,
    val maxReconnectAttempts: Int = 5,
    val capturedWidth: Int = 1920,
    val capturedHeight: Int = 1080,
    val activeEndpointRedacted: String = "",
    val statusMessage: String = ""
)

enum class CheckStatus {
    PASS,
    WARN,
    FAIL
}

data class PreFlightCheckItem(
    val id: String,
    val titleEn: String,
    val titleHi: String,
    val detailEn: String,
    val detailHi: String,
    val status: CheckStatus
)

data class PreFlightReport(
    val items: List<PreFlightCheckItem>
) {
    val hasFailures: Boolean get() = items.any { it.status == CheckStatus.FAIL }
    val hasWarnings: Boolean get() = items.any { it.status == CheckStatus.WARN }
    val overallStatus: CheckStatus
        get() = when {
            hasFailures -> CheckStatus.FAIL
            hasWarnings -> CheckStatus.WARN
            else -> CheckStatus.PASS
        }
}

data class AppLaunchEntry(
    val packageName: String,
    val label: String,
    val isGame: Boolean,
    val isFs18: Boolean,
    val isPinned: Boolean,
    val icon: Drawable?
)
