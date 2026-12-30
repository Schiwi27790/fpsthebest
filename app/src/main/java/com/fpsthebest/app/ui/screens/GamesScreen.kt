package com.fpsthebest.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fpsthebest.app.data.GameApp
import com.fpsthebest.app.data.GameProfile
import com.fpsthebest.app.ui.AppViewModel
import com.fpsthebest.app.ui.components.GameZButton
import com.fpsthebest.app.ui.components.GameZCard
import com.fpsthebest.app.ui.components.SectionLabel
import com.fpsthebest.app.ui.components.SegmentChip
import com.fpsthebest.app.ui.components.ToggleRow
import com.fpsthebest.app.ui.theme.Accent
import com.fpsthebest.app.ui.theme.Bg
import com.fpsthebest.app.ui.theme.Gray
import com.fpsthebest.app.ui.theme.SurfaceHigh
import com.fpsthebest.app.ui.theme.White

@Composable
fun GamesScreen(
    vm: AppViewModel,
    revision: Int
) {
    val games by vm.games.collectAsState()
    val gamesLoaded by vm.gamesLoaded.collectAsState()
    val selectedGame by vm.selectedGame.collectAsState()
    val autoMode = vm.prefs.autoMode
    val frameBoostStatus by vm.frameBoostStatus.collectAsState()

    val gamesValue = games
    val gamesLoadedValue = gamesLoaded
    val selectedGameValue = selectedGame

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Text(
            text = "GAMES",
            style = MaterialTheme.typography.headlineMedium,
            color = White,
            fontWeight = FontWeight.Black,
            modifier = Modifier.fillMaxWidth()
        )

        GameZCard {
            ToggleRow(
                title = "Automatic game detection",
                subtitle = "Show the HUD only while an enabled game is in the foreground. Usage access is required.",
                checked = autoMode,
                onCheckedChange = { vm.setAutoMode(it) }
            )
            if (frameBoostStatus.contains("Usage access")) {
                Spacer(Modifier.height(6.dp))
                Text(frameBoostStatus, style = MaterialTheme.typography.bodySmall, color = Gray)
            }
        }

        if (!gamesLoadedValue) {
            GameZCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.CircularProgressIndicator(color = Accent)
                    Spacer(Modifier.width(12.dp))
                    Text(text = "Loading games...", style = MaterialTheme.typography.bodyMedium, color = Gray)
                }
            }
        } else if (gamesValue.isEmpty()) {
            GameZCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = "🎮", fontSize = 48.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(text = "No games detected", style = MaterialTheme.typography.titleMedium, color = White)
                    Text(text = "Games must be categorized as CATEGORY_GAME in their manifest", style = MaterialTheme.typography.bodySmall, color = Gray, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
                }
            }
        } else {
            gamesValue.forEach { game ->
                GameZCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SurfaceHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                androidx.compose.material3.Text(text = "A", color = Gray, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text(text = game.label, style = MaterialTheme.typography.titleMedium, color = White)
                                Text(text = game.packageName, style = MaterialTheme.typography.bodySmall, color = Gray)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            val isSelected = selectedGameValue == game.packageName
                            val profile = vm.prefs.profileFor(game.packageName)
                            val autoEnabled = vm.prefs.autoFor(game.packageName)
                            
                            GameZButton(
                                text = if (isSelected) "SELECTED" else "SELECT",
                                onClick = { vm.selectGame(game.packageName) },
                                filled = isSelected,
                                modifier = Modifier.width(100.dp).height(36.dp),
                                accent = Accent
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SegmentChip(
                                    text = profile.label,
                                    selected = false,
                                    onClick = {
                                        val profiles = GameProfile.values()
                                        val next = profiles[(profiles.indexOf(profile) + 1) % profiles.size]
                                        vm.setProfile(game.packageName, next)
                                    }
                                )
                                // Simple toggle using a clickable row
                                Row(
                                    modifier = Modifier
                                        .clickable { vm.setGameAuto(game.packageName, !autoEnabled) }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = "Auto", style = MaterialTheme.typography.labelSmall, color = Gray)
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp, 20.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (autoEnabled) Accent else SurfaceHigh)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .offset(x = if (autoEnabled) 20.dp else 0.dp)
                                                .clip(CircleShape)
                                                .background(Bg)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Selected game launch
        selectedGameValue?.let { pkg ->
            val game = gamesValue.find { it.packageName == pkg }
            game?.let {
                GameZCard(borderColor = Accent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Ready to launch", style = MaterialTheme.typography.titleMedium, color = White)
                            Text(text = it.label, style = MaterialTheme.typography.bodySmall, color = Gray)
                        }
                        GameZButton(
                            text = "LAUNCH & BOOST",
                            onClick = { vm.launchGame(pkg) },
                            accent = Accent
                        )
                    }
                }
            }
        }
    }
}