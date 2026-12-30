package com.fpsthebest.app.data

import android.app.ActivityManager
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

object Booster {

    suspend fun boost(context: Context): BoostResult = withContext(Dispatchers.IO) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val before = availMb(am)

        // Best-effort request to stop recently used third-party apps.
        val recent = runCatching { GameRepository.recentlyUsedPackages(context) }.getOrDefault(emptyList())
        var requested = 0
        for (pkg in recent) {
            if (runCatching { am.killBackgroundProcesses(pkg) }.isSuccess) requested++
        }

        // Clear only our own app's cache directories.
        val cacheBytes = clearDirectory(context.cacheDir) +
            (context.externalCacheDir?.let { clearDirectory(it) } ?: 0L)

        // Nudge our own process to release unused memory.
        System.gc()
        delay(350)

        val after = availMb(am)
        BoostResult(
            freedMb = (after - before).coerceAtLeast(0),
            requestedApps = requested,
            cacheClearedBytes = cacheBytes,
            beforeAvailMb = before,
            afterAvailMb = after
        )
    }

    private fun availMb(am: ActivityManager): Long {
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.availMem / (1024L * 1024L)
    }

    private fun clearDirectory(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        val children = dir.listFiles() ?: return 0L
        for (child in children) {
            total += sizeOf(child)
            runCatching { child.deleteRecursively() }
        }
        return total
    }

    private fun sizeOf(file: File): Long =
        if (file.isDirectory) (file.listFiles()?.sumOf { sizeOf(it) } ?: 0L) else file.length()
}
