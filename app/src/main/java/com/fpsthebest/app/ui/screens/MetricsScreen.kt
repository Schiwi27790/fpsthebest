package com.fpsthebest.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.fpsthebest.app.ui.components.GameZCard
import com.fpsthebest.app.ui.components.InfoRow
import com.fpsthebest.app.ui.components.MetricBar
import com.fpsthebest.app.ui.components.SectionLabel
import com.fpsthebest.app.ui.components.StatTile
import com.fpsthebest.app.ui.theme.Accent
import com.fpsthebest.app.ui.theme.Gray
import com.fpsthebest.app.ui.theme.Warning
import com.fpsthebest.app.ui.theme.White
import com.fpsthebest.app.ui.theme.Cyan
import java.util.Locale

@Composable
fun MetricsScreen(
    vm: AppViewModel,
    revision: Int
) {
    val snapshot by vm.snapshot.collectAsState()
    val deviceInfo by vm.deviceInfo.collectAsState()
    val pingResults by vm.pingResults.collectAsState()
    val pingingHosts by vm.pingingHosts.collectAsState()
    val frameBoostStatus by vm.frameBoostStatus.collectAsState()

    val pingResultsValue = pingResults
    val pingingHostsValue = pingingHosts

    val snapshotValue = snapshot
    val info = deviceInfo

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "METRICS",
                style = MaterialTheme.typography.headlineMedium,
                color = White,
                fontWeight = FontWeight.Black
            )
        }

        // Live telemetry card
        GameZCard(borderColor = Accent) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("LIVE TELEMETRY")
                Text(
                    text = if (vm.prefs.overlayRunning) "OVERLAY ON" else "OVERLAY OFF",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (vm.prefs.overlayRunning) Accent else Gray
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = snapshotValue?.let { String.format(Locale.US, "%.0f", it.refreshRateHz) } ?: "—",
                    style = MaterialTheme.typography.displaySmall,
                    color = White
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Hz now",
                    style = MaterialTheme.typography.titleMedium,
                    color = Cyan,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = String.format(
                        Locale.US,
                        "max %.0f Hz",
                        info?.peakRefreshRate ?: 0f
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = Gray,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    label = "RAM used",
                    value = if (snapshotValue != null) {
                        String.format(Locale.US, "%.1f GB", snapshotValue.ramUsedMb / 1024f)
                    } else "--",
                    caption = if (snapshotValue != null) {
                        String.format(Locale.US, "%.0f%% of %.0f GB", snapshotValue.ramUsedPercent, snapshotValue.ramTotalMb / 1024f)
                    } else null,
                    modifier = Modifier.weight(1f, fill = true)
                )
                StatTile(
                    label = "CPU load",
                    value = if (snapshotValue != null) {
                        String.format(Locale.US, "%.0f%%", snapshotValue.cpuLoadPercent)
                    } else "--",
                    caption = if (info != null) "${info.cores} cores" else null,
                    modifier = Modifier.weight(1f, fill = true)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    label = "Battery",
                    value = snapshotValue?.let { "${it.batteryPercent}%${if (it.charging) " ⚡" else ""}" } ?: "--",
                    caption = snapshotValue?.let { s ->
                        if (s.batteryTempC.isNaN()) null else String.format(Locale.US, "%.1f°C", s.batteryTempC)
                    },
                    modifier = Modifier.weight(1f, fill = true)
                )
                StatTile(
                    label = "Network",
                    value = snapshotValue?.networkLabel ?: "--",
                    caption = "TCP connection test",
                    modifier = Modifier.weight(1f, fill = true)
                )
            }
            if (snapshotValue != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Memory pressure",
                    style = MaterialTheme.typography.labelSmall,
                    color = Gray
                )
                Spacer(Modifier.height(5.dp))
                MetricBar(fraction = snapshotValue.ramUsedPercent / 100f, accent = Accent)
            }
        }

        GameZCard {
            SectionLabel("LAST DEVICE CONTROL RESULT")
            Spacer(Modifier.height(8.dp))
            Text(
                frameBoostStatus.ifBlank { "No display-control command has been run in this session." },
                style = MaterialTheme.typography.bodySmall,
                color = Gray
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "The refresh-rate reading above is measured from the active display mode. It is not the game's rendered FPS.",
                style = MaterialTheme.typography.bodySmall,
                color = Gray
            )
        }

        // Device Info
        if (info != null) {
            GameZCard {
                SectionLabel("DEVICE INFO")
                Spacer(Modifier.height(8.dp))
                InfoRow(label = "Model", value = "${info.manufacturer} ${info.model}")
                InfoRow(label = "Android", value = "${info.androidRelease} (API ${info.sdkInt})")
                InfoRow(label = "SoC", value = info.soc)
                InfoRow(label = "Cores", value = "${info.cores}")
                InfoRow(label = "RAM", value = "${info.totalRamMb / 1024} GB")
                InfoRow(label = "Display", value = "${info.displayWidth}×${info.displayHeight} @ ${info.peakRefreshRate.toInt()} Hz")
            }
        }

        // Ping Results
        GameZCard {
            SectionLabel("TCP CONNECTION LATENCY")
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
                            Text(text = "...", style = MaterialTheme.typography.titleMedium, color = Accent)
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
            com.fpsthebest.app.ui.components.GameZButton(
                text = "TEST CONNECTIONS",
                onClick = { vm.ping(listOf("1.1.1.1", "8.8.8.8", "google.com")) },
                enabled = pingingHostsValue.isEmpty(),
                accent = Accent
            )
        }
    }
}