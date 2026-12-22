package com.ramjilive.app.streaming

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.pedro.common.ConnectChecker
import com.pedro.encoder.input.sources.audio.InternalAudioSource
import com.pedro.encoder.input.sources.audio.MicrophoneSource
import com.pedro.encoder.input.sources.audio.MixAudioSource
import com.pedro.encoder.input.sources.video.NoVideoSource
import com.pedro.encoder.input.sources.video.ScreenSource
import com.pedro.library.generic.GenericStream
import com.ramjilive.app.MainActivity
import com.ramjilive.app.R
import com.ramjilive.app.data.AppPreferences
import com.ramjilive.app.data.AudioInputMode
import com.ramjilive.app.data.StreamConfig
import com.ramjilive.app.data.StreamPhase
import com.ramjilive.app.data.StreamPreset
import com.ramjilive.app.data.StreamTelemetry
import com.ramjilive.app.diagnostics.RedactedLogger
import com.ramjilive.app.overlay.FloatingBubbleController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class StreamingForegroundService : Service(), ConnectChecker {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val stateMachine = StreamStateMachine()
    private val reconnectBackoff = ReconnectBackoff(maxRetries = 5)

    private lateinit var preferences: AppPreferences
    private val mediaProjectionManager: MediaProjectionManager by lazy {
        applicationContext.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    }

    private var genericStream: GenericStream? = null
    private var mediaProjection: MediaProjection? = null
    private var adaptiveBitrate: AdaptiveBitrateController? = null
    private var bubbleController: FloatingBubbleController? = null

    private var activeEndpoint: String = ""
    private var activeConfig: StreamConfig = StreamConfig()
    private var timerJob: Job? = null
    private var reconnectJob: Job? = null
    private var isMuted = false
    private var isPrivacyPaused = false

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            mainHandler.post {
                RedactedLogger.warn(TAG, "MediaProjection stopped by system or user")
                stopStreamingSession("Screen capture revoked by system.")
            }
        }

        override fun onCapturedContentResize(width: Int, height: Int) {
            mainHandler.post {
                RedactedLogger.info(TAG, "Captured content resized: ${width}x${height}")
                updateTelemetry { it.copy(capturedWidth = width, capturedHeight = height) }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(applicationContext)
        createNotificationChannel()
        bubbleController = FloatingBubbleController(
            context = this,
            onToggleMute = { toggleMute() },
            onTogglePrivacyPause = { togglePrivacyPause() },
            onStopStream = { stopStreamingSession("Stopped from floating bubble.") },
            onReopenApp = { reopenMainActivity() }
        )
        RedactedLogger.info(TAG, "StreamingForegroundService created")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStartRequest(intent)
            ACTION_STOP -> stopStreamingSession("Stopped by user.")
            ACTION_TOGGLE_MUTE -> toggleMute()
            ACTION_TOGGLE_PRIVACY_PAUSE -> togglePrivacyPause()
            else -> RedactedLogger.warn(TAG, "Ignored unknown action: ${intent?.action}")
        }
        return START_NOT_STICKY
    }

    private fun handleStartRequest(intent: Intent) {
        val config = preferences.config.value
        activeConfig = config

        // Android 14/15/16 compliance: synchronously promote to foreground BEFORE getMediaProjection()
        val hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        promoteToForeground(
            title = getString(R.string.notification_title_live),
            includeMicrophone = hasMicPermission && config.audioMode != AudioInputMode.INTERNAL_GAME_ONLY
        )

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val projectionData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        // Clear one-time consent extras immediately (fresh consent per session)
        intent.removeExtra(EXTRA_RESULT_DATA)
        intent.removeExtra(EXTRA_RESULT_CODE)

        if (resultCode != Activity.RESULT_OK || projectionData == null) {
            failAndStop("Missing fresh MediaProjection consent.")
            return
        }

        val endpointResult = StreamUrlValidator.resolveEndpoint(config)
        if (!endpointResult.isValid) {
            failAndStop(endpointResult.errorMessage ?: "Invalid stream endpoint.")
            return
        }

        activeEndpoint = endpointResult.fullUrl
        stateMachine.dispatch(StreamEvent.RequestPrepare)
        reconnectBackoff.reset()
        isMuted = false
        isPrivacyPaused = false

        updateTelemetry {
            it.copy(
                phase = stateMachine.currentPhase,
                elapsedSeconds = 0L,
                currentBitrateBps = 0L,
                targetBitrateBps = config.preset.videoBitrateBps,
                isAudioMuted = false,
                isPrivacyPaused = false,
                reconnectAttempt = 0,
                activeEndpointRedacted = endpointResult.redactedUrl,
                statusMessage = "Initializing MediaProjection..."
            )
        }

        runCatching {
            releaseStreamResources()

            val projection = mediaProjectionManager.getMediaProjection(resultCode, projectionData)
                ?: error("MediaProjectionManager returned null")
            mediaProjection = projection
            projection.registerCallback(projectionCallback, mainHandler)

            val preset = config.preset
            val rotation = if (config.forceLandscapeGaming || preset.landscapeLocked) 0 else 90
            val stream = GenericStream(applicationContext, this, NoVideoSource(), MicrophoneSource()).apply {
                // Keep constant FPS during static game menus/loading screens (FS 18 optimization)
                getGlInterface().setForceRender(true, if (preset.fps >= 60) 30 else 15)
            }

            val videoPrepared = stream.prepareVideo(
                width = preset.width,
                height = preset.height,
                bitrate = preset.videoBitrateBps,
                fps = preset.fps,
                iFrameInterval = 2,
                rotation = rotation
            )
            val audioPrepared = stream.prepareAudio(
                sampleRate = preset.sampleRate,
                isStereo = true,
                bitrate = preset.audioBitrateBps,
                echoCanceler = true,
                noiseSuppressor = true
            )

            if (!videoPrepared || !audioPrepared) {
                error("Encoder preparation failed (video=$videoPrepared, audio=$audioPrepared)")
            }

            stream.changeVideoSource(ScreenSource(applicationContext, projection))
            applyAudioSource(stream, projection, config.audioMode, hasMicPermission)

            genericStream = stream
            adaptiveBitrate = AdaptiveBitrateController(
                minBitrateBps = preset.minBitrateBps,
                maxBitrateBps = preset.videoBitrateBps,
                initialBitrateBps = preset.videoBitrateBps
            )

            stateMachine.dispatch(StreamEvent.StartConnecting)
            updateTelemetry {
                it.copy(
                    phase = stateMachine.currentPhase,
                    capturedWidth = preset.width,
                    capturedHeight = preset.height,
                    statusMessage = "Connecting to ${endpointResult.redactedUrl}"
                )
            }

            if (config.floatingBubbleEnabled) {
                bubbleController?.show()
                bubbleController?.update(_telemetry.value)
            }

            RedactedLogger.info(TAG, "Starting RootEncoder stream -> ${endpointResult.redactedUrl}")
            stream.startStream(activeEndpoint)
        }.onFailure { err ->
            RedactedLogger.error(TAG, "Failed to start stream", err)
            failAndStop("Start failed: ${err.message ?: err.javaClass.simpleName}")
        }
    }

    private fun applyAudioSource(
        stream: GenericStream,
        projection: MediaProjection,
        mode: AudioInputMode,
        hasMicPermission: Boolean
    ) {
        when (mode) {
            AudioInputMode.MIX_GAME_AND_MIC -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && hasMicPermission) {
                    stream.changeAudioSource(MixAudioSource(projection))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    stream.changeAudioSource(InternalAudioSource(projection))
                } else {
                    stream.changeAudioSource(MicrophoneSource())
                }
            }
            AudioInputMode.INTERNAL_GAME_ONLY -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    stream.changeAudioSource(InternalAudioSource(projection))
                } else {
                    stream.changeAudioSource(MicrophoneSource())
                }
            }
            AudioInputMode.MICROPHONE_ONLY -> {
                stream.changeAudioSource(MicrophoneSource())
            }
        }
    }

    private fun toggleMute() {
        val stream = genericStream ?: return
        isMuted = !isMuted
        applyMuteToSource(stream, isMuted || isPrivacyPaused)
        updateTelemetry { it.copy(isAudioMuted = isMuted) }
        RedactedLogger.info(TAG, "Audio muted=$isMuted")
    }

    private fun togglePrivacyPause() {
        val stream = genericStream ?: return
        val projection = mediaProjection ?: return
        if (stateMachine.currentPhase != StreamPhase.LIVE &&
            stateMachine.currentPhase != StreamPhase.PRIVACY_PAUSED
        ) {
            return
        }

        val transition = stateMachine.dispatch(StreamEvent.TogglePrivacyPause)
        if (!transition.accepted) return

        isPrivacyPaused = transition.next == StreamPhase.PRIVACY_PAUSED
        runCatching {
            if (isPrivacyPaused) {
                stream.changeVideoSource(NoVideoSource())
                applyMuteToSource(stream, true)
                updateNotification(getString(R.string.notification_title_paused))
            } else {
                stream.changeVideoSource(ScreenSource(applicationContext, projection))
                applyMuteToSource(stream, isMuted)
                updateNotification(getString(R.string.notification_title_live))
            }
        }.onFailure { err ->
            RedactedLogger.error(TAG, "Privacy pause toggle failed", err)
        }

        updateTelemetry {
            it.copy(
                phase = stateMachine.currentPhase,
                isPrivacyPaused = isPrivacyPaused,
                statusMessage = if (isPrivacyPaused) "Privacy pause active" else "Live"
            )
        }
    }

    private fun applyMuteToSource(stream: GenericStream, mute: Boolean) {
        runCatching {
            when (val source = stream.audioSource) {
                is MicrophoneSource -> if (mute) source.mute() else source.unMute()
                is InternalAudioSource -> if (mute) source.mute() else source.unMute()
                is MixAudioSource -> if (mute) source.mute() else source.unMute()
            }
        }.onFailure { err ->
            RedactedLogger.warn(TAG, "Audio source mute toggle skipped: ${err.message}")
        }
    }

    private fun scheduleReconnect(reason: String) {
        if (!activeConfig.autoReconnectEnabled) {
            failAndStop("Disconnected: $reason")
            return
        }
        val delayMs = reconnectBackoff.nextDelayMs()
        if (delayMs == null) {
            stateMachine.dispatch(StreamEvent.ConnectionDropped(canRetry = false, reason = reason))
            failAndStop("Reconnect limit (${reconnectBackoff.maxRetries}) reached: $reason")
            return
        }

        stateMachine.dispatch(StreamEvent.ConnectionDropped(canRetry = true, reason = reason))
        updateNotification(getString(R.string.notification_title_reconnecting))
        updateTelemetry {
            it.copy(
                phase = stateMachine.currentPhase,
                reconnectAttempt = reconnectBackoff.attempts,
                statusMessage = "Reconnecting (${reconnectBackoff.attempts}/${reconnectBackoff.maxRetries}) in ${delayMs / 1000}s..."
            )
        }

        reconnectJob?.cancel()
        reconnectJob = serviceScope.launch {
            delay(delayMs)
            val stream = genericStream
            if (stream != null && activeEndpoint.isNotBlank() && stateMachine.currentPhase == StreamPhase.RECONNECTING) {
                stateMachine.dispatch(StreamEvent.StartConnecting)
                updateTelemetry { it.copy(phase = stateMachine.currentPhase) }
                runCatching {
                    if (stream.isStreaming) stream.stopStream()
                    stream.startStream(activeEndpoint)
                }.onFailure { err ->
                    RedactedLogger.error(TAG, "Reconnect attempt failed", err)
                    scheduleReconnect(err.message ?: "Reconnect error")
                }
            }
        }
    }

    private fun startElapsedTimer() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive) {
                delay(1_000L)
                updateTelemetry { it.copy(elapsedSeconds = it.elapsedSeconds + 1L) }
            }
        }
    }

    private fun stopStreamingSession(reason: String) {
        RedactedLogger.info(TAG, "Stopping streaming session: $reason")
        stateMachine.dispatch(StreamEvent.RequestStop)
        reconnectJob?.cancel()
        timerJob?.cancel()
        bubbleController?.hide()
        releaseStreamResources()
        stateMachine.dispatch(StreamEvent.Stopped)
        updateTelemetry {
            StreamTelemetry(
                phase = StreamPhase.IDLE,
                targetBitrateBps = activeConfig.preset.videoBitrateBps,
                statusMessage = reason
            )
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun failAndStop(message: String) {
        RedactedLogger.error(TAG, message)
        reconnectJob?.cancel()
        timerJob?.cancel()
        bubbleController?.hide()
        releaseStreamResources()
        stateMachine.dispatch(StreamEvent.FatalError(message))
        updateTelemetry {
            it.copy(
                phase = StreamPhase.ERROR,
                statusMessage = message
            )
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releaseStreamResources() {
        runCatching {
            genericStream?.let { stream ->
                if (stream.isStreaming) stream.stopStream()
                stream.release()
            }
        }
        genericStream = null
        runCatching {
            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        }
        mediaProjection = null
    }

    private fun reopenMainActivity() {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(openIntent)
    }

    private fun promoteToForeground(title: String, includeMicrophone: Boolean) {
        val notification = buildNotification(title)
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (includeMicrophone) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            }
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
    }

    private fun updateNotification(title: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(title))
    }

    private fun buildNotification(title: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, StreamingForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_live)
            .setContentTitle(title)
            .setContentText(_telemetry.value.activeEndpointRedacted.ifBlank { "Ramji Live App" })
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.notification_action_stop), stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun updateTelemetry(transform: (StreamTelemetry) -> StreamTelemetry) {
        val updated = transform(_telemetry.value)
        _telemetry.value = updated
        mainHandler.post { bubbleController?.update(updated) }
    }

    // RootEncoder ConnectChecker callbacks
    override fun onConnectionStarted(url: String) {
        RedactedLogger.info(TAG, "Connecting: ${RedactedLogger.redact(url)}")
    }

    override fun onConnectionSuccess() {
        mainHandler.post {
            reconnectBackoff.reset()
            stateMachine.dispatch(StreamEvent.Connected)
            startElapsedTimer()
            updateNotification(getString(R.string.notification_title_live))
            updateTelemetry {
                it.copy(
                    phase = stateMachine.currentPhase,
                    reconnectAttempt = 0,
                    statusMessage = "Live on air"
                )
            }
            RedactedLogger.info(TAG, "Stream connection succeeded")
        }
    }

    override fun onNewBitrate(bitrate: Long) {
        mainHandler.post {
            if (activeConfig.adaptiveBitrateEnabled) {
                val adjusted = adaptiveBitrate?.onBitrateSample(bitrate)
                if (adjusted != null) {
                    runCatching { genericStream?.setVideoBitrateOnFly(adjusted) }
                    RedactedLogger.info(TAG, "ABR adjusted video bitrate to ${adjusted / 1000} kbps")
                }
            }
            updateTelemetry {
                it.copy(
                    currentBitrateBps = bitrate,
                    targetBitrateBps = adaptiveBitrate?.currentTargetBps ?: it.targetBitrateBps
                )
            }
        }
    }

    override fun onConnectionFailed(reason: String) {
        mainHandler.post {
            RedactedLogger.warn(TAG, "Connection failed: $reason")
            scheduleReconnect(reason)
        }
    }

    override fun onDisconnect() {
        mainHandler.post {
            if (stateMachine.currentPhase == StreamPhase.LIVE ||
                stateMachine.currentPhase == StreamPhase.PRIVACY_PAUSED
            ) {
                RedactedLogger.warn(TAG, "Unexpected stream disconnect")
                scheduleReconnect("Connection closed by server")
            }
        }
    }

    override fun onAuthError() {
        mainHandler.post {
            failAndStop("Authentication rejected by ingest server. Verify stream key.")
        }
    }

    override fun onAuthSuccess() {
        RedactedLogger.info(TAG, "Ingest server authentication accepted")
    }

    override fun onDestroy() {
        super.onDestroy()
        bubbleController?.hide()
        releaseStreamResources()
        serviceScope.cancel()
        RedactedLogger.info(TAG, "StreamingForegroundService destroyed")
    }

    companion object {
        private const val TAG = "StreamService"
        private const val CHANNEL_ID = "ramji_live_stream_channel"
        private const val NOTIFICATION_ID = 7001

        const val ACTION_START = "com.ramjilive.app.action.START_STREAM"
        const val ACTION_STOP = "com.ramjilive.app.action.STOP_STREAM"
        const val ACTION_TOGGLE_MUTE = "com.ramjilive.app.action.TOGGLE_MUTE"
        const val ACTION_TOGGLE_PRIVACY_PAUSE = "com.ramjilive.app.action.TOGGLE_PRIVACY_PAUSE"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        private val _telemetry = MutableStateFlow(StreamTelemetry())
        val telemetry: StateFlow<StreamTelemetry> = _telemetry.asStateFlow()

        fun start(context: Context, resultCode: Int, projectionData: Intent) {
            val intent = Intent(context, StreamingForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, projectionData)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, StreamingForegroundService::class.java).apply { action = ACTION_STOP }
            )
        }

        fun toggleMute(context: Context) {
            context.startService(
                Intent(context, StreamingForegroundService::class.java).apply { action = ACTION_TOGGLE_MUTE }
            )
        }

        fun togglePrivacyPause(context: Context) {
            context.startService(
                Intent(context, StreamingForegroundService::class.java).apply {
                    action = ACTION_TOGGLE_PRIVACY_PAUSE
                }
            )
        }
    }
}
