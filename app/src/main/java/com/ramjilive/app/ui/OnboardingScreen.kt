package com.ramjilive.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ramjilive.app.data.AppLanguage
import com.ramjilive.app.data.StreamConfig
import com.ramjilive.app.data.StreamPreset

@Composable
fun OnboardingScreen(
    config: StreamConfig,
    strings: UiStrings,
    onLanguageChange: (AppLanguage) -> Unit,
    onUpdateKey: (String) -> Unit,
    onSelectPreset: (StreamPreset) -> Unit,
    onRequestMic: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestOverlay: () -> Unit,
    onComplete: () -> Unit
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    val totalSteps = 4

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${strings.appTitle} • ${step + 1}/$totalSteps",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = onComplete) {
                    Text(strings.skip)
                }
            }

            LinearProgressIndicator(
                progress = { (step + 1) / totalSteps.toFloat() },
                modifier = Modifier.fillMaxWidth()
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (step) {
                        0 -> {
                            Text(strings.onboardingWelcomeTitle, style = MaterialTheme.typography.headlineMedium)
                            Text(
                                strings.onboardingWelcomeBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(onClick = { onLanguageChange(AppLanguage.EN) }) {
                                    Text("English")
                                }
                                OutlinedButton(onClick = { onLanguageChange(AppLanguage.HI) }) {
                                    Text("हिन्दी")
                                }
                            }
                        }

                        1 -> {
                            Text(strings.onboardingPermsTitle, style = MaterialTheme.typography.headlineMedium)
                            Text(
                                strings.onboardingPermsBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(onClick = onRequestMic, modifier = Modifier.weight(1f)) {
                                    Text(strings.grantMic)
                                }
                                OutlinedButton(onClick = onRequestNotifications, modifier = Modifier.weight(1f)) {
                                    Text(strings.grantNotif)
                                }
                            }
                            OutlinedButton(
                                onClick = onRequestOverlay,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(strings.enableOverlay)
                            }
                        }

                        2 -> {
                            Text(strings.onboardingSetupTitle, style = MaterialTheme.typography.headlineMedium)
                            Text(
                                strings.onboardingSetupBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = config.youtubeStreamKey,
                                onValueChange = onUpdateKey,
                                label = { Text(strings.youtubeKeyLabel) },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onSelectPreset(StreamPreset.LEGION_FS18_PRO) }) {
                                    Text("Legion 1080p60")
                                }
                                OutlinedButton(onClick = { onSelectPreset(StreamPreset.FS18_BALANCED) }) {
                                    Text("FS 18 720p60")
                                }
                            }
                        }

                        else -> {
                            Text(strings.onboardingReadyTitle, style = MaterialTheme.typography.headlineMedium)
                            Text(
                                strings.onboardingReadyBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (step > 0) {
                OutlinedButton(onClick = { step-- }) {
                    Text(strings.back)
                }
            } else {
                Spacer(modifier = Modifier.height(1.dp))
            }

            if (step < totalSteps - 1) {
                Button(onClick = { step++ }) {
                    Text(strings.next)
                }
            } else {
                Button(onClick = onComplete) {
                    Text(strings.finishOnboarding)
                }
            }
        }
    }
}
