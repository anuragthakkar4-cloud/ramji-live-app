package com.ramjilive.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ramjilive.app.data.AppLaunchEntry

@Composable
fun AppDrawerScreen(
    apps: List<AppLaunchEntry>,
    strings: UiStrings,
    onLaunchApp: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onRefresh: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var gamesOnly by rememberSaveable { mutableStateOf(false) }

    val filtered = apps.filter { entry ->
        val matchesFilter = !gamesOnly || entry.isGame
        val matchesQuery = query.isBlank() ||
            entry.label.contains(query, ignoreCase = true) ||
            entry.packageName.contains(query, ignoreCase = true)
        matchesFilter && matchesQuery
    }

    val fs18Entry = apps.firstOrNull { it.isFs18 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (fs18Entry != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(fs18Entry.label, style = MaterialTheme.typography.titleMedium)
                        Text(strings.fs18PinnedBanner, style = MaterialTheme.typography.bodyMedium)
                    }
                    Button(onClick = { onLaunchApp(fs18Entry.packageName) }) {
                        Text(strings.launchApp)
                    }
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(strings.appsSearchPlaceholder) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !gamesOnly,
                    onClick = { gamesOnly = false },
                    label = { Text("${strings.filterAll} (${apps.size})") }
                )
                FilterChip(
                    selected = gamesOnly,
                    onClick = { gamesOnly = true },
                    label = { Text("${strings.filterGames} (${apps.count { it.isGame }})") }
                )
            }
            OutlinedButton(onClick = onRefresh) {
                Text(strings.refreshApps)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.packageName }) { app ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (app.isFs18) "${app.label} ★" else app.label,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = buildString {
                                    append(app.packageName)
                                    if (app.isGame) append(" • GAME")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onTogglePin(app.packageName) }) {
                            Icon(
                                imageVector = if (app.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = "Pin",
                                tint = if (app.isPinned) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Button(onClick = { onLaunchApp(app.packageName) }) {
                            Text(strings.launchApp)
                        }
                    }
                }
            }
        }
    }
}
