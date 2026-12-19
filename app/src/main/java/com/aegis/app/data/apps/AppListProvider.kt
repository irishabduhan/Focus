package com.aegis.app.data.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

/**
 * Represents an installed app that can potentially be restricted.
 */
data class InstalledApp(
    val packageName: String,
    val appName: String,
    val icon: Drawable?,
    val isSystemApp: Boolean,
    val isEssential: Boolean
)

/**
 * Provides access to installed applications on the device.
 * Filters out essential system apps and Ekagra itself.
 */
class AppListProvider(private val context: Context) {

    companion object {
        /** Ekagra own package name - never block ourselves */
        const val EKAGRA_PACKAGE = "com.ekagra.app"

        /**
         * Essential system packages that must never be blocked.
         * Includes phone, emergency, settings, and other critical system components.
         */
        val ESSENTIAL_PACKAGES = setOf(
            // Phone and emergency
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.emergency",
            "com.android.contacts",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.samsung.android.contacts",
            // Settings
            "com.android.settings",
            "com.samsung.android.settings",
            // System UI
            "com.android.systemui",
            "com.samsung.android.systemui",
            // Launcher
            "com.android.launcher",
            "com.android.launcher3",
            "com.google.android.apps.nexuslauncher",
            "com.samsung.android.launcher",
            "com.sec.android.app.launcher",
            // Package installer
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller",
            // Permission controller
            "com.google.android.permissioncontroller",
            "com.android.permissioncontroller",
            // Essential Samsung apps
            "com.samsung.android.incallui",
            "com.samsung.android.app.telephonyui",
        )

        /**
         * Package name prefixes that indicate critical system components.
         */
        val ESSENTIAL_PREFIXES = listOf(
            "com.android.providers.",
            "com.android.inputmethod",
            "com.samsung.android.provider",
        )
    }

    /**
     * Returns all launchable apps, excluding essential system apps and Ekagra.
     */
    fun getLaunchableApps(): List<InstalledApp> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
        val apps = resolveInfos.mapNotNull { resolveInfo ->
            val appInfo = resolveInfo.activityInfo.applicationInfo
            val packageName = appInfo.packageName

            // Skip Ekagra itself
            if (packageName == EKAGRA_PACKAGE) return@mapNotNull null

            val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isEssential = isEssentialApp(packageName)

            // Skip essential system apps
            if (isEssential) return@mapNotNull null

            InstalledApp(
                packageName = packageName,
                appName = resolveInfo.loadLabel(pm).toString(),
                icon = try { pm.getApplicationIcon(packageName) } catch (_: Exception) { null },
                isSystemApp = isSystemApp,
                isEssential = false
            )
        }

        return apps
            .distinctBy { it.packageName }
            .sortedBy { it.appName.lowercase() }
    }

    /**
     * Checks if a package is an essential system app that must not be blocked.
     */
    fun isEssentialApp(packageName: String): Boolean {
        if (packageName == EKAGRA_PACKAGE) return true
        if (packageName in ESSENTIAL_PACKAGES) return true
        if (ESSENTIAL_PREFIXES.any { packageName.startsWith(it) }) return true
        return false
    }

    /**
     * Gets an app's icon by package name.
     */
    fun getAppIcon(packageName: String): Drawable? {
        return try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    /**
     * Gets an app's name by package name.
     */
    fun getAppName(packageName: String): String {
        return try {
            val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        }
    }
}
