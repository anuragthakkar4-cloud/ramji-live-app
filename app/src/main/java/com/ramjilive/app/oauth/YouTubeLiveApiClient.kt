package com.ramjilive.app.oauth

import com.ramjilive.app.diagnostics.RedactedLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class CreatedYouTubeBroadcast(
    val broadcastId: String,
    val streamId: String,
    val streamKey: String,
    val ingestionAddress: String,
    val thumbnailUploaded: Boolean = false
)

object YouTubeLiveApiClient {

    private const val API_BASE = "https://www.googleapis.com/youtube/v3"
    private const val UPLOAD_BASE = "https://www.googleapis.com/upload/youtube/v3"

    suspend fun createAndBindBroadcast(
        accessToken: String,
        title: String,
        description: String = "",
        privacyStatus: String = "unlisted",
        thumbnailBytes: ByteArray? = null,
        thumbnailMimeType: String = "image/jpeg"
    ): Result<CreatedYouTubeBroadcast> = withContext(Dispatchers.IO) {
        runCatching {
            val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date(System.currentTimeMillis() + 30_000L))

            val broadcastBody = JSONObject().apply {
                put("snippet", JSONObject().apply {
                    put("title", title.ifBlank { "Apni Stream Live" })
                    put("description", description)
                    put("scheduledStartTime", nowIso)
                })
                put("status", JSONObject().apply {
                    put("privacyStatus", privacyStatus)
                })
            }
            val broadcastResp = postJson(
                "$API_BASE/liveBroadcasts?part=snippet,status,contentDetails",
                accessToken,
                broadcastBody.toString()
            )
            val broadcastId = broadcastResp.getString("id")

            val streamBody = JSONObject().apply {
                put("snippet", JSONObject().apply {
                    put("title", "${title.ifBlank { "Apni Stream" }} (Ingest)")
                })
                put("cdn", JSONObject().apply {
                    put("frameRate", "60fps")
                    put("ingestionType", "rtmp")
                    put("resolution", "1080p")
                })
            }
            val streamResp = postJson(
                "$API_BASE/liveStreams?part=snippet,cdn",
                accessToken,
                streamBody.toString()
            )
            val streamId = streamResp.getString("id")
            val ingestionInfo = streamResp.getJSONObject("cdn").getJSONObject("ingestionInfo")
            val streamKey = ingestionInfo.getString("streamName")
            val ingestionAddress = ingestionInfo.getString("rtmpsIngestionAddress")

            postJson(
                "$API_BASE/liveBroadcasts/bind?id=$broadcastId&part=id,contentDetails&streamId=$streamId",
                accessToken,
                ""
            )

            var thumbOk = false
            if (thumbnailBytes != null && thumbnailBytes.isNotEmpty()) {
                thumbOk = runCatching {
                    uploadThumbnail(broadcastId, accessToken, thumbnailBytes, thumbnailMimeType)
                }.isSuccess
            }

            RedactedLogger.info("YouTubeApi", "Created broadcast $broadcastId (thumb=$thumbOk)")
            CreatedYouTubeBroadcast(
                broadcastId = broadcastId,
                streamId = streamId,
                streamKey = streamKey,
                ingestionAddress = ingestionAddress,
                thumbnailUploaded = thumbOk
            )
        }
    }

    private fun uploadThumbnail(
        videoId: String,
        accessToken: String,
        bytes: ByteArray,
        mimeType: String
    ) {
        val conn = (URL("$UPLOAD_BASE/thumbnails/set?videoId=$videoId&uploadType=media")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", mimeType)
            setRequestProperty("Content-Length", bytes.size.toString())
        }
        conn.outputStream.use { it.write(bytes) }
        if (conn.responseCode !in 200..299) {
            error("Thumbnail upload HTTP ${conn.responseCode}")
        }
    }

    private fun postJson(url: String, accessToken: String, body: String): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        if (conn.responseCode !in 200..299) {
            error("YouTube API HTTP ${conn.responseCode}")
        }
        return JSONObject(text)
    }
}
