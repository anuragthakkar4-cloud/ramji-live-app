package com.ramjilive.app

import android.app.Application
import com.ramjilive.app.diagnostics.RamjiCrashHandler
import com.ramjilive.app.diagnostics.RedactedLogger

class RamjiLiveApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        RedactedLogger.init(this)
        RamjiCrashHandler.install(this)
        RedactedLogger.info("App", "Ramji Live App initialized (v${BuildConfig.VERSION_NAME})")
    }
}
