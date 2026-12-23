package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.QrBadgeGenerator
import com.example.model.PlayerProfile
import com.example.model.TargetColorPreset
import com.example.model.TeamSide
import com.example.ui.components.GlassCard
import com.example.ui.theme.AbyssNavy
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.OnDarkPrimary
import com.example.ui.theme.OnDarkSecondary
import com.example.ui.theme.ShieldSky

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BadgeScreen(
    profile: PlayerProfile,
    userEmail: String?,
    onSaveCallsign: (String) -> Unit,
    onSelectTeam: (TeamSide) -> Unit,
    onSelectTargetPreset: (TargetColorPreset) -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleTorch: () -> Unit,
    onSignOut: () -> Unit
) {
    var draftCallsign by remember(profile.callsign) { mutableStateOf(profile.callsign) }
    val qrBitmap = remember(profile.qrPayload) {
        QrBadgeGenerator.generateBadgeBitmap(profile.qrPayload, sizePx = 512)
    }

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
                        text = "BADGE & ABOUT",
                        style = MaterialTheme.typography.headlineLarge,
                        color = OnDarkPrimary
                    )
                    Text(
                        text = "Your scannable QR vest badge, blaster preferences, and game credits.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnDarkSecondary
                    )
                }
            }

            // QR Target Badge Display
            item {
                GlassCard(accentColor = profile.team.color) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(profile.team.color)
                            )
                            Text(
                                text = "${profile.callsign} • ${profile.team.label}",
                                style = MaterialTheme.typography.titleLarge,
                                color = HyperCyan
                            )
                        }

                        if (qrBitmap != null) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFFE8FAFF),
                                border = BorderStroke(3.dp, HyperCyan),
                                modifier = Modifier.size(204.dp)
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Scannable LTR target QR badge for ${profile.callsign}",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(10.dp)
                                )
                            }
                        }

                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.labelSmall,
                                color = OnDarkSecondary
                            )
                        }
                    }
                }
            }

            // Callsign & Team
            item {
                GlassCard {
                    Text("CALLSIGN", style = MaterialTheme.typography.labelLarge, color = HyperCyan)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = draftCallsign,
                            onValueChange = { if (it.length <= 14) draftCallsign = it.uppercase() },
                            singleLine = true,
                            placeholder = { Text("NOVA_01") },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = HyperCyan,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                                focusedTextColor = OnDarkPrimary,
                                unfocusedTextColor = OnDarkPrimary,
                                cursorColor = HyperCyan
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("callsign_input")
                        )
                        Button(
                            onClick = { onSaveCallsign(draftCallsign) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HyperCyan,
                                contentColor = AbyssNavy
                            ),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("save_callsign_button")
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = "Save callsign")
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("SQUAD COLOR", style = MaterialTheme.typography.labelLarge, color = HyperCyan)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TeamSide.entries.forEach { team ->
                            val selected = profile.team == team
                            Surface(
                                onClick = { onSelectTeam(team) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) team.color.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(
                                    if (selected) 1.4.dp else 1.dp,
                                    if (selected) team.color else Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("team_${team.tagCode.lowercase()}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(team.color)
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text(
                                        text = team.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) OnDarkPrimary else OnDarkSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Enemy Vest Target Presets
            item {
                GlassCard {
                    Text("ENEMY VEST COLOR PRESET", style = MaterialTheme.typography.labelLarge, color = HyperCyan)
                    Text(
                        text = "Pick the shirt/vest color rivals wear, or calibrate live inside the camera view.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnDarkSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TargetColorPreset.entries.forEach { preset ->
                            val selected = profile.customHue == null && profile.targetPreset == preset
                            Surface(
                                onClick = { onSelectTargetPreset(preset) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.07f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) preset.color else Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("preset_${preset.name.lowercase()}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(preset.color)
                                    )
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) OnDarkPrimary else OnDarkSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Feedback Toggles
            item {
                GlassCard {
                    Text("BLASTER FEEDBACK", style = MaterialTheme.typography.labelLarge, color = HyperCyan)
                    Spacer(Modifier.height(8.dp))
                    SettingSwitchRow(
                        title = "Blaster SFX Audio",
                        subtitle = "Synthesized laser shots, hit chimes & reload",
                        icon = Icons.Rounded.VolumeUp,
                        checked = profile.soundEnabled,
                        onToggle = onToggleSound,
                        testTag = "toggle_sound"
                    )
                    Spacer(Modifier.height(6.dp))
                    SettingSwitchRow(
                        title = "Recoil Haptics",
                        subtitle = "Vibration feedback when firing & taking hits",
                        icon = Icons.Rounded.Vibration,
                        checked = profile.hapticsEnabled,
                        onToggle = onToggleHaptics,
                        testTag = "toggle_haptics"
                    )
                    Spacer(Modifier.height(6.dp))
                    SettingSwitchRow(
                        title = "Flashlight Muzzle Pulse",
                        subtitle = "Flashes camera torch briefly when firing",
                        icon = Icons.Rounded.FlashlightOn,
                        checked = profile.torchFlashEnabled,
                        onToggle = onToggleTorch,
                        testTag = "toggle_torch"
                    )
                }
            }

            // About Game Section (explicitly requested by user)
            item {
                GlassCard(
                    accentColor = ShieldSky,
                    modifier = Modifier.testTag("about_game_section")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = "About game", tint = HyperCyan)
                        Text(
                            text = "ABOUT GAME",
                            style = MaterialTheme.typography.titleLarge,
                            color = HyperCyan
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Laser Tag Rivals (LTR)",
                        style = MaterialTheme.typography.titleMedium,
                        color = OnDarkPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Real-life camera laser tag game built for playing with friends over the internet — no Bluetooth or hotspot required.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnDarkSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, HyperCyan.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Creators credit",
                                tint = HyperCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Made by jawwad777nim@gmail.com with Gemini.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnDarkPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Version 2.0 • Online Glass Edition",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnDarkSecondary.copy(alpha = 0.8f)
                    )
                }
            }

            // Sign Out
            item {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, AlertCoral.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.Rounded.Logout, contentDescription = null, tint = AlertCoral, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("SIGN OUT", style = MaterialTheme.typography.labelLarge, color = AlertCoral)
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ElectricCobalt.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = HyperCyan, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = OnDarkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = OnDarkSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = AbyssNavy,
                checkedTrackColor = HyperCyan,
                uncheckedThumbColor = OnDarkSecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
