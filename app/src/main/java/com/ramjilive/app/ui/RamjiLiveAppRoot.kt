package com.ramjilive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ramjilive.app.data.AppLanguage
import com.ramjilive.app.data.AppLaunchEntry
import com.ramjilive.app.data.PreFlightReport
import com.ramjilive.app.data.StreamConfig
import com.ramjilive.app.data.StreamTelemetry
import com.ramjilive.app.ui.theme.AmberAccent
import com.ramjilive.app.ui.theme.SaffronDark
import com.ramjilive.app.ui.theme.SaffronPrimary
import kotlinx.coroutines.launch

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
    onCreateOAuthBroadcast: () -> Unit,
    onPickThumbnail: () -> Unit = {},
    onCallSupport: () -> Unit = {},
    onEmailSupport: () -> Unit = {}
) {
    val strings = stringsFor(config.language)

    // Gate for new / signed-out users
    if (!config.isSignedIn) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            Box(modifier = Modifier.padding(padding)) {
                LoginScreen(
                    language = config.language,
                    strings = strings,
                    onLanguageChange = { lang -> onUpdateConfig { it.copy(language = lang) } },
                    onLoginWithEmail = { email, displayName, isNewUser ->
                        onUpdateConfig {
                            it.copy(
                                isSignedIn = true,
                                userEmail = email,
                                userDisplayName = displayName,
                                isNewUserAccount = isNewUser,
                                onboardingDone = if (isNewUser) false else true
                            )
                        }
                    },
                    onGoogleOAuthSignIn = onOAuthSignIn
                )
            }
        }
        return
    }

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

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showProfileDialog by remember { mutableStateOf(false) }

    val avatarLetter = config.userEmail.trim().firstOrNull()?.uppercaseChar()?.toString()
        ?: config.userDisplayName.trim().firstOrNull()?.uppercaseChar()?.toString()
        ?: "A"

    val navItems = listOf(
        Triple(strings.navStream, Icons.Filled.LiveTv, 0),
        Triple(strings.navStudio, Icons.Filled.Edit, 1),
        Triple(strings.navApps, Icons.Filled.Apps, 2),
        Triple(strings.navGuide, Icons.Filled.MenuBook, 3),
        Triple(strings.navHealth, Icons.Filled.CheckCircle, 4),
        Triple(strings.navSettings, Icons.Filled.Settings, 5),
        Triple(strings.navHelp, Icons.Filled.Help, 6)
    )

    if (showProfileDialog) {
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text(strings.profileTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        EmailAvatarBadge(letter = avatarLetter, onClick = {})
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = config.userDisplayName.ifBlank { "Creator" },
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = config.userEmail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = if (config.isNewUserAccount) strings.newUserBadge else strings.returningUserBadge,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "Apni Stream • 2026 Version (v2.0.0)\nMade by Anurag_visuals",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showProfileDialog = false
                        onUpdateConfig {
                            it.copy(
                                isSignedIn = false,
                                oauthAccessToken = ""
                            )
                        }
                    }
                ) {
                    Text(strings.signOut, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.appTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(onClick = { scope.launch { drawerState.close() } }) {
                            Icon(Icons.Filled.Menu, contentDescription = "Close Menu")
                        }
                    }
                    Text(
                        text = "2026 Version • Anurag_visuals",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(modifier = Modifier.height(8.dp))

                navItems.forEach { (label, icon, index) ->
                    NavigationDrawerItem(
                        label = { Text(label) },
                        icon = { Icon(icon, contentDescription = label) },
                        selected = selectedTab == index,
                        onClick = {
                            selectedTab = index
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 6.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        if (drawerState.isOpen) drawerState.close() else drawerState.open()
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Menu, contentDescription = "Menu")
                            }
                            EmailAvatarBadge(
                                letter = avatarLetter,
                                onClick = { showProfileDialog = true }
                            )
                        }
                    },
                    title = {
                        Text(
                            text = strings.appTitle,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 10.dp)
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
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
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

                    1 -> YouTubeStudioScreen(
                        config = config,
                        strings = strings,
                        onUpdateConfig = onUpdateConfig,
                        onPickThumbnail = onPickThumbnail,
                        onCreateOAuthBroadcast = onCreateOAuthBroadcast
                    )

                    2 -> AppDrawerScreen(
                        apps = installedApps,
                        strings = strings,
                        onLaunchApp = onLaunchApp,
                        onTogglePin = onTogglePinApp,
                        onRefresh = onRefreshApps
                    )

                    3 -> InstructionsScreen(
                        language = config.language,
                        strings = strings
                    )

                    4 -> HealthCheckScreen(
                        report = preFlightReport,
                        language = config.language,
                        strings = strings,
                        onRefresh = onRefreshPreFlight,
                        onRequestMic = onRequestMic,
                        onRequestNotifications = onRequestNotifications,
                        onRequestOverlay = onRequestOverlay
                    )

                    5 -> SettingsScreen(
                        config = config,
                        strings = strings,
                        onUpdateConfig = onUpdateConfig,
                        onReopenOnboarding = {
                            onUpdateConfig { it.copy(onboardingDone = false) }
                        }
                    )

                    else -> HelpScreen(
                        strings = strings,
                        onCallSupport = onCallSupport,
                        onEmailSupport = onEmailSupport
                    )
                }
            }
        }
    }
}

@Composable
private fun EmailAvatarBadge(
    letter: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(SaffronPrimary, SaffronDark, AmberAccent)))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelLarge
        )
    }
}
