package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.RemoteMatchRecord
import com.example.model.BlasterClass
import com.example.model.PlayerProfile
import com.example.ui.components.GlassCard
import com.example.ui.components.StatBarRow
import com.example.ui.components.StatTile
import com.example.ui.theme.AbyssNavy
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.HitEmerald
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.OnDarkPrimary
import com.example.ui.theme.OnDarkSecondary
import com.example.ui.theme.ShieldSky

@Composable
fun HomeScreen(
    profile: PlayerProfile,
    history: List<RemoteMatchRecord>,
    activeRoomCode: String?,
    roomPlayerCount: Int,
    onStartPractice: () -> Unit,
    onOpenLobby: () -> Unit,
    onOpenBadge: () -> Unit,
    onSelectBlaster: (BlasterClass) -> Unit
) {
    val totalTags = history.sumOf { it.tags.toInt() }
    val bestAcc = history.maxOfOrNull { it.accuracyPercent.toInt() } ?: 0
    val bestStreak = history.maxOfOrNull { it.bestStreak.toInt() } ?: 0

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top glassy header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "LASER TAG RIVALS",
                            style = MaterialTheme.typography.headlineLarge,
                            color = OnDarkPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (activeRoomCode != null) HitEmerald else HyperCyan)
                            )
                            Text(
                                text = if (activeRoomCode != null) {
                                    "ROOM $activeRoomCode • $roomPlayerCount ONLINE"
                                } else {
                                    "LTR • INTERNET MULTIPLAYER"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = HyperCyan
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenBadge,
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(
                            1.dp,
                            Brush.linearGradient(
                                colors = listOf(Color.White.copy(alpha = 0.45f), profile.team.color.copy(alpha = 0.6f))
                            )
                        ),
                        modifier = Modifier.testTag("home_callsign_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = "Open badge and profile",
                                tint = HyperCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = profile.callsign,
                                style = MaterialTheme.typography.labelLarge,
                                color = OnDarkPrimary
                            )
                        }
                    }
                }
            }

            // Glassy Hero Arena Banner
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(
                        1.2.dp,
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.50f),
                                HyperCyan.copy(alpha = 0.45f),
                                Color.White.copy(alpha = 0.10f)
                            )
                        )
                    ),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_arena_1797999534518),
                            contentDescription = "Laser tag arena banner",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            AbyssNavy.copy(alpha = 0.90f),
                                            Color(0xFF0A1E4D).copy(alpha = 0.68f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                            ) {
                                Text(
                                    text = "LIVE CAMERA • INTERNET ROOMS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HyperCyan,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "AIM. LOCK. TAG.",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = OnDarkPrimary
                                )
                                Text(
                                    text = "Play with friends anywhere over Wi-Fi or 4G/5G. No Bluetooth or hotspot needed.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OnDarkSecondary,
                                    maxLines = 2
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onOpenLobby,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = HyperCyan,
                                        contentColor = AbyssNavy
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("home_play_online_button")
                                ) {
                                    Icon(Icons.Rounded.Public, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("PLAY ONLINE", style = MaterialTheme.typography.labelLarge)
                                }
                                Surface(
                                    onClick = onStartPractice,
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("home_practice_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, tint = HyperCyan, modifier = Modifier.size(20.dp))
                                        Text("SOLO", style = MaterialTheme.typography.labelLarge, color = OnDarkPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Glassy Stats Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile("TAGS", totalTags.toString(), Icons.Rounded.GpsFixed, HyperCyan, Modifier.weight(1f))
                    StatTile("BEST ACC", "$bestAcc%", Icons.Rounded.TrackChanges, HitEmerald, Modifier.weight(1f))
                    StatTile("STREAK", bestStreak.toString(), Icons.Rounded.Whatshot, ShieldSky, Modifier.weight(1f))
                }
            }

            // Mode Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_rooms_card"),
                        accentColor = ElectricCobalt,
                        onClick = onOpenLobby
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Groups, "Online rooms", tint = HyperCyan)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("ONLINE ROOMS", style = MaterialTheme.typography.titleLarge, color = OnDarkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Share a 6-char room code over internet", style = MaterialTheme.typography.bodyMedium, color = OnDarkSecondary, maxLines = 2)
                    }

                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_badge_card"),
                        accentColor = HyperCyan,
                        onClick = onOpenBadge
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.QrCode2, "Target badge", tint = HyperCyan)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("TARGET BADGE", style = MaterialTheme.typography.titleLarge, color = OnDarkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Scannable QR ID for crit camera hits", style = MaterialTheme.typography.bodyMedium, color = OnDarkSecondary, maxLines = 2)
                    }
                }
            }

            // Blaster Loadout
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("BLASTER LOADOUT", style = MaterialTheme.typography.titleLarge, color = OnDarkPrimary)
                        Text("${profile.blaster.magSize} ROUNDS", style = MaterialTheme.typography.labelMedium, color = HyperCyan)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BlasterClass.entries.forEach { blaster ->
                            val selected = blaster == profile.blaster
                            Surface(
                                onClick = { onSelectBlaster(blaster) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) HyperCyan.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(
                                    width = if (selected) 1.4.dp else 1.dp,
                                    color = if (selected) HyperCyan else Color.White.copy(alpha = 0.18f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("blaster_chip_${blaster.code.lowercase()}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (selected) {
                                        Icon(Icons.Rounded.Bolt, null, tint = HyperCyan, modifier = Modifier.size(16.dp))
                                    }
                                    Text(
                                        text = blaster.code,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) HyperCyan else OnDarkSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    GlassCard(accentColor = HyperCyan) {
                        Text(profile.blaster.displayName, style = MaterialTheme.typography.titleLarge, color = HyperCyan)
                        Text(profile.blaster.summary, style = MaterialTheme.typography.bodyMedium, color = OnDarkSecondary)
                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatBarRow("POWER", profile.blaster.powerStat, HyperCyan)
                            StatBarRow("RATE", profile.blaster.rateStat, ShieldSky)
                            StatBarRow("RANGE", profile.blaster.rangeStat, HitEmerald)
                        }
                    }
                }
            }

            // Compact About Game Preview Card
            item {
                GlassCard(
                    accentColor = ShieldSky,
                    onClick = onOpenBadge,
                    modifier = Modifier.testTag("home_about_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = "About game", tint = HyperCyan)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ABOUT GAME", style = MaterialTheme.typography.labelLarge, color = OnDarkPrimary)
                            Text(
                                text = "Made by jawwad777nim@gmail.com with Gemini",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnDarkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text("VIEW", style = MaterialTheme.typography.labelLarge, color = HyperCyan)
                    }
                }
            }
        }
    }
}
