package com.ramjilive.app.diagnostics

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.ramjilive.app.data.AudioInputMode
import com.ramjilive.app.data.CheckStatus
import com.ramjilive.app.data.PreFlightCheckItem
import com.ramjilive.app.data.PreFlightReport
import com.ramjilive.app.data.StreamConfig
import com.ramjilive.app.streaming.StreamUrlValidator

enum class NetworkTransport {
    WIFI,
    ETHERNET,
    CELLULAR,
    NONE
}

data class PreFlightInput(
    val config: StreamConfig,
    val transport: NetworkTransport,
    val estimatedUpstreamKbps: Int,
    val hasRecordAudioPermission: Boolean,
    val hasNotificationPermission: Boolean,
    val hasOverlayPermission: Boolean,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val sdkInt: Int
)

object PreFlightChecker {

    fun collectInput(context: Context, config: StreamConfig): PreFlightInput {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }

        val transport = when {
            caps == null -> NetworkTransport.NONE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkTransport.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransport.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransport.CELLULAR
            else -> NetworkTransport.NONE
        }

        val upstreamKbps = caps?.linkUpstreamBandwidthKbps ?: 0
        val hasAudio = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val hasOverlay = Settings.canDrawOverlays(context)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 50) ?: 50
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (scale > 0) (level * 100) / scale else 50
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        return PreFlightInput(
            config = config,
            transport = transport,
            estimatedUpstreamKbps = upstreamKbps,
            hasRecordAudioPermission = hasAudio,
            hasNotificationPermission = hasNotif,
            hasOverlayPermission = hasOverlay,
            batteryPercent = pct,
            isCharging = charging,
            sdkInt = Build.VERSION.SDK_INT
        )
    }

    fun evaluate(input: PreFlightInput): PreFlightReport {
        val items = mutableListOf<PreFlightCheckItem>()

        // 1. Stream destination validation
        val endpointResult = StreamUrlValidator.resolveEndpoint(input.config)
        items += if (endpointResult.isValid) {
            PreFlightCheckItem(
                id = "endpoint",
                titleEn = "Stream Destination",
                titleHi = "स्ट्रीम गंतव्य",
                detailEn = "Valid target: ${endpointResult.redactedUrl}",
                detailHi = "सही गंतव्य: ${endpointResult.redactedUrl}",
                status = CheckStatus.PASS
            )
        } else {
            PreFlightCheckItem(
                id = "endpoint",
                titleEn = "Stream Destination",
                titleHi = "स्ट्रीम गंतव्य",
                detailEn = endpointResult.errorMessage ?: "Invalid stream key or RTMP URL",
                detailHi = endpointResult.errorMessage ?: "अमान्य स्ट्रीम की या RTMP URL",
                status = CheckStatus.FAIL
            )
        }

        // 2. Network transport & upload headroom
        val requiredKbps = (input.config.preset.videoBitrateBps + input.config.preset.audioBitrateBps) / 1000
        items += when {
            input.transport == NetworkTransport.NONE -> PreFlightCheckItem(
                id = "network",
                titleEn = "Network Connection",
                titleHi = "नेटवर्क कनेक्शन",
                detailEn = "Offline — connect to Wi-Fi, Ethernet, or 5G before going live.",
                detailHi = "ऑफ़लाइन — लाइव जाने से पहले Wi-Fi, Ethernet या 5G से जुड़ें।",
                status = CheckStatus.FAIL
            )
            input.estimatedUpstreamKbps in 1 until requiredKbps -> PreFlightCheckItem(
                id = "network",
                titleEn = "Network Connection",
                titleHi = "नेटवर्क कनेक्शन",
                detailEn = "${input.transport.name} upload (${input.estimatedUpstreamKbps} kbps) is below preset target ($requiredKbps kbps). Adaptive bitrate will scale down.",
                detailHi = "${input.transport.name} अपलोड (${input.estimatedUpstreamKbps} kbps) प्रीसेट लक्ष्य ($requiredKbps kbps) से कम है। ABR बिटरेट समायोजित करेगा।",
                status = CheckStatus.WARN
            )
            input.transport == NetworkTransport.CELLULAR -> PreFlightCheckItem(
                id = "network",
                titleEn = "Network Connection",
                titleHi = "नेटवर्क कनेक्शन",
                detailEn = "Cellular active. Wi-Fi is recommended for 1080p60 FS 18 streams.",
                detailHi = "मोबाइल डेटा सक्रिय है। 1080p60 FS 18 स्ट्रीम के लिए Wi-Fi बेहतर है।",
                status = CheckStatus.WARN
            )
            else -> PreFlightCheckItem(
                id = "network",
                titleEn = "Network Connection",
                titleHi = "नेटवर्क कनेक्शन",
                detailEn = "${input.transport.name} ready for ${requiredKbps} kbps target.",
                detailHi = "${input.transport.name} ${requiredKbps} kbps लक्ष्य के लिए तैयार है।",
                status = CheckStatus.PASS
            )
        }

        // 3. Microphone / Audio permission
        val needsMic = input.config.audioMode != AudioInputMode.INTERNAL_GAME_ONLY
        items += when {
            input.hasRecordAudioPermission -> PreFlightCheckItem(
                id = "audio",
                titleEn = "Audio Capture",
                titleHi = "ऑडियो कैप्चर",
                detailEn = "Microphone permission granted (${input.config.audioMode.name}).",
                detailHi = "माइक्रोफ़ोन अनुमति मिली हुई है (${input.config.audioMode.name})।",
                status = CheckStatus.PASS
            )
            needsMic -> PreFlightCheckItem(
                id = "audio",
                titleEn = "Audio Capture",
                titleHi = "ऑडियो कैप्चर",
                detailEn = "RECORD_AUDIO permission required for selected audio mode.",
                detailHi = "चुने गए ऑडियो मोड के लिए RECORD_AUDIO अनुमति आवश्यक है।",
                status = CheckStatus.FAIL
            )
            else -> PreFlightCheckItem(
                id = "audio",
                titleEn = "Audio Capture",
                titleHi = "ऑडियो कैप्चर",
                detailEn = "Internal game audio only (mic disabled).",
                detailHi = "केवल आंतरिक गेम ऑडियो (माइक बंद)।",
                status = CheckStatus.PASS
            )
        }

        // 4. Notification permission (Android 13+)
        items += if (input.hasNotificationPermission || input.sdkInt < 33) {
            PreFlightCheckItem(
                id = "notifications",
                titleEn = "Live Notification",
                titleHi = "लाइव सूचना",
                detailEn = "Foreground live notification enabled.",
                detailHi = "फ़ोरग्राउंड लाइव सूचना सक्षम है।",
                status = CheckStatus.PASS
            )
        } else {
            PreFlightCheckItem(
                id = "notifications",
                titleEn = "Live Notification",
                titleHi = "लाइव सूचना",
                detailEn = "Grant POST_NOTIFICATIONS so you can see live status in the shade.",
                detailHi = "स्टेटस बार में लाइव स्थिति देखने के लिए POST_NOTIFICATIONS अनुमति दें।",
                status = CheckStatus.WARN
            )
        }

        // 5. Floating Bubble overlay permission
        items += if (!input.config.floatingBubbleEnabled || input.hasOverlayPermission) {
            PreFlightCheckItem(
                id = "overlay",
                titleEn = "Floating Bubble Controller",
                titleHi = "फ्लोटिंग बबल कंट्रोलर",
                detailEn = if (input.config.floatingBubbleEnabled) {
                    "Overlay permission granted."
                } else {
                    "Floating bubble disabled in settings."
                },
                detailHi = if (input.config.floatingBubbleEnabled) {
                    "ओवरले अनुमति मिली हुई है।"
                } else {
                    "सेटिंग्स में फ्लोटिंग बबल बंद है।"
                },
                status = CheckStatus.PASS
            )
        } else {
            PreFlightCheckItem(
                id = "overlay",
                titleEn = "Floating Bubble Controller",
                titleHi = "फ्लोटिंग बबल कंट्रोलर",
                detailEn = "Enable 'Display over other apps' to control stream over FS 18.",
                detailHi = "FS 18 के ऊपर स्ट्रीम नियंत्रित करने के लिए 'Display over other apps' चालू करें।",
                status = CheckStatus.WARN
            )
        }

        // 6. Battery & thermal readiness
        items += when {
            input.batteryPercent < 15 && !input.isCharging -> PreFlightCheckItem(
                id = "battery",
                titleEn = "Battery & Power",
                titleHi = "बैटरी और पावर",
                detailEn = "Battery is ${input.batteryPercent}% and unplugged. Connect charger for stable 60 fps.",
                detailHi = "बैटरी ${input.batteryPercent}% है और चार्जर जुड़ा नहीं है। स्थिर 60 fps के लिए चार्जर जोड़ें।",
                status = CheckStatus.WARN
            )
            else -> PreFlightCheckItem(
                id = "battery",
                titleEn = "Battery & Power",
                titleHi = "बैटरी और पावर",
                detailEn = "Battery ${input.batteryPercent}% (${if (input.isCharging) "charging" else "on battery"}).",
                detailHi = "बैटरी ${input.batteryPercent}% (${if (input.isCharging) "चार्ज हो रहा है" else "बैटरी पर"})।",
                status = CheckStatus.PASS
            )
        }

        return PreFlightReport(items)
    }
}
