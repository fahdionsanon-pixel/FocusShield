package com.focusshield.app.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast

data class DetectedReadingApp(
    val packageName: String,
    val label: String,
    val isCustomOverride: Boolean
)

object ReadingRedirector {

    const val DEFAULT_LNREADER_PACKAGE = "com.rajarsheechatterjee.LNReader"

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    fun resolveTargetApp(
        context: Context,
        customPackageOverride: String? = null
    ): DetectedReadingApp? {
        val pm = context.packageManager

        val overridePkg = customPackageOverride?.trim().orEmpty()
        if (overridePkg.isNotEmpty()) {
            if (pm.getLaunchIntentForPackage(overridePkg) != null) {
                return DetectedReadingApp(
                    packageName = overridePkg,
                    label = getAppLabel(pm, overridePkg),
                    isCustomOverride = true
                )
            }
        }

        if (pm.getLaunchIntentForPackage(DEFAULT_LNREADER_PACKAGE) != null) {
            return DetectedReadingApp(
                packageName = DEFAULT_LNREADER_PACKAGE,
                label = getAppLabel(pm, DEFAULT_LNREADER_PACKAGE),
                isCustomOverride = false
            )
        }

        val installedApps = getInstalledLaunchableApps(context)
        return findMatchingReadingApp(installedApps, overridePkg)
    }

    internal fun findMatchingReadingApp(
        installedApps: List<DetectedReadingApp>,
        customPackageOverride: String? = null
    ): DetectedReadingApp? {
        val overridePkg = customPackageOverride?.trim().orEmpty()
        if (overridePkg.isNotEmpty()) {
            installedApps.firstOrNull { it.packageName == overridePkg }?.let {
                return it.copy(isCustomOverride = true)
            }
        }

        installedApps.firstOrNull { it.packageName == DEFAULT_LNREADER_PACKAGE }?.let {
            return it.copy(isCustomOverride = false)
        }

        return installedApps.firstOrNull { app ->
            app.packageName.contains("lnreader", ignoreCase = true) ||
                app.label.contains("lnreader", ignoreCase = true)
        }?.copy(isCustomOverride = false)
    }

    fun getInstalledLaunchableApps(context: Context): List<DetectedReadingApp> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                mainIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val seen = HashSet<String>()
        val results = ArrayList<DetectedReadingApp>()
        for (info in resolveInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seen.add(pkg)) continue
            val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
            results.add(
                DetectedReadingApp(
                    packageName = pkg,
                    label = label,
                    isCustomOverride = false
                )
            )
        }
        return results.sortedBy { it.label.lowercase() }
    }

    fun launchReadingApp(
        context: Context,
        customPackageOverride: String? = null,
        onFallbackHome: (() -> Unit)? = null
    ): Boolean {
        val target = resolveTargetApp(context, customPackageOverride)
        if (target != null) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(target.packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
                return try {
                    context.startActivity(launchIntent)
                    true
                } catch (_: Exception) {
                    handleNotFound(context, onFallbackHome)
                    false
                }
            }
        }

        handleNotFound(context, onFallbackHome)
        return false
    }

    private fun handleNotFound(context: Context, onFallbackHome: (() -> Unit)?) {
        mainHandler.post {
            Toast.makeText(
                context.applicationContext,
                "LNReader est introuvable. Installez l'application ou sélectionnez une appli de lecture dans les paramètres.",
                Toast.LENGTH_LONG
            ).show()
        }
        if (onFallbackHome != null) {
            onFallbackHome.invoke()
        } else {
            goHome(context)
        }
    }

    fun goHome(context: Context) {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(homeIntent)
        } catch (_: Exception) {
            // Ignore if launcher cannot be started
        }
    }

    private fun getAppLabel(pm: PackageManager, packageName: String): String {
        return try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            packageName
        }
    }
}
