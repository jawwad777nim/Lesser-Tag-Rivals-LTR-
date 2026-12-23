package com.example.data

import com.example.model.DetectionMode
import com.example.model.MatchConfig
import com.example.model.MatchMode
import com.example.model.MatchSummary
import com.example.model.PlayerProfile
import com.example.model.RoomPlayer
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class OnlineArenaRepository(
    private val db: FirebaseFirestore
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before playing online.")

    // --- User Profile (Owner-Only Cloud Sync) ---
    suspend fun ensureUserProfile(defaultCallsign: String): Result<PlayerProfile> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val data = snap.data.orEmpty()
                val loaded = PlayerProfile(
                    playerId = uid,
                    callsign = (data["callsign"] as? String)?.ifBlank { defaultCallsign } ?: defaultCallsign,
                    team = safeTeam(data["team"] as? String),
                    blaster = safeBlaster(data["blaster"] as? String),
                    targetPreset = safePreset(data["targetPreset"] as? String),
                    customHue = (data["customHue"] as? Number)?.toFloat(),
                    customSat = (data["customSat"] as? Number)?.toFloat(),
                    soundEnabled = data["soundEnabled"] as? Boolean ?: true,
                    hapticsEnabled = data["hapticsEnabled"] as? Boolean ?: true,
                    torchFlashEnabled = data["torchFlashEnabled"] as? Boolean ?: false
                )
                Result.success(loaded)
            } else {
                val fresh = PlayerProfile(
                    playerId = uid,
                    callsign = defaultCallsign.trim().uppercase().replace(":", "").take(14).ifBlank { "NOVA_01" }
                )
                val payload = mapOf(
                    "userId" to uid,
                    "callsign" to fresh.callsign,
                    "team" to fresh.team.name,
                    "blaster" to fresh.blaster.name,
                    "targetPreset" to fresh.targetPreset.name,
                    "soundEnabled" to fresh.soundEnabled,
                    "hapticsEnabled" to fresh.hapticsEnabled,
                    "torchFlashEnabled" to fresh.torchFlashEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(fresh)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveUserProfile(profile: PlayerProfile): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val updates = buildMap<String, Any> {
                put("callsign", profile.callsign.trim().uppercase().replace(":", "").take(14).ifBlank { "NOVA_01" })
                put("team", profile.team.name)
                put("blaster", profile.blaster.name)
                put("targetPreset", profile.targetPreset.name)
                profile.customHue?.let { put("customHue", it.toDouble().coerceIn(0.0, 360.0)) }
                profile.customSat?.let { put("customSat", it.toDouble().coerceIn(0.0, 1.0)) }
                put("soundEnabled", profile.soundEnabled)
                put("hapticsEnabled", profile.hapticsEnabled)
                put("torchFlashEnabled", profile.torchFlashEnabled)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Match History (Owner-Only Cloud Sync) ---
    fun observeMatchHistory(userId: String): Flow<List<RemoteMatchRecord>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/matches"
        emitAll(
            db.collection("users").document(userId).collection("matches")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RemoteMatchRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveMatchRecord(summary: MatchSummary, roomCode: String?): Result<Unit> {
        var path = "users/unauthenticated/matches"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("matches").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("modeLabel", summary.modeLabel.take(32).ifBlank { "SOLO RANGE" })
                if (!roomCode.isNullOrBlank()) put("roomCode", roomCode.take(16))
                put("tags", summary.tags.coerceIn(0, 999).toLong())
                put("hits", summary.hits.coerceIn(0, 9999).toLong())
                put("shotsFired", summary.shots.coerceIn(0, 99999).toLong())
                put("accuracyPercent", summary.accuracy.coerceIn(0, 100).toLong())
                put("damageDealt", summary.damageDealt.coerceIn(0, 99999).toLong())
                put("deaths", summary.deaths.coerceIn(0, 999).toLong())
                put("bestStreak", summary.bestStreak.coerceIn(0, 999).toLong())
                put("rivalCount", summary.rivalCount.coerceIn(0, 12).toLong())
                put("won", summary.won)
                put("createdAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearMatchHistory(records: List<RemoteMatchRecord>): Result<Unit> {
        var path = "users/unauthenticated/matches"
        return try {
            val uid = requireUserId()
            path = "users/$uid/matches"
            val col = db.collection("users").document(uid).collection("matches")
            records.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { rec ->
                    if (rec.id.isNotBlank()) batch.delete(col.document(rec.id))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Real-Time Internet Rooms (No Bluetooth / No Hotspot) ---
    suspend fun createRoom(profile: PlayerProfile, config: MatchConfig): Result<String> {
        val code = generateRoomCode()
        val path = "rooms/$code"
        return try {
            val uid = requireUserId()
            val mode = if (config.mode == MatchMode.TEAM_CLASH) MatchMode.TEAM_CLASH else MatchMode.FREE_FOR_ALL
            val payload = mapOf(
                "hostUid" to uid,
                "hostCallsign" to profile.callsign.take(14).ifBlank { "NOVA_01" },
                "mode" to mode.name,
                "detectionMode" to config.detectionMode.name,
                "durationSec" to config.durationSec.coerceIn(60, 600).toLong(),
                "status" to "WAITING",
                "memberUids" to listOf(uid),
                "players" to mapOf(uid to playerMap(profile, health = 100)),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(code).set(payload).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(rawCode: String, profile: PlayerProfile): Result<String> {
        val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }.take(12)
        if (code.length < 4) return Result.failure(IllegalArgumentException("Enter a valid room code"))
        val path = "rooms/$code"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("rooms").document(code)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Room $code not found"))
            }
            val data = snap.data.orEmpty()
            val status = data["status"] as? String ?: "WAITING"
            val existingMembers = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

            if (uid in existingMembers) {
                return Result.success(code)
            }
            if (status != "WAITING") {
                return Result.failure(IllegalStateException("Match already in progress"))
            }
            if (existingMembers.size >= 12) {
                return Result.failure(IllegalStateException("Room is full (max 12 players)"))
            }

            docRef.update(
                mapOf(
                    "memberUids" to (existingMembers + uid),
                    "players.$uid" to playerMap(profile, health = 100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeRoom(roomCode: String): Flow<OnlineRoomState?> = flow {
        val path = "rooms/$roomCode"
        emitAll(
            db.collection("rooms").document(roomCode)
                .snapshots()
                .map { snap -> snap.toOnlineRoomState(roomCode) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeIncomingEvents(roomCode: String, myUid: String): Flow<List<RemoteCombatEvent>> = flow {
        val path = "rooms/$roomCode/events"
        emitAll(
            db.collection("rooms").document(roomCode).collection("events")
                .whereEqualTo("targetUid", myUid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RemoteCombatEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == myUid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendCombatEvent(
        roomCode: String,
        kind: String,
        shooterCallsign: String,
        targetUid: String,
        damage: Int,
        crit: Boolean
    ): Result<Unit> {
        var path = "rooms/$roomCode/events"
        return try {
            val uid = requireUserId()
            if (targetUid.isBlank() || targetUid == uid) return Result.success(Unit)
            val docRef = db.collection("rooms").document(roomCode).collection("events").document()
            path = docRef.path
            val payload = mapOf(
                "roomCode" to roomCode,
                "kind" to if (kind == "ELIM") "ELIM" else "HIT",
                "shooterUid" to uid,
                "shooterCallsign" to shooterCallsign.take(14).ifBlank { "RIVAL" },
                "targetUid" to targetUid,
                "damage" to damage.coerceIn(0, 200).toLong(),
                "crit" to crit,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMyRoomPlayer(
        roomCode: String,
        profile: PlayerProfile,
        health: Int,
        tags: Int,
        hits: Int,
        shots: Int,
        deaths: Int,
        streak: Int
    ): Result<Unit> {
        val path = "rooms/$roomCode"
        return try {
            val uid = requireUserId()
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "players.$uid" to playerMap(profile, health, tags, hits, shots, deaths, streak),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomSettings(roomCode: String, config: MatchConfig): Result<Unit> {
        val path = "rooms/$roomCode"
        return try {
            val mode = if (config.mode == MatchMode.TEAM_CLASH) MatchMode.TEAM_CLASH else MatchMode.FREE_FOR_ALL
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "mode" to mode.name,
                    "detectionMode" to config.detectionMode.name,
                    "durationSec" to config.durationSec.coerceIn(60, 600).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startRoomMatch(roomCode: String): Result<Unit> {
        val path = "rooms/$roomCode"
        return try {
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "status" to "ACTIVE",
                    "matchStartedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun endRoomMatch(roomCode: String): Result<Unit> {
        val path = "rooms/$roomCode"
        return try {
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "status" to "ENDED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomCode: String, isHost: Boolean): Result<Unit> {
        val path = "rooms/$roomCode"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("rooms").document(roomCode)
            if (isHost) {
                docRef.delete().await()
            } else {
                val snap = docRef.get().await()
                val existingMembers = (snap.data?.get("memberUids") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.filterNot { it == uid }
                    ?: return Result.success(Unit)
                docRef.update(
                    mapOf(
                        "memberUids" to existingMembers,
                        "players.$uid" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun playerMap(
        profile: PlayerProfile,
        health: Int = 100,
        tags: Int = 0,
        hits: Int = 0,
        shots: Int = 0,
        deaths: Int = 0,
        streak: Int = 0
    ): Map<String, Any> = mapOf(
        "callsign" to profile.callsign.take(14).ifBlank { "NOVA_01" },
        "team" to profile.team.name,
        "blaster" to profile.blaster.name,
        "health" to health.coerceIn(0, 200).toLong(),
        "tags" to tags.coerceIn(0, 999).toLong(),
        "hits" to hits.coerceIn(0, 9999).toLong(),
        "shots" to shots.coerceIn(0, 99999).toLong(),
        "deaths" to deaths.coerceIn(0, 999).toLong(),
        "streak" to streak.coerceIn(0, 999).toLong()
    )

    private fun DocumentSnapshot.toOnlineRoomState(roomCode: String): OnlineRoomState? {
        if (!exists()) return null
        val d = data ?: return null
        val members = (d["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val rawPlayers = d["players"] as? Map<*, *> ?: emptyMap<String, Any>()
        val players = rawPlayers.mapNotNull { (k, v) ->
            val uid = k as? String ?: return@mapNotNull null
            val m = v as? Map<*, *> ?: return@mapNotNull null
            RoomPlayer(
                userId = uid,
                callsign = (m["callsign"] as? String) ?: "RIVAL",
                team = safeTeam(m["team"] as? String),
                blaster = safeBlaster(m["blaster"] as? String),
                health = (m["health"] as? Number)?.toInt() ?: 100,
                tags = (m["tags"] as? Number)?.toInt() ?: 0,
                hits = (m["hits"] as? Number)?.toInt() ?: 0,
                shots = (m["shots"] as? Number)?.toInt() ?: 0,
                deaths = (m["deaths"] as? Number)?.toInt() ?: 0,
                streak = (m["streak"] as? Number)?.toInt() ?: 0
            )
        }.sortedByDescending { it.tags }

        return OnlineRoomState(
            roomCode = roomCode,
            hostUid = d["hostUid"] as? String ?: "",
            hostCallsign = d["hostCallsign"] as? String ?: "",
            mode = safeMatchMode(d["mode"] as? String),
            detectionMode = safeDetectionMode(d["detectionMode"] as? String),
            durationSec = (d["durationSec"] as? Number)?.toInt() ?: 180,
            status = d["status"] as? String ?: "WAITING",
            memberUids = members,
            players = players,
            matchStartedAtMs = getTimestamp("matchStartedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time
        )
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }
}
