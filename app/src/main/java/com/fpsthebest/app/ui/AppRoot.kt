package com.fpsthebest.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fpsthebest.app.ui.screens.BoosterScreen
import com.fpsthebest.app.ui.screens.EngineScreen
import com.fpsthebest.app.ui.screens.GamesScreen
import com.fpsthebest.app.ui.screens.MetricsScreen
import com.fpsthebest.app.ui.screens.SettingsScreen
import com.fpsthebest.app.ui.theme.Accent
import com.fpsthebest.app.ui.theme.Bg
import com.fpsthebest.app.ui.theme.Gray
import com.fpsthebest.app.ui.theme.SurfaceDark
import com.fpsthebest.app.ui.theme.SurfaceHigh
import com.fpsthebest.app.ui.theme.White

private data class TabItem(val label: String, val icon: ImageVector, val contentDescription: String)

private val Tabs = listOf(
    TabItem("Engine", Icons.Rounded.Dashboard, "Engine"),
    TabItem("Booster", Icons.Rounded.RocketLaunch, "Booster"),
    TabItem("Metrics", Icons.Rounded.MonitorHeart, "Metrics"),
    TabItem("Games", Icons.Rounded.SportsEsports, "Games")
)

@Composable
fun AppRoot(vm: AppViewModel = viewModel()) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val revision by vm.revision.collectAsStateWithLifecycle()
    val permissions by vm.permissions.collectAsStateWithLifecycle()
    val frameBoostStatus by vm.frameBoostStatus.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshStatic()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            when (selectedTab) {
                0 -> EngineScreen(vm = vm, revision = revision)
                1 -> BoosterScreen(vm = vm, revision = revision)
                2 -> MetricsScreen(vm = vm, revision = revision)
                3 -> GamesScreen(vm = vm, revision = revision)
                else -> SettingsScreen(vm = vm, revision = revision, permissions = permissions)
            }
        }

        // Floating bottom dock
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(SurfaceDark.copy(alpha = 0.95f))
                    .border(1.dp, com.fpsthebest.app.ui.theme.SurfaceBorder, RoundedCornerShape(32.dp))
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Tabs.forEachIndexed { index, tab ->
                        val isSelected = selectedTab == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(if (isSelected) Accent else Color.Transparent)
                                .padding(horizontal = 4.dp)
                                .clickable { selectedTab = index },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.contentDescription,
                                tint = if (isSelected) Bg else Gray,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}