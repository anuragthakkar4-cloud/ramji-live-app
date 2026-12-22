package com.ramjilive.app.streaming

import com.ramjilive.app.data.StreamConfig
import com.ramjilive.app.data.StreamMode
import com.ramjilive.app.data.YouTubeServerRoute
import com.ramjilive.app.diagnostics.RedactedLogger

data class EndpointValidationResult(
    val isValid: Boolean,
    val fullUrl: String = "",
    val redactedUrl: String = "",
    val errorMessage: String? = null
)

object StreamUrlValidator {

    const val YOUTUBE_RTMPS_PRIMARY = "rtmps://a.rtmps.youtube.com/live2"
    const val YOUTUBE_RTMPS_BACKUP = "rtmps://b.rtmps.youtube.com/live2"
    const val YOUTUBE_RTMP_FALLBACK = "rtmp://a.rtmp.youtube.com/live2"

    private val allowedSchemes = setOf("rtmp", "rtmps")
    private val whitespaceRegex = Regex("""\s""")

    fun resolveEndpoint(config: StreamConfig): EndpointValidationResult {
        return when (config.mode) {
            StreamMode.YOUTUBE_STREAM_KEY -> validateYouTubeKey(
                streamKey = config.youtubeStreamKey,
                route = config.youtubeRoute
            )
            StreamMode.YOUTUBE_OAUTH -> {
                if (config.youtubeStreamKey.isNotBlank()) {
                    validateYouTubeKey(config.youtubeStreamKey, config.youtubeRoute)
                } else {
                    EndpointValidationResult(
                        isValid = false,
                        errorMessage = "Sign in with YouTube OAuth and create a broadcast to fetch an ingestion key."
                    )
                }
            }
            StreamMode.CUSTOM_RTMP -> validateCustomRtmp(
                serverUrl = config.customServerUrl,
                streamKey = config.customStreamKey
            )
        }
    }

    fun validateYouTubeKey(
        streamKey: String,
        route: YouTubeServerRoute = YouTubeServerRoute.RTMPS_PRIMARY
    ): EndpointValidationResult {
        val trimmed = streamKey.trim()
        if (trimmed.isEmpty()) {
            return EndpointValidationResult(
                isValid = false,
                errorMessage = "YouTube stream key cannot be empty."
            )
        }
        if (whitespaceRegex.containsMatchIn(trimmed)) {
            return EndpointValidationResult(
                isValid = false,
                errorMessage = "YouTube stream key must not contain spaces."
            )
        }
        if (trimmed.length < 8) {
            return EndpointValidationResult(
                isValid = false,
                errorMessage = "YouTube stream key looks too short (minimum 8 characters)."
            )
        }

        val full = when (route) {
            YouTubeServerRoute.RTMPS_PRIMARY -> "$YOUTUBE_RTMPS_PRIMARY/$trimmed"
            YouTubeServerRoute.RTMPS_BACKUP -> "$YOUTUBE_RTMPS_BACKUP/$trimmed?backup=1"
            YouTubeServerRoute.RTMP_FALLBACK -> "$YOUTUBE_RTMP_FALLBACK/$trimmed"
        }

        return EndpointValidationResult(
            isValid = true,
            fullUrl = full,
            redactedUrl = RedactedLogger.redact(full)
        )
    }

    fun validateCustomRtmp(serverUrl: String, streamKey: String = ""): EndpointValidationResult {
        val base = serverUrl.trim().trimEnd('/')
        val key = streamKey.trim().trimStart('/')

        if (base.isEmpty()) {
            return EndpointValidationResult(
                isValid = false,
                errorMessage = "Custom RTMP/RTMPS server URL is required."
            )
        }
        if (whitespaceRegex.containsMatchIn(base) || whitespaceRegex.containsMatchIn(key)) {
            return EndpointValidationResult(
                isValid = false,
                errorMessage = "Server URL and stream key must not contain spaces."
            )
        }

        val schemeSeparator = base.indexOf("://")
        if (schemeSeparator <= 0) {
            return EndpointValidationResult(
                isValid = false,
                errorMessage = "URL must start with rtmps:// or rtmp://"
            )
        }

        val scheme = base.substring(0, schemeSeparator).lowercase()
        if (scheme !in allowedSchemes) {
            return EndpointValidationResult(
                isValid = false,
                errorMessage = "Unsupported scheme '$scheme'. Only rtmps:// and rtmp:// are allowed."
            )
        }

        val remainder = base.substring(schemeSeparator + 3)
        val host = remainder.substringBefore('/').substringBefore(':')
        if (host.isBlank() || !host.contains('.')) {
            return EndpointValidationResult(
                isValid = false,
                errorMessage = "Server hostname appears invalid."
            )
        }

        val combined = if (key.isNotEmpty()) "$base/$key" else base
        return EndpointValidationResult(
            isValid = true,
            fullUrl = combined,
            redactedUrl = RedactedLogger.redact(combined)
        )
    }
}
