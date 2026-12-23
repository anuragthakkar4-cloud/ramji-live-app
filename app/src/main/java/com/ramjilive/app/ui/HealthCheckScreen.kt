package com.ramjilive.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ramjilive.app.data.AppLanguage
import com.ramjilive.app.data.CheckStatus
import com.ramjilive.app.data.PreFlightReport
import com.ramjilive.app.ui.theme.LiveCrimson
import com.ramjilive.app.ui.theme.StatusPassGreen
import com.ramjilive.app.ui.theme.StatusWarnAmber

@Composable
fun HealthCheckScreen(
    report: PreFlightReport,
    language: AppLanguage,
    strings: UiStrings,
    onRefresh: () -> Unit,
    onRequestMic: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestOverlay: () -> Unit
) {
    val badgeColor = when (report.overallStatus) {
        CheckStatus.PASS -> StatusPassGreen
        CheckStatus.WARN -> StatusWarnAmber
        CheckStatus.FAIL -> LiveCrimson
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.preFlightTitle, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = report.overallStatus.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = badgeColor
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRefresh) { Text(strings.reRunCheck) }
                    OutlinedButton(onClick = onRequestMic) { Text(strings.grantMic) }
                    OutlinedButton(onClick = onRequestOverlay) { Text(strings.enableOverlay) }
                }
                OutlinedButton(onClick = onRequestNotifications) {
                    Text(strings.grantNotif)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(report.items, key = { it.id }) { item ->
                val color = when (item.status) {
                    CheckStatus.PASS -> StatusPassGreen
                    CheckStatus.WARN -> StatusWarnAmber
                    CheckStatus.FAIL -> LiveCrimson
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (language == AppLanguage.HI) item.titleHi else item.titleEn,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = item.status.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = color
                            )
                        }
                        Text(
                            text = if (language == AppLanguage.HI) item.detailHi else item.detailEn,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
