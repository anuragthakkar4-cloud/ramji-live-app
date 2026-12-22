package com.ramjilive.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ramjilive.app.data.AppLaunchEntry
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
    fun dashboardRendersAndTogglesHindiEnglish() {
        composeRule.setContent {
            var config by remember { mutableStateOf(StreamConfig(onboardingDone = true)) }
            RamjiLiveTheme {
                RamjiLiveAppRoot(
                    config = config,
                    telemetry = StreamTelemetry(),
                    installedApps = listOf(
                        AppLaunchEntry(
                            packageName = "com.giantssoftware.fs18.google",
                            label = "FS 18",
                            isGame = true,
                            isFs18 = true,
                            isPinned = true,
                            icon = null
                        )
                    ),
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

        composeRule.onNodeWithText("Ramji Live").assertIsDisplayed()
        composeRule.onNodeWithText("Go Live").assertIsDisplayed()

        // Toggle to Hindi
        composeRule.onNodeWithText("हिन्दी").performClick()
        composeRule.onNodeWithText("रामजी लाइव").assertIsDisplayed()
        composeRule.onNodeWithText("लाइव शुरू करें").assertIsDisplayed()

        // Switch to Apps tab and verify FS 18 pinned entry
        composeRule.onNodeWithText("ऐप्स").performClick()
        composeRule.onNodeWithText("FS 18").assertIsDisplayed()
    }
}
