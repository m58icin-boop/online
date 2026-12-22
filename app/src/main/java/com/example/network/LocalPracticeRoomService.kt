package com.example.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Local in-memory room used automatically ONLY when google-services.json is not yet
 * placed in app/. Lets players and testers immediately explore the full 3D island,
 * dual pressure plate gate, bridges, grumpy creature, puzzle stones, and preset emotes
 * with friendly companion bots.
 */
class LocalPracticeRoomService(
    private val initError: String? = null
) : RoomRepository {

    override val isCloudBackend: Boolean = false
    override val backendNotice: String? = initError
    override val currentUid: String = LOCAL_UID

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val rooms = MutableStateFlow<Map<String, RoomSnapshot>>(emptyMap())
    private var botJob: Job? = null
    private var lastSentTimeMs = 0L

    override suspend fun ensureSignedIn(): Result<String> = Result.success(LOCAL_UID)

    override suspend fun createRoom(nickname: String, avatarId: Int): Result<String> = runCatching {
        val code = RoleDistributor.generateRoomCode()
        val now = System.currentTimeMillis()
        val safeAvatarId = AvatarStyle.normalizeId(avatarId)
        val host = PlayerNetState(
            uid = LOCAL_UID,
            name = RoleDistributor.sanitizeNickname(nickname),
            avatar = safeAvatarId,
            x = -1.8f,
            y = 0f,
            z = 2.2f,
            yaw = 0f,
            roleMask = RoleDistributor.ALL_ROLES_MASK,
            activeRole = Role.EXPLORER.id,
            ready = true,
            t = now
        )
        val buddy1 = PlayerNetState(
            uid = BOT_UID_1,
            name = "Maviş",
            avatar = (safeAvatarId + 2) % AvatarStyle.ALL.size,
            x = 2.2f,
            y = 0f,
            z = 2.6f,
            yaw = 0f,
            roleMask = RoleDistributor.ALL_ROLES_MASK,
            activeRole = Role.HEALER.id,
            ready = true,
            emoteId = 1,
            emoteTs = now,
            t = now
        )
        val meta = RoomMeta(
            code = code,
            hostUid = LOCAL_UID,
            status = RoomStatus.LOBBY,
            playerCount = 2,
            activeHintId = 1,
            updatedAt = now,
            expiresAt = now + RoleDistributor.CODE_TTL_MS
        )
        rooms.value = mapOf(
            code to RoomSnapshot(
                meta = meta,
                players = mapOf(LOCAL_UID to host, BOT_UID_1 to buddy1),
                actions = emptyMap()
            )
        )
        code
    }

    override suspend fun joinRoom(
        roomCode: String,
        nickname: String,
        avatarId: Int
    ): Result<String> {
        val code = roomCode.trim()
        if (rooms.value.containsKey(code)) return Result.success(code)
        return createRoom(nickname, avatarId)
    }

    override fun observeOpenRooms(): Flow<OpenRoomsResult> =
        rooms.map { current ->
            val list = current.values.map { snap ->
                val host = snap.players[snap.meta.hostUid]
                OpenRoomInfo(
                    roomId = snap.meta.code,
                    roomName = "${host?.name ?: "Keşif"}'in Adası",
                    hostUid = snap.meta.hostUid,
                    hostName = host?.name ?: "Maviş",
                    hostAvatar = host?.avatar ?: 0,
                    playerCount = snap.players.size.coerceIn(1, 4),
                    maxPlayers = 4,
                    status = snap.meta.status,
                    updatedAt = snap.meta.updatedAt
                )
            }
            if (list.isEmpty()) {
                OpenRoomsResult.Success(
                    listOf(
                        OpenRoomInfo(
                            roomId = PRACTICE_ROOM_ID,
                            roomName = "Deneme Adası (Botlu)",
                            hostUid = BOT_UID_1,
                            hostName = "Maviş",
                            hostAvatar = 0,
                            playerCount = 1,
                            maxPlayers = 4,
                            status = RoomStatus.LOBBY,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                )
            } else {
                OpenRoomsResult.Success(list)
            }
        }

    override fun observeRoom(roomCode: String): Flow<RoomSnapshot?> =
        rooms.map { it[roomCode] }

    override suspend fun setReady(roomCode: String, ready: Boolean): Result<Unit> = runCatching {
        mutateRoom(roomCode) { snap ->
            val self = snap.players[LOCAL_UID] ?: return@mutateRoom snap
            snap.copy(players = snap.players + (LOCAL_UID to self.copy(ready = ready)))
        }
    }

    override suspend fun startGame(roomCode: String, currentSnapshot: RoomSnapshot): Result<Unit> =
        runCatching {
            val ordered = currentSnapshot.players.keys.sorted()
            val masks = RoleDistributor.assignRoleMasks(ordered)
            val now = System.currentTimeMillis()
            mutateRoom(roomCode) { snap ->
                val updatedPlayers = snap.players.mapValues { (uid, p) ->
                    val mask = masks[uid] ?: p.roleMask
                    p.copy(
                        roleMask = mask,
                        activeRole = Role.rolesFromMask(mask).first().id,
                        ready = true,
                        t = now
                    )
                }
                snap.copy(
                    meta = snap.meta.copy(
                        status = RoomStatus.PLAYING,
                        playerCount = updatedPlayers.size,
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
                        bossZ = -4.5f
                    ),
                    players = updatedPlayers,
                    actions = emptyMap()
                )
            }
            startBuddyBehavior(roomCode)
        }

    override fun sendSelfStateThrottled(
        roomCode: String,
        state: PlayerNetState,
        force: Boolean
    ) {
        val now = System.currentTimeMillis()
        if (!force && now - lastSentTimeMs < 60L) return
        lastSentTimeMs = now
        mutateRoom(roomCode) { snap ->
            val prev = snap.players[LOCAL_UID] ?: state
            snap.copy(
                players = snap.players + (
                    LOCAL_UID to state.copy(
                        uid = LOCAL_UID,
                        name = prev.name,
                        avatar = prev.avatar,
                        emoteId = prev.emoteId,
                        emoteTs = prev.emoteTs,
                        t = now
                    )
                )
            )
        }
    }

    override suspend fun sendEmote(roomCode: String, emoteId: Int): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        mutateRoom(roomCode) { snap ->
            val self = snap.players[LOCAL_UID] ?: return@mutateRoom snap
            val buddy = snap.players[BOT_UID_1]
            val updated = snap.players.toMutableMap()
            updated[LOCAL_UID] = self.copy(emoteId = emoteId, emoteTs = now, t = now)
            if (buddy != null && emoteId == 1) {
                updated[BOT_UID_1] = buddy.copy(emoteId = 12, emoteTs = now + 200L, t = now)
            }
            snap.copy(players = updated)
        }
    }

    override suspend fun sendAction(
        roomCode: String,
        kind: ActionKind,
        target: Int
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        mutateRoom(roomCode) { snap ->
            snap.copy(
                actions = snap.actions + (
                    LOCAL_UID to PlayerAction(LOCAL_UID, kind, target, now)
                )
            )
        }
    }

    override suspend fun updateHostMeta(roomCode: String, meta: RoomMeta): Result<Unit> =
        runCatching {
            mutateRoom(roomCode) { snap ->
                snap.copy(meta = meta.copy(updatedAt = System.currentTimeMillis()))
            }
        }

    override suspend fun updatePlayerRoleMask(
        roomCode: String,
        targetUid: String,
        roleMask: Int
    ): Result<Unit> = runCatching {
        mutateRoom(roomCode) { snap ->
            val target = snap.players[targetUid] ?: return@mutateRoom snap
            snap.copy(
                players = snap.players + (
                    targetUid to target.copy(
                        roleMask = roleMask,
                        activeRole = Role.rolesFromMask(roleMask).first().id
                    )
                )
            )
        }
    }

    override suspend fun leaveRoom(
        roomCode: String,
        currentSnapshot: RoomSnapshot?
    ): Result<Unit> = runCatching {
        botJob?.cancel()
        botJob = null
        rooms.value = rooms.value - roomCode
    }

    override suspend fun completeAndDeleteRoom(roomCode: String): Result<Unit> = runCatching {
        botJob?.cancel()
        botJob = null
        rooms.value = rooms.value - roomCode
    }

    override suspend fun measurePingMs(roomCode: String): Long = 0L

    private fun startBuddyBehavior(roomCode: String) {
        botJob?.cancel()
        botJob = scope.launch {
            while (isActive) {
                delay(120L)
                val snap = rooms.value[roomCode] ?: break
                if (snap.meta.status != RoomStatus.PLAYING) continue
                val self = snap.players[LOCAL_UID] ?: continue
                val bot = snap.players[BOT_UID_1] ?: continue

                // Friendly bot follows player or steps onto the second pressure plate when player stands on Plate A!
                val playerNearPlateA = hypot(self.x - (-5.5f), self.z - 13.5f) < 3.4f
                val targetX: Float
                val targetZ: Float
                if (!snap.meta.gateOpen && playerNearPlateA) {
                    targetX = 5.5f
                    targetZ = 13.5f
                } else {
                    targetX = self.x + 2.8f
                    targetZ = self.z + 2.0f
                }
                val dx = targetX - bot.x
                val dz = targetZ - bot.z
                val dist = hypot(dx, dz)
                if (dist > 0.35f) {
                    val speed = 0.55f
                    val step = speed.coerceAtMost(dist)
                    val nx = bot.x + (dx / dist) * step
                    val nz = bot.z + (dz / dist) * step
                    val yaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                    mutateRoom(roomCode) { current ->
                        current.copy(
                            players = current.players + (
                                BOT_UID_1 to bot.copy(
                                    x = nx,
                                    z = nz,
                                    yaw = yaw,
                                    moving = true,
                                    emoteId = if (playerNearPlateA && !snap.meta.gateOpen) 6 else bot.emoteId,
                                    emoteTs = if (playerNearPlateA && !snap.meta.gateOpen) System.currentTimeMillis() else bot.emoteTs,
                                    t = System.currentTimeMillis()
                                )
                            )
                        )
                    }
                } else if (bot.moving) {
                    mutateRoom(roomCode) { current ->
                        current.copy(players = current.players + (BOT_UID_1 to bot.copy(moving = false)))
                    }
                }
            }
        }
    }

    private fun mutateRoom(roomCode: String, transform: (RoomSnapshot) -> RoomSnapshot) {
        val current = rooms.value[roomCode] ?: return
        rooms.value = rooms.value + (roomCode to transform(current))
    }

    companion object {
        const val LOCAL_UID = "local-player"
        const val BOT_UID_1 = "buddy-mavis"
        const val PRACTICE_ROOM_ID = "000"
    }
}
