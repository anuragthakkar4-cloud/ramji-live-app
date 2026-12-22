package com.ramjilive.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.ramjilive.app.data.AppLanguage
import com.ramjilive.app.data.AppLaunchEntry
import com.ramjilive.app.data.PreFlightReport
import com.ramjilive.app.data.StreamConfig
import com.ramjilive.app.data.StreamTelemetry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RamjiLiveAppRoot(
    config: StreamConfig,
    telemetry: StreamTelemetry,
    installedApps: List<AppLaunchEntry>,
    preFlightReport: PreFlightReport,
    onUpdateConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onStartLive: () -> Unit,
    onStopLive: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePrivacyPause: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onTogglePinApp: (String) -> Unit,
    onRefreshApps: () -> Unit,
    onRefreshPreFlight: () -> Unit,
    onRequestMic: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestOverlay: () -> Unit,
    onOAuthSignIn: () -> Unit,
    onCreateOAuthBroadcast: () -> Unit
) {
    val strings = stringsFor(config.language)
    val useRail = LocalConfiguration.current.screenWidthDp >= 720
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    if (!config.onboardingDone) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            Box(modifier = Modifier.padding(padding)) {
                OnboardingScreen(
                    config = config,
                    strings = strings,
                    onLanguageChange = { lang -> onUpdateConfig { it.copy(language = lang) } },
                    onUpdateKey = { key -> onUpdateConfig { it.copy(youtubeStreamKey = key) } },
                    onSelectPreset = { preset -> onUpdateConfig { it.copy(preset = preset) } },
                    onRequestMic = onRequestMic,
                    onRequestNotifications = onRequestNotifications,
                    onRequestOverlay = onRequestOverlay,
                    onComplete = { onUpdateConfig { it.copy(onboardingDone = true) } }
                )
            }
        }
        return
    }

    val navItems = listOf(
        Triple(strings.navStream, Icons.Filled.LiveTv, 0),
        Triple(strings.navApps, Icons.Filled.Apps, 1),
        Triple(strings.navHealth, Icons.Filled.CheckCircle, 2),
        Triple(strings.navSettings, Icons.Filled.Settings, 3)
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.appTitle,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                actions = {
                    OutlinedButton(
                        onClick = {
                            val next = if (config.language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN
                            onUpdateConfig { it.copy(language = next) }
                        },
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(strings.langButton)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (!useRail) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    navItems.forEach { (label, icon, index) ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (useRail) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    navItems.forEach { (label, icon, index) ->
                        NavigationRailItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    0 -> DashboardScreen(
                        config = config,
                        telemetry = telemetry,
                        strings = strings,
                        onUpdateConfig = onUpdateConfig,
                        onStartLive = onStartLive,
                        onStopLive = onStopLive,
                        onToggleMute = onToggleMute,
                        onTogglePrivacyPause = onTogglePrivacyPause,
                        onOAuthSignIn = onOAuthSignIn,
                        onCreateOAuthBroadcast = onCreateOAuthBroadcast
                    )

                    1 -> AppDrawerScreen(
                        apps = installedApps,
                        strings = strings,
                        onLaunchApp = onLaunchApp,
                        onTogglePin = onTogglePinApp,
                        onRefresh = onRefreshApps
                    )

                    2 -> HealthCheckScreen(
                        report = preFlightReport,
                        language = config.language,
                        strings = strings,
                        onRefresh = onRefreshPreFlight,
                        onRequestMic = onRequestMic,
                        onRequestNotifications = onRequestNotifications,
                        onRequestOverlay = onRequestOverlay
                    )

                    else -> SettingsScreen(
                        config = config,
                        strings = strings,
                        onUpdateConfig = onUpdateConfig,
                        onReopenOnboarding = {
                            onUpdateConfig { it.copy(onboardingDone = false) }
                        }
                    )
                }
            }
        }
    }
}
