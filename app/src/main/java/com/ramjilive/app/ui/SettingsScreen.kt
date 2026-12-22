package com.ramjilive.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.ramjilive.app.data.StreamConfig
import com.ramjilive.app.diagnostics.RedactedLogger

@Composable
fun SettingsScreen(
    config: StreamConfig,
    strings: UiStrings,
    onUpdateConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onReopenOnboarding: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var logSnapshot by remember { mutableStateOf(RedactedLogger.readPersistedLogs()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.settingsTitle, style = MaterialTheme.typography.titleLarge)

                SettingToggleRow(
                    label = strings.settingAbr,
                    checked = config.adaptiveBitrateEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(adaptiveBitrateEnabled = v) } }
                )
                SettingToggleRow(
                    label = strings.settingReconnect,
                    checked = config.autoReconnectEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(autoReconnectEnabled = v) } }
                )
                SettingToggleRow(
                    label = strings.settingBubble,
                    checked = config.floatingBubbleEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(floatingBubbleEnabled = v) } }
                )
                SettingToggleRow(
                    label = strings.settingLandscape,
                    checked = config.forceLandscapeGaming,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(forceLandscapeGaming = v) } }
                )

                OutlinedButton(
                    onClick = onReopenOnboarding,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.reopenOnboarding)
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.logsTitle, style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        logSnapshot = RedactedLogger.readPersistedLogs()
                        clipboard.setText(AnnotatedString(logSnapshot))
                    }) {
                        Text(strings.copyLogs)
                    }
                    OutlinedButton(onClick = {
                        RedactedLogger.clearLogs()
                        logSnapshot = ""
                    }) {
                        Text(strings.clearLogs)
                    }
                }
                Text(
                    text = logSnapshot.ifBlank { "No diagnostic entries yet." }.takeLast(1800),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
