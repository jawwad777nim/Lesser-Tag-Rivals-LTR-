package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.RemoteMatchRecord
import com.example.ui.components.GlassCard
import com.example.ui.components.StatTile
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.HitEmerald
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.OnDarkPrimary
import com.example.ui.theme.OnDarkSecondary
import com.example.ui.theme.ShieldSky
import com.example.viewmodel.MatchHistoryUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatsScreen(
    uiState: MatchHistoryUiState,
    onClearHistory: (List<RemoteMatchRecord>) -> Unit
) {
    val history = (uiState as? MatchHistoryUiState.Success)?.items.orEmpty()
    val totalMatches = history.size
    val totalTags = history.sumOf { it.tags.toInt() }
    val avgAccuracy = if (history.isEmpty()) 0 else history.map { it.accuracyPercent.toInt() }.average().toInt()
    val wins = history.count { it.won }
    val dateFormat = remember { SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "MATCH LOGS",
                            style = MaterialTheme.typography.headlineLarge,
                            color = OnDarkPrimary
                        )
                        Text(
                            text = "Synced to your Google account over internet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnDarkSecondary
                        )
                    }
                    if (history.isNotEmpty()) {
                        IconButton(
                            onClick = { onClearHistory(history) },
                            modifier = Modifier.testTag("clear_stats_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Clear match history",
                                tint = OnDarkSecondary
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile("MATCHES", totalMatches.toString(), Icons.Rounded.History, ShieldSky, Modifier.weight(1f))
                    StatTile("TAGS", totalTags.toString(), Icons.Rounded.GpsFixed, HyperCyan, Modifier.weight(1f))
                    StatTile("AVG ACC", "$avgAccuracy%", Icons.Rounded.TrackChanges, HitEmerald, Modifier.weight(1f))
                }
            }

            item {
                GlassCard(accentColor = ElectricCobalt) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("ARENA VICTORIES", style = MaterialTheme.typography.labelLarge, color = OnDarkSecondary)
                            Text("$wins WINS", style = MaterialTheme.typography.displayMedium, color = HyperCyan)
                        }
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "Victories",
                            tint = HitEmerald,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
            }

            when (uiState) {
                is MatchHistoryUiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = HyperCyan)
                        }
                    }
                }
                is MatchHistoryUiState.Error -> {
                    item {
                        GlassCard(accentColor = AlertCoral) {
                            Text("Cloud Sync Error", style = MaterialTheme.typography.titleMedium, color = AlertCoral)
                            Text(uiState.message, style = MaterialTheme.typography.bodyMedium, color = OnDarkSecondary)
                        }
                    }
                }
                is MatchHistoryUiState.Success -> {
                    if (history.isEmpty()) {
                        item {
                            GlassCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GpsFixed,
                                        contentDescription = null,
                                        tint = HyperCyan.copy(alpha = 0.7f),
                                        modifier = Modifier.size(42.dp)
                                    )
                                    Text("NO COMBAT LOGS YET", style = MaterialTheme.typography.titleLarge, color = OnDarkPrimary)
                                    Text(
                                        text = "Play an online room match or solo camera range session to save your stats to the cloud.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = OnDarkSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        items(history, key = { it.id }) { record ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(
                                    1.dp,
                                    if (record.won) HitEmerald.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = record.modeLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (record.won) HitEmerald else HyperCyan
                                            )
                                            if (record.roomCode.isNotBlank()) {
                                                Text(
                                                    text = "#${record.roomCode}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = OnDarkSecondary
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${record.hits}/${record.shotsFired} hits • ${record.accuracyPercent}% acc • ${record.damageDealt} dmg",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = OnDarkSecondary
                                        )
                                        val timeDate = record.createdAt?.toDate() ?: Date()
                                        Text(
                                            text = dateFormat.format(timeDate),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OnDarkSecondary.copy(alpha = 0.72f)
                                        )
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "${record.tags}",
                                            style = MaterialTheme.typography.headlineLarge,
                                            color = OnDarkPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text("TAGS", style = MaterialTheme.typography.labelSmall, color = HyperCyan)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
