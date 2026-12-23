package com.ramjilive.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ManifestComplianceTest {

    private fun readManifest(): String {
        val direct = File("src/main/AndroidManifest.xml")
        val nested = File("app/src/main/AndroidManifest.xml")
        val manifest = if (direct.exists()) direct else nested
        assertTrue("AndroidManifest.xml must exist", manifest.exists())
        return manifest.readText(Charsets.UTF_8)
    }

    @Test
    fun declaresAndroid14To16MediaProjectionAndMicrophonePermissions() {
        val xml = readManifest()
        assertTrue(xml.contains("android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION"))
        assertTrue(xml.contains("android.permission.FOREGROUND_SERVICE_MICROPHONE"))
        assertTrue(xml.contains("android:foregroundServiceType=\"mediaProjection|microphone\""))
        assertTrue(xml.contains("android:exported=\"false\""))
    }

    @Test
    fun declaresUniversalAppLauncherQueriesBlock() {
        val xml = readManifest()
        assertTrue(xml.contains("<queries>"))
        assertTrue(xml.contains("android.intent.action.MAIN"))
        assertTrue(xml.contains("android.intent.category.LAUNCHER"))
    }
}
