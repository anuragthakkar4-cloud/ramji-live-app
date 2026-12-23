package com.ramjilive.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ramjilive.app.data.PreFlightReport
import com.ramjilive.app.data.StreamConfig
import com.ramjilive.app.data.StreamTelemetry
import com.ramjilive.app.ui.RamjiLiveAppRoot
import com.ramjilive.app.ui.theme.RamjiLiveTheme
import org.junit.Rule
import org.junit.Test

class RamjiLiveSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun apniStreamDashboardAndDrawerWork() {
        composeRule.setContent {
            var config by remember {
                mutableStateOf(
                    StreamConfig(
                        isSignedIn = true,
                        userEmail = "creator@example.com",
                        userDisplayName = "Creator",
                        onboardingDone = true
                    )
                )
            }
            RamjiLiveTheme {
                RamjiLiveAppRoot(
                    config = config,
                    telemetry = StreamTelemetry(),
                    installedApps = emptyList(),
                    preFlightReport = PreFlightReport(emptyList()),
                    onUpdateConfig = { transform -> config = transform(config) },
                    onStartLive = {},
                    onStopLive = {},
                    onToggleMute = {},
                    onTogglePrivacyPause = {},
                    onLaunchApp = {},
                    onTogglePinApp = {},
                    onRefreshApps = {},
                    onRefreshPreFlight = {},
                    onRequestMic = {},
                    onRequestNotifications = {},
                    onRequestOverlay = {},
                    onOAuthSignIn = {},
                    onCreateOAuthBroadcast = {}
                )
            }
        }

        composeRule.onNodeWithText("Apni Stream").assertIsDisplayed()
        composeRule.onNodeWithText("Go Live").assertIsDisplayed()

        // Toggle hamburger menu drawer and open Help & Support
        composeRule.onNodeWithContentDescription("Menu").performClick()
        composeRule.onNodeWithText("Help & Support").performClick()
        composeRule.onNodeWithText("Made by Anurag_visuals").assertIsDisplayed()
    }
}
