package com.ramjilive.app.diagnostics

import android.content.Context
import android.os.Build
import java.io.PrintWriter
import java.io.StringWriter

class RamjiCrashHandler private constructor(
    private val previousHandler: Thread.UncaughtExceptionHandler?
) : Thread.UncaughtExceptionHandler {

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        runCatching {
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            val sanitizedTrace = RedactedLogger.redact(sw.toString())
            RedactedLogger.error(
                tag = "CrashHandler",
                message = "FATAL on ${thread.name} (API ${Build.VERSION.SDK_INT}, ${Build.MANUFACTURER} ${Build.MODEL}):\n$sanitizedTrace"
            )
        }
        previousHandler?.uncaughtException(thread, throwable)
    }

    companion object {
        fun install(context: Context) {
            RedactedLogger.init(context)
            val current = Thread.getDefaultUncaughtExceptionHandler()
            if (current !is RamjiCrashHandler) {
                Thread.setDefaultUncaughtExceptionHandler(RamjiCrashHandler(current))
            }
        }
    }
}
