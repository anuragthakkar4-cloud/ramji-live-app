package com.ramjilive.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ramjilive.app.R
import com.ramjilive.app.data.AppLanguage
import com.ramjilive.app.ui.theme.StatusWarnAmber

@Composable
fun LoginScreen(
    language: AppLanguage,
    strings: UiStrings,
    onLanguageChange: (AppLanguage) -> Unit,
    onLoginWithEmail: (email: String, displayName: String, isNewUser: Boolean) -> Unit,
    onGoogleOAuthSignIn: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }
    var isNewUserTab by rememberSaveable { mutableStateOf(false) }
    var errorMsg by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            OutlinedButton(
                onClick = {
                    val next = if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN
                    onLanguageChange(next)
                }
            ) {
                Text(strings.langButton)
            }
        }

        Image(
            painter = painterResource(id = R.drawable.apni_stream_logo),
            contentDescription = "Apni Stream Logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(160.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "2026 Version • Made by Anurag_visuals",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isNewUserTab) {
                        Button(onClick = { isNewUserTab = false }, modifier = Modifier.weight(1f)) {
                            Text(if (language == AppLanguage.HI) "लॉग इन" else "Sign In")
                        }
                        OutlinedButton(onClick = { isNewUserTab = true }, modifier = Modifier.weight(1f)) {
                            Text(if (language == AppLanguage.HI) "नया यूज़र" else "New User")
                        }
                    } else {
                        OutlinedButton(onClick = { isNewUserTab = false }, modifier = Modifier.weight(1f)) {
                            Text(if (language == AppLanguage.HI) "लॉग इन" else "Sign In")
                        }
                        Button(onClick = { isNewUserTab = true }, modifier = Modifier.weight(1f)) {
                            Text(if (language == AppLanguage.HI) "नया यूज़र" else "New User")
                        }
                    }
                }

                Text(
                    text = if (isNewUserTab) {
                        if (language == AppLanguage.HI) "नया अकाउंट सेटअप (YouTube / Google ईमेल)" else "New User Setup (Google / YouTube Email)"
                    } else {
                        if (language == AppLanguage.HI) "अपनी Google या YouTube ईमेल से लॉग इन करें" else "Sign in with your Google or YouTube Email"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                if (isNewUserTab) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text(if (language == AppLanguage.HI) "चैनल या आपका नाम" else "Your Name / Channel Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        errorMsg = ""
                    },
                    label = { Text(if (language == AppLanguage.HI) "Google / YouTube ईमेल" else "Google / YouTube Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg.isNotBlank()) {
                    Text(errorMsg, color = StatusWarnAmber, style = MaterialTheme.typography.bodyMedium)
                }

                Button(
                    onClick = {
                        val trimmed = email.trim()
                        if (!trimmed.contains("@") || !trimmed.contains(".")) {
                            errorMsg = if (language == AppLanguage.HI) {
                                "कृपया सही ईमेल पता दर्ज करें।"
                            } else {
                                "Please enter a valid Google or YouTube email."
                            }
                        } else {
                            val name = displayName.trim().ifBlank { trimmed.substringBefore("@") }
                            onLoginWithEmail(trimmed, name, isNewUserTab)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (isNewUserTab) {
                            if (language == AppLanguage.HI) "अकाउंट बनाएं और शुरू करें" else "Create Account & Start"
                        } else {
                            if (language == AppLanguage.HI) "लॉग इन करें" else "Continue to Apni Stream"
                        }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                OutlinedButton(
                    onClick = onGoogleOAuthSignIn,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (language == AppLanguage.HI) "Google OAuth से कनेक्ट करें" else "Connect with Google OAuth")
                }
            }
        }
    }
}
