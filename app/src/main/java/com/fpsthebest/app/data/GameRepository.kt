package com.fpsthebest.app.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Process
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

object GameRepository {

    fun loadGames(context: Context): List<GameApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching { pm.queryIntentActivities(intent, 0) }.getOrDefault(emptyList())
        val seen = HashSet<String>()
        val result = ArrayList<GameApp>()
        for (ri in resolved) {
            val ai = ri.activityInfo?.applicationInfo ?: continue
            if (ai.category != ApplicationInfo.CATEGORY_GAME) continue
            val pkg = ai.packageName
            if (pkg == context.packageName || !seen.add(pkg)) continue
            val label = runCatching { ai.loadLabel(pm).toString() }.getOrDefault(pkg)
            val icon = runCatching {
                ai.loadIcon(pm).toBitmap(96, 96, Bitmap.Config.ARGB_8888).asImageBitmap()
            }.getOrNull()
            result.add(GameApp(pkg, label, icon))
        }
        return result.sortedBy { it.label.lowercase() }
    }

    fun loadGamePackages(context: Context): Set<String> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching { pm.queryIntentActivities(intent, 0) }.getOrDefault(emptyList())
        val result = HashSet<String>()
        for (ri in resolved) {
            val ai = ri.activityInfo?.applicationInfo ?: continue
            if (ai.category == ApplicationInfo.CATEGORY_GAME && ai.packageName != context.packageName) {
                result.add(ai.packageName)
            }
        }
        return result
    }

    fun launchGame(context: Context, pkg: String): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(launch) }.isSuccess
    }

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        if (mode == AppOpsManager.MODE_ALLOWED) return true
        if (mode == AppOpsManager.MODE_DEFAULT) {
            return context.checkCallingOrSelfPermission(PackageManager.PERMISSION_GRANTED.let {
                android.Manifest.permission.PACKAGE_USAGE_STATS
            }).let { it == PackageManager.PERMISSION_GRANTED }
        }
        return false
    }

    fun foregroundPackage(context: Context): String? {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return null
        val now = System.currentTimeMillis()
        val events = runCatching { usm.queryEvents(now - 15_000L, now) }.getOrNull() ?: return null
        val event = UsageEvents.Event()
        var lastPkg: String? = null
        var lastStamp = 0L
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED && event.timeStamp >= lastStamp) {
                lastStamp = event.timeStamp
                lastPkg = event.packageName
            }
        }
        return lastPkg
    }

    fun recentlyUsedPackages(context: Context, windowMs: Long = 15 * 60_000L): List<String> {
        if (!hasUsageAccess(context)) return emptyList()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyList()
        val now = System.currentTimeMillis()
        val stats = runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - windowMs, now)
        }.getOrNull() ?: return emptyList()
        val pm = context.packageManager
        return stats.asSequence()
            .filter { now - it.lastTimeUsed <= windowMs }
            .map { it.packageName }
            .distinct()
            .filter { it != context.packageName }
            .filter { pkg ->
                val ai = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: return@filter false
                (ai.flags and ApplicationInfo.FLAG_SYSTEM) == 0
            }
            .toList()
    }
}
