package com.example.model

import androidx.compose.ui.graphics.Color
import java.util.UUID

enum class TeamSide(val label: String, val accentHex: Long, val tagCode: String) {
    COBALT("COBALT", 0xFF1E6BFF, "BLU"),
    HYPER_CYAN("ICE CYAN", 0xFF00E5FF, "CYN");

    val color: Color get() = Color(accentHex)
}

enum class BlasterClass(
    val displayName: String,
    val code: String,
    val damage: Int,
    val critDamage: Int,
    val magSize: Int,
    val reloadMs: Long,
    val fireCooldownMs: Long,
    val summary: String,
    val powerStat: Float,
    val rateStat: Float,
    val rangeStat: Float
) {
    PULSE(
        displayName = "PULSE MK-4",
        code = "PLS",
        damage = 25,
        critDamage = 40,
        magSize = 12,
        reloadMs = 1350L,
        fireCooldownMs = 260L,
        summary = "Balanced beam. Reliable lock & quick recharge.",
        powerStat = 0.65f,
        rateStat = 0.72f,
        rangeStat = 0.75f
    ),
    STRIKER(
        displayName = "STRIKER SMG",
        code = "STR",
        damage = 17,
        critDamage = 28,
        magSize = 20,
        reloadMs = 1600L,
        fireCooldownMs = 140L,
        summary = "Rapid plasma bursts for close-quarters chases.",
        powerStat = 0.45f,
        rateStat = 0.96f,
        rangeStat = 0.55f
    ),
    RAIL(
        displayName = "VECTRA RAIL",
        code = "RAL",
        damage = 50,
        critDamage = 85,
        magSize = 5,
        reloadMs = 1950L,
        fireCooldownMs = 620L,
        summary = "Heavy cobalt lance. Devastating QR badge crits.",
        powerStat = 0.98f,
        rateStat = 0.35f,
        rangeStat = 0.96f
    )
}

enum class TargetColorPreset(
    val label: String,
    val hueCenter: Float,
    val hueTolerance: Float,
    val minSat: Float,
    val swatchHex: Long
) {
    CRIMSON("CRIMSON VEST", 0f, 18f, 0.36f, 0xFFFF2E55),
    VOLT_ORANGE("VOLT ORANGE", 24f, 16f, 0.38f, 0xFFFF7A00),
    SOLAR_YELLOW("SOLAR YELLOW", 55f, 16f, 0.36f, 0xFFFFD60A),
    NEON_GREEN("NEON GREEN", 122f, 24f, 0.32f, 0xFF00E676),
    ELECTRIC_BLUE("ELECTRIC BLUE", 215f, 24f, 0.32f, 0xFF2979FF),
    CYBER_MAGENTA("CYBER MAGENTA", 312f, 22f, 0.34f, 0xFFFF2ED1);

    val color: Color get() = Color(swatchHex)
}

enum class DetectionMode(val label: String, val subtitle: String) {
    DUAL("DUAL LOCK", "Shirt color + QR Badge"),
    COLOR_LOCK("VEST COLOR", "Locks onto enemy color"),
    QR_BADGE("QR BADGE", "Verified player tag")
}

enum class MatchMode(val label: String, val shortLabel: String) {
    FREE_FOR_ALL("FREE-FOR-ALL", "FFA"),
    TEAM_CLASH("TEAM CLASH", "TDM"),
    PRACTICE("RANGE PRACTICE", "SOLO")
}

data class PlayerProfile(
    val playerId: String = "LTR-${UUID.randomUUID().toString().take(6).uppercase()}",
    val callsign: String = "NOVA_01",
    val team: TeamSide = TeamSide.COBALT,
    val blaster: BlasterClass = BlasterClass.PULSE,
    val targetPreset: TargetColorPreset = TargetColorPreset.CRIMSON,
    val customHue: Float? = null,
    val customSat: Float? = null,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val torchFlashEnabled: Boolean = false
) {
    val activeHue: Float get() = customHue ?: targetPreset.hueCenter
    val activeMinSat: Float get() = customSat ?: targetPreset.minSat
    val activeHueTolerance: Float get() = if (customHue != null) 20f else targetPreset.hueTolerance
    val qrPayload: String get() = "LTR:$playerId:${callsign.replace(":", "")}:${team.tagCode}"
}

data class MatchConfig(
    val mode: MatchMode = MatchMode.FREE_FOR_ALL,
    val durationSec: Int = 180,
    val maxHealth: Int = 100,
    val detectionMode: DetectionMode = DetectionMode.DUAL
)

data class RoomPlayer(
    val userId: String,
    val callsign: String,
    val team: TeamSide,
    val blaster: BlasterClass = BlasterClass.PULSE,
    val health: Int = 100,
    val tags: Int = 0,
    val hits: Int = 0,
    val shots: Int = 0,
    val deaths: Int = 0,
    val streak: Int = 0
)

data class TargetLockResult(
    val colorMatchRatio: Float = 0f,
    val sampledHue: Float = 0f,
    val sampledSat: Float = 0f,
    val sampledVal: Float = 0f,
    val qrPlayerId: String? = null,
    val qrCallsign: String? = null,
    val qrTeamCode: String? = null,
    val lockStrength: Float = 0f,
    val isLocked: Boolean = false
) {
    val isQrVerified: Boolean get() = qrPlayerId != null
}

enum class FeedKind {
    TAG,
    HIT,
    DAMAGE,
    SYSTEM
}

data class FeedEvent(
    val id: String = UUID.randomUUID().toString(),
    val message: String,
    val kind: FeedKind,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ArenaState(
    val isActive: Boolean = false,
    val config: MatchConfig = MatchConfig(),
    val remainingSec: Int = 180,
    val health: Int = 100,
    val maxHealth: Int = 100,
    val ammo: Int = 12,
    val maxAmmo: Int = 12,
    val isReloading: Boolean = false,
    val isRespawning: Boolean = false,
    val respawnSec: Int = 0,
    val shotsFired: Int = 0,
    val hitsLanded: Int = 0,
    val tagsScored: Int = 0,
    val damageDealt: Int = 0,
    val deaths: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val lastShotAtMs: Long = 0L,
    val lastHitAtMs: Long = 0L,
    val lastHitCrit: Boolean = false,
    val lastDamageAtMs: Long = 0L,
    val lastHitLabel: String = "",
    val targetLock: TargetLockResult = TargetLockResult(),
    val feed: List<FeedEvent> = emptyList(),
    val cameraReady: Boolean = false
) {
    val accuracyPercent: Int
        get() = if (shotsFired == 0) 0 else ((hitsLanded * 100f) / shotsFired).toInt().coerceIn(0, 100)
}

data class MatchSummary(
    val modeLabel: String,
    val tags: Int,
    val hits: Int,
    val shots: Int,
    val accuracy: Int,
    val damageDealt: Int,
    val deaths: Int,
    val bestStreak: Int,
    val rivalCount: Int,
    val won: Boolean
)
