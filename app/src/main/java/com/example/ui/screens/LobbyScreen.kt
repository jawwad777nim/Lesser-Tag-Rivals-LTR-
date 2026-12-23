package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.OnlineRoomState
import com.example.model.DetectionMode
import com.example.model.MatchConfig
import com.example.model.MatchMode
import com.example.model.PlayerProfile
import com.example.ui.components.GlassCard
import com.example.ui.components.RadarSweepCanvas
import com.example.ui.theme.AbyssNavy
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.HitEmerald
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.OnDarkPrimary
import com.example.ui.theme.OnDarkSecondary

@Composable
fun LobbyScreen(
    currentUserId: String,
    profile: PlayerProfile,
    matchConfig: MatchConfig,
    roomState: OnlineRoomState?,
    statusText: String,
    errorText: String?,
    isBusy: Boolean,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onLeaveRoom: () -> Unit,
    onSetMode: (MatchMode) -> Unit,
    onSetDuration: (Int) -> Unit,
    onSetDetection: (DetectionMode) -> Unit,
    onLaunchArena: (Boolean) -> Unit
) {
    var joinCode by remember { mutableStateOf("") }
    var copiedNotice by remember { mutableStateOf(false) }
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    val isHost = roomState == null || roomState.hostUid == currentUserId

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "ONLINE ROOMS",
                        style = MaterialTheme.typography.headlineLarge,
                        color = OnDarkPrimary
                    )
                    Text(
                        text = "Play anywhere over Wi-Fi or mobile data. No Bluetooth, no hotspot needed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnDarkSecondary
                    )
                }
            }

            // Glassy Internet Room Connection Card
            item {
                GlassCard(accentColor = if (roomState != null) HitEmerald else HyperCyan) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            RadarSweepCanvas(
                                active = roomState != null || isBusy,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        if (roomState != null) {
                            // Big Frosted Room Code Pill
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, HyperCyan.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column {
                                        Text("ROOM CODE", style = MaterialTheme.typography.labelSmall, color = OnDarkSecondary)
                                        Text(
                                            text = roomState.roomCode,
                                            style = MaterialTheme.typography.headlineLarge,
                                            color = HyperCyan,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(roomState.roomCode))
                                            copiedNotice = true
                                        },
                                        modifier = Modifier.testTag("copy_room_code_button")
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy room code", tint = HyperCyan)
                                    }
                                }
                            }
                            if (copiedNotice) {
                                Text("Code copied — share with friends!", style = MaterialTheme.typography.labelSmall, color = HitEmerald)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.08f)
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (roomState != null) HitEmerald else HyperCyan,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        if (!errorText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AlertCoral.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, AlertCoral.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AlertCoral,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (roomState == null) {
                            Button(
                                onClick = onCreateRoom,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = HyperCyan,
                                    contentColor = AbyssNavy
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("lobby_create_room_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(Modifier.size(20.dp), AbyssNavy, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("CREATE ONLINE ROOM", style = MaterialTheme.typography.labelLarge)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = joinCode,
                                    onValueChange = { if (it.length <= 8) joinCode = it.uppercase() },
                                    singleLine = true,
                                    placeholder = { Text("ENTER CODE") },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = HyperCyan,
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                                        focusedTextColor = OnDarkPrimary,
                                        unfocusedTextColor = OnDarkPrimary,
                                        cursorColor = HyperCyan
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("lobby_join_code_input")
                                )
                                Button(
                                    onClick = { onJoinRoom(joinCode) },
                                    enabled = !isBusy && joinCode.trim().length >= 4,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElectricCobalt,
                                        contentColor = OnDarkPrimary
                                    ),
                                    modifier = Modifier
                                        .height(54.dp)
                                        .testTag("lobby_join_room_button")
                                ) {
                                    Icon(Icons.Rounded.Login, contentDescription = "Join room", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("JOIN", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = onLeaveRoom,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, AlertCoral.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("lobby_leave_room_button")
                            ) {
                                Icon(Icons.Rounded.ExitToApp, null, tint = AlertCoral, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text(
                                    text = if (isHost) "CLOSE ROOM" else "LEAVE ROOM",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AlertCoral
                                )
                            }
                        }
                    }
                }
            }

            // Live Online Squad Roster
            item {
                GlassCard(accentColor = ElectricCobalt) {
                    val players = roomState?.players.orEmpty()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PLAYERS ONLINE (${if (players.isEmpty()) 1 else players.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = OnDarkPrimary
                        )
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = HyperCyan)
                    }
                    Spacer(Modifier.height(10.dp))

                    if (players.isEmpty()) {
                        PlayerGlassRow(
                            callsign = "${profile.callsign} (YOU)",
                            teamLabel = profile.team.label,
                            accent = profile.team.color,
                            badge = "READY",
                            badgeColor = HitEmerald
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Create a room above and send the 6-character code to friends, or launch Solo Camera Range below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnDarkSecondary
                        )
                    } else {
                        players.forEach { p ->
                            PlayerGlassRow(
                                callsign = if (p.userId == currentUserId) "${p.callsign} (YOU)" else p.callsign,
                                teamLabel = "${p.team.label} • ${p.blaster.code}",
                                accent = p.team.color,
                                badge = if (p.userId == roomState?.hostUid) "HOST" else "ONLINE",
                                badgeColor = if (p.userId == roomState?.hostUid) HyperCyan else HitEmerald
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }

            // Match Configuration
            item {
                GlassCard {
                    Text(
                        text = if (isHost) "MATCH RULES" else "MATCH RULES (HOST CONTROLLED)",
                        style = MaterialTheme.typography.labelLarge,
                        color = HyperCyan
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(MatchMode.FREE_FOR_ALL, MatchMode.TEAM_CLASH).forEach { mode ->
                            val selected = matchConfig.mode == mode
                            Surface(
                                onClick = { if (isHost) onSetMode(mode) },
                                enabled = isHost,
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) HyperCyan.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, if (selected) HyperCyan else Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("mode_${mode.shortLabel.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) HyperCyan else OnDarkSecondary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("TIMER", style = MaterialTheme.typography.labelLarge, color = HyperCyan)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(120 to "2 MIN", 180 to "3 MIN", 300 to "5 MIN").forEach { (sec, label) ->
                            val selected = matchConfig.durationSec == sec
                            Surface(
                                onClick = { if (isHost) onSetDuration(sec) },
                                enabled = isHost,
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) HyperCyan.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, if (selected) HyperCyan else Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("duration_$sec")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) HyperCyan else OnDarkSecondary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("HIT DETECTION", style = MaterialTheme.typography.labelLarge, color = HyperCyan)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetectionMode.entries.forEach { dMode ->
                            val selected = matchConfig.detectionMode == dMode
                            Surface(
                                onClick = { if (isHost) onSetDetection(dMode) },
                                enabled = isHost,
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) HyperCyan.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, if (selected) HyperCyan else Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("detect_${dMode.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                    Text(
                                        text = dMode.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) HyperCyan else OnDarkSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Launch Button
            item {
                val canStartOnline = roomState != null && isHost
                Button(
                    onClick = { onLaunchArena(!canStartOnline) },
                    enabled = roomState == null || isHost,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HyperCyan,
                        contentColor = AbyssNavy
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("lobby_launch_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = when {
                            roomState != null && !isHost -> "WAITING FOR HOST TO START..."
                            canStartOnline -> "START ONLINE MATCH (${roomState.players.size})"
                            else -> "LAUNCH SOLO CAMERA RANGE"
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerGlassRow(
    callsign: String,
    teamLabel: String,
    accent: Color,
    badge: String,
    badgeColor: Color
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.07f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(callsign, style = MaterialTheme.typography.titleMedium, color = OnDarkPrimary)
                Text(teamLabel, style = MaterialTheme.typography.labelSmall, color = OnDarkSecondary)
            }
            Text(badge, style = MaterialTheme.typography.labelMedium, color = badgeColor, fontWeight = FontWeight.Bold)
        }
    }
}
