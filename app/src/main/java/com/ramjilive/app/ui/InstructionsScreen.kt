package com.ramjilive.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ramjilive.app.data.AppLanguage

@Composable
fun InstructionsScreen(
    language: AppLanguage,
    strings: UiStrings
) {
    val steps = if (language == AppLanguage.HI) {
        listOf(
            "1. YouTube Studio खोलें" to "studio.youtube.com खोलें और ऊपर दाईं ओर Create (+) -> Go Live पर क्लिक करें।",
            "2. अपनी Stream Key कॉपी करें" to "Stream Settings के अंदर दिख रही Stream Key को कॉपी करें (इसे किसी के साथ शेयर न करें)।",
            "3. Apni Stream में पेस्ट करें" to "ऊपर बाईं ओर ☰ मेनू -> Live Stream में जाएं और YouTube Stream Key बॉक्स में पेस्ट करें।",
            "4. Title, Description और Thumbnail सेट करें" to "☰ मेनू -> Title & Thumbnail में जाकर नया टॉपिक, डिस्क्रिप्शन और थंबनेल कभी भी बदलें।",
            "5. Pre-Flight चेक करें और Live जाएं" to "Pre-Flight Check में सभी हरे चेक देखें, फिर Go Live दबाएं और Installed Apps से कोई भी गेम या ऐप खोलें।"
        )
    } else {
        listOf(
            "1. Open YouTube Studio" to "Go to studio.youtube.com, click Create (+) in the top-right corner, and choose Go Live.",
            "2. Copy Your Stream Key" to "Under Stream Settings, copy your Stream Key. Keep it private and never share screenshots of it.",
            "3. Paste in Apni Stream" to "Open the top-left ☰ menu -> Live Stream, select YouTube Key, and paste your Stream Key.",
            "4. Set Title, Description & Thumbnail" to "Open ☰ menu -> Title & Thumbnail anytime to add or change your topic, description, and thumbnail image.",
            "5. Check Pre-Flight & Go Live" to "Verify green checks under Pre-Flight Check, tap Go Live, then launch any installed app or game from Installed Apps."
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(strings.guideTitle, style = MaterialTheme.typography.titleLarge)
        steps.forEach { (heading, body) ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(heading, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
