package com.example.data

import androidx.annotation.Keep
import com.example.model.BlasterClass
import com.example.model.DetectionMode
import com.example.model.MatchMode
import com.example.model.RoomPlayer
import com.example.model.TargetColorPreset
import com.example.model.TeamSide
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class RemoteMatchRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val modeLabel: String = "",
    val roomCode: String = "",
    val tags: Long = 0L,
    val hits: Long = 0L,
    val shotsFired: Long = 0L,
    val accuracyPercent: Long = 0L,
    val damageDealt: Long = 0L,
    val deaths: Long = 0L,
    val bestStreak: Long = 0L,
    val rivalCount: Long = 0L,
    val won: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteCombatEvent(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val kind: String = "HIT",
    val shooterUid: String = "",
    val shooterCallsign: String = "",
    val targetUid: String = "",
    val damage: Long = 0L,
    val crit: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class OnlineRoomState(
    val roomCode: String = "",
    val hostUid: String = "",
    val hostCallsign: String = "",
    val mode: MatchMode = MatchMode.FREE_FOR_ALL,
    val detectionMode: DetectionMode = DetectionMode.DUAL,
    val durationSec: Int = 180,
    val status: String = "WAITING",
    val memberUids: List<String> = emptyList(),
    val players: List<RoomPlayer> = emptyList(),
    val matchStartedAtMs: Long? = null
) {
    val isHost: (String) -> Boolean = { uid -> hostUid == uid }
    val isActive: Boolean get() = status == "ACTIVE"
    val isEnded: Boolean get() = status == "ENDED"
}

internal fun safeTeam(raw: String?): TeamSide =
    TeamSide.entries.firstOrNull { it.name == raw } ?: TeamSide.COBALT

internal fun safeBlaster(raw: String?): BlasterClass =
    BlasterClass.entries.firstOrNull { it.name == raw } ?: BlasterClass.PULSE

internal fun safePreset(raw: String?): TargetColorPreset =
    TargetColorPreset.entries.firstOrNull { it.name == raw } ?: TargetColorPreset.CRIMSON

internal fun safeMatchMode(raw: String?): MatchMode =
    MatchMode.entries.firstOrNull { it.name == raw } ?: MatchMode.FREE_FOR_ALL

internal fun safeDetectionMode(raw: String?): DetectionMode =
    DetectionMode.entries.firstOrNull { it.name == raw } ?: DetectionMode.DUAL
