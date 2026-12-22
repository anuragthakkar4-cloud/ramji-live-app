package com.ramjilive.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.ramjilive.app.data.AppLanguage
import com.ramjilive.app.data.AudioInputMode
import com.ramjilive.app.data.StreamConfig
import com.ramjilive.app.data.StreamMode
import com.ramjilive.app.data.StreamPhase
import com.ramjilive.app.data.StreamPreset
import com.ramjilive.app.data.StreamTelemetry
import com.ramjilive.app.data.YouTubeServerRoute
import com.ramjilive.app.oauth.YouTubeOAuthManager
import com.ramjilive.app.streaming.StreamUrlValidator
import com.ramjilive.app.ui.theme.LiveCrimson
import com.ramjilive.app.ui.theme.StatusPassGreen
import com.ramjilive.app.ui.theme.StatusWarnAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    config: StreamConfig,
    telemetry: StreamTelemetry,
    strings: UiStrings,
    onUpdateConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onStartLive: () -> Unit,
    onStopLive: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePrivacyPause: () -> Unit,
    onOAuthSignIn: () -> Unit,
    onCreateOAuthBroadcast: () -> Unit
) {
    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 640
    val isActive = telemetry.phase == StreamPhase.LIVE ||
        telemetry.phase == StreamPhase.PRIVACY_PAUSED ||
        telemetry.phase == StreamPhase.CONNECTING ||
        telemetry.phase == StreamPhase.PREPARING ||
        telemetry.phase == StreamPhase.RECONNECTING

    if (isWideScreen) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LiveStatusCard(
                    telemetry = telemetry,
                    strings = strings,
                    isActive = isActive,
                    onStartLive = onStartLive,
                    onStopLive = onStopLive,
                    onToggleMute = onToggleMute,
                    onTogglePrivacyPause = onTogglePrivacyPause
                )
                PresetAndAudioCard(
                    config = config,
                    strings = strings,
                    onUpdateConfig = onUpdateConfig
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DestinationCard(
                    config = config,
                    strings = strings,
                    onUpdateConfig = onUpdateConfig,
                    onOAuthSignIn = onOAuthSignIn,
                    onCreateOAuthBroadcast = onCreateOAuthBroadcast
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiveStatusCard(
                telemetry = telemetry,
                strings = strings,
                isActive = isActive,
                onStartLive = onStartLive,
                onStopLive = onStopLive,
                onToggleMute = onToggleMute,
                onTogglePrivacyPause = onTogglePrivacyPause
            )
            DestinationCard(
                config = config,
                strings = strings,
                onUpdateConfig = onUpdateConfig,
                onOAuthSignIn = onOAuthSignIn,
                onCreateOAuthBroadcast = onCreateOAuthBroadcast
            )
            PresetAndAudioCard(
                config = config,
                strings = strings,
                onUpdateConfig = onUpdateConfig
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun LiveStatusCard(
    telemetry: StreamTelemetry,
    strings: UiStrings,
    isActive: Boolean,
    onStartLive: () -> Unit,
    onStopLive: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePrivacyPause: () -> Unit
) {
    val phaseColor = when (telemetry.phase) {
        StreamPhase.LIVE -> LiveCrimson
        StreamPhase.PRIVACY_PAUSED, StreamPhase.RECONNECTING -> StatusWarnAmber
        StreamPhase.ERROR -> LiveCrimson
        else -> StatusPassGreen
    }
    val elapsed = formatDuration(telemetry.elapsedSeconds)
    val bitrateText = if (telemetry.currentBitrateBps > 0L) {
        String.format("%.2f Mbps", telemetry.currentBitrateBps / 1_000_000.0)
    } else {
        "${telemetry.targetBitrateBps / 1000} kbps target"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = telemetry.phase.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = phaseColor
                )
                Text(
                    text = "$elapsed • $bitrateText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (telemetry.statusMessage.isNotBlank()) {
                Text(
                    text = telemetry.statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = if (isActive) onStopLive else onStartLive,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isActive) LiveCrimson else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isActive) strings.stopLive else strings.goLive)
            }

            if (isActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onToggleMute, modifier = Modifier.weight(1f)) {
                        Text(if (telemetry.isAudioMuted) strings.unmuteMic else strings.muteMic)
                    }
                    OutlinedButton(onClick = onTogglePrivacyPause, modifier = Modifier.weight(1f)) {
                        Text(if (telemetry.isPrivacyPaused) strings.resumeStream else strings.privacyPause)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DestinationCard(
    config: StreamConfig,
    strings: UiStrings,
    onUpdateConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onOAuthSignIn: () -> Unit,
    onCreateOAuthBroadcast: () -> Unit
) {
    var showSecret by remember { mutableStateOf(false) }
    val validation = StreamUrlValidator.resolveEndpoint(config)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(strings.modeSectionTitle, style = MaterialTheme.typography.titleMedium)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = config.mode == StreamMode.YOUTUBE_STREAM_KEY,
                    onClick = { onUpdateConfig { it.copy(mode = StreamMode.YOUTUBE_STREAM_KEY) } },
                    label = { Text(strings.modeYoutubeKey) }
                )
                FilterChip(
                    selected = config.mode == StreamMode.YOUTUBE_OAUTH,
                    onClick = { onUpdateConfig { it.copy(mode = StreamMode.YOUTUBE_OAUTH) } },
                    label = { Text(strings.modeYoutubeOauth) }
                )
                FilterChip(
                    selected = config.mode == StreamMode.CUSTOM_RTMP,
                    onClick = { onUpdateConfig { it.copy(mode = StreamMode.CUSTOM_RTMP) } },
                    label = { Text(strings.modeCustomRtmp) }
                )
            }

            when (config.mode) {
                StreamMode.YOUTUBE_STREAM_KEY -> {
                    OutlinedTextField(
                        value = config.youtubeStreamKey,
                        onValueChange = { key -> onUpdateConfig { it.copy(youtubeStreamKey = key) } },
                        label = { Text(strings.youtubeKeyLabel) },
                        visualTransformation = if (showSecret) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(strings.youtubeRouteLabel, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = config.youtubeRoute == YouTubeServerRoute.RTMPS_PRIMARY,
                            onClick = { onUpdateConfig { it.copy(youtubeRoute = YouTubeServerRoute.RTMPS_PRIMARY) } },
                            label = { Text(strings.routePrimary) }
                        )
                        FilterChip(
                            selected = config.youtubeRoute == YouTubeServerRoute.RTMPS_BACKUP,
                            onClick = { onUpdateConfig { it.copy(youtubeRoute = YouTubeServerRoute.RTMPS_BACKUP) } },
                            label = { Text(strings.routeBackup) }
                        )
                        FilterChip(
                            selected = config.youtubeRoute == YouTubeServerRoute.RTMP_FALLBACK,
                            onClick = { onUpdateConfig { it.copy(youtubeRoute = YouTubeServerRoute.RTMP_FALLBACK) } },
                            label = { Text(strings.routeRtmpFallback) }
                        )
                    }
                    OutlinedButton(onClick = { showSecret = !showSecret }) {
                        Text(if (showSecret) "Hide Key" else "Show Key")
                    }
                }

                StreamMode.YOUTUBE_OAUTH -> {
                    if (!YouTubeOAuthManager.isConfigured()) {
                        Text(
                            text = strings.oauthNotConfigured,
                            style = MaterialTheme.typography.bodyMedium,
                            color = StatusWarnAmber
                        )
                    } else {
                        OutlinedTextField(
                            value = config.oauthStreamTitle,
                            onValueChange = { t -> onUpdateConfig { it.copy(oauthStreamTitle = t) } },
                            label = { Text("Broadcast Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onOAuthSignIn) {
                                Text(strings.oauthSignIn)
                            }
                            if (config.oauthAccessToken.isNotBlank()) {
                                Button(onClick = onCreateOAuthBroadcast) {
                                    Text(strings.oauthCreateBroadcast)
                                }
                            }
                        }
                    }
                }

                StreamMode.CUSTOM_RTMP -> {
                    OutlinedTextField(
                        value = config.customServerUrl,
                        onValueChange = { url -> onUpdateConfig { it.copy(customServerUrl = url) } },
                        label = { Text(strings.customUrlLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = config.customStreamKey,
                        onValueChange = { key -> onUpdateConfig { it.copy(customStreamKey = key) } },
                        label = { Text(strings.customKeyLabel) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Text(
                text = if (validation.isValid) {
                    "✓ ${validation.redactedUrl}"
                } else {
                    validation.errorMessage.orEmpty()
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (validation.isValid) StatusPassGreen else StatusWarnAmber
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetAndAudioCard(
    config: StreamConfig,
    strings: UiStrings,
    onUpdateConfig: ((StreamConfig) -> StreamConfig) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.presetSectionTitle, style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StreamPreset.entries.forEach { preset ->
                    val label = if (config.language == AppLanguage.HI) preset.labelHi else preset.labelEn
                    FilterChip(
                        selected = config.preset == preset,
                        onClick = { onUpdateConfig { it.copy(preset = preset) } },
                        label = { Text(label) }
                    )
                }
            }

            Text(strings.audioSectionTitle, style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = config.audioMode == AudioInputMode.MIX_GAME_AND_MIC,
                    onClick = { onUpdateConfig { it.copy(audioMode = AudioInputMode.MIX_GAME_AND_MIC) } },
                    label = { Text(strings.audioMix) }
                )
                FilterChip(
                    selected = config.audioMode == AudioInputMode.INTERNAL_GAME_ONLY,
                    onClick = { onUpdateConfig { it.copy(audioMode = AudioInputMode.INTERNAL_GAME_ONLY) } },
                    label = { Text(strings.audioInternal) }
                )
                FilterChip(
                    selected = config.audioMode == AudioInputMode.MICROPHONE_ONLY,
                    onClick = { onUpdateConfig { it.copy(audioMode = AudioInputMode.MICROPHONE_ONLY) } },
                    label = { Text(strings.audioMic) }
                )
            }
        }
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) String.format("%02d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}
