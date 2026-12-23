package com.ramjilive.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<StreamConfig> = _config.asStateFlow()

    private val _pinnedPackages = MutableStateFlow(loadPinnedPackages())
    val pinnedPackages: StateFlow<Set<String>> = _pinnedPackages.asStateFlow()

    fun updateConfig(transform: (StreamConfig) -> StreamConfig) {
        val updated = transform(_config.value)
        _config.value = updated
        saveConfig(updated)
    }

    fun togglePinnedPackage(packageName: String) {
        val current = _pinnedPackages.value.toMutableSet()
        if (!current.add(packageName)) {
            current.remove(packageName)
        }
        _pinnedPackages.value = current
        prefs.edit().putStringSet(KEY_PINNED_PACKAGES, current).apply()
    }

    private fun loadPinnedPackages(): Set<String> {
        return prefs.getStringSet(KEY_PINNED_PACKAGES, emptySet())?.toSet() ?: emptySet()
    }

    private fun loadConfig(): StreamConfig {
        val lang = AppLanguage.entries.firstOrNull {
            it.code == prefs.getString(KEY_LANGUAGE, AppLanguage.EN.code)
        } ?: AppLanguage.EN

        val mode = runCatching {
            StreamMode.valueOf(prefs.getString(KEY_MODE, StreamMode.YOUTUBE_STREAM_KEY.name)!!)
        }.getOrDefault(StreamMode.YOUTUBE_STREAM_KEY)

        val route = runCatching {
            YouTubeServerRoute.valueOf(
                prefs.getString(KEY_YT_ROUTE, YouTubeServerRoute.RTMPS_PRIMARY.name)!!
            )
        }.getOrDefault(YouTubeServerRoute.RTMPS_PRIMARY)

        val audio = runCatching {
            AudioInputMode.valueOf(
                prefs.getString(KEY_AUDIO_MODE, AudioInputMode.MIX_GAME_AND_MIC.name)!!
            )
        }.getOrDefault(AudioInputMode.MIX_GAME_AND_MIC)

        return StreamConfig(
            language = lang,
            onboardingDone = prefs.getBoolean(KEY_ONBOARDING_DONE, false),
            isSignedIn = prefs.getBoolean(KEY_SIGNED_IN, false),
            userEmail = prefs.getString(KEY_USER_EMAIL, "") ?: "",
            userDisplayName = prefs.getString(KEY_USER_NAME, "") ?: "",
            isNewUserAccount = prefs.getBoolean(KEY_IS_NEW_USER, false),
            mode = mode,
            youtubeRoute = route,
            youtubeStreamKey = prefs.getString(KEY_YT_STREAM_KEY, "") ?: "",
            customServerUrl = prefs.getString(KEY_CUSTOM_URL, "") ?: "",
            customStreamKey = prefs.getString(KEY_CUSTOM_KEY, "") ?: "",
            preset = StreamPreset.fromId(prefs.getString(KEY_PRESET, StreamPreset.LEGION_FS18_PRO.id)),
            audioMode = audio,
            adaptiveBitrateEnabled = prefs.getBoolean(KEY_ABR, true),
            autoReconnectEnabled = prefs.getBoolean(KEY_RECONNECT, true),
            floatingBubbleEnabled = prefs.getBoolean(KEY_BUBBLE, true),
            forceLandscapeGaming = prefs.getBoolean(KEY_FORCE_LANDSCAPE, true),
            oauthAccessToken = prefs.getString(KEY_OAUTH_TOKEN, "") ?: "",
            oauthChannelTitle = prefs.getString(KEY_OAUTH_CHANNEL, "") ?: "",
            oauthStreamTitle = prefs.getString(KEY_OAUTH_TITLE, "Live Stream — Apni Stream")
                ?: "Live Stream — Apni Stream",
            oauthStreamDescription = prefs.getString(
                KEY_OAUTH_DESC,
                "Streaming live with Apni Stream (2026 Version)."
            ) ?: "Streaming live with Apni Stream (2026 Version).",
            thumbnailUri = prefs.getString(KEY_THUMBNAIL_URI, "") ?: ""
        )
    }

    private fun saveConfig(config: StreamConfig) {
        prefs.edit()
            .putString(KEY_LANGUAGE, config.language.code)
            .putBoolean(KEY_ONBOARDING_DONE, config.onboardingDone)
            .putBoolean(KEY_SIGNED_IN, config.isSignedIn)
            .putString(KEY_USER_EMAIL, config.userEmail)
            .putString(KEY_USER_NAME, config.userDisplayName)
            .putBoolean(KEY_IS_NEW_USER, config.isNewUserAccount)
            .putString(KEY_MODE, config.mode.name)
            .putString(KEY_YT_ROUTE, config.youtubeRoute.name)
            .putString(KEY_YT_STREAM_KEY, config.youtubeStreamKey)
            .putString(KEY_CUSTOM_URL, config.customServerUrl)
            .putString(KEY_CUSTOM_KEY, config.customStreamKey)
            .putString(KEY_PRESET, config.preset.id)
            .putString(KEY_AUDIO_MODE, config.audioMode.name)
            .putBoolean(KEY_ABR, config.adaptiveBitrateEnabled)
            .putBoolean(KEY_RECONNECT, config.autoReconnectEnabled)
            .putBoolean(KEY_BUBBLE, config.floatingBubbleEnabled)
            .putBoolean(KEY_FORCE_LANDSCAPE, config.forceLandscapeGaming)
            .putString(KEY_OAUTH_TOKEN, config.oauthAccessToken)
            .putString(KEY_OAUTH_CHANNEL, config.oauthChannelTitle)
            .putString(KEY_OAUTH_TITLE, config.oauthStreamTitle)
            .putString(KEY_OAUTH_DESC, config.oauthStreamDescription)
            .putString(KEY_THUMBNAIL_URI, config.thumbnailUri)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "ramji_live_prefs"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_SIGNED_IN = "is_signed_in"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_NAME = "user_display_name"
        private const val KEY_IS_NEW_USER = "is_new_user"
        private const val KEY_MODE = "stream_mode"
        private const val KEY_YT_ROUTE = "yt_route"
        private const val KEY_YT_STREAM_KEY = "yt_stream_key"
        private const val KEY_CUSTOM_URL = "custom_server_url"
        private const val KEY_CUSTOM_KEY = "custom_stream_key"
        private const val KEY_PRESET = "preset"
        private const val KEY_AUDIO_MODE = "audio_mode"
        private const val KEY_ABR = "adaptive_bitrate"
        private const val KEY_RECONNECT = "auto_reconnect"
        private const val KEY_BUBBLE = "floating_bubble"
        private const val KEY_FORCE_LANDSCAPE = "force_landscape"
        private const val KEY_OAUTH_TOKEN = "oauth_access_token"
        private const val KEY_OAUTH_CHANNEL = "oauth_channel_title"
        private const val KEY_OAUTH_TITLE = "oauth_stream_title"
        private const val KEY_OAUTH_DESC = "oauth_stream_description"
        private const val KEY_THUMBNAIL_URI = "thumbnail_uri"
        private const val KEY_PINNED_PACKAGES = "pinned_packages"
    }
}
