package com.fpsthebest.app.data

import androidx.compose.ui.graphics.ImageBitmap

enum class CrosshairShape(val label: String) {
    CROSS("Cross"),
    DOT("Dot"),
    RING("Ring"),
    TRIPLE("Triple")
}

data class CrosshairConfig(
    val shape: CrosshairShape = CrosshairShape.CROSS,
    val color: Int = 0xFFB8FF2C.toInt(),
    val sizeDp: Int = 10,
    val gapDp: Int = 4,
    val thicknessDp: Int = 2,
    val alpha: Float = 0.9f,
    val outline: Boolean = true,
    val offsetXDp: Int = 0,
    val offsetYDp: Int = 0
)

enum class GameProfile(val label: String, val summary: String, val refreshMs: Long) {
    PERFORMANCE("Performance", "Fast HUD refresh · 0.5 s", 500L),
    BALANCED("Balanced", "Standard HUD refresh · 1 s", 1000L),
    BATTERY("Battery", "Relaxed HUD refresh · 3 s", 3000L);

    companion object {
        fun fromKey(key: String?): GameProfile = values().firstOrNull { it.name == key } ?: BALANCED
    }
}

data class GameApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?
)

data class DeviceSnapshot(
    val cpuLoadPercent: Float,
    val ramUsedMb: Long,
    val ramTotalMb: Long,
    val batteryPercent: Int,
    val batteryTempC: Float,
    val charging: Boolean,
    val refreshRateHz: Float,
    val networkLabel: String
) {
    val ramUsedPercent: Float
        get() = if (ramTotalMb > 0) (ramUsedMb.toFloat() / ramTotalMb * 100f) else 0f
    val ramAvailMb: Long
        get() = (ramTotalMb - ramUsedMb).coerceAtLeast(0)
}

data class DeviceInfo(
    val manufacturer: String,
    val model: String,
    val androidRelease: String,
    val sdkInt: Int,
    val soc: String,
    val cores: Int,
    val totalRamMb: Long,
    val displayWidth: Int,
    val displayHeight: Int,
    val peakRefreshRate: Float
)

data class DisplayModeSummary(
    val refreshRate: Float,
    val width: Int,
    val height: Int
)

data class BoostResult(
    val freedMb: Long,
    val requestedApps: Int,
    val cacheClearedBytes: Long,
    val beforeAvailMb: Long,
    val afterAvailMb: Long,
    val timestamp: Long = System.currentTimeMillis()
)

data class PermissionSnapshot(
    val overlay: Boolean,
    val usage: Boolean,
    val notifications: Boolean,
    val batteryOptimizationIgnored: Boolean
)
