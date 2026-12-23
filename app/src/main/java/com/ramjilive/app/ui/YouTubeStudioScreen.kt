package com.ramjilive.app.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.ramjilive.app.data.StreamConfig
import com.ramjilive.app.ui.theme.StatusPassGreen

@Composable
fun YouTubeStudioScreen(
    config: StreamConfig,
    strings: UiStrings,
    onUpdateConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onPickThumbnail: () -> Unit,
    onCreateOAuthBroadcast: () -> Unit
) {
    var savedBanner by remember { mutableStateOf(false) }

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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(strings.studioTitle, style = MaterialTheme.typography.titleLarge)

                OutlinedTextField(
                    value = config.oauthStreamTitle,
                    onValueChange = { title ->
                        savedBanner = false
                        onUpdateConfig { it.copy(oauthStreamTitle = title) }
                    },
                    label = { Text(strings.streamTitleLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = config.oauthStreamDescription,
                    onValueChange = { desc ->
                        savedBanner = false
                        onUpdateConfig { it.copy(oauthStreamDescription = desc) }
                    },
                    label = { Text(strings.streamDescLabel) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (config.thumbnailUri.isNotBlank()) {
                        val fileName = runCatching {
                            Uri.parse(config.thumbnailUri).lastPathSegment
                        }.getOrNull() ?: config.thumbnailUri
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("✓ Thumbnail Selected", color = StatusPassGreen, style = MaterialTheme.typography.titleMedium)
                            Text(fileName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        Text(
                            "1280×720 Recommended Thumbnail (16:9)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onPickThumbnail, modifier = Modifier.weight(1f)) {
                        Text(strings.pickThumbnail)
                    }
                    OutlinedButton(
                        onClick = {
                            savedBanner = false
                            onUpdateConfig {
                                it.copy(
                                    oauthStreamTitle = "",
                                    oauthStreamDescription = "",
                                    thumbnailUri = ""
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(strings.changeTopic)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { savedBanner = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(strings.saveDetails)
                    }
                    if (config.oauthAccessToken.isNotBlank()) {
                        Button(
                            onClick = onCreateOAuthBroadcast,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.oauthCreateBroadcast)
                        }
                    }
                }

                if (savedBanner) {
                    Text(
                        "✓ Stream Title, Description & Thumbnail saved for next topic!",
                        color = StatusPassGreen,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
