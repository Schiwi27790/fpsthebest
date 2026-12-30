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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fpsthebest.app.data.FrameBoostController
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
    onHelpClick: () -> Unit
) {
    val context = LocalContext.current
    val deviceInfo by vm.deviceInfo.collectAsState()
    val frameBoostBusy by vm.frameBoostBusy.collectAsState()
    val frameBoostStatus by vm.frameBoostStatus.collectAsState()
    val shizukuGranted by vm.shizukuGranted.collectAsState()

    val frameGenMode = vm.prefs.frameGenMode
    val competitiveLowLatency = vm.prefs.competitiveLowLatency
    val flowScale = vm.prefs.flowScale
    val spatialSharpness = vm.prefs.spatialSharpness
    val hdrVibranceEnabled = vm.prefs.hdrVibranceEnabled
    val hdrVibrance = vm.prefs.hdrVibrance
    val visualFilter = vm.prefs.visualFilter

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
                            text = "INTERPOLATION CORE",
                            style = MaterialTheme.typography.labelMedium,
                            color = Accent,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (frameGenMode == "OFF") "DISPLAY REQUEST · OFF" else "DISPLAY REQUEST · SELECTED",
                            style = MaterialTheme.typography.labelMedium,
                            color = Gray,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                // Large multiplier status
                Text(
                    text = when (frameGenMode) {
                        "X2" -> "2.0×"
                        "X3" -> "3.0×"
                        "CUSTOM" -> "${vm.prefs.frameBoostCustomHz / 60}.0×"
                        else -> "OFF"
                    },
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Black,
                    color = White
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${deviceInfo?.peakRefreshRate?.toInt() ?: 120} Hz · ${deviceInfo?.soc ?: "Adreno (TM) 825"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Gray
                )
                Spacer(Modifier.height(24.dp))
                // Display refresh request only; no generated frames are inserted into games.
                GameZButton(
                    text = when {
                        frameBoostBusy -> "Applying…"
                        !shizukuGranted -> "Connect Shizuku"
                        frameGenMode == "OFF" -> "Arm Engine"
                        else -> "Disarm Engine"
                    },
                    onClick = {
                        if (!shizukuGranted) {
                            vm.requestShizukuPermission()
                        } else if (frameGenMode == "OFF") {
                            vm.prefs.frameGenMode = "X2"
                            vm.prefs.frameBoostMode = "X2"
                            vm.applyFrameBoost(FrameBoostController.Mode.X2)
                        } else {
                            vm.prefs.frameGenMode = "OFF"
                            vm.prefs.frameBoostMode = "OFF"
                            vm.applyFrameBoost(FrameBoostController.Mode.OFF)
                        }
                    },
                    enabled = !frameBoostBusy,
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
                    Text(text = "• ${deviceInfo?.soc ?: "Adreno (TM) 825"}", style = MaterialTheme.typography.bodyMedium, color = White)
                    Text(text = "Vulkan runtime probe not yet available", style = MaterialTheme.typography.bodySmall, color = Gray)
                }
                SegmentChip(text = "Probe details ›", selected = false, onClick = onHelpClick)
            }
        }

        GameZCard {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Frame generation development status",
                    style = MaterialTheme.typography.titleSmall,
                    color = White,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "This build can request display refresh and Android Game Mode settings. It does not generate or insert extra frames into games. The interpolation code is a separate offline reference and is not connected to live capture.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Gray
                )
            }
        }

        // FRAME GENERATION section
        GameZCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("REFRESH MODE · NO FRAME INSERTION")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SegmentChip(text = "OFF", selected = frameGenMode == "OFF", onClick = { 
                        vm.prefs.frameGenMode = "OFF"
                        vm.prefs.frameBoostMode = "OFF"
                        vm.applyFrameBoost(FrameBoostController.Mode.OFF)
                    })
                    SegmentChip(text = "2×", selected = frameGenMode == "X2", onClick = { 
                        vm.prefs.frameGenMode = "X2"
                        vm.prefs.frameBoostMode = "X2"
                        vm.applyFrameBoost(FrameBoostController.Mode.X2)
                    })
                    SegmentChip(text = "3×", selected = frameGenMode == "X3", onClick = { 
                        vm.prefs.frameGenMode = "X3"
                        vm.prefs.frameBoostMode = "X3"
                        vm.applyFrameBoost(FrameBoostController.Mode.X3)
                    })
                    SegmentChip(text = "CUSTOM", selected = frameGenMode == "CUSTOM", onClick = { 
                        vm.prefs.frameGenMode = "CUSTOM"
                        vm.prefs.frameBoostMode = "CUSTOM"
                        vm.applyFrameBoost(FrameBoostController.Mode.CUSTOM)
                    })
                }
            }
        }

        // Competitive Low Latency
        GameZCard {
            ToggleRow(
                title = "Competitive Low Latency",
                subtitle = "Saved preference only. SurfaceFlinger queue tuning is not connected in this build.",
                checked = competitiveLowLatency,
                onCheckedChange = { vm.prefs.competitiveLowLatency = it }
            )
        }

        // Flow Scale
        GameZCard {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("FLOW SCALE")
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("AUTO", "10%", "20%", "35%", "50%", "75%", "100%").forEach { preset ->
                            val presetValue = when (preset) {
                                "AUTO" -> -1
                                else -> preset.removeSuffix("%").toInt()
                            }
                            val isSelected = (preset == "AUTO" && flowScale == -1) || presetValue == flowScale
                            SegmentChip(
                                text = preset,
                                selected = isSelected,
                                onClick = { vm.prefs.flowScale = presetValue }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                SliderRow(
                    label = "Fine-tune",
                    subtitle = "Saved as a preference only; no render pipeline consumes this value yet.",
                    value = if (flowScale == -1) 100f else flowScale.toFloat(),
                    onValueChange = { vm.prefs.flowScale = it.toInt() },
                    min = 10f,
                    max = 100f,
                    step = 5f
                )
            }
        }

        // Visual Enhancement
        GameZCard {
            Column {
                SectionLabel("VISUAL ENHANCEMENT")
                Spacer(Modifier.height(8.dp))
                SliderRow(
                    label = "Spatial Sharpness",
                    subtitle = "Saved as a preference only; live image processing is not connected.",
                    value = spatialSharpness.toFloat(),
                    onValueChange = { vm.prefs.spatialSharpness = it.toInt() },
                    min = 0f,
                    max = 100f,
                    step = 5f
                )
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    title = "HDR Vibrance",
                    subtitle = "Saved as a preference only; live image processing is not connected.",
                    checked = hdrVibranceEnabled,
                    onCheckedChange = { vm.prefs.hdrVibranceEnabled = it }
                )
                if (hdrVibranceEnabled) {
                    Spacer(Modifier.height(4.dp))
                    SliderRow(
                        label = "Vibrance Strength",
                        subtitle = "",
                        value = hdrVibrance.toFloat(),
                        onValueChange = { vm.prefs.hdrVibrance = it.toInt() },
                        min = 0f,
                        max = 100f,
                        step = 5f
                    )
                }
            }
        }

        // Visual Filter
        GameZCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("VISUAL FILTER · NOT APPLIED")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("OFF", "NIGHT", "EDGE", "OLED").forEach { filter ->
                        SegmentChip(
                            text = filter,
                            selected = visualFilter == filter,
                            onClick = { vm.prefs.visualFilter = filter }
                        )
                    }
                }
            }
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