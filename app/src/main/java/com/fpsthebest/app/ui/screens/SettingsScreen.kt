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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fpsthebest.app.data.PermissionSnapshot
import com.fpsthebest.app.data.PlatformUtils
import com.fpsthebest.app.ui.AppViewModel
import com.fpsthebest.app.ui.components.GameZButton
import com.fpsthebest.app.ui.components.GameZCard
import com.fpsthebest.app.ui.components.SectionLabel
import com.fpsthebest.app.ui.theme.Accent
import com.fpsthebest.app.ui.theme.Gray
import com.fpsthebest.app.ui.theme.Warning
import com.fpsthebest.app.ui.theme.White

@Composable
fun SettingsScreen(
    vm: AppViewModel,
    revision: Int,
    permissions: PermissionSnapshot,
    onBackClick: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val shizukuAvailable by vm.shizukuAvailable.collectAsState()
    val shizukuGranted by vm.shizukuGranted.collectAsState()
    val status by vm.frameBoostStatus.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GameZButton(
                text = "BACK",
                onClick = onBackClick,
                modifier = Modifier.width(92.dp),
                filled = false,
                accent = Accent
            )
            Column {
                Text("SETTINGS", style = MaterialTheme.typography.headlineSmall, color = White, fontWeight = FontWeight.Bold)
                Text("Permissions and app configuration", style = MaterialTheme.typography.bodySmall, color = Gray)
            }
        }

        GameZCard(borderColor = Accent) {
            SectionLabel("DEVICE CONTROL")
            Spacer(Modifier.height(10.dp))
            SettingLine(
                title = "Shizuku service",
                detail = when {
                    shizukuGranted -> "Connected · permission granted"
                    shizukuAvailable -> "Running · permission not granted"
                    else -> "Not running · start Shizuku first"
                },
                action = if (shizukuAvailable && !shizukuGranted) "GRANT ACCESS" else "OPEN SHIZUKU",
                onClick = {
                    if (shizukuAvailable) vm.requestShizukuPermission()
                    else PlatformUtils.openShizuku(context)
                },
                enabled = !shizukuGranted,
                accent = if (shizukuGranted) Accent else Warning
            )
            Spacer(Modifier.height(14.dp))
            SettingLine(
                title = "Wireless debugging",
                detail = "Open Android Developer options to start or configure Shizuku.",
                action = "OPEN SETTINGS",
                onClick = { PlatformUtils.openDeveloperOptions(context) }
            )
            Spacer(Modifier.height(14.dp))
            SettingLine(
                title = "Root access",
                detail = "Optional. This app does not require root; no root operation is claimed.",
                action = "NOT REQUIRED",
                onClick = {},
                enabled = false
            )
        }

        GameZCard {
            SectionLabel("APP PERMISSIONS")
            Spacer(Modifier.height(10.dp))
            SettingLine(
                title = "Display over other apps",
                detail = if (permissions.overlay) "Granted · HUD can appear above games" else "Required to display the floating HUD",
                action = if (permissions.overlay) "GRANTED" else "GRANT",
                onClick = { PlatformUtils.openOverlaySettings(context) },
                enabled = !permissions.overlay,
                accent = if (permissions.overlay) Accent else Warning
            )
            Spacer(Modifier.height(14.dp))
            SettingLine(
                title = "Usage access",
                detail = if (permissions.usage) "Granted · game activity can be detected" else "Required for automatic game detection",
                action = if (permissions.usage) "GRANTED" else "GRANT",
                onClick = { PlatformUtils.openUsageAccessSettings(context) },
                enabled = !permissions.usage,
                accent = if (permissions.usage) Accent else Warning
            )
            Spacer(Modifier.height(14.dp))
            SettingLine(
                title = "Battery optimization",
                detail = if (permissions.batteryOptimizationIgnored) "Exemption enabled" else "May help the HUD service stay active",
                action = if (permissions.batteryOptimizationIgnored) "EXEMPT" else "ALLOW",
                onClick = { PlatformUtils.openBatteryOptimizationSettings(context) },
                enabled = !permissions.batteryOptimizationIgnored,
                accent = if (permissions.batteryOptimizationIgnored) Accent else Warning
            )
            Spacer(Modifier.height(14.dp))
            SettingLine(
                title = "Notifications",
                detail = if (permissions.notifications) "Permission granted" else "Open app notification settings to allow alerts",
                action = "OPEN SETTINGS",
                onClick = { PlatformUtils.openNotificationSettings(context) }
            )
        }

        GameZCard {
            SectionLabel("HELP & INFORMATION")
            Spacer(Modifier.height(10.dp))
            SettingLine(
                title = "Tutorials and app guide",
                detail = "Open the project guide and setup instructions.",
                action = "OPEN GUIDE",
                onClick = { PlatformUtils.openUrl(context, "https://github.com/Schiwi27790/fpsthebest/wiki") }
            )
            Spacer(Modifier.height(14.dp))
            SettingLine(
                title = "Frame generation status",
                detail = "Current build does not insert generated frames into other games. Refresh-rate requests are separate.",
                action = "READ STATUS",
                onClick = { PlatformUtils.openUrl(context, "https://github.com/Schiwi27790/fpsthebest/blob/main/docs/FRAME_GENERATION_STATUS.md") }
            )
            Spacer(Modifier.height(14.dp))
            SettingLine(
                title = "Source code",
                detail = "FPS The Best · Android companion app",
                action = "GITHUB",
                onClick = { PlatformUtils.openUrl(context, "https://github.com/Schiwi27790/fpsthebest") }
            )
        }

        if (status.isNotBlank()) {
            GameZCard {
                SectionLabel("LAST ACTION")
                Spacer(Modifier.height(6.dp))
                Text(status, style = MaterialTheme.typography.bodyMedium, color = White)
            }
        }

        Text(
            "Version 1.0.0 · com.fpsthebest.app",
            style = MaterialTheme.typography.labelSmall,
            color = Gray,
            modifier = Modifier.padding(bottom = 8.dp)
        )
    }
}

@Composable
private fun SettingLine(
    title: String,
    detail: String,
    action: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    accent: androidx.compose.ui.graphics.Color = Accent
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = White, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = Gray)
            }
            GameZButton(
                text = action,
                onClick = onClick,
                modifier = Modifier.width(128.dp),
                filled = enabled,
                accent = accent,
                enabled = enabled
            )
        }
    }
}
