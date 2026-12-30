package com.fpsthebest.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Help
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fpsthebest.app.data.FrameBoostController
import com.fpsthebest.app.capture.AdrenoFrameMotion
import com.fpsthebest.app.ui.AppViewModel
import com.fpsthebest.app.ui.components.GameZButton
import com.fpsthebest.app.ui.components.GameZCard
import com.fpsthebest.app.ui.components.InfoRow
import com.fpsthebest.app.ui.components.SectionLabel
import com.fpsthebest.app.ui.components.SegmentChip
import com.fpsthebest.app.ui.components.SliderRow
import com.fpsthebest.app.ui.components.StatusDot
import com.fpsthebest.app.ui.components.ToggleRow
import com.fpsthebest.app.ui.theme.Accent
import com.fpsthebest.app.ui.theme.AccentDim
import com.fpsthebest.app.ui.theme.Bg
import com.fpsthebest.app.ui.theme.Danger
import com.fpsthebest.app.ui.theme.Gray
import com.fpsthebest.app.ui.theme.SurfaceHigh
import com.fpsthebest.app.ui.theme.White

@Composable
fun EngineScreen(
    vm: AppViewModel,
    revision: Int,
    onSettingsClick: () -> Unit,
    onHelpClick: () -> Unit,
    onCaptureRequest: () -> Unit,
    onCaptureStop: () -> Unit
) {
    val deviceInfo by vm.deviceInfo.collectAsState()
    val snapshot by vm.snapshot.collectAsState()
    val supportedModes by vm.displayModes.collectAsState()
    val frameBoostBusy by vm.frameBoostBusy.collectAsState()
    val frameBoostStatus by vm.frameBoostStatus.collectAsState()
    val makoModelStatus by vm.makoModelStatus.collectAsState()
    val shizukuGranted by vm.shizukuGranted.collectAsState()
    val captureStatus = vm.prefs.captureStatus
    val captureRunning = captureStatus.startsWith("CAPTURING")
    val bloodframeApiAvailable = remember { runCatching { AdrenoFrameMotion.hasBloodframeApi() }.getOrDefault(false) }

    val frameGenMode = vm.prefs.frameBoostMode

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header row: Z logo, FPS The Best title, Help, Settings, Active dot
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Z",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        color = Accent
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "FPS The Best",
                    style = MaterialTheme.typography.titleLarge,
                    color = White,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(SurfaceHigh)
                        .clickable(onClick = onHelpClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = Icons.Rounded.Help, contentDescription = "Help", tint = White)
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(SurfaceHigh)
                        .clickable(onClick = onSettingsClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = Icons.Rounded.Settings, contentDescription = "Settings", tint = White)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusDot(ok = shizukuGranted)
                    Text(text = if (shizukuGranted) "Connected" else "Setup", style = MaterialTheme.typography.labelMedium, color = if (shizukuGranted) Accent else Gray)
                }
            }
        }

        // Hero section with ring visual
        GameZCard(borderColor = SurfaceHigh) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Glowing ring/disc visual - simplified
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    AccentDim.copy(alpha = 0.3f),
                                    Bg
                                ),
                                center = Offset(90f, 90f),
                                radius = 90f
                            )
                        )
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "VULKAN BACKEND STATUS",
                            style = MaterialTheme.typography.labelMedium,
                            color = Accent,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (captureRunning) "CAPTURE SESSION · ACTIVE" else "FRAME OUTPUT · NOT VERIFIED",
                            style = MaterialTheme.typography.labelMedium,
                            color = Gray,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = snapshot?.refreshRateHz?.let { "${it.toInt()} Hz" } ?: "— Hz",
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Black,
                    color = White
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${deviceInfo?.model ?: "Device information unavailable"} · measured display refresh rate",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Gray
                )
                Spacer(Modifier.height(24.dp))
                GameZButton(
                    text = if (captureRunning) "STOP FRAME GENERATION" else if (makoModelStatus.startsWith("VULKAN BACKEND INITIALIZED")) "START MAKO VULKAN FRAME GENERATION" else "START AFME OVERLAY PROTOTYPE",
                    onClick = { if (captureRunning) onCaptureStop() else onCaptureRequest() },
                    enabled = true,
                    accent = Accent
                )
            }
        }

        // GPU Compatibility row
        GameZCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = "• ${deviceInfo?.soc ?: "SoC unavailable"}", style = MaterialTheme.typography.bodyMedium, color = White)
                    Text(text = "Bloodframe v2 native API: ${if (bloodframeApiAvailable) "LINKED" else "MISSING"} · AHardwareBuffer pipeline ${if (makoModelStatus.startsWith("VULKAN BACKEND INITIALIZED")) "READY" else "NOT INITIALIZED"}", style = MaterialTheme.typography.bodySmall, color = if (bloodframeApiAvailable) Accent else Danger)
                }
                SegmentChip(text = "Probe details ›", selected = false, onClick = onHelpClick)
            }
        }

        GameZCard {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Frame-generation integration status",
                    style = MaterialTheme.typography.titleSmall,
                    color = White,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "The app now allocates session AHardwareBuffers using Bloodframe's reported usage flags, copies captured RGBA frames into alternating input buffers, primes temporal history, submits each subsequent frame to MAKO-FG, waits for GPU completion, reads the generated output buffer, and sends generated bitmaps to a separate overlay. This is an experimental CPU-transfer prototype; it is not insertion into CODM's internal swapchain and does not prove 2× in-game FPS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Gray
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "MAKO-FG V1.24 model · external download · CC BY-NC 4.0 · non-commercial use only. Attribution: MAKO FG by Eugenio Segala.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Gray
                )
                GameZButton(
                    text = if (makoModelStatus.startsWith("DOWNLOADING")) "VERIFYING MAKO MODEL…" else if (makoModelStatus.startsWith("VULKAN BACKEND INITIALIZED")) "MAKO MODEL + VULKAN READY" else "DOWNLOAD, VERIFY & INITIALIZE MAKO VULKAN",
                    onClick = { vm.installMakoModel() },
                    enabled = !makoModelStatus.startsWith("DOWNLOADING") && !captureRunning,
                    accent = Accent
                )
                Text(
                    text = makoModelStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (makoModelStatus.startsWith("VULKAN BACKEND INITIALIZED")) Accent else if (makoModelStatus.startsWith("VULKAN INIT ERROR") || makoModelStatus.startsWith("MODEL ERROR")) Danger else Gray
                )
                Spacer(Modifier.height(8.dp))
                Text(text = captureStatus, style = MaterialTheme.typography.bodySmall, color = if (captureRunning) Accent else Gray)
                Text(
                    "Requires the FPS The Best Frame Output accessibility service. It does not read screen text or inject touch input. The MAKO output is shown in a separate overlay, not inserted into CODM's internal graphics surface. It cannot be described as verified 2× in-game FPS. The experimental CPU read/write path may add latency and must be benchmarked on the target device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Gray
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Captured ${vm.prefs.captureFrames} · generated ${vm.prefs.interpolationFrames} · processing ${vm.prefs.captureLatencyMs} ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = Gray
                )
            }
        }

        GameZCard {
            SectionLabel("DISPLAY REFRESH REQUEST")
            Text(
                "These controls request supported Android display refresh rates through Shizuku. They do not generate or insert frames.",
                style = MaterialTheme.typography.bodySmall,
                color = Gray
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SegmentChip(
                    text = "AUTO",
                    selected = frameGenMode == "OFF",
                    onClick = {
                        vm.applyFrameBoost(FrameBoostController.Mode.OFF)
                    }
                )
                supportedModes.map { it.refreshRate.toInt() }.distinct().sorted().forEach { hz ->
                    SegmentChip(
                        text = "$hz Hz",
                        selected = frameGenMode == "CUSTOM" && vm.prefs.frameBoostCustomHz == hz,
                        onClick = {
                            vm.applyCustomHz(hz)
                            vm.applyFrameBoost(FrameBoostController.Mode.CUSTOM)
                        }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Measured now: ${snapshot?.refreshRateHz?.let { "${it.toInt()} Hz" } ?: "unavailable"}",
                style = MaterialTheme.typography.bodySmall,
                color = Gray
            )
        }

        // Engine Status message
        if (frameBoostStatus.isNotBlank()) {
            GameZCard(borderColor = if (frameBoostStatus.contains("failed", true) || frameBoostStatus.contains("error", true)) com.fpsthebest.app.ui.theme.Danger else Accent) {
                Text(
                    text = frameBoostStatus,
                    style = MaterialTheme.typography.bodyMedium,
                    color = White
                )
            }
        }
    }
}