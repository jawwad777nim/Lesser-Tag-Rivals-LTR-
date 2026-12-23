package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.OnlineArenaRepository
import com.example.data.OnlineRoomState
import com.example.data.RemoteCombatEvent
import com.example.data.RemoteMatchRecord
import com.example.engine.BlasterAudioEngine
import com.example.engine.HapticEngine
import com.example.model.ArenaState
import com.example.model.BlasterClass
import com.example.model.DetectionMode
import com.example.model.FeedEvent
import com.example.model.FeedKind
import com.example.model.MatchConfig
import com.example.model.MatchMode
import com.example.model.MatchSummary
import com.example.model.PlayerProfile
import com.example.model.TargetColorPreset
import com.example.model.TargetLockResult
import com.example.model.TeamSide
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface MatchHistoryUiState {
    data object Loading : MatchHistoryUiState
    data class Success(val items: List<RemoteMatchRecord>) : MatchHistoryUiState
    data class Error(val message: String) : MatchHistoryUiState
}

class LtrViewModel(
    private val repository: OnlineArenaRepository,
    val currentUserId: String,
    defaultCallsign: String,
    private val audioEngine: BlasterAudioEngine,
    private val hapticEngine: HapticEngine
) : ViewModel() {

    private val _profile = MutableStateFlow(
        PlayerProfile(
            playerId = currentUserId,
            callsign = defaultCallsign
        )
    )
    val profile: StateFlow<PlayerProfile> = _profile.asStateFlow()

    val matchHistoryState: StateFlow<MatchHistoryUiState> =
        repository.observeMatchHistory(currentUserId)
            .map<List<RemoteMatchRecord>, MatchHistoryUiState> { MatchHistoryUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing match history", root)
                emit(MatchHistoryUiState.Error(root.message ?: "Unable to sync match logs"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = MatchHistoryUiState.Loading
            )

    private val _roomState = MutableStateFlow<OnlineRoomState?>(null)
    val roomState: StateFlow<OnlineRoomState?> = _roomState.asStateFlow()

    private val _roomStatus = MutableStateFlow("Create or join a room code over internet")
    val roomStatus: StateFlow<String> = _roomStatus.asStateFlow()

    private val _roomError = MutableStateFlow<String?>(null)
    val roomError: StateFlow<String?> = _roomError.asStateFlow()

    private val _isRoomBusy = MutableStateFlow(false)
    val isRoomBusy: StateFlow<Boolean> = _isRoomBusy.asStateFlow()

    private val _matchConfig = MutableStateFlow(MatchConfig())
    val matchConfig: StateFlow<MatchConfig> = _matchConfig.asStateFlow()

    private val _arenaState = MutableStateFlow(ArenaState())
    val arenaState: StateFlow<ArenaState> = _arenaState.asStateFlow()

    private val _matchSummary = MutableStateFlow<MatchSummary?>(null)
    val matchSummary: StateFlow<MatchSummary?> = _matchSummary.asStateFlow()

    private val _torchPulse = MutableStateFlow(false)
    val torchPulse: StateFlow<Boolean> = _torchPulse.asStateFlow()

    private val _shouldEnterArena = MutableStateFlow(false)
    val shouldEnterArena: StateFlow<Boolean> = _shouldEnterArena.asStateFlow()

    private var roomObserveJob: Job? = null
    private var eventsObserveJob: Job? = null
    private var timerJob: Job? = null
    private var reloadJob: Job? = null
    private var respawnJob: Job? = null
    private val processedEventIds = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(defaultCallsign)
                .onSuccess { loaded ->
                    _profile.value = loaded
                    audioEngine.enabled = loaded.soundEnabled
                    hapticEngine.enabled = loaded.hapticsEnabled
                }
                .onFailure {
                    Log.w(TAG, "Using default profile while offline: ${it.message}")
                }
        }
    }

    // --- Profile & Loadout ---
    fun setCallsign(name: String) {
        val clean = name.trim().uppercase().replace(":", "").take(14).ifBlank { "NOVA_01" }
        updateProfile { it.copy(callsign = clean) }
    }

    fun setTeam(team: TeamSide) {
        updateProfile { it.copy(team = team) }
    }

    fun setBlaster(blaster: BlasterClass) {
        updateProfile { it.copy(blaster = blaster) }
    }

    fun setTargetPreset(preset: TargetColorPreset) {
        updateProfile { it.copy(targetPreset = preset, customHue = null, customSat = null) }
    }

    fun calibrateCurrentReticleColor() {
        val lock = _arenaState.value.targetLock
        if (lock.sampledSat < 0.14f) {
            pushFeed("Aim at a colored shirt or target first", FeedKind.SYSTEM)
            return
        }
        val sat = (lock.sampledSat * 0.68f).coerceIn(0.22f, 0.65f)
        updateProfile { it.copy(customHue = lock.sampledHue, customSat = sat) }
        hapticEngine.reloadClick()
        pushFeed("TARGET CALIBRATED (${lock.sampledHue.toInt()}°)", FeedKind.SYSTEM)
    }

    fun toggleSound() {
        updateProfile { it.copy(soundEnabled = !it.soundEnabled) }
    }

    fun toggleHaptics() {
        updateProfile { it.copy(hapticsEnabled = !it.hapticsEnabled) }
    }

    fun toggleTorchFlash() {
        updateProfile { it.copy(torchFlashEnabled = !it.torchFlashEnabled) }
    }

    private fun updateProfile(transform: (PlayerProfile) -> PlayerProfile) {
        val next = transform(_profile.value)
        _profile.value = next
        audioEngine.enabled = next.soundEnabled
        hapticEngine.enabled = next.hapticsEnabled

        viewModelScope.launch {
            repository.saveUserProfile(next)
            val activeRoom = _roomState.value
            if (activeRoom != null && activeRoom.status == "WAITING") {
                val arena = _arenaState.value
                repository.updateMyRoomPlayer(
                    roomCode = activeRoom.roomCode,
                    profile = next,
                    health = arena.health,
                    tags = arena.tagsScored,
                    hits = arena.hitsLanded,
                    shots = arena.shotsFired,
                    deaths = arena.deaths,
                    streak = arena.streak
                )
            }
        }
    }

    // --- Match Settings & Online Internet Rooms ---
    fun setMatchMode(mode: MatchMode) {
        val updated = _matchConfig.value.copy(mode = mode)
        _matchConfig.value = updated
        pushRoomSettingsIfHost(updated)
    }

    fun setDurationSec(durationSec: Int) {
        val updated = _matchConfig.value.copy(durationSec = durationSec)
        _matchConfig.value = updated
        pushRoomSettingsIfHost(updated)
    }

    fun setDetectionMode(mode: DetectionMode) {
        val updated = _matchConfig.value.copy(detectionMode = mode)
        _matchConfig.value = updated
        pushRoomSettingsIfHost(updated)
    }

    private fun pushRoomSettingsIfHost(config: MatchConfig) {
        val room = _roomState.value ?: return
        if (room.hostUid == currentUserId && room.status == "WAITING") {
            viewModelScope.launch {
                repository.updateRoomSettings(room.roomCode, config)
            }
        }
    }

    fun createOnlineRoom() {
        _isRoomBusy.value = true
        _roomError.value = null
        viewModelScope.launch {
            repository.createRoom(_profile.value, _matchConfig.value)
                .onSuccess { code ->
                    _roomStatus.value = "Room $code live! Share code with friends."
                    attachRoomListeners(code)
                }
                .onFailure { err ->
                    _roomError.value = err.message ?: "Could not create room"
                }
            _isRoomBusy.value = false
        }
    }

    fun joinOnlineRoom(codeInput: String) {
        val code = codeInput.trim().uppercase()
        if (code.length < 4) {
            _roomError.value = "Enter a 6-character room code"
            return
        }
        _isRoomBusy.value = true
        _roomError.value = null
        viewModelScope.launch {
            repository.joinRoom(code, _profile.value)
                .onSuccess { joinedCode ->
                    _roomStatus.value = "Joined room $joinedCode over internet"
                    attachRoomListeners(joinedCode)
                }
                .onFailure { err ->
                    _roomError.value = err.message ?: "Could not join room"
                }
            _isRoomBusy.value = false
        }
    }

    fun clearRoomError() {
        _roomError.value = null
    }

    fun leaveOnlineRoom() {
        val room = _roomState.value ?: return
        val isHost = room.hostUid == currentUserId
        detachRoomListeners()
        _roomState.value = null
        _roomStatus.value = "Left room — ready to create or join"
        viewModelScope.launch {
            repository.leaveRoom(room.roomCode, isHost)
        }
    }

    private fun attachRoomListeners(roomCode: String) {
        detachRoomListeners()
        processedEventIds.clear()

        roomObserveJob = viewModelScope.launch {
            repository.observeRoom(roomCode)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    _roomError.value = fsError?.message ?: error.message ?: "Lost room connection"
                }
                .collect { room ->
                    if (room == null) {
                        _roomState.value = null
                        _roomStatus.value = "Host closed the room"
                        detachRoomListeners()
                        return@collect
                    }
                    val prevStatus = _roomState.value?.status
                    _roomState.value = room
                    _matchConfig.update {
                        it.copy(
                            mode = room.mode,
                            detectionMode = room.detectionMode,
                            durationSec = room.durationSec
                        )
                    }
                    _roomStatus.value = when (room.status) {
                        "WAITING" -> "${room.players.size} player(s) in Room ${room.roomCode}"
                        "ACTIVE" -> "LIVE ONLINE • ${room.players.size} player(s)"
                        else -> "Match ended"
                    }

                    if (prevStatus != "ACTIVE" && room.status == "ACTIVE" && !_arenaState.value.isActive) {
                        beginArena(
                            MatchConfig(
                                mode = room.mode,
                                durationSec = room.durationSec,
                                maxHealth = 100,
                                detectionMode = room.detectionMode
                            )
                        )
                        _shouldEnterArena.value = true
                    } else if (room.status == "ENDED" && _arenaState.value.isActive) {
                        finishMatch(endRoomIfHost = false)
                    }
                }
        }

        eventsObserveJob = viewModelScope.launch {
            repository.observeIncomingEvents(roomCode, currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Combat events stream interrupted", fsError ?: error)
                }
                .collect { events ->
                    events.forEach { ev ->
                        if (ev.id.isNotBlank() && processedEventIds.add(ev.id)) {
                            handleIncomingCombatEvent(ev)
                        }
                    }
                }
        }
    }

    private fun detachRoomListeners() {
        roomObserveJob?.cancel()
        eventsObserveJob?.cancel()
        roomObserveJob = null
        eventsObserveJob = null
    }

    // --- Arena Combat Lifecycle ---
    fun startMatch(practiceMode: Boolean = false) {
        val room = _roomState.value
        val activeConfig = if (practiceMode || room == null) {
            _matchConfig.value.copy(mode = MatchMode.PRACTICE)
        } else {
            MatchConfig(
                mode = room.mode,
                durationSec = room.durationSec,
                maxHealth = 100,
                detectionMode = room.detectionMode
            )
        }

        if (!practiceMode && room != null && room.hostUid == currentUserId && room.status == "WAITING") {
            viewModelScope.launch {
                repository.startRoomMatch(room.roomCode)
            }
        }
        beginArena(activeConfig)
    }

    fun consumeEnterArenaTrigger() {
        _shouldEnterArena.value = false
    }

    fun dismissMatchSummary() {
        _matchSummary.value = null
    }

    private fun beginArena(config: MatchConfig) {
        timerJob?.cancel()
        reloadJob?.cancel()
        respawnJob?.cancel()
        _matchSummary.value = null
        val blaster = _profile.value.blaster

        _arenaState.value = ArenaState(
            isActive = true,
            config = config,
            remainingSec = config.durationSec,
            health = config.maxHealth,
            maxHealth = config.maxHealth,
            ammo = blaster.magSize,
            maxAmmo = blaster.magSize,
            feed = listOf(
                FeedEvent(
                    message = if (config.mode == MatchMode.PRACTICE) {
                        "SOLO RANGE ONLINE"
                    } else {
                        "ONLINE MATCH LIVE • ${config.mode.shortLabel}"
                    },
                    kind = FeedKind.SYSTEM
                )
            )
        )

        timerJob = viewModelScope.launch {
            while (_arenaState.value.isActive && _arenaState.value.remainingSec > 0) {
                delay(1000L)
                _arenaState.update { it.copy(remainingSec = (it.remainingSec - 1).coerceAtLeast(0)) }
            }
            if (_arenaState.value.isActive) {
                finishMatch(endRoomIfHost = true)
            }
        }
    }

    fun exitArenaEarly() {
        if (_arenaState.value.isActive) {
            finishMatch(endRoomIfHost = false)
        }
    }

    fun updateTargetLock(lock: TargetLockResult) {
        _arenaState.update { it.copy(targetLock = lock) }
    }

    fun updateCameraReady(ready: Boolean) {
        _arenaState.update { it.copy(cameraReady = ready) }
    }

    fun fireBlaster() {
        val state = _arenaState.value
        val now = System.currentTimeMillis()
        val profile = _profile.value
        val blaster = profile.blaster

        if (!state.isActive || state.isRespawning || state.isReloading) return
        if (now - state.lastShotAtMs < blaster.fireCooldownMs) return

        if (state.ammo <= 0) {
            audioEngine.playEmptyClick()
            hapticEngine.reloadClick()
            reloadBlaster()
            return
        }

        val pitch = when (blaster) {
            BlasterClass.PULSE -> 1.0f
            BlasterClass.STRIKER -> 1.28f
            BlasterClass.RAIL -> 0.72f
        }
        audioEngine.playLaserShot(pitch)
        hapticEngine.recoilPulse()
        if (profile.torchFlashEnabled) {
            viewModelScope.launch {
                _torchPulse.value = true
                delay(45L)
                _torchPulse.value = false
            }
        }

        val lock = state.targetLock
        val validTarget = when {
            !lock.isLocked -> false
            lock.isQrVerified && lock.qrPlayerId == currentUserId -> false
            state.config.mode == MatchMode.TEAM_CLASH && lock.qrTeamCode == profile.team.tagCode -> false
            else -> true
        }

        val isCrit = validTarget && lock.isQrVerified
        val damage = if (isCrit) blaster.critDamage else blaster.damage
        val newAmmo = state.ammo - 1

        _arenaState.update {
            it.copy(
                ammo = newAmmo,
                shotsFired = it.shotsFired + 1,
                lastShotAtMs = now
            )
        }

        if (validTarget) {
            val isSolo = state.config.mode == MatchMode.PRACTICE
            val activeRoom = _roomState.value
            val rivalTarget = if (!isSolo && activeRoom != null) {
                resolveTargetRival(activeRoom, lock, profile.team.name, state.config.mode)
            } else {
                null
            }

            val targetName = lock.qrCallsign ?: rivalTarget?.callsign ?: "VEST TARGET"
            audioEngine.playHitConfirm(isCrit)
            hapticEngine.hitConfirm(isCrit)

            val nextHits = state.hitsLanded + 1
            val scoreSoloTag = isSolo && (nextHits % 3 == 0 || isCrit)
            val newStreak = if (scoreSoloTag) state.streak + 1 else state.streak
            val newTags = if (scoreSoloTag) state.tagsScored + 1 else state.tagsScored

            _arenaState.update {
                it.copy(
                    hitsLanded = nextHits,
                    damageDealt = it.damageDealt + damage,
                    tagsScored = newTags,
                    streak = newStreak,
                    bestStreak = maxOf(it.bestStreak, newStreak),
                    lastHitAtMs = now,
                    lastHitCrit = isCrit,
                    lastHitLabel = if (isCrit) "CRIT • $targetName" else "HIT • $targetName"
                )
            }

            if (isCrit) {
                pushFeed("QR CRIT on $targetName (-$damage)", FeedKind.TAG)
            } else {
                pushFeed("HIT $targetName (-$damage)", FeedKind.HIT)
            }

            if (!isSolo && activeRoom != null && rivalTarget != null) {
                viewModelScope.launch {
                    repository.sendCombatEvent(
                        roomCode = activeRoom.roomCode,
                        kind = "HIT",
                        shooterCallsign = profile.callsign,
                        targetUid = rivalTarget.userId,
                        damage = damage,
                        crit = isCrit
                    )
                    repository.updateMyRoomPlayer(
                        roomCode = activeRoom.roomCode,
                        profile = profile,
                        health = _arenaState.value.health,
                        tags = _arenaState.value.tagsScored,
                        hits = nextHits,
                        shots = _arenaState.value.shotsFired,
                        deaths = _arenaState.value.deaths,
                        streak = _arenaState.value.streak
                    )
                }
            }
        }

        if (newAmmo == 0) {
            reloadBlaster()
        }
    }

    private fun resolveTargetRival(
        room: OnlineRoomState,
        lock: TargetLockResult,
        myTeamName: String,
        mode: MatchMode
    ) = when {
        lock.qrPlayerId != null -> room.players.firstOrNull { it.userId == lock.qrPlayerId }
        else -> {
            val candidates = room.players.filter { it.userId != currentUserId && it.health > 0 }
            if (mode == MatchMode.TEAM_CLASH) {
                candidates.firstOrNull { it.team.name != myTeamName } ?: candidates.firstOrNull()
            } else {
                candidates.firstOrNull()
            }
        }
    }

    fun reloadBlaster() {
        val state = _arenaState.value
        val blaster = _profile.value.blaster
        if (!state.isActive || state.isReloading || state.ammo >= blaster.magSize) return

        audioEngine.playReload()
        hapticEngine.reloadClick()
        _arenaState.update { it.copy(isReloading = true) }

        reloadJob?.cancel()
        reloadJob = viewModelScope.launch {
            delay(blaster.reloadMs)
            _arenaState.update { it.copy(ammo = blaster.magSize, isReloading = false) }
        }
    }

    private fun handleIncomingCombatEvent(ev: RemoteCombatEvent) {
        val state = _arenaState.value
        if (!state.isActive) return

        when (ev.kind) {
            "HIT" -> {
                if (state.isRespawning) return
                val dmg = ev.damage.toInt().coerceAtLeast(1)
                audioEngine.playDamageHit()
                hapticEngine.damageImpact()
                val newHp = (state.health - dmg).coerceAtLeast(0)
                _arenaState.update {
                    it.copy(health = newHp, lastDamageAtMs = System.currentTimeMillis())
                }
                pushFeed("TAGGED BY ${ev.shooterCallsign} (-$dmg)", FeedKind.DAMAGE)

                val room = _roomState.value
                if (newHp <= 0) {
                    triggerElimination(ev.shooterUid, ev.shooterCallsign)
                } else if (room != null) {
                    viewModelScope.launch {
                        repository.updateMyRoomPlayer(
                            roomCode = room.roomCode,
                            profile = _profile.value,
                            health = newHp,
                            tags = _arenaState.value.tagsScored,
                            hits = _arenaState.value.hitsLanded,
                            shots = _arenaState.value.shotsFired,
                            deaths = _arenaState.value.deaths,
                            streak = _arenaState.value.streak
                        )
                    }
                }
            }
            "ELIM" -> {
                val nextTags = state.tagsScored + 1
                val nextStreak = state.streak + 1
                _arenaState.update {
                    it.copy(
                        tagsScored = nextTags,
                        streak = nextStreak,
                        bestStreak = maxOf(it.bestStreak, nextStreak)
                    )
                }
                audioEngine.playHitConfirm(isCrit = true)
                pushFeed("TAGGED ${ev.shooterCallsign} (+1)", FeedKind.TAG)
                val room = _roomState.value
                if (room != null) {
                    viewModelScope.launch {
                        repository.updateMyRoomPlayer(
                            roomCode = room.roomCode,
                            profile = _profile.value,
                            health = _arenaState.value.health,
                            tags = nextTags,
                            hits = _arenaState.value.hitsLanded,
                            shots = _arenaState.value.shotsFired,
                            deaths = _arenaState.value.deaths,
                            streak = nextStreak
                        )
                    }
                }
            }
        }
    }

    private fun triggerElimination(killerUid: String, killerCallsign: String) {
        audioEngine.playElimination()
        val room = _roomState.value
        val nextDeaths = _arenaState.value.deaths + 1
        _arenaState.update {
            it.copy(
                deaths = nextDeaths,
                streak = 0,
                isRespawning = true,
                respawnSec = 5
            )
        }
        if (room != null) {
            viewModelScope.launch {
                repository.sendCombatEvent(
                    roomCode = room.roomCode,
                    kind = "ELIM",
                    shooterCallsign = _profile.value.callsign,
                    targetUid = killerUid,
                    damage = 0,
                    crit = true
                )
                repository.updateMyRoomPlayer(
                    roomCode = room.roomCode,
                    profile = _profile.value,
                    health = 0,
                    tags = _arenaState.value.tagsScored,
                    hits = _arenaState.value.hitsLanded,
                    shots = _arenaState.value.shotsFired,
                    deaths = nextDeaths,
                    streak = 0
                )
            }
        }
        respawnJob?.cancel()
        respawnJob = viewModelScope.launch {
            for (sec in 5 downTo 1) {
                _arenaState.update { it.copy(respawnSec = sec) }
                delay(1000L)
            }
            _arenaState.update {
                it.copy(
                    isRespawning = false,
                    respawnSec = 0,
                    health = it.maxHealth,
                    ammo = _profile.value.blaster.magSize,
                    isReloading = false
                )
            }
            if (room != null) {
                repository.updateMyRoomPlayer(
                    roomCode = room.roomCode,
                    profile = _profile.value,
                    health = 100,
                    tags = _arenaState.value.tagsScored,
                    hits = _arenaState.value.hitsLanded,
                    shots = _arenaState.value.shotsFired,
                    deaths = _arenaState.value.deaths,
                    streak = _arenaState.value.streak
                )
            }
            pushFeed("SHIELDS RESTORED", FeedKind.SYSTEM)
        }
    }

    private fun finishMatch(endRoomIfHost: Boolean) {
        timerJob?.cancel()
        reloadJob?.cancel()
        respawnJob?.cancel()

        val room = _roomState.value
        val state = _arenaState.value
        _arenaState.update { it.copy(isActive = false, isRespawning = false, isReloading = false) }

        if (endRoomIfHost && room != null && room.hostUid == currentUserId && room.status == "ACTIVE") {
            viewModelScope.launch {
                repository.endRoomMatch(room.roomCode)
            }
        }

        val rivalCount = if (state.config.mode == MatchMode.PRACTICE) 0 else ((room?.players?.size ?: 1) - 1).coerceAtLeast(0)
        val topRivalTags = room?.players?.filter { it.userId != currentUserId }?.maxOfOrNull { it.tags } ?: 0
        val won = state.tagsScored >= topRivalTags && (state.tagsScored > 0 || state.hitsLanded > 0)

        val summary = MatchSummary(
            modeLabel = state.config.mode.label,
            tags = state.tagsScored,
            hits = state.hitsLanded,
            shots = state.shotsFired,
            accuracy = state.accuracyPercent,
            damageDealt = state.damageDealt,
            deaths = state.deaths,
            bestStreak = state.bestStreak,
            rivalCount = rivalCount,
            won = won
        )
        _matchSummary.value = summary

        if (state.shotsFired > 0 || state.hitsLanded > 0) {
            viewModelScope.launch {
                repository.saveMatchRecord(
                    summary = summary,
                    roomCode = if (state.config.mode == MatchMode.PRACTICE) null else room?.roomCode
                )
            }
        }
    }

    fun clearHistory(records: List<RemoteMatchRecord>) {
        viewModelScope.launch { repository.clearMatchHistory(records) }
    }

    private fun pushFeed(message: String, kind: FeedKind) {
        val event = FeedEvent(message = message, kind = kind)
        _arenaState.update { current ->
            current.copy(feed = (listOf(event) + current.feed).take(4))
        }
    }

    override fun onCleared() {
        detachRoomListeners()
        timerJob?.cancel()
        reloadJob?.cancel()
        respawnJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val TAG = "LtrViewModel"
    }
}
