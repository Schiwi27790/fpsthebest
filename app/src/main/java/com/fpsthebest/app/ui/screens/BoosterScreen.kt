package com.fpsthebest.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.fpsthebest.app.data.FrameBoostController
import com.fpsthebest.app.ui.AppViewModel
import com.fpsthebest.app.ui.components.GameZButton
import com.fpsthebest.app.ui.components.GameZCard
import com.fpsthebest.app.ui.components.SectionLabel
import com.fpsthebest.app.ui.components.SegmentChip
import com.fpsthebest.app.ui.theme.Accent
import com.fpsthebest.app.ui.theme.Gray
import com.fpsthebest.app.ui.theme.White

@Composable
fun BoosterScreen(vm: AppViewModel, revision: Int) {
    val boosting by vm.boosting.collectAsState()
    val boostResult by vm.boostResult.collectAsState()
    val frameBoostBusy by vm.frameBoostBusy.collectAsState()
    val frameBoostStatus by vm.frameBoostStatus.collectAsState()
    val shizukuGranted by vm.shizukuGranted.collectAsState()
    val modes by vm.displayModes.collectAsState()
    val currentHz = vm.snapshot.collectAsState().value?.refreshRateHz
    val selectedGame = vm.selectedGame.collectAsState().value
    val selectedLock = vm.prefs.refreshRateLock

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("BOOSTER", style = MaterialTheme.typography.headlineMedium,
            color = White, fontWeight = FontWeight.Black)

        GameZCard(borderColor = Accent) {
            SectionLabel("DEVICE CLEANUP")
            Spacer(Modifier.height(8.dp))
            Text(
                "Requests Android to stop eligible background processes and clears this app's own cache. Android decides which processes can be stopped; this does not increase game rendering FPS.",
                style = MaterialTheme.typography.bodySmall, color = Gray
            )
            Spacer(Modifier.height(12.dp))
            GameZButton(
                text = if (boosting) "WORKING…" else "RUN CLEANUP",
                onClick = { vm.boostNow() }, enabled = !boosting
            )
            boostResult?.let { result ->
                Spacer(Modifier.height(10.dp))
                Text("Available RAM before: ${result.beforeAvailMb} MB",
                    style = MaterialTheme.typography.bodySmall, color = Gray)
                Text("Available RAM after: ${result.afterAvailMb} MB",
                    style = MaterialTheme.typography.bodySmall, color = Gray)
                Text("App cache cleared: ${result.cacheClearedBytes / (1024 * 1024)} MB · cleanup requests: ${result.requestedApps}",
                    style = MaterialTheme.typography.bodySmall, color = Gray)
            }
        }

        GameZCard {
            SectionLabel("FLOATING HUD")
            Spacer(Modifier.height(8.dp))
            Text(
                "The HUD, crosshair and edge beacon are separate Android overlay elements. They do not modify the game's rendering pipeline.",
                style = MaterialTheme.typography.bodySmall, color = Gray
            )
            Spacer(Modifier.height(10.dp))
            GameZButton(
                text = if (vm.prefs.overlayRunning) "STOP HUD" else "START HUD",
                onClick = { if (vm.prefs.overlayRunning) vm.stopOverlay() else vm.startOverlay() },
                filled = !vm.prefs.overlayRunning
            )
        }

        GameZCard {
            SectionLabel("DISPLAY REFRESH RATE")
            Spacer(Modifier.height(6.dp))
            Text(
                "Requests a display mode through Shizuku. This changes the panel refresh request only; it does not create extra game frames.",
                style = MaterialTheme.typography.bodySmall, color = Gray
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Current measured display: ${currentHz?.let { "${it.toInt()} Hz" } ?: "Reading…"}",
                style = MaterialTheme.typography.titleMedium, color = White
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SegmentChip(
                    text = "AUTO", selected = selectedLock == "AUTO",
                    onClick = {
                        vm.prefs.refreshRateLock = "AUTO"
                        vm.applyFrameBoost(FrameBoostController.Mode.OFF)
                    }
                )
                modes.map { it.refreshRate.toInt() }.distinct().sorted().forEach { hz ->
                    SegmentChip(
                        text = "${hz} Hz", selected = selectedLock == hz.toString(),
                        onClick = {
                            vm.prefs.refreshRateLock = hz.toString()
                            vm.applyCustomHz(hz)
                            vm.applyFrameBoost(FrameBoostController.Mode.CUSTOM)
                        }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (shizukuGranted) "Shizuku permission available" else "Shizuku permission required to apply or restore a refresh-rate override.",
                style = MaterialTheme.typography.bodySmall, color = Gray
            )
            if (frameBoostBusy || frameBoostStatus.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    if (frameBoostBusy) "Applying request…" else frameBoostStatus,
                    style = MaterialTheme.typography.bodySmall, color = Accent
                )
            }
        }

        GameZCard {
            SectionLabel("NOT AVAILABLE IN THIS BUILD")
            Spacer(Modifier.height(8.dp))
            Text(
                "Gameplay recording, automatic bitrate, clean recording, Focus Shield, HDR vibrance, visual filters and interpolation quality controls have been removed from the active controls because they were only saving preferences. No background implementation was connected to them.",
                style = MaterialTheme.typography.bodySmall, color = Gray
            )
        }
    }
}
