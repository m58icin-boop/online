package com.example.network

import android.os.SystemClock
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

/**
 * Spark-plan-only Firebase backend:
 * - Anonymous Authentication (no email, phone, or real name collected)
 * - Realtime Database (no Cloud Functions, no Cloud Storage)
 * - Max 10 Hz position/yaw/role sync with movement delta filtering
 * - onDisconnect() automatic player cleanup + room deletion when empty or completed
 */
class FirebaseRoomService(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance()
) : RoomRepository {

    override val isCloudBackend: Boolean = true

    override val currentUid: String?
        get() = auth.currentUser?.uid

    private var lastSentTimeMs: Long = 0L
    private var lastSentState: PlayerNetState? = null
    private var cachedSelfState: PlayerNetState? = null

    private fun roomRef(roomCode: String): DatabaseReference =
        database.getReference("rooms").child(roomCode)

    override suspend fun ensureSignedIn(): Result<String> = runCatching {
        auth.currentUser?.uid?.let { return@runCatching it }
        val authResult = auth.signInAnonymously().await()
        authResult.user?.uid ?: error("Anonim giriş kimliği alınamadı.")
    }

    override suspend fun createRoom(nickname: String, avatarId: Int): Result<String> = runCatching {
        val uid = ensureSignedIn().getOrThrow()
        val safeName = RoleDistributor.sanitizeNickname(nickname)
        var chosenCode = ""
        val now = System.currentTimeMillis()
        for (attempt in 0 until 12) {
            val candidate = RoleDistributor.generateRoomCode()
            val snap = roomRef(candidate).get().await()
            val expiredLobby = snap.exists() && run {
                val meta = parseMeta(snap.child("meta"))
                meta.status == RoomStatus.LOBBY && meta.expiresAt > 0L && now > meta.expiresAt
            }
            if (!snap.exists() || expiredLobby) {
                chosenCode = candidate
                break
            }
        }
        if (chosenCode.isEmpty()) error("Uygun oda kodu bulunamadı. Tekrar deneyin.")

        val metaMap = mapOf(
            "code" to chosenCode,
            "hostUid" to uid,
            "status" to RoomStatus.LOBBY.wire,
            "playerCount" to 1,
            "crystalMask" to 0,
            "bridgeMask" to 0,
            "gateOpen" to false,
            "calmMask" to 0,
            "plateA" to false,
            "plateB" to false,
            "plateLockUntil" to 0L,
            "activeHintId" to 0,
            "updatedAt" to now,
            "expiresAt" to (now + RoleDistributor.CODE_TTL_MS)
        )
        val initialPlayer = PlayerNetState(
            uid = uid,
            name = safeName,
            avatar = AvatarStyle.normalizeId(avatarId),
            x = 0f,
            y = 0f,
            z = 2f,
            yaw = 0f,
            roleMask = Role.entries.fold(0) { acc, r -> acc or r.bit },
            activeRole = Role.EXPLORER.id,
            ready = true,
            moving = false,
            emoteId = 0,
            emoteTs = 0L,
            t = now
        )

        val rootRef = roomRef(chosenCode)
        // Write meta first so security rules verify hostUid before adding player
        rootRef.child("meta").setValue(metaMap).await()
        val playerRef = rootRef.child("players").child(uid)
        runCatching { playerRef.onDisconnect().removeValue() }
        runCatching { rootRef.child("actions").child(uid).onDisconnect().removeValue() }
        try {
            playerRef.setValue(playerToMap(initialPlayer)).await()
        } catch (t: Throwable) {
            runCatching { rootRef.removeValue().await() }
            runCatching { playerRef.onDisconnect().cancel().await() }
            runCatching { rootRef.child("actions").child(uid).onDisconnect().cancel().await() }
            DebugLogBuffer.log("RTDB", "oda oluşturma geri alındı: ${t.message}")
            throw t
        }

        cachedSelfState = initialPlayer
        lastSentState = initialPlayer
        lastSentTimeMs = now
        chosenCode
    }

    override suspend fun joinRoom(
        roomCode: String,
        nickname: String,
        avatarId: Int
    ): Result<String> = runCatching {
        val code = normalizeRoomCode(roomCode) ?: error("Geçersiz oda kodu.")

        val uid = ensureSignedIn().getOrThrow()
        val snapshot = roomRef(code).get().await()
        if (!snapshot.exists()) error("Bu oda kapanmış olabilir. Listeyi yenileyin.")

        val meta = parseMeta(snapshot.child("meta"))
        val existingPlayers = snapshot.child("players").childrenCount.toInt()
        val alreadyIn = snapshot.child("players").child(uid).exists()
        validateJoinRoomRequest(uid, snapshot.exists(), meta, existingPlayers, alreadyIn)

        val now = System.currentTimeMillis()
        val spawnOffset = existingPlayers * 1.4f - 1.5f
        val safeName = RoleDistributor.sanitizeNickname(nickname)
        val selfPlayer = PlayerNetState(
            uid = uid,
            name = safeName,
            avatar = AvatarStyle.normalizeId(avatarId),
            x = spawnOffset,
            y = 0f,
            z = 2.5f,
            yaw = 0f,
            roleMask = RoleDistributor.ALL_ROLES_MASK,
            activeRole = Role.EXPLORER.id,
            ready = false,
            moving = false,
            emoteId = 0,
            emoteTs = 0L,
            t = now
        )

        val playerRef = roomRef(code).child("players").child(uid)
        playerRef.onDisconnect().removeValue()
        roomRef(code).child("actions").child(uid).onDisconnect().removeValue()
        playerRef.setValue(playerToMap(selfPlayer)).await()

        cachedSelfState = selfPlayer
        lastSentState = selfPlayer
        lastSentTimeMs = now
        code
    }

    override fun observeOpenRooms(): Flow<OpenRoomsResult> = callbackFlow {
        val roomsRef = database.getReference("rooms")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val now = System.currentTimeMillis()
                val list = mutableListOf<OpenRoomInfo>()
                snapshot.children.forEach { roomSnap ->
                    val roomId = roomSnap.key ?: return@forEach
                    val meta = parseMeta(roomSnap.child("meta"))
                    if (meta.status == RoomStatus.COMPLETED) return@forEach
                    if (meta.expiresAt > 0L && now > meta.expiresAt) return@forEach
                    if (meta.updatedAt > 0L && now - meta.updatedAt > RoleDistributor.CODE_TTL_MS) return@forEach

                    val playersSnap = roomSnap.child("players")
                    val playerCount = playersSnap.childrenCount.toInt()
                    if (playerCount <= 0) return@forEach

                    val hostSnap = playersSnap.child(meta.hostUid)
                    val hostPlayer = if (hostSnap.exists()) parsePlayer(hostSnap) else null
                    val hostName = hostPlayer?.name?.takeIf { it.isNotBlank() } ?: "Kaşif"
                    val hostAvatar = hostPlayer?.avatar ?: 0
                    list.add(
                        OpenRoomInfo(
                            roomId = roomId,
                            roomName = "$hostName'in Adası",
                            hostUid = meta.hostUid,
                            hostName = hostName,
                            hostAvatar = hostAvatar,
                            playerCount = playerCount.coerceIn(1, 4),
                            maxPlayers = 4,
                            status = meta.status,
                            updatedAt = meta.updatedAt
                        )
                    )
                }
                val sorted = list.sortedWith(
                    compareBy<OpenRoomInfo> { if (it.status == RoomStatus.LOBBY) 0 else 1 }
                        .thenByDescending { it.updatedAt }
                )
                trySend(OpenRoomsResult.Success(sorted))
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w("KesifRTDB", "observeOpenRooms cancelled: ${error.message}")
                DebugLogBuffer.log("RTDB", "açık odalar iptal: ${error.message}")
                val msg = if (error.code == DatabaseError.PERMISSION_DENIED) {
                    "Açık odalar listesi için Firebase Realtime Database kurallarında rooms/.read iznini 'auth != null' yapın."
                } else {
                    "Açık odalar yüklenemedi: ${error.message}"
                }
                trySend(OpenRoomsResult.Error(msg))
            }
        }
        roomsRef.addValueEventListener(listener)
        awaitClose { roomsRef.removeEventListener(listener) }
    }

    override fun observeRoom(roomCode: String): Flow<RoomSnapshot?> = callbackFlow {
        val ref = roomRef(roomCode)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    trySend(null)
                    return
                }
                val meta = parseMeta(snapshot.child("meta"))
                val players = mutableMapOf<String, PlayerNetState>()
                snapshot.child("players").children.forEach { child ->
                    val p = parsePlayer(child)
                    if (p.uid.isNotEmpty()) {
                        players[p.uid] = p
                    }
                }
                currentUid?.let { uid ->
                    players[uid]?.let { cachedSelfState = it }
                }
                val actions = mutableMapOf<String, PlayerAction>()
                snapshot.child("actions").children.forEach { child ->
                    val uid = child.key ?: return@forEach
                    val wireKind = child.child("kind").getValue(String::class.java)
                    val kind = ActionKind.fromWire(wireKind)
                    if (kind == null) {
                        val message = "Bilinmeyen aksiyon türü: ${wireKind ?: "<boş>"}"
                        Log.w("KesifRTDB", message)
                        DebugLogBuffer.log("RTDB", message)
                        return@forEach
                    }
                    val target = (child.child("target").getValue(Long::class.java) ?: 0L).toInt()
                    val ts = child.child("ts").getValue(Long::class.java) ?: 0L
                    actions[uid] = PlayerAction(uid = uid, kind = kind, target = target, ts = ts)
                }
                trySend(RoomSnapshot(meta = meta, players = players, actions = actions))
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w("KesifRTDB", "observeRoom cancelled: ${error.message}")
                DebugLogBuffer.log("RTDB", "observe iptal: ${error.message}")
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun setReady(roomCode: String, ready: Boolean): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Oturum açık değil.")
        val current = cachedSelfState ?: PlayerNetState(uid = uid)
        val updated = current.copy(ready = ready, t = System.currentTimeMillis())
        roomRef(roomCode).child("players").child(uid).setValue(playerToMap(updated)).await()
        cachedSelfState = updated
        lastSentState = updated
    }

    override suspend fun startGame(roomCode: String, currentSnapshot: RoomSnapshot): Result<Unit> =
        runCatching {
            val uid = currentUid ?: error("Oturum açık değil.")
            validateStartGameRequest(uid, currentSnapshot)
            val orderedUids = currentSnapshot.players.keys.sorted()
            val roleMasks = RoleDistributor.assignRoleMasks(orderedUids)
            val now = System.currentTimeMillis()
            val updatedMeta = currentSnapshot.meta.copy(
                status = RoomStatus.PLAYING,
                playerCount = orderedUids.size.coerceAtMost(4),
                crystalMask = 0,
                bridgeMask = 0,
                gateOpen = false,
                calmMask = 0,
                plateA = false,
                plateB = false,
                plateLockUntil = 0L,
                activeHintId = 1,
                updatedAt = now,
                bossHp = 0,
                bossMaxHp = 0,
                bossWave = 0,
                bossX = 0f,
                bossZ = -4.5f,
                bossAttackId = -1,
                bossAttackTs = 0L,
                bossAttackX = 0f,
                bossAttackZ = -4.5f,
                bossAttackRadius = 0f,
                bossAttackDamage = 0
            )
            // Update own roleMask immediately; other players pick up deterministic assignment
            // via host meta update + ordered player list inside KesifAdasiGame.
            roleMasks[uid]?.let { myMask ->
                val base = cachedSelfState ?: currentSnapshot.players[uid] ?: PlayerNetState(uid = uid)
                val firstRole = Role.rolesFromMask(myMask).first()
                val updatedSelf = base.copy(
                    roleMask = myMask,
                    activeRole = firstRole.id,
                    ready = true,
                    t = now
                )
                cachedSelfState = updatedSelf
                roomRef(roomCode).child("players").child(uid).setValue(playerToMap(updatedSelf)).await()
            }
            roomRef(roomCode).child("meta").setValue(metaToMap(updatedMeta)).await()
        }

    override fun sendSelfStateThrottled(
        roomCode: String,
        state: PlayerNetState,
        force: Boolean
    ) {
        val uid = currentUid ?: return
        val now = System.currentTimeMillis()
        if (!force && now - lastSentTimeMs < MIN_SEND_INTERVAL_MS) return

        val prev = lastSentState
        if (!force && prev != null) {
            val movedEnough = abs(state.x - prev.x) > POS_EPSILON ||
                abs(state.y - prev.y) > POS_EPSILON ||
                abs(state.z - prev.z) > POS_EPSILON ||
                abs(state.yaw - prev.yaw) > YAW_EPSILON
            val stateChanged = state.moving != prev.moving ||
                state.roleMask != prev.roleMask ||
                state.activeRole != prev.activeRole ||
                state.ready != prev.ready
            if (!movedEnough && !stateChanged) return
        }

        val clamped = state.copy(
            uid = uid,
            x = state.x.coerceIn(-250f, 250f),
            y = state.y.coerceIn(-4f, 18f),
            z = state.z.coerceIn(-250f, 250f),
            yaw = normalizeYaw(state.yaw),
            t = now
        )
        cachedSelfState = clamped
        lastSentState = clamped
        lastSentTimeMs = now

        roomRef(roomCode).child("players").child(uid).setValue(playerToMap(clamped))
    }

    override suspend fun sendEmote(roomCode: String, emoteId: Int): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Oturum açık değil.")
        val base = cachedSelfState ?: PlayerNetState(uid = uid)
        val now = System.currentTimeMillis()
        val updated = base.copy(
            emoteId = emoteId.coerceIn(0, 16),
            emoteTs = now,
            t = now
        )
        cachedSelfState = updated
        lastSentState = updated
        lastSentTimeMs = now
        roomRef(roomCode).child("players").child(uid).setValue(playerToMap(updated)).await()
    }

    override suspend fun sendAction(
        roomCode: String,
        kind: ActionKind,
        target: Int
    ): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Oturum açık değil.")
        val actionMap = mapOf(
            "kind" to kind.wire,
            "target" to target.coerceIn(0, 250),
            "ts" to System.currentTimeMillis()
        )
        roomRef(roomCode).child("actions").child(uid).setValue(actionMap).await()
    }

    override suspend fun updateHostMeta(roomCode: String, meta: RoomMeta): Result<Unit> =
        runCatching {
            val uid = currentUid ?: return@runCatching
            if (meta.hostUid != uid) return@runCatching
            roomRef(roomCode).child("meta").setValue(metaToMap(meta.copy(updatedAt = System.currentTimeMillis()))).await()
        }

    override suspend fun updatePlayerRoleMask(
        roomCode: String,
        targetUid: String,
        roleMask: Int
    ): Result<Unit> = runCatching {
        // Security rules allow players to write only their own node.
        if (targetUid != currentUid) return@runCatching
        val base = cachedSelfState ?: PlayerNetState(uid = targetUid)
        val firstRole = Role.rolesFromMask(roleMask).first()
        val updated = base.copy(
            roleMask = roleMask.coerceIn(0, 15),
            activeRole = firstRole.id,
            t = System.currentTimeMillis()
        )
        cachedSelfState = updated
        roomRef(roomCode).child("players").child(targetUid).setValue(playerToMap(updated)).await()
    }

    override suspend fun leaveRoom(
        roomCode: String,
        currentSnapshot: RoomSnapshot?
    ): Result<Unit> = runCatching {
        val uid = currentUid ?: return@runCatching
        val rootRef = roomRef(roomCode)
        val playerCount = currentSnapshot?.players?.size ?: 1
        val isHost = currentSnapshot?.meta?.hostUid == uid
        if (playerCount <= 1 || isHost) {
            rootRef.removeValue().await()
        } else {
            rootRef.child("actions").child(uid).removeValue().await()
            rootRef.child("players").child(uid).removeValue().await()
        }
        runCatching { rootRef.child("actions").child(uid).onDisconnect().cancel().await() }
        runCatching { rootRef.child("players").child(uid).onDisconnect().cancel().await() }
        cachedSelfState = null
        lastSentState = null
    }

    override suspend fun completeAndDeleteRoom(roomCode: String): Result<Unit> = runCatching {
        roomRef(roomCode).removeValue().await()
        cachedSelfState = null
        lastSentState = null
    }

    override suspend fun measurePingMs(roomCode: String): Long? {
        if (roomCode.isBlank()) return null
        val start = SystemClock.elapsedRealtime()
        return try {
            val res = withTimeoutOrNull(4000L) {
                roomRef(roomCode).child("meta").child("updatedAt").get().await()
            }
            if (res == null) {
                DebugLogBuffer.log("PING", "zaman aşımı (>4000ms)")
                null
            } else {
                (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
            }
        } catch (t: Throwable) {
            DebugLogBuffer.log("PING", t.message ?: "bağlantı hatası")
            null
        }
    }

    private fun playerToMap(p: PlayerNetState): Map<String, Any> = mapOf(
        "uid" to p.uid,
        "name" to RoleDistributor.sanitizeNickname(p.name),
        "avatar" to AvatarStyle.normalizeId(p.avatar),
        "x" to round2(sanitizeWorldCoordinate(p.x)),
        "y" to round2(sanitizeWorldCoordinate(p.y)),
        "z" to round2(sanitizeWorldCoordinate(p.z)),
        "yaw" to round1(normalizeYaw(p.yaw)),
        "roleMask" to p.roleMask.coerceIn(0, 15),
        "activeRole" to p.activeRole.coerceIn(0, 3),
        "ready" to p.ready,
        "moving" to p.moving,
        "emoteId" to p.emoteId.coerceIn(0, 16),
        "emoteTs" to p.emoteTs,
        "t" to p.t
    )

    private fun metaToMap(m: RoomMeta): Map<String, Any> = mapOf(
        "code" to m.code,
        "hostUid" to m.hostUid,
        "status" to m.status.wire,
        "mapId" to m.mapId.coerceIn(0, RoomMeta.MAX_MAP_ID),
        "playerCount" to m.playerCount.coerceIn(0, 4),
        "crystalMask" to m.crystalMask.coerceIn(0, 15),
        "bridgeMask" to m.bridgeMask.coerceIn(0, 15),
        "gateOpen" to m.gateOpen,
        "calmMask" to m.calmMask.coerceIn(0, 15),
        "plateA" to m.plateA,
        "plateB" to m.plateB,
        "plateLockUntil" to m.plateLockUntil,
        "activeHintId" to m.activeHintId.coerceIn(0, 20),
        "updatedAt" to m.updatedAt,
        "expiresAt" to m.expiresAt,
        "bossHp" to m.bossHp.coerceIn(0, 10000),
        "bossMaxHp" to m.bossMaxHp.coerceIn(0, 10000),
        "bossWave" to m.bossWave.coerceIn(0, 99),
        "bossX" to round2(sanitizeWorldCoordinate(m.bossX)),
        "bossZ" to round2(sanitizeWorldCoordinate(m.bossZ)),
        "bossAttackId" to m.bossAttackId.coerceIn(-1, 2),
        "bossAttackTs" to m.bossAttackTs,
        "bossAttackX" to round2(sanitizeWorldCoordinate(m.bossAttackX)),
        "bossAttackZ" to round2(sanitizeWorldCoordinate(m.bossAttackZ)),
        "bossAttackRadius" to round2(
            if (m.bossAttackRadius.isFinite()) m.bossAttackRadius.coerceIn(0f, 12f) else 0f
        ),
        "bossAttackDamage" to m.bossAttackDamage.coerceIn(0, 500)
    )

    private fun parseMeta(snap: DataSnapshot): RoomMeta = RoomMeta(
        code = snap.child("code").getValue(String::class.java).orEmpty(),
        hostUid = snap.child("hostUid").getValue(String::class.java).orEmpty(),
        status = RoomStatus.fromWire(snap.child("status").getValue(String::class.java)),
        mapId = (snap.child("mapId").getValue(Long::class.java) ?: 0L).toInt()
            .coerceIn(0, RoomMeta.MAX_MAP_ID),
        playerCount = (snap.child("playerCount").getValue(Long::class.java) ?: 0L).toInt(),
        crystalMask = normalizeProgressMask((snap.child("crystalMask").getValue(Long::class.java) ?: 0L).toInt()),
        bridgeMask = normalizeProgressMask((snap.child("bridgeMask").getValue(Long::class.java) ?: 0L).toInt()),
        gateOpen = snap.child("gateOpen").getValue(Boolean::class.java) ?: false,
        calmMask = normalizeProgressMask((snap.child("calmMask").getValue(Long::class.java) ?: 0L).toInt()),
        plateA = snap.child("plateA").getValue(Boolean::class.java) ?: false,
        plateB = snap.child("plateB").getValue(Boolean::class.java) ?: false,
        plateLockUntil = snap.child("plateLockUntil").getValue(Long::class.java) ?: 0L,
        activeHintId = (snap.child("activeHintId").getValue(Long::class.java) ?: 0L).toInt(),
        updatedAt = snap.child("updatedAt").getValue(Long::class.java) ?: 0L,
        expiresAt = snap.child("expiresAt").getValue(Long::class.java) ?: 0L,
        bossHp = (snap.child("bossHp").getValue(Long::class.java) ?: 0L).toInt(),
        bossMaxHp = (snap.child("bossMaxHp").getValue(Long::class.java) ?: 0L).toInt(),
        bossWave = (snap.child("bossWave").getValue(Long::class.java) ?: 0L).toInt(),
        bossX = readFloat(snap, "bossX"),
        bossZ = if (snap.child("bossZ").exists()) readFloat(snap, "bossZ") else -4.5f,
        bossAttackId = (snap.child("bossAttackId").getValue(Long::class.java) ?: -1L).toInt().coerceIn(-1, 2),
        bossAttackTs = snap.child("bossAttackTs").getValue(Long::class.java) ?: 0L,
        bossAttackX = readFloat(snap, "bossAttackX"),
        bossAttackZ = if (snap.child("bossAttackZ").exists()) readFloat(snap, "bossAttackZ") else -4.5f,
        bossAttackRadius = readFloat(snap, "bossAttackRadius").coerceIn(0f, 12f),
        bossAttackDamage = (snap.child("bossAttackDamage").getValue(Long::class.java) ?: 0L).toInt().coerceIn(0, 500)
    )

    private fun parsePlayer(snap: DataSnapshot): PlayerNetState = PlayerNetState(
        uid = snap.child("uid").getValue(String::class.java) ?: snap.key.orEmpty(),
        name = RoleDistributor.sanitizeNickname(snap.child("name").getValue(String::class.java).orEmpty()),
        avatar = AvatarStyle.normalizeId((snap.child("avatar").getValue(Long::class.java) ?: 0L).toInt()),
        x = readFloat(snap, "x"),
        y = readFloat(snap, "y"),
        z = readFloat(snap, "z"),
        yaw = readFloat(snap, "yaw"),
        roleMask = (snap.child("roleMask").getValue(Long::class.java) ?: 1L).toInt(),
        activeRole = (snap.child("activeRole").getValue(Long::class.java) ?: 0L).toInt(),
        ready = snap.child("ready").getValue(Boolean::class.java) ?: false,
        moving = snap.child("moving").getValue(Boolean::class.java) ?: false,
        emoteId = (snap.child("emoteId").getValue(Long::class.java) ?: 0L).toInt(),
        emoteTs = snap.child("emoteTs").getValue(Long::class.java) ?: 0L,
        t = snap.child("t").getValue(Long::class.java) ?: 0L
    )

    private fun readFloat(snap: DataSnapshot, key: String): Float =
        sanitizeWorldCoordinate(when (val raw = snap.child(key).value) {
            is Number -> raw.toFloat()
            is String -> raw.toFloatOrNull() ?: 0f
            else -> 0f
        })

    private fun normalizeYaw(yaw: Float): Float {
        if (!yaw.isFinite()) return 0f
        var result = yaw % 360f
        if (result > 180f) result -= 360f
        if (result < -180f) result += 360f
        return result
    }

    private fun round2(v: Float): Double = (kotlin.math.round(v * 100f) / 100.0)
    private fun round1(v: Float): Double = (kotlin.math.round(v * 10f) / 10.0)

    companion object {
        const val MIN_SEND_INTERVAL_MS = 100L // Strictly <= 10 Hz
        const val POS_EPSILON = 0.05f
        const val YAW_EPSILON = 2.5f
    }
}
