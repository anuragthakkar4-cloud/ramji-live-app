package com.ramjilive.app.diagnostics

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

object RedactedLogger {

    private const val MAX_LOG_FILE_BYTES = 256 * 1024L
    private const val MAX_MEMORY_ENTRIES = 200
    private val memoryEntries = CopyOnWriteArrayList<String>()
    private var logFile: File? = null

    private val streamPathRegex = Regex("""(rtmps?://[^/\s]+/[^/\s]+/)([^\s?]+)""", RegexOption.IGNORE_CASE)
    private val querySecretRegex = Regex("""([?&](?:key|token|access_token|secret|auth)=)([^&\s]+)""", RegexOption.IGNORE_CASE)
    private val bearerRegex = Regex("""(Bearer\s+)([A-Za-z0-9._\-]+)""", RegexOption.IGNORE_CASE)
    private val ytKeyRegex = Regex("""\b([a-z0-9]{4}-[a-z0-9]{4}-[a-z0-9]{4}-[a-z0-9]{4}(?:-[a-z0-9]{4})?)\b""", RegexOption.IGNORE_CASE)

    fun init(context: Context) {
        val dir = File(context.applicationContext.filesDir, "logs")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        logFile = File(dir, "ramji_live_logs.txt")
    }

    fun redact(raw: String): String {
        var sanitized = streamPathRegex.replace(raw) { match ->
            "${match.groupValues[1]}[REDACTED_KEY]"
        }
        sanitized = querySecretRegex.replace(sanitized) { match ->
            "${match.groupValues[1]}[REDACTED]"
        }
        sanitized = bearerRegex.replace(sanitized) { match ->
            "${match.groupValues[1]}[REDACTED_TOKEN]"
        }
        sanitized = ytKeyRegex.replace(sanitized, "[REDACTED_STREAM_KEY]")
        return sanitized
    }

    fun info(tag: String, message: String) {
        write("I", tag, message)
    }

    fun warn(tag: String, message: String) {
        write("W", tag, message)
    }

    fun error(tag: String, message: String, throwable: Throwable? = null) {
        val details = if (throwable != null) {
            "$message | ${throwable.javaClass.simpleName}: ${throwable.message ?: "no message"}"
        } else {
            message
        }
        write("E", tag, details)
    }

    fun getRecentLogs(): List<String> = memoryEntries.toList()

    fun readPersistedLogs(): String {
        val file = logFile ?: return memoryEntries.joinToString("\n")
        return runCatching {
            if (file.exists()) file.readText(Charsets.UTF_8) else memoryEntries.joinToString("\n")
        }.getOrElse { memoryEntries.joinToString("\n") }
    }

    fun clearLogs() {
        memoryEntries.clear()
        runCatching { logFile?.writeText("", Charsets.UTF_8) }
    }

    private fun write(level: String, tag: String, rawMessage: String) {
        val safeMessage = redact(rawMessage)
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        val line = "$timestamp [$level/$tag] $safeMessage"

        runCatching {
            when (level) {
                "E" -> Log.e("RamjiLive/$tag", safeMessage)
                "W" -> Log.w("RamjiLive/$tag", safeMessage)
                else -> Log.i("RamjiLive/$tag", safeMessage)
            }
        }

        memoryEntries.add(line)
        while (memoryEntries.size > MAX_MEMORY_ENTRIES) {
            memoryEntries.removeAt(0)
        }

        val file = logFile ?: return
        synchronized(this) {
            runCatching {
                if (file.exists() && file.length() > MAX_LOG_FILE_BYTES) {
                    val tail = file.readLines(Charsets.UTF_8).takeLast(120).joinToString("\n")
                    file.writeText(tail + "\n", Charsets.UTF_8)
                }
                file.appendText(line + "\n", Charsets.UTF_8)
            }
        }
    }
}
