package com.ramjilive.app.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.ramjilive.app.data.AppLaunchEntry
import com.ramjilive.app.diagnostics.RedactedLogger

class AppDrawerRepository(private val context: Context) {

    fun loadInstalledApps(pinnedPackages: Set<String>): List<AppLaunchEntry> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val entries = resolved
            .distinctBy { it.activityInfo.packageName }
            .filter { it.activityInfo.packageName != context.packageName }
            .map { info ->
                val pkg = info.activityInfo.packageName
                val appInfo = info.activityInfo.applicationInfo
                val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
                val isFs18 = isFs18App(pkg, label)
                val isGame = isGameApp(appInfo, pkg, label)
                val icon = runCatching { info.loadIcon(pm) }.getOrNull()
                AppLaunchEntry(
                    packageName = pkg,
                    label = label,
                    isGame = isGame,
                    isFs18 = isFs18,
                    isPinned = isFs18 || pkg in pinnedPackages,
                    icon = icon
                )
            }
            .sortedWith(
                compareByDescending<AppLaunchEntry> { it.isFs18 }
                    .thenByDescending { it.isPinned }
                    .thenByDescending { it.isGame }
                    .thenBy { it.label.lowercase() }
            )

        RedactedLogger.info("AppDrawer", "Loaded ${entries.size} launcher apps (${entries.count { it.isGame }} games)")
        return entries
    }

    fun launchApp(packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            RedactedLogger.info("AppDrawer", "Launched package $packageName")
            true
        }.getOrDefault(false)
    }

    fun registerPackageChangeReceiver(onChanged: () -> Unit): BroadcastReceiver {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                onChanged()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        return receiver
    }

    private fun isFs18App(packageName: String, label: String): Boolean {
        val lowerPkg = packageName.lowercase()
        val lowerLabel = label.lowercase()
        return lowerPkg == FS18_PACKAGE ||
            lowerPkg.contains("fs18") ||
            lowerLabel == "fs 18" ||
            lowerLabel.contains("farming simulator 18")
    }

    private fun isGameApp(appInfo: ApplicationInfo, packageName: String, label: String): Boolean {
        if (appInfo.category == ApplicationInfo.CATEGORY_GAME) return true
        @Suppress("DEPRECATION")
        if ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) return true
        if (isFs18App(packageName, label)) return true
        val lower = "$packageName $label".lowercase()
        return GAME_KEYWORDS.any { lower.contains(it) }
    }

    companion object {
        const val FS18_PACKAGE = "com.giantssoftware.fs18.google"
        private val GAME_KEYWORDS = listOf(
            "giantssoftware", "pubg", "bgmi", "freefire", "minecraft",
            "roblox", "asphalt", "callofduty", "supercell", "simulator"
        )
    }
}
