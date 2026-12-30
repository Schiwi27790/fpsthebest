package com.fpsthebest.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fpsthebest.app.ui.AppViewModel
import com.fpsthebest.app.ui.components.GameZButton
import com.fpsthebest.app.ui.components.GameZCard
import com.fpsthebest.app.ui.components.InfoRow
import com.fpsthebest.app.ui.components.SectionLabel
import com.fpsthebest.app.ui.components.StatTile
import com.fpsthebest.app.ui.theme.Accent
import com.fpsthebest.app.ui.theme.Gray
import com.fpsthebest.app.ui.theme.Warning
import com.fpsthebest.app.ui.theme.White
import com.fpsthebest.app.ui.theme.Cyan
import java.util.Locale

@Composable
fun ToolsScreen(
    vm: AppViewModel,
    revision: Int
) {
    val snapshot by vm.snapshot.collectAsState()
    val deviceInfo by vm.deviceInfo.collectAsState()
    val pingResults by vm.pingResults.collectAsState()
    val pingingHosts by vm.pingingHosts.collectAsState()

    val snapshotValue = snapshot
    val deviceInfoValue = deviceInfo
    val pingResultsValue = pingResults
    val pingingHostsValue = pingingHosts

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Text(
            text = "TOOLS",
            style = MaterialTheme.typography.headlineMedium,
            color = White,
            fontWeight = FontWeight.Black,
            modifier = Modifier.fillMaxWidth()
        )

        // Quick Boost
        GameZCard(borderColor = Accent) {
            SectionLabel("QUICK ACTIONS")
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GameZButton(
                    text = "BOOST NOW",
                    onClick = { vm.boostNow() },
                    modifier = Modifier.weight(1f),
                    accent = Accent
                )
                GameZButton(
                    text = "PING TEST",
                    onClick = { vm.ping(listOf("1.1.1.1", "8.8.8.8", "google.com")) },
                    modifier = Modifier.weight(1f),
                    accent = Cyan,
                    filled = false
                )
            }
        }

        // Device Info
        GameZCard {
            SectionLabel("DEVICE INFO")
            Spacer(Modifier.height(8.dp))
            deviceInfoValue?.let { info ->
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Model", style = MaterialTheme.typography.bodyMedium, color = Gray)
                        Text(text = "${info.manufacturer} ${info.model}", style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Android", style = MaterialTheme.typography.bodyMedium, color = Gray)
                        Text(text = "${info.androidRelease} (API ${info.sdkInt})", style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "SoC", style = MaterialTheme.typography.bodyMedium, color = Gray)
                        Text(text = info.soc, style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "CPU Cores", style = MaterialTheme.typography.bodyMedium, color = Gray)
                        Text(text = "${info.cores}", style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "RAM", style = MaterialTheme.typography.bodyMedium, color = Gray)
                        Text(text = "${info.totalRamMb / 1024} GB", style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Display", style = MaterialTheme.typography.bodyMedium, color = Gray)
                        Text(text = "${info.displayWidth}×${info.displayHeight} @ ${info.peakRefreshRate.toInt()} Hz", style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Supported Modes", style = MaterialTheme.typography.bodyMedium, color = Gray)
                        Text(text = vm.displayModes.value.joinToString(", ") { "${it.refreshRate.toInt()}Hz ${it.width}×${it.height}" }, style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Live Stats
        GameZCard {
            SectionLabel("LIVE STATS")
            Spacer(Modifier.height(8.dp))
            snapshotValue?.let { s ->
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(
                            label = "RAM",
                            value = String.format(Locale.US, "%.1f / %.1f GB", s.ramUsedMb / 1024f, s.ramTotalMb / 1024f),
                            caption = String.format(Locale.US, "%.0f%% used", s.ramUsedPercent),
                            modifier = Modifier.weight(1f, fill = true)
                        )
                        StatTile(
                            label = "CPU",
                            value = String.format(Locale.US, "%.0f%%", s.cpuLoadPercent),
                            caption = "Load",
                            modifier = Modifier.weight(1f, fill = true)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(
                            label = "Battery",
                            value = "${s.batteryPercent}%${if (s.charging) " ⚡" else ""}",
                            caption = if (s.batteryTempC.isNaN()) null else String.format(Locale.US, "%.1f°C", s.batteryTempC),
                            modifier = Modifier.weight(1f, fill = true)
                        )
                        StatTile(
                            label = "Network",
                            value = s.networkLabel,
                            caption = "Connected",
                            modifier = Modifier.weight(1f, fill = true)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(
                            label = "Refresh Rate",
                            value = String.format(Locale.US, "%.0f Hz", s.refreshRateHz),
                            caption = "Current",
                            modifier = Modifier.weight(1f, fill = true)
                        )
                        StatTile(
                            label = "Overlay",
                            value = if (vm.prefs.overlayRunning) "ACTIVE" else "OFF",
                            caption = "FGS Service",
                            modifier = Modifier.weight(1f, fill = true)
                        )
                    }
                }
            }
        }

        // Network Tools
        GameZCard {
            SectionLabel("NETWORK TOOLS")
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf("1.1.1.1", "8.8.8.8", "google.com").forEach { host ->
                    val ms = pingResultsValue[host]
                    val pinging = host in pingingHostsValue
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = host, style = MaterialTheme.typography.labelSmall, color = Gray)
                        Spacer(Modifier.height(4.dp))
                        if (pinging) {
                            androidx.compose.material3.CircularProgressIndicator(
                                color = Accent,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            Text(
                                text = ms?.let { "$it ms" } ?: "--",
                                style = MaterialTheme.typography.titleMedium,
                                color = com.fpsthebest.app.ui.components.pingColor(ms)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            GameZButton(
                text = "RUN PING TEST",
                onClick = { vm.ping(listOf("1.1.1.1", "8.8.8.8", "google.com")) },
                enabled = pingingHostsValue.isEmpty(),
                accent = Accent
            )
        }

        // Storage
        GameZCard {
            SectionLabel("STORAGE")
            Spacer(Modifier.height(8.dp))
            val context = androidx.compose.ui.platform.LocalContext.current
            val cacheDir = context.cacheDir
            val extCacheDir = context.externalCacheDir
            val cacheSize = cacheDir?.let { getDirSize(it) } ?: 0L
            val extCacheSize = extCacheDir?.let { getDirSize(it) } ?: 0L
            val totalCache = cacheSize + extCacheSize
            
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "App Cache", style = MaterialTheme.typography.bodyMedium, color = Gray)
                Text(text = formatBytes(totalCache), style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.SemiBold)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Internal Cache", style = MaterialTheme.typography.bodyMedium, color = Gray)
                Text(text = formatBytes(cacheSize), style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.SemiBold)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "External Cache", style = MaterialTheme.typography.bodyMedium, color = Gray)
                Text(text = formatBytes(extCacheSize), style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.SemiBold)
            }
            
            Spacer(Modifier.height(12.dp))
            GameZButton(
                text = "CLEAR CACHE",
                onClick = {
                    cacheDir?.let { deleteRecursively(it) }
                    extCacheDir?.let { deleteRecursively(it) }
                },
                accent = Warning,
                filled = false
            )
        }
    }
}

// Helper functions
private fun getDirSize(file: java.io.File): Long {
    if (!file.exists()) return 0L
    var total = 0L
    file.walk().forEach { f ->
        if (f.isFile) total += f.length()
    }
    return total
}

private fun deleteRecursively(file: java.io.File) {
    if (file.isDirectory) {
        file.listFiles()?.forEach { deleteRecursively(it) }
    }
    file.delete()
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f GB", bytes / (1024f * 1024f * 1024f))
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024f)
    else -> "$bytes B"
}