package com.ramjilive.app.oauth

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.browser.customtabs.CustomTabsIntent
import com.ramjilive.app.BuildConfig
import com.ramjilive.app.diagnostics.RedactedLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

data class OAuthTokenResult(
    val accessToken: String,
    val expiresInSeconds: Long
)

object YouTubeOAuthManager {

    private const val AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth"
    private const val TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token"
    private const val SCOPE = "https://www.googleapis.com/auth/youtube"

    @Volatile
    private var pendingCodeVerifier: String? = null

    fun isConfigured(): Boolean = BuildConfig.YOUTUBE_OAUTH_CLIENT_ID.isNotBlank()

    fun launchSignIn(context: Context): Boolean {
        if (!isConfigured()) return false
        val verifier = generateCodeVerifier()
        pendingCodeVerifier = verifier
        val challenge = sha256Base64Url(verifier)

        val authUri = Uri.parse(AUTH_ENDPOINT).buildUpon()
            .appendQueryParameter("client_id", BuildConfig.YOUTUBE_OAUTH_CLIENT_ID)
            .appendQueryParameter("redirect_uri", BuildConfig.YOUTUBE_OAUTH_REDIRECT_URI)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", SCOPE)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("access_type", "offline")
            .build()

        val customTabs = CustomTabsIntent.Builder().build()
        customTabs.launchUrl(context, authUri)
        RedactedLogger.info("YouTubeOAuth", "Launched PKCE sign-in browser flow")
        return true
    }

    suspend fun handleRedirectUri(uri: Uri): Result<OAuthTokenResult> = withContext(Dispatchers.IO) {
        val code = uri.getQueryParameter("code")
        val error = uri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("OAuth denied: $error"))
        }
        if (code.isNullOrBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Missing authorization code"))
        }
        val verifier = pendingCodeVerifier
            ?: return@withContext Result.failure(IllegalStateException("Missing PKCE verifier"))

        runCatching {
            val conn = (URL(TOKEN_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }

            val body = listOf(
                "client_id" to BuildConfig.YOUTUBE_OAUTH_CLIENT_ID,
                "redirect_uri" to BuildConfig.YOUTUBE_OAUTH_REDIRECT_URI,
                "grant_type" to "authorization_code",
                "code" to code,
                "code_verifier" to verifier
            ).joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
            val responseText = (if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream)
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (conn.responseCode !in 200..299) {
                error("Token exchange HTTP ${conn.responseCode}")
            }

            val json = JSONObject(responseText)
            val accessToken = json.getString("access_token")
            val expiresIn = json.optLong("expires_in", 3600L)
            pendingCodeVerifier = null
            OAuthTokenResult(accessToken = accessToken, expiresInSeconds = expiresIn)
        }
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    private fun sha256Base64Url(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }
}
