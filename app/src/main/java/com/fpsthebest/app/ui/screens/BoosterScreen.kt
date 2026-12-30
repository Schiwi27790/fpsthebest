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
import com.fpsthebest.app.ui.AppViewModel
import com.fpsthebest.app.ui.components.GameZButton
import com.fpsthebest.app.ui.components.GameZCard
import com.fpsthebest.app.ui.components.SectionLabel
import com.fpsthebest.app.ui.components.SegmentChip
import com.fpsthebest.app.ui.components.SliderRow
import com.fpsthebest.app.ui.components.ToggleRow
import com.fpsthebest.app.data.FrameBoostController
import com.fpsthebest.app.ui.theme.Accent
import com.fpsthebest.app.ui.theme.Gray
import com.fpsthebest.app.ui.theme.White

@Composable
fun BoosterScreen(
    vm: AppViewModel,
    revision: Int
) {
    val recordingFps = vm.prefs.recordingFps
    val recordingCodec = vm.prefs.recordingCodec
    val recordingSource = vm.prefs.recordingSource
    val recordingAudio = vm.prefs.recordingAudio
    val cleanGameplayRecording = vm.prefs.cleanGameplayRecording
    val autoBitrate = vm.prefs.autoBitrate
    val refreshRateLock = vm.prefs.refreshRateLock
    val overlayEdge = vm.prefs.overlayEdge
    val beaconOpacity = vm.prefs.beaconOpacity
    val allForegroundApps = vm.prefs.allForegroundApps
    val focusShieldSilence = vm.prefs.focusShieldSilence
    val focusShieldAutoBrightness = vm.prefs.focusShieldAutoBrightness
    val boosting by vm.boosting.collectAsState()
    val boostResult by vm.boostResult.collectAsState()
    val shizukuGranted by vm.shizukuGranted.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GameZCard(borderColor = Accent) {
            SectionLabel("QUICK ACTIONS")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GameZButton(
                    text = if (boosting) "BOOSTING…" else "BOOST NOW",
                    onClick = { vm.boostNow() },
                    modifier = Modifier.weight(1f),
                    enabled = !boosting,
                    accent = Accent
                )
                GameZButton(
                    text = if (vm.prefs.overlayRunning) "STOP HUD" else "START HUD",
                    onClick = { if (vm.prefs.overlayRunning) vm.stopOverlay() else vm.startOverlay() },
                    modifier = Modifier.weight(1f),
                    filled = false,
                    accent = Accent
                )
            }
            if (boostResult != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Boost finished · " + boostResult!!.freedMb + " MB memory change",
                    style = MaterialTheme.typography.bodySmall,
                    color = Gray
                )
            }
            Text(
                text = "Recording and Focus Shield options below currently save preferences only; their background services are not implemented.",
                style = MaterialTheme.typography.bodySmall,
                color = Gray
            )
        }

        // Recording Settings
        GameZCard {
            SectionLabel("RECORDING SETTINGS")
            Spacer(Modifier.height(12.dp))
            
            // FPS options
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "FPS", style = MaterialTheme.typography.titleMedium, color = White)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(30, 60, 90, 120).forEach { fps ->
                            SegmentChip(
                                text = "$fps",
                                selected = recordingFps == fps,
                                onClick = { vm.prefs.recordingFps = fps }
                            )
                        }
                    }
                }
                
                // Codec options
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Codec", style = MaterialTheme.typography.titleMedium, color = White)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("H264", "H265").forEach { codec ->
                            SegmentChip(
                                text = codec,
                                selected = recordingCodec == codec,
                                onClick = { vm.prefs.recordingCodec = codec }
                            )
                        }
                    }
                }
                
                // Source options
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Source", style = MaterialTheme.typography.titleMedium, color = White)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Z_FG_FPS", "ORIGINAL").forEach { source ->
                            SegmentChip(
                                text = source,
                                selected = recordingSource == source,
                                onClick = { vm.prefs.recordingSource = source }
                            )
                        }
                    }
                }
                
                // Audio options
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Audio", style = MaterialTheme.typography.titleMedium, color = White)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("GAME", "MIC", "BOTH", "MUTE").forEach { audio ->
                            SegmentChip(
                                text = audio,
                                selected = recordingAudio == audio,
                                onClick = { vm.prefs.recordingAudio = audio }
                            )
                        }
                    }
                }
            }
        }

        // Toggles for recording
        GameZCard {
            ToggleRow(
                title = "Clean gameplay (hide HUD in recording)",
                subtitle = "Removes HUD, crosshair and beacon from recorded footage",
                checked = cleanGameplayRecording,
                onCheckedChange = { vm.prefs.cleanGameplayRecording = it }
            )
            ToggleRow(
                title = "Auto bitrate",
                subtitle = "Automatically adjust bitrate based on content complexity",
                checked = autoBitrate,
                onCheckedChange = { vm.prefs.autoBitrate = it }
            )
        }

        // Refresh Rate Lock
        GameZCard {
            SectionLabel("REFRESH RATE LOCK")
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Refresh Rate Lock", style = MaterialTheme.typography.titleMedium, color = White)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("AUTO", "60", "90", "120").forEach { hz ->
                        SegmentChip(
                            text = if (hz == "AUTO") "AUTO" else "$hz Hz",
                            selected = refreshRateLock == hz,
                            onClick = {
                                vm.prefs.refreshRateLock = hz
                                if (!shizukuGranted) {
                                    vm.requestShizukuPermission()
                                } else if (hz == "AUTO") {
                                    vm.prefs.frameGenMode = "OFF"
                                    vm.prefs.frameBoostMode = "OFF"
                                    vm.applyFrameBoost(FrameBoostController.Mode.OFF)
                                } else {
                                    vm.prefs.frameGenMode = "CUSTOM"
                                    vm.prefs.frameBoostMode = "CUSTOM"
                                    vm.applyCustomHz(hz.toInt())
                                    vm.applyFrameBoost(FrameBoostController.Mode.CUSTOM)
                                }
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Current: ${if (refreshRateLock == "AUTO") "Auto · 120 Hz max" else "$refreshRateLock Hz"}",
                style = MaterialTheme.typography.bodySmall,
                color = Gray
            )
        }

        // Overlay Edge
        GameZCard {
            SectionLabel("OVERLAY EDGE")
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Overlay Edge", style = MaterialTheme.typography.titleMedium, color = White)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LEFT", "RIGHT").forEach { edge ->
                        SegmentChip(
                            text = edge,
                            selected = overlayEdge == edge,
                            onClick = { vm.prefs.overlayEdge = edge }
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Current: ${overlayEdge}",
                style = MaterialTheme.typography.bodySmall,
                color = Gray
            )
        }

        // Beacon Opacity
        GameZCard {
            SectionLabel("BEACON OPACITY")
            Spacer(Modifier.height(12.dp))
            SliderRow(
                label = "Beacon Opacity",
                subtitle = "Visibility of the floating edge beacon",
                value = beaconOpacity.toFloat(),
                onValueChange = { vm.prefs.beaconOpacity = it.toInt() },
                min = 10f,
                max = 100f,
                step = 5f
            )
        }

        // All Foreground Apps
        GameZCard {
            ToggleRow(
                title = "All foreground apps",
                subtitle = "Activate HUD & engine in unlisted games",
                checked = allForegroundApps,
                onCheckedChange = { vm.prefs.allForegroundApps = it }
            )
        }

        // Focus Shield
        GameZCard {
            SectionLabel("FOCUS SHIELD")
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                title = "Silence notifications & calls",
                subtitle = "Blocks all notifications and incoming calls while gaming",
                checked = focusShieldSilence,
                onCheckedChange = { vm.prefs.focusShieldSilence = it }
            )
            ToggleRow(
                title = "Auto-brightness lock",
                subtitle = "Prevents automatic brightness changes during gameplay",
                checked = focusShieldAutoBrightness,
                onCheckedChange = { vm.prefs.focusShieldAutoBrightness = it }
            )
        }
    }
}