package com.ramjilive.app

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.ramjilive.app.data.AppLaunchEntry
import com.ramjilive.app.data.AppPreferences
import com.ramjilive.app.data.PreFlightReport
import com.ramjilive.app.data.StreamMode
import com.ramjilive.app.diagnostics.PreFlightChecker
import com.ramjilive.app.diagnostics.RedactedLogger
import com.ramjilive.app.launcher.AppDrawerRepository
import com.ramjilive.app.oauth.YouTubeLiveApiClient
import com.ramjilive.app.oauth.YouTubeOAuthManager
import com.ramjilive.app.streaming.StreamUrlValidator
import com.ramjilive.app.streaming.StreamingForegroundService
import com.ramjilive.app.ui.RamjiLiveAppRoot
import com.ramjilive.app.ui.theme.RamjiLiveTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private lateinit var preferences: AppPreferences
    private lateinit var appDrawerRepository: AppDrawerRepository
    private var packageReceiver: BroadcastReceiver? = null

    private val installedApps = MutableStateFlow<List<AppLaunchEntry>>(emptyList())
    private val preFlightReport = MutableStateFlow(PreFlightReport(emptyList()))

    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            StreamingForegroundService.start(this, result.resultCode, data)
        } else {
            Toast.makeText(this, "Screen capture consent cancelled.", Toast.LENGTH_SHORT).show()
        }
    }

    private val thumbnailPickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            preferences.updateConfig { it.copy(thumbnailUri = uri.toString()) }
            Toast.makeText(this, "Thumbnail selected!", Toast.LENGTH_SHORT).show()
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshPreFlight()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = AppPreferences(applicationContext)
        appDrawerRepository = AppDrawerRepository(applicationContext)

        packageReceiver = appDrawerRepository.registerPackageChangeReceiver {
            refreshInstalledApps()
        }
        refreshInstalledApps()
        refreshPreFlight()
        handleOAuthIntent(intent)

        setContent {
            RamjiLiveTheme {
                val config by preferences.config.collectAsState()
                val telemetry by StreamingForegroundService.telemetry.collectAsState()
                val apps by installedApps.collectAsState()
                val report by preFlightReport.collectAsState()

                RamjiLiveAppRoot(
                    config = config,
                    telemetry = telemetry,
                    installedApps = apps,
                    preFlightReport = report,
                    onUpdateConfig = { transform ->
                        preferences.updateConfig(transform)
                        refreshPreFlight()
                    },
                    onStartLive = { requestFreshScreenCaptureAndStart() },
                    onStopLive = { StreamingForegroundService.stop(this) },
                    onToggleMute = { StreamingForegroundService.toggleMute(this) },
                    onTogglePrivacyPause = { StreamingForegroundService.togglePrivacyPause(this) },
                    onLaunchApp = { pkg ->
                        if (!appDrawerRepository.launchApp(pkg)) {
                            Toast.makeText(this, "Unable to launch $pkg", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onTogglePinApp = { pkg ->
                        preferences.togglePinnedPackage(pkg)
                        refreshInstalledApps()
                    },
                    onRefreshApps = { refreshInstalledApps() },
                    onRefreshPreFlight = { refreshPreFlight() },
                    onRequestMic = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onRequestNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onRequestOverlay = { openOverlaySettings() },
                    onOAuthSignIn = {
                        if (!YouTubeOAuthManager.launchSignIn(this)) {
                            Toast.makeText(
                                this,
                                "Use email login or set YOUTUBE_OAUTH_CLIENT_ID in local.properties",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    onCreateOAuthBroadcast = { createOAuthBroadcast() },
                    onPickThumbnail = { thumbnailPickerLauncher.launch("image/*") },
                    onCallSupport = {
                        startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:6267150216")))
                    },
                    onEmailSupport = {
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:anuragthakkar4@gmail.com")
                            putExtra(Intent.EXTRA_SUBJECT, "Apni Stream (2026) Support")
                        }
                        startActivity(intent)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshInstalledApps()
        refreshPreFlight()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOAuthIntent(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        packageReceiver?.let { runCatching { unregisterReceiver(it) } }
    }

    private fun requestFreshScreenCaptureAndStart() {
        val config = preferences.config.value
        val validation = StreamUrlValidator.resolveEndpoint(config)
        if (!validation.isValid) {
            Toast.makeText(this, validation.errorMessage ?: "Invalid stream endpoint", Toast.LENGTH_LONG).show()
            return
        }
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjectionLauncher.launch(mpm.createScreenCaptureIntent())
    }

    private fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun refreshInstalledApps() {
        lifecycleScope.launch {
            val pinned = preferences.pinnedPackages.value
            val loaded = withContext(Dispatchers.IO) {
                appDrawerRepository.loadInstalledApps(pinned)
            }
            installedApps.value = loaded
        }
    }

    private fun refreshPreFlight() {
        val input = PreFlightChecker.collectInput(this, preferences.config.value)
        preFlightReport.value = PreFlightChecker.evaluate(input)
    }

    private fun handleOAuthIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "com.ramjilive.app" && uri.host == "oauth2redirect") {
            lifecycleScope.launch {
                YouTubeOAuthManager.handleRedirectUri(uri)
                    .onSuccess { token ->
                        preferences.updateConfig {
                            it.copy(
                                isSignedIn = true,
                                mode = StreamMode.YOUTUBE_OAUTH,
                                oauthAccessToken = token.accessToken
                            )
                        }
                        Toast.makeText(this@MainActivity, "YouTube OAuth connected.", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { err ->
                        RedactedLogger.error("MainActivity", "OAuth redirect failed", err)
                        Toast.makeText(this@MainActivity, "OAuth failed: ${err.message}", Toast.LENGTH_LONG).show()
                    }
            }
        }
    }

    private fun createOAuthBroadcast() {
        val cfg = preferences.config.value
        if (cfg.oauthAccessToken.isBlank()) return
        lifecycleScope.launch {
            val thumbBytes = withContext(Dispatchers.IO) {
                if (cfg.thumbnailUri.isNotBlank()) {
                    runCatching {
                        contentResolver.openInputStream(Uri.parse(cfg.thumbnailUri))?.use { it.readBytes() }
                    }.getOrNull()
                } else null
            }
            val thumbMime = if (cfg.thumbnailUri.lowercase().endsWith(".png")) "image/png" else "image/jpeg"

            YouTubeLiveApiClient.createAndBindBroadcast(
                accessToken = cfg.oauthAccessToken,
                title = cfg.oauthStreamTitle,
                description = cfg.oauthStreamDescription,
                thumbnailBytes = thumbBytes,
                thumbnailMimeType = thumbMime
            ).onSuccess { created ->
                preferences.updateConfig { it.copy(youtubeStreamKey = created.streamKey) }
                refreshPreFlight()
                val msg = if (created.thumbnailUploaded) {
                    "Broadcast & thumbnail uploaded!"
                } else {
                    "Broadcast bound and ready!"
                }
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                RedactedLogger.error("MainActivity", "Create broadcast failed", err)
                Toast.makeText(this@MainActivity, "Broadcast error: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
