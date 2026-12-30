package com.fpsthebest.app.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.view.Display
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

class DeviceRepository(private val context: Context) {

    private var lastCpuTotal = -1L
    private var lastCpuIdle = -1L

    fun readSnapshot(): DeviceSnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val totalMb = mi.totalMem / MB
        val availMb = mi.availMem / MB
        val usedMb = (totalMb - availMb).coerceAtLeast(0)

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val batteryPct = runCatching {
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        }.getOrDefault(-1).coerceIn(0, 100)

        val batteryIntent = runCatching {
            ContextCompat.registerReceiver(
                context,
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }.getOrNull()

        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            ?: Int.MIN_VALUE
        val tempC = if (tempTenths != Int.MIN_VALUE && tempTenths > 0) tempTenths / 10f else Float.NaN
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val pct = if (batteryPct > 0) {
            batteryPct
        } else {
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 0
        }

        return DeviceSnapshot(
            cpuLoadPercent = readCpuLoad(),
            ramUsedMb = usedMb,
            ramTotalMb = totalMb,
            batteryPercent = pct,
            batteryTempC = tempC,
            charging = charging,
            refreshRateHz = currentRefreshRate(),
            networkLabel = networkLabel()
        )
    }

    fun readDeviceInfo(): DeviceInfo {
        val mode = currentDisplay()?.mode
        val soc = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL else Build.HARDWARE
        }.getOrNull().orEmpty().ifBlank { Build.HARDWARE }.ifBlank { "Unknown" }
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val peakHz = currentDisplay()?.supportedModes?.maxOfOrNull { it.refreshRate }
            ?: (mode?.refreshRate ?: 60f)
        return DeviceInfo(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            androidRelease = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            soc = soc,
            cores = Runtime.getRuntime().availableProcessors(),
            totalRamMb = mi.totalMem / MB,
            displayWidth = mode?.physicalWidth ?: 0,
            displayHeight = mode?.physicalHeight ?: 0,
            peakRefreshRate = peakHz
        )
    }

    fun supportedModes(): List<DisplayModeSummary> {
        val display = currentDisplay() ?: return emptyList()
        return display.supportedModes
            .map { DisplayModeSummary(it.refreshRate, it.physicalWidth, it.physicalHeight) }
            .distinctBy { Triple((it.refreshRate * 10).toInt(), it.width, it.height) }
            .sortedByDescending { it.refreshRate }
    }

    suspend fun tcpPing(host: String, timeoutMs: Int = 1200): Int? = withContext(Dispatchers.IO) {
        for (port in PING_PORTS) {
            val start = System.nanoTime()
            val ok = runCatching {
                Socket().use { socket ->
                    socket.tcpNoDelay = true
                    socket.connect(InetSocketAddress(host, port), timeoutMs)
                }
            }.isSuccess
            if (ok) {
                return@withContext ((System.nanoTime() - start) / 1_000_000L).toInt().coerceAtLeast(0)
            }
        }
        null
    }

    private fun currentDisplay(): Display? {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        return dm?.getDisplay(Display.DEFAULT_DISPLAY)
    }

    private fun currentRefreshRate(): Float = currentDisplay()?.mode?.refreshRate ?: 60f

    private fun readCpuLoad(): Float {
        val line = runCatching {
            File("/proc/stat").useLines { lines ->
                lines.firstOrNull { it.startsWith("cpu ") }
            }
        }.getOrNull()

        if (line != null) {
            val parts = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            if (parts.size >= 4) {
                val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
                val total = parts.sum()
                val prevTotal = lastCpuTotal
                val prevIdle = lastCpuIdle
                lastCpuTotal = total
                lastCpuIdle = idle
                if (prevTotal >= 0 && prevIdle >= 0) {
                    val dTotal = total - prevTotal
                    val dIdle = idle - prevIdle
                    if (dTotal > 0) {
                        return ((dTotal - dIdle).toFloat() / dTotal * 100f).coerceIn(0f, 100f)
                    }
                }
            }
        }

        val load = runCatching {
            File("/proc/loadavg").readText().trim().split(Regex("\\s+")).first().toFloat()
        }.getOrNull()
        if (load != null) {
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            return (load / cores * 100f).coerceIn(0f, 100f)
        }
        return 0f
    }

    private fun networkLabel(): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return "Unknown"
        val network = cm.activeNetwork ?: return "Offline"
        val caps = cm.getNetworkCapabilities(network) ?: return "Offline"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }
    }

    companion object {
        private const val MB = 1024L * 1024L
        private val PING_PORTS = listOf(53, 443)
    }
}
