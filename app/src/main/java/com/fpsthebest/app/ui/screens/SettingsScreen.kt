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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fpsthebest.app.data.PlatformUtils
import com.fpsthebest.app.ui.AppViewModel
import com.fpsthebest.app.ui.components.GameZButton
import com.fpsthebest.app.ui.components.GameZCard
import com.fpsthebest.app.ui.components.SectionLabel
import com.fpsthebest.app.ui.components.ToggleRow
import com.fpsthebest.app.ui.theme.Accent
import com.fpsthebest.app.ui.theme.Gray
import com.fpsthebest.app.ui.theme.Warning
import com.fpsthebest.app.ui.theme.White

@Composable
fun SettingsScreen(
    vm: AppViewModel,
    revision: Int,
    permissions: com.fpsthebest.app.data.PermissionSnapshot
) {
    val context = LocalContext.current
    val shizukuAvailable by vm.shizukuAvailable.collectAsState()
    val shizukuGranted by vm.shizukuGranted.collectAsState()

    val shizukuAvailableValue = shizukuAvailable
    val shizukuGrantedValue = shizukuGranted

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
                text = "SETTINGS",
                style = MaterialTheme.typography.headlineMedium,
                color = White,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "v1.0.0",
                style = MaterialTheme.typography.labelMedium,
                color = Gray
            )
        }

        // ACTIVATION
        GameZCard {
            SectionLabel("ACTIVATION", color = Accent)
            Spacer(Modifier.height(8.dp))
            
            // Root Access
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = "Root Access", style = MaterialTheme.typography.titleMedium, color = White)
                    Text(text = "Direct root access for full control", style = MaterialTheme.typography.bodySmall, color = Gray)
                }
                GameZButton(
                    text = "TRY SU",
                    onClick = { /* TODO: Implement root check */ },
                    filled = false,
                    accent = Accent
                )
            }
            Spacer(Modifier.height(12.dp))
            
            // Shizuku
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = "Shizuku", style = MaterialTheme.typography.titleMedium, color = White)
                    Text(
                        text = if (shizukuAvailableValue) "ADB-level privileges via Shizuku" else "Shizuku not running",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (shizukuAvailableValue) Accent else Warning
                    )
                }
                if (shizukuAvailableValue && !shizukuGrantedValue) {
                    GameZButton(
                        text = "OPEN",
                        onClick = { vm.requestShizukuPermission() },
                        filled = true,
                        accent = Accent
                    )
                } else if (shizukuGrantedValue) {
                    GameZButton(
                        text = "ACTIVE",
                        onClick = { },
                        filled = true,
                        accent = Accent.copy(alpha = 0.5f),
                        enabled = false
                    )
                } else {
                    GameZButton(
                        text = "OPEN",
                        onClick = { },
                        filled = false,
                        accent = Gray,
                        enabled = false
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            
            // Wireless Debugging
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = "Wireless Debugging", style = MaterialTheme.typography.titleMedium, color = White)
                    Text(text = "Enable in Developer Options for Shizuku", style = MaterialTheme.typography.bodySmall, color = Gray)
                }
                GameZButton(
                    text = if (shizukuAvailableValue) "ACTIVE" else "ENABLE",
                    onClick = { },
                    filled = shizukuAvailableValue,
                    accent = if (shizukuAvailableValue) Accent else Warning,
                    enabled = !shizukuAvailableValue
                )
            }
        }

        // TUTORIALS & GUIDES
        GameZCard {
            SectionLabel("TUTORIALS & GUIDES", color = Accent)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = "Tutorials & App Guides", style = MaterialTheme.typography.titleMedium, color = White)
                    Text(text = "Learn how to use FPS The Best effectively", style = MaterialTheme.typography.bodySmall, color = Gray)
                }
                GameZButton(
                    text = "WATCH ↗",
                    onClick = { PlatformUtils.openUrl(context, "https://github.com/Schiwi27790/fpsthebest/wiki") },
                    filled = false,
                    accent = Accent
                )
            }
        }

        // APPEARANCE
        GameZCard {
            SectionLabel("APPEARANCE", color = Accent)
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                title = "Seasonal Snow",
                subtitle = "Adds subtle snow particle effect to the UI (seasonal)",
                checked = false, // TODO: Add to prefs
                onCheckedChange = { }
            )
        }

        // FAIR-PLAY & ANTI-CHEAT SAFETY
        GameZCard {
            SectionLabel("FAIR-PLAY & ANTI-CHEAT SAFETY", color = Warning)
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                title = "Fair-Play Pure Display Mode",
                subtitle = "Disables all overlays and modifications that could trigger anti-cheat. HUD, crosshair, and engine features are suspended.",
                checked = false, // TODO: Add to prefs
                onCheckedChange = { }
            )
        }

        // Permissions status
        GameZCard {
            SectionLabel("PERMISSIONS", color = Accent)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = "Overlay Permission", style = MaterialTheme.typography.titleMedium, color = White)
                    Text(text = "Required for HUD, crosshair, beacon", style = MaterialTheme.typography.bodySmall, color = Gray)
                }
                GameZButton(
                    text = if (permissions.overlay) "GRANTED" else "GRANT",
                    onClick = { if (!permissions.overlay) PlatformUtils.openOverlaySettings(context) },
                    filled = !permissions.overlay,
                    accent = if (permissions.overlay) Accent else Warning,
                    enabled = !permissions.overlay
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = "Usage Access", style = MaterialTheme.typography.titleMedium, color = White)
                    Text(text = "Required for auto game detection", style = MaterialTheme.typography.bodySmall, color = Gray)
                }
                GameZButton(
                    text = if (permissions.usage) "GRANTED" else "GRANT",
                    onClick = { if (!permissions.usage) PlatformUtils.openUsageAccessSettings(context) },
                    filled = !permissions.usage,
                    accent = if (permissions.usage) Accent else Warning,
                    enabled = !permissions.usage
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = "Battery Optimization", style = MaterialTheme.typography.titleMedium, color = White)
                    Text(text = "Required for reliable background overlay", style = MaterialTheme.typography.bodySmall, color = Gray)
                }
                GameZButton(
                    text = if (permissions.batteryOptimizationIgnored) "IGNORED" else "IGNORE",
                    onClick = { if (!permissions.batteryOptimizationIgnored) PlatformUtils.openBatteryOptimizationSettings(context) },
                    filled = !permissions.batteryOptimizationIgnored,
                    accent = if (permissions.batteryOptimizationIgnored) Accent else Warning,
                    enabled = !permissions.batteryOptimizationIgnored
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = "Notifications", style = MaterialTheme.typography.titleMedium, color = White)
                    Text(text = "Required for boost completion alerts", style = MaterialTheme.typography.bodySmall, color = Gray)
                }
                GameZButton(
                    text = if (permissions.notifications) "GRANTED" else "GRANT",
                    onClick = { },
                    filled = !permissions.notifications,
                    accent = if (permissions.notifications) Accent else Warning,
                    enabled = false // Handled by system
                )
            }
        }

        // About
        GameZCard {
            SectionLabel("ABOUT", color = Accent)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Version", style = MaterialTheme.typography.bodyMedium, color = Gray)
                Text(text = "1.0.0", style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.SemiBold)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Package", style = MaterialTheme.typography.bodyMedium, color = Gray)
                Text(text = "com.fpsthebest.app", style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.SemiBold)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Build", style = MaterialTheme.typography.bodyMedium, color = Gray)
                Text(text = "Debug", style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.SemiBold)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Source", style = MaterialTheme.typography.bodyMedium, color = Gray)
                Text(text = "https://github.com/Schiwi27790/fpsthebest", style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}